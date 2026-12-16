package com.example.crunchai.domain.port

/** Базовый URL API, например http://192.168.1.7:8000/api/v1/ */
interface AppConfig {
    val apiBaseUrl: String
}

fun AppConfig.resolveMediaUrl(path: String?): String? {
    if (path.isNullOrBlank()) return null
    if (path.startsWith("http://") || path.startsWith("https://")) return path
    val origin = apiBaseUrl.substringBefore("/api/v1").trimEnd('/')
    return origin + "/" + path.trimStart('/')
}
