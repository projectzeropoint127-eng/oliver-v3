package com.example.oliver.core.diagnostics

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

data class DiagnosticsSnapshot(
    val currentFps: Int = 60,
    val lastAiLatencyMs: Long = 0L,
    val lastModelUsed: String = "gemini-4-hydrogen",
    val firestoreErrorsLogged: Int = 0,
    val activeSyncStatus: String = "Ready"
)

class DiagnosticsTracker {
    private val _snapshot = MutableStateFlow(DiagnosticsSnapshot())
    val snapshot: StateFlow<DiagnosticsSnapshot> = _snapshot.asStateFlow()

    fun recordFpsSample(fps: Int) {
        _snapshot.update { it.copy(currentFps = fps.coerceIn(1, 120)) }
    }

    fun recordAiLatency(modelId: String, latencyMs: Long) {
        _snapshot.update {
            it.copy(
                lastModelUsed = modelId,
                lastAiLatencyMs = latencyMs.coerceAtLeast(0L)
            )
        }
    }

    fun recordSyncStatus(status: String) {
        _snapshot.update { it.copy(activeSyncStatus = status) }
    }

    fun recordFirestoreError() {
        _snapshot.update { it.copy(firestoreErrorsLogged = it.firestoreErrorsLogged + 1) }
    }
}
