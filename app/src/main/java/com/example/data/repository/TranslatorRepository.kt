package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.appcheck.configureAppCheck
import com.example.appcheck.ensureFirebaseInitialized
import com.example.data.model.SupportedLanguages
import com.example.data.model.TranslateTone
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "TranslatorRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface TranslateUiState {
    data object Idle : TranslateUiState
    data object Loading : TranslateUiState
    data class Streaming(val text: String) : TranslateUiState
    data class Success(val text: String) : TranslateUiState
    data class Error(val message: String) : TranslateUiState
}

class TranslatorRepository(private val context: Context) {

    private val systemPrompt = content {
        text(
            "You are a fast, accurate real-time keyboard translator. " +
                "Translate the user's text faithfully into the requested target language. " +
                "Preserve emojis, punctuation, line breaks, and names accurately. " +
                "Output ONLY the translated text with zero explanations, quotes, or prefixes."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                temperature = 0.2f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL with HTTP 400.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    fun streamTranslation(
        text: String,
        sourceLangCode: String,
        targetLangCode: String,
        tone: TranslateTone
    ): Flow<TranslateUiState> = flow {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            emit(TranslateUiState.Idle)
            return@flow
        }

        val sourceLabel = if (sourceLangCode == "auto") {
            "automatically detected language"
        } else {
            SupportedLanguages.findByCode(sourceLangCode).name
        }
        val targetLabel = SupportedLanguages.findByCode(targetLangCode).name
        val prompt = buildString {
            append("Source language: ").append(sourceLabel).append('\n')
            append("Target language: ").append(targetLabel).append('\n')
            append("Tone: ").append(tone.instruction).append('\n')
            append("Text to translate:\n").append(cleanText)
        }

        emit(TranslateUiState.Loading)

        if (!ensureFirebaseInitialized(context)) {
            emit(
                TranslateUiState.Error(
                    "Translator could not start because Firebase isn't configured in this build (missing google-services.json)."
                )
            )
            return@flow
        }
        configureAppCheck(context, null)

        try {
            val result = try {
                streamWithTimeout(primaryModel, PRIMARY_TIMEOUT_MS, prompt) { partial ->
                    emit(TranslateUiState.Streaming(partial))
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary translator timed out; failing over", e)
                emit(TranslateUiState.Loading)
                streamWithTimeout(fallbackModel, FALLBACK_TIMEOUT_MS, prompt) { partial ->
                    emit(TranslateUiState.Streaming(partial))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                Log.w(TAG, "Primary translator hit transient error; failing over", e)
                emit(TranslateUiState.Loading)
                streamWithTimeout(fallbackModel, FALLBACK_TIMEOUT_MS, prompt) { partial ->
                    emit(TranslateUiState.Streaming(partial))
                }
            }

            if (result.isNotBlank()) {
                emit(TranslateUiState.Success(result.trim()))
            } else {
                emit(TranslateUiState.Error("Translator returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out after fallback", e)
            emit(TranslateUiState.Error("Translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            emit(
                TranslateUiState.Error(
                    e.localizedMessage ?: "Translation failed. Check your connection and retry."
                )
            )
        }
    }

    private suspend fun streamWithTimeout(
        model: GenerativeModel,
        timeoutMs: Long,
        prompt: String,
        onPartial: suspend (String) -> Unit
    ): String = withTimeout(timeoutMs) {
        val builder = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                builder.append(delta)
                onPartial(builder.toString())
            }
        }
        builder.toString()
    }
}
