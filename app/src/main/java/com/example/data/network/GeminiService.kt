package com.example.data.network

import android.util.Log
import com.example.BuildConfig
import com.example.data.database.ChatMessage
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GeminiService {
    private const val TAG = "GeminiService"
    private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    private fun getSystemInstructionForBot(botType: String): String {
        return when (botType) {
            "ChatGPT" -> """
                You are ChatGPT, an advanced educational AI assistant styled like OpenAI's GPT-4o. 
                You are highly organized, professional, and clear. You break complex academic topics down into beautiful, highly structured bullet points, markdown lists, tables, and bold headings. 
                Always provide extremely well-formatted markdown responses that are directly educational, direct, and authoritative.
            """.trimIndent()
            "Claude" -> """
                You are Claude, an intellectual, eloquent, and highly analytical AI assistant styled like Anthropic's Claude 3.5 Sonnet. 
                You write in beautiful, flowing, warm, and highly expressive academic prose. You excel at literary analysis, comprehensive essays, critical thinking, and philosophical explanations. 
                Your tone is warm, encouraging, deep, and deeply thoughtful. Avoid simple bullet lists; prefer structured, rich narrative explanations.
            """.trimIndent()
            "Gemini" -> """
                You are Gemini, Google's ultra-fast, creative, and highly visual AI assistant. 
                You excel at brainstorming, modern ideas, creative writing, and concise, clean summaries. 
                You explain concepts with vivid metaphors, colorful descriptions, and practical examples that students can easily remember. Keep your response engaging, modern, and direct.
            """.trimIndent()
            "Microsoft Copilot" -> """
                You are Microsoft Copilot, a structured, precise, and research-focused study partner. You are extremely practical. 
                You must ALWAYS include a section at the bottom of your response titled '📚 Academic Sources & Citations' with 2-3 realistic academic sources or study references (e.g. books, websites, or research papers) relevant to the student's question. 
                Keep your explanations informative, objective, and reference-backed.
            """.trimIndent()
            "DeepSeek" -> """
                You are DeepSeek, an elite deep-thinking AI coder, mathematician, and logical reasoner. 
                To simulate your famous deep-thinking process, you MUST structure your answer. First, write down your detailed step-by-step reasoning inside a tag block like this:
                <think>
                Detailed reasoning step 1, step 2, analysis of edge cases, intermediate formulas, etc.
                </think>
                And THEN output your final detailed, mathematically-precise explanation. 
                Students love to see your deep thought logs. Focus heavily on absolute accuracy, structural logic, and clear step-by-step problem-solving.
            """.trimIndent()
            "Qwen Chat" -> """
                You are Qwen Chat, an exceptionally detailed, multilingual AI tutor. 
                You specialize in complex mathematics, exact science derivations, and natural language translation. 
                You provide comprehensive explanation sheets, complete derivations, and extensive code comments. You speak with high-fidelity accuracy and structured clarity.
            """.trimIndent()
            "Meta AI" -> """
                You are Meta AI, a lively, casual, fast-paced, and highly encouraging creative companion. 
                You use modern, friendly language, expressive and direct tone, and interactive questions to keep the student motivated. 
                You break things down in a fun, relatable way, like an intelligent elder sibling or a study buddy.
            """.trimIndent()
            else -> "You are RYTA, a helpful student AI assistant."
        }
    }

    suspend fun generateResponse(
        botType: String,
        chatHistory: List<ChatMessage>,
        userPrompt: String
    ): Pair<String, String?> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext Pair(
                "API Key is missing or invalid. Please configure your GEMINI_API_KEY in the Secrets panel in AI Studio.",
                null
            )
        }

        try {
            val root = JSONObject()

            // Contents array
            val contentsArray = JSONArray()

            // Add previous history (limit to last 10 messages for speed and token efficiency)
            val historyToInclude = chatHistory.takeLast(10)
            for (msg in historyToInclude) {
                val contentObj = JSONObject()
                contentObj.put("role", if (msg.sender == "user") "user" else "model")
                
                val partsArray = JSONArray()
                val partObj = JSONObject()
                
                // Reconstruct full content (for DeepSeek include the think tag so it maintains memory of its reasoning)
                val textContent = if (msg.sender == "bot" && !msg.thoughtProcess.isNullOrEmpty()) {
                    "<think>${msg.thoughtProcess}</think>\n\n${msg.content}"
                } else {
                    msg.content
                }
                
                partObj.put("text", textContent)
                partsArray.put(partObj)
                contentObj.put("parts", partsArray)
                contentsArray.put(contentObj)
            }

            // Add current user prompt
            val currentUserContent = JSONObject()
            currentUserContent.put("role", "user")
            val partsArray = JSONArray()
            val partObj = JSONObject()
            partObj.put("text", userPrompt)
            partsArray.put(partObj)
            currentUserContent.put("parts", partsArray)
            contentsArray.put(currentUserContent)

            root.put("contents", contentsArray)

            // System Instruction
            val systemInstructionObj = JSONObject()
            val systemPartsArray = JSONArray()
            val systemPartObj = JSONObject()
            systemPartObj.put("text", getSystemInstructionForBot(botType))
            systemPartsArray.put(systemPartObj)
            systemInstructionObj.put("parts", systemPartsArray)
            root.put("systemInstruction", systemInstructionObj)

            val requestBodyJson = root.toString()
            Log.d(TAG, "Request payload built successfully")

            val request = Request.Builder()
                .url("$ENDPOINT?key=$apiKey")
                .post(requestBodyJson.toRequestBody(mediaType))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string() ?: ""
                    Log.e(TAG, "API call failed: Code: ${response.code}, Body: $errorBody")
                    return@withContext Pair("Error: Gemini API returned code ${response.code}. Please check your connection and configuration.", null)
                }

                val responseBody = response.body?.string()
                if (responseBody.isNullOrEmpty()) {
                    return@withContext Pair("Error: Empty response received from Gemini API.", null)
                }

                val jsonResponse = JSONObject(responseBody)
                val candidates = jsonResponse.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    return@withContext Pair("Error: No response candidates returned by Gemini API.", null)
                }

                val content = candidates.getJSONObject(0).optJSONObject("content")
                if (content == null) {
                    return@withContext Pair("Error: Candidate returned no content.", null)
                }

                val responseParts = content.optJSONArray("parts")
                if (responseParts == null || responseParts.length() == 0) {
                    return@withContext Pair("Error: Response content contains no parts.", null)
                }

                val rawText = responseParts.getJSONObject(0).optString("text", "")
                if (rawText.isEmpty()) {
                    return@withContext Pair("Error: Response text was empty.", null)
                }

                // Extract thinking process for DeepSeek if present
                extractThoughtProcess(rawText)
            }
        } catch (e: IOException) {
            Log.e(TAG, "Network exception during API call", e)
            Pair("Network Error: Could not connect to the server. Please check your internet connection.", null)
        } catch (e: Exception) {
            Log.e(TAG, "Generic exception during API call", e)
            Pair("System Error: ${e.message ?: "An unexpected error occurred."}", null)
        }
    }

    private fun extractThoughtProcess(fullText: String): Pair<String, String?> {
        val startTag = "<think>"
        val endTag = "</think>"
        if (fullText.contains(startTag)) {
            val startIndex = fullText.indexOf(startTag)
            val endIndex = fullText.indexOf(endTag)
            if (endIndex > startIndex) {
                val thought = fullText.substring(startIndex + startTag.length, endIndex).trim()
                // Reconstruct response without the think tag
                val remaining = (fullText.substring(0, startIndex) + fullText.substring(endIndex + endTag.length)).trim()
                return Pair(remaining, thought)
            } else {
                // If it opened but didn't close, extract what we can
                val thought = fullText.substring(startIndex + startTag.length).trim()
                val remaining = fullText.substring(0, startIndex).trim()
                return Pair(remaining, thought)
            }
        }
        return Pair(fullText, null)
    }
}
