package com.crunchai.data.hardware

import android.content.Context
import android.graphics.ImageFormat
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.port.PhotoCapturer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import java.nio.ByteBuffer
import javax.inject.Inject
import kotlin.coroutines.resume

/** Реализация [PhotoCapturer] на базе CameraX для съёмки фото в JPEG-байты. */
class CameraXPhotoCapturer
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : PhotoCapturer {
        @Volatile
        private var imageCapture: ImageCapture? = null

        /** Привязывает [ImageCapture] к [lifecycleOwner] на выбранной камере. */
        fun bind(
            lifecycleOwner: LifecycleOwner,
            lensFacing: Int = CameraSelector.LENS_FACING_BACK,
        ) {
            val mainExecutor = ContextCompat.getMainExecutor(context)
            val providerFuture = ProcessCameraProvider.getInstance(context)
            providerFuture.addListener(
                {
                    try {
                        val provider = providerFuture.get()
                        val capture =
                            ImageCapture
                                .Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .build()
                        val selector =
                            CameraSelector
                                .Builder()
                                .requireLensFacing(lensFacing)
                                .build()

                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, selector, capture)
                        imageCapture = capture
                    } catch (e: Exception) {
                        imageCapture = null
                        Log.e(TAG, "Failed to bind CameraX ImageCapture", e)
                    }
                },
                mainExecutor,
            )
        }

        fun unbind() {
            imageCapture = null
            runCatching {
                val mainExecutor = ContextCompat.getMainExecutor(context)
                val providerFuture = ProcessCameraProvider.getInstance(context)
                providerFuture.addListener(
                    {
                        runCatching { providerFuture.get().unbindAll() }
                    },
                    mainExecutor,
                )
            }
        }

        override suspend fun capture(): DomainResult<ByteArray> {
            val capture =
                imageCapture
                    ?: return DomainResult.Failure(
                        DomainError.Unknown(IllegalStateException("Camera is not bound")),
                    )

            return suspendCancellableCoroutine { cont ->
                capture.takePicture(
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            try {
                                if (!cont.isActive) return
                                val bytes = image.toJpegBytes()
                                if (bytes.isEmpty()) {
                                    cont.resume(
                                        DomainResult.Failure(
                                            DomainError.Validation("photo", "Не удалось прочитать кадр с камеры"),
                                        ),
                                    )
                                } else {
                                    cont.resume(DomainResult.Success(bytes))
                                }
                            } finally {
                                image.close()
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            if (cont.isActive) {
                                cont.resume(DomainResult.Failure(DomainError.Unknown(exception)))
                            }
                        }
                    },
                )
            }
        }

        private fun ImageProxy.toJpegBytes(): ByteArray {
            if (format != ImageFormat.JPEG) return ByteArray(0)
            val buffer: ByteBuffer = planes.firstOrNull()?.buffer ?: return ByteArray(0)
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)
            return bytes
        }

        private companion object {
            const val TAG = "CameraXPhotoCapturer"
        }
    }
