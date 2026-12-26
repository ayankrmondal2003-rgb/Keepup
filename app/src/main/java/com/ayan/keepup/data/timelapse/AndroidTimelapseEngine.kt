package com.ayan.keepup.data.timelapse

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Log
import com.ayan.keepup.domain.model.VideoQuality
import com.ayan.keepup.domain.repository.TimelapseEngine
import com.ayan.keepup.domain.repository.TimelapseMade
import com.ayan.keepup.domain.usecase.TimelapseMethod
import com.ayan.keepup.domain.usecase.TimelapsePlanner
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [TimelapseEngine] on Media3 (see [TimelapseRenderer]). Writes to "<out>.tmp" and only
 * renames it over [outPath] once it is complete, so a half-made file is never played
 * and an older time-lapse stays until the new one is ready.
 */
class AndroidTimelapseEngine @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val renderer: TimelapseRenderer,
) : TimelapseEngine {

    override suspend fun render(
        videoPaths: List<String>,
        targetSeconds: Int,
        outPath: String,
        allowFhd: Boolean,
        onProgress: (Float) -> Unit,
    ): TimelapseMade {
        val inputs = withContext(Dispatchers.IO) {
            videoPaths.mapNotNull { path -> durationOf(path)?.let { KeyframeSampler.Input(path, it) } }
        }
        check(inputs.isNotEmpty()) { "no playable video" }
        // A session records in one quality (fixed at Start), so the first segment tells.
        val source = withContext(Dispatchers.IO) { TimelapseRenderer.qualityOf(inputs.first().path) }
        val wanted = if (source == VideoQuality.FHD && allowFhd) VideoQuality.FHD else VideoQuality.HD
        val tmp = File("$outPath.tmp")
        val work = File(context.cacheDir, "timelapse")
        try {
            tmp.delete()
            val made = try {
                attempt(inputs, targetSeconds, tmp, work, wanted, onProgress)
                wanted
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A phone whose encoder can't make 1080p here: make it in 720p instead of failing.
                if (wanted == VideoQuality.HD) throw e
                Log.w(TAG, "1080p time-lapse failed, making it in 720p", e)
                tmp.delete()
                attempt(inputs, targetSeconds, tmp, work, VideoQuality.HD, onProgress)
                VideoQuality.HD
            }
            withContext(Dispatchers.IO) {
                check(tmp.length() > 0) { "the time-lapse came out empty" }
                val out = File(outPath)
                if (!tmp.renameTo(out)) {
                    out.delete()
                    check(tmp.renameTo(out)) { "couldn't save the time-lapse" }
                }
            }
            return TimelapseMade(source, made)
        } finally {
            tmp.delete()
        }
    }

    /** One quality: the planned method, and once more decoding everything if the quick keyframe method fails. */
    private suspend fun attempt(
        inputs: List<KeyframeSampler.Input>,
        targetSeconds: Int,
        tmp: File,
        work: File,
        quality: VideoQuality,
        onProgress: (Float) -> Unit,
    ) {
        try {
            renderer.render(inputs, targetSeconds, tmp.path, work, quality = quality, onProgress = onProgress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The quick keyframe method can fail on odd files (e.g. segments encoded
            // differently): fall back once to the slower decode-everything method.
            val plan = TimelapsePlanner.plan(inputs.sumOf { it.durationMs }, targetSeconds)
            if (plan?.method != TimelapseMethod.KEYFRAMES) throw e
            Log.w(TAG, "keyframe method failed, decoding everything instead", e)
            tmp.delete()
            renderer.render(inputs, targetSeconds, tmp.path, work, TimelapseMethod.REENCODE_ALL, quality, onProgress)
        }
    }

    /** The file's real length, or null if it is missing or unreadable. */
    private fun durationOf(path: String): Long? {
        if (!File(path).exists()) return null
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { it > 0 }
        } catch (e: Exception) {
            null
        } finally {
            r.release()
        }
    }

    private companion object {
        const val TAG = "KeepupTimelapse"
    }
}
