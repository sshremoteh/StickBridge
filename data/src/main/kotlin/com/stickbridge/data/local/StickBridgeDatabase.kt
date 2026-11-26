package com.stickbridge.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        StickerPackEntity::class,
        StickerEntity::class,
        ConversionEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class StickBridgeDatabase : RoomDatabase() {
    abstract fun stickerPackDao(): StickerPackDao
    abstract fun stickerDao(): StickerDao
    abstract fun conversionDao(): ConversionDao
}
