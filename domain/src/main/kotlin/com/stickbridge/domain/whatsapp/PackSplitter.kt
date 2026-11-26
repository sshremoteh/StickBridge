package com.stickbridge.domain.whatsapp

import com.stickbridge.domain.model.Sticker
import com.stickbridge.domain.model.StickerPack
import com.stickbridge.domain.model.StickerStatus
import com.stickbridge.domain.model.WhatsAppPack

object WhatsAppConstraints {
    const val MIN_STICKERS_PER_PACK = 3
    const val MAX_STICKERS_PER_PACK = 30
    const val CANVAS_SIZE = 512
    const val MAX_STATIC_BYTES = 100 * 1024L
    const val MAX_ANIMATED_BYTES = 500 * 1024L
    const val MAX_ANIMATED_DURATION_MS = 10_000L
    const val TRAY_ICON_SIZE = 96
    const val MAX_TRAY_ICON_BYTES = 50 * 1024L
}

data class PackSplitResult(
    val validPacks: List<WhatsAppPack>,
    val excludedUnderMinimumStatic: List<Sticker>,
    val excludedUnderMinimumAnimated: List<Sticker>
)

object PackSplitter {
    fun split(
        sourcePack: StickerPack,
        stickers: List<Sticker>,
        trayIconPathForPack: (packIdentifier: String, firstSticker: Sticker) -> String
    ): PackSplitResult {
        val ready = stickers
            .filter { it.isSelected && it.status == StickerStatus.CONVERTED && !it.convertedFilePath.isNullOrBlank() }
            .sortedBy { it.sortOrder }

        val staticStickers = ready.filter { !it.isAnimated }
        val animatedStickers = ready.filter { it.isAnimated }

        val packs = mutableListOf<WhatsAppPack>()
        val excludedStatic = mutableListOf<Sticker>()
        val excludedAnimated = mutableListOf<Sticker>()

        fun buildChunks(list: List<Sticker>, animated: Boolean, excludedOut: MutableList<Sticker>) {
            if (list.isEmpty()) return
            if (list.size < WhatsAppConstraints.MIN_STICKERS_PER_PACK) {
                excludedOut.addAll(list)
                return
            }
            val chunks = list.chunked(WhatsAppConstraints.MAX_STICKERS_PER_PACK).toMutableList()
            // If last chunk has < 3 stickers and we have a previous chunk of 30, rebalance so last chunk has >= 3
            if (chunks.size >= 2 && chunks.last().size < WhatsAppConstraints.MIN_STICKERS_PER_PACK) {
                val last = chunks.removeAt(chunks.lastIndex)
                val prev = chunks.removeAt(chunks.lastIndex)
                val needed = WhatsAppConstraints.MIN_STICKERS_PER_PACK - last.size
                if (prev.size - needed >= WhatsAppConstraints.MIN_STICKERS_PER_PACK) {
                    val newPrev = prev.dropLast(needed)
                    val newLast = prev.takeLast(needed) + last
                    chunks.add(newPrev)
                    chunks.add(newLast)
                } else {
                    chunks.add(prev)
                    excludedOut.addAll(last)
                }
            }

            val totalParts = chunks.size
            val hasBothTypes = staticStickers.size >= WhatsAppConstraints.MIN_STICKERS_PER_PACK &&
                animatedStickers.size >= WhatsAppConstraints.MIN_STICKERS_PER_PACK

            chunks.forEachIndexed { index, chunk ->
                val typeTag = if (animated) "anim" else "static"
                val identifier = sanitizeIdentifier("${sourcePack.id}_${typeTag}_${index + 1}")
                val suffix = buildString {
                    if (hasBothTypes) append(if (animated) " (Animated)" else " (Static)")
                    if (totalParts > 1) append(" #${index + 1}")
                }
                val packName = (sourcePack.displayName + suffix).take(128)
                val trayPath = trayIconPathForPack(identifier, chunk.first())
                packs.add(
                    WhatsAppPack(
                        identifier = identifier,
                        name = packName,
                        publisher = sourcePack.publisher.ifBlank { "StickBridge" }.take(128),
                        trayImagePath = trayPath,
                        isAnimated = animated,
                        stickers = chunk,
                        sourcePackId = sourcePack.id
                    )
                )
            }
        }

        buildChunks(staticStickers, animated = false, excludedOut = excludedStatic)
        buildChunks(animatedStickers, animated = true, excludedOut = excludedAnimated)

        return PackSplitResult(
            validPacks = packs,
            excludedUnderMinimumStatic = excludedStatic,
            excludedUnderMinimumAnimated = excludedAnimated
        )
    }

    fun sanitizeIdentifier(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.take(128).ifEmpty { "pack_1" }
    }
}
