package com.stickbridge.data.repository

import com.stickbridge.core.storage.StorageManager
import com.stickbridge.data.local.ConversionDao
import com.stickbridge.data.local.ConversionEntity
import com.stickbridge.data.local.SettingsDataStore
import com.stickbridge.data.local.StickerDao
import com.stickbridge.data.local.StickerEntity
import com.stickbridge.data.local.StickerPackDao
import com.stickbridge.data.local.StickerPackEntity
import com.stickbridge.domain.model.AppSettings
import com.stickbridge.domain.model.ConversionJob
import com.stickbridge.domain.model.ConversionQuality
import com.stickbridge.domain.model.PackStatus
import com.stickbridge.domain.model.Sticker
import com.stickbridge.domain.model.StickerFormat
import com.stickbridge.domain.model.StickerPack
import com.stickbridge.domain.model.StickerPackWithStickers
import com.stickbridge.domain.model.StickerStatus
import com.stickbridge.domain.model.ThemeMode
import com.stickbridge.domain.repository.SettingsRepository
import com.stickbridge.domain.repository.StickerPackRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StickerPackRepositoryImpl @Inject constructor(
    private val packDao: StickerPackDao,
    private val stickerDao: StickerDao,
    private val conversionDao: ConversionDao,
    private val storageManager: StorageManager
) : StickerPackRepository {

    override fun observeAllPacks(): Flow<List<StickerPack>> =
        packDao.observeAllPacks().map { list -> list.map { it.toDomain() } }

    override fun observePackWithStickers(packId: String): Flow<StickerPackWithStickers?> =
        combine(
            packDao.observePack(packId),
            stickerDao.observeStickersForPack(packId)
        ) { pack, stickers ->
            pack?.let { StickerPackWithStickers(it.toDomain(), stickers.map { s -> s.toDomain() }) }
        }

    override fun observeLatestConversionJob(packId: String): Flow<ConversionJob?> =
        conversionDao.observeLatestForPack(packId).map { it?.toDomain() }

    override suspend fun getPackWithStickers(packId: String): StickerPackWithStickers? {
        val pack = packDao.getPack(packId) ?: return null
        val stickers = stickerDao.getStickersForPack(packId)
        return StickerPackWithStickers(pack.toDomain(), stickers.map { it.toDomain() })
    }

    override suspend fun savePack(pack: StickerPack) {
        packDao.upsertPack(pack.toEntity())
    }

    override suspend fun saveStickers(stickers: List<Sticker>) {
        stickerDao.upsertStickers(stickers.map { it.toEntity() })
    }

    override suspend fun updateSticker(sticker: Sticker) {
        stickerDao.updateSticker(sticker.toEntity())
    }

    override suspend fun updateStickerSelection(stickerId: String, isSelected: Boolean) {
        stickerDao.updateSelection(stickerId, isSelected)
    }

    override suspend fun updateAllStickersSelection(packId: String, isSelected: Boolean) {
        stickerDao.updateAllSelection(packId, isSelected)
    }

    override suspend fun updatePackMetadata(
        packId: String,
        displayName: String,
        publisher: String,
        thumbnailPath: String?
    ) {
        packDao.updateMetadata(packId, displayName, publisher, thumbnailPath)
    }

    override suspend fun updatePackStatus(
        packId: String,
        importStatus: PackStatus?,
        conversionStatus: PackStatus?
    ) {
        packDao.updateStatuses(packId, importStatus?.name, conversionStatus?.name)
    }

    override suspend fun saveConversionJob(job: ConversionJob) {
        conversionDao.upsertConversion(job.toEntity())
    }

    override suspend fun deletePack(packId: String) {
        packDao.deletePack(packId)
        storageManager.deletePackFiles(packId)
    }

    override suspend fun clearHistory() {
        packDao.deleteAllPacks()
    }
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: SettingsDataStore
) : SettingsRepository {
    override fun observeSettings(): Flow<AppSettings> = dataStore.settingsFlow
    override suspend fun getSettings(): AppSettings = dataStore.getSettings()
    override suspend fun setThemeMode(mode: ThemeMode) = dataStore.setThemeMode(mode)
    override suspend fun setLanguage(language: String) = dataStore.setLanguage(language)
    override suspend fun setDefaultPublisher(publisher: String) = dataStore.setDefaultPublisher(publisher)
    override suspend fun setConversionQuality(quality: ConversionQuality) = dataStore.setConversionQuality(quality)
    override suspend fun setMaxParallelOperations(count: Int) = dataStore.setMaxParallelOperations(count)
    override suspend fun setKeepOriginalFiles(keep: Boolean) = dataStore.setKeepOriginalFiles(keep)
    override suspend fun setTelegramBotToken(token: String) = dataStore.setTelegramBotToken(token)
}

