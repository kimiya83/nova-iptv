package com.novaiptv.app.data.backup

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupCryptoTest {

    @Test
    fun encryptAndDecryptRoundTripPreservesNbkFormat() {
        val sample = """{"version":1,"playlists":[{"name":"Test"}]}""".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(sample, "secret123")
        assertTrue(BackupCrypto.isNbk(encrypted))
        assertFalse(BackupCrypto.isZip(encrypted))
        val decrypted = BackupCrypto.decrypt(encrypted, "secret123")
        assertArrayEquals(sample, decrypted)
    }

    @Test
    fun decryptRejectsWrongPassword() {
        val encrypted = BackupCrypto.encrypt("hello-nova".toByteArray(Charsets.UTF_8), "correctPass")
        try {
            BackupCrypto.decrypt(encrypted, "wrongPass")
            fail("Expected BackupException")
        } catch (e: BackupException) {
            assertEquals(BackupErrorCode.WRONG_PASSWORD_OR_CORRUPTED, e.code)
        }
    }

    @Test
    fun decryptRejectsTamperedCiphertext() {
        val encrypted = BackupCrypto.encrypt("hello-nova".toByteArray(Charsets.UTF_8), "correctPass")
        encrypted[encrypted.lastIndex] = (encrypted[encrypted.lastIndex].toInt() xor 0xFF).toByte()
        try {
            BackupCrypto.decrypt(encrypted, "correctPass")
            fail("Expected BackupException")
        } catch (e: BackupException) {
            assertEquals(BackupErrorCode.WRONG_PASSWORD_OR_CORRUPTED, e.code)
        }
    }

    @Test
    fun decryptRejectsNonNovaMagic() {
        val bogus = "NOT_A_BACKUP_123456789012345678901234567890".toByteArray(Charsets.UTF_8)
        try {
            BackupCrypto.decrypt(bogus, "secret123")
            fail("Expected BackupException")
        } catch (e: BackupException) {
            assertEquals(BackupErrorCode.NOT_NOVA_BACKUP, e.code)
        }
    }

    @Test
    fun zipWrapAndUnwrapPreservesManifestWithoutLeakingSecrets() {
        val plain = """{"version":1,"playlists":[{"username":"bob","password":"topsecret"}]}""".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(plain, "masterKey1")
        val summary = BackupSummary(
            format = BackupCrypto.FORMAT_ZIP,
            version = 1,
            appVersion = "0.6.4",
            createdAt = 1_700_000_000_000L,
            playlistCount = 2,
            favoriteCount = 5,
            historyCount = 12,
            editsCount = 1,
            language = "fa",
            sections = setOf(BackupSection.PLAYLISTS, BackupSection.FAVORITES, BackupSection.LANGUAGE),
            sizeBytes = encrypted.size.toLong(),
            encrypted = true,
            isUnlocked = true
        )
        val manifestJson = BackupCrypto.buildManifestJson(summary).toString()
        assertFalse(manifestJson.contains("topsecret"))
        assertFalse(manifestJson.contains("bob"))

        val zipBytes = BackupCrypto.wrapZip(encrypted, manifestJson)
        assertTrue(BackupCrypto.isZip(zipBytes))

        val (readManifest, readPayload) = BackupCrypto.readZipManifestAndPayload(ByteArrayInputStream(zipBytes))
        val parsed = BackupCrypto.parseManifestJson(JSONObject(readManifest!!), zipBytes.size.toLong(), isUnlocked = false)
        assertEquals(2, parsed.playlistCount)
        assertEquals(5, parsed.favoriteCount)
        assertEquals("fa", parsed.language)
        assertEquals(setOf(BackupSection.PLAYLISTS, BackupSection.FAVORITES, BackupSection.LANGUAGE), parsed.sections)

        val extracted = BackupCrypto.extractEncryptedPayload(zipBytes)
        assertArrayEquals(readPayload, extracted)
        assertArrayEquals(plain, BackupCrypto.decrypt(extracted, "masterKey1"))
    }

    @Test
    fun readZipRejectsTraversalPaths() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("../evil.txt"))
            zip.write("bad".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        try {
            BackupCrypto.readZipManifestAndPayload(ByteArrayInputStream(out.toByteArray()))
            fail("Expected BackupException")
        } catch (e: BackupException) {
            assertEquals(BackupErrorCode.INVALID_FORMAT, e.code)
        }
    }
}
