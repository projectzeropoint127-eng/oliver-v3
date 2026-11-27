package com.example.oliver.memory.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "conversation_sessions")
data class ConversationSessionEntity(
    @PrimaryKey val sessionId: String,
    val userId: String,
    val title: String,
    val summary: String,
    val lastEmotion: String,
    val messageCount: Int,
    val modelUsed: String,
    val updatedAtMs: Long
)

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey val messageId: String,
    val sessionId: String,
    val userId: String,
    val role: String,
    val text: String,
    val modelId: String,
    val emotion: String,
    val hasAttachment: Boolean,
    val summarized: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "local_memory_notes")
data class LocalMemoryEntity(
    @PrimaryKey val memoryId: String,
    val userId: String,
    val category: String,
    val title: String,
    val content: String,
    val importance: Int,
    val source: String,
    val updatedAtMs: Long
)

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_sessions WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeSessions(userId: String): Flow<List<ConversationSessionEntity>>

    @Query("SELECT * FROM conversation_sessions WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getSession(sessionId: String): ConversationSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: ConversationSessionEntity)

    @Query("SELECT * FROM conversation_messages WHERE sessionId = :sessionId AND userId = :userId ORDER BY createdAtMs ASC")
    fun observeMessages(sessionId: String, userId: String): Flow<List<ConversationMessageEntity>>

    @Query("SELECT * FROM conversation_messages WHERE sessionId = :sessionId AND userId = :userId ORDER BY createdAtMs DESC LIMIT :limit")
    suspend fun getRecentMessages(sessionId: String, userId: String, limit: Int): List<ConversationMessageEntity>

    @Query("SELECT * FROM conversation_messages WHERE sessionId = :sessionId AND userId = :userId AND summarized = 0 ORDER BY createdAtMs ASC")
    suspend fun getUnsummarizedMessages(sessionId: String, userId: String): List<ConversationMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: ConversationMessageEntity)

    @Query("UPDATE conversation_messages SET summarized = 1 WHERE messageId IN (:messageIds)")
    suspend fun markSummarized(messageIds: List<String>)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM local_memory_notes WHERE userId = :userId ORDER BY importance DESC, updatedAtMs DESC")
    fun observeMemories(userId: String): Flow<List<LocalMemoryEntity>>

    @Query("SELECT * FROM local_memory_notes WHERE userId = :userId ORDER BY importance DESC, updatedAtMs DESC LIMIT :limit")
    suspend fun getTopMemories(userId: String, limit: Int): List<LocalMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemories(items: List<LocalMemoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(item: LocalMemoryEntity)

    @Query("DELETE FROM local_memory_notes WHERE memoryId = :memoryId")
    suspend fun deleteById(memoryId: String)
}

@Database(
    entities = [
        ConversationSessionEntity::class,
        ConversationMessageEntity::class,
        LocalMemoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class OliverDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun memoryDao(): MemoryDao

    companion object {
        @Volatile
        private var instance: OliverDatabase? = null

        fun getInstance(context: Context): OliverDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OliverDatabase::class.java,
                    "oliver_companion.db"
                ).build().also { instance = it }
            }
        }
    }
}
