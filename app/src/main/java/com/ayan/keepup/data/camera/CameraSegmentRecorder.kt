package com.ayan.keepup.data.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import android.util.Range
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import com.ayan.keepup.domain.recording.RecorderProblem
import com.ayan.keepup.domain.recording.SegmentEvent
import com.ayan.keepup.domain.recording.SegmentOutcome
import com.ayan.keepup.domain.recording.SegmentRecorder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records segments with CameraX: a [VideoCapture] use case whose [Recorder] writes
 * one MP4 file per segment. 720p, **no audio** (we never call `withAudioEnabled()`,
 * so no microphone permission is involved).
 *
 * The recording screen calls [bind] with its lifecycle: CameraX then opens the camera
 * while the screen is visible and closes it when the app goes to the background.
 * A recording running at that moment ends with ERROR_SOURCE_INACTIVE, which the
 * [com.ayan.keepup.domain.recording.SessionManager] treats as a pause.
 */
@Singleton
class CameraSegmentRecorder @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val tilt: PhoneTilt,
) : SegmentRecorder {

    private var provider: ProcessCameraProvider? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var observedState: LiveData<CameraState>? = null
    private var activeRecording: Recording? = null

    private val _cameraProblem = MutableStateFlow<CameraProblem?>(null)

    /** Problems reported by the camera itself (in use by another app…); null when it is fine. */
    val cameraProblem: StateFlow<CameraProblem?> = _cameraProblem.asStateFlow()

    /**
     * Sets up the camera for recording, tied to [lifecycleOwner]. Returns a problem if
     * the camera can't be used at all. Must run on the main thread.
     */
    suspend fun bind(lifecycleOwner: LifecycleOwner, useFrontCamera: Boolean): CameraProblem? {
        val p = provider ?: ProcessCameraProvider.awaitInstance(context).also { provider = it }
        val hasFront = p.hasCameraSafely(CameraSelector.DEFAULT_FRONT_CAMERA)
        val hasBack = p.hasCameraSafely(CameraSelector.DEFAULT_BACK_CAMERA)
        val front = when {
            useFrontCamera && hasFront -> true
            !useFrontCamera && hasBack -> false
            else -> hasFront
        }
        if (!hasFront && !hasBack) return CameraProblem.UNAVAILABLE.also { _cameraProblem.value = it }

        // Which way up to record: the screen is locked to portrait, so read the phone's
        // tilt ourselves (the first reading takes a moment). It's fixed for the whole
        // session, so every segment has the same orientation; flat or unknown = upright.
        tilt.start()
        val rotation = withTimeoutOrNull(TILT_WAIT_MS) { tilt.quarterTurns.filterNotNull().first() } ?: Surface.ROTATION_0
        Log.i(TAG, "Recording rotation: $rotation (Surface.ROTATION_*; ${if (tilt.quarterTurns.value == null) "no tilt reading" else "from tilt"})")

        val recorder = Recorder.Builder()
            // 720p, or the closest the camera offers.
            .setQualitySelector(QualitySelector.from(Quality.HD, FallbackStrategy.higherQualityOrLowerThan(Quality.HD)))
            // A desk barely moves, so a modest bitrate looks fine and keeps files small
            // (see the decision log for the measured size per 5 minutes).
            .setTargetVideoEncodingBitRate(TARGET_BITRATE)
            .build()
        val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val capture = VideoCapture.Builder(recorder).apply {
            // CameraX writes this into each file as a "rotate by" tag, so players show it upright.
            setTargetRotation(rotation)
            // 24 fps (or 15) when the camera supports it: fewer, sharper frames.
            // The encoder follows this frame rate too.
            chooseFrameRate(p, selector)?.let { setTargetFrameRate(it) }
        }.build()

        return try {
            unbind()
            observedState?.removeObservers(lifecycleOwner)
            val camera = p.bindToLifecycle(lifecycleOwner, selector, capture)
            videoCapture = capture
            _cameraProblem.value = null
            observedState = camera.cameraInfo.cameraState
            camera.cameraInfo.cameraState.observe(lifecycleOwner) { state ->
                val problem = state.error?.let { problemFor(it.code) }
                if (problem != null) Log.w(TAG, "Camera problem: ${state.error?.code} → $problem")
                if (problem != null || state.type == CameraState.Type.OPEN) _cameraProblem.value = problem
            }
            null
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "No camera matches the selector", e)
            CameraProblem.UNAVAILABLE.also { _cameraProblem.value = it }
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Could not bind video capture", e)
            CameraProblem.UNAVAILABLE.also { _cameraProblem.value = it }
        }
    }

    /** The fixed frame rate to record at, from what this camera supports; null = CameraX's default. */
    private fun chooseFrameRate(p: ProcessCameraProvider, selector: CameraSelector): Range<Int>? = try {
        val supported = p.getCameraInfo(selector).supportedFrameRateRanges.map { it.lower to it.upper }
        FrameRateChoice.pick(supported)?.let { (low, high) -> Range(low, high) }
            .also { Log.i(TAG, "Frame rate $it (camera offers $supported)") }
    } catch (e: IllegalArgumentException) {
        Log.w(TAG, "Could not read frame rates", e)
        null
    }

    /** Releases the camera (when leaving the recording screen). A running segment finishes. */
    fun unbind() {
        tilt.stop()
        videoCapture?.let { provider?.unbind(it) }
        videoCapture = null
    }

    override fun startSegment(
        filePath: String,
        maxDurationMs: Long,
        onEvent: (SegmentEvent) -> Unit,
    ): RecorderProblem? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return RecorderProblem.PERMISSION_MISSING
        }
        val capture = videoCapture ?: return RecorderProblem.CAMERA_NOT_READY
        if (activeRecording != null) {
            Log.w(TAG, "startSegment while a segment is still open")
            return RecorderProblem.CAMERA_UNAVAILABLE
        }
        val output = FileOutputOptions.Builder(File(filePath).apply { parentFile?.mkdirs() })
            .setDurationLimitMillis(maxDurationMs)
            .build()
        return try {
            activeRecording = capture.output
                .prepareRecording(context, output)
                // Events arrive on the main thread.
                .start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> onEvent(SegmentEvent.Started)
                        is VideoRecordEvent.Finalize -> {
                            activeRecording = null
                            onEvent(
                                SegmentEvent.Finished(
                                    recordedDurationMs = event.recordingStats.recordedDurationNanos / 1_000_000,
                                    outcome = outcomeFor(event.error),
                                    detail = if (event.hasError()) "CameraX error ${event.error}: ${event.cause?.message}" else null,
                                ),
                            )
                        }
                        else -> Unit // Status (every frame batch), Pause, Resume: not needed
                    }
                }
            null
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Could not start recording", e)
            RecorderProblem.CAMERA_UNAVAILABLE
        }
    }

    override fun stopSegment() {
        activeRecording?.stop()
    }

    private fun outcomeFor(error: Int): SegmentOutcome = when (error) {
        VideoRecordEvent.Finalize.ERROR_NONE -> SegmentOutcome.OK
        VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED -> SegmentOutcome.DURATION_LIMIT
        VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE -> SegmentOutcome.SOURCE_INACTIVE
        VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE -> SegmentOutcome.INSUFFICIENT_STORAGE
        VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA -> SegmentOutcome.NO_DATA
        else -> SegmentOutcome.FAILED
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
        /** How long to wait for the first tilt reading (it usually takes well under 100 ms). */
        const val TILT_WAIT_MS = 500L
        const val TAG = "KeepupRecorder"
        const val TARGET_BITRATE = 2_000_000 // 2 Mbit/s (1.7 looked too soft)
    }
}
