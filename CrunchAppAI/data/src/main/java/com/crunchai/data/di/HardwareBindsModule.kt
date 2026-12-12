package com.crunchai.data.di

import com.crunchai.data.hardware.AudioRecordRecorder
import com.crunchai.data.hardware.CameraXPhotoCapturer
import com.crunchai.data.hardware.StubSoundClassifier
import com.example.crunchai.domain.port.AudioRecorder
import com.example.crunchai.domain.port.PhotoCapturer
import com.example.crunchai.domain.port.SoundClassifier
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class HardwareBindsModule {
    @Binds
    @Singleton
    abstract fun bindAudioRecorder(impl: AudioRecordRecorder): AudioRecorder

    @Binds
    @Singleton
    abstract fun bindPhotoCapturer(impl: CameraXPhotoCapturer): PhotoCapturer

    @Binds
    @Singleton
    abstract fun bindSoundClassifier(impl: StubSoundClassifier): SoundClassifier
}