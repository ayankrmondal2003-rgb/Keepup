package com.ayan.keepup.data.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/**
 * Builds the Intent that hands a story video to another app.
 *
 * Other apps can't read our private files directly, so the file is shared through a
 * FileProvider: a `content://` link plus a one-time read grant (declared in the manifest,
 * limited to the `cache/shared` folder by `res/xml/shared_files.xml`).
 *
 * Instagram installed → straight to Instagram with a normal share (no Meta app ID needed);
 * Instagram then asks where it goes: Story, Reels, Feed or a message. Otherwise → the
 * Android share sheet. (Instagram is listed under `<queries>` in the manifest, or Android 11+
 * would hide it from us.)
 */
class StoryShareIntents @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    fun forVideo(path: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri) // carries the read grant through the chooser
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val instagram = Intent(send).setPackage(INSTAGRAM)
        return if (instagram.resolveActivity(context.packageManager) != null) instagram else chooser(send)
    }

    /** The share sheet; used too if Instagram is found but then can't be opened. */
    fun chooser(send: Intent): Intent = Intent.createChooser(Intent(send).setPackage(null), "Share your time-lapse")

    companion object {
        const val INSTAGRAM = "com.instagram.android"
    }
}
