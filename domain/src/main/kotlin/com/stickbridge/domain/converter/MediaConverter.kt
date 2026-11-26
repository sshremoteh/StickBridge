package com.stickbridge.domain.converter

import com.stickbridge.domain.model.ConversionQuality
import com.stickbridge.domain.model.Sticker
import com.stickbridge.domain.model.StickerFormat
import java.io.File

data class ConversionOutput(
    val success: Boolean,
    val outputFile: File? = null,
    val outputFormat: StickerFormat? = null,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val errorMessage: String? = null
)

interface MediaConverter {
    suspend fun convertSticker(
        sticker: Sticker,
        outputDir: File,
        quality: ConversionQuality
    ): ConversionOutput

    suspend fun generateTrayIcon(
        sourceWebpFile: File,
        outputFile: File
    ): Boolean
}
