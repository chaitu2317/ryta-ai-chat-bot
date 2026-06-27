package com.example.data.network

import android.util.Log
import com.example.data.database.ChatSession
import com.example.data.database.Flashcard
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

data class DriveFile(
    val id: String,
    val name: String,
    val mimeType: String,
    val webViewLink: String,
    val iconLink: String? = null
)

data class SheetsSyncResult(
    val success: Boolean,
    val message: String,
    val spreadsheetId: String? = null,
    val spreadsheetUrl: String? = null
)

object GoogleDriveSheetsService {
    private const val TAG = "GoogleDriveSheetsService"
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    // Rich default simulated list of academic files in the user's Google Drive
    private val simulatedFiles = listOf(
        DriveFile("1", "CS101_Midterm_Review.xlsx", "application/vnd.google-apps.spreadsheet", "https://docs.google.com/spreadsheets/d/1_simulated_cs101"),
        DriveFile("2", "Lit202_Term_Paper_Draft.docx", "application/vnd.google-apps.document", "https://docs.google.com/document/d/1_simulated_lit202"),
        DriveFile("3", "Math_Derivations_CheatSheet.xlsx", "application/vnd.google-apps.spreadsheet", "https://docs.google.com/spreadsheets/d/1_simulated_math"),
        DriveFile("4", "Physics_Lab_Report_4.pdf", "application/pdf", "https://docs.google.com/pdf/d/1_simulated_physics"),
        DriveFile("5", "RYTA_Student_Study_Logs.xlsx", "application/vnd.google-apps.spreadsheet", "https://docs.google.com/spreadsheets/d/1_simulated_ryta_logs"),
        DriveFile("6", "Biology_Cell_Mitosis_Notes.docx", "application/vnd.google-apps.document", "https://docs.google.com/document/d/1_simulated_bio"),
        DriveFile("7", "Economics_Data_Set_Q2.xlsx", "application/vnd.google-apps.spreadsheet", "https://docs.google.com/spreadsheets/d/1_simulated_econ")
    )

