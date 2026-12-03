package app.screenporch.tv.ui

import android.content.res.Resources
import androidx.compose.ui.platform.LocalContext
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import java.util.concurrent.CountDownLatch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Real field recording, loaded off the UI thread and looped sample-for-sample. No intro fade. */
private class Ambience(private val resources: Resources, private val recording: Int) {
    @Volatile private var running = true
    private val stopSignal = CountDownLatch(1)
    private val thread = Thread {
        var track: AudioTrack? = null
        try {
            val pcm = resources.openRawResource(recording).use { it.readBytes() }
            if (!running) return@Thread
            check(pcm.isNotEmpty() && pcm.size % 4 == 0) { "Invalid calm recording" }
            val player = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(24_000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(pcm.size)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track = player
            check(player.write(pcm, 0, pcm.size) == pcm.size) { "Could not load calm recording" }
            check(player.setLoopPoints(0, pcm.size / 4, -1) == AudioTrack.SUCCESS) { "Could not loop calm recording" }
            if (running) {
                player.play()
                app.screenporch.tv.data.Diag.event("audio.recording.started")
            }
            stopSignal.await()
        } catch (e: Exception) {
            app.screenporch.tv.data.Diag.fail("audio.play", e)
        } finally {
            track?.let { player ->
                runCatching { player.stop() }
                player.release()
            }
        }
    }.apply { isDaemon = true; name = "calm-recording" }

    fun start() = thread.start()
    fun stop() {
        running = false
        stopSignal.countDown()
    }
}

/** Plays the nature recording while this screen is resumed. */
@Composable
fun EveningSounds(enabled: Boolean, scene: CalmScene) {
    val recording = scene.recording
    val resources = LocalContext.current.resources
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(enabled, lifecycle, resources, recording) {
        var current: Ambience? = null
        fun start() {
            if (enabled && current == null) current = runCatching { Ambience(resources, recording).also { it.start() } }
                .onFailure { app.screenporch.tv.data.Diag.fail("audio.start", it) }
                .getOrNull()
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
