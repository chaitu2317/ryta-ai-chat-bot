package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.*
import com.example.data.repository.RytaRepository
import com.example.data.network.GoogleDriveSheetsService
import com.example.data.network.DriveFile
import com.example.data.network.SheetsSyncResult
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class RytaViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = RytaRepository(database.chatDao(), database.flashcardDao())

    // --- Google Auth States ---
    private val _userEmail = MutableStateFlow<String?>(null)
    val userEmail = _userEmail.asStateFlow()

    private val _userDisplayName = MutableStateFlow<String?>(null)
    val userDisplayName = _userDisplayName.asStateFlow()

    private val _userAccessToken = MutableStateFlow<String?>(null)
    val userAccessToken = _userAccessToken.asStateFlow()

    // --- Google Drive States ---
    private val _driveSearchQuery = MutableStateFlow("")
    val driveSearchQuery = _driveSearchQuery.asStateFlow()

    private val _driveFiles = MutableStateFlow<List<DriveFile>>(emptyList())
    val driveFiles = _driveFiles.asStateFlow()

    private val _isSearchingDrive = MutableStateFlow(false)
    val isSearchingDrive = _isSearchingDrive.asStateFlow()

    // --- Google Sheets States ---
    private val _isSyncingSheets = MutableStateFlow(false)
    val isSyncingSheets = _isSyncingSheets.asStateFlow()

    private val _sheetsSyncResult = MutableStateFlow<SheetsSyncResult?>(null)
    val sheetsSyncResult = _sheetsSyncResult.asStateFlow()

    // UI Configuration States
    private val _selectedBot = MutableStateFlow("Gemini") // Default chatbot
    val selectedBot = _selectedBot.asStateFlow()

    private val _selectedSessionId = MutableStateFlow<String?>(null)
    val selectedSessionId = _selectedSessionId.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating = _isGenerating.asStateFlow()

    private val _flashcardGenerationStatus = MutableStateFlow<String?>(null)
    val flashcardGenerationStatus = _flashcardGenerationStatus.asStateFlow()

    // Observable flows from Database
    val sessions: StateFlow<List<ChatSession>> = repository.allSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val flashcards: StateFlow<List<Flashcard>> = repository.allFlashcards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Messages for the currently active session
    val activeMessages: StateFlow<List<ChatMessage>> = _selectedSessionId
        .flatMapLatest { sessionId ->
            if (sessionId != null) {
                repository.getMessagesForSession(sessionId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectBot(botName: String) {
        _selectedBot.value = botName
        // If there's no active session or the active session is for a different bot, clear selection
        val currentSession = sessions.value.find { it.id == _selectedSessionId.value }
        if (currentSession != null && currentSession.botType != botName) {
            _selectedSessionId.value = null
        }
    }

    fun selectSession(sessionId: String?) {
        _selectedSessionId.value = sessionId
        if (sessionId != null) {
            val session = sessions.value.find { it.id == sessionId }
            if (session != null) {
                _selectedBot.value = session.botType
            }
        }
    }

    fun createNewSession(title: String, botType: String = _selectedBot.value) {
        viewModelScope.launch {
            val newSession = ChatSession(
                title = title,
                botType = botType
            )
            repository.createSession(newSession)
            _selectedSessionId.value = newSession.id
            _selectedBot.value = botType
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            if (_selectedSessionId.value == sessionId) {
                _selectedSessionId.value = null
            }
        }
    }

    fun sendMessage(text: String) {
        val currentSessionId = _selectedSessionId.value
        val bot = _selectedBot.value

        if (text.trim().isEmpty()) return

        viewModelScope.launch {
            _isGenerating.value = true
            
            // 1. If there's no active session, auto-create one with the message content as the title!
            val sessionId = if (currentSessionId == null) {
                val title = if (text.length > 25) text.substring(0, 22) + "..." else text
                val newSession = ChatSession(
                    title = title,
                    botType = bot
                )
                repository.createSession(newSession)
                _selectedSessionId.value = newSession.id
                newSession.id
            } else {
                currentSessionId
            }

            try {
                // Get chat history for context
                val history = activeMessages.value
                
                // Call API and store user & bot responses
                repository.askAssistant(bot, sessionId, history, text)
            } catch (e: Exception) {
                Log.e("RytaViewModel", "Error sending message", e)
            } finally {
                _isGenerating.value = false
            }
        }
    }

    // Flashcard Commands
    fun addFlashcard(question: String, answer: String) {
        viewModelScope.launch {
            repository.createFlashcard(
                Flashcard(question = question, answer = answer)
            )
        }
    }

    fun deleteFlashcard(id: Long) {
        viewModelScope.launch {
            repository.deleteFlashcard(id)
        }
    }

    // AI Student Study Assistant Tools
    fun triggerStudyExplainer(topic: String) {
        val prompt = "Please act as an elite educational expert and explain this concept/topic clearly step-by-step for a student: '$topic'. Break down complex parts, define key vocabulary, and give a memorable analogy!"
        sendMessage(prompt)
    }

    fun triggerStudyPlanner(topic: String, days: Int) {
        val prompt = "Create a detailed day-by-day revision schedule and study plan over $days days to prepare for an exam on the topic: '$topic'. Break down tasks for each day and suggest daily goals."
        sendMessage(prompt)
    }

    fun triggerGenerateAIFlashcards(topic: String) {
        viewModelScope.launch {
            _flashcardGenerationStatus.value = "Generating Study Flashcards..."
            _isGenerating.value = true
            try {
                // We ask the Gemini service to generate structured raw JSON flashcards
                val systemPrompt = "You are an educational assistant. You must generate exactly 5 high-yield study flashcards for the topic: '$topic'. You must return ONLY a raw JSON array matching this schema: [{\"question\":\"String here\",\"answer\":\"String here\"}]. Do NOT wrap the JSON in ```json markdown codeblocks, do NOT include any introductory or concluding text, write purely the raw JSON."
                
                val (response, _) = com.example.data.network.GeminiService.generateResponse(
                    botType = "Gemini",
                    chatHistory = emptyList(),
                    userPrompt = systemPrompt
                )

                // Parse response
                val cleanJson = response.trim()
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()

                val jsonArray = JSONArray(cleanJson)
                var count = 0
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val q = obj.getString("question")
                    val a = obj.getString("answer")
                    if (q.isNotEmpty() && a.isNotEmpty()) {
                        repository.createFlashcard(Flashcard(question = q, answer = a))
                        count++
                    }
                }
                _flashcardGenerationStatus.value = "Successfully generated $count study flashcards for '$topic'!"
            } catch (e: Exception) {
                Log.e("RytaViewModel", "Error generating flashcards", e)
                _flashcardGenerationStatus.value = "Failed to generate flashcards. Please verify your query and API Key."
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun clearFlashcardStatus() {
        _flashcardGenerationStatus.value = null
    }

    // --- Google Workspace Methods ---
    fun loginWithGoogle(email: String, name: String, token: String) {
        _userEmail.value = email
        _userDisplayName.value = name
        _userAccessToken.value = token
        // Fetch files automatically on successful sign-in
        searchDrive()
    }

    fun logoutFromGoogle() {
        _userEmail.value = null
        _userDisplayName.value = null
        _userAccessToken.value = null
        _driveFiles.value = emptyList()
        _sheetsSyncResult.value = null
    }

    fun updateDriveSearchQuery(query: String) {
        _driveSearchQuery.value = query
        searchDrive()
    }

    fun searchDrive() {
        viewModelScope.launch {
            _isSearchingDrive.value = true
            try {
                val files = GoogleDriveSheetsService.searchDriveFiles(
                    accessToken = _userAccessToken.value,
                    query = _driveSearchQuery.value
                )
                _driveFiles.value = files
            } catch (e: Exception) {
                Log.e("RytaViewModel", "Drive search failed", e)
            } finally {
                _isSearchingDrive.value = false
            }
        }
    }

    fun syncDataToGoogleSheets() {
        viewModelScope.launch {
            _isSyncingSheets.value = true
            _sheetsSyncResult.value = null
            try {
                // Collect active data to sync
                val activeSessionsList = sessions.value
                val activeFlashcardsList = flashcards.value

                val result = GoogleDriveSheetsService.syncToGoogleSheets(
                    accessToken = _userAccessToken.value,
                    sessions = activeSessionsList,
                    flashcards = activeFlashcardsList
                )
                _sheetsSyncResult.value = result
            } catch (e: Exception) {
                Log.e("RytaViewModel", "Sheets sync failed", e)
                _sheetsSyncResult.value = SheetsSyncResult(
                    success = false,
                    message = "Sync error: ${e.localizedMessage ?: "Unknown error"}"
                )
            } finally {
                _isSyncingSheets.value = false
            }
        }
    }

    fun clearSheetsSyncResult() {
        _sheetsSyncResult.value = null
    }
}
