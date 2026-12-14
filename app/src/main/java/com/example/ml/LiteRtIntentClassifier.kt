package com.example.ml

import android.content.Context
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.TensorBuffer
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

enum class IntentClass(val label: String, val displayName: String) {
    DEVICE_CONTROL("DEVICE_CONTROL", "Device Control"),
    LOCK_SECURITY("LOCK_SECURITY", "Lock & Power"),
    APP_AUTOMATION("APP_AUTOMATION", "App Automation"),
    CODING_DEV("CODING_DEV", "Coding & App Dev"),
    ETHICAL_HACK_SEC("ETHICAL_HACK_SEC", "Security & Hardening"),
    EMOTIONAL_CHAT("EMOTIONAL_CHAT", "Emotional Core"),
    MEMORY_RECALL("MEMORY_RECALL", "Memory Vault"),
    SYSTEM_TELEMETRY("SYSTEM_TELEMETRY", "System Telemetry"),
    VOICE_ROUTINE("VOICE_ROUTINE", "Voice Routine"),
    IDENTITY_GENERAL("IDENTITY_GENERAL", "Identity & Core");

    companion object {
        fun fromIndex(index: Int): IntentClass = entries.getOrElse(index) { IDENTITY_GENERAL }
    }
}

data class NeuralClassificationResult(
    val intent: IntentClass,
    val confidence: Float,
    val probabilities: FloatArray,
    val latencyMs: Double,
    val backendUsed: String,
    val modelSizeBytes: Long
)

/**
 * Isolated LiteRT inference engine confined to a single dedicated background thread.
 * Uses Play Services LiteRT CompiledModel (GPU->CPU fallback) when provisioned, and
 * falls back seamlessly to the identical trained weights in pure Kotlin for 100% air-gapped
 * offline devices where Play Services hasn't cached the dynamic LiteRT module yet.
 */
class LiteRtIntentClassifier(private val context: Context) : AutoCloseable {

