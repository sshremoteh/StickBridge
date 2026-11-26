package com.stickbridge.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StickerPackDao {
    @Query("SELECT * FROM sticker_packs ORDER BY createdAt DESC")
    fun observeAllPacks(): Flow<List<StickerPackEntity>>

    @Query("SELECT * FROM sticker_packs WHERE id = :packId")
    fun observePack(packId: String): Flow<StickerPackEntity?>

    @Query("SELECT * FROM sticker_packs WHERE id = :packId")
    suspend fun getPack(packId: String): StickerPackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPack(pack: StickerPackEntity)

    @Query("UPDATE sticker_packs SET displayName = :displayName, publisher = :publisher, thumbnailPath = :thumbnailPath WHERE id = :packId")
    suspend fun updateMetadata(packId: String, displayName: String, publisher: String, thumbnailPath: String?)

    @Query("UPDATE sticker_packs SET importStatus = COALESCE(:importStatus, importStatus), conversionStatus = COALESCE(:conversionStatus, conversionStatus) WHERE id = :packId")
    suspend fun updateStatuses(packId: String, importStatus: String?, conversionStatus: String?)

    @Query("DELETE FROM sticker_packs WHERE id = :packId")
    suspend fun deletePack(packId: String)

    @Query("DELETE FROM sticker_packs")
    suspend fun deleteAllPacks()
}

@Dao
interface StickerDao {
    @Query("SELECT * FROM stickers WHERE packId = :packId ORDER BY sortOrder ASC")
    fun observeStickersForPack(packId: String): Flow<List<StickerEntity>>

    @Query("SELECT * FROM stickers WHERE packId = :packId ORDER BY sortOrder ASC")
    suspend fun getStickersForPack(packId: String): List<StickerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStickers(stickers: List<StickerEntity>)

    @Update
    suspend fun updateSticker(sticker: StickerEntity)

    @Query("UPDATE stickers SET isSelected = :isSelected WHERE id = :stickerId")
    suspend fun updateSelection(stickerId: String, isSelected: Boolean)

    @Query("UPDATE stickers SET isSelected = :isSelected WHERE packId = :packId")
    suspend fun updateAllSelection(packId: String, isSelected: Boolean)
}

@Dao
interface ConversionDao {
    @Query("SELECT * FROM conversions WHERE packId = :packId ORDER BY startedAt DESC LIMIT 1")
    fun observeLatestForPack(packId: String): Flow<ConversionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversion(conversion: ConversionEntity)
}
