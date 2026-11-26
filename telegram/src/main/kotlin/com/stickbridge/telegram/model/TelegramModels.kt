package com.stickbridge.telegram.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TelegramResponse<T>(
    val ok: Boolean,
    val result: T? = null,
    @SerialName("error_code") val errorCode: Int? = null,
    val description: String? = null,
    val parameters: TelegramResponseParameters? = null
)

@Serializable
data class TelegramResponseParameters(
    @SerialName("retry_after") val retryAfter: Int? = null
)

@Serializable
data class TgStickerSet(
    val name: String,
    val title: String,
    @SerialName("sticker_type") val stickerType: String = "regular",
    val stickers: List<TgSticker> = emptyList(),
    val thumbnail: TgPhotoSize? = null
)

@Serializable
data class TgSticker(
    @SerialName("file_id") val fileId: String,
    @SerialName("file_unique_id") val fileUniqueId: String,
    val type: String = "regular",
    val width: Int = 512,
    val height: Int = 512,
    @SerialName("is_animated") val isAnimated: Boolean = false,
    @SerialName("is_video") val isVideo: Boolean = false,
    val emoji: String? = null,
    val thumbnail: TgPhotoSize? = null,
    @SerialName("file_size") val fileSize: Long? = null
)

@Serializable
data class TgPhotoSize(
    @SerialName("file_id") val fileId: String,
    @SerialName("file_unique_id") val fileUniqueId: String,
    val width: Int = 0,
    val height: Int = 0,
    @SerialName("file_size") val fileSize: Long? = null
)

@Serializable
data class TgFile(
    @SerialName("file_id") val fileId: String,
    @SerialName("file_unique_id") val fileUniqueId: String,
    @SerialName("file_size") val fileSize: Long? = null,
    @SerialName("file_path") val filePath: String? = null
)
