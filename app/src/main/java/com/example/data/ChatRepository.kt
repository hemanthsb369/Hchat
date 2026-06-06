package com.example.data

import com.example.crypto.CryptoUtils
import kotlinx.coroutines.flow.Flow
import android.util.Base64
import javax.crypto.spec.SecretKeySpec

class ChatRepository(private val chatDao: ChatDao) {
    val allFriends: Flow<List<FriendEntity>> = chatDao.getAllFriends()

    fun getMessagesForFriend(friendId: String): Flow<List<ChatMessageEntity>> =
        chatDao.getMessagesForFriend(friendId)

    suspend fun insertMessage(message: ChatMessageEntity) =
        chatDao.insertMessage(message)

    suspend fun deleteFriendData(friendId: String) {
        chatDao.deleteMessagesForFriend(friendId)
        chatDao.deleteFriend(friendId)
    }

    suspend fun setupSelfKeysIfMissing(): SystemKeyEntity {
        val existing = chatDao.getSelfKeyPair()
        if (existing != null) {
            return existing
        }
        // Generate new 2048-bit RSA key pair
        val pair = CryptoUtils.generateRsaKeyPair()
        val privatePem = CryptoUtils.encodePrivateKey(pair.private)
        val publicPem = CryptoUtils.encodePublicKey(pair.public)
        val entity = SystemKeyEntity(privateKeyPem = privatePem, publicKeyPem = publicPem)
        chatDao.insertSelfKeyPair(entity)
        return entity
    }

    suspend fun addFriend(id: String, displayName: String, avatarColor: Long) {
        // Create an RSA key pair for the friend in simulation
        val friendPair = CryptoUtils.generateRsaKeyPair()
        val friendPublicPem = CryptoUtils.encodePublicKey(friendPair.public)

        // Generate a standard random AES key for this session (End-to-End Encryption)
        val aesKey = CryptoUtils.generateAesKey()
        val aesKeyBase64 = Base64.encodeToString(aesKey.encoded, Base64.NO_WRAP)

        val friendEntity = FriendEntity(
            id = id,
            displayName = displayName,
            avatarColor = avatarColor.toInt(),
            publicKeyPem = friendPublicPem,
            symmetricKeyBase64 = aesKeyBase64,
            lastSeenStr = "Active SECURE-E2EE"
        )
        chatDao.insertFriend(friendEntity)
    }

    // Prepopulate some default security contacts (Alice, Bob, Carol)
    suspend fun prepopulateDefaultFriends() {
        addFriend("alice_crypto", "Alice (Security Architect)", 0xFF00C853)
        addFriend("bob_cyber", "Bob (Network Auditor)", 0xFF00B0FF)
        addFriend("carol_quantum", "Carol (Cryptography Ph.D.)", 0xFFAA00FF)
    }
}
