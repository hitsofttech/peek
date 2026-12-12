package com.mustafashakir.peek.ui.instagram

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import com.mustafashakir.peek.PeekApplication

internal val LocalPlaybackLibrary = androidx.compose.runtime.staticCompositionLocalOf<com.mustafashakir.peek.data.instagram.VideoLibrary?> { null }

/** Record once per player session, after a frame was displayed and playback really began. */
@Composable
internal fun TrackPlayback(player: Player?, owner: String, url: String, title: String, image: String) {
    if (player == null) return
    val library = LocalPlaybackLibrary.current ?: (LocalContext.current.applicationContext as? PeekApplication)?.library
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, url, lifecycle) {
        var rendered = false
        var started = 0L
        var playingSince = 0L
        var elapsed = 0L
        var completed = false
        fun stopClock() {
            if (playingSince != 0L) {
                elapsed += android.os.SystemClock.elapsedRealtime() - playingSince
                playingSince = 0L
            }
        }
        var resume = false
        fun record() {
            if (rendered && player.isPlaying && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                if (started == 0L) started = library?.watched(owner, url, title, image) ?: 0L
                if (playingSince == 0L) playingSince = android.os.SystemClock.elapsedRealtime()
            }
        }
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                rendered = true
                record()
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) record() else stopClock()
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) completed = true
            }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) completed = true
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    stopClock()
                    resume = player.playWhenReady
                    player.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (resume) player.play()
                    record()
                }
                else -> Unit
            }
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        onDispose {
            stopClock()
            library?.finishPlayback(url, started, elapsed, completed)
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
        }
    }
}
