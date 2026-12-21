package com.example.data.audio

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class AudioExportResult(
    val success: Boolean,
    val fileName: String,
    val locationLabel: String,
    val uri: Uri? = null,
    val byteSize: Int = 0,
    val errorMessage: String? = null
)

data class SampleAcousticMetrics(
    val durationSec: Float,
    val rmsLevel: Float,
    val estimatedPitchHz: Int,
    val peakNormalized: Float
)

object AudioWavUtil {

    /**
     * Extracts sample rate from mime types like "audio/L16;codec=pcm;rate=24000" or defaults to 24000 Hz.
     */
    fun parseSampleRateFromMime(mimeType: String?): Int {
        val rateMatch = Regex("rate=(\\d+)").find(mimeType.orEmpty().lowercase())
        return rateMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 48000) ?: 24_000
    }

    /**
     * Returns true when [bytes] already begin with a RIFF/WAVE header.
     */
    fun isWavBytes(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()

    /**
     * Wraps raw signed 16-bit little-endian mono PCM bytes into a standard 44-byte RIFF/WAVE file.
     */
    fun wrapPcm16MonoToWav(pcmBytes: ByteArray, sampleRateHz: Int): ByteArray {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRateHz * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val totalDataLen = pcmBytes.size + 36

        val out = ByteBuffer.allocate(44 + pcmBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        out.put("RIFF".toByteArray(Charsets.US_ASCII))
        out.putInt(totalDataLen)
        out.put("WAVE".toByteArray(Charsets.US_ASCII))
        out.put("fmt ".toByteArray(Charsets.US_ASCII))
        out.putInt(16) // PCM subchunk size
        out.putShort(1) // PCM format = 1
        out.putShort(channels.toShort())
        out.putInt(sampleRateHz)
        out.putInt(byteRate)
        out.putShort(blockAlign.toShort())
        out.putShort(bitsPerSample.toShort())
        out.put("data".toByteArray(Charsets.US_ASCII))
        out.putInt(pcmBytes.size)
        out.put(pcmBytes)
        return out.array()
    }

    /**
     * Computes duration in milliseconds from a 16-bit mono PCM WAV byte array.
     */
    fun computeWavDurationMs(wavBytes: ByteArray, fallbackSampleRate: Int = 24_000): Int {
        if (wavBytes.size <= 44) return 0
        val sampleRate = if (isWavBytes(wavBytes) && wavBytes.size >= 28) {
            ByteBuffer.wrap(wavBytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.coerceIn(8000, 48000)
        } else fallbackSampleRate
        val dataBytes = max(0, wavBytes.size - 44)
        val bytesPerSecond = sampleRate * 2
        return ((dataBytes.toLong() * 1000L) / bytesPerSecond).toInt()
    }

    /**
     * Real lightweight DSP analysis of recorded 16-bit mono PCM: computes RMS loudness, peak,
     * and autocorrelation fundamental pitch estimate (Hz) for human speech (75..420 Hz).
     */
    fun analyzePcm16Mono(pcmBytes: ByteArray, sampleRateHz: Int): SampleAcousticMetrics {
        val sampleCount = pcmBytes.size / 2
        if (sampleCount < 400) {
            return SampleAcousticMetrics(0f, 0f, 0, 0f)
        }
        val samples = ShortArray(sampleCount)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)

        var sumSq = 0.0
        var peak = 0
        for (s in samples) {
            val v = s.toInt()
            val absV = abs(v)
            if (absV > peak) peak = absV
            val n = v / 32768.0
            sumSq += n * n
        }
        val rms = sqrt(sumSq / sampleCount).toFloat()
        val durationSec = sampleCount.toFloat() / sampleRateHz

        // Analyze voiced center window for pitch via autocorrelation
        val winSize = minOf(2048, sampleCount)
        val start = max(0, (sampleCount - winSize) / 2)
        val minLag = (sampleRateHz / 420).coerceAtLeast(16)
        val maxLag = (sampleRateHz / 75).coerceAtMost(winSize / 2)

        var bestLag = 0
        var bestCorr = 0.0
        if (maxLag > minLag + 4 && rms > 0.012f) {
            for (lag in minLag..maxLag) {
                var corr = 0.0
                val limit = winSize - lag
                for (i in 0 until limit) {
                    val a = samples[start + i].toDouble()
                    val b = samples[start + i + lag].toDouble()
                    corr += a * b
                }
                if (corr > bestCorr) {
                    bestCorr = corr
                    bestLag = lag
                }
            }
        }
        val estimatedHz = if (bestLag > 0) (sampleRateHz / bestLag).coerceIn(75, 420) else 0
        return SampleAcousticMetrics(
            durationSec = durationSec,
            rmsLevel = rms,
            estimatedPitchHz = estimatedHz,
            peakNormalized = peak / 32768f
        )
    }

    /**
     * Generates a simple normalized bar waveform (0.08..1.0) from a WAV file for visual preview.
     */
    fun extractWaveformBars(filePath: String, barCount: Int = 36): List<Float> {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 44) {
            return List(barCount) { 0.25f }
        }
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return List(barCount) { 0.25f }
        val pcmStart = if (isWavBytes(bytes)) 44 else 0
        val totalSamples = (bytes.size - pcmStart) / 2
        if (totalSamples < barCount) return List(barCount) { 0.25f }
        val samplesPerBar = totalSamples / barCount
        val bb = ByteBuffer.wrap(bytes, pcmStart, bytes.size - pcmStart).order(ByteOrder.LITTLE_ENDIAN)

        val peaks = FloatArray(barCount)
        var maxPeak = 0.01f
        for (b in 0 until barCount) {
            val baseSample = b * samplesPerBar
            val step = max(1, samplesPerBar / 64)
            var peak = 0f
            var i = 0
            while (i < samplesPerBar && baseSample + i < totalSamples) {
                val amp = abs(bb.getShort((baseSample + i) * 2).toInt()) / 32768f
                if (amp > peak) peak = amp
                i += step
            }
            peaks[b] = peak
            if (peak > maxPeak) maxPeak = peak
        }
        return peaks.map { (it / maxPeak).coerceIn(0.10f, 1.0f) }
    }

    /**
     * Saves a generated WAV file directly to Music/AskleaVoice via MediaStore (zero storage permission on Android 10+).
     */
    suspend fun saveWavToMusicLibrary(
        context: Context,
        sourcePath: String,
        displayName: String
    ): AudioExportResult = withContext(Dispatchers.IO) {
        val source = File(sourcePath)
        if (!source.exists()) {
            return@withContext AudioExportResult(
                success = false,
                fileName = displayName,
                locationLabel = "",
                errorMessage = "Audio file is missing. Please generate it again."
            )
        }
        val safeName = displayName.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifEmpty { "vela_voice" } + "_${System.currentTimeMillis() % 100_000}.wav"

        val bytes = source.readBytes()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/AskleaVoice")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext AudioExportResult(
                    success = false,
                    fileName = safeName,
                    locationLabel = "",
                    errorMessage = "Could not create audio export entry."
                )
            return@withContext runCatching {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("Unable to open audio output stream.")
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                AudioExportResult(
                    success = true,
                    fileName = safeName,
                    locationLabel = "Music/AskleaVoice/$safeName",
                    uri = uri,
                    byteSize = bytes.size
                )
            }.getOrElse { err ->
                runCatching { resolver.delete(uri, null, null) }
                AudioExportResult(
                    success = false,
                    fileName = safeName,
                    locationLabel = "",
                    errorMessage = err.localizedMessage ?: "Failed to export audio."
                )
            }
        } else {
            return@withContext runCatching {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
                val dir = File(baseDir, "AskleaVoice").apply { mkdirs() }
                val out = File(dir, safeName)
                out.writeBytes(bytes)
                AudioExportResult(
                    success = true,
                    fileName = safeName,
                    locationLabel = out.absolutePath,
                    uri = Uri.fromFile(out),
                    byteSize = bytes.size
                )
            }.getOrElse { err ->
                AudioExportResult(
                    success = false,
                    fileName = safeName,
                    locationLabel = "",
                    errorMessage = err.localizedMessage ?: "Failed to export audio."
                )
            }
        }
    }
}
