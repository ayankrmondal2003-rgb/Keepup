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
 * Saves videos into Movies/Stoic and photo posts into Pictures/Stoic in the phone's gallery.
 *
 * - Android 10+: through MediaStore (the gallery's database). An app may add its own files
 *   there without any permission. The entry is marked "pending" while it is written, so
 *   the gallery never shows a half-copied file, and it is removed if copying fails.
 * - Android 8–9: MediaStore can't choose a folder there, so the file is written straight
 *   into the folder (this needs WRITE_EXTERNAL_STORAGE, declared only up to API 28),
 *   then the media scanner is told so the gallery picks it up.
 */
class AndroidGallery @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : Gallery {

    /** Where one kind of file goes. */
    private enum class Kind(val directory: String, val mimeType: String, val extension: String) {
        VIDEO(Environment.DIRECTORY_MOVIES, "video/mp4", ".mp4"),
        IMAGE(Environment.DIRECTORY_PICTURES, "image/png", ".png"),
    }

    override fun needsPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    override suspend fun saveVideo(path: String, fileName: String): String = save(File(path), fileName, Kind.VIDEO)

    override suspend fun saveImage(path: String, fileName: String): String = save(File(path), fileName, Kind.IMAGE)

    private suspend fun save(source: File, fileName: String, kind: Kind): String = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveWithMediaStore(source, fileName, kind) else saveAsFile(source, fileName, kind)
        "${kind.directory}/$FOLDER"
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun saveWithMediaStore(source: File, fileName: String, kind: Kind) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, kind.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${kind.directory}/$FOLDER")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = when (kind) {
            Kind.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            Kind.IMAGE -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val uri = checkNotNull(resolver.insert(collection, values)) { "the gallery refused the new file" }
        try {
            checkNotNull(resolver.openOutputStream(uri)) { "couldn't open the gallery file" }.use { out ->
                source.inputStream().use { it.copyTo(out) }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null) // nothing half-saved left behind
            throw e
        }
    }

    @Suppress("DEPRECATION") // getExternalStoragePublicDirectory is the way on Android 8–9
    private fun saveAsFile(source: File, fileName: String, kind: Kind) {
        val dir = File(Environment.getExternalStoragePublicDirectory(kind.directory), FOLDER).apply { mkdirs() }
        var target = File(dir, fileName)
        var n = 1
        while (target.exists()) target = File(dir, fileName.removeSuffix(kind.extension) + " (${n++})${kind.extension}")
        try {
            source.copyTo(target)
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf(kind.mimeType), null)
    }

    private companion object {
        const val FOLDER = "Stoic"
    }
}
