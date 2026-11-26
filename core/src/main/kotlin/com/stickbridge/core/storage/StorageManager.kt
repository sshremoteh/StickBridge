package com.stickbridge.core.storage

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StorageManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val packsRoot: File
        get() = File(context.filesDir, "packs").apply { mkdirs() }

    private val tempRoot: File
        get() = File(context.cacheDir, "tmp").apply { mkdirs() }

    fun packDir(packId: String): File {
        val safeId = sanitizeSegment(packId)
        return File(packsRoot, safeId).apply { mkdirs() }
    }

    fun originalsDir(packId: String): File =
        File(packDir(packId), "originals").apply { mkdirs() }

    fun convertedDir(packId: String): File =
        File(packDir(packId), "converted").apply { mkdirs() }

    fun trayDir(packId: String): File =
        File(packDir(packId), "tray").apply { mkdirs() }

    fun createTempFile(prefix: String, suffix: String): File =
        File.createTempFile(sanitizeSegment(prefix), suffix, tempRoot)

    fun resolveSafeFile(parentDir: File, fileName: String): File {
        val safeName = sanitizeSegment(fileName)
        val candidate = File(parentDir, safeName)
        require(candidate.canonicalPath.startsWith(parentDir.canonicalPath)) {
            "Unsafe path traversal attempt: $fileName"
        }
        return candidate
    }

    fun deletePackFiles(packId: String) {
        packDir(packId).deleteRecursively()
    }

    fun deleteOriginalFiles(packId: String) {
        originalsDir(packId).deleteRecursively()
    }

    fun clearCache(): Long {
        val freed = calculateDirSize(tempRoot) + calculateDirSize(context.cacheDir)
        tempRoot.deleteRecursively()
        tempRoot.mkdirs()
        return freed
    }

    fun getCacheSizeBytes(): Long = calculateDirSize(context.cacheDir)

    fun getPacksStorageSizeBytes(): Long = calculateDirSize(packsRoot)

    private fun calculateDirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    companion object {
        fun sanitizeSegment(raw: String): String {
            val cleaned = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            return cleaned.take(120).ifEmpty { "item" }
        }
    }
}
