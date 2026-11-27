package com.example.oliver.memory

import com.example.oliver.core.diagnostics.OperationType
import com.example.oliver.core.diagnostics.handleFirestoreError
import com.example.oliver.memory.cloud.MemoryItem
import com.example.oliver.memory.local.LocalMemoryEntity
import com.example.oliver.memory.local.MemoryDao
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MemoryRepository(
    private val db: FirebaseFirestore,
    private val dao: MemoryDao,
    private val auth: FirebaseAuth
) {
    private val validCategories = setOf("PREFERENCE", "PROJECT", "FACT", "SESSION_SUMMARY")
    private val validSources = setOf("CONVERSATION", "USER_ADDED", "SUMMARIZER")

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing memories.")
    }

    fun observeMemories(userId: String): Flow<List<MemoryItem>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/memories"
        db.collection("users").document(userId).collection("memories")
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
            .collect { snapshot ->
                val items = snapshot.toObjects(
                    MemoryItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareByDescending<MemoryItem> { it.importance }
                        .thenByDescending { it.updatedAt?.seconds ?: 0L }
                )
                dao.upsertMemories(
                    items.map { item ->
                        LocalMemoryEntity(
                            memoryId = item.id,
                            userId = item.userId,
                            category = item.category,
                            title = item.title,
                            content = item.content,
                            importance = item.importance,
                            source = item.source,
                            updatedAtMs = item.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                )
                emit(items)
            }
    }

    suspend fun getTopLocalMemories(userId: String, limit: Int = 8): List<LocalMemoryEntity> =
        dao.getTopMemories(userId, limit)

    suspend fun saveMemory(
        category: String,
        title: String,
        content: String,
        importance: Int = 3,
        source: String = "USER_ADDED",
        syncToCloud: Boolean = true
    ): Result<Unit> {
        val safeCategory = if (category in validCategories) category else "FACT"
        val safeSource = if (source in validSources) source else "USER_ADDED"
        val safeTitle = title.trim().ifBlank { "Memory Note" }.take(120)
        val safeContent = content.trim().take(2000)
        require(safeContent.isNotEmpty()) { "Memory content cannot be empty." }
        val safeImportance = importance.coerceIn(1, 5)
        val memoryId = "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))

        dao.upsertMemory(
            LocalMemoryEntity(
                memoryId = memoryId,
                userId = uid,
                category = safeCategory,
                title = safeTitle,
                content = safeContent,
                importance = safeImportance,
                source = safeSource,
                updatedAtMs = System.currentTimeMillis()
            )
        )

        if (!syncToCloud) return Result.success(Unit)
        val docPath = "users/$uid/memories/$memoryId"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid)
                .collection("memories").document(memoryId)
                .set(
                    mapOf(
                        "userId" to activeUid,
                        "category" to safeCategory,
                        "title" to safeTitle,
                        "content" to safeContent,
                        "importance" to safeImportance,
                        "source" to safeSource,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        memoryId: String,
        category: String,
        title: String,
        content: String,
        importance: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank()) { "Memory ID must not be blank" }
            val safeCategory = if (category in validCategories) category else "FACT"
            val safeTitle = title.trim().ifBlank { "Memory Note" }.take(120)
            val safeContent = content.trim().take(2000)
            require(safeContent.isNotEmpty()) { "Memory content cannot be empty" }
            val safeImportance = importance.coerceIn(1, 5)

            dao.upsertMemory(
                LocalMemoryEntity(
                    memoryId = memoryId,
                    userId = uid,
                    category = safeCategory,
                    title = safeTitle,
                    content = safeContent,
                    importance = safeImportance,
                    source = "USER_ADDED",
                    updatedAtMs = System.currentTimeMillis()
                )
            )

            val docRef = db.collection("users").document(uid)
                .collection("memories").document(memoryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "category" to safeCategory,
                    "title" to safeTitle,
                    "content" to safeContent,
                    "importance" to safeImportance,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank()) { "Memory ID must not be blank" }
            dao.deleteById(memoryId)
            val docRef = db.collection("users").document(uid)
                .collection("memories").document(memoryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
