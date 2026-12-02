package app.screenporch.tv.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * A calm evening outside: a soft breeze with the odd bird. Made on the fly (no sound files),
 * kept quiet, faded in over a few seconds, and stopped the moment the screen goes away.
 */
private class Ambience {
    private val rate = 48_000
    @Volatile private var running = true
    private val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
    private val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes((minBuf.takeIf { it > 0 } ?: (rate / 5)) * 4)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()

    private val thread = Thread {
        val rnd = Random(System.nanoTime())
        val buf = ShortArray(rate / 10) // 100 ms at a time
        var n = 0L
        var lp = 0.0      // breeze: noise through two gentle low-pass filters
        var lp2 = 0.0
        var nextChirp = rate * 2L
        var chirpAt = -1L
        var chirpNotes = 0
        var chirpBase = 3200.0
        runCatching { track.play() }
        while (running) {
            for (i in buf.indices) {
                val t = n + i
                val fade = (t / (rate * 4.0)).coerceAtMost(1.0) // 4 s fade-in
                lp += 0.0092 * (rnd.nextDouble(-1.0, 1.0) - lp)
                lp2 += 0.0092 * (lp - lp2)
                val gust = 0.6 + 0.4 * sin(2 * PI * t / (rate * 7.0))
                var s = lp2 * 1.8 * gust

                if (t >= nextChirp && chirpAt < 0) {
                    chirpAt = t; chirpNotes = 2 + rnd.nextInt(3); chirpBase = 2800.0 + rnd.nextDouble() * 1400.0
                }
                if (chirpAt >= 0) {
                    val noteLen = rate * 0.09
                    val gap = rate * 0.05
                    val k = (t - chirpAt).toDouble()
                    val idx = (k / (noteLen + gap)).toInt()
                    if (idx >= chirpNotes) {
                        chirpAt = -1; nextChirp = t + (rate * (2.5 + rnd.nextDouble() * 4.0)).toLong()
                    } else {
                        val inNote = k - idx * (noteLen + gap)
                        if (inNote < noteLen) {
                            val u = inNote / noteLen
                            val f = chirpBase * (1.0 + 0.25 * u) * (if (idx % 2 == 1) 1.08 else 1.0)
                            val env = sin(PI * u) * exp(-2.0 * u)
                            s += 0.22 * env * sin(2 * PI * f * inNote / rate)
                        }
                    }
                }
                buf[i] = (s * fade * 0.18 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            n += buf.size
            if (track.write(buf, 0, buf.size) < 0) break
        }
        runCatching { track.stop() }
        track.release()
    }.apply { isDaemon = true; name = "ambience" }

    fun start() = thread.start()
    fun stop() { running = false }
}

/** Plays the evening sounds while this is on screen and resumed. */
@Composable
fun EveningSounds(enabled: Boolean) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(enabled, lifecycle) {
        var current: Ambience? = null
        fun start() {
            if (enabled && current == null) current = runCatching { Ambience().also { it.start() } }.getOrNull()
        }
        fun stop() {
            current?.stop()
            current = null
        }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE -> stop()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            stop()
        }
    }
}
