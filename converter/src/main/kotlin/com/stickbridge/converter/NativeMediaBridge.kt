package com.stickbridge.converter

data class NativeConversionResult(
    val success: Boolean,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val errorMessage: String?
)

object NativeMediaBridge {
    init {
        System.loadLibrary("stickbridge_native")
    }

    external fun nativeConvertStaticWebp(
        inputPath: String,
        outputPath: String,
        initialQuality: Int,
        minQuality: Int,
        maxBytes: Long
    ): NativeConversionResult

    external fun nativeConvertTgs(
        inputPath: String,
        outputPath: String,
        initialQuality: Int,
        minQuality: Int,
        maxBytes: Long,
        maxDurationMs: Long
    ): NativeConversionResult

    external fun nativeConvertWebm(
        inputPath: String,
        outputPath: String,
        initialQuality: Int,
        minQuality: Int,
        maxBytes: Long,
        maxDurationMs: Long
    ): NativeConversionResult

    external fun nativeGenerateTrayIcon(
        inputWebpPath: String,
        outputPath: String,
        targetSize: Int,
        maxBytes: Long
    ): Boolean
}
