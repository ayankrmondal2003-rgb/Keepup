package com.ayan.keepup.data.sound

import android.content.Context
import androidx.annotation.OptIn
import androidx.annotation.RawRes
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.RawResourceDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.ayan.keepup.R
import com.ayan.keepup.core.util.AmbientPlayer
import com.ayan.keepup.domain.model.AmbientSound
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * [AmbientPlayer] with Media3 ExoPlayer. The sounds are short Ogg files in `res/raw`
 * that were made to loop seamlessly; REPEAT_MODE_ONE plays them over and over.
 *
 * ExoPlayer must be used from the main thread: the recording screen's ViewModel calls it
 * there. The player is made on the first [play], so choosing Silence costs nothing.
 */
@OptIn(UnstableApi::class)
class ExoAmbientPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) : AmbientPlayer {

    private var player: ExoPlayer? = null
    private var loaded: AmbientSound? = null

    override fun play(sound: AmbientSound) {
        val res = rawResource(sound) ?: return pause()
        val p = player ?: newPlayer().also { player = it }
        if (loaded != sound) {
            p.setMediaItem(MediaItem.fromUri(RawResourceDataSource.buildRawResourceUri(res)))
            p.prepare()
            loaded = sound
        }
        p.playWhenReady = true
    }

    override fun pause() {
        player?.playWhenReady = false
    }

    override fun release() {
        player?.release()
        player = null
        loaded = null
    }

    private fun newPlayer(): ExoPlayer = ExoPlayer.Builder(context).build().apply {
        repeatMode = Player.REPEAT_MODE_ONE
        volume = VOLUME
        // handleAudioFocus = true: Android pauses us for a call or when another app starts
        // playing, and we pause the user's own music while ours plays (one sound at a time).
        setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            /* handleAudioFocus = */ true,
        )
        // Headphones unplugged: stop rather than suddenly play out loud.
        setHandleAudioBecomingNoisy(true)
    }

    @RawRes
    private fun rawResource(sound: AmbientSound): Int? = when (sound) {
        AmbientSound.Silence -> null
        AmbientSound.Rain -> R.raw.ambient_rain
        AmbientSound.LoFi -> R.raw.ambient_lofi
        AmbientSound.Cafe -> R.raw.ambient_cafe
    }

    private companion object {
        /**
         * Fixed and quiet, a part of the phone's media volume. The files are all evened
         * out to about -24 LUFS, so each sound is equally loud.
         */
        const val VOLUME = 0.5f
    }
}
