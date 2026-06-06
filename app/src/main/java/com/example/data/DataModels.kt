package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "friends")
data class FriendEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val avatarColor: Int, // Android Color representation or hex
    val publicKeyPem: String,
    val symmetricKeyBase64: String, // Encrypted/Encoded symmetric AES key for session
    val lastSeenStr: String = "Online"
)

@Entity(tableName = "messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val friendId: String,
    val senderId: String, // "self" or friendId
    val cipherText: String,
    val ivText: String,
    val plainTextCached: String,
    val mediaType: String? = null, // "IMAGE", "DOCUMENT", or null
    val mediaPayload: String? = null, // Custom visual metadata for decrypted graphics
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "system_keys")
data class SystemKeyEntity(
    @PrimaryKey val id: String = "self",
    val privateKeyPem: String,
    val publicKeyPem: String
)
