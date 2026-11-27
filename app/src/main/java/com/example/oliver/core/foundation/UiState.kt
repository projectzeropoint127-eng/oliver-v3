package com.example.oliver.core.foundation

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OliverLocale(val code: String, val displayName: String) {
    EN("en", "English"),
    SI("si", "Sinhala (Foundation)"),
    JA("ja", "Japanese (Foundation)"),
    ES("es", "Spanish (Foundation)");

    companion object {
        fun fromCode(code: String): OliverLocale =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

object OliverStringCatalog {
    fun greetingForLocale(locale: OliverLocale, userName: String): String {
        val safeName = userName.ifBlank { "there" }
        return when (locale) {
            OliverLocale.EN -> "Hey $safeName, the studio is ready whenever you are."
            OliverLocale.SI -> "Ayubowan $safeName! Studio is ready."
            OliverLocale.JA -> "Konbanwa $safeName! Studio is ready."
            OliverLocale.ES -> "Hola $safeName! El estudio esta listo."
        }
    }
}
