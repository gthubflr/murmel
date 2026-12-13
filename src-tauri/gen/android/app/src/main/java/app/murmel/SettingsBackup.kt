package app.murmel

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Verschlüsselte Sicherung der Einstellungen.
 * Dateiaufbau: "MURMEL1" + Salz (16 Byte) + IV (12 Byte) + AES-256-GCM-Daten.
 * Der Schlüssel kommt per PBKDF2-HMAC-SHA256 (200 000 Runden) aus dem Passwort. Ein falsches
 * Passwort oder eine veränderte Datei wird erkannt (GCM-Prüfsumme).
 */
object SettingsBackup {
  private val MAGIC = "MURMEL1".toByteArray()
  private const val SALT_LEN = 16
  private const val IV_LEN = 12
  private const val ROUNDS = 200_000

  private fun key(password: String, salt: ByteArray): SecretKeySpec {
    val spec = PBEKeySpec(password.toCharArray(), salt, ROUNDS, 256)
    val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    return SecretKeySpec(bytes, "AES")
  }

  fun encrypt(plain: ByteArray, password: String): ByteArray {
    val random = SecureRandom()
    val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
    val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
    cipher.updateAAD(MAGIC)
    return MAGIC + salt + iv + cipher.doFinal(plain)
  }

  /** Entschlüsselt; `null` bei falschem Passwort oder wenn es keine Murmel-Sicherung ist. */
  fun decrypt(data: ByteArray, password: String): ByteArray? {
    if (data.size < MAGIC.size + SALT_LEN + IV_LEN + 16) return null
    if (!data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) return null
    val salt = data.copyOfRange(MAGIC.size, MAGIC.size + SALT_LEN)
    val iv = data.copyOfRange(MAGIC.size + SALT_LEN, MAGIC.size + SALT_LEN + IV_LEN)
    val body = data.copyOfRange(MAGIC.size + SALT_LEN + IV_LEN, data.size)
    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
      cipher.updateAAD(MAGIC)
      cipher.doFinal(body)
    } catch (e: GeneralSecurityException) {
      null
    }
  }
}
