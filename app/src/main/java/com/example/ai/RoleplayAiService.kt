package com.example.ai

import android.util.Log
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
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "RoleplayAiService"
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

class RoleplayAiService {

    private fun buildSystemInstruction(
        character: CharacterEntity,
        userPersona: UserPersonaEntity?
    ): Content {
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

        return content {
            text(sb.toString().trim())
        }
    }

    private fun createModel(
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
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Converts local messages into alternating Gemini Content turns suitable for startChat(history).
     * Guarantees history starts with a "user" turn and merges consecutive same-role messages.
     */
    fun buildNormalizedHistory(messages: List<ChatMessageEntity>): List<Content> {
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
        val isFirebaseInitialized = try {
            FirebaseApp.getInstance()
            true
        } catch (_: IllegalStateException) {
            false
        }
        if (!isFirebaseInitialized) {
            throw IllegalStateException(
                "Firebase sozlanmagan: bu APK ichida google-services.json yo'q. GitHub Secrets bo'limiga GOOGLE_SERVICES_JSON qo'shing yoki APK'ni AI Studio'dan yarating."
            )
        }

        val boundedHistory = if (historyMessages.size > 40) {
            historyMessages.takeLast(40)
        } else {
            historyMessages
        }

        val instruction = buildSystemInstruction(character, userPersona)
        val primaryModel by lazy {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, character.temperature, instruction)
        }
        val fallbackModel by lazy {
            createModel("gemini-4-hydrogen", ThinkingLevel.LOW, character.temperature, instruction)
        }

        val normalizedHistory = buildNormalizedHistory(boundedHistory)

        return runWithFallback(primaryModel, fallbackModel) { model ->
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
    }
}
