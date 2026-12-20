package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object RoleplayTags {
    val ALL = listOf(
        "Male",
        "Female",
        "Romantic",
        "Affectionate",
        "Caring",
        "Supporter",
        "Dominant",
        "Realistic",
        "AI Assistant",
        "Introvert",
        "Ambivert",
        "Extrovert"
    )

    val USER_PERSONA_TAGS = listOf(
        "Male",
        "Female",
        "Romantic",
        "Affectionate",
        "Caring",
        "Supporter",
        "Dominant",
        "Introvert",
        "Ambivert",
        "Extrovert"
    )
}

object SpeechPresets {
    val STYLES = listOf(
        "Tabiiy va samimiy",
        "Poetik va hissiyotli",
        "Qisqa va lo'nda",
        "Chuqur va falsafiy",
        "Rasmiy va vazmin",
        "Erkin va hazilkash"
    )

    val TONES = listOf(
        "Issiq va mehribon",
        "Sokin va g'amxo'r",
        "Ehtirosli",
        "Sirli va vazmin",
        "Qat'iy va ishonchli",
        "Quvnoq va yengil"
    )
}

object WordLimits {
    const val BIO = 50
    const val GREETING = 300
    const val PERSONALITY = 5000
    const val SCENARIO = 3000
    const val EXAMPLE_DIALOGUES = 3000
    const val SYSTEM_PROMPT = 5000
    const val USER_PERSONA_PERSONALITY = 3000

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(Regex("\\s+")).size
    }

    fun truncateToWordLimit(text: String, maxWords: Int): String {
        val words = text.trim().split(Regex("\\s+"))
        if (words.size <= maxWords) return text
        return words.take(maxWords).joinToString(" ")
    }
}

@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val photoUri: String = "",
    val name: String,
    val bio: String = "",
    val greeting: String = "",
    val personality: String = "",
    val scenario: String = "",
    val exampleDialogues: String = "",
    val systemPrompt: String = "",
    val tagsCsv: String = "",
    val speechStyle: String = SpeechPresets.STYLES.first(),
    val tone: String = SpeechPresets.TONES.first(),
    val temperature: Float = 0.85f,
    val fastMode: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val tags: List<String>
        get() = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(tableName = "user_personas")
data class UserPersonaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val photoUri: String = "",
    val name: String = "Foydalanuvchi",
    val personality: String = "",
    val tagsCsv: String = "",
    val isActive: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val tags: List<String>
        get() = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(
    tableName = "chat_sessions",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["characterId"])]
)
data class ChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val characterId: Long,
    val title: String,
    val lastMessagePreview: String = "",
    val updatedAt: Long = System.currentTimeMillis()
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
    indices = [Index(value = ["sessionId"])]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val role: String, // "user" or "model"
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class ChatSessionWithCharacter(
    val session: ChatSessionEntity,
    val character: CharacterEntity
)
