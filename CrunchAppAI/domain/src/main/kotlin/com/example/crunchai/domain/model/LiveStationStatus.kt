package com.example.crunchai.domain.model

data class LiveStationStatus(
    val online: Boolean,
    val audioUrl: String? = null,
)
