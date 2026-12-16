package com.example.crunchai.domain.port

/** Локальный кэш снимков миски и этикетки. Реализация пишет в cacheDir. */
interface PhotoFileStore {
    fun read(name: String): ByteArray?

    fun write(name: String, bytes: ByteArray)

    /** Абсолютный путь сохранённого файла, если он уже записан. */
    fun path(name: String): String?

    companion object {
        val Empty = object : PhotoFileStore {
            override fun read(name: String): ByteArray? = null

            override fun write(name: String, bytes: ByteArray) = Unit

            override fun path(name: String): String? = null
        }
    }
}
