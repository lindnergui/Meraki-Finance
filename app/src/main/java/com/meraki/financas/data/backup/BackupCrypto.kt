package com.meraki.financas.data.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class EncryptedMerakiBackup(
    val format: String = BackupCrypto.FORMAT_V1,
    val kdf: String = BackupCrypto.KDF_ALGORITHM,
    val iterations: Int = BackupCrypto.DEFAULT_ITERATIONS,
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String
)

/**
 * Criptografia autenticada 100% local via AES-256-GCM com derivação PBKDF2-HMAC-SHA256,
 * utilizando apenas APIs nativas JVM/Android sem dependências proprietárias.
 */
object BackupCrypto {

    const val FORMAT_V1 = "meraki-encrypted-v1"
    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val DEFAULT_ITERATIONS = 150_000
    const val MIN_ITERATIONS = 10_000
    const val MAX_ITERATIONS = 1_000_000
    const val SALT_BYTES = 16
    const val IV_BYTES = 12
    const val TAG_BITS = 128
    const val KEY_BITS = 256
    const val MIN_PASSWORD_LENGTH = 6

    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"

    private val envelopeJson = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun encrypt(plainJson: String, password: CharArray): String {
        try {
            require(password.size >= MIN_PASSWORD_LENGTH) {
                "A senha do backup deve ter ao menos $MIN_PASSWORD_LENGTH caracteres."
            }

            val random = SecureRandom()
            val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
            val iv = ByteArray(IV_BYTES).also(random::nextBytes)

            val derivedKey = deriveAesKey(password = password, salt = salt, iterations = DEFAULT_ITERATIONS)
            val ciphertext = try {
                val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, derivedKey, GCMParameterSpec(TAG_BITS, iv))
                cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
            } finally {
                runCatching { derivedKey.encoded.fill(0) }
            }

            val encoder = Base64.getEncoder()
            val envelope = EncryptedMerakiBackup(
                format = FORMAT_V1,
                kdf = KDF_ALGORITHM,
                iterations = DEFAULT_ITERATIONS,
                saltBase64 = encoder.encodeToString(salt),
                ivBase64 = encoder.encodeToString(iv),
                ciphertextBase64 = encoder.encodeToString(ciphertext)
            )
            return envelopeJson.encodeToString(envelope)
        } finally {
            password.fill('\u0000')
        }
    }

    fun decrypt(encryptedJson: String, password: CharArray): Result<String> {
        return try {
            if (password.isEmpty()) {
                return Result.failure(IllegalArgumentException("Informe a senha do backup criptografado."))
            }

            val envelope = runCatching {
                envelopeJson.decodeFromString<EncryptedMerakiBackup>(encryptedJson)
            }.getOrElse {
                return Result.failure(IllegalArgumentException("Arquivo de backup criptografado inválido."))
            }

            if (envelope.format != FORMAT_V1) {
                return Result.failure(IllegalArgumentException("Formato de criptografia não suportado: ${envelope.format}."))
            }
            if (envelope.kdf != KDF_ALGORITHM) {
                return Result.failure(IllegalArgumentException("Algoritmo de derivação de chave não suportado."))
            }
            if (envelope.iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
                return Result.failure(IllegalArgumentException("Parâmetro de iterações KDF fora do intervalo seguro."))
            }

            val decoder = Base64.getDecoder()
            val salt = decoder.decode(envelope.saltBase64)
            val iv = decoder.decode(envelope.ivBase64)
            val ciphertext = decoder.decode(envelope.ciphertextBase64)
            if (salt.size < 8 || iv.size != IV_BYTES || ciphertext.isEmpty()) {
                return Result.failure(IllegalArgumentException("Metadados criptográficos inválidos ou corrompidos."))
            }

            val derivedKey = deriveAesKey(password = password, salt = salt, iterations = envelope.iterations)
            try {
                val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, derivedKey, GCMParameterSpec(TAG_BITS, iv))
                val decryptedBytes = cipher.doFinal(ciphertext)
                Result.success(String(decryptedBytes, Charsets.UTF_8))
            } catch (_: AEADBadTagException) {
                Result.failure(IllegalArgumentException("Senha incorreta ou arquivo de backup corrompido."))
            } finally {
                runCatching { derivedKey.encoded.fill(0) }
            }
        } catch (error: Exception) {
            Result.failure(
                IllegalArgumentException(error.message ?: "Não foi possível descriptografar o backup.")
            )
        } finally {
            password.fill('\u0000')
        }
    }

    fun isEncryptedBackup(rawContent: String): Boolean {
        val trimmed = rawContent.trimStart()
        if (!trimmed.startsWith("{")) return false
        val envelope = runCatching {
            envelopeJson.decodeFromString<EncryptedMerakiBackup>(trimmed)
        }.getOrNull() ?: return false
        return envelope.format == FORMAT_V1 &&
            envelope.ciphertextBase64.isNotBlank() &&
            envelope.saltBase64.isNotBlank() &&
            envelope.ivBase64.isNotBlank()
    }

    private fun deriveAesKey(
        password: CharArray,
        salt: ByteArray,
        iterations: Int
    ): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            val secretBytes = factory.generateSecret(spec).encoded
            try {
                SecretKeySpec(secretBytes, "AES")
            } finally {
                secretBytes.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }
}
