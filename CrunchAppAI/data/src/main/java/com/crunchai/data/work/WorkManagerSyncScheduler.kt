package com.crunchai.data.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.crunchai.domain.port.BackgroundSyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Планирует синхронизацию событий через WorkManager. */
@Singleton
class WorkManagerSyncScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : BackgroundSyncScheduler {
        override fun enqueueNow() {
            val request =
                OneTimeWorkRequestBuilder<SyncEventsWorker>()
                    .setConstraints(onlineConstraint())
                    .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        override fun ensurePeriodic() {
            val request =
                PeriodicWorkRequestBuilder<SyncEventsWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(onlineConstraint())
                    .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        private fun onlineConstraint(): Constraints =
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

        private companion object {
            const val ONE_TIME_NAME = "sync_events_now"
            const val PERIODIC_NAME = "sync_events_periodic"
        }
    }
