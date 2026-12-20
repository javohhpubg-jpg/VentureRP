package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class VentureRepository(private val db: VentureDatabase) {
    private val characterDao = db.characterDao()
    private val personaDao = db.userPersonaDao()
    private val chatDao = db.chatDao()

    fun observeCharacters(): Flow<List<CharacterEntity>> = characterDao.observeAll()

    fun observeCharacter(id: Long): Flow<CharacterEntity?> = characterDao.observeById(id)

    suspend fun getCharacter(id: Long): CharacterEntity? = characterDao.getById(id)

    suspend fun saveCharacter(character: CharacterEntity): Long {
        val now = System.currentTimeMillis()
        return if (character.id == 0L) {
            characterDao.insert(character.copy(createdAt = now, updatedAt = now))
        } else {
            characterDao.update(character.copy(updatedAt = now))
            character.id
        }
    }

    suspend fun deleteCharacter(id: Long) = characterDao.deleteById(id)

    fun observeUserPersonas(): Flow<List<UserPersonaEntity>> = personaDao.observeAll()

    fun observeActivePersona(): Flow<UserPersonaEntity?> = personaDao.observeActive()

    suspend fun getActivePersona(): UserPersonaEntity? = personaDao.getActive()

    suspend fun savePersona(persona: UserPersonaEntity, setAsActive: Boolean = true): Long {
        return db.withTransaction {
            val now = System.currentTimeMillis()
            if (setAsActive) {
                personaDao.clearActiveFlags()
            }
            val id = if (persona.id == 0L) {
                personaDao.insert(persona.copy(isActive = setAsActive, updatedAt = now))
            } else {
                personaDao.update(persona.copy(isActive = setAsActive, updatedAt = now))
                persona.id
            }
            id
        }
    }

    suspend fun setActivePersona(id: Long) {
        db.withTransaction {
            personaDao.clearActiveFlags()
            personaDao.markActive(id)
        }
    }

    suspend fun deletePersona(id: Long) = personaDao.deleteById(id)

    fun observeChatsWithCharacters(): Flow<List<ChatSessionWithCharacter>> {
        return combine(
            chatDao.observeAllSessions(),
            characterDao.observeAll()
        ) { sessions, characters ->
            val charMap = characters.associateBy { it.id }
            sessions.mapNotNull { session ->
                charMap[session.characterId]?.let { character ->
                    ChatSessionWithCharacter(session, character)
                }
            }
        }
    }

    suspend fun getOrCreateSessionForCharacter(characterId: Long): Long {
        val existing = chatDao.getLatestSessionForCharacter(characterId)
        if (existing != null) return existing.id
        return createFreshSession(characterId)
    }

    suspend fun createFreshSession(characterId: Long): Long {
        val character = characterDao.getById(characterId)
            ?: throw IllegalStateException("Personaj topilmadi")
        val now = System.currentTimeMillis()
        val greeting = character.greeting.trim()
        return db.withTransaction {
            val sessionId = chatDao.insertSession(
                ChatSessionEntity(
                    characterId = characterId,
                    title = character.name,
                    lastMessagePreview = greeting.take(120),
                    updatedAt = now
                )
            )
            if (greeting.isNotEmpty()) {
                chatDao.insertMessage(
                    ChatMessageEntity(
                        sessionId = sessionId,
                        role = "model",
                        content = greeting,
                        createdAt = now
                    )
                )
            }
            sessionId
        }
    }

    suspend fun getSessionById(sessionId: Long): ChatSessionEntity? = chatDao.getSessionById(sessionId)

    suspend fun deleteSession(sessionId: Long) = chatDao.deleteSession(sessionId)

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(sessionId)

    suspend fun getMessagesOnce(sessionId: Long): List<ChatMessageEntity> =
        chatDao.getMessagesOnce(sessionId)

    suspend fun addMessage(sessionId: Long, role: String, content: String): Long {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val msgId = chatDao.insertMessage(
                ChatMessageEntity(
                    sessionId = sessionId,
                    role = role,
                    content = content,
                    createdAt = now
                )
            )
            chatDao.updateSessionSummary(
                sessionId = sessionId,
                preview = content.trim().take(120),
                updatedAt = now
            )
            msgId
        }
    }

    suspend fun updateMessageContent(sessionId: Long, messageId: Long, content: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            chatDao.updateMessageContent(messageId, content)
            chatDao.updateSessionSummary(
                sessionId = sessionId,
                preview = content.trim().take(120),
                updatedAt = now
            )
        }
    }

    suspend fun deleteMessage(messageId: Long) = chatDao.deleteMessageById(messageId)

    suspend fun resetSessionWithGreeting(sessionId: Long, greeting: String) {
        val now = System.currentTimeMillis()
        val trimmed = greeting.trim()
        db.withTransaction {
            chatDao.clearMessagesInSession(sessionId)
            if (trimmed.isNotEmpty()) {
                chatDao.insertMessage(
                    ChatMessageEntity(
                        sessionId = sessionId,
                        role = "model",
                        content = trimmed,
                        createdAt = now
                    )
                )
            }
            chatDao.updateSessionSummary(
                sessionId = sessionId,
                preview = trimmed.take(120),
                updatedAt = now
            )
        }
    }
}
