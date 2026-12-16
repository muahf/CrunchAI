package com.crunchai.data.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.crunchai.domain.port.WeightReminderScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkManagerWeightReminderScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : WeightReminderScheduler {
        override fun ensureWeekly() {
            val request =
                PeriodicWorkRequestBuilder<WeightReminderWorker>(7, TimeUnit.DAYS)
                    .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        private companion object {
            const val WORK_NAME = "weight_reminder_weekly"
        }
    }
