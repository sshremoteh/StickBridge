package com.stickbridge.domain.usecase

import com.stickbridge.domain.model.PackSplitResultInfo
import com.stickbridge.domain.model.WhatsAppPack
import kotlinx.coroutines.flow.Flow

interface StickBridgeActions {
    fun startImport(urlOrShortName: String): Flow<com.stickbridge.domain.telegram.ImportProgress>
    suspend fun startConversion(packId: String)
    fun cancelConversion(packId: String)
    suspend fun buildWhatsAppPacks(packId: String): PackSplitResultInfo
    suspend fun launchWhatsAppImport(pack: WhatsAppPack, targetPackage: String?): Boolean
    fun getInstalledWhatsAppPackages(): List<Pair<String, String>>
    fun getCacheSizeBytes(): Long
    fun clearCache(): Long
}
