package com.stickbridge.app.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.stickbridge.core.storage.StorageManager
import com.stickbridge.domain.converter.MediaConverter
import com.stickbridge.domain.model.ConversionJob
import com.stickbridge.domain.model.PackStatus
import com.stickbridge.domain.model.StickerStatus
import com.stickbridge.domain.repository.SettingsRepository
import com.stickbridge.domain.repository.StickerPackRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

@HiltWorker
class ConvertPackWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val packRepository: StickerPackRepository,
    private val settingsRepository: SettingsRepository,
    private val mediaConverter: MediaConverter,
    private val storageManager: StorageManager
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val packId = inputData.getString(KEY_PACK_ID) ?: return Result.failure()
        val packWithStickers = packRepository.getPackWithStickers(packId) ?: return Result.failure()
        val settings = settingsRepository.getSettings()

        val toConvert = packWithStickers.stickers.filter {
            it.isSelected &&
                it.status != StickerStatus.UNSUPPORTED &&
                it.status != StickerStatus.CONVERTED
        }

        val jobId = UUID.randomUUID().toString()
        val startedAt = System.currentTimeMillis()
        val total = toConvert.size

        if (total == 0) {
            packRepository.updatePackStatus(packId, null, PackStatus.READY)
            packRepository.saveConversionJob(
                ConversionJob(
                    id = jobId,
                    packId = packId,
                    startedAt = startedAt,
                    completedAt = System.currentTimeMillis(),
                    totalItems = packWithStickers.stickers.count { it.isSelected },
                    successfulItems = packWithStickers.stickers.count { it.isSelected && it.status == StickerStatus.CONVERTED },
                    failedItems = 0,
                    status = PackStatus.READY,
                    stage = "All selected stickers are ready"
                )
            )
            return Result.success()
        }

        packRepository.updatePackStatus(packId, null, PackStatus.CONVERTING)
        packRepository.saveConversionJob(
            ConversionJob(
                id = jobId,
                packId = packId,
                startedAt = startedAt,
                totalItems = total,
                successfulItems = 0,
                failedItems = 0,
                status = PackStatus.CONVERTING,
                stage = "Converting stickers..."
            )
        )

        val convertedDir = storageManager.convertedDir(packId)
        val semaphore = Semaphore(settings.maxParallelOperations.coerceIn(1, 6))
        val successCount = AtomicInteger(0)
        val failCount = AtomicInteger(0)

        coroutineScope {
            toConvert.map { sticker ->
                async {
                    semaphore.withPermit {
                        if (isStopped) return@withPermit
                        val out = mediaConverter.convertSticker(
                            sticker = sticker,
                            outputDir = convertedDir,
                            quality = settings.conversionQuality
                        )
                        if (out.success && out.outputFile != null) {
                            successCount.incrementAndGet()
                            packRepository.updateSticker(
                                sticker.copy(
                                    convertedFileName = out.outputFile!!.name,
                                    convertedFilePath = out.outputFile!!.absolutePath,
                                    outputFormat = out.outputFormat,
                                    convertedSize = out.sizeBytes,
                                    width = out.width,
                                    height = out.height,
                                    durationMs = out.durationMs,
                                    status = StickerStatus.CONVERTED,
                                    errorMessage = null
                                )
                            )
                        } else {
                            failCount.incrementAndGet()
                            packRepository.updateSticker(
                                sticker.copy(
                                    status = StickerStatus.FAILED,
                                    errorMessage = out.errorMessage ?: "Conversion failed"
                                )
                            )
                        }
                        packRepository.saveConversionJob(
                            ConversionJob(
                                id = jobId,
                                packId = packId,
                                startedAt = startedAt,
                                totalItems = total,
                                successfulItems = successCount.get(),
                                failedItems = failCount.get(),
                                status = PackStatus.CONVERTING,
                                currentStickerName = sticker.originalFileName,
                                stage = "Converting ${sticker.originalFormat.displayName}"
                            )
                        )
                        setProgress(
                            workDataOf(
                                KEY_COMPLETED to successCount.get(),
                                KEY_FAILED to failCount.get(),
                                KEY_TOTAL to total
                            )
                        )
                    }
                }
            }.awaitAll()
        }

        if (!settings.keepOriginalFiles && failCount.get() == 0) {
            storageManager.deleteOriginalFiles(packId)
        }

        val finalStatus = when {
            successCount.get() > 0 && failCount.get() == 0 -> PackStatus.READY
            successCount.get() > 0 -> PackStatus.PARTIAL
            else -> PackStatus.FAILED
        }

        packRepository.updatePackStatus(packId, null, finalStatus)
        packRepository.saveConversionJob(
            ConversionJob(
                id = jobId,
                packId = packId,
                startedAt = startedAt,
                completedAt = System.currentTimeMillis(),
                totalItems = total,
                successfulItems = successCount.get(),
                failedItems = failCount.get(),
                status = finalStatus,
                stage = if (finalStatus == PackStatus.FAILED) "Conversion failed" else "Conversion complete"
            )
        )

        return if (finalStatus == PackStatus.FAILED) Result.failure() else Result.success()
    }

    companion object {
        const val KEY_PACK_ID = "pack_id"
        const val KEY_COMPLETED = "completed"
        const val KEY_FAILED = "failed"
        const val KEY_TOTAL = "total"
    }
}
