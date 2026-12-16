package com.crunchai.data.hardware

import android.content.Context
import android.util.Log
import com.example.crunchai.domain.port.AudioChunk
import com.example.crunchai.domain.port.Classification
import com.example.crunchai.domain.port.SoundClassifier
import dagger.hilt.android.qualifiers.ApplicationContext
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Локальный YAMNet (TFLite), как в архитектуре: SoundClassifier → YamnetSoundClassifier.
 * На вход — моно 16 кГц, на выход — классы еды, кашля и тишины. Сырой звук в облако для
 * распознавания не уходит.
 */
@Singleton
class YamnetSoundClassifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val fallback: EnergySoundClassifier,
    ) : SoundClassifier {
        @Volatile
        private var interpreter: Interpreter? = null

        @Volatile
        private var unavailable = false

        override suspend fun classify(chunk: AudioChunk): Classification {
            val model = interpreter()
            if (model == null) return fallback.classify(chunk)
            return try {
                val scores = infer(model, chunk.samples)
                YamnetScoreMapper.map(scores)
            } catch (error: Exception) {
                Log.w(TAG, "YAMNet inference failed, using energy fallback", error)
                fallback.classify(chunk)
            }
        }

        private fun interpreter(): Interpreter? {
            interpreter?.let { return it }
            if (unavailable) return null
            synchronized(this) {
                interpreter?.let { return it }
                val loaded =
                    runCatching {
                        val bytes = context.assets.open(MODEL).use { it.readBytes() }
                        val model =
                            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
                                put(bytes)
                                rewind()
                            }
                        Interpreter(model, Interpreter.Options().apply { numThreads = 2 })
                    }.onFailure { error ->
                        Log.w(TAG, "YAMNet model is unavailable", error)
                    }.getOrNull()
                if (loaded == null) unavailable = true
                interpreter = loaded
                return loaded
            }
        }

        private fun infer(
            model: Interpreter,
            samples: FloatArray,
        ): FloatArray {
            val input = model.getInputTensor(0)
            val count = input.numBytes() / 4
            val window = FloatArray(count)
            samples.copyInto(window, endIndex = minOf(samples.size, count))
            val inputBuffer = ByteBuffer.allocateDirect(input.numBytes()).order(ByteOrder.nativeOrder())
            window.forEach { inputBuffer.putFloat(it) }
            inputBuffer.rewind()

            val output = model.getOutputTensor(0)
            val outputBuffer = ByteBuffer.allocateDirect(output.numBytes()).order(ByteOrder.nativeOrder())
            model.run(inputBuffer, outputBuffer)
            outputBuffer.rewind()
            val scores = FloatArray(output.numBytes() / 4)
            for (index in scores.indices) {
                scores[index] = outputBuffer.float
            }
            return scores
        }

        private companion object {
            const val TAG = "YamnetSoundClassifier"
            const val MODEL = "yamnet.tflite"
        }
    }
