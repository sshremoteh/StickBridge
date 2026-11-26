package com.stickbridge.converter

import com.stickbridge.core.di.DefaultDispatcher
import com.stickbridge.domain.converter.ConversionOutput
import com.stickbridge.domain.converter.MediaConverter
import com.stickbridge.domain.model.ConversionQuality
import com.stickbridge.domain.model.Sticker
import com.stickbridge.domain.model.StickerFormat
import com.stickbridge.domain.whatsapp.WhatsAppConstraints
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaConverterImpl @Inject constructor(
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : MediaConverter {

    override suspend fun convertSticker(
        sticker: Sticker,
        outputDir: File,
        quality: ConversionQuality
    ): ConversionOutput = withContext(defaultDispatcher) {
        val inputPath = sticker.originalFilePath
            ?: return@withContext ConversionOutput(success = false, errorMessage = "Missing input file path")

        val inputFile = File(inputPath)
        if (!inputFile.exists() || inputFile.length() == 0L) {
            return@withContext ConversionOutput(success = false, errorMessage = "Input file missing or empty")
        }

        outputDir.mkdirs()
        val baseName = inputFile.nameWithoutExtension
        val outputFile = File(outputDir, "${baseName}_wp.webp")

        val nativeResult = when (sticker.originalFormat) {
            StickerFormat.STATIC_WEBP -> NativeMediaBridge.nativeConvertStaticWebp(
                inputPath = inputFile.absolutePath,
                outputPath = outputFile.absolutePath,
                initialQuality = quality.initialQuality,
                minQuality = quality.minQuality,
                maxBytes = WhatsAppConstraints.MAX_STATIC_BYTES
            )
            StickerFormat.TGS -> NativeMediaBridge.nativeConvertTgs(
                inputPath = inputFile.absolutePath,
                outputPath = outputFile.absolutePath,
                initialQuality = quality.initialQuality,
                minQuality = quality.minQuality,
                maxBytes = WhatsAppConstraints.MAX_ANIMATED_BYTES,
                maxDurationMs = WhatsAppConstraints.MAX_ANIMATED_DURATION_MS
            )
            StickerFormat.WEBM_VP9 -> NativeMediaBridge.nativeConvertWebm(
                inputPath = inputFile.absolutePath,
                outputPath = outputFile.absolutePath,
                initialQuality = quality.initialQuality,
                minQuality = quality.minQuality,
                maxBytes = WhatsAppConstraints.MAX_ANIMATED_BYTES,
                maxDurationMs = WhatsAppConstraints.MAX_ANIMATED_DURATION_MS
            )
            StickerFormat.ANIMATED_WEBP -> {
                // Already animated WebP: copy if within WhatsApp limits, else fail safely
                if (inputFile.length() <= WhatsAppConstraints.MAX_ANIMATED_BYTES) {
                    inputFile.copyTo(outputFile, overwrite = true)
                    NativeConversionResult(
                        success = true,
                        width = 512,
                        height = 512,
                        durationMs = sticker.durationMs.coerceAtLeast(1000L),
                        sizeBytes = outputFile.length(),
                        errorMessage = null
                    )
                } else {
                    NativeConversionResult(
                        success = false,
                        width = 0,
                        height = 0,
                        durationMs = 0L,
                        sizeBytes = 0L,
                        errorMessage = "Animated WebP exceeds 500 KB limit"
                    )
                }
            }
            StickerFormat.UNKNOWN -> NativeConversionResult(
                success = false,
                width = 0,
                height = 0,
                durationMs = 0L,
                sizeBytes = 0L,
                errorMessage = "Unsupported sticker format"
            )
        }

        if (!nativeResult.success || !outputFile.exists() || outputFile.length() == 0L) {
            if (outputFile.exists()) outputFile.delete()
            return@withContext ConversionOutput(
                success = false,
                errorMessage = nativeResult.errorMessage ?: "Conversion failed"
            )
        }

        val outFormat = if (sticker.originalFormat.isAnimated) {
            StickerFormat.ANIMATED_WEBP
        } else {
            StickerFormat.STATIC_WEBP
        }

        ConversionOutput(
            success = true,
            outputFile = outputFile,
            outputFormat = outFormat,
            width = nativeResult.width,
            height = nativeResult.height,
            durationMs = nativeResult.durationMs,
            sizeBytes = outputFile.length()
        )
    }

    override suspend fun generateTrayIcon(
        sourceWebpFile: File,
        outputFile: File
    ): Boolean = withContext(defaultDispatcher) {
        if (!sourceWebpFile.exists()) return@withContext false
        outputFile.parentFile?.mkdirs()
        NativeMediaBridge.nativeGenerateTrayIcon(
            inputWebpPath = sourceWebpFile.absolutePath,
            outputPath = outputFile.absolutePath,
            targetSize = WhatsAppConstraints.TRAY_ICON_SIZE,
            maxBytes = WhatsAppConstraints.MAX_TRAY_ICON_BYTES
        )
    }
}
