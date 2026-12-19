package com.example.domain

import com.example.data.model.SurahCatalog
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class WordMatchStatus {
    CORRECT,          // Green (>= 80% fuzzy match via LCS alignment)
    CLOSE,            // Orange (50%..79% similarity to a nearby spoken word)
    MISSING_OR_WRONG  // Red (wrong or missing)
}

data class AlignedWordResult(
    val expectedOriginal: String,
    val expectedNormalized: String,
    val spokenMatched: String?,
    val similarity: Double,
    val status: WordMatchStatus
)

data class SpokenWordResult(
    val spokenOriginal: String,
    val status: WordMatchStatus,
    val matchedExpected: String? = null
)

data class RecitationEvaluation(
    val accuracyPercent: Int,
    val correctCount: Int,
    val totalExpectedWords: Int,
    val alignedWords: List<AlignedWordResult>,
    val spokenWords: List<SpokenWordResult>,
    val wordsToReview: List<String>,
    val transcriptUsed: String
)

object RecitationMatcher {

    const val CORRECT_THRESHOLD = 0.80
    private const val CLOSE_THRESHOLD = 0.50

    /**
     * Normalizes Arabic words by ignoring all diacritics/Quranic marks and mapping
     * equivalent letters: أ إ آ ٱ -> ا, ى -> ي, ة -> ه, ؤ -> و, ئ -> ي.
     */
    fun normalizeArabicWord(word: String): String {
        val stripped = SurahCatalog.normalizeArabic(word)
        val sb = StringBuilder(stripped.length)
        for (ch in stripped) {
            if (ch in '\u0621'..'\u064A') {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun tokenizeOriginal(text: String): List<Pair<String, String>> {
        return text
            .split(Regex("\\s+"))
            .mapNotNull { raw ->
                val cleanDisplay = raw
                    .trim()
                    .replace(Regex("[﴿﴾()\\[\\]،؛.!؟:ۗۖۘۙۚۛۜ۞۝]"), "")
                val norm = normalizeArabicWord(cleanDisplay)
                if (norm.isBlank()) null else cleanDisplay to norm
            }
    }

    fun levenshteinSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val maxLen = max(a.length, b.length)
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)

        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            for (j in 0..b.length) prev[j] = curr[j]
        }
        return (1.0 - prev[b.length].toDouble() / maxLen.toDouble()).coerceIn(0.0, 1.0)
    }

    /**
     * Evaluates a spoken transcript against expected ayah(s) text using LCS alignment
     * with 80% fuzzy word matching threshold. Produces both expected-side highlights
     * ("النص الصحيح") and spoken-side highlights ("ما قلتَه").
     */
    fun evaluate(expectedText: String, transcript: String): RecitationEvaluation {
        val expectedTokens = tokenizeOriginal(expectedText)
        val spokenTokens = tokenizeOriginal(transcript)

        if (expectedTokens.isEmpty()) {
            return RecitationEvaluation(
                accuracyPercent = 0,
                correctCount = 0,
                totalExpectedWords = 0,
                alignedWords = emptyList(),
                spokenWords = emptyList(),
                wordsToReview = emptyList(),
                transcriptUsed = transcript
            )
        }

        val m = expectedTokens.size
        val n = spokenTokens.size

        // LCS DP table matching pairs with similarity >= 0.80
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 1..m) {
            for (j in 1..n) {
                val sim = levenshteinSimilarity(expectedTokens[i - 1].second, spokenTokens[j - 1].second)
                dp[i][j] = if (sim >= CORRECT_THRESHOLD) {
                    dp[i - 1][j - 1] + 1
                } else {
                    max(dp[i - 1][j], dp[i][j - 1])
                }
            }
        }

        // Backtrack LCS matches: expectedIdx -> spokenIdx
        val lcsMatches = mutableMapOf<Int, Int>()
        var i = m
        var j = n
        while (i > 0 && j > 0) {
            val sim = levenshteinSimilarity(expectedTokens[i - 1].second, spokenTokens[j - 1].second)
            if (sim >= CORRECT_THRESHOLD && dp[i][j] == dp[i - 1][j - 1] + 1) {
                lcsMatches[i - 1] = j - 1
                i--
                j--
            } else if (dp[i - 1][j] >= dp[i][j - 1]) {
                i--
            } else {
                j--
            }
        }

