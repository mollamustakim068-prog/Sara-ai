package com.example.ml

import com.example.security.LocalVaultCrypto
import java.security.MessageDigest
import kotlin.math.log2

data class CodeGenerationOutput(
    val explanation: String,
    val code: String,
    val language: String
)

object DevSecurityGenerator {

    fun generateCodeResponse(query: String): CodeGenerationOutput {
        val q = query.lowercase()
        return when {
            q.contains("compose") || q.contains("ui") || q.contains("screen") || q.contains("android") -> {
                CodeGenerationOutput(
                    explanation = "Here is a clean Jetpack Compose Material 3 state-driven screen pattern with lifecycle-aware collection.",
                    language = "kotlin",
                    code = """
@Composable
fun SecureStatusCard(
    title: String,
    isActive: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (isActive) "Encrypted & Active" else "Standby",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(checked = isActive, onCheckedChange = { onToggle() })
        }
    }
}
                    """.trimIndent()
                )
            }
            q.contains("python") || q.contains("ml") || q.contains("tflite") -> {
                CodeGenerationOutput(
                    explanation = "Offline TensorFlow Lite quantized export snippet in Python for minimal device footprint.",
                    language = "python",
                    code = """
import tensorflow as tf

converter = tf.lite.TFLiteConverter.from_saved_model("saved_model_dir")
converter.optimizations = [tf.lite.Optimize.DEFAULT]
tflite_quant = converter.convert()

with open("model_quant.tflite", "wb") as f:
    f.write(tflite_quant)
print(f"Compact model bytes: {len(tflite_quant)}")
                    """.trimIndent()
                )
            }
            q.contains("bash") || q.contains("shell") || q.contains("script") || q.contains("adb") -> {
                CodeGenerationOutput(
                    explanation = "Local system & APK storage audit shell script for developer diagnostics.",
                    language = "bash",
                    code = """
#!/usr/bin/env bash
set -euo pipefail
echo "Inspecting APK size & DEX footprint..."
du -sh app/build/outputs/apk/debug/*.apk
unzip -l app/build/outputs/apk/debug/app-debug.apk | grep -E "classes|tflite|lib/"
                    """.trimIndent()
                )
            }
            else -> {
                CodeGenerationOutput(
                    explanation = "Offline Kotlin coroutine + AES-GCM helper pattern for zero-knowledge local persistence.",
                    language = "kotlin",
                    code = """
suspend fun sealLocalRecord(
    plainText: String,
    encryptor: (String) -> String,
    persist: suspend (String) -> Unit
) = withContext(Dispatchers.IO) {
    val sealed = encryptor(plainText)
    persist(sealed)
}
                    """.trimIndent()
                )
            }
        }
    }

    fun analyzePasswordEntropy(password: String): Triple<Double, String, String> {
        if (password.isEmpty()) return Triple(0.0, "Empty", "Enter text to analyze locally")
        var pool = 0
        if (password.any { it.isLowerCase() }) pool += 26
        if (password.any { it.isUpperCase() }) pool += 26
        if (password.any { it.isDigit() }) pool += 10
        if (password.any { !it.isLetterOrDigit() }) pool += 32
        val entropy = password.length * log2(pool.coerceAtLeast(1).toDouble())
        val rating = when {
            entropy < 36 -> "Weak"
            entropy < 60 -> "Moderate"
            entropy < 80 -> "Strong"
            else -> "Hardened"
        }
        val sha = LocalVaultCrypto.sha256(password).take(16) + "…"
        return Triple(entropy, rating, "SHA-256 prefix: $sha (computed offline)")
    }

    fun computeHashes(input: String): Map<String, String> {
        val bytes = input.toByteArray(Charsets.UTF_8)
        val sha256 = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        val sha512 = MessageDigest.getInstance("SHA-512").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        return mapOf("SHA-256" to sha256, "SHA-512" to sha512.take(64) + "…")
    }
}
