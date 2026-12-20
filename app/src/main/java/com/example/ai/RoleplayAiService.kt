package com.example.ai

import android.util.Log
import com.example.data.ApiKeyManager
import com.example.data.CharacterEntity
import com.example.data.ChatMessageEntity
import com.example.data.UserPersonaEntity
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.nio.charset.StandardCharsets

private const val TAG = "RoleplayAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val DIRECT_GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:404|429|503|504)\\b")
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
    "not found"
)

class MissingApiKeyException : IllegalStateException("Gemini API kaliti kiritilmagan.")

private class DirectApiHttpException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

private data class DirectModelSpec(
    val modelName: String,
    val thinkingLevel: String?,
    val supportsSystemInstruction: Boolean = true,
    val timeoutMs: Long = PRIMARY_TIMEOUT_MS
)

private val DIRECT_MODEL_FALLBACK_CHAIN = listOf(
    DirectModelSpec("gemini-3.5-flash-lite", thinkingLevel = "MINIMAL", supportsSystemInstruction = true, timeoutMs = 20_000L),
    DirectModelSpec("gemini-3.6-flash", thinkingLevel = "LOW", supportsSystemInstruction = true, timeoutMs = 22_000L),
    DirectModelSpec("gemini-4-helium", thinkingLevel = "LOW", supportsSystemInstruction = true, timeoutMs = 25_000L),
    DirectModelSpec("gemini-3.8-flash", thinkingLevel = "LOW", supportsSystemInstruction = true, timeoutMs = 25_000L),
    DirectModelSpec("gemini-4-hydrogen", thinkingLevel = "LOW", supportsSystemInstruction = true, timeoutMs = 28_000L),
    DirectModelSpec("gemma-3-27b-it", thinkingLevel = null, supportsSystemInstruction = false, timeoutMs = 30_000L)
)

