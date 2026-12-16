package com.example.blackmusic

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

object GenreClassifier {

    private const val TAG = "GenreClassifier"
    private const val SR = 16000
    private const val WIN = 400
    private const val HOP = 160
    private const val NFFT = 512
    private const val MEL_BINS = 64
    private const val PATCH = 96
    private const val MAX_SECONDS = 30
    private const val PATCHES_TO_AVERAGE = 5
    private const val MIN_SONG_SECONDS = 60
    private const val MUSIC_THRESHOLD = 0.15f

    private var interpreter: Interpreter? = null
    private var labels: List<String> = emptyList()
    private val hann = DoubleArray(WIN) { 0.5 - 0.5 * cos(2 * PI * it / WIN) }
    private val melFilters: Array<DoubleArray> by lazy { buildMelFilters() }

    data class Analysis(val genre: String?, val isSong: Boolean)

    @Synchronized
    fun init(context: Context) {
        if (interpreter != null) return
        val bytes = context.assets.open("yamnet.tflite").use { it.readBytes() }
        val model = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        model.put(bytes)
        model.rewind()
        val interp = Interpreter(model)
        Log.i(TAG, "input=${interp.getInputTensor(0).shape().toList()} output=${interp.getOutputTensor(0).shape().toList()}")
        interpreter = interp
        labels = context.assets.open("yamnet_class_map.csv").bufferedReader().useLines { lines ->
            lines.drop(1).map { parseLabel(it) }.toList()
        }
    }

    // Background thread par chalayein
    fun analyse(context: Context, uri: Uri): Analysis {
        return try {
            init(context)
            val interp = interpreter ?: return Analysis(null, false)
            if (readDurationSec(context, uri) < MIN_SONG_SECONDS) return Analysis(null, false)
            val audio = decodeToMono16k(context, uri) ?: return Analysis(null, false)
            val spec = logMel(audio)
            if (spec.size < PATCH) return Analysis(null, false)

            val outSize = interp.getOutputTensor(0).shape().fold(1) { a, b -> a * b }
            val inBuf = ByteBuffer.allocateDirect(PATCH * MEL_BINS * 4).order(ByteOrder.nativeOrder())
            val outBuf = ByteBuffer.allocateDirect(outSize * 4).order(ByteOrder.nativeOrder())
            val avg = FloatArray(outSize)

            val maxStart = spec.size - PATCH
            for (p in 0 until PATCHES_TO_AVERAGE) {
                val start = if (maxStart == 0) 0 else (maxStart.toLong() * p / (PATCHES_TO_AVERAGE - 1)).toInt()
                inBuf.clear()
                for (f in start until start + PATCH) {
                    for (m in 0 until MEL_BINS) inBuf.putFloat(spec[f][m])
                }
                inBuf.rewind()
                outBuf.clear()
                interp.run(inBuf, outBuf)
                outBuf.rewind()
                for (i in 0 until outSize) avg[i] += outBuf.getFloat() / PATCHES_TO_AVERAGE
            }

            val speech = avg.getOrElse(labels.indexOf("Speech")) { 0f }
            val music = avg.getOrElse(labels.indexOf("Music")) { 0f }

            // Genre ke liye generic labels (Music, Speech) chhod kar best label lein
            var best = -1
            for (i in 0 until outSize) {
                val name = labels.getOrNull(i) ?: continue
                if (name == "Music" || name == "Speech") continue
                if (best < 0 || avg[i] > avg[best]) best = i
            }

            Analysis(
                genre = labels.getOrNull(best),
                isSong = music >= MUSIC_THRESHOLD && music > speech
            )
        } catch (e: Exception) {
            Log.e(TAG, "analyse failed", e)
            Analysis(null, false)
        }
    }

    private fun readDurationSec(context: Context, uri: Uri): Long {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            (mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000
        } catch (e: Exception) {
            0L
        } finally {
            mmr.release()
        }
    }

