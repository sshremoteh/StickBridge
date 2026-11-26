package com.stickbridge.app

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.stickbridge.app.worker.ConvertPackWorker
import com.stickbridge.core.storage.StorageManager
import com.stickbridge.domain.converter.MediaConverter
import com.stickbridge.domain.model.PackSplitResultInfo
import com.stickbridge.domain.model.PackStatus
import com.stickbridge.domain.model.WhatsAppPack
import com.stickbridge.domain.repository.SettingsRepository
import com.stickbridge.domain.repository.StickerPackRepository
import com.stickbridge.domain.telegram.ImportProgress
import com.stickbridge.domain.telegram.TelegramImporter
import com.stickbridge.domain.usecase.StickBridgeActions
import com.stickbridge.domain.whatsapp.PackSplitter
import com.stickbridge.whatsapp.WhatsAppLauncher
import com.stickbridge.whatsapp.WhatsAppPackRegistry
import com.stickbridge.whatsapp.WhatsAppTarget
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StickBridgeActionsImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val telegramImporter: TelegramImporter,
    private val packRepository: StickerPackRepository,
    private val settingsRepository: SettingsRepository,
    private val mediaConverter: MediaConverter,
    private val storageManager: StorageManager,
    private val whatsAppLauncher: WhatsAppLauncher,
    private val whatsAppPackRegistry: WhatsAppPackRegistry
) : StickBridgeActions {

    override fun startImport(urlOrShortName: String): Flow<ImportProgress> = kotlinx.coroutines.flow.flow {
        val settings = settingsRepository.getSettings()
        telegramImporter.importPack(
            urlOrShortName = urlOrShortName,
            botToken = settings.telegramBotToken,
            defaultPublisher = settings.defaultPublisher,
            maxParallelDownloads = settings.maxParallelOperations
        ).onEach { progress ->
            if (progress is ImportProgress.Completed) {
                packRepository.savePack(progress.pack)
                packRepository.saveStickers(progress.stickers)
            }
        }.collect { emit(it) }
    }

    override suspend fun startConversion(packId: String) {
        val request = OneTimeWorkRequestBuilder<ConvertPackWorker>()
            .setInputData(workDataOf(ConvertPackWorker.KEY_PACK_ID to packId))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("convert_$packId", ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancelConversion(packId: String) {
        WorkManager.getInstance(context).cancelUniqueWork("convert_$packId")
    }

    override suspend fun buildWhatsAppPacks(packId: String): PackSplitResultInfo {
        val data = packRepository.getPackWithStickers(packId)
            ?: return PackSplitResultInfo(emptyList(), 0, 0)

        val trayDir = storageManager.trayDir(packId)
        val split = PackSplitter.split(
            sourcePack = data.pack,
            stickers = data.stickers,
            trayIconPathForPack = { identifier, firstSticker ->
                File(trayDir, "${identifier}_tray.webp").absolutePath
            }
        )

        // Generate real 96x96 tray icons for each split pack
        for (waPack in split.validPacks) {
            val trayOut = File(waPack.trayImagePath)
            if (!trayOut.exists() || trayOut.length() == 0L) {
                val sourcePath = data.pack.thumbnailPath
                    ?.takeIf { it.endsWith(".webp", ignoreCase = true) && File(it).exists() }
                    ?: waPack.stickers.firstOrNull()?.convertedFilePath
                if (sourcePath != null) {
                    mediaConverter.generateTrayIcon(File(sourcePath), trayOut)
                }
            }
        }

        whatsAppPackRegistry.registerPacks(split.validPacks)

        return PackSplitResultInfo(
            validPacks = split.validPacks,
            excludedStaticCount = split.excludedUnderMinimumStatic.size,
            excludedAnimatedCount = split.excludedUnderMinimumAnimated.size
        )
    }

    override suspend fun launchWhatsAppImport(pack: WhatsAppPack, targetPackage: String?): Boolean {
        val target = WhatsAppTarget.entries.firstOrNull { it.packageName == targetPackage }
        val intent = whatsAppLauncher.buildImportIntent(pack, target)
        return runCatching {
            context.startActivity(intent)
            packRepository.updatePackStatus(pack.sourcePackId, null, PackStatus.IMPORTED_TO_WHATSAPP)
            true
        }.getOrDefault(false)
    }

    override fun getInstalledWhatsAppPackages(): List<Pair<String, String>> =
        whatsAppLauncher.getInstalledTargets().map { it.packageName to it.label }

    override fun getCacheSizeBytes(): Long = storageManager.getCacheSizeBytes()

    override fun clearCache(): Long = storageManager.clearCache()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindingsModule {
    @Binds
    @Singleton
    abstract fun bindStickBridgeActions(impl: StickBridgeActionsImpl): StickBridgeActions
}