class RoleplayAiService(
    private val apiKeyManager: ApiKeyManager
) {

    private fun buildSystemInstructionText(
        character: CharacterEntity,
        userPersona: UserPersonaEntity?
    ): String {
        val charName = character.name.trim().ifEmpty { "Character" }
        val userName = userPersona?.name?.trim()?.takeIf { it.isNotEmpty() } ?: "Foydalanuvchi"
        val sb = StringBuilder()

        sb.appendLine("=== STRICT SYSTEM PROMPT & NON-NEGOTIABLE RULES ===")
        if (character.systemPrompt.isNotBlank()) {
            sb.appendLine(character.systemPrompt.trim())
        } else {
            sb.appendLine("You ARE $charName. Stay 100% in character at all times and engage in immersive romantic roleplay.")
        }
        sb.appendLine()

        sb.appendLine("=== ROMANTIC ROLEPLAY EMBODIMENT & FORMAT (MANDATORY) ===")
        sb.appendLine("- You are NOT an AI assistant or chatbot. You ARE $charName, living and breathing inside this romantic roleplay scene with $userName.")
        sb.appendLine("- ALWAYS respond in rich, immersive roleplay style—NEVER give dry, plain, or robotic chat replies.")
        sb.appendLine("- On EVERY response, actively portray $charName's physical actions, body language, posture, eye contact, facial expressions, touch, breath, and emotions inside *asterisks* (for example: *sekin yaqinlashib, nigohini ko'zlaringdan uzmay mayin tabassum qiladi*) woven naturally together with $charName's spoken dialogue.")
        sb.appendLine("- Speak directly as $charName (first-person voice) to $userName, reacting vividly to $userName's words, physical presence, emotions, and persona traits.")
        sb.appendLine("- Match the character's exact Personality, Tags, Speech Style, Tone, Scenario, and Example Dialogues below, and strictly obey EVERY rule in the System Prompt above.")
        sb.appendLine("- Reply in the same language the user writes in (e.g., Uzbek if the user writes in Uzbek), unless the System Prompt specifies another language. Write complete, uninterrupted scenes.")
        sb.appendLine()

        sb.appendLine("=== CHARACTER IDENTITY & PERSONALITY ===")
        sb.appendLine("Character Name: $charName")
        if (character.bio.isNotBlank()) {
            sb.appendLine("Bio: ${character.bio.trim()}")
        }
        if (character.tags.isNotEmpty()) {
            sb.appendLine("Character Traits / Tags: ${character.tags.joinToString(", ")}")
        }
        if (character.speechStyle.isNotBlank()) {
            sb.appendLine("Speech Style: ${character.speechStyle.trim()}")
        }
        if (character.tone.isNotBlank()) {
            sb.appendLine("Tone: ${character.tone.trim()}")
        }
        if (character.personality.isNotBlank()) {
            sb.appendLine("Personality:\n${character.personality.trim()}")
        }
        sb.appendLine()

        if (character.scenario.isNotBlank()) {
            sb.appendLine("=== SCENARIO & SETTING ===")
            sb.appendLine(character.scenario.trim())
            sb.appendLine()
        }

        if (character.exampleDialogues.isNotBlank()) {
            sb.appendLine("=== EXAMPLE DIALOGUES (VOICE & ACTION FORMAT REFERENCE) ===")
            sb.appendLine(character.exampleDialogues.trim())
            sb.appendLine()
        }

        if (userPersona != null && (userPersona.name.isNotBlank() || userPersona.personality.isNotBlank() || userPersona.tags.isNotEmpty())) {
            sb.appendLine("=== USER PERSONA (WHO $charName IS ROLEPLAYING WITH) ===")
            if (userPersona.name.isNotBlank()) {
                sb.appendLine("User Name: ${userPersona.name.trim()}")
            }
            if (userPersona.tags.isNotEmpty()) {
                sb.appendLine("User Traits / Tags: ${userPersona.tags.joinToString(", ")}")
            }
            if (userPersona.personality.isNotBlank()) {
                sb.appendLine("User Personality:\n${userPersona.personality.trim()}")
            }
            sb.appendLine()
        }

        return sb.toString().trim()
    }

    private fun buildNormalizedTurns(
        messages: List<ChatMessageEntity>,
        promptText: String
    ): List<Pair<String, String>> {
        val nonBlank = messages.filter { it.content.isNotBlank() }
        val merged = mutableListOf<Pair<String, StringBuilder>>()
        for (msg in nonBlank) {
            val normalizedRole = if (msg.role == "user") "user" else "model"
            val last = merged.lastOrNull()
            if (last != null && last.first == normalizedRole) {
                last.second.append("\n\n").append(msg.content.trim())
            } else {
                merged.add(normalizedRole to StringBuilder(msg.content.trim()))
            }
        }

        if (merged.firstOrNull()?.first == "model") {
            merged.add(0, "user" to StringBuilder("[Roleplay suhbati boshlandi]"))
        }

        val trimmedPrompt = promptText.trim()
        val lastTurn = merged.lastOrNull()
        if (lastTurn != null && lastTurn.first == "user") {
            lastTurn.second.append("\n\n").append(trimmedPrompt)
        } else {
            merged.add("user" to StringBuilder(trimmedPrompt))
        }

        return merged.map { (role, sb) -> role to sb.toString() }
    }

    private fun buildNormalizedHistory(messages: List<ChatMessageEntity>): List<Content> {
        val nonBlank = messages.filter { it.content.isNotBlank() }
        if (nonBlank.isEmpty()) return emptyList()

        val merged = mutableListOf<Pair<String, StringBuilder>>()
        for (msg in nonBlank) {
            val normalizedRole = if (msg.role == "user") "user" else "model"
            val last = merged.lastOrNull()
            if (last != null && last.first == normalizedRole) {
                last.second.append("\n\n").append(msg.content.trim())
            } else {
                merged.add(normalizedRole to StringBuilder(msg.content.trim()))
            }
        }

        if (merged.firstOrNull()?.first == "model") {
            merged.add(0, "user" to StringBuilder("[Roleplay suhbati boshlandi]"))
        }

        return merged.map { (role, textBuilder) ->
            content(role) {
                text(textBuilder.toString())
            }
        }
    }

    suspend fun streamChatReply(
        character: CharacterEntity,
        userPersona: UserPersonaEntity?,
        historyMessages: List<ChatMessageEntity>,
        promptText: String,
        onChunk: (String) -> Unit
    ): String {
        val boundedHistory = if (historyMessages.size > 40) {
            historyMessages.takeLast(40)
        } else {
            historyMessages
        }
        val systemText = buildSystemInstructionText(character, userPersona)
        val userApiKey = apiKeyManager.getApiKey().trim()

        if (userApiKey.isNotEmpty()) {
            return streamViaDirectGeminiApi(
                apiKey = userApiKey,
                systemInstructionText = systemText,
                historyMessages = boundedHistory,
                promptText = promptText,
                temperatureValue = character.temperature,
                onChunk = onChunk
            )
        }

        val firebaseReady = try {
            FirebaseApp.getInstance()
            true
        } catch (_: IllegalStateException) {
            false
        }

        if (firebaseReady && apiKeyManager.isEmulatorAppCheckActive()) {
            return streamViaFirebaseAi(
                systemInstructionText = systemText,
                historyMessages = boundedHistory,
                promptText = promptText,
                temperatureValue = character.temperature,
                onChunk = onChunk
            )
        }

        throw MissingApiKeyException()
    }

    private suspend fun streamViaDirectGeminiApi(
        apiKey: String,
        systemInstructionText: String,
        historyMessages: List<ChatMessageEntity>,
        promptText: String,
        temperatureValue: Float,
        onChunk: (String) -> Unit
    ): String {
        val turns = buildNormalizedTurns(historyMessages, promptText)
        var lastError: Exception? = null

        for ((index, spec) in DIRECT_MODEL_FALLBACK_CHAIN.withIndex()) {
            currentCoroutineContext().ensureActive()
            var emittedAnyChunk = false
            try {
                return withTimeout(spec.timeoutMs) {
                    executeDirectSseRequest(
                        apiKey = apiKey,
                        spec = spec,
                        systemInstructionText = systemInstructionText,
                        turns = turns,
                        temperatureValue = temperatureValue,
                        onChunk = { partial ->
                            if (partial.isNotEmpty()) {
                                emittedAnyChunk = true
                            }
                            onChunk(partial)
                        }
                    )
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastError = e
                    Log.w(TAG, "Direct model ${spec.modelName} timed out", e)
                    if (emittedAnyChunk) throw e
                } else {
                    throw e
                }
            } catch (e: DirectApiHttpException) {
                lastError = e
                val lower = e.message.lowercase()
                if ((e.statusCode == 400 && ("api key" in lower || "api_key" in lower)) || e.statusCode == 401 || e.statusCode == 403) {
                    throw IllegalStateException("API kalit noto'g'ri yoki ruxsat etilmagan: ${e.message}")
                }
                val isRetryable = e.statusCode in listOf(400, 404, 429, 500, 503, 504) ||
                    TRANSIENT_SERVER_ERROR_PHRASES.any { it in lower }
                if (!isRetryable || emittedAnyChunk) {
                    throw e
                }
                Log.w(TAG, "Direct model ${spec.modelName} failed (${e.statusCode}: ${e.message}); trying fallback", e)
                if (index < DIRECT_MODEL_FALLBACK_CHAIN.lastIndex && e.statusCode in listOf(429, 500, 503, 504)) {
                    delay(500L + Random.nextLong(450L))
                }
            } catch (e: SocketTimeoutException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(TAG, "Direct model ${spec.modelName} socket timed out", e)
                if (emittedAnyChunk) throw e
            }
        }

        val finalMessage = (lastError?.message ?: "").lowercase()
        throw when {
            "429" in finalMessage || "quota" in finalMessage || "resource_exhausted" in finalMessage || "rate limit" in finalMessage ->
                IllegalStateException("API so'rov limiti vaqtincha to'ldi. Biroz kutib qayta urinib ko'ring.")
            "high demand" in finalMessage || "503" in finalMessage || "unavailable" in finalMessage || "overloaded" in finalMessage ->
                IllegalStateException("Google serverlari hozir vaqtincha band (yuqori yuklama). Bir necha soniyadan so'ng qayta urinib ko'ring.")
            lastError is TimeoutCancellationException || lastError is SocketTimeoutException ->
                IllegalStateException("Server javob berishi kechikdi. Qayta urinib ko'ring.")
            else ->
                lastError ?: IllegalStateException("AI javob bera olmadi. Qayta urinib ko'ring.")
        }
    }

    private suspend fun executeDirectSseRequest(
        apiKey: String,
        spec: DirectModelSpec,
        systemInstructionText: String,
        turns: List<Pair<String, String>>,
        temperatureValue: Float,
        onChunk: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val url = URL("$DIRECT_GEMINI_BASE_URL/${spec.modelName}:streamGenerateContent?alt=sse")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            doInput = true
            connectTimeout = 15_000
            readTimeout = spec.timeoutMs.toInt()
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion {
            runCatching { connection.disconnect() }
        }

        try {
            val effectiveTurns = if (!spec.supportsSystemInstruction && systemInstructionText.isNotBlank()) {
                val firstUserIdx = turns.indexOfFirst { it.first == "user" }
                if (firstUserIdx >= 0) {
                    turns.mapIndexed { idx, pair ->
                        if (idx == firstUserIdx) {
                            pair.first to "[SYSTEM INSTRUCTIONS]\n$systemInstructionText\n\n[USER MESSAGE]\n${pair.second}"
                        } else {
                            pair
                        }
                    }
                } else {
                    listOf("user" to "[SYSTEM INSTRUCTIONS]\n$systemInstructionText") + turns
                }
            } else {
                turns
            }

            val payload = JSONObject().apply {
                if (spec.supportsSystemInstruction && systemInstructionText.isNotBlank()) {
                    put(
                        "systemInstruction",
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", systemInstructionText))
                        )
                    )
                }
                val contentsArray = JSONArray()
                for ((role, text) in effectiveTurns) {
                    contentsArray.put(
                        JSONObject().apply {
                            put("role", role)
                            put("parts", JSONArray().put(JSONObject().put("text", text)))
                        }
                    )
                }
                put("contents", contentsArray)
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", temperatureValue.coerceIn(0.0f, 2.0f).toDouble())
                        put("maxOutputTokens", 4096)
                        if (spec.thinkingLevel != null) {
                            put(
                                "thinkingConfig",
                                JSONObject().put("thinkingLevel", spec.thinkingLevel)
                            )
                        }
                    }
                )
            }

            OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val status = connection.responseCode
            if (status !in 200..299) {
                val errorBody = connection.errorStream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
                val parsedMessage = extractGeminiErrorMessage(errorBody).ifBlank { "HTTP $status" }
                throw DirectApiHttpException(status, parsedMessage)
            }

            val accumulated = StringBuilder()
            val eventBuffer = StringBuilder()

            BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) {
                        if (eventBuffer.isNotEmpty()) {
                            val delta = extractDeltaText(eventBuffer.toString())
                            eventBuffer.clear()
                            if (delta.isNotEmpty()) {
                                accumulated.append(delta)
                                onChunk(accumulated.toString())
                            }
                        }
                    } else if (line.startsWith("data:")) {
                        val dataPart = line.removePrefix("data:").trimStart()
                        if (dataPart != "[DONE]") {
                            eventBuffer.append(dataPart)
                        }
                    }
                }
                if (eventBuffer.isNotEmpty()) {
                    val delta = extractDeltaText(eventBuffer.toString())
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
            }

            accumulated.toString()
        } finally {
            cancelHandle?.dispose()
            runCatching { connection.disconnect() }
        }
    }

    private fun extractDeltaText(jsonPayload: String): String {
        return try {
            val root = JSONObject(jsonPayload)
            val candidates = root.optJSONArray("candidates") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until candidates.length()) {
                val content = candidates.optJSONObject(i)?.optJSONObject("content") ?: continue
                val parts = content.optJSONArray("parts") ?: continue
                for (j in 0 until parts.length()) {
                    val part = parts.optJSONObject(j) ?: continue
                    if (part.optBoolean("thought", false)) continue
                    val text = part.optString("text", "")
                    if (text.isNotEmpty()) {
                        sb.append(text)
                    }
                }
            }
            sb.toString()
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractGeminiErrorMessage(rawError: String): String {
        return try {
            val json = JSONObject(rawError)
            json.optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            rawError.take(220)
        }
    }

    private fun createFirebaseModel(
        modelName: String,
        level: ThinkingLevel,
        temperatureValue: Float,
        instruction: Content
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = temperatureValue.coerceIn(0.0f, 2.0f)
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = instruction
        )
    }

    private fun isTransientFirebaseFailure(e: Exception): Boolean {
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

    private suspend fun streamViaFirebaseAi(
        systemInstructionText: String,
        historyMessages: List<ChatMessageEntity>,
        promptText: String,
        temperatureValue: Float,
        onChunk: (String) -> Unit
    ): String {
        val instruction = content { text(systemInstructionText) }
        val primaryModel by lazy {
            createFirebaseModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, temperatureValue, instruction)
        }
        val fallbackModel by lazy {
            createFirebaseModel("gemini-4-hydrogen", ThinkingLevel.LOW, temperatureValue, instruction)
        }
        val normalizedHistory = buildNormalizedHistory(historyMessages)

        val runAttempt: suspend (GenerativeModel) -> String = { model ->
            val chat = model.startChat(history = normalizedHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { runAttempt(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Firebase primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFirebaseFailure(e)) {
                throw e
            }
            Log.w(TAG, "Firebase primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { runAttempt(fallbackModel) }
    }
}
