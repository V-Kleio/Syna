package com.lgtm.syna.ui.screen.chat

import android.content.Context
import android.media.MediaRecorder
import android.os.SystemClock
import java.io.File

/** A finished voice note, ready to hand to the attachment repository. */
data class VoiceClip(
    val bytes: ByteArray,
    val durationMs: Long,
)

/**
 * Small MediaRecorder wrapper for tap-to-record voice notes.
 *
 * The app owns the temporary file; [stop] reads it into memory and deletes it, so the
 * attachment repository remains the only place that persists file bytes.
 */
class VoiceRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L
    private var accumulatedMs = 0L
    private var paused = false

    val isRecording: Boolean get() = recorder != null
    val isPaused: Boolean get() = paused

    /** Active recording time, excluding any paused periods. */
    fun elapsedMs(): Long =
        accumulatedMs + if (paused) 0L else (SystemClock.elapsedRealtime() - startedAt)

    fun start(): Result<Unit> = runCatching {
        check(recorder == null) { "A recording is already running" }
        val output = File.createTempFile("syna-voice-", ".m4a", context.cacheDir)
        val media = MediaRecorder(context).apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioChannels(1)
            setAudioSamplingRate(44_100)
            setAudioEncodingBitRate(96_000)
            setMaxFileSize(MAX_BYTES)
            setOutputFile(output.absolutePath)
            prepare()
            start()
        }
        recorder = media
        file = output
        startedAt = SystemClock.elapsedRealtime()
        accumulatedMs = 0L
        paused = false
    }.onFailure {
        release()
        file?.delete()
        file = null
        accumulatedMs = 0L
        paused = false
    }

    fun pause(): Result<Unit> = runCatching {
        val media = checkNotNull(recorder) { "No recording is running" }
        check(!paused) { "The recording is already paused" }
        media.pause()
        accumulatedMs += SystemClock.elapsedRealtime() - startedAt
        paused = true
    }

    fun resume(): Result<Unit> = runCatching {
        val media = checkNotNull(recorder) { "No recording is running" }
        check(paused) { "The recording is not paused" }
        media.resume()
        startedAt = SystemClock.elapsedRealtime()
        paused = false
    }

    fun stop(): Result<VoiceClip> = runCatching {
        val media = checkNotNull(recorder) { "No recording is running" }
        val output = checkNotNull(file) { "Recording file is missing" }
        val duration = elapsedMs().coerceAtMost(MAX_DURATION_MS)
        try {
            if (paused) runCatching { media.resume() }
            media.stop()
        } finally {
            media.release()
            recorder = null
            startedAt = 0L
            accumulatedMs = 0L
            paused = false
        }
        val bytes = output.readBytes()
        output.delete()
        file = null
        require(bytes.isNotEmpty()) { "The voice note is empty" }
        require(duration >= MIN_DURATION_MS) { "The voice note is too short. Tap stop after a moment." }
        require(bytes.size <= MAX_BYTES) { "The voice note is too large" }
        VoiceClip(bytes = bytes, durationMs = duration)
    }.onFailure {
        cancel()
    }

    fun cancel() {
        runCatching { recorder?.stop() }
        release()
        file?.delete()
        file = null
        startedAt = 0L
        accumulatedMs = 0L
        paused = false
    }

    private fun release() {
        runCatching { recorder?.release() }
        recorder = null
    }

    private companion object {
        const val MAX_DURATION_MS = 60_000L
        const val MAX_BYTES = 20L * 1024 * 1024
        const val MIN_DURATION_MS = 350L
    }
}
