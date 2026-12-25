package com.example.hub

import com.example.data.db.HubItemEntity

object M3uParser {

    fun parse(m3uContent: String, defaultGroup: String = "General"): List<HubItemEntity> {
        val cleaned = m3uContent.removePrefix("\uFEFF")
        val list = mutableListOf<HubItemEntity>()
        val seenUrls = mutableSetOf<String>()
        val lines = cleaned.lineSequence().map { it.trim() }.toList()

        var currentTitle = ""
        var currentGroup = defaultGroup
        var currentLogo = ""

        val groupRegex = """group-title="([^"]*)"""".toRegex(RegexOption.IGNORE_CASE)
        val logoRegex = """tvg-logo="([^"]*)"""".toRegex(RegexOption.IGNORE_CASE)

        for (line in lines) {
            when {
                line.isEmpty() -> continue
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val commaIndex = line.lastIndexOf(',')
                    currentTitle = if (commaIndex != -1 && commaIndex + 1 < line.length) {
                        line.substring(commaIndex + 1).trim()
                    } else {
                        ""
                    }
                    val groupMatch = groupRegex.find(line)
                    currentGroup = groupMatch?.groupValues?.get(1)?.trim().orEmpty().ifBlank { defaultGroup }
                    val logoMatch = logoRegex.find(line)
                    currentLogo = logoMatch?.groupValues?.get(1)?.trim().orEmpty()
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    val extGrp = line.substringAfter(':').trim()
                    if (extGrp.isNotBlank()) {
                        currentGroup = extGrp
                    }
                }
                line.startsWith("#") -> continue
                line.startsWith("http://", ignoreCase = true) || line.startsWith("https://", ignoreCase = true) -> {
                    val cleanUrl = line.substringBefore(" ").trim()
                    if (currentTitle.isNotEmpty() && seenUrls.add(cleanUrl)) {
                        list.add(
                            HubItemEntity(
                                title = currentTitle,
                                type = "IPTV",
                                pathOrUrl = cleanUrl,
                                fileSize = 0L,
                                receivedSource = "IPTV|${currentGroup.ifBlank { defaultGroup }}|$currentLogo",
                                status = "COMPLETED",
                                progress = 100
                            )
                        )
                    }
                    currentTitle = ""
                    currentGroup = defaultGroup
                    currentLogo = ""
                }
            }
        }
        return list
    }

    fun export(channels: List<HubItemEntity>): String {
        val sb = StringBuilder()
        sb.append("#EXTM3U\n")
        channels.forEach { channel ->
            val parts = channel.receivedSource.split("|")
            val group = parts.getOrNull(1).orEmpty().replace("\"", "'").trim()
            val logo = parts.getOrNull(2).orEmpty().replace("\"", "'").trim()
            val safeTitle = channel.title.replace("\r", " ").replace("\n", " ").trim()
            sb.append("#EXTINF:-1")
            if (group.isNotEmpty()) {
                sb.append(" group-title=\"").append(group).append("\"")
            }
            if (logo.isNotEmpty()) {
                sb.append(" tvg-logo=\"").append(logo).append("\"")
            }
            sb.append(",").append(safeTitle).append("\n")
            sb.append(channel.pathOrUrl.trim()).append("\n")
        }
        return sb.toString()
    }
}
