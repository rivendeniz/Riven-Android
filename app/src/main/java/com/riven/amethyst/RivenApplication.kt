package com.riven.amethyst

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.riven.amethyst.data.AppDatabase
import com.riven.amethyst.data.repository.InstanceRepository
import com.riven.amethyst.data.repository.AccountRepository
import com.riven.amethyst.data.repository.SettingsRepository
import com.riven.amethyst.services.GameService
import com.riven.amethyst.utils.FileUtils
import timber.log.Timber

/**
 * Main application class - initializes database, repositories, and native libraries
 */
@Keep
class RivenApplication : Application() {

    companion object {
        @Volatile private var INSTANCE: RivenApplication? = null
        @JvmStatic fun getInstance(): RivenApplication = INSTANCE!!
    }

    // Repositories (lazy initialized)
    private var _database: AppDatabase? = null
    private var _instanceRepo: InstanceRepository? = null
    private var _accountRepo: AccountRepository? = null
    private var _settingsRepo: SettingsRepository? = null

    val database: AppDatabase
        get() = _database ?: synchronized(this) { _database ?: AppDatabase.getInstance(this).also { _database = it } }

    val instanceRepository: InstanceRepository
        get() = _instanceRepo ?: synchronized(this) { _instanceRepo ?: InstanceRepository(database.instanceDao()).also { _instanceRepo = it } }

    val accountRepository: AccountRepository
        get() = _accountRepo ?: synchronized(this) { _accountRepo ?: AccountRepository(database.accountDao()).also { _accountRepo = it } }

    val settingsRepository: SettingsRepository
        get() = _settingsRepo ?: synchronized(this) { _settingsRepo ?: SettingsRepository(database.settingsDao()).also { _settingsRepo = it } }

    override fun onCreate() {
        super.onCreate()
        INSTANCE = this

        // Initialize Timber for logging
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        // Initialize native libraries early
        NativeLoader.initialize(this)

        // Initialize file directories
        FileUtils.initializeDirectories(this)

        // Start GameService for background operations
        GameService.startIfNeeded(this)

        Log.i("RivenAmethyst", "Application initialized")
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            // Clear caches when memory is low
            database.clearAllTables()
        }
    }
}