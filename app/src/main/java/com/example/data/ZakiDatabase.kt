package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CommandLogEntity::class, CustomShortcutEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ZakiDatabase : RoomDatabase() {
    abstract fun zakiDao(): ZakiDao

    companion object {
        @Volatile
        private var INSTANCE: ZakiDatabase? = null

        fun getInstance(context: Context): ZakiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZakiDatabase::class.java,
                    "zaki_local_assistant.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
