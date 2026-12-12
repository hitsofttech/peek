package com.mustafashakir.peek.ui.instagram

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import com.mustafashakir.peek.PeekApplication

/** Record once per player session, after a frame was displayed and playback really began. */
@Composable
internal fun TrackPlayback(player: Player?, owner: String, url: String, title: String, image: String) {
    if (player == null) return
    val library = (LocalContext.current.applicationContext as? PeekApplication)?.library
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, url, lifecycle) {
        var rendered = false
        var recorded = false
        var resume = false
        fun record() {
            if (!recorded && rendered && player.isPlaying && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                recorded = true
                library?.watched(owner, url, title, image)
            }
        }
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                rendered = true
                record()
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) = record()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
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
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
        }
    }
}
