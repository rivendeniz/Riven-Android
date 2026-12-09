package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.db.RivenDatabase
import com.example.data.local.db.dao.AccountDao
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.local.db.dao.DownloadQueueDao
import com.example.data.local.db.dao.InstalledModDao
import com.example.data.local.db.dao.ModpackInstanceDao
import com.example.data.local.db.dao.SavedServerDao
import com.example.data.local.db.dao.SettingDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideRivenDatabase(
        @ApplicationContext context: Context
    ): RivenDatabase = Room.databaseBuilder(
        context,
        RivenDatabase::class.java,
        "riven_launcher.db"
    ).fallbackToDestructiveMigration(dropAllTables = true).build()

    @Provides
    fun provideAccountDao(database: RivenDatabase): AccountDao = database.accountDao()

    @Provides
    fun provideSettingDao(database: RivenDatabase): SettingDao = database.settingDao()

    @Provides
    fun provideDownloadHistoryDao(database: RivenDatabase): DownloadHistoryDao =
        database.downloadHistoryDao()

    @Provides
    fun provideInstalledModDao(database: RivenDatabase): InstalledModDao =
        database.installedModDao()

    @Provides
    fun provideModpackInstanceDao(database: RivenDatabase): ModpackInstanceDao =
        database.modpackInstanceDao()

    @Provides
    fun provideDownloadQueueDao(database: RivenDatabase): DownloadQueueDao =
        database.downloadQueueDao()

    @Provides
    fun provideSavedServerDao(database: RivenDatabase): SavedServerDao =
        database.savedServerDao()
}