        // Map spoken index -> status & matched expected word for "ما قلتَه"
        val spokenStatusMap = mutableMapOf<Int, Pair<WordMatchStatus, String?>>()
        lcsMatches.forEach { (expIdx, spkIdx) ->
            spokenStatusMap[spkIdx] = WordMatchStatus.CORRECT to expectedTokens[expIdx].first
        }

        val usedSpokenIndices = lcsMatches.values.toMutableSet()
        val alignedResults = mutableListOf<AlignedWordResult>()
        val reviewWords = LinkedHashSet<String>()

        var correctCount = 0
        for (idx in 0 until m) {
            val (orig, norm) = expectedTokens[idx]
            val matchedSpokenIdx = lcsMatches[idx]
            if (matchedSpokenIdx != null) {
                val (spokenOrig, spokenNorm) = spokenTokens[matchedSpokenIdx]
                val sim = levenshteinSimilarity(norm, spokenNorm)
                correctCount++
                alignedResults.add(
                    AlignedWordResult(
                        expectedOriginal = orig,
                        expectedNormalized = norm,
                        spokenMatched = spokenOrig,
                        similarity = sim,
                        status = WordMatchStatus.CORRECT
                    )
                )
            } else {
                // Search unused nearby spoken words for a close match (orange: 50%..79%)
                var bestCloseIdx: Int? = null
                var bestCloseSim = 0.0
                val expectedRatioPos = (idx.toDouble() / m.toDouble()) * n
                val windowStart = max(0, expectedRatioPos.toInt() - 5)
                val windowEnd = min(n - 1, expectedRatioPos.toInt() + 5)

                if (n > 0) {
                    for (sIdx in windowStart..windowEnd) {
                        if (sIdx in usedSpokenIndices) continue
                        val sim = levenshteinSimilarity(norm, spokenTokens[sIdx].second)
                        if (sim > bestCloseSim) {
                            bestCloseSim = sim
                            bestCloseIdx = sIdx
                        }
                    }
                }

                if (bestCloseIdx != null && bestCloseSim >= CLOSE_THRESHOLD) {
                    usedSpokenIndices.add(bestCloseIdx)
                    spokenStatusMap[bestCloseIdx] = WordMatchStatus.CLOSE to orig
                    reviewWords.add(orig)
                    alignedResults.add(
                        AlignedWordResult(
                            expectedOriginal = orig,
                            expectedNormalized = norm,
                            spokenMatched = spokenTokens[bestCloseIdx].first,
                            similarity = bestCloseSim,
                            status = WordMatchStatus.CLOSE
                        )
                    )
                } else {
                    reviewWords.add(orig)
                    alignedResults.add(
                        AlignedWordResult(
                            expectedOriginal = orig,
                            expectedNormalized = norm,
                            spokenMatched = null,
                            similarity = bestCloseSim,
                            status = WordMatchStatus.MISSING_OR_WRONG
                        )
                    )
                }
            }
        }

        // Build ordered spoken words list for "ما قلتَه"
        val spokenResults = spokenTokens.mapIndexed { sIdx, (orig, _) ->
            val mapped = spokenStatusMap[sIdx]
            SpokenWordResult(
                spokenOriginal = orig,
                status = mapped?.first ?: WordMatchStatus.MISSING_OR_WRONG,
                matchedExpected = mapped?.second
            )
        }

        val percent = ((correctCount.toDouble() / m.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        return RecitationEvaluation(
            accuracyPercent = percent,
            correctCount = correctCount,
            totalExpectedWords = m,
            alignedWords = alignedResults,
            spokenWords = spokenResults,
            wordsToReview = reviewWords.toList(),
            transcriptUsed = transcript
        )
    }
}
