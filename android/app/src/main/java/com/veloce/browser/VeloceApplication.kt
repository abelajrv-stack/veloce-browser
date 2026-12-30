package com.veloce.browser

import android.app.Application
import com.veloce.browser.data.SettingsRepository
import com.veloce.browser.data.VeloceDatabase
import com.veloce.browser.sync.CloudSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class VeloceApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: VeloceDatabase by lazy { VeloceDatabase.getInstance(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val cloudSyncManager: CloudSyncManager by lazy {
        CloudSyncManager(this, database, settingsRepository)
    }

    override fun onCreate() {
        super.onCreate()
        // Pre-seed default speed dial shortcuts on first launch
        applicationScope.launch {
            val dao = database.quickAccessDao()
            if (dao.count() == 0) {
                dao.insertAll(VeloceDatabase.DEFAULT_QUICK_ACCESS)
            }
        }
    }
}
