package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeneratedButtonResult
import com.example.ai.GeminiActionBuilder
import com.example.data.ActionButtonEntity
import com.example.data.ActionButtonRepository
import com.example.data.PhoneAction
import com.example.data.db.ActionCraftDatabase
import com.example.executor.ExecutionStatus
import com.example.executor.PhoneAbilityExecutor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = ActionCraftDatabase.getDatabase(application)
    val repository = ActionButtonRepository(db.actionButtonDao())
    val executor = PhoneAbilityExecutor(application)

    val executionStatus: StateFlow<ExecutionStatus> = executor.executionStatus

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    val buttonsList: StateFlow<List<ActionButtonEntity>> = combine(
        repository.allButtons,
        _selectedCategory,
        _searchQuery
    ) { buttons, category, query ->
        buttons.filter { btn ->
            val matchesCategory = if (category == "All") true else btn.category.equals(category, ignoreCase = true)
            val matchesSearch = query.isBlank() ||
                    btn.title.contains(query, ignoreCase = true) ||
                    btn.description.contains(query, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _aiPromptInput = MutableStateFlow("")
    val aiPromptInput: StateFlow<String> = _aiPromptInput

    private val _isGeneratingAi = MutableStateFlow(false)
    val isGeneratingAi: StateFlow<Boolean> = _isGeneratingAi

    private val _aiResult = MutableStateFlow<GeneratedButtonResult?>(null)
    val aiResult: StateFlow<GeneratedButtonResult?> = _aiResult

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val _executionLogs = MutableStateFlow<List<String>>(emptyList())
    val executionLogs: StateFlow<List<String>> = _executionLogs

    init {
        viewModelScope.launch {
            repository.prepopulateDefaultButtonsIfEmpty()
        }
    }

    fun setPromptInput(text: String) {
        _aiPromptInput.value = text
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearAiResult() {
        _aiResult.value = null
    }

    fun dismissError() {
        _errorMessage.value = null
    }

    fun generateButtonWithGemini() {
        val prompt = _aiPromptInput.value.trim()
        if (prompt.isBlank()) {
            _errorMessage.value = "Please enter a description of what you want your button to do."
            return
        }

        viewModelScope.launch {
            _isGeneratingAi.value = true
            _errorMessage.value = null
            try {
                val result = GeminiActionBuilder.generateButtonFromPrompt(prompt)
                _aiResult.value = result
                addLog("AI Studio generated new button: '${result.title}'")
            } catch (e: Exception) {
                _errorMessage.value = "Failed to generate button: ${e.localizedMessage}"
            } finally {
                _isGeneratingAi.value = false
            }
        }
    }

    fun saveGeneratedButton() {
        val result = _aiResult.value ?: return
        viewModelScope.launch {
            val entity = ActionButtonEntity(
                title = result.title,
                description = result.description,
                iconName = result.iconName,
                colorHex = result.colorHex,
                category = result.category,
                actionsJson = repository.serializeActions(result.actions)
            )
            repository.saveButton(entity)
            addLog("Saved button to studio: '${result.title}'")
            _aiResult.value = null
            _aiPromptInput.value = ""
        }
    }

    fun executeButton(button: ActionButtonEntity) {
        viewModelScope.launch {
            repository.incrementUsage(button.id)
            val actions = repository.deserializeActions(button.actionsJson)
            addLog("Triggered action: '${button.title}' (${actions.size} steps)")
            executor.executeSequence(button.title, actions)
        }
    }

    fun executeActionsDirectly(title: String, actions: List<PhoneAction>) {
        viewModelScope.launch {
            addLog("Testing preview action: '$title'")
            executor.executeSequence(title, actions)
        }
    }

    fun toggleFavorite(id: Int) {
        viewModelScope.launch {
            repository.toggleFavorite(id)
        }
    }

    fun deleteButton(id: Int) {
        viewModelScope.launch {
            repository.deleteButton(id)
            addLog("Deleted button ID #$id")
        }
    }

    fun dismissTorchOverlay() {
        executor.dismissScreenTorch()
    }

    private fun addLog(message: String) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        _executionLogs.value = listOf("[$timestamp] $message") + _executionLogs.value
    }

    override fun onCleared() {
        super.onCleared()
        executor.release()
    }
}
