package com.example.data.repository

import com.example.data.database.*
import com.example.data.network.GeminiService
import kotlinx.coroutines.flow.Flow

class RytaRepository(
    private val chatDao: ChatDao,
    private val flashcardDao: FlashcardDao
) {
    // Sessions
    val allSessions: Flow<List<ChatSession>> = chatDao.getAllSessions()

    fun getSessionsByBot(botType: String): Flow<List<ChatSession>> {
        return chatDao.getSessionsByBot(botType)
    }

    suspend fun createSession(session: ChatSession) {
        chatDao.insertSession(session)
    }

    suspend fun deleteSession(sessionId: String) {
        chatDao.deleteMessagesForSession(sessionId)
        chatDao.deleteSessionById(sessionId)
    }

    // Messages
    fun getMessagesForSession(sessionId: String): Flow<List<ChatMessage>> {
        return chatDao.getMessagesForSession(sessionId)
    }

    suspend fun insertMessage(message: ChatMessage) {
        chatDao.insertMessage(message)
    }

    // Flashcards
    val allFlashcards: Flow<List<Flashcard>> = flashcardDao.getAllFlashcards()

    suspend fun createFlashcard(flashcard: Flashcard) {
        flashcardDao.insertFlashcard(flashcard)
    }

    suspend fun deleteFlashcard(id: Long) {
        flashcardDao.deleteFlashcardById(id)
    }

    // Network Assistant Call
    suspend fun askAssistant(
        botType: String,
        sessionId: String,
        history: List<ChatMessage>,
        userPrompt: String
    ): ChatMessage {
        // First insert user message to DB
        val userMsg = ChatMessage(
            sessionId = sessionId,
            sender = "user",
            content = userPrompt
        )
        insertMessage(userMsg)

        // Make network call
        val (botResponse, thought) = GeminiService.generateResponse(botType, history, userPrompt)

        // Create bot message
        val botMsg = ChatMessage(
            sessionId = sessionId,
            sender = "bot",
            content = botResponse,
            thoughtProcess = thought
        )

        // Save bot message to DB
        insertMessage(botMsg)

        return botMsg
    }
}
