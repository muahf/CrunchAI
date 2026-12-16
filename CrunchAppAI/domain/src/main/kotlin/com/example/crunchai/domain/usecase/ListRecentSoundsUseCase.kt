package com.example.crunchai.domain.usecase

import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.LiveStationStatus
import com.example.crunchai.domain.model.SoundEvent
import com.example.crunchai.domain.repository.SoundFeedRepository
import javax.inject.Inject

/** Последние звуки станции и статус живого потока для наблюдателя. */
class ListRecentSoundsUseCase
@Inject
constructor(
    private val soundFeed: SoundFeedRepository,
) {
    suspend operator fun invoke(): DomainResult<List<SoundEvent>> = soundFeed.listRecentSounds()

    suspend fun liveStatus(): DomainResult<LiveStationStatus> = soundFeed.liveStatus()
}
