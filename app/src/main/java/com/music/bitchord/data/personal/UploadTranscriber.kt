package com.music.bitchord.data.personal

import android.content.Context
import android.net.Uri
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricWord
import com.music.bitchord.data.lyrics.toEnhancedLrc
import com.music.bitchord.playback.smart.AudioDecoder
import com.music.bitchord.playback.smart.LocalAudioSource
import com.music.bitchord.playback.smart.WhisperModels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * On-device transcription for uploaded songs: Whisper tiny over the file's
 * own audio, word timestamps grouped into sung lines. No API, nothing
 * leaves the phone — the model is fetched once (see [WhisperModels]) and
 * the words never do.
 *
 * The whole mix goes in as it is, backing vocals and all: Whisper hears the
 * sung words over the track the way a listener does, which is why this
 * works on a finished song where a lyrics database lookup has nothing to
 * match the listener's own file against.
 */
object UploadTranscriber {

    private const val TAG = "UploadTranscriber"

    /** Whisper's window, less a little so lines are not cut mid-word often. */
    private const val WINDOW_SECONDS = 25.0

    /** A silence longer than this between words starts a new line. */
    private const val LINE_GAP_SECONDS = 1.1f

    private data class Word(val text: String, val startSeconds: Float)

    /**
     * The song at [audioUri] as synced LRC, or null when there is nothing
     * sung in it worth the name — the caller shows the usual no-lyrics
     * state for that, and remembers not to try again.
     */
    suspend fun transcribe(context: Context, audioUri: Uri): String? =
        withContext(Dispatchers.Default) {
            if (!WhisperModels.ensureReady(context)) {
                Log.w(TAG, "whisper model unavailable")
                return@withContext null
            }
            val (encoder, decoder, tokens) = WhisperModels.paths()
                ?: return@withContext null
            val duration = probeDuration(context, audioUri) ?: return@withContext null
            if (duration <= 0.0) return@withContext null
            Log.i(TAG, "transcribing ${duration.roundToInt()}s with whisper tiny")

            val whisper = OfflineWhisperModelConfig(
                encoder = encoder,
                decoder = decoder,
                language = "en",
                task = "transcribe",
                enableTokenTimestamps = true,
            )
            val modelConfig = OfflineModelConfig(
                whisper = whisper,
                tokens = tokens,
                numThreads = 4,
                debug = false,
            )
            val config = OfflineRecognizerConfig(
                modelConfig = modelConfig,
                decodingMethod = "greedy_search",
            )

            // No AssetManager: the model paths are real files on disk, and
            // with one attached Sherpa resolves them inside the APK assets
            // instead — the recognizer then never sees the weights.
            var recognizer: OfflineRecognizer? = null
            try {
                recognizer = OfflineRecognizer(null, config)
                val active = recognizer
                val words = mutableListOf<Word>()
                var windowStart = 0.0
                while (windowStart < duration) {
                    val windowEnd = minOf(windowStart + WINDOW_SECONDS, duration)
                    val window = decodeWindow(context, audioUri, windowStart, windowEnd)
                    if (window != null && window.first.isNotEmpty()) {
                        val (samples, actualStart) = window
                        val stream = active.createStream()
                        try {
                            stream.acceptWaveform(samples, 16_000)
                            active.decode(stream)
                            val result = active.getResult(stream)
                            words += wordsOf(result.tokens, result.timestamps, actualStart)
                        } finally {
                            stream.release()
                        }
                    }
                    windowStart = windowEnd
                }
                Log.i(TAG, "transcribed ${words.size} words")
                wordsToLrc(words)
            } catch (e: Throwable) {
                // Linkage errors included: a native load failure must read
                // as "no lyrics", never take the lyrics job (or app) down.
                Log.w(TAG, "transcription failed: ${e.message}", e)
                null
            } finally {
                recognizer?.release()
            }
        }

    private fun probeDuration(context: Context, uri: Uri): Double? {
        val source = LocalAudioSource.open(context.contentResolver, uri) ?: return null
        return try {
            AudioDecoder.containerDurationSeconds(source)
        } finally {
            source.close()
        }
    }

