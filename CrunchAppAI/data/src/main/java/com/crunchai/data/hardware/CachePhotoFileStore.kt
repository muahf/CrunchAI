package com.crunchai.data.hardware

import android.content.Context
import com.example.crunchai.domain.port.PhotoFileStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

class CachePhotoFileStore
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : PhotoFileStore {
        override fun read(name: String): ByteArray? {
            val file = file(name)
            return if (file.exists()) file.readBytes() else null
        }

        override fun write(
            name: String,
            bytes: ByteArray,
        ) {
            file(name).writeBytes(bytes)
        }

        override fun path(name: String): String? {
            val file = file(name)
            return if (file.exists()) file.absolutePath else null
        }

        private fun file(name: String) = File(context.filesDir, name)
    }
