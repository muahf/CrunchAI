package com.crunchai.data.notifications

import com.crunchai.data.local.datastore.SessionPreferencesDataSource
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.DeviceRole
import com.example.crunchai.domain.model.SoundType
import com.example.crunchai.domain.port.AlertNotifier
import com.example.crunchai.domain.repository.SoundFeedRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Пока открыт телефон наблюдателя, смотрит новые звуки станции
 * и показывает системное уведомление о кашле.
 */
@Singleton
class ObserverCoughWatcher
    @Inject
    constructor(
        private val session: SessionPreferencesDataSource,
        private val sounds: SoundFeedRepository,
        private val alerts: AlertNotifier,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var poll: Job? = null

        fun start() {
            scope.launch {
                session.deviceRoleFlow.collect { role ->
                    poll?.cancel()
                    poll = null
                    if (role == DeviceRole.OBSERVER) {
                        poll = launch { watch() }
                    }
                }
            }
        }

        private suspend fun watch() {
            val seen = mutableSetOf<String>()
            var primed = false
            while (coroutineContext.isActive) {
                val result = runCatching { sounds.listRecentSounds() }.getOrNull()
                if (result is DomainResult.Success) {
                    val coughs = result.value.filter { it.type == SoundType.COUGH }
                    if (!primed) {
                        seen += coughs.map { it.id }
                        primed = true
                    } else {
                        for (event in coughs) {
                            if (!seen.add(event.id)) continue
                            val seconds = event.durationSeconds.coerceAtLeast(1)
                            alerts.notifySound(
                                type = SoundType.COUGH,
                                title = "Кашель у питомца",
                                body = "Обнаружен кашель в течение $seconds сек.",
                                notificationId = event.id.hashCode(),
                            )
                        }
                    }
                }
                delay(POLL_MS)
            }
        }

        private companion object {
            const val POLL_MS = 4_000L
        }
    }
