package com.example.crypto

import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import java.security.SecureRandom
import java.security.MessageDigest

object CryptoUtils {
    private const val RSA_ALGORITHM = "RSA/ECB/PKCS1Padding"
    private const val AES_ALGORITHM = "AES/GCM/NoPadding"
    
    // Generates a 2048-bit RSA keypair
    fun generateRsaKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048)
        return generator.generateKeyPair()
    }
    
    // Encodes a public key as PEM/Base64 string
    fun encodePublicKey(publicKey: PublicKey): String {
        return Base64.encodeToString(publicKey.encoded, Base64.NO_WRAP)
    }
    
    // Decodes public key from Base64
    fun decodePublicKey(publicKeyStr: String): PublicKey {
        val cleanKey = publicKeyStr
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("\n", "")
            .trim()
        val keyBytes = Base64.decode(cleanKey, Base64.NO_WRAP)
        val spec = X509EncodedKeySpec(keyBytes)
        val kf = KeyFactory.getInstance("RSA")
        return kf.generatePublic(spec)
    }

    // Encodes private key to Base64
    fun encodePrivateKey(privateKey: PrivateKey): String {
        return Base64.encodeToString(privateKey.encoded, Base64.NO_WRAP)
    }

    // Decodes private key from Base64
    fun decodePrivateKey(privateKeyStr: String): PrivateKey {
        val cleanKey = privateKeyStr
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace("\n", "")
            .trim()
        val keyBytes = Base64.decode(cleanKey, Base64.NO_WRAP)
        val spec = PKCS8EncodedKeySpec(keyBytes)
        val kf = KeyFactory.getInstance("RSA")
        return kf.generatePrivate(spec)
    }

    // Generates a random 256-bit AES symmetric key
    fun generateAesKey(): SecretKey {
        val generator = KeyGenerator.getInstance("AES")
        generator.init(256)
        return generator.generateKey()
    }

    // Encrypts text using AES GCM (returns Pair of Ciphertext Base64 and IV Base64)
    fun encryptAesGcm(plainText: String, secretKey: SecretKey): Pair<String, String> {
        val cipher = Cipher.getInstance(AES_ALGORITHM)
        val iv = ByteArray(12) // 12 bytes IV is standard for GCM
        SecureRandom().nextBytes(iv)
        val spec = GCMParameterSpec(128, iv) // 128-bit authentication tag
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec)
        val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        
        val cipherBase64 = Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
        val ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        return Pair(cipherBase64, ivBase64)
    }

    // Decrypts AES GCM ciphertext
    fun decryptAesGcm(cipherText: String, ivText: String, secretKey: SecretKey): String {
        val cipherBytes = Base64.decode(cipherText, Base64.NO_WRAP)
        val ivBytes = Base64.decode(ivText, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES_ALGORITHM)
        val spec = GCMParameterSpec(128, ivBytes)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
        val decryptedBytes = cipher.doFinal(cipherBytes)
        return String(decryptedBytes, Charsets.UTF_8)
    }

    // SHA-256 fingerprint to show nice visual validation keys
    fun sha256Fingerprint(keyStr: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hash = digest.digest(keyStr.toByteArray(Charsets.UTF_8))
            hash.joinToString(":") { String.format("%02X", it) }.take(23) + "..."
        } catch (e: Exception) {
            "ID: UNKNOWN"
        }
    }
}
