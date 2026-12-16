package com.example.crunchai.domain.repository

import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.LiveStationStatus
import com.example.crunchai.domain.model.SoundEvent

interface SoundFeedRepository {
    suspend fun uploadEventClip(event: SoundEvent, wav: ByteArray): DomainResult<String>

    suspend fun publishLiveChunk(wav: ByteArray): DomainResult<Unit>

    suspend fun liveStatus(): DomainResult<LiveStationStatus>

    suspend fun listRecentSounds(): DomainResult<List<SoundEvent>>
}
