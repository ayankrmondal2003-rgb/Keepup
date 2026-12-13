package com.ayan.keepup.data.storage

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.ayan.keepup.domain.repository.Gallery
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Saves videos into the phone's gallery, in Movies/Keepup.
 *
 * - Android 10+: through MediaStore (the gallery's database). An app may add its own files
 *   there without any permission. The entry is marked "pending" while it is written, so
 *   the gallery never shows a half-copied video, and it is removed if copying fails.
 * - Android 8–9: MediaStore can't choose a folder there, so the file is written straight
 *   into Movies/Keepup (this needs WRITE_EXTERNAL_STORAGE, declared only up to API 28),
 *   then the media scanner is told so the gallery picks it up.
 */
class AndroidGallery @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : Gallery {

    override fun needsPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    override suspend fun saveVideo(path: String, fileName: String): String = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveWithMediaStore(File(path), fileName) else saveAsFile(File(path), fileName)
        "${Environment.DIRECTORY_MOVIES}/$FOLDER"
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun saveWithMediaStore(source: File, fileName: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$FOLDER")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)) {
            "the gallery refused the new video"
        }
        try {
            checkNotNull(resolver.openOutputStream(uri)) { "couldn't open the gallery file" }.use { out ->
                source.inputStream().use { it.copyTo(out) }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null) // no half-saved video left behind
            throw e
        }
    }

    @Suppress("DEPRECATION") // getExternalStoragePublicDirectory is the way on Android 8–9
    private fun saveAsFile(source: File, fileName: String) {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), FOLDER).apply { mkdirs() }
        var target = File(dir, fileName)
        var n = 1
        while (target.exists()) target = File(dir, fileName.removeSuffix(".mp4") + " (${n++}).mp4")
        try {
            source.copyTo(target)
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf("video/mp4"), null)
    }

    private companion object {
        const val FOLDER = "Keepup"
    }
}
