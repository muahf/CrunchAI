package com.crunchai.data.repository

import com.crunchai.data.mapper.toDomain
import com.crunchai.data.remote.api.CrunchApi
import com.crunchai.data.remote.network.safeApiCall
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.LiveStationStatus
import com.example.crunchai.domain.model.SoundEvent
import com.example.crunchai.domain.repository.SoundFeedRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject

class RemoteSoundFeedRepositoryImpl
    @Inject
    constructor(
        private val api: CrunchApi,
    ) : SoundFeedRepository {
        override suspend fun uploadEventClip(
            event: SoundEvent,
            wav: ByteArray,
        ): DomainResult<String> =
            safeApiCall {
                val file =
                    MultipartBody.Part.createFormData(
                        "file",
                        "${event.id}.wav",
                        wav.toRequestBody("audio/wav".toMediaType()),
                    )
                val response =
                    api.uploadAudio(
                        file = file,
                        id = event.id.toPlainBody(),
                        type = event.type.name.lowercase().toPlainBody(),
                        duration = event.durationSeconds.toString().toPlainBody(),
                        confidence = event.confidence.toString().toPlainBody(),
                    )
                response.audioUrl.orEmpty()
            }

        override suspend fun publishLiveChunk(wav: ByteArray): DomainResult<Unit> =
            safeApiCall {
                val file =
                    MultipartBody.Part.createFormData(
                        "file",
                        "live.wav",
                        wav.toRequestBody("audio/wav".toMediaType()),
                    )
                api.uploadLiveChunk(file)
                Unit
            }

        override suspend fun liveStatus(): DomainResult<LiveStationStatus> =
            safeApiCall {
                val dto = api.liveStatus()
                LiveStationStatus(online = dto.online, audioUrl = dto.audioUrl)
            }

        override suspend fun listRecentSounds(): DomainResult<List<SoundEvent>> =
            safeApiCall {
                api.getSounds().items.map { it.toDomain() }
            }

        private fun String.toPlainBody() = toRequestBody("text/plain".toMediaType())
    }
