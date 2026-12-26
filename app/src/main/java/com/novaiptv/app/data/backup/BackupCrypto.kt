package com.novaiptv.app.data.backup

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.Arrays
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * رمزنگاری NOVABK1 (AES-256-GCM + PBKDF2WithHmacSHA256) و بسته‌بندی ZIP برای پشتیبان برنامه.
 * قالب باینری NOVABK1 دست‌نخورده باقی مانده تا پشتیبان‌های قبلی کاملاً سازگار باشند.
 */
object BackupCrypto {
    const val FORMAT_NBK = "NOVABK1"
    const val FORMAT_ZIP = "NOVA_ZIP"
    const val ZIP_MANIFEST_ENTRY = "manifest.json"
    const val ZIP_PAYLOAD_ENTRY = "payload.nbk"

    /** سقف مجاز خواندن پشتیبان برنامه جهت جلوگیری از پر شدن حافظه در تلویزیون‌های کم‌رم. */
    const val MAX_APP_BACKUP_BYTES = 50L * 1024L * 1024L
    private const val MAX_MANIFEST_BYTES = 256L * 1024L
    private const val IO_BUFFER_SIZE = 16 * 1024

    private val MAGIC = FORMAT_NBK.toByteArray(Charsets.US_ASCII)
    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    fun encrypt(plain: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = buildCipher(Cipher.ENCRYPT_MODE, password, salt, iv)
        val encrypted = cipher.doFinal(plain)
        return MAGIC + salt + iv + encrypted
    }

    fun decrypt(data: ByteArray, password: String): ByteArray {
        if (data.size > MAX_APP_BACKUP_BYTES) {
            throw BackupException(BackupErrorCode.BACKUP_TOO_LARGE)
        }
        val header = MAGIC.size + SALT_BYTES + IV_BYTES
        if (data.size <= header || !data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw BackupException(BackupErrorCode.NOT_NOVA_BACKUP)
        }
        val salt = data.copyOfRange(MAGIC.size, MAGIC.size + SALT_BYTES)
        val iv = data.copyOfRange(MAGIC.size + SALT_BYTES, header)
        return try {
            buildCipher(Cipher.DECRYPT_MODE, password, salt, iv)
                .doFinal(data.copyOfRange(header, data.size))
        } catch (e: AEADBadTagException) {
            throw BackupException(BackupErrorCode.WRONG_PASSWORD_OR_CORRUPTED, e)
        } catch (e: Exception) {
            if (e is BackupException) throw e
            throw BackupException(BackupErrorCode.WRONG_PASSWORD_OR_CORRUPTED, e)
        }
    }

    fun isNbk(bytes: ByteArray): Boolean =
        bytes.size > MAGIC.size + SALT_BYTES + IV_BYTES &&
            bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    fun isZip(bytes: ByteArray): Boolean =
        bytes.size >= ZIP_MAGIC.size &&
            bytes[0] == ZIP_MAGIC[0] &&
            bytes[1] == ZIP_MAGIC[1] &&
            bytes[2] == ZIP_MAGIC[2] &&
            bytes[3] == ZIP_MAGIC[3]

    /** فایل ورودی (NBK خام یا ZIP دارای payload.nbk) را به آرایه رمزدار NOVABK1 تبدیل می‌کند. */
    fun extractEncryptedPayload(bytes: ByteArray): ByteArray {
        if (bytes.size > MAX_APP_BACKUP_BYTES) {
            throw BackupException(BackupErrorCode.BACKUP_TOO_LARGE)
        }
        if (isNbk(bytes)) return bytes
        if (isZip(bytes)) {
            val (_, payload) = readZipManifestAndPayload(ByteArrayInputStream(bytes))
            return payload ?: throw BackupException(BackupErrorCode.NOT_NOVA_BACKUP)
        }
        throw BackupException(BackupErrorCode.NOT_NOVA_BACKUP)
    }

    fun wrapZip(encryptedPayload: ByteArray, manifestJson: String): ByteArray {
        val out = ByteArrayOutputStream(encryptedPayload.size + 1024)
        writeZip(out, encryptedPayload, manifestJson)
        return out.toByteArray()
    }

