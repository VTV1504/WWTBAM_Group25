package vn.group25.dinhtrithuc

import android.content.Context
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class QuizRenderers(context: Context) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean,
                                enableAudioTrackPlaybackParams: Boolean): AudioSink {
        // AudioTrack owns the sample clock. A second wall-clock limiter can reject
        // writes while the device queue is already empty after a scheduling stall.
        return DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(false)
            .setAudioTrackBufferSizeProvider(DefaultAudioTrackBufferSizeProvider.Builder()
                .setMinPcmBufferDurationUs(600_000).build())
            .build()
    }
}
