package com.crunchai.presentation.permissions

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Состояние runtime-разрешения с учётом «больше не спрашивать» и отсутствия датчика. */
enum class PermissionStatus {
    Granted,
    DeniedCanAsk,
    PermanentlyDenied,
    MissingHardware,
}

/**
 * Контроллер разрешения: запрос, переход в настройки, обновление после поворота и сворачивания.
 *
 * Состояние запроса сохраняется через [rememberSaveable], чтобы диалог не сбрасывался при повороте.
 */
class RuntimePermissionController(
    val status: PermissionStatus,
    val request: () -> Unit,
    val openSettings: () -> Unit,
    val refresh: () -> Unit,
)

@Composable
fun rememberRuntimePermission(
    permission: String,
    requiredFeature: String? = null,
): RuntimePermissionController {
    val context = LocalContext.current
    val activity = context.findActivity()
    val lifecycleOwner = LocalLifecycleOwner.current

    var requestedOnce by rememberSaveable(permission) { mutableStateOf(false) }
    var status by remember { mutableStateOf(resolveStatus(context, activity, permission, requiredFeature, requestedOnce)) }

    fun refresh() {
        status = resolveStatus(context, activity, permission, requiredFeature, requestedOnce)
    }

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            requestedOnce = true
            status =
                when {
                    granted -> PermissionStatus.Granted
                    else ->
                        resolveStatus(
                            context,
                            activity,
                            permission,
                            requiredFeature,
                            requestedOnce = true,
                        )
                }
        }

    DisposableEffect(lifecycleOwner, permission) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    refresh()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return RuntimePermissionController(
        status = status,
        request = {
            if (status == PermissionStatus.MissingHardware) return@RuntimePermissionController
            if (status == PermissionStatus.PermanentlyDenied) {
                context.openAppSettings()
            } else {
                launcher.launch(permission)
            }
        },
        openSettings = { context.openAppSettings() },
        refresh = { refresh() },
    )
}

fun Context.openAppSettings() {
    val intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}

private fun resolveStatus(
    context: Context,
    activity: Activity?,
    permission: String,
    requiredFeature: String?,
    requestedOnce: Boolean,
): PermissionStatus {
    if (requiredFeature != null && !context.packageManager.hasSystemFeature(requiredFeature)) {
        return PermissionStatus.MissingHardware
    }
    val granted =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    if (granted) return PermissionStatus.Granted
    val canAsk =
        activity?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, permission) } == true
    return if (requestedOnce && !canAsk) {
        PermissionStatus.PermanentlyDenied
    } else {
        PermissionStatus.DeniedCanAsk
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is android.content.ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
