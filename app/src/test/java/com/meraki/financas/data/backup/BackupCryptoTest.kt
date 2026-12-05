package com.meraki.financas.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {

    @Test
    fun `criptografia AES-256-GCM preserva acentos e payloads grandes em round-trip`() {
        val payload = buildString {
            append("""{"schemaVersion":3,"nome":"Guilherme — Orçamento","itens":[""")
            repeat(400) { idx ->
                if (idx > 0) append(',')
                append("""{"id":$idx,"desc":"Café & Pão São João #$idx","cents":${idx * 125}}""")
            }
            append("]}")
        }

        val encrypted = BackupCrypto.encrypt(payload, "S3nh@Forte!".toCharArray())
        assertTrue(BackupCrypto.isEncryptedBackup(encrypted))

        val decrypted = BackupCrypto.decrypt(encrypted, "S3nh@Forte!".toCharArray())
        assertTrue(decrypted.isSuccess)
        assertEquals(payload, decrypted.getOrThrow())
    }

    @Test
    fun `gera salt e iv aleatorios produzindo ciphertexts distintos para mesma senha`() {
        val plain = """{"hello":"meraki"}"""
        val enc1 = BackupCrypto.encrypt(plain, "minhasenha123".toCharArray())
        val enc2 = BackupCrypto.encrypt(plain, "minhasenha123".toCharArray())

        assertNotEquals(enc1, enc2)
        assertEquals(plain, BackupCrypto.decrypt(enc1, "minhasenha123".toCharArray()).getOrThrow())
        assertEquals(plain, BackupCrypto.decrypt(enc2, "minhasenha123".toCharArray()).getOrThrow())
    }

    @Test
    fun `rejeita senha incorreta, payload adulterado e senha curta`() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.encrypt("{}", "12345".toCharArray())
        }

        val encrypted = BackupCrypto.encrypt("""{"ok":true}""", "senhaCorreta99".toCharArray())

        val wrongPass = BackupCrypto.decrypt(encrypted, "senhaErrada99".toCharArray())
        assertTrue(wrongPass.isFailure)

        val tampered = encrypted.replaceFirst("\"ciphertextBase64\": \"", "\"ciphertextBase64\": \"AAAA")
        val tamperedResult = BackupCrypto.decrypt(tampered, "senhaCorreta99".toCharArray())
        assertTrue(tamperedResult.isFailure)
    }

    @Test
    fun `isEncryptedBackup detecta apenas envelopes criptografados validos`() {
        val plain = """{"schemaVersion":3,"categories":[]}"""
        assertFalse(BackupCrypto.isEncryptedBackup(plain))
        assertFalse(BackupCrypto.isEncryptedBackup("texto invalido"))
        assertFalse(BackupCrypto.isEncryptedBackup(""))

        val encrypted = BackupCrypto.encrypt(plain, "segredo123".toCharArray())
        assertTrue(BackupCrypto.isEncryptedBackup(encrypted))
    }
}