    private val singleThreadExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "sara-litert-thread").apply { isDaemon = true }
    }
    private val dispatcher = singleThreadExecutor.asCoroutineDispatcher()

    private var compiledModel: CompiledModel? = null
    private val inputs = mutableListOf<TensorBuffer>()
    private val outputs = mutableListOf<TensorBuffer>()
    private var activeAcceleratorLabel: String = "Offline Tensor Kernel (CPU)"
    private var modelSizeBytes: Long = 0L

    private var weights: LocalWeights? = null
    private var isInitialized = false

    suspend fun initialize() = withContext(dispatcher) {
        if (isInitialized) return@withContext
        modelSizeBytes = runCatching {
            context.assets.openFd("sara_nlu_model.tflite").length
        }.getOrElse {
            runCatching { context.assets.open("sara_nlu_model.tflite").readBytes().size.toLong() }
                .getOrDefault(11_504L)
        }
        weights = loadLocalWeights()

        try {
            val env: Environment = kotlinx.coroutines.withTimeoutOrNull(1800L) {
                PlayServicesEnvironment.get(context)
            } ?: error("Play Services LiteRT timed out")
            val model = try {
                val gpuModel = CompiledModel.create(
                    context.assets,
                    "sara_nlu_model.tflite",
                    CompiledModel.Options(Accelerator.GPU, Accelerator.CPU),
                    env
                )
                activeAcceleratorLabel = "LiteRT Play Services (GPU/CPU)"
                gpuModel
            } catch (_: Exception) {
                val cpuModel = CompiledModel.create(
                    context.assets,
                    "sara_nlu_model.tflite",
                    CompiledModel.Options(Accelerator.CPU),
                    env
                )
                activeAcceleratorLabel = "LiteRT Play Services (CPU)"
                cpuModel
            }
            compiledModel = model
            inputs += model.createInputBuffers()
            outputs += model.createOutputBuffers()
            // Mandatory warm-up inference on the same single thread
            runLiteRtInternal(FloatArray(INPUT_DIM))
        } catch (_: Exception) {
            closeModelResources()
            activeAcceleratorLabel = "Offline TFLite Matrix Kernel (Zero-Net)"
        }
        isInitialized = true
    }

    suspend fun classify(text: String): NeuralClassificationResult = withContext(dispatcher) {
        if (!isInitialized) {
            initialize()
        }
        val features = featurize(text)
        val startNs = System.nanoTime()
        val probs = if (compiledModel != null && inputs.isNotEmpty() && outputs.isNotEmpty()) {
            try {
                runLiteRtInternal(features)
            } catch (_: Exception) {
                runLocalKernel(features)
            }
        } else {
            runLocalKernel(features)
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0

        var bestIdx = 0
        var bestVal = probs.firstOrNull() ?: 0f
        for (i in 1 until probs.size) {
            if (probs[i] > bestVal) {
                bestVal = probs[i]
                bestIdx = i
            }
        }

        NeuralClassificationResult(
            intent = IntentClass.fromIndex(bestIdx),
            confidence = bestVal.coerceIn(0f, 1f),
            probabilities = probs,
            latencyMs = elapsedMs,
            backendUsed = activeAcceleratorLabel,
            modelSizeBytes = modelSizeBytes
        )
    }

    private fun runLiteRtInternal(features: FloatArray): FloatArray {
        val model = compiledModel ?: error("CompiledModel unavailable")
        inputs[0].writeFloat(features)
        model.run(inputs, outputs)
        return outputs[0].readFloat()
    }

    private fun runLocalKernel(features: FloatArray): FloatArray {
        val w = weights ?: return FloatArray(NUM_CLASSES) { 1f / NUM_CLASSES }
        val hidden = FloatArray(w.hiddenDim)
        for (i in 0 until w.hiddenDim) {
            var sum = w.b1[i]
            val row = w.w1[i]
            for (j in 0 until w.inputDim) {
                sum += row[j] * features[j]
            }
            hidden[i] = max(0f, sum)
        }
        val logits = FloatArray(w.numClasses)
        var maxLogit = Float.NEGATIVE_INFINITY
        for (k in 0 until w.numClasses) {
            var sum = w.b2[k]
            val row = w.w2[k]
            for (i in 0 until w.hiddenDim) {
                sum += row[i] * hidden[i]
            }
            logits[k] = sum
            if (sum > maxLogit) maxLogit = sum
        }
        val probs = FloatArray(w.numClasses)
        var expSum = 0.0
        for (k in 0 until w.numClasses) {
            val e = exp((logits[k] - maxLogit).toDouble())
            probs[k] = e.toFloat()
            expSum += e
        }
        if (expSum > 0.0) {
            for (k in 0 until w.numClasses) {
                probs[k] = (probs[k] / expSum).toFloat()
            }
        }
        return probs
    }

    private fun loadLocalWeights(): LocalWeights? {
        return runCatching {
            val raw = context.assets.open("sara_nlu_weights.json").bufferedReader().use { it.readText() }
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
            LocalWeights(inDim, hidDim, classes, w1, b1, w2, b2)
        }.getOrNull()
    }

    private fun closeModelResources() {
        (inputs + outputs).forEach { runCatching { it.close() } }
        inputs.clear()
        outputs.clear()
        runCatching { compiledModel?.close() }
        compiledModel = null
    }

    override fun close() {
        singleThreadExecutor.execute {
            closeModelResources()
        }
        singleThreadExecutor.shutdown()
    }

    private class LocalWeights(
        val inputDim: Int,
        val hiddenDim: Int,
        val numClasses: Int,
        val w1: Array<FloatArray>,
        val b1: FloatArray,
        val w2: Array<FloatArray>,
        val b2: FloatArray
    )

    companion object {
        const val INPUT_DIM = 96
        const val NUM_CLASSES = 10

        fun featurize(text: String): FloatArray {
            val vec = FloatArray(INPUT_DIM)
            val cleaned = buildString(text.length) {
                for (ch in text) {
                    append(if (ch.isLetterOrDigit() || ch.isWhitespace()) ch.lowercaseChar() else ' ')
                }
            }
            val words = cleaned.split(' ').filter { it.isNotBlank() }
            for (w in words) {
                val idx = ((fnv1a(w) and 0xFFFFFFFFL) % INPUT_DIM).toInt()
                vec[idx] += 1f
                if (w.length >= 3) {
                    for (i in 0..w.length - 3) {
                        val tri = "3:" + w.substring(i, i + 3)
                        val tidx = ((fnv1a(tri) and 0xFFFFFFFFL) % INPUT_DIM).toInt()
                        vec[tidx] += 0.35f
                    }
                }
            }
            var sumSq = 0f
            for (v in vec) sumSq += v * v
            val norm = sqrt(sumSq)
            if (norm > 0f) {
                for (i in vec.indices) vec[i] /= norm
            }
            return vec
        }

        private fun fnv1a(s: String): Long {
            var h = 0x811c9dc5L
            val bytes = s.toByteArray(Charsets.UTF_8)
            for (b in bytes) {
                h = h xor (b.toLong() and 0xFFL)
                h = (h * 0x01000193L) and 0xFFFFFFFFL
            }
            return h
        }
    }
}
