package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UnlimitDao {

    // Personas
    @Query("SELECT * FROM ai_personas ORDER BY isDefault DESC, createdAt ASC")
    fun observePersonas(): Flow<List<AiPersonaEntity>>

    @Query("SELECT COUNT(*) FROM ai_personas")
    suspend fun getPersonaCount(): Int

    @Query("SELECT * FROM ai_personas WHERE id = :id LIMIT 1")
    suspend fun getPersonaById(id: Long): AiPersonaEntity?

    @Query("SELECT * FROM ai_personas ORDER BY isDefault DESC, createdAt ASC LIMIT 1")
    suspend fun getFirstPersona(): AiPersonaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPersona(persona: AiPersonaEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPersonas(personas: List<AiPersonaEntity>)

    @Update
    suspend fun updatePersona(persona: AiPersonaEntity)

    @Query("DELETE FROM ai_personas WHERE id = :id")
    suspend fun deletePersonaById(id: Long)

    // Sessions
    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): ChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSessionEntity): Long

    @Query("UPDATE chat_sessions SET title = :title, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionTitleAndTime(sessionId: Long, title: String, updatedAt: Long)

    @Query("UPDATE chat_sessions SET personaId = :personaId, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionPersona(sessionId: Long, personaId: Long, updatedAt: Long)

    @Query("UPDATE chat_sessions SET updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun touchSession(sessionId: Long, updatedAt: Long)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    // Messages
    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC, id ASC")
    fun observeMessagesForSession(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessagesForSession(sessionId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: Long)

    // Studio Projects (Apps & Games)
    @Query("SELECT * FROM studio_projects ORDER BY updatedAt DESC")
    fun observeStudioProjects(): Flow<List<StudioProjectEntity>>

    @Query("SELECT * FROM studio_projects WHERE id = :id LIMIT 1")
    suspend fun getStudioProjectById(id: Long): StudioProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudioProject(project: StudioProjectEntity): Long

    @Update
    suspend fun updateStudioProject(project: StudioProjectEntity)

    @Query("DELETE FROM studio_projects WHERE id = :id")
    suspend fun deleteStudioProjectById(id: Long)

    // Studio Snapshots
    @Query("SELECT * FROM studio_snapshots WHERE projectId = :projectId ORDER BY createdAt DESC, id DESC")
    fun observeStudioSnapshots(projectId: Long): Flow<List<StudioSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudioSnapshot(snapshot: StudioSnapshotEntity): Long

    @Query("DELETE FROM studio_snapshots WHERE id = :id")
    suspend fun deleteStudioSnapshotById(id: Long)

    // Auto-Clipboard
    @Query("SELECT * FROM clipboard_entries ORDER BY createdAt DESC, id DESC LIMIT 40")
    fun observeClipboardEntries(): Flow<List<ClipboardEntryEntity>>

    @Query("SELECT * FROM clipboard_entries ORDER BY createdAt DESC, id DESC LIMIT 1")
    suspend fun getLatestClipboardEntry(): ClipboardEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClipboardEntry(entry: ClipboardEntryEntity): Long

    @Query("DELETE FROM clipboard_entries WHERE id = :id")
    suspend fun deleteClipboardEntryById(id: Long)

    @Query("DELETE FROM clipboard_entries WHERE id NOT IN (SELECT id FROM clipboard_entries ORDER BY createdAt DESC, id DESC LIMIT 40)")
    suspend fun trimClipboardEntries()

    @Query("DELETE FROM clipboard_entries")
    suspend fun clearClipboardEntries()
}
