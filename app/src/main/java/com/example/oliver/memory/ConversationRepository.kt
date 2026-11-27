package com.example.oliver.memory

import android.util.Log
import com.example.oliver.character.runtime.EmotionCategory
import com.example.oliver.core.diagnostics.OperationType
import com.example.oliver.core.diagnostics.handleFirestoreError
import com.example.oliver.memory.cloud.ConversationMessage
import com.example.oliver.memory.cloud.ConversationSession
import com.example.oliver.memory.local.ConversationDao
import com.example.oliver.memory.local.ConversationMessageEntity
import com.example.oliver.memory.local.ConversationSessionEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class ConversationContextWindow(
    val rollingSummary: String,
    val recentMessages: List<ConversationMessageEntity>
)

class ConversationRepository(
    private val db: FirebaseFirestore,
    private val dao: ConversationDao,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing conversations.")
    }

    fun observeLocalMessages(sessionId: String, userId: String): Flow<List<ConversationMessageEntity>> =
        dao.observeMessages(sessionId, userId)

    fun observeCloudSessions(userId: String): Flow<List<ConversationSession>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/conversations"
        db.collection("users").document(userId).collection("conversations")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { snap ->
                emit(snap.toObjects(ConversationSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
    }

    suspend fun ensureSession(
        sessionId: String,
        userId: String,
        title: String = "Studio Session",
        syncToCloud: Boolean = true
    ): Result<Unit> {
        val safeTitle = title.trim().ifBlank { "Studio Session" }.take(120)
        val existingLocal = dao.getSession(sessionId)
        val nowMs = System.currentTimeMillis()
        if (existingLocal == null) {
            dao.upsertSession(
                ConversationSessionEntity(
                    sessionId = sessionId,
                    userId = userId,
                    title = safeTitle,
                    summary = "",
                    lastEmotion = EmotionCategory.NEUTRAL.name,
                    messageCount = 0,
                    modelUsed = "gemini-4-hydrogen",
                    updatedAtMs = nowMs
                )
            )
        }
        if (!syncToCloud) return Result.success(Unit)
        val path = "users/$userId/conversations/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("conversations").document(sessionId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "summary" to "",
                        "lastEmotion" to EmotionCategory.NEUTRAL.name,
                        "messageCount" to 0,
                        "modelUsed" to "gemini-4-hydrogen",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        sessionId: String,
        userId: String,
        role: String,
        text: String,
        modelId: String,
        emotion: EmotionCategory,
        hasAttachment: Boolean = false,
        syncToCloud: Boolean = true
    ): Result<Unit> {
        val safeRole = if (role in setOf("USER", "OLIVER", "SYSTEM_SUMMARY")) role else "USER"
        val safeText = text.trim().ifBlank { "(empty)" }.take(8000)
        val safeModel = modelId.trim().ifBlank { "gemini-4-hydrogen" }.take(64)
        val safeEmotion = emotion.name.take(32)
        val messageId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val nowMs = System.currentTimeMillis()

        val entity = ConversationMessageEntity(
            messageId = messageId,
            sessionId = sessionId,
            userId = userId,
            role = safeRole,
            text = safeText,
            modelId = safeModel,
            emotion = safeEmotion,
            hasAttachment = hasAttachment,
            summarized = false,
            createdAtMs = nowMs
        )
        dao.upsertMessage(entity)

        val currentSession = dao.getSession(sessionId)
        val nextCount = ((currentSession?.messageCount ?: 0) + 1).coerceAtMost(100000)
        dao.upsertSession(
            ConversationSessionEntity(
                sessionId = sessionId,
                userId = userId,
                title = currentSession?.title ?: "Studio Session",
                summary = currentSession?.summary ?: "",
                lastEmotion = safeEmotion,
                messageCount = nextCount,
                modelUsed = safeModel,
                updatedAtMs = nowMs
            )
        )

        if (!syncToCloud) return Result.success(Unit)
        val msgPath = "users/$userId/conversations/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            ensureSession(sessionId, uid, syncToCloud = true)
            db.collection("users").document(uid)
                .collection("conversations").document(sessionId)
                .collection("messages").document(messageId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "role" to safeRole,
                        "text" to safeText,
                        "modelId" to safeModel,
                        "emotion" to safeEmotion,
                        "hasAttachment" to hasAttachment,
                        "summarized" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            db.collection("users").document(uid)
                .collection("conversations").document(sessionId)
                .update(
                    mapOf(
                        "lastEmotion" to safeEmotion,
                        "messageCount" to nextCount,
                        "modelUsed" to safeModel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgPath)
            Result.failure(e)
        }
    }

    suspend fun retrieveRecentContext(
        sessionId: String,
        userId: String,
        maxRecentTurns: Int = 10
    ): ConversationContextWindow {
        val session = dao.getSession(sessionId)
        val recent = dao.getRecentMessages(sessionId, userId, maxRecentTurns).reversed()
        return ConversationContextWindow(
            rollingSummary = session?.summary.orEmpty(),
            recentMessages = recent
        )
    }

    suspend fun summarizeOlderInteractions(
        sessionId: String,
        userId: String,
        keepRecentCount: Int = 8,
        syncToCloud: Boolean = true,
        summarizer: suspend (String) -> String
    ): Result<String> {
        val unsummarized = dao.getUnsummarizedMessages(sessionId, userId)
        if (unsummarized.size <= keepRecentCount) {
            return Result.success(dao.getSession(sessionId)?.summary.orEmpty())
        }
        val toSummarize = unsummarized.dropLast(keepRecentCount)
        val existingSummary = dao.getSession(sessionId)?.summary.orEmpty()
        val transcript = buildString {
            if (existingSummary.isNotBlank()) {
                appendLine("Existing summary: $existingSummary")
            }
            toSummarize.forEach { msg ->
                appendLine("${msg.role}: ${msg.text}")
            }
        }
        return try {
            val compressed = summarizer(transcript).trim().take(4000)
            dao.markSummarized(toSummarize.map { it.messageId })
            val currentSession = dao.getSession(sessionId)
            dao.upsertSession(
                ConversationSessionEntity(
                    sessionId = sessionId,
                    userId = userId,
                    title = currentSession?.title ?: "Studio Session",
                    summary = compressed,
                    lastEmotion = currentSession?.lastEmotion ?: EmotionCategory.NEUTRAL.name,
                    messageCount = currentSession?.messageCount ?: toSummarize.size,
                    modelUsed = currentSession?.modelUsed ?: "gemini-3.1-flash-lite",
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            if (syncToCloud && auth.currentUser?.uid == userId) {
                db.collection("users").document(userId)
                    .collection("conversations").document(sessionId)
                    .update(
                        mapOf(
                            "summary" to compressed,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(compressed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ConversationRepo", "Summarization failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun syncRecentFromCloud(sessionId: String, userId: String) {
        try {
            val uid = auth.currentUser?.uid ?: return
            if (uid != userId) return
            val snap = db.collection("users").document(uid)
                .collection("conversations").document(sessionId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(40)
                .get()
                .await()
            val cloudMessages = snap.toObjects(
                ConversationMessage::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            cloudMessages.forEach { msg ->
                dao.upsertMessage(
                    ConversationMessageEntity(
                        messageId = msg.id,
                        sessionId = sessionId,
                        userId = uid,
                        role = msg.role,
                        text = msg.text,
                        modelId = msg.modelId,
                        emotion = msg.emotion,
                        hasAttachment = msg.hasAttachment,
                        summarized = msg.summarized,
                        createdAtMs = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$userId/conversations/$sessionId/messages")
        }
    }
}
