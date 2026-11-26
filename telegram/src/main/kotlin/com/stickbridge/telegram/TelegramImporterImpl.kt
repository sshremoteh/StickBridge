package com.stickbridge.telegram

import com.stickbridge.core.di.IoDispatcher
import com.stickbridge.core.storage.StorageManager
import com.stickbridge.domain.model.PackStatus
import com.stickbridge.domain.model.Sticker
import com.stickbridge.domain.model.StickerFormat
import com.stickbridge.domain.model.StickerPack
import com.stickbridge.domain.model.StickerStatus
import com.stickbridge.domain.telegram.FormatDetector
import com.stickbridge.domain.telegram.ImportError
import com.stickbridge.domain.telegram.ImportProgress
import com.stickbridge.domain.telegram.TelegramImporter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TelegramImporterImpl @Inject constructor(
    private val apiClient: TelegramBotApiClient,
    private val formatDetector: FormatDetector,
    private val storageManager: StorageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : TelegramImporter {

    override fun parsePackShortName(input: String): String? =
        TelegramUrlParser.parsePackShortName(input)

    override fun importPack(
        urlOrShortName: String,
        botToken: String,
        defaultPublisher: String,
        maxParallelDownloads: Int
    ): Flow<ImportProgress> = flow {
        val shortName = parsePackShortName(urlOrShortName)
        if (shortName == null) {
            emit(ImportProgress.Failed(ImportError.InvalidUrl))
            return@flow
        }

        val token = botToken.trim()
        if (token.isEmpty()) {
            emit(ImportProgress.Failed(ImportError.MissingBotToken))
            return@flow
        }

        emit(ImportProgress.Connecting)
        emit(ImportProgress.FetchingMetadata)

        val stickerSet = try {
            apiClient.getStickerSet(token, shortName)
        } catch (e: TelegramApiException) {
            emit(ImportProgress.Failed(mapApiError(e)))
            return@flow
        } catch (e: Exception) {
            emit(ImportProgress.Failed(ImportError.Network(e.message ?: "Connection failed")))
            return@flow
        }

        if (stickerSet.stickers.isEmpty()) {
            emit(ImportProgress.Failed(ImportError.PackNotFound))
            return@flow
        }

        val packId = "${StorageManager.sanitizeSegment(shortName)}_${System.currentTimeMillis()}"
        val originalsDir = storageManager.originalsDir(packId)

        // Download pack thumbnail if present
        var thumbnailPath: String? = null
        stickerSet.thumbnail?.let { thumb ->
            runCatching {
                val thumbFileInfo = apiClient.getFile(token, thumb.fileId)
                val remotePath = thumbFileInfo.filePath ?: return@runCatching
                val ext = remotePath.substringAfterLast('.', "webp")
                val dest = storageManager.resolveSafeFile(storageManager.packDir(packId), "pack_thumb.$ext")
                apiClient.downloadFile(token, remotePath, dest)
                thumbnailPath = dest.absolutePath
            }
        }

        // Deduplicate by file_unique_id
        val uniqueStickers = stickerSet.stickers.distinctBy { it.fileUniqueId }
        val total = uniqueStickers.size
        val semaphore = Semaphore(maxParallelDownloads.coerceIn(1, 6))
        val completedCount = AtomicInteger(0)

        emit(
            ImportProgress.Downloading(
                packTitle = stickerSet.title,
                thumbnailPath = thumbnailPath,
                downloadedCount = 0,
                totalCount = total,
                currentFile = uniqueStickers.first().fileUniqueId
            )
        )

        val downloadedResults = coroutineScope {
            uniqueStickers.mapIndexed { index, tgSticker ->
                async {
                    semaphore.withPermit {
                        val result = downloadSingleSticker(
                            token = token,
                            packId = packId,
                            originalsDir = originalsDir,
                            index = index,
                            tgSticker = tgSticker
                        )
                        completedCount.incrementAndGet()
                        result
                    }
                }
            }.awaitAll()
        }

        emit(
            ImportProgress.Downloading(
                packTitle = stickerSet.title,
                thumbnailPath = thumbnailPath,
                downloadedCount = total,
                totalCount = total,
                currentFile = ""
            )
        )

        emit(ImportProgress.Validating(validatedCount = total, totalCount = total))

        val validatedStickers = downloadedResults.map { sticker ->
            val filePath = sticker.originalFilePath
            if (filePath == null) {
                sticker
            } else {
                val detected = formatDetector.detect(File(filePath))
                if (!detected.isSupportedInput) {
                    sticker.copy(
                        originalFormat = detected,
                        status = StickerStatus.UNSUPPORTED,
                        isSelected = false,
                        errorMessage = "Unsupported format (${detected.displayName})"
                    )
                } else {
                    sticker.copy(
                        originalFormat = detected,
                        isAnimated = detected.isAnimated,
                        status = StickerStatus.DOWNLOADED
                    )
                }
            }
        }

        val hasAnimated = validatedStickers.any { it.isAnimated }
        val pack = StickerPack(
            id = packId,
            originalName = stickerSet.name,
            displayName = stickerSet.title.ifBlank { stickerSet.name },
            publisher = defaultPublisher.ifBlank { "StickBridge" },
            thumbnailPath = thumbnailPath ?: validatedStickers.firstOrNull { it.originalFilePath != null }?.originalFilePath,
            createdAt = System.currentTimeMillis(),
            totalStickers = validatedStickers.size,
            conversionStatus = PackStatus.IMPORTED,
            importStatus = PackStatus.IMPORTED,
            isAnimatedPack = hasAnimated
        )

        emit(ImportProgress.Completed(pack = pack, stickers = validatedStickers))
    }.flowOn(ioDispatcher)

    private suspend fun downloadSingleSticker(
        token: String,
        packId: String,
        originalsDir: File,
        index: Int,
        tgSticker: com.stickbridge.telegram.model.TgSticker
    ): Sticker {
        val id = UUID.randomUUID().toString()
        val fallbackExt = when {
            tgSticker.isAnimated -> "tgs"
            tgSticker.isVideo -> "webm"
            else -> "webp"
        }
        return try {
            val tgFile = apiClient.getFile(token, tgSticker.fileId)
            val remotePath = tgFile.filePath ?: throw TelegramApiException(404, "Missing file_path")
            val ext = remotePath.substringAfterLast('.', fallbackExt).lowercase()
            val fileName = "sticker_${index.toString().padStart(3, '0')}.$ext"
            val dest = storageManager.resolveSafeFile(originalsDir, fileName)
            apiClient.downloadFile(token, remotePath, dest)

            Sticker(
                id = id,
                packId = packId,
                telegramFileId = tgSticker.fileId,
                originalFileName = fileName,
                originalFilePath = dest.absolutePath,
                fileSize = dest.length(),
                width = tgSticker.width,
                height = tgSticker.height,
                emoji = tgSticker.emoji ?: "\uD83D\uDE00",
                isAnimated = tgSticker.isAnimated || tgSticker.isVideo,
                status = StickerStatus.DOWNLOADED,
                isSelected = true,
                sortOrder = index
            )
        } catch (e: Exception) {
            Sticker(
                id = id,
                packId = packId,
                telegramFileId = tgSticker.fileId,
                originalFileName = "sticker_${index.toString().padStart(3, '0')}.$fallbackExt",
                originalFormat = StickerFormat.UNKNOWN,
                emoji = tgSticker.emoji ?: "\uD83D\uDE00",
                isAnimated = tgSticker.isAnimated || tgSticker.isVideo,
                status = StickerStatus.FAILED,
                isSelected = false,
                errorMessage = e.message ?: "Download failed",
                sortOrder = index
            )
        }
    }

    private fun mapApiError(e: TelegramApiException): ImportError = when (e.code) {
        401 -> ImportError.InvalidBotToken
        400, 404 -> ImportError.PackNotFound
        429 -> ImportError.RateLimited
        else -> ImportError.Network(e.message)
    }
}