    private fun decodeToMono16k(context: Context, uri: Uri): FloatArray? {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var track = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    track = i
                    format = f
                    break
                }
            }
            val fmt = format ?: return null
            extractor.selectTrack(track)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: return null
            val srcRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            val durationUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
            if (durationUs > 60_000_000L) {
                extractor.seekTo(20_000_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(fmt, null, null, 0)
            codec.start()

            val maxBytes = srcRate * channels * 2 * MAX_SECONDS
            val pcm = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    val ob = codec.getOutputBuffer(outIdx)!!
                    if (info.size > 0) {
                        val bytes = ByteArray(info.size)
                        ob.position(info.offset)
                        ob.get(bytes)
                        pcm.write(bytes)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0 || pcm.size() >= maxBytes) {
                        outputDone = true
                    }
                }
            }
            codec.stop()
            codec.release()

            val raw = ByteBuffer.wrap(pcm.toByteArray()).order(ByteOrder.LITTLE_ENDIAN)
            val frames = raw.limit() / 2 / channels
            if (frames == 0) return null
            val mono = FloatArray(frames) { i ->
                var s = 0f
                for (c in 0 until channels) s += raw.getShort((i * channels + c) * 2).toFloat()
                s / channels / 32768f
            }
            return resample(mono, srcRate, SR)
        } catch (e: Exception) {
            Log.e(TAG, "decode failed", e)
            return null
        } finally {
            extractor.release()
        }
    }

    private fun resample(input: FloatArray, from: Int, to: Int): FloatArray {
        if (from == to) return input
        val outLen = (input.size.toLong() * to / from).toInt()
        val out = FloatArray(outLen)
        val ratio = from.toDouble() / to
        for (i in 0 until outLen) {
            val pos = i * ratio
            val i0 = pos.toInt().coerceAtMost(input.size - 1)
            val i1 = (i0 + 1).coerceAtMost(input.size - 1)
            val frac = (pos - i0).toFloat()
            out[i] = input[i0] * (1 - frac) + input[i1] * frac
        }
        return out
    }

    private fun logMel(audio: FloatArray): Array<FloatArray> {
        if (audio.size < WIN) return emptyArray()
        val frames = 1 + (audio.size - WIN) / HOP
        val re = DoubleArray(NFFT)
        val im = DoubleArray(NFFT)
        val mag = DoubleArray(NFFT / 2 + 1)
        return Array(frames) { f ->
            val start = f * HOP
            for (n in 0 until NFFT) {
                re[n] = if (n < WIN) audio[start + n] * hann[n] else 0.0
                im[n] = 0.0
            }
            fft(re, im)
            for (k in 0..NFFT / 2) mag[k] = sqrt(re[k] * re[k] + im[k] * im[k])
            FloatArray(MEL_BINS) { m ->
                val filt = melFilters[m]
                var e = 0.0
                for (k in 0..NFFT / 2) e += filt[k] * mag[k]
                ln(e + 0.001).toFloat()
            }
        }
    }

    private fun buildMelFilters(): Array<DoubleArray> {
        fun hzToMel(f: Double) = 1127.0 * ln(1 + f / 700.0)
        val lo = hzToMel(125.0)
        val hi = hzToMel(7500.0)
        val points = DoubleArray(MEL_BINS + 2) { lo + (hi - lo) * it / (MEL_BINS + 1) }
        return Array(MEL_BINS) { m ->
            val left = points[m]
            val center = points[m + 1]
            val right = points[m + 2]
            DoubleArray(NFFT / 2 + 1) { k ->
                val mel = hzToMel(k.toDouble() * SR / NFFT)
                when {
                    mel <= left || mel >= right -> 0.0
                    mel <= center -> (mel - left) / (center - left)
                    else -> (right - mel) / (right - center)
                }
            }
        }
    }

    private fun fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len
            val wr = cos(ang)
            val wi = sin(ang)
            var i = 0
            while (i < n) {
                var cr = 1.0
                var ci = 0.0
                for (k in 0 until len / 2) {
                    val a = i + k
                    val b = a + len / 2
                    val vr = re[b] * cr - im[b] * ci
                    val vi = re[b] * ci + im[b] * cr
                    re[b] = re[a] - vr
                    im[b] = im[a] - vi
                    re[a] = re[a] + vr
                    im[a] = im[a] + vi
                    val ncr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr
                    cr = ncr
                }
                i += len
            }
            len = len shl 1
        }
    }

    private fun parseLabel(line: String): String {
        val second = line.indexOf(',', line.indexOf(',') + 1)
        return if (second < 0) line else line.substring(second + 1).trim().removeSurrounding("\"")
    }
}
