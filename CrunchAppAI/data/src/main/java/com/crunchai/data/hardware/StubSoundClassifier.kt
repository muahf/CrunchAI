package com.crunchai.data.hardware

import com.example.crunchai.domain.model.SoundType
import com.example.crunchai.domain.port.AudioChunk
import com.example.crunchai.domain.port.Classification
import com.example.crunchai.domain.port.SoundClassifier
import javax.inject.Inject

class StubSoundClassifier
    @Inject
    constructor() : SoundClassifier {
        override suspend fun classify(chunk: AudioChunk): Classification =
            Classification(
                type = SoundType.OTHER,
                confidence = 0f,
            )
    }
