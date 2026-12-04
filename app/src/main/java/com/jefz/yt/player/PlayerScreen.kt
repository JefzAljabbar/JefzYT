package com.jefz.yt.player

import android.content.Context
import android.view.ViewGroup
import androidx.compose.runtime.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.Modifier
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.jefz.yt.extractor.YtRepository

@Composable
fun PlayerScreen(videoUrl: String, modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val player = remember { ExoPlayer.Builder(ctx).build() }
    LaunchedEffect(videoUrl) {
        runCatching { YtRepository.streamUrl(videoUrl) }.onSuccess {
            player.setMediaItem(MediaItem.fromUri(it)); player.prepare(); player.playWhenReady = true
        }
    }
    DisposableEffect(Unit) { onDispose { player.release() } }
    AndroidView(modifier = modifier, factory = { c: Context ->
        PlayerView(c).apply {
            this.player = player
            layoutParams = ViewGroup.LayoutParams(-1, -1)
        }
    })
}
