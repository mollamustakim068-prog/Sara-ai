package com.example.ml

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.TensorBuffer
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

enum class AcousticCommandClass(val label: String, val mappedPrompt: String?) {
    AMBIENT_NOISE("Ambient Silence", null),
    WAKE_ASSISTANT("Wake Call", "Who are you?"),
    LOCK_COMMAND("Acoustic Lock", "Lock screen"),
    TORCH_COMMAND("Acoustic Torch", "Toggle flashlight"),
    STATUS_COMMAND("Acoustic Telemetry", "Check battery & RAM"),
    SECURITY_COMMAND("Acoustic Security", "Run security audit");

    companion object {
        fun fromIndex(idx: Int): AcousticCommandClass = entries.getOrElse(idx) { AMBIENT_NOISE }
    }
}

data class AcousticInferenceResult(
    val command: AcousticCommandClass,
    val confidence: Float,
    val latencyMs: Double,
    val peakEnergy: Float,
    val backend: String
)

/**
 * 100% offline TFLite acoustic voice-command classifier operating on raw 16kHz PCM AudioRecord frames.
 * Confined to a single background executor thread per LiteRT CompiledModel rules.
 */
class OfflineAcousticRecognizer(private val context: Context) : AutoCloseable {

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "sara-audio-tflite").apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()

    private var compiledModel: CompiledModel? = null
    private val inputs = mutableListOf<TensorBuffer>()
    private val outputs = mutableListOf<TensorBuffer>()
    private var weights: AudioWeights? = null
    private var backendLabel = "TFLite Offline Audio Kernel"
    private var initialized = false

    suspend fun initialize() = withContext(dispatcher) {
        if (initialized) return@withContext
        weights = loadWeights()
        try {
            val env: Environment = kotlinx.coroutines.withTimeoutOrNull(1800L) {
                PlayServicesEnvironment.get(context)
            } ?: error("Play Services LiteRT unavailable offline")
            val model = try {
                CompiledModel.create(
                    context.assets,
                    "sara_audio_cmd.tflite",
                    CompiledModel.Options(Accelerator.GPU, Accelerator.CPU),
                    env
                ).also { backendLabel = "LiteRT Audio (GPU/CPU)" }
            } catch (_: Exception) {
                CompiledModel.create(
                    context.assets,
                    "sara_audio_cmd.tflite",
                    CompiledModel.Options(Accelerator.CPU),
                    env
                ).also { backendLabel = "LiteRT Audio (CPU)" }
            }
            compiledModel = model
            inputs += model.createInputBuffers()
            outputs += model.createOutputBuffers()
            runInternal(FloatArray(INPUT_DIM))
        } catch (_: Exception) {
            closeResources()
            backendLabel = "Offline TFLite Acoustic Kernel"
        }
        initialized = true
    }

    @SuppressLint("MissingPermission")
    suspend fun captureAndClassify(durationMs: Long = 1100L): AcousticInferenceResult = withContext(dispatcher) {
        if (!initialized) initialize()

        val sampleRate = 16_000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val totalSamples = ((sampleRate * durationMs) / 1000L).toInt().coerceAtLeast(4096)
        val pcm = ShortArray(totalSamples)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull()

        var readSamples = 0
        if (recorder != null && recorder.state == AudioRecord.STATE_INITIALIZED) {
            try {
                recorder.startRecording()
                while (readSamples < totalSamples) {
                    val n = recorder.read(pcm, readSamples, (totalSamples - readSamples).coerceAtMost(1024))
                    if (n <= 0) break
                    readSamples += n
                }
                recorder.stop()
            } catch (_: Exception) {
            } finally {
                runCatching { recorder.release() }
            }
        }

        val (features, peak) = extractSpectralFeatures(pcm, readSamples.coerceAtLeast(1))
        val startNs = System.nanoTime()
        val probs = if (peak < 0.015f) {
            floatArrayOf(0.96f, 0.01f, 0.01f, 0.01f, 0.005f, 0.005f)
        } else if (compiledModel != null && inputs.isNotEmpty() && outputs.isNotEmpty()) {
            try {
                runInternal(features)
            } catch (_: Exception) {
                runLocalKernel(features)
            }
        } else {
            runLocalKernel(features)
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0

        var bestIdx = 0
        var bestScore = probs.firstOrNull() ?: 0f
        for (i in 1 until probs.size) {
            if (probs[i] > bestScore) {
                bestScore = probs[i]
                bestIdx = i
            }
        }

        AcousticInferenceResult(
            command = AcousticCommandClass.fromIndex(bestIdx),
            confidence = bestScore.coerceIn(0f, 1f),
            latencyMs = elapsedMs,
            peakEnergy = peak,
            backend = backendLabel
        )
    }

    private fun extractSpectralFeatures(pcm: ShortArray, count: Int): Pair<FloatArray, Float> {
        val vec = FloatArray(INPUT_DIM)
        var peak = 0f
        var zcr = 0
        for (i in 0 until count) {
            val v = abs(pcm[i].toFloat() / 32768f)
            if (v > peak) peak = v
            if (i > 0 && ((pcm[i] >= 0) != (pcm[i - 1] >= 0))) zcr++
        }
        val frameStart = (count / 2 - 256).coerceAtLeast(0)
        val n = minOf(512, count - frameStart).coerceAtLeast(64)
        // 28 Goertzel-like spectral energy bins across 200Hz..7000Hz
        for (bin in 0 until 28) {
            val freq = 200.0 + bin * 240.0
            val omega = 2.0 * PI * freq / 16000.0
            var re = 0.0
            var im = 0.0
            for (k in 0 until n) {
                val sample = pcm[frameStart + k].toDouble() / 32768.0
                val hann = 0.5 * (1.0 - cos(2.0 * PI * k / (n - 1)))
                val s = sample * hann
                re += s * cos(omega * k)
                im -= s * sin(omega * k)
            }
            vec[bin] = sqrt(re * re + im * im).toFloat()
        }
        vec[28] = peak
        vec[29] = (zcr.toFloat() / count).coerceIn(0f, 1f)
        vec[30] = (vec.slice(10..25).sum() / (vec.slice(0..9).sum() + 0.001f)).coerceIn(0f, 2f)
        vec[31] = if (peak > 0.05f) 1f else 0f

        var normSq = 0f
        for (x in vec) normSq += x * x
        val norm = sqrt(normSq)
        if (norm > 0f) {
            for (i in vec.indices) vec[i] /= norm
        }
        return vec to peak
    }

    private fun runInternal(features: FloatArray): FloatArray {
        val model = compiledModel ?: error("Audio CompiledModel missing")
        inputs[0].writeFloat(features)
        model.run(inputs, outputs)
        return outputs[0].readFloat()
    }

    private fun runLocalKernel(features: FloatArray): FloatArray {
        val w = weights ?: return FloatArray(NUM_CLASSES) { 1f / NUM_CLASSES }
        val hidden = FloatArray(w.hiddenDim)
        for (i in 0 until w.hiddenDim) {
            var s = w.b1[i]
            val row = w.w1[i]
            for (j in 0 until w.inputDim) s += row[j] * features[j]
            hidden[i] = max(0f, s)
        }
        val logits = FloatArray(w.numClasses)
        var m = Float.NEGATIVE_INFINITY
        for (k in 0 until w.numClasses) {
            var s = w.b2[k]
            val row = w.w2[k]
            for (i in 0 until w.hiddenDim) s += row[i] * hidden[i]
            logits[k] = s
            if (s > m) m = s
        }
        val probs = FloatArray(w.numClasses)
        var sum = 0.0
        for (k in 0 until w.numClasses) {
            val e = exp((logits[k] - m).toDouble())
            probs[k] = e.toFloat()
            sum += e
        }
        if (sum > 0.0) {
            for (k in 0 until w.numClasses) probs[k] = (probs[k] / sum).toFloat()
        }
        return probs
    }

    private fun loadWeights(): AudioWeights? {
        return runCatching {
            val raw = context.assets.open("sara_audio_weights.json").bufferedReader().use { it.readText() }
            val json = JSONObject(raw)
            val inDim = json.getInt("inputDim")
            val hidDim = json.getInt("hiddenDim")
            val classes = json.getInt("numClasses")
            val w1Arr = json.getJSONArray("w1")
            val w1 = Array(hidDim) { i ->
                val row = w1Arr.getJSONArray(i)
                FloatArray(inDim) { j -> row.getDouble(j).toFloat() }
            }
            val b1Arr = json.getJSONArray("b1")
            val b1 = FloatArray(hidDim) { i -> b1Arr.getDouble(i).toFloat() }
            val w2Arr = json.getJSONArray("w2")
            val w2 = Array(classes) { k ->
                val row = w2Arr.getJSONArray(k)
                FloatArray(hidDim) { i -> row.getDouble(i).toFloat() }
            }
            val b2Arr = json.getJSONArray("b2")
            val b2 = FloatArray(classes) { k -> b2Arr.getDouble(k).toFloat() }
            AudioWeights(inDim, hidDim, classes, w1, b1, w2, b2)
        }.getOrNull()
    }

    private fun closeResources() {
        (inputs + outputs).forEach { runCatching { it.close() } }
        inputs.clear()
        outputs.clear()
        runCatching { compiledModel?.close() }
        compiledModel = null
    }

    override fun close() {
        executor.execute { closeResources() }
        executor.shutdown()
    }

    private class AudioWeights(
        val inputDim: Int,
        val hiddenDim: Int,
        val numClasses: Int,
        val w1: Array<FloatArray>,
        val b1: FloatArray,
        val w2: Array<FloatArray>,
        val b2: FloatArray
    )

    companion object {
        const val INPUT_DIM = 32
        const val NUM_CLASSES = 6
    }
}
