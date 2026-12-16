package com.crunchai.data.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.usecase.SyncPendingEventsUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Фоновая отправка неотправленных звуковых событий, когда приложение свёрнуто. */
@HiltWorker
class SyncEventsWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val syncPendingEvents: SyncPendingEventsUseCase,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            return when (syncPendingEvents()) {
                is DomainResult.Success -> Result.success()
                is DomainResult.Failure -> Result.retry()
            }
        }
    }
