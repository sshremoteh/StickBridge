package com.stickbridge.telegram

import com.stickbridge.domain.model.StickerFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream

class TelegramAndFormatTest {

    @Test
    fun `parses valid telegram sticker pack URLs`() {
        assertEquals("Animals", TelegramUrlParser.parsePackShortName("https://t.me/addstickers/Animals"))
        assertEquals("Animals", TelegramUrlParser.parsePackShortName("https://telegram.me/addstickers/Animals?r=1"))
        assertEquals("Cats_Pack_2", TelegramUrlParser.parsePackShortName("tg://addstickers?set=Cats_Pack_2"))
        assertEquals("MyPack", TelegramUrlParser.parsePackShortName("t.me/addstickers/MyPack"))
        assertEquals("Animals", TelegramUrlParser.parsePackShortName("Animals"))
    }

    @Test
    fun `rejects invalid URLs and untrusted domains`() {
        assertNull(TelegramUrlParser.parsePackShortName(""))
        assertNull(TelegramUrlParser.parsePackShortName("https://evil.com/addstickers/Animals"))
        assertNull(TelegramUrlParser.parsePackShortName("https://t.me/somechannel"))
        assertNull(TelegramUrlParser.parsePackShortName("https://t.me/addstickers/bad-name!"))
    }

    @Test
    fun `detects static webp, animated webp, tgs, webm vp9, and rejects corrupted files`() {
        val detector = FormatDetectorImpl()
        val tmpDir = createTempDir("fmt_test")
        try {
            // Static WebP header
            val staticWebp = File(tmpDir, "static.bin")
            staticWebp.writeBytes("RIFF\u0024\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.ISO_8859_1) + ByteArray(8))
            assertEquals(StickerFormat.STATIC_WEBP, detector.detect(staticWebp))

            // Animated WebP header (VP8X with animation flag 0x02 at offset 20)
            val animBytes = "RIFF\u0024\u0000\u0000\u0000WEBPVP8X".toByteArray(Charsets.ISO_8859_1) +
                byteArrayOf(0, 0, 0, 0, 0x02, 0, 0, 0, 0, 0, 0, 0)
            val animWebp = File(tmpDir, "anim.bin")
            animWebp.writeBytes(animBytes)
            assertEquals(StickerFormat.ANIMATED_WEBP, detector.detect(animWebp))

            // TGS (GZIP Lottie JSON)
            val tgsFile = File(tmpDir, "sticker.tgs")
            val bos = ByteArrayOutputStream()
            GZIPOutputStream(bos).use { it.write("""{"v":"5.5.2","fr":60,"ip":0,"op":60,"layers":[]}""".toByteArray()) }
            tgsFile.writeBytes(bos.toByteArray())
            assertEquals(StickerFormat.TGS, detector.detect(tgsFile))

            // WebM VP9 header
            val webmFile = File(tmpDir, "video.webm")
            val ebmlHeader = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()) +
                "....webm....V_VP9....".toByteArray(Charsets.ISO_8859_1)
            webmFile.writeBytes(ebmlHeader)
            assertEquals(StickerFormat.WEBM_VP9, detector.detect(webmFile))

            // Corrupted file
            val corrupt = File(tmpDir, "corrupt.webp")
            corrupt.writeBytes(byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B))
            assertEquals(StickerFormat.UNKNOWN, detector.detect(corrupt))
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
