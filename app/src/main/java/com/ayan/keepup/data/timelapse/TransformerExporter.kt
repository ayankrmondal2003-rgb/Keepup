package com.ayan.keepup.data.timelapse

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Runs a Media3 [Transformer] export as a suspend function: joins [items] in order,
 * re-encodes them (H.264, portrait 720×1280 from the effects), and writes [outPath].
 * Cancelling the coroutine cancels the export. Transformer must be driven from a thread
 * with a Looper; we use the main thread (the heavy work runs on its own threads).
 */
@OptIn(UnstableApi::class)
class TransformerExporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    suspend fun export(
        items: List<EditedMediaItem>,
        outPath: String,
        videoBitrate: Int,
        onProgress: (Float) -> Unit = {},
    ): ExportResult = withContext(Dispatchers.Main) {
        val encoders = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(videoBitrate).build())
            .build()
        val composition = Composition.Builder(EditedMediaItemSequence.Builder(items).build()).build()

        coroutineScope {
            var transformer: Transformer? = null
            val poll = launch {
                val holder = ProgressHolder()
                while (true) {
                    delay(500)
                    val t = transformer ?: continue
                    if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress / 100f)
                }
            }
            try {
                suspendCancellableCoroutine { cont ->
                    val t = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setPortraitEncodingEnabled(true)
                        .setEncoderFactory(encoders)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                cont.resume(exportResult)
                            }

                            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                                cont.resumeWithException(exportException)
                            }
                        })
                        .build()
                    transformer = t
                    // Cancellation can arrive on any thread; Transformer must be told on its own.
                    cont.invokeOnCancellation { mainHandler.post { t.cancel() } }
                    t.start(composition, outPath)
                }
            } finally {
                poll.cancel()
            }
        }
    }
}
