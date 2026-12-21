package com.example.data.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.sqrt

data class RecordedVoiceSample(
    val wavBytes: ByteArray,
    val metrics: SampleAcousticMetrics
)

class VoiceSampleRecorder(
    private val sampleRateHz: Int = 16_000,
    private val maxDurationSeconds: Int = 15
) {
    @Volatile
    private var recording = false
    private var audioRecord: AudioRecord? = null

    val isRecording: Boolean get() = recording

    @SuppressLint("MissingPermission")
    suspend fun recordUntilStopped(
        onProgress: (elapsedSec: Float, level: Float) -> Unit
    ): RecordedVoiceSample = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRateHz / 2)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            error("Microphone recorder failed to initialize on this device.")
        }

        audioRecord = recorder
        recording = true
        val pcmOut = ByteArrayOutputStream()
        val readBuf = ByteArray(2048)
        val startMs = System.currentTimeMillis()
        val maxMs = maxDurationSeconds * 1000L

        try {
            recorder.startRecording()
            while (recording && currentCoroutineContext().isActive) {
                val elapsedMs = System.currentTimeMillis() - startMs
                if (elapsedMs >= maxMs) break
                val read = recorder.read(readBuf, 0, readBuf.size)
                if (read > 0) {
                    pcmOut.write(readBuf, 0, read)
                    // Calculate instantaneous normalized RMS level for live waveform bar
                    var sumSq = 0.0
                    var i = 0
                    val samples = read / 2
                    while (i + 1 < read) {
                        val s = ((readBuf[i + 1].toInt() shl 8) or (readBuf[i].toInt() and 0xFF)).toShort()
                        val n = s / 32768.0
                        sumSq += n * n
                        i += 2
                    }
                    val level = if (samples > 0) (sqrt(sumSq / samples).toFloat() * 4.2f).coerceIn(0f, 1f) else 0f
                    withContext(Dispatchers.Main) {
                        onProgress(elapsedMs / 1000f, level)
                    }
                }
            }
        } finally {
            recording = false
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            audioRecord = null
        }

        val pcmBytes = pcmOut.toByteArray()
        require(pcmBytes.size >= sampleRateHz) {
            "Sample was too short — please speak for at least 1 second."
        }
        val metrics = AudioWavUtil.analyzePcm16Mono(pcmBytes, sampleRateHz)
        val wavBytes = AudioWavUtil.wrapPcm16MonoToWav(pcmBytes, sampleRateHz)
        RecordedVoiceSample(wavBytes = wavBytes, metrics = metrics)
    }

    fun stop() {
        recording = false
    }

    fun release() {
        recording = false
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
    }
}
