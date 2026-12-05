package com.riven.amethyst.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.riven.amethyst.data.converter.Converters
import com.riven.amethyst.data.dao.AccountDao
import com.riven.amethyst.data.dao.InstanceDao
import com.riven.amethyst.data.dao.SettingsDao
import com.riven.amethyst.data.entity.AccountEntity
import com.riven.amethyst.data.entity.InstanceEntity
import com.riven.amethyst.data.entity.SettingsEntity

@Database(
    entities = [InstanceEntity::class, AccountEntity::class, SettingsEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun instanceDao(): InstanceDao
    abstract fun accountDao(): AccountDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "riven_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        fun clearInstance() {
            INSTANCE?.close()
            INSTANCE = null
        }
    }
}