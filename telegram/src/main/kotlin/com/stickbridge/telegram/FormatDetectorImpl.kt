package com.stickbridge.telegram

import com.stickbridge.domain.model.StickerFormat
import com.stickbridge.domain.telegram.FormatDetector
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPInputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FormatDetectorImpl @Inject constructor() : FormatDetector {

    override fun detect(file: File): StickerFormat {
        if (!file.exists() || !file.isFile || file.length() < 12) {
            return StickerFormat.UNKNOWN
        }

        val header = ByteArray(8192)
        val bytesRead = runCatching {
            FileInputStream(file).use { it.read(header) }
        }.getOrDefault(0)

        if (bytesRead < 12) return StickerFormat.UNKNOWN

        if (isWebP(header, bytesRead)) {
            return if (isAnimatedWebP(header, bytesRead)) {
                StickerFormat.ANIMATED_WEBP
            } else {
                StickerFormat.STATIC_WEBP
            }
        }

        if (isGzip(header) && isValidTgs(file)) {
            return StickerFormat.TGS
        }

        if (isEbml(header) && isWebmVp9(header, bytesRead)) {
            return StickerFormat.WEBM_VP9
        }

        return StickerFormat.UNKNOWN
    }

    private fun isWebP(b: ByteArray, len: Int): Boolean {
        if (len < 12) return false
        return b[0] == 'R'.code.toByte() &&
            b[1] == 'I'.code.toByte() &&
            b[2] == 'F'.code.toByte() &&
            b[3] == 'F'.code.toByte() &&
            b[8] == 'W'.code.toByte() &&
            b[9] == 'E'.code.toByte() &&
            b[10] == 'B'.code.toByte() &&
            b[11] == 'P'.code.toByte()
    }

    private fun isAnimatedWebP(b: ByteArray, len: Int): Boolean {
        // VP8X chunk at offset 12..15 has flags byte at offset 20; bit 1 (0x02) = ANIMATION_FLAG
        if (len >= 21 &&
            b[12] == 'V'.code.toByte() &&
            b[13] == 'P'.code.toByte() &&
            b[14] == '8'.code.toByte() &&
            b[15] == 'X'.code.toByte()
        ) {
            return (b[20].toInt() and 0x02) != 0
        }
        return false
    }

    private fun isGzip(b: ByteArray): Boolean =
        (b[0].toInt() and 0xFF) == 0x1F && (b[1].toInt() and 0xFF) == 0x8B

    private fun isValidTgs(file: File): Boolean {
        // Decompression bomb protection: cap decompressed TGS JSON at 2 MB
        val maxDecompressedBytes = 2 * 1024 * 1024
        return runCatching {
            GZIPInputStream(FileInputStream(file)).use { gz ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = gz.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > maxDecompressedBytes) return false
                    out.write(buf, 0, n)
                }
                val json = out.toString(Charsets.UTF_8.name()).trimStart()
                json.startsWith("{") &&
                    json.contains("\"layers\"") &&
                    (json.contains("\"fr\"") || json.contains("\"v\""))
            }
        }.getOrDefault(false)
    }

    private fun isEbml(b: ByteArray): Boolean =
        (b[0].toInt() and 0xFF) == 0x1A &&
            (b[1].toInt() and 0xFF) == 0x45 &&
            (b[2].toInt() and 0xFF) == 0xDF &&
            (b[3].toInt() and 0xFF) == 0xA3

    private fun isWebmVp9(b: ByteArray, len: Int): Boolean {
        val text = String(b, 0, len, Charsets.ISO_8859_1)
        val hasWebm = text.contains("webm")
        val hasVp9 = text.contains("V_VP9")
        return hasWebm && hasVp9
    }
}
