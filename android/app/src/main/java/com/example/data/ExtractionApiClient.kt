package com.example.data

import com.example.BuildConfig
import com.example.core.ByokSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class NoCaptionsException(message: String) : Exception(message)
class QuotaLimitException(message: String) : Exception(message)

data class ApiStartResult(
    val jobId: String,
    val videoTitle: String,
    val detectedLang: String,
    val totalChunks: Int,
    val aiMode: String,
    val quotaRemaining: Int,
)

data class ApiChunkResult(
    val done: Boolean,
    val chunkIndex: Int,
    val completedChunks: Int,
    val totalChunks: Int,
    val questionsInChunk: Int,
    val quotaRemaining: Int,
)

data class ApiDoubtResult(
    val hint: String,
    val explanation: String,
    val keyFormulaOrFact: String,
    val aiMode: String,
)

data class WeakSubjectInsight(
    val subject: String,
    val avgAccuracy: Double,
    val attempts: Int,
    val totalWrongs: Int,
)

/**
 * Connects MahaGyani Android client to the Vercel TypeScript Extraction & AI API.
 * Passes Firebase ID Token on every call + optional BYOK headers (never stored server-side).
 */
class ExtractionApiClient(
    private val baseUrl: String = BuildConfig.API_BASE_URL.trimEnd('/'),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .writeTimeout(65, TimeUnit.SECONDS)
        .build(),
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun Request.Builder.withAuth(idToken: String, byok: ByokSettings?): Request.Builder {
        addHeader("Authorization", "Bearer $idToken")
        if (byok != null && byok.isByokActive) {
            addHeader("X-BYOK-Provider", byok.activeProvider)
            addHeader("X-BYOK-Key", byok.activeByokKey())
        }
        return this
    }

    private fun parseOrThrow(code: Int, rawBody: String): JSONObject {
        val json = runCatching { JSONObject(rawBody) }.getOrNull() ?: JSONObject()
        val apiCode = json.optString("code")
        val msg = json.optString("error").ifBlank { "Server error ($code)" }
        if (code == 422 && apiCode == "NO_CAPTIONS") throw NoCaptionsException(msg)
        if (code == 429 || apiCode == "QUOTA_EXCEEDED") throw QuotaLimitException(msg)
        if (code !in 200..299) throw IllegalStateException(msg)
        return json
    }

    suspend fun startExtraction(
        idToken: String,
        youtubeUrls: List<String>,
        sourceText: String,
        title: String,
        board: String,
        classLevel: String,
        subject: String,
        medium: String,
        examPattern: String,
        byok: ByokSettings,
    ): ApiStartResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("youtubeUrls", JSONArray(youtubeUrls))
            put("sourceText", sourceText)
            put("title", title)
            put("board", board)
            put("classLevel", classLevel)
            put("subject", subject)
            put("medium", medium)
            put("examPattern", examPattern)
        }
        val req = Request.Builder()
            .url("$baseUrl/api/extract/start")
            .withAuth(idToken, byok)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val json = parseOrThrow(resp.code, resp.body?.string().orEmpty())
            ApiStartResult(
                jobId = json.getString("jobId"),
                videoTitle = json.optString("videoTitle", title),
                detectedLang = json.optString("detectedLang", medium),
                totalChunks = json.optInt("totalChunks", 1),
                aiMode = json.optString("aiMode", "server"),
                quotaRemaining = json.optInt("quotaRemaining", -1),
            )
        }
    }

    suspend fun processNextChunk(
        idToken: String,
        jobId: String,
        byok: ByokSettings,
    ): ApiChunkResult = withContext(Dispatchers.IO) {
        val body = JSONObject().put("jobId", jobId)
        val req = Request.Builder()
            .url("$baseUrl/api/extract/chunk")
            .withAuth(idToken, byok)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val json = parseOrThrow(resp.code, resp.body?.string().orEmpty())
            ApiChunkResult(
                done = json.optBoolean("done", false),
                chunkIndex = json.optInt("chunkIndex", 0),
                completedChunks = json.optInt("completedChunks", 0),
                totalChunks = json.optInt("totalChunks", 1),
                questionsInChunk = json.optInt("questionsInChunk", 0),
                quotaRemaining = json.optInt("quotaRemaining", -1),
            )
        }
    }

    suspend fun finalizeExtraction(
        idToken: String,
        jobId: String,
        firebaseTestId: String? = null,
        isPublished: Boolean = false,
    ): MergeResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("jobId", jobId)
            if (!firebaseTestId.isNullOrBlank()) put("firebaseTestId", firebaseTestId)
            put("isPublished", isPublished)
        }
        val req = Request.Builder()
            .url("$baseUrl/api/extract/finalize")
            .withAuth(idToken, null)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val json = parseOrThrow(resp.code, resp.body?.string().orEmpty())
            val arr = json.optJSONArray("questions") ?: JSONArray()
            val questions = mutableListOf<QuestionItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val opts = mutableListOf<String>()
                obj.optJSONArray("options")?.let { oa ->
                    for (j in 0 until oa.length()) opts.add(oa.optString(j))
                }
                val ts = mutableListOf<String>()
                obj.optJSONArray("timestamps")?.let { ta ->
                    for (j in 0 until ta.length()) ts.add(ta.optString(j))
                }
                val srcs = mutableListOf<String>()
                obj.optJSONArray("mergedSources")?.let { sa ->
                    for (j in 0 until sa.length()) srcs.add(sa.optString(j))
                }
                questions.add(
                    QuestionItem(
                        id = obj.optString("id"),
                        type = obj.optString("type", "objective"),
                        questionText = obj.optString("questionText"),
                        options = opts,
                        correctOption = obj.optString("correctOption"),
                        modelAnswer = obj.optString("modelAnswer"),
                        repeatCount = obj.optLong("repeatCount", 1L),
                        timestamps = ts,
                        mergedSources = srcs,
                        orderIndex = obj.optLong("orderIndex", i.toLong()),
                    )
                )
            }
            MergeResult(
                rawCount = json.optInt("rawCount", questions.size),
                uniqueCount = json.optInt("uniqueCount", questions.size),
                duplicatesMergedCount = json.optInt("duplicatesMergedCount", 0),
                questions = questions,
            )
        }
    }

    suspend fun parsePdfOrText(
        idToken: String,
        fileName: String,
        mimeType: String,
        base64Data: String,
    ): String = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("fileName", fileName)
            put("mimeType", mimeType)
            put("base64Data", base64Data)
        }
        val req = Request.Builder()
            .url("$baseUrl/api/parse-pdf")
            .withAuth(idToken, null)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val json = parseOrThrow(resp.code, resp.body?.string().orEmpty())
            json.optString("text")
        }
    }

    suspend fun solveDoubt(
        idToken: String,
        question: QuestionItem,
        selectedOption: String,
        board: String,
        subject: String,
        medium: String,
        byok: ByokSettings,
    ): ApiDoubtResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("questionText", question.questionText)
            put("options", JSONArray(question.options))
            put("correctOption", question.correctOption)
            put("selectedOption", selectedOption)
            put("board", board)
            put("subject", subject)
            put("medium", medium)
        }
        val req = Request.Builder()
            .url("$baseUrl/api/doubt-solve")
            .withAuth(idToken, byok)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val json = parseOrThrow(resp.code, resp.body?.string().orEmpty())
            ApiDoubtResult(
                hint = json.optString("hint"),
                explanation = json.optString("explanation"),
                keyFormulaOrFact = json.optString("keyFormulaOrFact"),
                aiMode = json.optString("aiMode", "server"),
            )
        }
    }

    suspend fun recordAnalytics(
        idToken: String,
        testId: String,
        board: String,
        classLevel: String,
        subject: String,
        breakdown: ScoreBreakdown,
        elapsedSeconds: Int,
        totalQuestions: Int,
    ) = withContext(Dispatchers.IO) {
        val avgTime = if (totalQuestions > 0) elapsedSeconds.toDouble() / totalQuestions else 0.0
        val body = JSONObject().apply {
            put("testId", testId)
            put("board", board)
            put("classLevel", classLevel)
            put("subject", subject)
            put("accuracy", breakdown.accuracyPercent)
            put("avgTimePerQ", avgTime)
            put("correctCount", breakdown.correctCount)
            put("wrongCount", breakdown.wrongCount)
            put("skippedCount", breakdown.skippedCount)
        }
        val req = Request.Builder()
            .url("$baseUrl/api/analytics/attempt")
            .withAuth(idToken, null)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    suspend fun fetchWeakSubjects(idToken: String): List<WeakSubjectInsight> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/analytics/attempt")
            .withAuth(idToken, null)
            .get()
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val arr = json.optJSONArray("weakSubjects") ?: return@use emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            WeakSubjectInsight(
                                subject = o.optString("subject"),
                                avgAccuracy = o.optDouble("avgAccuracy", 0.0),
                                attempts = o.optInt("attempts", 0),
                                totalWrongs = o.optInt("totalWrongs", 0),
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
