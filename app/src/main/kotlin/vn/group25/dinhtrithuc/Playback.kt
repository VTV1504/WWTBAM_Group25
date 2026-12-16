package vn.group25.dinhtrithuc

import android.graphics.Matrix
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.view.TextureView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import kotlinx.coroutines.delay

@Composable
internal fun Playback(studio: Studio, foreground: Boolean, canAdvance: Boolean) {
    val mix = Soundtrack.mix(studio.game)
    val gain = if (studio.muted) 0f else 1f
    // Independent slots keep the background decoder alive across effects and dialog changes.
    if (mix.music != null) {
        Track(mix.music, foreground && !mix.pauseMusic, gain * mix.musicVolume, loop = true)
    }
    if (mix.effect != null) {
        Track(mix.effect, foreground, gain * mix.effectVolume, loop = false, studio = studio, canAdvance = canAdvance)
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun Track(path: String, active: Boolean, gain: Float, loop: Boolean, studio: Studio? = null, canAdvance: Boolean = true) {
    val context = LocalContext.current.applicationContext
    val player = remember(path) { ExoPlayer.Builder(context, QuizRenderers(context, loop)).build() }
    var ended by remember(player) { mutableStateOf(false) }
    if (path == Soundtrack.INTRO) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
            TextureView(ctx).apply {
                addOnLayoutChangeListener { v,_,_,_,_,_,_,_,_ ->
                    if (v.width > 0 && v.height > 0) {
                        val ratio = 1290f * v.height / (720f * v.width)
                        setTransform(Matrix().apply {
                            setScale(maxOf(1f,ratio),maxOf(1f,1f/ratio),v.width/2f,v.height/2f)
                        })
                    }
                }
                player.setVideoTextureView(this)
            }
        })
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            private var since = 0L
            private var playedMs = 0L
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
                ended = true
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
        player.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_GAME)
            .setContentType(if (loop) C.AUDIO_CONTENT_TYPE_MUSIC else C.AUDIO_CONTENT_TYPE_MOVIE)
            .build(), false)
        player.playbackParameters = PlaybackParameters.DEFAULT
        val uri = Uri.Builder().scheme("asset").path("/$path").build()
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        onDispose {
            Log.d("QuizAudio", "$path underruns=${stats.underruns}")
            player.removeAnalyticsListener(stats)
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player, active, gain) {
        player.volume = gain
        player.playWhenReady = active
    }
    if (studio != null) MonitorTrack(studio, player, active && canAdvance, ended)
}

@Composable
private fun MonitorTrack(studio: Studio, player: Player, active: Boolean, ended: Boolean) {
    val g = studio.game
    LaunchedEffect(player, active, ended, g.phase, g.number, g.help) {
        if (!active) return@LaunchedEffect
        if (ended) {
            val current = studio.game
            if (current.phase != g.phase || current.number != g.number || current.help != g.help)
                return@LaunchedEffect
            when (g.phase) {
                Phase.HELP -> if (g.help == Help.HALF) studio.next() else studio.tick(0, true)
                Phase.INTRO, Phase.LOADING, Phase.MOVE, Phase.LOCKED, Phase.REVEAL -> studio.next()
                else -> Unit
            }
        } else if (g.phase == Phase.LOADING) {
            while (true) {
                if (player.duration > 0) studio.updateLoading(player.currentPosition.toInt(), player.duration.toInt())
                delay(80)
            }
        } else if (g.phase == Phase.HELP && g.help != Help.HALF) {
            while (!studio.canClose) {
                studio.tick(player.currentPosition.toInt())
                delay(80)
            }
        }
    }
}