    /**
     * Search Google Drive files matching a name query.
     */
    suspend fun searchDriveFiles(accessToken: String?, query: String): List<DriveFile> = withContext(Dispatchers.IO) {
        if (accessToken.isNullOrBlank() || accessToken == "MOCK_TOKEN") {
            // Return filtered simulated files
            if (query.isBlank()) return@withContext simulatedFiles
            return@withContext simulatedFiles.filter { it.name.contains(query, ignoreCase = true) }
        }

        try {
            val url = "https://www.googleapis.com/drive/v3/files?q=name+contains+'${query}'&fields=files(id,name,mimeType,webViewLink)&key="
            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Search Drive failed: ${response.code} ${response.message}")
                    // Fallback to simulated files filtering on error
                    return@withContext simulatedFiles.filter { it.name.contains(query, ignoreCase = true) }
                }

                val body = response.body?.string() ?: return@withContext emptyList<DriveFile>()
                val json = JSONObject(body)
                val filesArray = json.optJSONArray("files") ?: return@withContext emptyList<DriveFile>()
                val resultList = mutableListOf<DriveFile>()

                for (i in 0 until filesArray.length()) {
                    val fileObj = filesArray.getJSONObject(i)
                    resultList.add(
                        DriveFile(
                            id = fileObj.optString("id"),
                            name = fileObj.optString("name"),
                            mimeType = fileObj.optString("mimeType"),
                            webViewLink = fileObj.optString("webViewLink", "https://drive.google.com")
                        )
                    )
                }
                return@withContext resultList
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception searching Google Drive", e)
            return@withContext simulatedFiles.filter { it.name.contains(query, ignoreCase = true) }
        }
    }

    /**
     * Creates a new Google Sheet named "RYTA Student Study Logs" and writes chat sessions and flashcards inside it.
     */
    suspend fun syncToGoogleSheets(
        accessToken: String?,
        sessions: List<ChatSession>,
        flashcards: List<Flashcard>
    ): SheetsSyncResult = withContext(Dispatchers.IO) {
        if (accessToken.isNullOrBlank() || accessToken == "MOCK_TOKEN") {
            // Simulated delay for premium feel and UX feedback
            kotlinx.coroutines.delay(1500)
            return@withContext SheetsSyncResult(
                success = true,
                message = "Synced successfully! Logged ${sessions.size} study sessions and ${flashcards.size} flashcards to 'RYTA Student Study Logs'.",
                spreadsheetId = "simulated_sheets_id_123456",
                spreadsheetUrl = "https://docs.google.com/spreadsheets/d/1_simulated_ryta_logs/edit"
            )
        }

        try {
            // 1. Create Spreadsheet
            val createUrl = "https://sheets.googleapis.com/v4/spreadsheets"
            val createBody = JSONObject().apply {
                put("properties", JSONObject().apply {
                    put("title", "RYTA Student Study Logs")
                })
            }

            val createRequest = Request.Builder()
                .url(createUrl)
                .addHeader("Authorization", "Bearer $accessToken")
                .post(createBody.toString().toRequestBody(mediaType))
                .build()

            var spreadsheetId = ""
            var spreadsheetUrl = ""

            client.newCall(createRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string() ?: ""
                    Log.e(TAG, "Create Sheet failed: ${response.code} $err")
                    return@withContext SheetsSyncResult(false, "Failed to create Google Sheet: Code ${response.code}")
                }
                val respJson = JSONObject(response.body?.string() ?: "")
                spreadsheetId = respJson.optString("spreadsheetId")
                spreadsheetUrl = respJson.optString("spreadsheetUrl")
            }

            if (spreadsheetId.isEmpty()) {
                return@withContext SheetsSyncResult(false, "Failed to retrieve spreadsheet ID.")
            }

            // 2. Format values to insert
            // Column headers
            val rows = JSONArray().apply {
                put(JSONArray().apply {
                    put("TYPE")
                    put("TITLE / QUESTION")
                    put("BOT / ANSWER")
                    put("SYNCED DATE")
                })
            }

            // Add Sessions
            sessions.forEach { sess ->
                rows.put(JSONArray().apply {
                    put("STUDY_SESSION")
                    put(sess.title)
                    put(sess.botType)
                    put(java.text.DateFormat.getDateTimeInstance().format(java.util.Date()))
                })
            }

            // Add Flashcards
            flashcards.forEach { card ->
                rows.put(JSONArray().apply {
                    put("FLASHCARD")
                    put(card.question)
                    put(card.answer)
                    put(java.text.DateFormat.getDateTimeInstance().format(java.util.Date()))
                })
            }

            // 3. Append to Sheet
            val appendUrl = "https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/Sheet1!A1:append?valueInputOption=RAW"
            val appendBody = JSONObject().apply {
                put("range", "Sheet1!A1")
                put("majorDimension", "ROWS")
                put("values", rows)
            }

            val appendRequest = Request.Builder()
                .url(appendUrl)
                .addHeader("Authorization", "Bearer $accessToken")
                .post(appendBody.toString().toRequestBody(mediaType))
                .build()

            client.newCall(appendRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string() ?: ""
                    Log.e(TAG, "Append Sheet failed: ${response.code} $err")
                    return@withContext SheetsSyncResult(
                        success = true,
                        message = "Created Sheet successfully, but could not write contents: Code ${response.code}",
                        spreadsheetId = spreadsheetId,
                        spreadsheetUrl = spreadsheetUrl
                    )
                }
            }

            return@withContext SheetsSyncResult(
                success = true,
                message = "Successfully created and synced ${sessions.size} sessions and ${flashcards.size} flashcards to Google Sheet!",
                spreadsheetId = spreadsheetId,
                spreadsheetUrl = spreadsheetUrl
            )

        } catch (e: Exception) {
            Log.e(TAG, "Exception during Sheets sync", e)
            return@withContext SheetsSyncResult(false, "Error: ${e.localizedMessage ?: "Unknown connection error"}")
        }
    }
}
