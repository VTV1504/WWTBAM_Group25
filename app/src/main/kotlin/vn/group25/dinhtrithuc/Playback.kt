package vn.group25.dinhtrithuc

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import kotlinx.coroutines.delay

@Composable
internal fun Playback(studio: Studio, foreground: Boolean) {
    val mix = Soundtrack.mix(studio.game)
    val gain = if (studio.muted) 0f else 1f
    if (mix.effect == Soundtrack.INTRO) {
        IntroPlayback(studio, foreground, gain)
        return
    }
    Track(mix.music, foreground && !mix.pauseMusic, gain * mix.musicVolume, loop = true)
    Track(mix.effect, foreground, gain * mix.effectVolume, loop = false, studio = studio)
}

@Composable
private fun IntroPlayback(studio: Studio, foreground: Boolean, gain: Float) {
    // Give the decoder its own surface, independent of Compose's GPU textures.
    // SurfaceHolder can reuse the same Surface object after a trip to Home.
    val output = remember { mutableStateOf<Surface?>(null, neverEqualPolicy()) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val aspect = 1290f / 720f
        val width = maxOf(maxWidth, maxHeight * aspect)
        AndroidView(modifier = Modifier.requiredSize(width, width / aspect), factory = { ctx ->
            SurfaceView(ctx).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) { output.value = holder.surface }
                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
                    override fun surfaceDestroyed(holder: SurfaceHolder) { output.value = null }
                })
            }
        })
    }
    val surface = output.value
    Track(Soundtrack.INTRO, foreground && surface != null, gain, loop = false,
        studio = studio, videoOutput = surface)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun Track(path: String?, active: Boolean, gain: Float, loop: Boolean,
                  studio: Studio? = null, videoOutput: Surface? = null) {
    val context = LocalContext.current.applicationContext
    // Keep the playback thread alive between questions, but free the decoder when idle.
    val player = remember(context, loop) {
        ExoPlayer.Builder(context, QuizRenderers(context)).build().apply {
            skipSilenceEnabled = false
            playbackParameters = PlaybackParameters.DEFAULT
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_GAME)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(), false)
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    if (path == null) return
    val item = remember(path) { MediaItem.fromUri(Uri.Builder().scheme("asset").path("/$path").build()) }
    var ended by remember(player, path) { mutableStateOf(false) }
    if (videoOutput != null) {
        DisposableEffect(player, videoOutput) {
            player.setVideoSurface(videoOutput)
            onDispose {
                player.pause()
                player.clearVideoSurface(videoOutput)
            }
        }
    }

    DisposableEffect(player, path) {
        val listener = object : Player.Listener {
            private var since = 0L
            private var playedMs = 0L
            override fun onRenderedFirstFrame() {
                Log.d("QuizVideo", "$path first frame at ${player.currentPosition}ms")
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val now = SystemClock.elapsedRealtime()
                if (isPlaying) since = now
                else if (since != 0L) {
                    playedMs += now - since
                    since = 0L
                }
                Log.d("QuizAudio", "$path playing=$isPlaying position=${player.currentPosition}ms " +
                    "played=${playedMs}ms speed=${player.playbackParameters.speed}")
            }
            override fun onPlayerError(error: PlaybackException) {
                Log.e("QuizAudio", "Cannot play $path", error)
                // Recovery below owns retries. A decoder failure is not a game transition.
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state != Player.STATE_ENDED) return
                // Drain the last samples before repeating. On virtual devices, queuing the
                // next period ahead of time can leave the mixer buffering at the loop seam.
                if (loop) player.seekToDefaultPosition() else ended = true
            }
        }
        val stats = object : AnalyticsListener {
            var underruns = 0
            override fun onAudioUnderrun(eventTime: AnalyticsListener.EventTime, bufferSize: Int,
                                         bufferSizeMs: Long, elapsedSinceLastFeedMs: Long) {
                underruns++
            }
        }
        player.addAnalyticsListener(stats)
        player.addListener(listener)
        player.volume = gain
        player.playWhenReady = active
        player.setMediaItem(item)
        player.prepare()
        onDispose {
            Log.d("QuizAudio", "$path underruns=${stats.underruns}")
            player.removeAnalyticsListener(stats)
            player.removeListener(listener)
            player.pause()
            player.stop()
            player.clearMediaItems()
        }
    }
    LaunchedEffect(player, path, active, gain) {
        player.volume = gain
        player.playWhenReady = active
    }
    LaunchedEffect(player, path, active, ended) {
        if (!active || ended) return@LaunchedEffect
        val recovery = PlaybackRecovery()
        while (true) {
            delay(1000)
            if (ended || player.playbackState == Player.STATE_ENDED) break
            val position = player.currentPosition
            when (recovery.check(position, player.playerError != null)) {
                Recovery.WAIT -> Unit
                Recovery.RETRY -> {
                    Log.w("QuizAudio", "Retry $path at ${position}ms")
                    player.stop()
                    player.setMediaItem(item, position)
                    player.prepare()
                }
                Recovery.FAILED -> {
                    Log.e("QuizAudio", "Playback exhausted retries for $path")
                    player.stop()
                    ended = true
                    break
                }
            }
        }
    }
    if (studio != null) MonitorTrack(studio, player, active, ended)
}

internal enum class Recovery { WAIT, RETRY, FAILED }

// Sample active playback once a second. A healthy loop can wrap back to zero.
internal class PlaybackRecovery {
    private var previous = 0L
    private var stalled = 0
    private var retries = 0
    private var healthy = 0

    fun check(position: Long, failed: Boolean): Recovery {
        if (!failed && previous != position) {
            previous = position
            stalled = 0
            if (++healthy >= 5) retries = 0
            return Recovery.WAIT
        }
        healthy = 0
        if (!failed && ++stalled < 4) return Recovery.WAIT
        stalled = 0
        return if (++retries <= 2) Recovery.RETRY else Recovery.FAILED
    }
}

@Composable
private fun MonitorTrack(studio: Studio, player: Player, active: Boolean, ended: Boolean) {
    val g = studio.game
    LaunchedEffect(player, active, ended, g.phase, g.number, g.help) {
        if (!active) return@LaunchedEffect
        if (g.phase == Phase.HELP && (g.help == Help.FRIEND || g.help == Help.WISE)) {
            // Continue monitoring after early EOF or a decoder failure.
            while (!studio.canClose && studio.game.phase == Phase.HELP) {
                studio.checkCallClock(g.number, g.help)
                delay(500)
            }
            return@LaunchedEffect
        }
        if (ended) {
            studio.effectEnded(g.phase, g.number, g.help)
        } else if (g.phase == Phase.MOVE) {
            // Use the audio clock, including decoder startup, pauses and retries.
            while (studio.moveProgress.value < 1f) {
                if (player.isPlaying) studio.updateMove(g.number, player.currentPosition)
                delay(32)
            }
        } else if (g.phase == Phase.LOADING) {
            while (true) {
                if (player.duration > 0) studio.updateLoading(player.currentPosition.toInt(), player.duration.toInt())
                delay(80)
            }
        }
    }
}