    fun writeZip(outputStream: OutputStream, encryptedPayload: ByteArray, manifestJson: String) {
        ZipOutputStream(outputStream).use { zip ->
            val manifestBytes = manifestJson.toByteArray(Charsets.UTF_8)
            zip.putNextEntry(ZipEntry(ZIP_MANIFEST_ENTRY))
            zip.write(manifestBytes)
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(ZIP_PAYLOAD_ENTRY))
            var offset = 0
            while (offset < encryptedPayload.size) {
                val len = minOf(IO_BUFFER_SIZE, encryptedPayload.size - offset)
                zip.write(encryptedPayload, offset, len)
                offset += len
            }
            zip.closeEntry()
        }
    }

    /** فقط manifest.json و payload.nbk خوانده می‌شوند تا از حملات Zip Slip و مصرف حافظه جلوگیری شود. */
    fun readZipManifestAndPayload(inputStream: InputStream): Pair<String?, ByteArray?> {
        var manifestText: String? = null
        var payloadBytes: ByteArray? = null
        var entryCount = 0
        ZipInputStream(inputStream).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entryCount++
                if (entryCount > 64) {
                    throw BackupException(BackupErrorCode.INVALID_FORMAT)
                }
                val name = entry.name
                // مسدودسازی مسیرهای نسبی و مطلق مشکوک
                if (name.contains("..") || name.startsWith("/") || name.contains("\\")) {
                    throw BackupException(BackupErrorCode.INVALID_FORMAT)
                }
                when (name) {
                    ZIP_MANIFEST_ENTRY -> {
                        val bytes = readBounded(zip, MAX_MANIFEST_BYTES)
                        manifestText = String(bytes, Charsets.UTF_8)
                    }
                    ZIP_PAYLOAD_ENTRY -> {
                        payloadBytes = readBounded(zip, MAX_APP_BACKUP_BYTES)
                    }
                }
                zip.closeEntry()
            }
        }
        return manifestText to payloadBytes
    }

    fun readBounded(inputStream: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw BackupException(BackupErrorCode.BACKUP_TOO_LARGE)
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /** ساخت manifest.json غیرحساس فقط شامل آمار و فهرست بخش‌ها. */
    fun buildManifestJson(summary: BackupSummary): JSONObject {
        return JSONObject()
            .put("format", FORMAT_ZIP)
            .put("payloadFormat", FORMAT_NBK)
            .put("version", summary.version)
            .put("appVersion", summary.appVersion)
            .put("createdAt", summary.createdAt)
            .put("encrypted", true)
            .put("playlistCount", summary.playlistCount)
            .put("favoriteCount", summary.favoriteCount)
            .put("historyCount", summary.historyCount)
            .put("editsCount", summary.editsCount)
            .put("language", summary.language)
            .put("sections", JSONArray().also { arr ->
                summary.sections.forEach { arr.put(it.name) }
            })
    }

    fun parseManifestJson(json: JSONObject, sizeBytes: Long, isUnlocked: Boolean): BackupSummary {
        val sectionNames = mutableListOf<String>()
        val sectionsArray = json.optJSONArray("sections")
        if (sectionsArray != null) {
            for (i in 0 until sectionsArray.length()) {
                sectionNames += sectionsArray.optString(i)
            }
        }
        val sections = BackupSection.fromNames(sectionNames)
            .ifEmpty { BackupSection.entries.toSet() }
        return BackupSummary(
            format = json.optString("format", FORMAT_ZIP),
            version = json.optInt("version", 1),
            appVersion = json.optString("appVersion", ""),
            createdAt = json.optLong("createdAt", 0L),
            playlistCount = json.optInt("playlistCount", 0),
            favoriteCount = json.optInt("favoriteCount", 0),
            historyCount = json.optInt("historyCount", 0),
            editsCount = json.optInt("editsCount", 0),
            language = json.optString("language", ""),
            sections = sections,
            sizeBytes = sizeBytes,
            encrypted = json.optBoolean("encrypted", true),
            isUnlocked = isUnlocked
        )
    }

    private fun buildCipher(mode: Int, password: String, salt: ByteArray, iv: ByteArray): Cipher {
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_BITS)
        var keyBytes: ByteArray? = null
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            keyBytes = factory.generateSecret(spec).encoded
            val secretKey = SecretKeySpec(keyBytes, "AES")
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
        } finally {
            // پاک‌سازی رمز و کلید از حافظه پس از استفاده
            spec.clearPassword()
            Arrays.fill(chars, '\u0000')
            if (keyBytes != null) Arrays.fill(keyBytes, 0.toByte())
        }
    }
}
