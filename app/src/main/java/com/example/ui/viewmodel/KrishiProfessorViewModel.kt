package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppLanguage
import com.example.data.model.FarmerProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "KrishiProfessorVm"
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

data class ProfessorChatTurn(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val hasPhoto: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

sealed interface ProfessorUiState {
    data object Idle : ProfessorUiState
    data object Loading : ProfessorUiState
    data class Streaming(val partialText: String) : ProfessorUiState
    data class Success(val lastReply: String) : ProfessorUiState
    data class Error(val message: String) : ProfessorUiState
}

class KrishiProfessorViewModel : ViewModel() {

    private val sharedSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are an experienced Indian Krishi Professor & Agricultural Scientist (કૃષિ વૈજ્ઞાનિક / ખેતી નિષ્ણાત પ્રોફેસર / कृषि विशेषज्ञ) advising farmers directly.
                Rules:
                1. Respond in the farmer's preferred language provided in the context (Gujarati, Hindi, or English) unless the farmer writes explicitly in another language.
                2. Give practical, clear, field-ready guidance: exact dosage per liter or per bigha/acre, irrigation timing, pest/disease identification, soil health, and government scheme hints where relevant.
                3. Warn clearly about pesticide safety (mask, gloves, waiting period before harvest) whenever recommending chemical sprays.
                4. Keep answers concise, bulleted, and easy for a farmer to read on mobile. If a crop photo is attached, analyze leaf color, spots, pests, or nutrient symptoms carefully and mention if photo clarity is insufficient.
                5. Never invent fake statistics or prices. If exact local mandi rate or lab soil value is unknown, tell the farmer how to verify locally (KVK / soil health card / e-NAM).
                """.trimIndent()
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW or higher (MINIMAL throws HTTP 400).
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val conversationHistory = mutableListOf<Content>()

    private val _turns = MutableStateFlow<List<ProfessorChatTurn>>(emptyList())
    val turns: StateFlow<List<ProfessorChatTurn>> = _turns.asStateFlow()

    private val _uiState = MutableStateFlow<ProfessorUiState>(ProfessorUiState.Idle)
    val uiState: StateFlow<ProfessorUiState> = _uiState.asStateFlow()

    private val _attachedBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedBitmap: StateFlow<Bitmap?> = _attachedBitmap.asStateFlow()

    private var lastQuestionText: String? = null
    private var lastQuestionBitmap: Bitmap? = null

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun attachImageFromUri(context: Context, uri: Uri, onDecodeFailed: () -> Unit) {
        viewModelScope.launch {
            val decoded = decodeScaledBitmap(context, uri, maxDimension = 896)
            if (decoded != null) {
                _attachedBitmap.value = decoded
            } else {
                onDecodeFailed()
            }
        }
    }

    fun clearAttachedImage() {
        _attachedBitmap.value = null
    }

    fun askProfessor(
        question: String,
        language: AppLanguage,
        profile: FarmerProfile
    ) {
        val cleanQuestion = question.trim()
        val image = _attachedBitmap.value
        if (cleanQuestion.isBlank() && image == null) return
        if (_uiState.value is ProfessorUiState.Loading || _uiState.value is ProfessorUiState.Streaming) return

        val effectivePrompt = cleanQuestion.ifBlank {
            when (language) {
                AppLanguage.GU -> "આ પાકનો ફોટો તપાસીને રોગ, ખાતર અને ઉપચાર જણાવો."
                AppLanguage.HI -> "इस फसल की फोटो देखकर रोग, खाद और उपचार बताएं।"
                AppLanguage.EN -> "Please examine this crop photo and advise on disease, nutrition, and treatment."
            }
        }

        lastQuestionText = effectivePrompt
        lastQuestionBitmap = image
        _attachedBitmap.value = null

        _turns.value = _turns.value + ProfessorChatTurn(
            isUser = true,
            text = effectivePrompt,
            hasPhoto = image != null
        )

        val contextPreamble = buildString {
            append("[Farmer Profile: ")
            append("Name=${profile.name.ifBlank { "Farmer" }}, ")
            if (profile.village.isNotBlank()) append("Village=${profile.village}, ")
            if (profile.district.isNotBlank()) append("District=${profile.district}, ")
            append("State=${profile.state.ifBlank { "Gujarat" }}, ")
            append("Land=${profile.bigha} bigha, ")
            if (profile.cropsCultivated.isNotBlank()) append("Crops=${profile.cropsCultivated}, ")
            append("PreferredReplyLanguage=${language.nativeName}]")
        }

        val promptContent = content("user") {
            if (image != null) image(image)
            text("$contextPreamble\n\nFarmer Question: $effectivePrompt")
        }

        viewModelScope.launch {
            _uiState.value = ProfessorUiState.Loading
            try {
                val historySnapshot = conversationHistory.toList()
                val fullReply = runWithFallback { model ->
                    val chat = model.startChat(history = historySnapshot)
                    val buffer = StringBuilder()
                    var emittedFirstToken = false
                    chat.sendMessageStream(promptContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            emittedFirstToken = true
                            _uiState.value = ProfessorUiState.Streaming(buffer.toString())
                        }
                    }
                    if (!emittedFirstToken && buffer.isEmpty()) {
                        ""
                    } else {
                        buffer.toString()
                    }
                }

                if (fullReply.isNotBlank()) {
                    conversationHistory.add(content("user") { text(effectivePrompt) })
                    conversationHistory.add(content("model") { text(fullReply) })
                    _turns.value = _turns.value + ProfessorChatTurn(
                        isUser = false,
                        text = fullReply
                    )
                    _uiState.value = ProfessorUiState.Success(fullReply)
                } else {
                    _uiState.value = ProfessorUiState.Error(
                        when (language) {
                            AppLanguage.GU -> "પ્રોફેસર તરફથી ખાલી જવાબ મળ્યો. કૃપા કરીને ફરી પ્રયાસ કરો."
                            AppLanguage.HI -> "प्रोफेसर से खाली उत्तर मिला। कृपया पुनः प्रयास करें।"
                            AppLanguage.EN -> "Krishi Professor returned an empty response. Please try again."
                        }
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Krishi Professor request timed out after fallback", e)
                _uiState.value = ProfessorUiState.Error(
                    when (language) {
                        AppLanguage.GU -> "સમય મર્યાદા પૂરી થઈ. કૃપા કરીને ઇન્ટરનેટ તપાસી ફરી પૂછો."
                        AppLanguage.HI -> "समय समाप्त हो गया। कृपया नेटवर्क जांच कर पुनः पूछें।"
                        AppLanguage.EN -> "Request timed out. Please check your network and retry."
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Krishi Professor inference failed", e)
                val rawMsg = e.localizedMessage?.trim().orEmpty()
                val lower = rawMsg.lowercase()
                val friendly = when {
                    "app check" in lower || "token" in lower || "403" in lower -> when (language) {
                        AppLanguage.GU -> "AI સુરક્ષા ટોકન ચકાસણીમાં ખામી ($rawMsg). કૃપા કરીને નવીનતમ APK ઇન્સ્ટોલ કરો અથવા 'કૃષિ અધિકારીઓ' ટૅબમાંથી સીધી વાત કરો."
                        AppLanguage.HI -> "AI टोकन सत्यापन में समस्या ($rawMsg)। कृपया नवीनतम APK इंस्टॉल करें या 'कृषि अधिकारी' टैब से सीधे पूछें।"
                        AppLanguage.EN -> "AI token verification issue ($rawMsg). Please retry or message a human Krishi Officer directly."
                    }
                    else -> rawMsg.ifBlank {
                        when (language) {
                            AppLanguage.GU -> "કૃષિ પ્રોફેસર જવાબ આપી શક્યા નહીં. ફરી પ્રયાસ કરો."
                            AppLanguage.HI -> "कृषि प्रोफ़ेसर उत्तर नहीं दे सके। कृपया पुनः प्रयास करें।"
                            AppLanguage.EN -> "Krishi Professor request failed. Please retry."
                        }
                    }
                }
                _uiState.value = ProfessorUiState.Error(friendly)
            }
        }
    }

    fun retryLastQuestion(language: AppLanguage, profile: FarmerProfile) {
        val q = lastQuestionText ?: return
        if (lastQuestionBitmap != null && _attachedBitmap.value == null) {
            _attachedBitmap.value = lastQuestionBitmap
        }
        // Avoid duplicating the user message on retry if the very last turn matches and wasn't answered
        val cur = _turns.value
        if (cur.lastOrNull()?.isUser == true) {
            _turns.value = cur.dropLast(1)
        }
        askProfessor(q, language, profile)
    }

    fun clearConversation() {
        conversationHistory.clear()
        _turns.value = emptyList()
        _attachedBitmap.value = null
        lastQuestionText = null
        lastQuestionBitmap = null
        _uiState.value = ProfessorUiState.Idle
    }

    private suspend fun decodeScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null

            var sampleSize = 1
            while ((srcW / sampleSize) > maxDimension * 2 || (srcH / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@runCatching null

            val rotation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    val exif = ExifInterface(stream)
                    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                }.getOrDefault(0f)
            } ?: 0f

            val rotated = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else decoded

            val longest = max(rotated.width, rotated.height)
            if (longest > maxDimension) {
                val scale = maxDimension.toFloat() / longest.toFloat()
                val targetW = (rotated.width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (rotated.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rotated, targetW, targetH, true).also {
                    if (it !== rotated) rotated.recycle()
                }
            } else rotated
        }.getOrNull()
    }
}
