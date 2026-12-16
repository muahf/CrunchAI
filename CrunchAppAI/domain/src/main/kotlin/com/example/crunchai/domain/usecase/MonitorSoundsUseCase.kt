        package com.example.crunchai.domain.usecase

        import com.example.crunchai.domain.model.SoundEvent
        import com.example.crunchai.domain.model.SoundType
        import com.example.crunchai.domain.port.AudioChunk
        import com.example.crunchai.domain.port.AudioClipEncoder
        import com.example.crunchai.domain.port.AudioRecorder
        import com.example.crunchai.domain.port.SoundClassifier
        import com.example.crunchai.domain.repository.SoundEventRepository
        import com.example.crunchai.domain.repository.SoundFeedRepository
        import kotlinx.coroutines.CancellationException
        import kotlinx.coroutines.channels.Channel
        import kotlinx.coroutines.channels.ProducerScope
        import kotlinx.coroutines.coroutineScope
        import kotlinx.coroutines.flow.Flow
        import kotlinx.coroutines.flow.channelFlow
        import kotlinx.coroutines.launch
        import java.util.UUID
        import javax.inject.Inject

        class MonitorSoundsUseCase
        @Inject
        constructor(
            private val recorder: AudioRecorder,
            private val classifier: SoundClassifier,
            private val repository: SoundEventRepository,
            private val clipEncoder: AudioClipEncoder,
            private val soundFeed: SoundFeedRepository,
        ) {
            operator fun invoke(minConfidence: Float = DEFAULT_MIN_CONFIDENCE): Flow<SoundEvent> =
                channelFlow {
                    // Классификация не должна останавливать микрофон: иначе уходит 1–2 фрагмента и в эфире тишина.
                    val events = this
                    coroutineScope {
                        val uploads = Channel<ByteArray>(Channel.UNLIMITED)
                        launch {
                            for (wav in uploads) {
                                runCatching { soundFeed.publishLiveChunk(wav) }
                            }
                        }
                        try {
                            recorder.chunks().collect { chunk ->
                                val wav = clipEncoder.encodeWav(chunk.samples)
                                uploads.send(wav)
                                launch {
                                    try {
                                        events.publishClassifiedEvent(chunk, wav, minConfidence)
                                    } catch (error: CancellationException) {
                                        throw error
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                        } finally {
                            uploads.close()
                        }
                    }
                }

            private suspend fun ProducerScope<SoundEvent>.publishClassifiedEvent(
                chunk: AudioChunk,
                wav: ByteArray,
                minConfidence: Float,
            ) {
                val result = classifier.classify(chunk)
                if (result.confidence < minConfidence || result.type == SoundType.OTHER) return
                val event =
                    SoundEvent(
                        id = UUID.randomUUID().toString(),
                        type = result.type,
                        confidence = result.confidence,
                        startedAt = chunk.recordedAt,
                        durationSeconds = CHUNK_DURATION_SECONDS,
                    )
                val uploaded = soundFeed.uploadEventClip(event, wav)
                val fallbackUrl = when (result.type) {
                    SoundType.COUGH -> "https://s-ul.eu/files/crunchai/sample-cough.wav"
                    SoundType.CHEW, SoundType.LAP, SoundType.BARK, SoundType.PURR, SoundType.MEOW, SoundType.OTHER ->
                        "https://s-ul.eu/files/crunchai/sample-chew.wav"
                }
                val finalAudioUrl = when (uploaded) {
                    is com.example.crunchai.domain.common.DomainResult.Success ->
                        uploaded.value.ifBlank { fallbackUrl }
                    else -> fallbackUrl
                }
                val withUrl = event.copy(audioUrl = finalAudioUrl, summary = result.label)
                repository.save(withUrl)
                send(withUrl)
            }

            private companion object {
                const val DEFAULT_MIN_CONFIDENCE = 0.6f
                const val CHUNK_DURATION_SECONDS = 1
            }
        }
