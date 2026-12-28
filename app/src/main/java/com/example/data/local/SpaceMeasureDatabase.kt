package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RoomSessionEntity::class,
        RoomSnapshotEntity::class,
        RoomFurnitureEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SpaceMeasureDatabase : RoomDatabase() {
    abstract fun roomDao(): RoomDao

    companion object {
        @Volatile
        private var instance: SpaceMeasureDatabase? = null

        fun getInstance(context: Context): SpaceMeasureDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpaceMeasureDatabase::class.java,
                    "spacemeasure.db",
                ).build().also { instance = it }
            }
        }
    }
}
