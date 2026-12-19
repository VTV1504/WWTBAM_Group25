package vn.group25.dinhtrithuc

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.Format
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer

// A virtual audio device can consume PCM faster than real time even at speed 1.
// Allow a small prebuffer, without accumulating catch-up credit during stalls or pauses.
internal class AudioPacer(private val bufferUs: Long) {
    private var running = false
    private var lastUs = 0L
    private var queuedUs = 0L

    fun setRunning(value: Boolean, nowUs: Long) {
        advance(nowUs)
        running = value
    }

    private fun advance(nowUs: Long) {
        if (running) queuedUs = (queuedUs - (nowUs - lastUs)).coerceAtLeast(0L)
        lastUs = nowUs
    }

    fun canWrite(nowUs: Long): Boolean {
        advance(nowUs)
        return queuedUs < bufferUs
    }

    fun written(bytes: Int, bytesPerSecond: Int) {
        queuedUs += bytes * 1_000_000L / bytesPerSecond
    }

    fun flush() { queuedUs = 0 }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class QuizRenderers(context: Context, private val loop: Boolean) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean,
                                enableAudioTrackPlaybackParams: Boolean): AudioSink {
        // Keep the PCM queue and the real-time limiter in sync. A larger native queue alone
        // cannot absorb a scheduling delay if the limiter still caps it at 220 ms.
        val bufferUs = if (loop) 520_000 else 440_000
        val sink = DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioTrackBufferSizeProvider(DefaultAudioTrackBufferSizeProvider.Builder()
                .setMinPcmBufferDurationUs(bufferUs).build())
            .build()
        return object : ForwardingAudioSink(sink) {
            // Give the long music bed more room to absorb scheduling stalls than a short effect.
            private val pace = AudioPacer(bufferUs.toLong())
            private var bytesPerSecond = 0
            private fun nowUs() = SystemClock.elapsedRealtimeNanos() / 1000

            override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
                super.configure(inputFormat, specifiedBufferSize, outputChannels)
                bytesPerSecond = if (Util.isEncodingLinearPcm(inputFormat.pcmEncoding))
                    inputFormat.sampleRate * Util.getPcmFrameSize(inputFormat.pcmEncoding, inputFormat.channelCount)
                else 0
            }

            override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long,
                                      encodedAccessUnitCount: Int): Boolean {
                // Returning false asks Media3 to retry this buffer on the playback thread.
                // Account only for bytes consumed, including partial writes.
                if (bytesPerSecond <= 0 || !buffer.hasRemaining())
                    return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
                if (!pace.canWrite(nowUs())) return false
                val start = buffer.position()
                val complete = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
                pace.written(buffer.position() - start, bytesPerSecond)
                return complete
            }

            override fun play() {
                super.play()
                pace.setRunning(true, nowUs())
            }

            override fun pause() {
                pace.setRunning(false, nowUs())
                super.pause()
            }

            override fun flush() {
                pace.flush()
                super.flush()
            }

            override fun reset() {
                pace.setRunning(false, nowUs())
                pace.flush()
                super.reset()
            }
        }
    }
}
