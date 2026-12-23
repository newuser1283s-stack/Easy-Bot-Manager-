package com.example.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class EncryptedToken(
  val encryptedToken: String,
  val tokenIv: String,
  val maskedToken: String,
)

/**
 * Encrypts Telegram Bot Tokens using Android Keystore AES-256-GCM.
 * Plaintext bot tokens are never displayed publicly or stored raw in Firestore.
 */
object TokenCryptoManager {
  private const val KEY_ALIAS = "easy_bot_manager_token_aes_key"
  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val GCM_TAG_BITS = 128
  private const val TAG = "TokenCrypto"

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    generator.init(spec)
    return generator.generateKey()
  }

  fun maskToken(rawToken: String): String {
    val trimmed = rawToken.trim()
    if (trimmed.length <= 10) return "••••••"
    val prefix = trimmed.take(6)
    val suffix = trimmed.takeLast(4)
    return "$prefix••••$suffix"
  }

  fun encrypt(rawToken: String): EncryptedToken {
    val trimmed = rawToken.trim()
    val secretKey = getOrCreateKey()
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, secretKey)
    val cipherBytes = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
    return EncryptedToken(
      encryptedToken = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
      tokenIv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
      maskedToken = maskToken(trimmed),
    )
  }

  fun decrypt(encryptedToken: String, tokenIv: String): String? {
    return try {
      val secretKey = getOrCreateKey()
      val cipher = Cipher.getInstance(TRANSFORMATION)
      val iv = Base64.decode(tokenIv, Base64.NO_WRAP)
      val cipherBytes = Base64.decode(encryptedToken, Base64.NO_WRAP)
      cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
      String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    } catch (e: Exception) {
      Log.w(TAG, "Unable to decrypt token on this device keystore: ${e.javaClass.simpleName}")
      null
    }
  }

  /** Prevents path traversal attacks inside the virtual Bot File Manager and ZIP inspector. */
  fun sanitizeRelativePath(rawPath: String): String? {
    val normalized = rawPath.replace('\\', '/').trim().trimStart('/')
    if (normalized.isEmpty()) return null
    if (normalized.contains('\u0000')) return null
    val segments = normalized.split('/').filter { it.isNotBlank() }
    if (segments.isEmpty()) return null
    if (segments.any { it == "." || it == ".." || it.contains(':') }) return null
    return segments.joinToString("/")
  }

  /** Validates external webhook URLs: requires HTTPS and blocks private/loopback SSRF targets. */
  fun isValidHttpsWebhookUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    return try {
      val uri = URI(trimmed)
      val scheme = uri.scheme?.lowercase() ?: return false
      val host = uri.host?.lowercase() ?: return false
      if (scheme != "https") return false
      if (host == "localhost" || host == "127.0.0.1" || host == "0.0.0.0" || host == "::1") return false
      if (host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")) return false
      if (host.matches(Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*"))) return false
      host.contains('.')
    } catch (_: Exception) {
      false
    }
  }

  fun isValidSafeUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    return try {
      val scheme = URI(trimmed).scheme?.lowercase() ?: return false
      scheme == "https" || scheme == "http"
    } catch (_: Exception) {
      false
    }
  }

  fun isLikelyTelegramToken(rawToken: String): Boolean {
    val trimmed = rawToken.trim()
    return trimmed.matches(Regex("^[0-9]{6,15}:[A-Za-z0-9_-]{25,80}$"))
  }

  fun redactToken(text: String, rawToken: String?): String {
    if (rawToken.isNullOrBlank()) return text
    return text.replace(rawToken, maskToken(rawToken))
  }
}
