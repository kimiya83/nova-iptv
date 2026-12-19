package com.novaiptv.app.data

import java.io.BufferedReader
import java.io.StringReader

object M3uParser {

    private val ATTR_REGEX = Regex(
        """([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]*))"""
    )

    private data class PendingMeta(
        val name: String,
        val logo: String,
        val group: String,
        val tvgId: String
    )

    fun parse(text: String): List<Channel> {
        if (text.isBlank()) return emptyList()
        return parse(BufferedReader(StringReader(text)))
    }

    /** فایل‌های بزرگ M3U را خط‌به‌خط با مصرف حافظه‌ی کم پارس می‌کند. */
    fun parse(reader: BufferedReader): List<Channel> {
        val channels = ArrayList<Channel>()
        var pendingMeta: PendingMeta? = null
        var isFirstLine = true

        while (true) {
            val rawLine = reader.readLine() ?: break
            val cleanedLine = if (isFirstLine) {
                isFirstLine = false
                rawLine.trimStart('\uFEFF').trim()
            } else {
                rawLine.trim()
            }

            if (cleanedLine.isEmpty()) continue

            if (cleanedLine.startsWith("#")) {
                when {
                    cleanedLine.startsWith("#EXTINF", ignoreCase = true) -> {
                        pendingMeta = parseExtInf(cleanedLine)
                    }
                    cleanedLine.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = cleanedLine.substringAfter(':').trim()
                        val current = pendingMeta
                        if (current != null && current.group.isEmpty() && grp.isNotEmpty()) {
                            pendingMeta = current.copy(group = grp)
                        }
                    }
                    // سایر دستورات مثل #EXTM3U یا #EXTVLCOPT نادیده گرفته می‌شوند.
                }
                continue
            }

            // خط غیرکامنت و غیرخالی پس از #EXTINF آدرس استریم است.
            val meta = pendingMeta
            if (meta != null && !cleanedLine.startsWith("<")) {
                val finalName = meta.name.ifEmpty { cleanedLine }
                channels.add(
                    Channel(
                        name = finalName,
                        url = cleanedLine,
                        logo = meta.logo,
                        group = meta.group,
                        tvgId = meta.tvgId
                    )
                )
                pendingMeta = null
            }
        }

        return channels
    }

    private fun parseExtInf(line: String): PendingMeta {
        val commaIndex = findMetadataSeparatorComma(line)
        val metadataPart = if (commaIndex >= 0) line.substring(0, commaIndex) else line
        val titlePart = if (commaIndex >= 0 && commaIndex + 1 < line.length) {
            line.substring(commaIndex + 1).trim()
        } else {
            ""
        }

        var tvgId = ""
        var tvgName = ""
        var tvgLogo = ""
        var groupTitle = ""

        for (match in ATTR_REGEX.findAll(metadataPart)) {
            val key = match.groupValues[1].lowercase()
            val value = when {
                match.groupValues[2].isNotEmpty() -> match.groupValues[2]
                match.groupValues[3].isNotEmpty() -> match.groupValues[3]
                else -> match.groupValues[4]
            }.trim()

            when (key) {
                "tvg-id" -> tvgId = value
                "tvg-name" -> tvgName = value
                "tvg-logo" -> tvgLogo = value
                "group-title" -> groupTitle = value
            }
        }

        val name = titlePart.ifEmpty { tvgName }
        return PendingMeta(
            name = name,
            logo = tvgLogo,
            group = groupTitle,
            tvgId = tvgId
        )
    }

    /** آخرین ویرگول خارج از کوتیشن را برای جدا کردن ویژگی‌ها از نام کانال پیدا می‌کند. */
    private fun findMetadataSeparatorComma(line: String): Int {
        var inDoubleQuotes = false
        var inSingleQuotes = false
        var lastComma = -1

        for (i in line.indices) {
            when (val ch = line[i]) {
                '"' -> if (!inSingleQuotes) inDoubleQuotes = !inDoubleQuotes
                '\'' -> if (!inDoubleQuotes) inSingleQuotes = !inSingleQuotes
                ',' -> if (!inDoubleQuotes && !inSingleQuotes) lastComma = i
            }
        }
        return lastComma
    }
}
