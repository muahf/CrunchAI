package com.crunchai.presentation.permissions

import android.content.Context
import android.content.pm.PackageManager

/** Проверка наличия камеры и микрофона: приложение не требует датчики в манифесте. */
object HardwareAvailability {
    fun hasMicrophone(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)

    fun hasCamera(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
}
