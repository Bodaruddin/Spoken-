package com.example.util

import com.example.data.model.AdventureMission
import com.example.data.model.AdventureMissionType

/**
 * Normalizes, sanitizes, and validates English Adventure mission options, answers,
 * puzzle pieces, and audio/speaking prompts across all 5 gameplay engines and custom types.
 */
object AdventureMissionHelper {

    private val leadingLabelRegex = Regex(
        """^\s*(?:option\s*[a-z0-9]|[(\[]?[a-zA-Z][)\].:-]|[(\[]?\d{1,2}[)\].:-]|[-•*▪●])\s+""",
        RegexOption.IGNORE_CASE
    )

    private val inlineLabelSplitRegex = Regex(
        """(?<=[\s,;])\s*(?=(?:[A-Fa-f][)\].:]|\([A-Fa-f]\)|\d{1,2}[)\].:])\s+\S)"""
    )

    private val letterOnlyAnswerRegex = Regex(
        """^(?:option\s*)?[(\[]?([A-Fa-f])[)\].:]?$""",
        RegexOption.IGNORE_CASE
    )

    private val numberOnlyAnswerRegex = Regex(
        """^(?:option\s*)?[(\[]?([1-6])[)\].:]?$""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Splits a single pasted/typed option text string into individual clean option items.
     * Supports newline-separated, semicolon/pipe-separated, comma-separated, and
     * inline labelled choices like "A) Sad B) Joyful C) Angry D) Weak".
     */
    fun parseRawOptionsText(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        return sanitizeOptions(listOf(rawText))
    }

    /**
     * Cleans a list of raw/legacy option strings by splitting embedded newlines,
     * inline lettered choices ("B) Joyful\nC) Angry"), semicolons, and pipes,
     * stripping leading option prefixes ("A)", "1."), and deduplicating case-insensitively.
     */
    fun sanitizeOptions(rawOptions: List<String>, correctAnswer: String = ""): List<String> {
        val cleaned = mutableListOf<String>()
        val seenKeys = mutableSetOf<String>()

        fun addCandidate(candidate: String) {
            val trimmed = stripLeadingOptionPrefix(candidate).trim()
            if (trimmed.isBlank()) return
            val key = trimmed.lowercase()
            if (seenKeys.add(key)) {
                cleaned.add(trimmed)
            }
        }

        rawOptions.forEach { rawEntry ->
            if (rawEntry.isBlank()) return@forEach
            val normalizedNewlines = rawEntry
                .replace("\r\n", "\n")
                .replace("\r", "\n")

            val lines = normalizedNewlines.split("\n", ";", "|")
            for (line in lines) {
                val trimmedLine = line.trim()
                if (trimmedLine.isBlank()) continue

                // Split inline labelled choices such as "A) Sad B) Joyful C) Angry D) Weak"
                val inlineParts = trimmedLine.split(inlineLabelSplitRegex)
                if (inlineParts.size > 1) {
                    inlineParts.forEach { part ->
                        // Also handle comma-separated sub-parts if any remain before a label
                        splitCommasWhenAppropriate(part).forEach { addCandidate(it) }
                    }
                } else {
                    splitCommasWhenAppropriate(trimmedLine).forEach { addCandidate(it) }
                }
            }
        }

        // If a clean correct answer exists and is not already represented, preserve playability
        val cleanAnswer = stripLeadingOptionPrefix(correctAnswer).trim()
        if (cleanAnswer.isNotBlank() &&
            !letterOnlyAnswerRegex.matches(cleanAnswer) &&
            !numberOnlyAnswerRegex.matches(cleanAnswer) &&
            cleaned.isNotEmpty()
        ) {
            val answerKey = cleanAnswer.lowercase()
            if (seenKeys.add(answerKey)) {
                cleaned.add(cleanAnswer)
            }
        }

        return cleaned
    }

    private fun splitCommasWhenAppropriate(segment: String): List<String> {
        if (!segment.contains(",")) return listOf(segment)
        val parts = segment.split(",").map { it.trim() }.filter { it.isNotBlank() }
        // Only split on commas when each piece looks like a distinct choice (not a long sentence with a comma)
        val looksLikeChoiceList = parts.size >= 2 && parts.all { it.split(Regex("\\s+")).size <= 5 }
        return if (looksLikeChoiceList) parts else listOf(segment)
    }

    /**
     * Removes prefixes like "A) ", "B. ", "1) ", "- ", "• " from option text.
     */
    fun stripLeadingOptionPrefix(text: String): String {
        var result = text.trim()
        repeat(2) {
            val stripped = result.replaceFirst(leadingLabelRegex, "").trim()
            if (stripped == result) return result
            result = stripped
        }
        return result
    }

    /**
     * Resolves the stored correctAnswer against the sanitized options list.
     * Supports exact match, case-insensitive match, prefix-stripped match ("B) Joyful"),
     * and letter/number index references ("B", "Option B", "2").
     */
    fun resolveCorrectAnswer(rawCorrectAnswer: String, cleanOptions: List<String>): String {
        val raw = rawCorrectAnswer.trim()
        if (raw.isBlank()) return cleanOptions.firstOrNull().orEmpty()

        // 1. Check letter reference ("A".."F", "Option B")
        letterOnlyAnswerRegex.matchEntire(raw)?.let { match ->
            val idx = match.groupValues[1].uppercase()[0] - 'A'
            if (idx in cleanOptions.indices) return cleanOptions[idx]
        }

        // 2. Check numeric reference ("1".."6", "Option 2")
        numberOnlyAnswerRegex.matchEntire(raw)?.let { match ->
            val idx = (match.groupValues[1].toIntOrNull() ?: 0) - 1
            if (idx in cleanOptions.indices) return cleanOptions[idx]
        }

        // 3. Direct or prefix-stripped match (case-insensitive, collapsed spaces)
        val stripped = normalizeCompareText(stripLeadingOptionPrefix(raw))
        val exactMatch = cleanOptions.firstOrNull { normalizeCompareText(it) == stripped }
        if (exactMatch != null) return exactMatch

        // 4. Fallback: check if any raw multiline answer contained the matching option on one of its lines
        if (raw.contains("\n")) {
            val firstCleanLine = sanitizeOptions(listOf(raw)).firstOrNull()
            if (!firstCleanLine.isNullOrBlank()) {
                val lineMatch = cleanOptions.firstOrNull {
                    normalizeCompareText(it) == normalizeCompareText(firstCleanLine)
                }
                if (lineMatch != null) return lineMatch
                return firstCleanLine
            }
        }

        return stripLeadingOptionPrefix(raw).ifBlank { raw }
    }

    /**
     * Returns true if the student's selected option matches the mission's correct answer.
     */
    fun isOptionCorrect(
        selectedOption: String?,
        rawCorrectAnswer: String,
        cleanOptions: List<String>
    ): Boolean {
        if (selectedOption.isNullOrBlank()) return false
        val expected = resolveCorrectAnswer(rawCorrectAnswer, cleanOptions)
        if (expected.isBlank()) return false
        return normalizeCompareText(selectedOption) == normalizeCompareText(expected)
    }

    /**
     * Effective prompt text shown on the Mission card.
     */
    fun effectivePrompt(mission: AdventureMission): String =
        mission.description.trim()
            .ifBlank { mission.targetSentence.trim() }
            .ifBlank { mission.title.trim() }

    /**
     * Effective target word/sentence for Word Puzzle or Sentence Builder.
     */
    fun effectivePuzzleTarget(mission: AdventureMission): String =
        mission.correctAnswer.trim()
            .ifBlank { mission.targetSentence.trim() }
            .ifBlank { mission.description.trim() }

    /**
     * Effective target phrase for AI Speaking evaluation & display.
     */
    fun effectiveSpeakingTarget(mission: AdventureMission): String =
        mission.targetSentence.trim()
            .ifBlank { mission.correctAnswer.trim() }
            .ifBlank { mission.description.trim() }
            .ifBlank { mission.title.trim() }

    /**
     * Effective TTS audio text for Listening Audio & AI Speaking missions.
     */
    fun effectiveAudioPrompt(mission: AdventureMission): String =
        mission.audioPrompt.trim()
            .ifBlank { mission.targetSentence.trim() }
            .ifBlank { mission.correctAnswer.trim() }
            .ifBlank { mission.description.trim() }
            .ifBlank { mission.title.trim() }

    /**
     * Generates clean, valid puzzle chips for WORD_PUZZLE or SENTENCE_BUILDER.
     * Ensures spaces never become blank tiles and stale scrambledWords after editing are replaced.
     */
    fun buildPuzzlePieces(mission: AdventureMission): List<String> {
        val target = effectivePuzzleTarget(mission)
        return when (mission.type) {
            AdventureMissionType.WORD_PUZZLE -> {
                val targetLetters = target.filter { !it.isWhitespace() }.map { it.toString() }
                val existingClean = mission.scrambledWords.map { it.trim() }.filter { it.isNotBlank() }
                val existingSorted = existingClean.joinToString("").filter { !it.isWhitespace() }.lowercase().toList().sorted()
                val targetSorted = target.filter { !it.isWhitespace() }.lowercase().toList().sorted()
                val existingMatchesTarget = existingClean.isNotEmpty() && existingSorted == targetSorted
                when {
                    existingMatchesTarget -> existingClean
                    targetLetters.isNotEmpty() -> targetLetters
                    existingClean.isNotEmpty() -> existingClean
                    else -> emptyList()
                }
            }
            AdventureMissionType.SENTENCE_BUILDER -> {
                val targetWords = target.split(Regex("\\s+")).filter { it.isNotBlank() }
                val existingClean = mission.scrambledWords.map { it.trim() }.filter { it.isNotBlank() }
                val existingMatchesTarget = existingClean.size == targetWords.size &&
                    existingClean.map { it.lowercase() }.sorted() == targetWords.map { it.lowercase() }.sorted()
                when {
                    existingMatchesTarget -> existingClean
                    targetWords.isNotEmpty() -> targetWords
                    existingClean.isNotEmpty() -> existingClean
                    else -> emptyList()
                }
            }
            else -> emptyList()
        }
    }

    /**
     * Verifies student's assembled Word Puzzle or Sentence Builder answer against the target.
     */
    fun isPuzzleAnswerCorrect(constructed: String, mission: AdventureMission): Boolean {
        val expected = effectivePuzzleTarget(mission)
        if (expected.isBlank()) return false
        return when (mission.type) {
            AdventureMissionType.WORD_PUZZLE -> {
                constructed.filter { !it.isWhitespace() }
                    .equals(expected.filter { !it.isWhitespace() }, ignoreCase = true)
            }
            AdventureMissionType.SENTENCE_BUILDER -> {
                val normBuilt = normalizeSentenceForCompare(constructed)
                val normExpected = normalizeSentenceForCompare(expected)
                normBuilt == normExpected
            }
            else -> normalizeCompareText(constructed) == normalizeCompareText(expected)
        }
    }

    /**
     * Normalizes an AdventureMission when creating, editing, or loading from storage/cloud.
     */
    fun normalizeMission(mission: AdventureMission): AdventureMission {
        return when (mission.type) {
            AdventureMissionType.QUIZ -> {
                val cleanOpts = sanitizeOptions(mission.options, mission.correctAnswer)
                val cleanCorrect = resolveCorrectAnswer(mission.correctAnswer, cleanOpts)
                mission.copy(
                    title = mission.title.trim(),
                    description = mission.description.trim(),
                    targetSentence = mission.targetSentence.trim(),
                    options = cleanOpts,
                    correctAnswer = cleanCorrect,
                    clue = mission.clue.trim(),
                    explanation = mission.explanation.trim(),
                    scrambledWords = emptyList()
                )
            }
            AdventureMissionType.LISTENING_CHALLENGE -> {
                val cleanOpts = sanitizeOptions(mission.options, mission.correctAnswer)
                val cleanCorrect = resolveCorrectAnswer(mission.correctAnswer, cleanOpts)
                val cleanTarget = mission.targetSentence.trim()
                    .ifBlank { mission.audioPrompt.trim() }
                    .ifBlank { cleanCorrect }
                val cleanAudio = mission.audioPrompt.trim().ifBlank { cleanTarget }
                mission.copy(
                    title = mission.title.trim(),
                    description = mission.description.trim(),
                    targetSentence = cleanTarget,
                    audioPrompt = cleanAudio,
                    options = cleanOpts,
                    correctAnswer = cleanCorrect,
                    clue = mission.clue.trim(),
                    explanation = mission.explanation.trim(),
                    scrambledWords = emptyList()
                )
            }
            AdventureMissionType.WORD_PUZZLE -> {
                val targetWord = mission.correctAnswer.trim().ifBlank { mission.targetSentence.trim() }
                val existingClean = mission.scrambledWords.map { it.trim() }.filter { it.isNotBlank() }
                val existingSorted = existingClean.joinToString("").filter { !it.isWhitespace() }.lowercase().toList().sorted()
                val targetSorted = targetWord.filter { !it.isWhitespace() }.lowercase().toList().sorted()
                val pieces = if (existingClean.isNotEmpty() && existingSorted == targetSorted) {
                    existingClean
                } else {
                    targetWord.filter { !it.isWhitespace() }.map { it.toString() }.shuffled()
                }
                mission.copy(
                    title = mission.title.trim(),
                    description = mission.description.trim(),
                    targetSentence = targetWord,
                    correctAnswer = targetWord,
                    options = emptyList(),
                    scrambledWords = pieces,
                    clue = mission.clue.trim(),
                    explanation = mission.explanation.trim()
                )
            }
            AdventureMissionType.SENTENCE_BUILDER -> {
                val sentence = mission.targetSentence.trim().ifBlank { mission.correctAnswer.trim() }
                val targetWords = sentence.split(Regex("\\s+")).filter { it.isNotBlank() }
                val existingClean = mission.scrambledWords.map { it.trim() }.filter { it.isNotBlank() }
                val words = if (existingClean.size == targetWords.size &&
                    existingClean.map { it.lowercase() }.sorted() == targetWords.map { it.lowercase() }.sorted()
                ) {
                    existingClean
                } else {
                    targetWords.shuffled()
                }
                mission.copy(
                    title = mission.title.trim(),
                    description = mission.description.trim(),
                    targetSentence = sentence,
                    correctAnswer = sentence,
                    audioPrompt = sentence,
                    options = emptyList(),
                    scrambledWords = words,
                    clue = mission.clue.trim(),
                    explanation = mission.explanation.trim()
                )
            }
            AdventureMissionType.SPEAKING_CHALLENGE -> {
                val sentence = mission.targetSentence.trim()
                    .ifBlank { mission.correctAnswer.trim() }
                    .ifBlank { mission.audioPrompt.trim() }
                mission.copy(
                    title = mission.title.trim(),
                    description = mission.description.trim(),
                    targetSentence = sentence,
                    correctAnswer = sentence,
                    audioPrompt = sentence,
                    options = emptyList(),
                    scrambledWords = emptyList(),
                    clue = mission.clue.trim(),
                    explanation = mission.explanation.trim()
                )
            }
        }
    }

    private fun normalizeCompareText(value: String): String =
        value.trim().replace(Regex("\\s+"), " ").lowercase()

    private fun normalizeSentenceForCompare(value: String): String =
        value.trim()
            .replace(Regex("\\s+"), " ")
            .replace(Regex("\\s+([?.!,])"), "$1")
            .lowercase()
}
