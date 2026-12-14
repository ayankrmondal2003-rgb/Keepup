package com.ayan.keepup.data.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** Where the share sheets (Figma 03c video, 03d post) send the file. Save is not an Intent. */
enum class ShareTarget { InstagramStory, InstagramReel, InstagramPost, WhatsAppStatus, MoreApps }

/**
 * Builds the Intent that hands the video (MP4) or photo post (PNG) to another app.
 *
 * Other apps can't read our private files directly, so the file is shared through a
 * FileProvider: a `content://` link plus a one-time read grant (declared in the manifest,
 * limited to the `cache/shared` folder by `res/xml/shared_files.xml`).
 *
 * There is no Meta app ID (owner's decision), so Instagram's "add to story" API can't be
 * used. Instead this asks Android which of Instagram's screens accept a shared video and
 * picks its Story, Reel or Feed one by name; if Instagram changes those names, the file goes to
 * Instagram's normal share screen (which asks Story / Reel / Feed / Message). WhatsApp has
 * no public Status entry: its share screen lists "My status" first. An app that isn't
 * installed falls back to the Android share sheet. (`<queries>` in the manifest lets us
 * see these apps on Android 11+.)
 */
class StoryShareIntents @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    fun forFile(path: String, target: ShareTarget): Intent {
        val send = sendIntent(path)
        val direct = when (target) {
            ShareTarget.InstagramStory -> instagram(send, "story")
            ShareTarget.InstagramReel -> instagram(send, "reel", "clips")
            ShareTarget.InstagramPost -> instagram(send, "feed")
            ShareTarget.WhatsAppStatus -> WHATSAPP_PACKAGES.firstNotNullOfOrNull { pkg -> Intent(send).setPackage(pkg).takeIf(::resolves) }
            ShareTarget.MoreApps -> null
        }
        return direct ?: chooser(send)
    }

    /** The share sheet; used too if the chosen app is found but then can't be opened. */
    fun chooser(send: Intent): Intent =
        Intent.createChooser(Intent(send).setPackage(null).setComponent(null), "Share")

    private fun sendIntent(path: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))
        return Intent(Intent.ACTION_SEND).apply {
            type = if (path.endsWith(".png")) "image/png" else "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri) // carries the read grant through the chooser
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Instagram's share screen whose class name mentions one of [words], else its default one. */
    private fun instagram(send: Intent, vararg words: String): Intent? {
        val toInstagram = Intent(send).setPackage(INSTAGRAM)
        val screens = context.packageManager.queryIntentActivities(toInstagram, PackageManager.MATCH_DEFAULT_ONLY)
        if (screens.isEmpty()) return null
        val match = screens.firstOrNull { info -> words.any { info.activityInfo.name.contains(it, ignoreCase = true) } }
        return if (match != null) Intent(send).setClassName(INSTAGRAM, match.activityInfo.name) else toInstagram
    }

    private fun resolves(intent: Intent): Boolean = intent.resolveActivity(context.packageManager) != null

    companion object {
        const val INSTAGRAM = "com.instagram.android"
        private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
    }
}
