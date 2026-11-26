package com.stickbridge.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sticker_packs")
data class StickerPackEntity(
    @PrimaryKey val id: String,
    val originalName: String,
    val displayName: String,
    val publisher: String,
    val thumbnailPath: String? = null,
    val createdAt: Long,
    val totalStickers: Int,
    val conversionStatus: String,
    val importStatus: String,
    val isAnimatedPack: Boolean = false
)

@Entity(
    tableName = "stickers",
    foreignKeys = [
        ForeignKey(
            entity = StickerPackEntity::class,
            parentColumns = ["id"],
            childColumns = ["packId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("packId")]
)
data class StickerEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val telegramFileId: String = "",
    val originalFileName: String,
    val convertedFileName: String? = null,
    val originalFilePath: String? = null,
    val convertedFilePath: String? = null,
    val originalFormat: String,
    val outputFormat: String? = null,
    val fileSize: Long = 0L,
    val convertedSize: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val duration: Long = 0L,
    val emoji: String = "\uD83D\uDE00",
    val isAnimated: Boolean = false,
    val conversionStatus: String,
    val isSelected: Boolean = true,
    val errorMessage: String? = null,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "conversions",
    foreignKeys = [
        ForeignKey(
            entity = StickerPackEntity::class,
            parentColumns = ["id"],
            childColumns = ["packId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("packId")]
)
data class ConversionEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val startedAt: Long,
    val completedAt: Long? = null,
    val totalItems: Int,
    val successfulItems: Int = 0,
    val failedItems: Int = 0,
    val status: String,
    val currentStickerName: String? = null,
    val stage: String = ""
)
