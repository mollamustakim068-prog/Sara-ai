package com.example.data

import com.example.security.LocalVaultCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SaraVaultRepository(private val dao: VaultDao) {

    val memories: Flow<List<DecryptedMemory>> = dao.observeMemories().map { list ->
        list.map { entity ->
            DecryptedMemory(
                id = entity.id,
                title = LocalVaultCrypto.decrypt(entity.titleEnc),
                content = LocalVaultCrypto.decrypt(entity.contentEnc),
                emotionTag = entity.emotionTag,
                category = entity.category,
                importance = entity.importance,
                createdAt = entity.createdAt
            )
        }
    }

    val messages: Flow<List<DecryptedMessage>> = dao.observeMessages().map { list ->
        list.map { entity ->
            DecryptedMessage(
                id = entity.id,
                isUser = entity.isUser,
                text = LocalVaultCrypto.decrypt(entity.textEnc),
                codeBlock = if (entity.codeBlockEnc.isBlank()) "" else LocalVaultCrypto.decrypt(entity.codeBlockEnc),
                codeLanguage = entity.codeLanguage,
                intentLabel = entity.intentLabel,
                emotionLabel = entity.emotionLabel,
                confidence = entity.confidence,
                latencyMs = entity.latencyMs,
                actionExecuted = entity.actionExecuted,
                timestamp = entity.timestamp
            )
        }
    }

    val voiceCommands: Flow<List<DecryptedVoiceCommand>> = dao.observeVoiceCommands().map { list ->
        list.map { entity ->
            DecryptedVoiceCommand(
                id = entity.id,
                triggerPhrase = LocalVaultCrypto.decrypt(entity.triggerPhraseEnc),
                actionType = runCatching { VoiceActionType.valueOf(entity.actionType) }
                    .getOrDefault(VoiceActionType.SPEAK_STATUS),
                actionArg = LocalVaultCrypto.decrypt(entity.actionArgEnc),
                spokenReply = LocalVaultCrypto.decrypt(entity.spokenReplyEnc),
                isEnabled = entity.isEnabled,
                executionCount = entity.executionCount
            )
        }
    }

    suspend fun saveMemory(
        title: String,
        content: String,
        emotionTag: String,
        category: String = "Personal",
        importance: Int = 3
    ) {
        dao.insertMemory(
            MemoryEntity(
                titleEnc = LocalVaultCrypto.encrypt(title),
                contentEnc = LocalVaultCrypto.encrypt(content),
                emotionTag = emotionTag,
                category = category,
                importance = importance
            )
        )
    }

    suspend fun deleteMemory(id: Long) = dao.deleteMemory(id)

    suspend fun clearMemories() = dao.clearMemories()

    suspend fun searchMemories(query: String): List<DecryptedMemory> {
        val terms = query.lowercase().split(' ').filter { it.length > 2 }
        val all = memories.first()
        if (terms.isEmpty()) return all.take(5)
        return all.filter { mem ->
            val haystack = "${mem.title} ${mem.content} ${mem.category}".lowercase()
            terms.any { term -> haystack.contains(term) }
        }.take(5)
    }

    suspend fun appendMessage(
        isUser: Boolean,
        text: String,
        codeBlock: String = "",
        codeLanguage: String = "",
        intentLabel: String = "",
        emotionLabel: String = "",
        confidence: Float = 0f,
        latencyMs: Double = 0.0,
        actionExecuted: String = ""
    ) {
        dao.insertMessage(
            ChatMessageEntity(
                isUser = isUser,
                textEnc = LocalVaultCrypto.encrypt(text),
                codeBlockEnc = if (codeBlock.isBlank()) "" else LocalVaultCrypto.encrypt(codeBlock),
                codeLanguage = codeLanguage,
                intentLabel = intentLabel,
                emotionLabel = emotionLabel,
                confidence = confidence,
                latencyMs = latencyMs,
                actionExecuted = actionExecuted
            )
        )
    }

    suspend fun clearConversation() = dao.clearMessages()

    suspend fun addVoiceCommand(
        triggerPhrase: String,
        actionType: VoiceActionType,
        actionArg: String = "",
        spokenReply: String = ""
    ) {
        val reply = spokenReply.ifBlank { "Executing ${actionType.label} offline." }
        dao.insertVoiceCommand(
            CustomCommandEntity(
                triggerPhraseEnc = LocalVaultCrypto.encrypt(triggerPhrase.trim()),
                actionType = actionType.name,
                actionArgEnc = LocalVaultCrypto.encrypt(actionArg.trim()),
                spokenReplyEnc = LocalVaultCrypto.encrypt(reply)
            )
        )
    }

    suspend fun findMatchingVoiceCommand(utterance: String): DecryptedVoiceCommand? {
        val normalized = utterance.trim().lowercase()
        if (normalized.isEmpty()) return null
        val enabled = dao.getEnabledVoiceCommands()
        for (entity in enabled) {
            val trigger = LocalVaultCrypto.decrypt(entity.triggerPhraseEnc).trim().lowercase()
            if (trigger.isNotEmpty() && (normalized == trigger || normalized.contains(trigger))) {
                dao.incrementCommandCount(entity.id)
                return DecryptedVoiceCommand(
                    id = entity.id,
                    triggerPhrase = LocalVaultCrypto.decrypt(entity.triggerPhraseEnc),
                    actionType = runCatching { VoiceActionType.valueOf(entity.actionType) }
                        .getOrDefault(VoiceActionType.SPEAK_STATUS),
                    actionArg = LocalVaultCrypto.decrypt(entity.actionArgEnc),
                    spokenReply = LocalVaultCrypto.decrypt(entity.spokenReplyEnc),
                    isEnabled = entity.isEnabled,
                    executionCount = entity.executionCount + 1
                )
            }
        }
        return null
    }

    suspend fun toggleVoiceCommand(id: Long, enabled: Boolean) = dao.setCommandEnabled(id, enabled)

    suspend fun deleteVoiceCommand(id: Long) = dao.deleteVoiceCommand(id)

    suspend fun seedDefaultsIfNeeded() {
        if (dao.countVoiceCommands() == 0) {
            addVoiceCommand(
                triggerPhrase = "lockdown protocol",
                actionType = VoiceActionType.LOCK_DEVICE,
                spokenReply = "Lockdown protocol engaged. Securing screen now."
            )
            addVoiceCommand(
                triggerPhrase = "night beam",
                actionType = VoiceActionType.TOGGLE_TORCH,
                spokenReply = "Toggling optical torch."
            )
            addVoiceCommand(
                triggerPhrase = "security sweep",
                actionType = VoiceActionType.SECURITY_AUDIT,
                spokenReply = "Running offline permission and attack surface audit."
            )
            addVoiceCommand(
                triggerPhrase = "sentinel mode",
                actionType = VoiceActionType.ENABLE_ALWAYS_ACTIVE,
                spokenReply = "Sentinel always-active core initialized."
            )
            saveMemory(
                title = "Core Privacy Directive",
                content = "All inference, memory retention, and device automation stay 100% offline inside AES-256-GCM hardware-backed storage.",
                emotionTag = EmotionTone.PROTECTIVE.name,
                category = "System",
                importance = 5
            )
        }
    }
}
