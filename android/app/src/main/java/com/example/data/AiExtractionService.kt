package com.example.data

import android.util.Log
import com.example.core.ByokSettings
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "AiExtraction"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val CHUNK_CHAR_SIZE = 7_500

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

class AiExtractionService {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private val questionsSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = listOf("objective", "subjective"),
                            description = "objective for MCQ, subjective for theory/written",
                        ),
                        "question_text" to Schema.string(description = "Clean canonical question text in source language"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "4 option strings (empty list for subjective)",
                        ),
                        "correct_option" to Schema.string(description = "Single letter A, B, C, or D (empty for subjective)"),
                        "model_answer" to Schema.string(description = "Concise model answer for subjective or explanation for objective"),
                        "timestamp" to Schema.string(description = "Timestamp string like 0:42:10 if mentioned, else empty string"),
                    ),
                    optionalProperties = listOf("options", "correct_option", "model_answer", "timestamp"),
                ),
                description = "EVERY single question found in this chunk with NO truncation",
            ),
        ),
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = questionsSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
        )
    }

    /**
     * Splits arbitrary-length source transcripts/PDF text into chunks and extracts ALL questions
     * sequentially until 100% of source text is processed, merging duplicates live via
     * SmartDuplicateMerger.
     */
    suspend fun extractAllQuestions(
        sourceText: String,
        sourceLabel: String,
        board: String,
        classLevel: String,
        subject: String,
        medium: String,
        byok: ByokSettings,
        onProgress: (chunkIndex: Int, totalChunks: Int, merged: MergeResult, status: String) -> Unit,
    ): MergeResult {
        val chunks = splitIntoChunks(sourceText.trim())
        if (chunks.isEmpty()) {
            throw IllegalArgumentException("Source text is empty. Paste transcript, PDF text, or marathon topic.")
        }

        val accumulatedRaw = mutableListOf<QuestionItem>()
        for ((index, chunkText) in chunks.withIndex()) {
            currentCoroutineContext().ensureActive()
            val chunkNum = index + 1
            onProgress(
                chunkNum,
                chunks.size,
                SmartDuplicateMerger.merge(accumulatedRaw),
                "Parsing chunk $chunkNum / ${chunks.size}...",
            )

            val prompt = buildExtractionPrompt(
                chunkText = chunkText,
                chunkIndex = chunkNum,
                totalChunks = chunks.size,
                board = board,
                classLevel = classLevel,
                subject = subject,
                medium = medium,
            )

            val jsonText = when {
                byok.activeProvider == "openai" && byok.openaiKey.isNotBlank() ->
                    callOpenAiCompatible(prompt, byok.openaiKey)
                byok.activeProvider == "anthropic" && byok.anthropicKey.isNotBlank() ->
                    callAnthropic(prompt, byok.anthropicKey)
                byok.activeProvider == "gemini" && byok.geminiKey.isNotBlank() ->
                    callDirectGeminiKey(prompt, byok.geminiKey)
                else -> callFirebaseAiWithFailover(prompt)
            }

            val parsed = parseQuestionsJson(jsonText, sourceLabel, accumulatedRaw.size)
            accumulatedRaw.addAll(parsed)

            val liveMerged = SmartDuplicateMerger.merge(accumulatedRaw)
            onProgress(
                chunkNum,
                chunks.size,
                liveMerged,
                "Chunk $chunkNum/${chunks.size} done • ${liveMerged.uniqueCount} unique",
            )
        }

        return SmartDuplicateMerger.merge(accumulatedRaw)
    }

    /**
     * Generates a complete practice marathon set directly from a YouTube title / topic when
     * transcript text is unavailable on the device. Uses real Firebase AI Logic Gemini models.
     */
    suspend fun generateTopicMarathon(
        topicTitle: String,
        sourceLabel: String,
        board: String,
        classLevel: String,
        subject: String,
        medium: String,
        questionCount: Int,
        byok: ByokSettings,
    ): MergeResult {
        val clamped = questionCount.coerceIn(5, 40)
        val langHint = when (medium) {
            "hi" -> "Write all questions, options, and model answers in clear Hindi (Devanagari script)."
            "both" -> "Use bilingual Hinglish/English+Hindi phrasing suitable for Indian board students."
            else -> "Write all questions, options, and model answers in crisp English."
        }
        val prompt = """
            You are an expert Indian exam paper setter for $board ($classLevel, $subject).
            Create exactly $clamped high-yield marathon questions covering: "$topicTitle".
            Include a balanced mix (~80% objective MCQ with 4 distinct options A-D and accurate correct_option, ~20% subjective with crisp model_answer).
            $langHint
            Return ONLY raw JSON matching the schema with zero markdown fences.
        """.trimIndent()

        val jsonText = when {
            byok.activeProvider == "openai" && byok.openaiKey.isNotBlank() ->
                callOpenAiCompatible(prompt, byok.openaiKey)
            byok.activeProvider == "anthropic" && byok.anthropicKey.isNotBlank() ->
                callAnthropic(prompt, byok.anthropicKey)
            byok.activeProvider == "gemini" && byok.geminiKey.isNotBlank() ->
                callDirectGeminiKey(prompt, byok.geminiKey)
            else -> callFirebaseAiWithFailover(prompt)
        }
        val parsed = parseQuestionsJson(jsonText, sourceLabel, 0)
        return SmartDuplicateMerger.merge(parsed)
    }

    private fun buildExtractionPrompt(
        chunkText: String,
        chunkIndex: Int,
        totalChunks: Int,
        board: String,
        classLevel: String,
        subject: String,
        medium: String,
    ): String {
        val langHint = when (medium) {
            "hi" -> "Preserve Hindi Devanagari accurately."
            "both" -> "Preserve bilingual English/Hindi phrasing accurately."
            else -> "Write clearly in English (preserve technical terms)."
        }
        return """
            You are MahaMarathon's high-accuracy question extractor for $board ($classLevel, $subject).
            This is chunk $chunkIndex of $totalChunks.
            Extract EVERY SINGLE question (objective MCQ and subjective theory) appearing in this chunk with NO cap and NO truncation.
            If a question appears multiple times with timestamps, emit every occurrence with its timestamp so our downstream Smart Duplicate Merger counts repeats accurately.
            For objective questions, include 4 clean options (without A)/B) prefixes) and correct_option as single letter A, B, C, or D.
            For subjective questions, leave options empty and provide a crisp model_answer.
            $langHint

            SOURCE CHUNK:
            $chunkText
        """.trimIndent()
    }

    private suspend fun callFirebaseAiWithFailover(prompt: String): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { streamText(primaryModel, prompt) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { streamText(fallbackModel, prompt) }
    }

    private suspend fun streamText(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) buffer.append(delta)
        }
        val result = buffer.toString()
        if (result.isBlank()) throw IllegalStateException("AI model returned an empty response.")
        return result
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun callDirectGeminiKey(prompt: String, apiKey: String): String =
        withContext(Dispatchers.IO) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
            }
            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("BYOK Gemini error (${resp.code}): ${raw.take(180)}")
                JSONObject(raw)
                    .getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts").getJSONObject(0)
                    .getString("text")
            }
        }

    private suspend fun callOpenAiCompatible(prompt: String, apiKey: String): String =
        withContext(Dispatchers.IO) {
            val bodyJson = JSONObject().apply {
                put("model", "gpt-4o-mini")
                put("response_format", JSONObject().put("type", "json_object"))
                put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            }
            val request = Request.Builder()
                .url("https://api.openai.com/v1/chat/completions")
                .addHeader("Authorization", "Bearer $apiKey")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("BYOK OpenAI error (${resp.code}): ${raw.take(180)}")
                JSONObject(raw)
                    .getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content")
            }
        }

    private suspend fun callAnthropic(prompt: String, apiKey: String): String =
        withContext(Dispatchers.IO) {
            val bodyJson = JSONObject().apply {
                put("model", "claude-3-5-sonnet-latest")
                put("max_tokens", 4096)
                put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "$prompt\nReturn pure JSON only.")))
            }
            val request = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .addHeader("x-api-key", apiKey)
                .addHeader("anthropic-version", "2023-06-01")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("BYOK Claude error (${resp.code}): ${raw.take(180)}")
                JSONObject(raw)
                    .getJSONArray("content").getJSONObject(0)
                    .getString("text")
            }
        }

    internal fun parseQuestionsJson(rawJson: String, sourceLabel: String, offset: Int): List<QuestionItem> {
        val trimmed = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val root = JSONObject(trimmed)
        val arr = root.optJSONArray("questions") ?: JSONArray()
        val out = mutableListOf<QuestionItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val qText = obj.optString("question_text", obj.optString("questionText", "")).trim()
            if (qText.isBlank()) continue
            val type = if (obj.optString("type").equals("subjective", true)) "subjective" else "objective"
            val optsArr = obj.optJSONArray("options")
            val opts = mutableListOf<String>()
            if (optsArr != null) {
                for (j in 0 until optsArr.length()) {
                    val o = optsArr.optString(j).trim()
                    if (o.isNotEmpty()) opts.add(o)
                }
            }
            val correct = obj.optString("correct_option", obj.optString("correctOption", ""))
                .trim().uppercase().take(1)
            val modelAnswer = obj.optString("model_answer", obj.optString("modelAnswer", "")).trim()
            val ts = obj.optString("timestamp", "").trim()
            out.add(
                QuestionItem(
                    id = "q_${offset + i + 1}_${UUID.randomUUID().toString().take(5)}",
                    type = if (type == "objective" && opts.size >= 2) "objective" else "subjective",
                    questionText = qText,
                    options = if (type == "objective") opts.take(4) else emptyList(),
                    correctOption = if (correct in listOf("A", "B", "C", "D")) correct else if (opts.isNotEmpty()) "A" else "",
                    modelAnswer = modelAnswer,
                    repeatCount = 1L,
                    timestamps = if (ts.isNotBlank()) listOf(ts) else emptyList(),
                    mergedSources = if (sourceLabel.isNotBlank()) listOf(sourceLabel) else emptyList(),
                    orderIndex = (offset + i).toLong(),
                )
            )
        }
        return out
    }

    private fun splitIntoChunks(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        if (text.length <= CHUNK_CHAR_SIZE) return listOf(text)
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = (start + CHUNK_CHAR_SIZE).coerceAtMost(text.length)
            if (end < text.length) {
                val lastBreak = text.lastIndexOf('\n', end)
                if (lastBreak > start + CHUNK_CHAR_SIZE / 2) end = lastBreak
            }
            chunks.add(text.substring(start, end).trim())
            start = end
        }
        return chunks.filter { it.isNotBlank() }
    }
}
