package com.crunchai.data.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.crunchai.domain.port.AlertNotifier
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Раз в неделю напоминает обновить вес питомца. */
@HiltWorker
class WeightReminderWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val alertNotifier: AlertNotifier,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            alertNotifier.notifyReminder(
                title = "Пора взвесить питомца",
                body = "Обновите вес в профиле. Напоминание приходит примерно раз в неделю.",
            )
            return Result.success()
        }
    }
