package com.sxsbsxs.biliandyt.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.io.File

@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
@Composable
fun LocalPlayerScreen(
    title: String,
    outputPath: String?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val mediaUri = remember(outputPath) {
        outputPath?.let { value ->
            if (value.startsWith("content://", ignoreCase = true) ||
                value.startsWith("file://", ignoreCase = true)
            ) Uri.parse(value) else Uri.fromFile(File(value).canonicalFile)
        }
    }
    var playbackError by remember(outputPath) { mutableStateOf<String?>(null) }

    val player = remember(mediaUri) {
        mediaUri?.let { uri ->
            val readable = if (uri.scheme == "content") {
                runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { true } }
                    .getOrDefault(false) == true
            } else {
                val file = File(uri.path.orEmpty())
                file.isFile && file.canRead()
            }
            if (!readable) null else ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
                playWhenReady = true
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        playbackError = error.message ?: "当前媒体格式无法播放。"
                    }
                })
            }
        }
    }

    DisposableEffect(player) {
        onDispose { player?.release() }
    }

    Column(
        Modifier.fillMaxSize().background(Color.Black)
    ) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF151515)).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("‹ 返回", color = Color.White) }
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1
            )
        }

        if (player != null) {
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        useController = true
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        keepScreenOn = true
                        this.player = player
                    }
                },
                update = { it.player = player },
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        } else {
            Box(
                Modifier.fillMaxWidth().weight(1f).background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "找不到可播放的本地文件。",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        playbackError?.let { error ->
            Surface(
                Modifier.fillMaxWidth().padding(12.dp),
                color = Color(0xFF3A2020),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(error, Modifier.padding(12.dp), color = Color.White)
            }
        }
    }
}
