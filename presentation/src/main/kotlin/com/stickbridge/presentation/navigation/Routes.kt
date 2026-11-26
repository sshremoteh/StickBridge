package com.stickbridge.presentation.navigation

sealed class Route(val path: String) {
    data object Home : Route("home")
    data object Import : Route("import/{encodedUrl}") {
        fun create(url: String): String = "import/${java.net.URLEncoder.encode(url, "UTF-8")}"
    }
    data object StickerPreview : Route("preview/{packId}") {
        fun create(packId: String): String = "preview/$packId"
    }
    data object Conversion : Route("convert/{packId}") {
        fun create(packId: String): String = "convert/$packId"
    }
    data object WhatsAppPreview : Route("whatsapp/{packId}") {
        fun create(packId: String): String = "whatsapp/$packId"
    }
    data object History : Route("history")
    data object Settings : Route("settings")
}
