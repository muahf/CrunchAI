package com.example.crunchai

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.crunchai.data.notifications.SystemAlertNotifier
import com.example.crunchai.domain.port.BackgroundSyncScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/** Точка входа приложения: Hilt, канал уведомлений и периодическая синхронизация WorkManager. */
@HiltAndroidApp
class CrunchApp :
    Application(),
    Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var syncScheduler: BackgroundSyncScheduler

    @Inject
    lateinit var alertNotifier: SystemAlertNotifier

    override fun onCreate() {
        super.onCreate()
        alertNotifier.ensureChannel()
        syncScheduler.ensurePeriodic()
    }

    override val workManagerConfiguration: Configuration
        get() =
            Configuration.Builder()
                .setWorkerFactory(workerFactory)
                .build()
}
