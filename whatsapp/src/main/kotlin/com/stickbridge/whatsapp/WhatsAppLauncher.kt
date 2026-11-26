package com.stickbridge.whatsapp

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.stickbridge.domain.model.WhatsAppPack
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class WhatsAppTarget(val packageName: String, val label: String) {
    STANDARD("com.whatsapp", "WhatsApp"),
    BUSINESS("com.whatsapp.w4b", "WhatsApp Business")
}

@Singleton
class WhatsAppLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val registry: WhatsAppPackRegistry
) {
    fun getInstalledTargets(): List<WhatsAppTarget> =
        WhatsAppTarget.entries.filter { isPackageInstalled(it.packageName) }

    fun buildImportIntent(pack: WhatsAppPack, target: WhatsAppTarget? = null): Intent {
        registry.registerPacks(listOf(pack))
        val authority = "${context.packageName}.stickercontentprovider"
        return Intent(ACTION_ENABLE_STICKER_PACK).apply {
            putExtra(EXTRA_STICKER_PACK_ID, pack.identifier)
            putExtra(EXTRA_STICKER_PACK_AUTHORITY, authority)
            putExtra(EXTRA_STICKER_PACK_NAME, pack.name)
            if (target != null) {
                setPackage(target.packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun isPackageInstalled(pkg: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
        true
    }.getOrDefault(false)

    companion object {
        const val ACTION_ENABLE_STICKER_PACK = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
        const val EXTRA_STICKER_PACK_ID = "sticker_pack_id"
        const val EXTRA_STICKER_PACK_AUTHORITY = "sticker_pack_authority"
        const val EXTRA_STICKER_PACK_NAME = "sticker_pack_name"
    }
}
