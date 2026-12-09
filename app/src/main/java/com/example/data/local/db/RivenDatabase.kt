package com.example.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.data.local.db.dao.AccountDao
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.local.db.dao.DownloadQueueDao
import com.example.data.local.db.dao.InstalledModDao
import com.example.data.local.db.dao.ModpackInstanceDao
import com.example.data.local.db.dao.SavedServerDao
import com.example.data.local.db.dao.SettingDao
import com.example.data.local.db.entity.AccountEntity
import com.example.data.local.db.entity.DownloadHistoryEntity
import com.example.data.local.db.entity.DownloadQueueEntity
import com.example.data.local.db.entity.InstalledModEntity
import com.example.data.local.db.entity.ModpackInstanceEntity
import com.example.data.local.db.entity.SavedServerEntity
import com.example.data.local.db.entity.SettingEntity

/**
 * Riven Launcher ana Room veritabanı.
 * Hesaplar, ayarlar, indirme geçmişi, indirme kuyruğu, kurulu modlar,
 * modpack instance'ları ve kayıtlı sunucuları barındırır.
 */
@Database(
    entities = [
        AccountEntity::class,
        SettingEntity::class,
        DownloadHistoryEntity::class,
        InstalledModEntity::class,
        ModpackInstanceEntity::class,
        DownloadQueueEntity::class,
        SavedServerEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class RivenDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun settingDao(): SettingDao
    abstract fun downloadHistoryDao(): DownloadHistoryDao
    abstract fun installedModDao(): InstalledModDao
    abstract fun modpackInstanceDao(): ModpackInstanceDao
    abstract fun downloadQueueDao(): DownloadQueueDao
    abstract fun savedServerDao(): SavedServerDao
}
