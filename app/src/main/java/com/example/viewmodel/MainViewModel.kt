package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CharacterEntity
import com.example.data.ChatSessionWithCharacter
import com.example.data.UserPersonaEntity
import com.example.data.VentureRepository
import com.example.util.ImageStorageHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val repository: VentureRepository) : ViewModel() {

    val characters: StateFlow<List<CharacterEntity>> = repository.observeCharacters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatSessions: StateFlow<List<ChatSessionWithCharacter>> = repository.observeChatsWithCharacters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val personas: StateFlow<List<UserPersonaEntity>> = repository.observeUserPersonas()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activePersona: StateFlow<UserPersonaEntity?> = repository.observeActivePersona()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilterTag = MutableStateFlow<String?>(null)
    val selectedFilterTag: StateFlow<String?> = _selectedFilterTag.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleFilterTag(tag: String?) {
        _selectedFilterTag.value = if (_selectedFilterTag.value == tag) null else tag
    }

    suspend fun getCharacter(id: Long): CharacterEntity? = repository.getCharacter(id)

    suspend fun persistPickedImage(context: Context, uri: Uri): String {
        return ImageStorageHelper.persistPickedImage(context, uri)
    }

    fun saveCharacter(
        character: CharacterEntity,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val savedId = repository.saveCharacter(character)
            onSaved(savedId)
        }
    }

    fun deleteCharacter(id: Long) {
        viewModelScope.launch {
            repository.deleteCharacter(id)
        }
    }

    fun openOrCreateChatForCharacter(characterId: Long, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            val sessionId = repository.getOrCreateSessionForCharacter(characterId)
            onReady(sessionId)
        }
    }

    fun createNewChatForCharacter(characterId: Long, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            val sessionId = repository.createFreshSession(characterId)
            onReady(sessionId)
        }
    }

    fun deleteChatSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }

    fun savePersona(
        persona: UserPersonaEntity,
        setAsActive: Boolean = true,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.savePersona(persona, setAsActive)
                onSaved()
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun setActivePersona(personaId: Long) {
        viewModelScope.launch {
            repository.setActivePersona(personaId)
        }
    }

    fun deletePersona(personaId: Long) {
        viewModelScope.launch {
            repository.deletePersona(personaId)
        }
    }
}

class MainViewModelFactory(private val repository: VentureRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
