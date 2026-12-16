package com.crunchai.data.di

import com.crunchai.data.hardware.AndroidBatteryStatusReader
import com.crunchai.data.hardware.AudioRecordRecorder
import com.crunchai.data.hardware.CachePhotoFileStore
import com.crunchai.data.hardware.CameraXPhotoCapturer
import com.crunchai.data.hardware.PcmWavEncoder
import com.crunchai.data.hardware.YamnetSoundClassifier
import com.example.crunchai.domain.port.AudioClipEncoder
import com.example.crunchai.domain.port.AudioRecorder
import com.example.crunchai.domain.port.BatteryStatusReader
import com.example.crunchai.domain.port.PhotoCapturer
import com.example.crunchai.domain.port.PhotoFileStore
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
    abstract fun bindSoundClassifier(impl: YamnetSoundClassifier): SoundClassifier

    @Binds
    @Singleton
    abstract fun bindAudioClipEncoder(impl: PcmWavEncoder): AudioClipEncoder

    @Binds
    @Singleton
    abstract fun bindBatteryStatusReader(impl: AndroidBatteryStatusReader): BatteryStatusReader

    @Binds
    @Singleton
    abstract fun bindPhotoFileStore(impl: CachePhotoFileStore): PhotoFileStore
}
