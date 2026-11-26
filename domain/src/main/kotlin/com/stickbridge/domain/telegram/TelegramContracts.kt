package com.stickbridge.domain.telegram

import com.stickbridge.domain.model.StickerFormat
import com.stickbridge.domain.model.StickerPack
import com.stickbridge.domain.model.Sticker
import kotlinx.coroutines.flow.Flow
import java.io.File

sealed interface ImportProgress {
    data object Connecting : ImportProgress
    data object FetchingMetadata : ImportProgress
    data class Downloading(
        val packTitle: String,
        val thumbnailPath: String?,
        val downloadedCount: Int,
        val totalCount: Int,
        val currentFile: String
    ) : ImportProgress
    data class Validating(val validatedCount: Int, val totalCount: Int) : ImportProgress
    data class Completed(val pack: StickerPack, val stickers: List<Sticker>) : ImportProgress
    data class Failed(val error: ImportError) : ImportProgress
}

sealed class ImportError(val message: String) {
    data object InvalidUrl : ImportError("Invalid Telegram sticker pack URL")
    data object MissingBotToken : ImportError("Telegram Bot Token is required. Add your @BotFather token in Settings.")
    data object InvalidBotToken : ImportError("Telegram Bot Token was rejected (401 Unauthorized).")
    data object PackNotFound : ImportError("Sticker pack not found or deleted.")
    data object RateLimited : ImportError("Telegram rate limit reached. Please retry shortly.")
    data class Network(val detail: String) : ImportError("Network error: $detail")
    data class Unknown(val detail: String) : ImportError(detail)
}

interface TelegramImporter {
    fun parsePackShortName(input: String): String?
    fun importPack(
        urlOrShortName: String,
        botToken: String,
        defaultPublisher: String,
        maxParallelDownloads: Int
    ): Flow<ImportProgress>
}

interface FormatDetector {
    fun detect(file: File): StickerFormat
}
