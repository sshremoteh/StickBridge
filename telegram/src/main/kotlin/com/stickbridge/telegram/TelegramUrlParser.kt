package com.stickbridge.telegram

import java.net.URI

object TelegramUrlParser {
    private val VALID_SHORT_NAME = Regex("^[A-Za-z][A-Za-z0-9_]{0,63}$")
    private val ALLOWED_HOSTS = setOf("t.me", "www.t.me", "telegram.me", "www.telegram.me", "telegram.dog")

    fun parsePackShortName(rawInput: String): String? {
        val input = rawInput.trim()
        if (input.isEmpty()) return null

        if (!input.contains("://") && !input.contains("/")) {
            return input.takeIf { VALID_SHORT_NAME.matches(it) }
        }

        val normalized = if (input.startsWith("t.me/") || input.startsWith("telegram.me/")) {
            "https://$input"
        } else {
            input
        }

        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null

        if (uri.scheme?.equals("tg", ignoreCase = true) == true) {
            if (!uri.host.equals("addstickers", ignoreCase = true)) return null
            val query = uri.rawQuery ?: return null
            val setParam = query.split("&")
                .mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx > 0) part.substring(0, idx) to part.substring(idx + 1) else null
                }
                .firstOrNull { it.first == "set" }
                ?.second
                ?.trim()
                ?: return null
            return setParam.takeIf { VALID_SHORT_NAME.matches(it) }
        }

        val host = uri.host?.lowercase() ?: return null
        if (host !in ALLOWED_HOSTS) return null

        val segments = uri.path?.split("/")?.filter { it.isNotBlank() } ?: return null
        if (segments.size < 2 || !segments[0].equals("addstickers", ignoreCase = true)) {
            return null
        }

        val shortName = segments[1].trim()
        return shortName.takeIf { VALID_SHORT_NAME.matches(it) }
    }
}
