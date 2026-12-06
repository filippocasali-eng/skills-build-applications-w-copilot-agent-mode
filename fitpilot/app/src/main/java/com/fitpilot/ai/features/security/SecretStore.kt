package com.fitpilot.ai.features.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Stores secrets (API keys of the optional generative coach) encrypted with an AES-256-GCM key that lives in the
 * Android Keystore and never leaves it. Values are kept in app-private storage (excluded from Android backup).
 * Nothing is ever logged.
 */
class SecretStore(context: Context) {
    private val dir = File(context.noBackupFilesDir, "secrets").apply { mkdirs() }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun file(name: String) = File(dir, name.filter { it.isLetterOrDigit() || it == '_' } + ".bin")

    fun put(name: String, value: String) {
        val c = Cipher.getInstance(TRANSFORMATION)
        c.init(Cipher.ENCRYPT_MODE, key())
        val enc = c.doFinal(value.toByteArray(Charsets.UTF_8))
        file(name).writeBytes(byteArrayOf(c.iv.size.toByte()) + c.iv + enc)
    }

    fun get(name: String): String? = runCatching {
        val f = file(name)
        if (!f.exists()) return null
        val bytes = f.readBytes()
        val ivLen = bytes[0].toInt()
        val c = Cipher.getInstance(TRANSFORMATION)
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 1, ivLen))
        String(c.doFinal(bytes, 1 + ivLen, bytes.size - 1 - ivLen), Charsets.UTF_8)
    }.getOrNull()

    fun has(name: String) = file(name).exists()
    fun remove(name: String) { file(name).delete() }
    fun clearAll() { dir.listFiles()?.forEach { it.delete() } }

    companion object {
        private const val ALIAS = "fitpilot_secrets_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        fun apiKeyName(provider: String) = "api_key_$provider"
    }
}

/** Password-based encryption for exported backups (PBKDF2-HMAC-SHA256 + AES-256-GCM). Pure JVM, unit-testable. */
object BackupCrypto {
    private const val MAGIC = "FPENC1"
    private const val ITERATIONS = 210_000

    fun encrypt(plain: ByteArray, password: CharArray): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also(rnd::nextBytes)
        val iv = ByteArray(12).also(rnd::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, derive(password, salt), GCMParameterSpec(128, iv))
        return MAGIC.toByteArray() + salt + iv + c.doFinal(plain)
    }

    fun isEncrypted(data: ByteArray) = data.size > MAGIC.length && String(data, 0, MAGIC.length) == MAGIC

    /** @throws javax.crypto.AEADBadTagException on wrong password or tampered file. */
    fun decrypt(data: ByteArray, password: CharArray): ByteArray {
        require(isEncrypted(data)) { "Formato non cifrato" }
        val o = MAGIC.length
        val salt = data.copyOfRange(o, o + 16)
        val iv = data.copyOfRange(o + 16, o + 28)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, derive(password, salt), GCMParameterSpec(128, iv))
        return c.doFinal(data, o + 28, data.size - o - 28)
    }

    private fun derive(password: CharArray, salt: ByteArray): SecretKey {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = f.generateSecret(PBEKeySpec(password, salt, ITERATIONS, 256)).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
