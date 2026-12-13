package com.ayan.keepup.data.camera

import android.content.Context
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Which cameras this phone has. */
data class CameraLenses(val hasFront: Boolean, val hasBack: Boolean) {
    val canSwitch: Boolean get() = hasFront && hasBack
}

/** Why the preview isn't showing, in terms the UI can explain to the user. */
enum class CameraProblem {
    /** Another app (video call, camera app…) is using the camera. Usually fixes itself. */
    IN_USE,

    /** A device policy or the system has turned the camera off. */
    DISABLED,

    /** No camera, or it failed to open for another reason. */
    UNAVAILABLE,
}

/**
 * Shows the live camera picture on the "Set the mood" screen.
 *
 * CameraX works with "use cases" (Preview now; VideoCapture in step 5) that are
 * *bound to a lifecycle*: the camera opens automatically when the screen is started
 * and closes when it stops (e.g. the app goes to the background), so we never have
 * to open/close the hardware by hand.
 */
@Singleton
class CameraPreviewBinder @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private var provider: ProcessCameraProvider? = null
    private var observedState: LiveData<CameraState>? = null
    private var boundPreview: Preview? = null

    /** Getting the provider the first time takes a moment (it connects to the camera service). */
    private suspend fun provider(): ProcessCameraProvider =
        provider ?: ProcessCameraProvider.awaitInstance(context).also { provider = it }

    suspend fun lenses(): CameraLenses {
        val p = provider()
        return CameraLenses(
            hasFront = p.hasCameraSafely(CameraSelector.DEFAULT_FRONT_CAMERA),
            hasBack = p.hasCameraSafely(CameraSelector.DEFAULT_BACK_CAMERA),
        )
    }

    /**
     * Binds a Preview to [lifecycleOwner] and sends its frames to [surfaceProvider]
     * (a PreviewView). [onProblemChanged] is called with a problem when the camera
     * can't be used and with null once it opens fine. Must run on the main thread.
     */
    suspend fun bindPreview(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        useFrontCamera: Boolean,
        onProblemChanged: (CameraProblem?) -> Unit,
    ) {
        val p = provider()
        val lenses = lenses()
        // Fall back to whichever camera exists if the saved choice isn't available.
        val front = when {
            useFrontCamera && lenses.hasFront -> true
            !useFrontCamera && lenses.hasBack -> false
            else -> lenses.hasFront
        }
        if (!lenses.hasFront && !lenses.hasBack) {
            onProblemChanged(CameraProblem.UNAVAILABLE)
            return
        }
        val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val preview = Preview.Builder().build().also { it.surfaceProvider = surfaceProvider }

        try {
            // Release our previous preview (e.g. when switching between front and rear)
            // before binding again. Only ours: other screens may have their own use cases.
            unbindPreview()
            observedState?.removeObservers(lifecycleOwner)
            val camera = p.bindToLifecycle(lifecycleOwner, selector, preview)
            boundPreview = preview
            // Opening happens in the background; errors such as "in use by another app"
            // arrive later through the camera's state.
            observedState = camera.cameraInfo.cameraState
            camera.cameraInfo.cameraState.observe(lifecycleOwner) { state ->
                val problem = state.error?.let { problemFor(it.code) }
                if (problem != null) Log.w(TAG, "Camera problem: ${state.error?.code} → $problem")
                if (problem != null || state.type == CameraState.Type.OPEN) onProblemChanged(problem)
            }
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "No camera matches the selector", e)
            onProblemChanged(CameraProblem.UNAVAILABLE)
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Could not bind the camera preview", e)
            onProblemChanged(CameraProblem.UNAVAILABLE)
        }
    }

    /**
     * Releases the preview this class bound (call when leaving the screen). The camera
     * itself closes once nothing else is bound to it.
     */
    fun unbindPreview() {
        boundPreview?.let { provider?.unbind(it) }
        boundPreview = null
    }

    private fun ProcessCameraProvider.hasCameraSafely(selector: CameraSelector): Boolean =
        try {
            hasCamera(selector)
        } catch (e: Exception) {
            Log.w(TAG, "Could not query camera", e)
            false
        }

    private fun problemFor(code: Int): CameraProblem = when (code) {
        CameraState.ERROR_CAMERA_IN_USE, CameraState.ERROR_MAX_CAMERAS_IN_USE -> CameraProblem.IN_USE
        CameraState.ERROR_CAMERA_DISABLED, CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED -> CameraProblem.DISABLED
        else -> CameraProblem.UNAVAILABLE
    }

    private companion object {
        const val TAG = "KeepupCamera"
    }
}
