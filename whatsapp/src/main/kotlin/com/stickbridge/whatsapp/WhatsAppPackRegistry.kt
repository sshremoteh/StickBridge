package com.stickbridge.whatsapp

import android.content.Context
import com.stickbridge.domain.model.Sticker
import com.stickbridge.domain.model.StickerFormat
import com.stickbridge.domain.model.StickerStatus
import com.stickbridge.domain.model.WhatsAppPack
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WhatsAppPackRegistry @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val registryFile: File
        get() = File(context.filesDir, "whatsapp_packs_registry.json")

    @Synchronized
    fun registerPacks(packs: List<WhatsAppPack>) {
        val existing = loadAll().associateBy { it.identifier }.toMutableMap()
        for (pack in packs) {
            existing[pack.identifier] = pack
        }
        saveAll(existing.values.toList())
    }

    @Synchronized
    fun loadAll(): List<WhatsAppPack> {
        val file = registryFile
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = JSONArray(file.readText())
            buildList {
                for (i in 0 until root.length()) {
                    val obj = root.getJSONObject(i)
                    val id = obj.getString("identifier")
                    val stickersArr = obj.getJSONArray("stickers")
                    val stickers = buildList {
                        for (j in 0 until stickersArr.length()) {
                            val s = stickersArr.getJSONObject(j)
                            add(
                                Sticker(
                                    id = s.getString("id"),
                                    packId = id,
                                    originalFileName = s.getString("fileName"),
                                    convertedFileName = s.getString("fileName"),
                                    convertedFilePath = s.getString("filePath"),
                                    outputFormat = if (obj.getBoolean("isAnimated")) StickerFormat.ANIMATED_WEBP else StickerFormat.STATIC_WEBP,
                                    emoji = s.optString("emoji", "\uD83D\uDE00"),
                                    isAnimated = obj.getBoolean("isAnimated"),
                                    status = StickerStatus.CONVERTED,
                                    isSelected = true,
                                    sortOrder = j
                                )
                            )
                        }
                    }
                    add(
                        WhatsAppPack(
                            identifier = id,
                            name = obj.getString("name"),
                            publisher = obj.getString("publisher"),
                            trayImagePath = obj.getString("trayImagePath"),
                            isAnimated = obj.getBoolean("isAnimated"),
                            stickers = stickers,
                            sourcePackId = obj.optString("sourcePackId", id)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun findPack(identifier: String): WhatsAppPack? =
        loadAll().firstOrNull { it.identifier == identifier }

    @Synchronized
    fun clear() {
        if (registryFile.exists()) registryFile.delete()
    }

    private fun saveAll(packs: List<WhatsAppPack>) {
        val arr = JSONArray()
        for (pack in packs) {
            val obj = JSONObject().apply {
                put("identifier", pack.identifier)
                put("name", pack.name)
                put("publisher", pack.publisher)
                put("trayImagePath", pack.trayImagePath)
                put("isAnimated", pack.isAnimated)
                put("sourcePackId", pack.sourcePackId)
                val sArr = JSONArray()
                for (s in pack.stickers) {
                    val fileName = s.convertedFileName ?: File(s.convertedFilePath ?: "").name
                    sArr.put(
                        JSONObject().apply {
                            put("id", s.id)
                            put("fileName", fileName)
                            put("filePath", s.convertedFilePath ?: "")
                            put("emoji", s.emoji)
                        }
                    )
                }
                put("stickers", sArr)
            }
            arr.put(obj)
        }
        registryFile.writeText(arr.toString())
    }
}
