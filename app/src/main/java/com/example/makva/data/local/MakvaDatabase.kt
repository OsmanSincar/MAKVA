package com.example.makva.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CardEntity::class,
        TopicEntity::class,
        UserProgressEntity::class,
        DailyStatEntity::class,
        BadgeEntity::class
    ],
    version = 8, // Yeni externalId ve optionsJson alanları için 7 yapıldı
    exportSchema = false
)
abstract class MakvaDatabase : RoomDatabase() {

    abstract fun makvaDao(): MakvaDao

    companion object {
        @Volatile
        private var INSTANCE: MakvaDatabase? = null

        fun getDatabase(context: Context): MakvaDatabase {
            val appContext = context.applicationContext
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    appContext,
                    MakvaDatabase::class.java,
                    "makva_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}