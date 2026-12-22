package com.novaiptv.app.data

import android.content.Context
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * کش رمزنگاری‌شده‌ی لیست کانال‌ها روی دیسک.
 * داده با یک کلید AES یک‌بارمصرف رمز می‌شود (سریع برای لیست‌های بزرگ)
 * و خود آن کلید با [SecretStore] محافظت می‌شود.
 */
object ChannelDiskCache {

    class Entry(val channels: List<Channel>, val savedAt: Long)

    private const val DIR = "channel_cache"

    private fun file(context: Context, playlistId: String) =
        File(File(context.noBackupFilesDir, DIR), "$playlistId.bin")

    @Synchronized
    fun write(context: Context, playlistId: String, url: String, channels: List<Channel>) {
        runCatching {
            val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            val wrapped = SecretStore.encrypt(Base64.encodeToString(key.encoded, Base64.NO_WRAP))
            // اگر Keystore کار نکند، چیزی روی دیسک نمی‌نویسیم.
            if (!wrapped.startsWith("enc1:")) return

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val data = cipher.doFinal(encode(url, channels))

            val target = file(context, playlistId)
            target.parentFile?.mkdirs()
            val temp = File(target.path + ".tmp")
            DataOutputStream(temp.outputStream().buffered()).use {
                it.writeUTF(wrapped)
                it.write(cipher.iv)
                it.write(data)
            }
            if (!temp.renameTo(target)) temp.delete()
        }
    }

    /** اگر کش نباشد، خراب باشد یا مال آدرس دیگری باشد null برمی‌گرداند. */
    @Synchronized
    fun read(context: Context, playlistId: String, url: String): Entry? = runCatching {
        val source = file(context, playlistId)
        if (!source.exists()) return@runCatching null
        DataInputStream(source.inputStream().buffered()).use { input ->
            val key = Base64.decode(SecretStore.decrypt(input.readUTF()), Base64.NO_WRAP)
            val iv = ByteArray(12).also { input.readFully(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            decode(url, cipher.doFinal(input.readBytes()))
                ?.let { Entry(it, source.lastModified()) }
        }
    }.getOrNull()

    @Synchronized
    fun delete(context: Context, playlistId: String) {
        file(context, playlistId).delete()
    }

    internal fun encode(url: String, channels: List<Channel>): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(GZIPOutputStream(bytes)).use { out ->
            fun text(value: String) {
                val raw = value.toByteArray(Charsets.UTF_8)
                out.writeInt(raw.size)
                out.write(raw)
            }
            text(url)
            out.writeInt(channels.size)
            for (c in channels) {
                text(c.name); text(c.url); text(c.logo); text(c.group); text(c.tvgId)
                out.writeInt(c.variants.size)
                for (v in c.variants) {
                    text(v.url); text(v.label); out.writeInt(v.rank); text(v.name)
                }
            }
        }
        return bytes.toByteArray()
    }

    internal fun decode(url: String, data: ByteArray): List<Channel>? {
        return DataInputStream(GZIPInputStream(ByteArrayInputStream(data)).buffered()).use { input ->
            fun text(): String {
                val raw = ByteArray(input.readInt())
                input.readFully(raw)
                return String(raw, Charsets.UTF_8)
            }
            if (text() != url) return@use null
            List(input.readInt()) {
                Channel(
                    name = text(),
                    url = text(),
                    logo = text(),
                    group = text(),
                    tvgId = text(),
                    variants = List(input.readInt()) {
                        ChannelVariant(url = text(), label = text(), rank = input.readInt(), name = text())
                    }
                )
            }
        }
    }
}
