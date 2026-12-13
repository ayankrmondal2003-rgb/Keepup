package com.ayan.keepup.feature.setup

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Camera permission for the "Set the mood" screen.
 *
 * Android shows the system "Allow Keepup to take pictures and record video?" dialog
 * at most a couple of times. After the user denies it twice (or ticks "don't ask
 * again" on old versions) [request] silently does nothing, so we switch to sending
 * them to the app's system settings instead ([isPermanentlyDenied]).
 */
@Stable
class CameraPermissionState internal constructor(private val context: Context) {
    /** Shows the system dialog; connected to the activity-result launcher below. */
    internal var launchRequest: () -> Unit = {}

    var isGranted by mutableStateOf(context.hasCameraPermission())
        internal set
    var isPermanentlyDenied by mutableStateOf(false)
        internal set

    fun request() = launchRequest()

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

/** Asks once automatically when the screen first opens (the user came here to record). */
@Composable
fun rememberCameraPermissionState(): CameraPermissionState {
    val context = LocalContext.current
    val activity: Activity? = LocalActivity.current
    var askedAutomatically by rememberSaveable { mutableStateOf(false) }

    val state = remember { CameraPermissionState(context) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        state.isGranted = granted
        // After a denial, "should show rationale" is false only when Android will no
        // longer show the dialog.
        state.isPermanentlyDenied = !granted && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
    }
    state.launchRequest = { launcher.launch(Manifest.permission.CAMERA) }

    // The user may grant (or revoke) it in system settings and come back: re-check on resume.
    LifecycleResumeEffect(Unit) {
        state.isGranted = context.hasCameraPermission()
        if (state.isGranted) state.isPermanentlyDenied = false
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        if (!state.isGranted && !askedAutomatically) {
            askedAutomatically = true
            state.request()
        }
    }
    return state
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
