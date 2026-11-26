package com.stickbridge.whatsapp.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.stickbridge.whatsapp.WhatsAppPackRegistry
import java.io.File
import java.io.FileNotFoundException

class StickerContentProvider : ContentProvider() {

    private lateinit var uriMatcher: UriMatcher
    private lateinit var authority: String

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        authority = "${ctx.packageName}.stickercontentprovider"
        uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(authority, METADATA, CODE_METADATA)
            addURI(authority, "$METADATA/*", CODE_METADATA_ITEM)
            addURI(authority, "$STICKERS/*", CODE_STICKERS)
            addURI(authority, "$STICKERS_ASSET/*/*", CODE_STICKERS_ASSET)
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val ctx = context ?: return null
        val registry = WhatsAppPackRegistry(ctx)
        return when (uriMatcher.match(uri)) {
            CODE_METADATA -> buildPackCursor(registry.loadAll())
            CODE_METADATA_ITEM -> {
                val id = uri.lastPathSegment ?: return null
                val pack = registry.findPack(id) ?: return buildPackCursor(emptyList())
                buildPackCursor(listOf(pack))
            }
            CODE_STICKERS -> {
                val id = uri.lastPathSegment ?: return null
                val pack = registry.findPack(id)
                buildStickersCursor(pack?.stickers.orEmpty())
            }
            else -> throw IllegalArgumentException("Unknown URI: $uri")
        }
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (uriMatcher.match(uri) != CODE_STICKERS_ASSET) {
            throw FileNotFoundException("Unsupported URI: $uri")
        }
        val segments = uri.pathSegments
        if (segments.size < 3) throw FileNotFoundException("Invalid asset URI: $uri")
        val packId = segments[segments.size - 2]
        val fileName = segments[segments.size - 1]

        val ctx = context ?: throw FileNotFoundException("Missing context")
        val pack = WhatsAppPackRegistry(ctx).findPack(packId)
            ?: throw FileNotFoundException("Pack not found: $packId")

        val trayFile = File(pack.trayImagePath)
        val targetFile = if (fileName == trayFile.name || fileName == "tray.png" || fileName == "tray.webp") {
            trayFile
        } else {
            val sticker = pack.stickers.firstOrNull {
                val name = it.convertedFileName ?: File(it.convertedFilePath ?: "").name
                name == fileName
            } ?: throw FileNotFoundException("Sticker not found: $fileName")
            File(sticker.convertedFilePath ?: throw FileNotFoundException("Missing file path"))
        }

        if (!targetFile.exists()) {
            throw FileNotFoundException("File does not exist: ${targetFile.absolutePath}")
        }

        val pfd = ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    }

    override fun getType(uri: Uri): String? = when (uriMatcher.match(uri)) {
        CODE_METADATA -> "vnd.android.cursor.dir/vnd.$authority.$METADATA"
        CODE_METADATA_ITEM -> "vnd.android.cursor.item/vnd.$authority.$METADATA"
        CODE_STICKERS -> "vnd.android.cursor.dir/vnd.$authority.$STICKERS"
        CODE_STICKERS_ASSET -> {
            val name = uri.lastPathSegment.orEmpty().lowercase()
            if (name.endsWith(".png")) "image/png" else "image/webp"
        }
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private fun buildPackCursor(packs: List<com.stickbridge.domain.model.WhatsAppPack>): Cursor {
        val cursor = MatrixCursor(PACK_COLUMNS)
        for (pack in packs) {
            val trayName = File(pack.trayImagePath).name.ifEmpty { "tray.png" }
            cursor.addRow(
                arrayOf<Any?>(
                    pack.identifier,
                    pack.name,
                    pack.publisher,
                    trayName,
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "1",
                    0,
                    if (pack.isAnimated) 1 else 0
                )
            )
        }
        return cursor
    }

    private fun buildStickersCursor(stickers: List<com.stickbridge.domain.model.Sticker>): Cursor {
        val cursor = MatrixCursor(STICKER_COLUMNS)
        for (sticker in stickers) {
            val fileName = sticker.convertedFileName ?: File(sticker.convertedFilePath ?: "").name
            cursor.addRow(arrayOf<Any?>(fileName, sticker.emoji))
        }
        return cursor
    }

    companion object {
        private const val METADATA = "metadata"
        private const val STICKERS = "stickers"
        private const val STICKERS_ASSET = "stickers_asset"

        private const val CODE_METADATA = 1
        private const val CODE_METADATA_ITEM = 2
        private const val CODE_STICKERS = 3
        private const val CODE_STICKERS_ASSET = 4

        private val PACK_COLUMNS = arrayOf(
            "sticker_pack_identifier",
            "sticker_pack_name",
            "sticker_pack_publisher",
            "sticker_pack_tray_image",
            "android_play_store_link",
            "ios_app_download_link",
            "sticker_pack_publisher_email",
            "sticker_pack_publisher_website",
            "sticker_pack_privacy_policy_website",
            "sticker_pack_license_agreement_website",
            "image_data_version",
            "avoid_cache",
            "animated_sticker_pack"
        )

        private val STICKER_COLUMNS = arrayOf(
            "sticker_file_name",
            "sticker_emoji"
        )
    }
}
