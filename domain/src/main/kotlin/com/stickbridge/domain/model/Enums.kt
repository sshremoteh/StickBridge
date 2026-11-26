package com.stickbridge.domain.model

enum class StickerFormat(
    val displayName: String,
    val isAnimated: Boolean,
    val isSupportedInput: Boolean,
    val extension: String
) {
    STATIC_WEBP("WebP (Static)", isAnimated = false, isSupportedInput = true, extension = "webp"),
    TGS("TGS (Lottie)", isAnimated = true, isSupportedInput = true, extension = "tgs"),
    WEBM_VP9("WebM (VP9)", isAnimated = true, isSupportedInput = true, extension = "webm"),
    ANIMATED_WEBP("WebP (Animated)", isAnimated = true, isSupportedInput = true, extension = "webp"),
    UNKNOWN("Unknown", isAnimated = false, isSupportedInput = false, extension = "bin")
}

enum class StickerStatus {
    PENDING,
    DOWNLOADING,
    DOWNLOADED,
    CONVERTING,
    CONVERTED,
    FAILED,
    UNSUPPORTED
}

enum class PackStatus {
    IMPORTING,
    IMPORTED,
    CONVERTING,
    READY,
    PARTIAL,
    FAILED,
    IMPORTED_TO_WHATSAPP
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class ConversionQuality(val initialQuality: Int, val minQuality: Int) {
    HIGH(initialQuality = 90, minQuality = 45),
    BALANCED(initialQuality = 80, minQuality = 30),
    COMPACT(initialQuality = 68, minQuality = 20)
}
