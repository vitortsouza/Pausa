package com.pausa.app.data.backup

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

/**
 * Encrypts backups on the client before upload. The key is derived from the session token,
 * and the server only stores a hash of that token, so a database dump does not expose
 * user data in plain text.
 */
object BackupCipher {

    private const val SALT = "pausa-backup-v1"
    private const val ITERATIONS = 100_000
    private const val ENVELOPE_ENC = "AES-GCM"

    fun encrypt(plainJson: String, token: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(deriveKey(token), "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        return JSONObject().apply {
            put("enc", ENVELOPE_ENC)
            put("v", 1)
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
        }.toString()
    }

    /** Decrypts an envelope. Plain legacy backups (no "data" field) are returned unchanged. */
    fun decrypt(body: String, token: String): String {
        val obj = JSONObject(body)
        val data = obj.optString("data")
        if (data.isBlank()) return body
        val iv = Base64.decode(obj.getString("iv"), Base64.NO_WRAP)
        val ciphertext = Base64.decode(data, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(deriveKey(token), "AES"), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun deriveKey(token: String): ByteArray {
        val spec = PBEKeySpec(token.toCharArray(), SALT.toByteArray(Charsets.UTF_8), ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
