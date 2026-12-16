package com.crunchai.data.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.crunchai.domain.port.AudioChunk
import com.example.crunchai.domain.port.AudioRecorder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.time.Instant
import javax.inject.Inject
import kotlin.math.max

class AudioRecordRecorder
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : AudioRecorder {
        @SuppressLint("MissingPermission")
        override fun chunks(): Flow<AudioChunk> =
            flow {
                val hasPermission =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                if (!hasPermission) {
                    Log.w(TAG, "RECORD_AUDIO permission not granted; stopping audio flow")
                    return@flow
                }

                val minBufferBytes =
                    AudioRecord.getMinBufferSize(
                        SAMPLE_RATE_HZ,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                    )
                if (minBufferBytes <= 0) {
                    Log.w(TAG, "Invalid AudioRecord minBufferSize: $minBufferBytes")
                    return@flow
                }

                val bufferSize = max(minBufferBytes, CHUNK_SAMPLES * SHORT_BYTES * 2)
                val recorder =
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        SAMPLE_RATE_HZ,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSize,
                    )

                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    Log.w(TAG, "AudioRecord failed to initialize (state=${recorder.state})")
                    recorder.release()
                    return@flow
                }

                val pcmShorts = ShortArray(CHUNK_SAMPLES)
                try {
                    recorder.startRecording()
                    while (currentCoroutineContext().isActive) {
                        val read = recorder.read(pcmShorts, 0, pcmShorts.size)
                        if (read > 0) {
                            val floats = FloatArray(read)
                            for (i in 0 until read) {
                                floats[i] = (pcmShorts[i] / Short.MAX_VALUE.toFloat()).coerceIn(-1f, 1f)
                            }
                            emit(AudioChunk(samples = floats, recordedAt = Instant.now()))
                        }
                    }
                } finally {
                    runCatching {
                        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            recorder.stop()
                        }
                    }
                    recorder.release()
                }
            }.flowOn(Dispatchers.IO)

        private companion object {
            const val TAG = "AudioRecordRecorder"
            const val SAMPLE_RATE_HZ = 16_000
            const val CHUNK_SAMPLES = 8_000 // ~0,5 с при 16 кГц: короче фрагмент — меньше задержка Радионяни
            const val SHORT_BYTES = 2
        }
    }
