package com.example.data

import java.util.UUID
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Normalizes Hindi/English text and merges duplicate questions (>= 0.88 similarity
 * or normalized exact match) into ONE canonical question while preserving repeatCount,
 * all explanation timestamps[], and mergedSources[].
 */
object SmartDuplicateMerger {
    private const val SIMILARITY_THRESHOLD = 0.88

    private val NON_CONTENT_REGEX = Regex("""[^\p{L}\p{M}\p{N}\s]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val NUMBER_TOKEN_REGEX = Regex("""\d+(?:\.\d+)?""")
    private val QUESTION_NUMBER_PREFIX = Regex("""^(?:q\.?\s*\d+[\.):\-]?\s*|\d+[\.)]\s*|प्रश्न\s*\d+[\.):\-]?\s*)""", RegexOption.IGNORE_CASE)

    fun merge(incomingQuestions: List<QuestionItem>): MergeResult {
        if (incomingQuestions.isEmpty()) {
            return MergeResult(0, 0, 0, emptyList())
        }

        val canonical = mutableListOf<QuestionItem>()
        val normalizedTexts = mutableListOf<String>()
        val numSigs = mutableListOf<String>()
        val trigramsList = mutableListOf<Map<String, Int>>()

        incomingQuestions.forEachIndexed { idx, raw ->
            val cleanText = raw.questionText.trim()
            if (cleanText.length < 4) return@forEachIndexed

            val norm = normalize(cleanText)
            val numSig = numberSignature(norm)
            val grams = charTrigrams(norm)

            var matchIndex = -1
            for (i in canonical.indices) {
                val existing = canonical[i]
                if (existing.type != raw.type) continue
                val existingNorm = normalizedTexts[i]

                if (norm == existingNorm) {
                    matchIndex = i
                    break
                }

                // Guard: never collapse numerically distinct physics/maths questions
                if (numSig.isNotEmpty() && numSigs[i].isNotEmpty() && numSig != numSigs[i]) {
                    continue
                }

                val sim = cosineSimilarity(grams, trigramsList[i])
                val optionBonus = if (raw.type == "objective" && existing.options.isNotEmpty() && raw.options.isNotEmpty()) {
                    optionOverlap(existing.options, raw.options)
                } else {
                    0.0
                }
                val combined = max(sim, sim * 0.82 + optionBonus * 0.18)
                if (combined >= SIMILARITY_THRESHOLD) {
                    matchIndex = i
                    break
                }
            }

            if (matchIndex >= 0) {
                val prev = canonical[matchIndex]
                val keepNew = scoreCompleteness(raw) > scoreCompleteness(prev)
                val mergedTimestamps = (prev.timestamps + raw.timestamps)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                val mergedSources = (prev.mergedSources + raw.mergedSources)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                val updated = prev.copy(
                    questionText = if (keepNew) cleanText else prev.questionText,
                    options = if (raw.options.size >= prev.options.size && raw.options.any { it.isNotBlank() }) raw.options else prev.options,
                    correctOption = prev.correctOption.ifBlank { raw.correctOption },
                    modelAnswer = if (raw.modelAnswer.length > prev.modelAnswer.length) raw.modelAnswer else prev.modelAnswer,
                    repeatCount = prev.repeatCount + raw.repeatCount.coerceAtLeast(1L),
                    timestamps = mergedTimestamps,
                    mergedSources = mergedSources,
                )
                canonical[matchIndex] = updated
                if (keepNew) {
                    normalizedTexts[matchIndex] = norm
                    numSigs[matchIndex] = numSig
                    trigramsList[matchIndex] = grams
                }
            } else {
                val assignedId = raw.id.ifBlank { "q_${idx + 1}_${UUID.randomUUID().toString().take(6)}" }
                canonical.add(
                    raw.copy(
                        id = assignedId,
                        questionText = cleanText,
                        repeatCount = raw.repeatCount.coerceAtLeast(1L),
                        timestamps = raw.timestamps.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                        mergedSources = raw.mergedSources.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                        orderIndex = canonical.size.toLong(),
                    )
                )
                normalizedTexts.add(norm)
                numSigs.add(numSig)
                trigramsList.add(grams)
            }
        }

        val rawCount = incomingQuestions.count { it.questionText.trim().length >= 4 }
        val uniqueCount = canonical.size
        val mergedCount = (rawCount - uniqueCount).coerceAtLeast(0)
        return MergeResult(
            rawCount = rawCount,
            uniqueCount = uniqueCount,
            duplicatesMergedCount = mergedCount,
            questions = canonical,
        )
    }

    fun formatSummary(rawCount: Int, uniqueCount: Int, mergedCount: Int, isHindi: Boolean): String =
        if (isHindi) {
            "$rawCount मिले → $uniqueCount अनोखे ($mergedCount डुप्लीकेट मर्ज)"
        } else {
            "$rawCount Found → $uniqueCount Unique ($mergedCount Duplicates Merged)"
        }

    internal fun normalize(text: String): String {
        val noPrefix = text.replace(QUESTION_NUMBER_PREFIX, "")
        val stripped = noPrefix.lowercase().replace(NON_CONTENT_REGEX, " ")
        return stripped.replace(MULTI_SPACE_REGEX, " ").trim()
    }

    private fun numberSignature(norm: String): String =
        NUMBER_TOKEN_REGEX.findAll(norm).map { it.value }.sorted().joinToString("|")

    private fun charTrigrams(norm: String): Map<String, Int> {
        val map = HashMap<String, Int>()
        val padded = "  $norm  "
        if (padded.length < 3) {
            map[padded] = 1
            return map
        }
        for (i in 0..padded.length - 3) {
            val g = padded.substring(i, i + 3)
            map[g] = (map[g] ?: 0) + 1
        }
        return map
    }

    private fun cosineSimilarity(a: Map<String, Int>, b: Map<String, Int>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for ((k, va) in a) {
            magA += va * va
            val vb = b[k]
            if (vb != null) dot += va * vb
        }
        for (vb in b.values) {
            magB += vb * vb
        }
        if (magA == 0.0 || magB == 0.0) return 0.0
        return dot / (sqrt(magA) * sqrt(magB))
    }

    private fun optionOverlap(a: List<String>, b: List<String>): Double {
        val setA = a.map { normalize(it) }.filter { it.isNotEmpty() }.toSet()
        val setB = b.map { normalize(it) }.filter { it.isNotEmpty() }.toSet()
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        val intersection = setA.intersect(setB).size.toDouble()
        return intersection / max(setA.size, setB.size).toDouble()
    }

    private fun scoreCompleteness(q: QuestionItem): Int {
        var score = q.questionText.length.coerceAtMost(200)
        score += q.options.count { it.isNotBlank() } * 20
        if (q.correctOption.isNotBlank()) score += 40
        if (q.modelAnswer.isNotBlank()) score += 30
        return score
    }
}
