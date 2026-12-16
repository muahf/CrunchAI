package com.crunchai.data.remote.config

import com.crunchai.data.BuildConfig
import com.example.crunchai.domain.port.AppConfig
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BuildConfigAppConfig
    @Inject
    constructor() : AppConfig {
        override val apiBaseUrl: String = BuildConfig.BASE_URL
    }
