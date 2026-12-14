package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "encrypted_memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titleEnc: String,
    val contentEnc: String,
    val emotionTag: String,
    val category: String,
    val importance: Int = 3,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "encrypted_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isUser: Boolean,
    val textEnc: String,
    val codeBlockEnc: String = "",
    val codeLanguage: String = "",
    val intentLabel: String = "",
    val emotionLabel: String = "",
    val confidence: Float = 0f,
    val latencyMs: Double = 0.0,
    val actionExecuted: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_voice_commands")
data class CustomCommandEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggerPhraseEnc: String,
    val actionType: String,
    val actionArgEnc: String,
    val spokenReplyEnc: String,
    val isEnabled: Boolean = true,
    val executionCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class DecryptedMemory(
    val id: Long,
    val title: String,
    val content: String,
    val emotionTag: String,
    val category: String,
    val importance: Int,
    val createdAt: Long
)

data class DecryptedMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val codeBlock: String,
    val codeLanguage: String,
    val intentLabel: String,
    val emotionLabel: String,
    val confidence: Float,
    val latencyMs: Double,
    val actionExecuted: String,
    val timestamp: Long
)

data class DecryptedVoiceCommand(
    val id: Long,
    val triggerPhrase: String,
    val actionType: VoiceActionType,
    val actionArg: String,
    val spokenReply: String,
    val isEnabled: Boolean,
    val executionCount: Int
)

enum class VoiceActionType(val label: String, val description: String) {
    LOCK_DEVICE("Lock Device", "Immediately locks screen via Device Admin / Accessibility"),
    TOGGLE_TORCH("Toggle Flashlight", "Turns camera LED torch on or off"),
    OPEN_APP("Launch App", "Opens the specified installed app by name or package"),
    OPEN_WIFI_SETTINGS("Wi-Fi Settings", "Opens system Wi-Fi network controls"),
    OPEN_BLUETOOTH_SETTINGS("Bluetooth Settings", "Opens Bluetooth pairing controls"),
    MUTE_MEDIA("Silent / Mute Media", "Mutes media and lowers distraction volume"),
    ENABLE_ALWAYS_ACTIVE("Always-Active Mode", "Starts persistent keep-awake assistant mode"),
    SECURITY_AUDIT("Security Audit", "Runs on-device app permission & posture scan"),
    SPEAK_STATUS("System Telemetry", "Speaks battery, RAM, and LiteRT model health")
}
