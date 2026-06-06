package com.example.ui

import android.app.Application
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.CryptoUtils
import com.example.data.AppDatabase
import com.example.data.ChatMessageEntity
import com.example.data.ChatRepository
import com.example.data.FriendEntity
import com.example.data.SystemKeyEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.crypto.spec.SecretKeySpec

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = ChatRepository(database.chatDao())

    // UI States
    val friends: StateFlow<List<FriendEntity>> = repository.allFriends
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedFriend = MutableStateFlow<FriendEntity?>(null)
    val selectedFriend: StateFlow<FriendEntity?> = _selectedFriend.asStateFlow()

    private val _selfKeyPair = MutableStateFlow<SystemKeyEntity?>(null)
    val selfKeyPair: StateFlow<SystemKeyEntity?> = _selfKeyPair.asStateFlow()

    // Observe active messages reactively
    val activeMessages: StateFlow<List<ChatMessageEntity>> = _selectedFriend
        .flatMapLatest { friend ->
            if (friend != null) {
                repository.getMessagesForFriend(friend.id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Decrypt cipher global toggle
    private val _isDecryptionActive = MutableStateFlow(true)
    val isDecryptionActive: StateFlow<Boolean> = _isDecryptionActive.asStateFlow()

    // Active connection handshake animation state
    private val _isPerformingHandshake = MutableStateFlow(false)
    val isPerformingHandshake: StateFlow<Boolean> = _isPerformingHandshake.asStateFlow()

    // Selected media payload option if user attaches media
    private val _selectedMediaPayload = MutableStateFlow<String?>(null)
    val selectedMediaPayload: StateFlow<String?> = _selectedMediaPayload.asStateFlow()

    private val _selectedMediaType = MutableStateFlow<String?>(null)
    val selectedMediaType: StateFlow<String?> = _selectedMediaType.asStateFlow()

    init {
        viewModelScope.launch {
            // Setup self cryptography keys
            val keyPair = repository.setupSelfKeysIfMissing()
            _selfKeyPair.value = keyPair

            // If friends list is empty, seed Alice, Bob, and Carol
            repository.allFriends.first().let { list ->
                if (list.isEmpty()) {
                    repository.prepopulateDefaultFriends()
                    // Select first friend as default
                    val firstList = repository.allFriends.first()
                    if (firstList.isNotEmpty()) {
                        _selectedFriend.value = firstList.first()
                    }
                } else {
                    _selectedFriend.value = list.first()
                }
            }
        }
    }

    fun selectFriend(friend: FriendEntity) {
        _selectedFriend.value = friend
    }

    fun toggleDecryption() {
        _isDecryptionActive.value = !_isDecryptionActive.value
    }

    fun selectMedia(type: String, payload: String) {
        _selectedMediaType.value = type
        _selectedMediaPayload.value = payload
    }

    fun clearMedia() {
        _selectedMediaType.value = null
        _selectedMediaPayload.value = null
    }

    // Secure Handshake simulation
    fun triggerSecureHandshake(friend: FriendEntity) {
        viewModelScope.launch {
            _isPerformingHandshake.value = true
            // In a real E2EE environment, clients exchange keys using ephemeral keys.
            // Here we regenerate the symmetric AES keys on the fly and save to db.
            delay(1500)
            
            val newAesKey = CryptoUtils.generateAesKey()
            val newKeyBase64 = Base64.encodeToString(newAesKey.encoded, Base64.NO_WRAP)
            
            val updatedFriend = friend.copy(
                symmetricKeyBase64 = newKeyBase64,
                lastSeenStr = "Active SECURE-E2EE"
            )
            database.chatDao().insertFriend(updatedFriend)
            _selectedFriend.value = updatedFriend
            _isPerformingHandshake.value = false
            
            // Add system confirmation message in chat
            val encryptedConfirm = CryptoUtils.encryptAesGcm(
                "🔒 Perfect Forward Secrecy: New AES session keys generated & securely exchanged via RSA authentication.",
                newAesKey
            )
            repository.insertMessage(
                ChatMessageEntity(
                    friendId = friend.id,
                    senderId = "system",
                    cipherText = encryptedConfirm.first,
                    ivText = encryptedConfirm.second,
                    plainTextCached = "🔒 Perfect Forward Secrecy: New AES session keys generated & securely exchanged via RSA authentication."
                )
            )
        }
    }

    // Send a message
    fun sendMessage(text: String) {
        val friend = _selectedFriend.value ?: return
        if (text.isBlank() && _selectedMediaPayload.value == null) return

        viewModelScope.launch {
            val keyBytes = Base64.decode(friend.symmetricKeyBase64, Base64.NO_WRAP)
            val secretKey = SecretKeySpec(keyBytes, "AES")

            val finalMessageText = text.ifBlank { "Secure Encrypted Payload Transmitted" }

            // Apply AES-GCM Encrypt
            val (encryptedText, ivEncrypted) = CryptoUtils.encryptAesGcm(finalMessageText, secretKey)

            val messageEntity = ChatMessageEntity(
                friendId = friend.id,
                senderId = "self",
                cipherText = encryptedText,
                ivText = ivEncrypted,
                plainTextCached = finalMessageText,
                mediaType = _selectedMediaType.value,
                mediaPayload = _selectedMediaPayload.value
            )

            repository.insertMessage(messageEntity)
            clearMedia()

            // Auto simulated secure reply after 1 sec
            simulateSecureReply(friend, secretKey)
        }
    }

    private suspend fun simulateSecureReply(friend: FriendEntity, secretKey: SecretKeySpec) {
        delay(1200)
        val replies = listOf(
            "Understood. Payload decrypted perfectly utilizing my RSA key handshake.",
            "Receipt confirmed. Integrity check SHA-256 passed cleanly.",
            "Acknowledged. Sent via secure AES-GCM channel pipeline.",
            "Securing active channel logs now. Everything is pristine.",
            "I've verified your public key fingerprint. Secure tunnel established."
        )
        val replyText = replies.random()
        val (encryptedReply, ivReply) = CryptoUtils.encryptAesGcm(replyText, secretKey)

        val replyEntity = ChatMessageEntity(
            friendId = friend.id,
            senderId = friend.id,
            cipherText = encryptedReply,
            ivText = ivReply,
            plainTextCached = replyText
        )
        repository.insertMessage(replyEntity)
    }

    fun addNewFriend(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val formattedId = name.lowercase().replace(" ", "_") + "_sec"
            val randomColorHex = listOf(
                0xFF1ABC9C, 0xFFE67E22, 0xFFE74C3C, 0xFF9B59B6, 0xFFF1C40F, 0xFF2C3E50
            ).random()
            repository.addFriend(formattedId, "$name (SECURE)", randomColorHex)
            val all = repository.allFriends.first()
            val newFriend = all.find { it.id == formattedId }
            if (newFriend != null) {
                _selectedFriend.value = newFriend
            }
        }
    }

    fun deleteCurrentFriend(friendId: String) {
        viewModelScope.launch {
            repository.deleteFriendData(friendId)
            val all = repository.allFriends.first()
            if (all.isNotEmpty()) {
                _selectedFriend.value = all.first()
            } else {
                _selectedFriend.value = null
            }
        }
    }
}
