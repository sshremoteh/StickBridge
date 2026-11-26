package com.stickbridge.domain.whatsapp

import com.stickbridge.domain.model.PackStatus
import com.stickbridge.domain.model.Sticker
import com.stickbridge.domain.model.StickerFormat
import com.stickbridge.domain.model.StickerPack
import com.stickbridge.domain.model.StickerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackSplitterTest {

    private fun makePack(id: String = "test_pack", name: String = "Animals") = StickerPack(
        id = id,
        originalName = "Animals",
        displayName = name,
        publisher = "StickBridge",
        createdAt = 1000L,
        totalStickers = 0,
        conversionStatus = PackStatus.READY,
        importStatus = PackStatus.IMPORTED
    )

    private fun makeSticker(index: Int, animated: Boolean): Sticker = Sticker(
        id = "s_$index",
        packId = "test_pack",
        originalFileName = "s_$index.webp",
        convertedFileName = "s_${index}_wp.webp",
        convertedFilePath = "/tmp/s_${index}_wp.webp",
        outputFormat = if (animated) StickerFormat.ANIMATED_WEBP else StickerFormat.STATIC_WEBP,
        isAnimated = animated,
        status = StickerStatus.CONVERTED,
        isSelected = true,
        sortOrder = index
    )

    @Test
    fun `splits 75 static stickers into 30 30 15`() {
        val stickers = (1..75).map { makeSticker(it, animated = false) }
        val result = PackSplitter.split(makePack(), stickers) { id, _ -> "/tmp/$id.webp" }

        assertEquals(3, result.validPacks.size)
        assertEquals(30, result.validPacks[0].stickers.size)
        assertEquals(30, result.validPacks[1].stickers.size)
        assertEquals(15, result.validPacks[2].stickers.size)
        assertEquals(0, result.excludedUnderMinimumStatic.size)
    }

    @Test
    fun `rebalances 31 stickers into 28 and 3 so second pack meets minimum`() {
        val stickers = (1..31).map { makeSticker(it, animated = false) }
        val result = PackSplitter.split(makePack(), stickers) { id, _ -> "/tmp/$id.webp" }

        assertEquals(2, result.validPacks.size)
        assertEquals(28, result.validPacks[0].stickers.size)
        assertEquals(3, result.validPacks[1].stickers.size)
    }

    @Test
    fun `separates static and animated stickers into distinct packs`() {
        val statics = (1..5).map { makeSticker(it, animated = false) }
        val anims = (6..10).map { makeSticker(it, animated = true) }
        val result = PackSplitter.split(makePack(), statics + anims) { id, _ -> "/tmp/$id.webp" }

        assertEquals(2, result.validPacks.size)
        assertFalse(result.validPacks[0].isAnimated)
        assertTrue(result.validPacks[1].isAnimated)
    }

    @Test
    fun `excludes groups with fewer than 3 stickers`() {
        val statics = (1..2).map { makeSticker(it, animated = false) }
        val result = PackSplitter.split(makePack(), statics) { id, _ -> "/tmp/$id.webp" }

        assertEquals(0, result.validPacks.size)
        assertEquals(2, result.excludedUnderMinimumStatic.size)
    }
}
