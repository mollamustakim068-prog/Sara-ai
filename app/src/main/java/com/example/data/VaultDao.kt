package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM encrypted_memories ORDER BY importance DESC, createdAt DESC")
    fun observeMemories(): Flow<List<MemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity): Long

    @Query("DELETE FROM encrypted_memories WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("DELETE FROM encrypted_memories")
    suspend fun clearMemories()

    @Query("SELECT * FROM encrypted_messages ORDER BY timestamp ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM encrypted_messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM custom_voice_commands ORDER BY createdAt DESC")
    fun observeVoiceCommands(): Flow<List<CustomCommandEntity>>

    @Query("SELECT * FROM custom_voice_commands WHERE isEnabled = 1")
    suspend fun getEnabledVoiceCommands(): List<CustomCommandEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoiceCommand(command: CustomCommandEntity): Long

    @Query("UPDATE custom_voice_commands SET executionCount = executionCount + 1 WHERE id = :id")
    suspend fun incrementCommandCount(id: Long)

    @Query("UPDATE custom_voice_commands SET isEnabled = :enabled WHERE id = :id")
    suspend fun setCommandEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM custom_voice_commands WHERE id = :id")
    suspend fun deleteVoiceCommand(id: Long)

    @Query("SELECT COUNT(*) FROM custom_voice_commands")
    suspend fun countVoiceCommands(): Int
}
