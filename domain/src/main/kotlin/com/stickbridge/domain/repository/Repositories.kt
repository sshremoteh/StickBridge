package com.stickbridge.domain.repository

import com.stickbridge.domain.model.AppSettings
import com.stickbridge.domain.model.ConversionJob
import com.stickbridge.domain.model.ConversionQuality
import com.stickbridge.domain.model.PackStatus
import com.stickbridge.domain.model.Sticker
import com.stickbridge.domain.model.StickerPack
import com.stickbridge.domain.model.StickerPackWithStickers
import com.stickbridge.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface StickerPackRepository {
    fun observeAllPacks(): Flow<List<StickerPack>>
    fun observePackWithStickers(packId: String): Flow<StickerPackWithStickers?>
    fun observeLatestConversionJob(packId: String): Flow<ConversionJob?>
    suspend fun getPackWithStickers(packId: String): StickerPackWithStickers?
    suspend fun savePack(pack: StickerPack)
    suspend fun saveStickers(stickers: List<Sticker>)
    suspend fun updateSticker(sticker: Sticker)
    suspend fun updateStickerSelection(stickerId: String, isSelected: Boolean)
    suspend fun updateAllStickersSelection(packId: String, isSelected: Boolean)
    suspend fun updatePackMetadata(packId: String, displayName: String, publisher: String, thumbnailPath: String?)
    suspend fun updatePackStatus(packId: String, importStatus: PackStatus?, conversionStatus: PackStatus?)
    suspend fun saveConversionJob(job: ConversionJob)
    suspend fun deletePack(packId: String)
    suspend fun clearHistory()
}

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun getSettings(): AppSettings
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setLanguage(language: String)
    suspend fun setDefaultPublisher(publisher: String)
    suspend fun setConversionQuality(quality: ConversionQuality)
    suspend fun setMaxParallelOperations(count: Int)
    suspend fun setKeepOriginalFiles(keep: Boolean)
    suspend fun setTelegramBotToken(token: String)
}