private fun StickerPackEntity.toDomain() = StickerPack(
    id = id,
    originalName = originalName,
    displayName = displayName,
    publisher = publisher,
    thumbnailPath = thumbnailPath,
    createdAt = createdAt,
    totalStickers = totalStickers,
    conversionStatus = runCatching { PackStatus.valueOf(conversionStatus) }.getOrDefault(PackStatus.IMPORTED),
    importStatus = runCatching { PackStatus.valueOf(importStatus) }.getOrDefault(PackStatus.IMPORTED),
    isAnimatedPack = isAnimatedPack
)

private fun StickerPack.toEntity() = StickerPackEntity(
    id = id,
    originalName = originalName,
    displayName = displayName,
    publisher = publisher,
    thumbnailPath = thumbnailPath,
    createdAt = createdAt,
    totalStickers = totalStickers,
    conversionStatus = conversionStatus.name,
    importStatus = importStatus.name,
    isAnimatedPack = isAnimatedPack
)

private fun StickerEntity.toDomain() = Sticker(
    id = id,
    packId = packId,
    telegramFileId = telegramFileId,
    originalFileName = originalFileName,
    convertedFileName = convertedFileName,
    originalFilePath = originalFilePath,
    convertedFilePath = convertedFilePath,
    originalFormat = runCatching { StickerFormat.valueOf(originalFormat) }.getOrDefault(StickerFormat.UNKNOWN),
    outputFormat = outputFormat?.let { runCatching { StickerFormat.valueOf(it) }.getOrNull() },
    fileSize = fileSize,
    convertedSize = convertedSize,
    width = width,
    height = height,
    durationMs = duration,
    emoji = emoji,
    isAnimated = isAnimated,
    status = runCatching { StickerStatus.valueOf(conversionStatus) }.getOrDefault(StickerStatus.PENDING),
    isSelected = isSelected,
    errorMessage = errorMessage,
    sortOrder = sortOrder
)

private fun Sticker.toEntity() = StickerEntity(
    id = id,
    packId = packId,
    telegramFileId = telegramFileId,
    originalFileName = originalFileName,
    convertedFileName = convertedFileName,
    originalFilePath = originalFilePath,
    convertedFilePath = convertedFilePath,
    originalFormat = originalFormat.name,
    outputFormat = outputFormat?.name,
    fileSize = fileSize,
    convertedSize = convertedSize,
    width = width,
    height = height,
    duration = durationMs,
    emoji = emoji,
    isAnimated = isAnimated,
    conversionStatus = status.name,
    isSelected = isSelected,
    errorMessage = errorMessage,
    sortOrder = sortOrder
)

private fun ConversionEntity.toDomain() = ConversionJob(
    id = id,
    packId = packId,
    startedAt = startedAt,
    completedAt = completedAt,
    totalItems = totalItems,
    successfulItems = successfulItems,
    failedItems = failedItems,
    status = runCatching { PackStatus.valueOf(status) }.getOrDefault(PackStatus.CONVERTING),
    currentStickerName = currentStickerName,
    stage = stage
)

private fun ConversionJob.toEntity() = ConversionEntity(
    id = id,
    packId = packId,
    startedAt = startedAt,
    completedAt = completedAt,
    totalItems = totalItems,
    successfulItems = successfulItems,
    failedItems = failedItems,
    status = status.name,
    currentStickerName = currentStickerName,
    stage = stage
)