    /**
     * [startSeconds]..[endSeconds] as mono 16 kHz samples, with the region's
     * real start: the extractor seeks to the sync sample at or before the
     * request, so the audio can begin slightly earlier than asked and the
     * word times must be offset by what actually came back.
     */
    private fun decodeWindow(
        context: Context,
        uri: Uri,
        startSeconds: Double,
        endSeconds: Double,
    ): Pair<FloatArray, Double>? {
        val source = LocalAudioSource.open(context.contentResolver, uri) ?: return null
        val (pcm, actualStart) = try {
            AudioDecoder.decodeRegion(source, startSeconds, endSeconds) ?: return null
        } finally {
            source.close()
        }
        val samples = if (pcm.sampleRate == 16_000.0) {
            pcm.samples
        } else {
            resample(pcm.samples, pcm.sampleRate, 16_000.0)
        }
        return samples to actualStart
    }

    private fun resample(samples: FloatArray, fromRate: Double, toRate: Double): FloatArray {
        if (samples.isEmpty() || fromRate <= 0.0) return samples
        val outSize = (samples.size * toRate / fromRate).roundToInt().coerceAtLeast(1)
        val out = FloatArray(outSize)
        val ratio = fromRate / toRate
        for (i in out.indices) {
            val at = i * ratio
            val lo = at.toInt().coerceAtMost(samples.lastIndex)
            val hi = (lo + 1).coerceAtMost(samples.lastIndex)
            val frac = (at - lo).toFloat()
            out[i] = samples[lo] * (1f - frac) + samples[hi] * frac
        }
        return out
    }

    /** Tokens grouped into words at their timestamps, window offset applied. */
    private fun wordsOf(
        tokens: Array<String>,
        timestamps: FloatArray,
        windowStart: Double,
    ): List<Word> {
        val words = mutableListOf<Word>()
        val current = StringBuilder()
        var currentStart = 0f
        fun flush() {
            val text = current.toString().trim()
            if (text.isNotEmpty()) words += Word(text, windowStart.toFloat() + currentStart)
            current.setLength(0)
        }
        for (i in tokens.indices) {
            val token = tokens[i]
            val time = timestamps.getOrElse(i) { 0f }
            if ((token.startsWith(" ") || current.isEmpty()) && current.isNotEmpty()) {
                flush()
            }
            if (current.isEmpty()) currentStart = time
            current.append(token)
        }
        flush()
        return words
    }

    /**
     * Words into sung lines, each word carrying its own stamp, so the player
     * lights the line up as it is sung rather than all at once. A pause, or
     * sentence-ending punctuation, ends the line.
     */
    private fun wordsToLrc(words: List<Word>): String? {
        if (words.isEmpty()) return null
        val lines = mutableListOf<LyricLine>()
        val current = mutableListOf<Word>()
        fun flush() {
            if (current.isEmpty()) return
            val timed = current.mapIndexed { index, word ->
                val startMs = (word.startSeconds * 1000f).roundToInt().toLong()
                val nextStartMs = current.getOrNull(index + 1)
                    ?.let { (it.startSeconds * 1000f).roundToInt().toLong() }
                LyricWord(
                    startMs = startMs,
                    endMs = nextStartMs?.takeIf { it > startMs } ?: (startMs + 700L),
                    text = word.text,
                )
            }
            lines += LyricLine(
                timeMs = timed.first().startMs,
                text = current.joinToString(" ") { it.text },
                words = timed,
            )
            current.clear()
        }
        for (word in words) {
            val previous = current.lastOrNull()
            if (previous != null &&
                word.startSeconds - previous.startSeconds > LINE_GAP_SECONDS) {
                flush()
            }
            current += word
            if (word.text.endsWith(".") || word.text.endsWith("!") ||
                word.text.endsWith("?")) {
                flush()
            }
        }
        flush()
        if (lines.isEmpty()) return null
        return lines.toEnhancedLrc().takeIf { it.isNotBlank() }
    }
}
