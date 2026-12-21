package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.CustomThemeEntity
import com.example.data.model.PinboardItem

@Database(
    entities = [PinboardItem::class, CustomThemeEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KeyCraftDatabase : RoomDatabase() {
    abstract fun keyCraftDao(): KeyCraftDao

    companion object {
        @Volatile
        private var instance: KeyCraftDatabase? = null

        fun getInstance(context: Context): KeyCraftDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KeyCraftDatabase::class.java,
                    "keycraft_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
