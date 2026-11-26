package com.stickbridge.telegram

import com.stickbridge.telegram.model.TelegramResponse
import com.stickbridge.telegram.model.TgFile
import com.stickbridge.telegram.model.TgStickerSet
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

class TelegramApiException(
    val code: Int,
    override val message: String,
    val retryAfterSeconds: Int? = null
) : Exception(message)

@Singleton
class TelegramBotApiClient @Inject constructor(
    private val httpClient: HttpClient
) {
    private val baseUrl = "https://api.telegram.org"

    suspend fun getStickerSet(botToken: String, name: String): TgStickerSet {
        return withRetry {
            val response: TelegramResponse<TgStickerSet> = httpClient.get("$baseUrl/bot$botToken/getStickerSet") {
                parameter("name", name)
            }.body()
            if (!response.ok || response.result == null) {
                throw TelegramApiException(
                    code = response.errorCode ?: 500,
                    message = response.description ?: "Telegram API error",
                    retryAfterSeconds = response.parameters?.retryAfter
                )
            }
            response.result
        }
    }

    suspend fun getFile(botToken: String, fileId: String): TgFile {
        return withRetry {
            val response: TelegramResponse<TgFile> = httpClient.get("$baseUrl/bot$botToken/getFile") {
                parameter("file_id", fileId)
            }.body()
            if (!response.ok || response.result == null) {
                throw TelegramApiException(
                    code = response.errorCode ?: 500,
                    message = response.description ?: "Failed to resolve Telegram file",
                    retryAfterSeconds = response.parameters?.retryAfter
                )
            }
            response.result
        }
    }

    suspend fun downloadFile(
        botToken: String,
        telegramFilePath: String,
        destination: File,
        maxBytes: Long = 20L * 1024L * 1024L
    ) {
        val safePath = sanitizeTelegramFilePath(telegramFilePath)
        val url = "$baseUrl/file/bot$botToken/$safePath"
        withRetry {
            val tempFile = File(destination.parentFile, "${destination.name}.part")
            try {
                httpClient.prepareGet(url).execute { response ->
                    if (!response.status.isSuccess()) {
                        throw TelegramApiException(response.status.value, "HTTP ${response.status.value} downloading file")
                    }
                    val channel = response.bodyAsChannel()
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    FileOutputStream(tempFile).use { out ->
                        while (!channel.isClosedForRead) {
                            val read = channel.readAvailable(buffer, 0, buffer.size)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) {
                                throw TelegramApiException(413, "File exceeds maximum allowed size ($maxBytes bytes)")
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                }
                if (destination.exists()) destination.delete()
                if (!tempFile.renameTo(destination)) {
                    tempFile.copyTo(destination, overwrite = true)
                    tempFile.delete()
                }
            } finally {
                if (tempFile.exists()) tempFile.delete()
            }
        }
    }

    private fun sanitizeTelegramFilePath(path: String): String {
        require(!path.contains("..") && !path.startsWith("/") && !path.contains("://")) {
            "Invalid Telegram file_path: $path"
        }
        return path.trimStart('/')
    }

    private suspend fun <T> withRetry(maxAttempts: Int = 3, block: suspend () -> T): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: TelegramApiException) {
                attempt++
                if (e.code == 429 && attempt < maxAttempts) {
                    val waitSec = (e.retryAfterSeconds ?: 2).coerceIn(1, 30)
                    delay(waitSec * 1000L)
                    continue
                }
                throw e
            }
        }
    }
}
