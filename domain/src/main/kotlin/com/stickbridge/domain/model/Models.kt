package com.stickbridge.domain.model

data class Sticker(
    val id: String,
    val packId: String,
    val telegramFileId: String = "",
    val originalFileName: String,
    val convertedFileName: String? = null,
    val originalFilePath: String? = null,
    val convertedFilePath: String? = null,
    val originalFormat: StickerFormat = StickerFormat.UNKNOWN,
    val outputFormat: StickerFormat? = null,
    val fileSize: Long = 0L,
    val convertedSize: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val emoji: String = "\uD83D\uDE00",
    val isAnimated: Boolean = false,
    val status: StickerStatus = StickerStatus.PENDING,
    val isSelected: Boolean = true,
    val errorMessage: String? = null,
    val sortOrder: Int = 0
)

data class StickerPack(
    val id: String,
    val originalName: String,
    val displayName: String,
    val publisher: String,
    val thumbnailPath: String? = null,
    val createdAt: Long,
    val totalStickers: Int,
    val conversionStatus: PackStatus = PackStatus.IMPORTING,
    val importStatus: PackStatus = PackStatus.IMPORTING,
    val isAnimatedPack: Boolean = false
)

data class StickerPackWithStickers(
    val pack: StickerPack,
    val stickers: List<Sticker>
)

data class ConversionJob(
    val id: String,
    val packId: String,
    val startedAt: Long,
    val completedAt: Long? = null,
    val totalItems: Int,
    val successfulItems: Int = 0,
    val failedItems: Int = 0,
    val status: PackStatus = PackStatus.CONVERTING,
    val currentStickerName: String? = null,
    val stage: String = ""
)

data class WhatsAppPack(
    val identifier: String,
    val name: String,
    val publisher: String,
    val trayImagePath: String,
    val isAnimated: Boolean,
    val stickers: List<Sticker>,
    val sourcePackId: String
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: String = "system",
    val defaultPublisher: String = "StickBridge",
    val conversionQuality: ConversionQuality = ConversionQuality.BALANCED,
    val maxParallelOperations: Int = 3,
    val keepOriginalFiles: Boolean = false,
    val telegramBotToken: String = ""
)
