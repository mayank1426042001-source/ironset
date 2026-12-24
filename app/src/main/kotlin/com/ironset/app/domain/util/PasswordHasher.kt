package com.ironset.app.domain.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
  private const val ALGORITHM = "PBKDF2WithHmacSHA256"
  private const val ITERATIONS = 100_000
  private const val KEY_LENGTH_BITS = 256
  private const val SALT_BYTES = 16

  fun generateSaltHex(): String {
    val bytes = ByteArray(SALT_BYTES)
    SecureRandom().nextBytes(bytes)
    return bytes.toHex()
  }

  fun hashPassword(password: String, saltHex: String): String {
    val spec = PBEKeySpec(password.toCharArray(), saltHex.fromHex(), ITERATIONS, KEY_LENGTH_BITS)
    val factory = SecretKeyFactory.getInstance(ALGORITHM)
    return factory.generateSecret(spec).encoded.toHex()
  }

  fun verifyPassword(password: String, saltHex: String, expectedHashHex: String): Boolean {
    val computed = hashPassword(password, saltHex)
    return MessageDigest.isEqual(computed.toByteArray(Charsets.UTF_8), expectedHashHex.toByteArray(Charsets.UTF_8))
  }

  private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

  private fun String.fromHex(): ByteArray {
    require(length % 2 == 0) { "Invalid hex string length" }
    return ByteArray(length / 2) { index ->
      substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
  }
}
