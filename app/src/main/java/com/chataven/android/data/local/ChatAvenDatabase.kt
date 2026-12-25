package com.chataven.android.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val repoFullName: String?,
    val isPinned: Boolean = false,
    val updatedAt: Long
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String, // "user" | "assistant"
    val content: String,
    val toolTrace: String? = null,
    val generatedImageUri: String? = null,
    val isStopped: Boolean = false,
    val createdAt: Long
)

@Entity(tableName = "cloud_builds")
data class CloudBuildEntity(
    @PrimaryKey val runId: Long,
    val repoFullName: String,
    val branch: String,
    val workflowName: String,
    val status: String,      // queued | in_progress | completed | disconnected
    val conclusion: String?, // success | failure | cancelled | null
    val currentStep: String,
    val artifactId: Long? = null,
    val downloadedApkPath: String? = null,
    val errorLogExcerpt: String? = null,
    val updatedAt: Long
)

@Entity(tableName = "mcp_servers")
data class McpServerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val transport: String, // built_in | stdio | sse | http
    val endpointOrCommand: String,
    val enabled: Boolean,
    val builtIn: Boolean = false
)

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_sessions ORDER BY isPinned DESC, updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions ORDER BY isPinned DESC, updatedAt DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int): Flow<List<ChatSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: ChatSessionEntity)

    @Query("UPDATE chat_sessions SET title = :title, updatedAt = :ts WHERE id = :id")
    suspend fun renameSession(id: String, title: String, ts: Long)

    @Query("UPDATE chat_sessions SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("DELETE FROM chat_sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    fun observeMessages(sessionId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    suspend fun getMessagesOnce(sessionId: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: ChatMessageEntity)

    @Query("UPDATE chat_messages SET content = :content WHERE id = :id AND role = 'user'")
    suspend fun editUserMessage(id: String, content: String)
}

@Dao
interface CloudBuildDao {
    @Query("SELECT * FROM cloud_builds ORDER BY updatedAt DESC")
    fun observeBuilds(): Flow<List<CloudBuildEntity>>

    @Query("SELECT * FROM cloud_builds WHERE status != 'completed' ORDER BY updatedAt DESC")
    suspend fun getActiveBuilds(): List<CloudBuildEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuild(build: CloudBuildEntity)
}

@Dao
interface McpServerDao {
    @Query("SELECT * FROM mcp_servers ORDER BY builtIn DESC, name ASC")
    fun observeServers(): Flow<List<McpServerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(server: McpServerEntity)

    @Query("UPDATE mcp_servers SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM mcp_servers WHERE id = :id AND builtIn = 0")
    suspend fun deleteCustom(id: String)
}

@Database(
    entities = [
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        CloudBuildEntity::class,
        McpServerEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ChatAvenDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun cloudBuildDao(): CloudBuildDao
    abstract fun mcpServerDao(): McpServerDao
}
