package com.nova.iptv

object M3uParser {
    private val attrRegex = Regex("""([\w-]+)="([^"]*)"""")

    fun parse(text: String): List<IptvChannel> {
        val out = ArrayList<IptvChannel>()
        var name: String? = null
        var group = ""
        var logo: String? = null

        for (raw in text.lineSequence()) {
            val line = raw.trim().removePrefix("\uFEFF")
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val attrs = attrRegex.findAll(line)
                        .associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    group = attrs["group-title"].orEmpty()
                    logo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() }
                    name = line.substringAfterLast(',', "").trim()
                        .ifEmpty { attrs["tvg-name"].orEmpty() }
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) ->
                    group = line.substringAfter(':').trim()
                line.startsWith("#") -> Unit
                "://" in line -> {
                    out += IptvChannel(
                        name = (name ?: "").ifBlank { line },
                        url = line,
                        group = group,
                        logo = logo,
                    )
                    name = null; group = ""; logo = null
                }
            }
        }
        return out
    }
}
