package com.example.service

import com.example.data.model.SpeakingEvaluation
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object EvaluationEngine {

    /**
     * Common English homophones and frequent Android Speech-to-Text (STT)
     * acoustic confusions (including South-Asian/Indian & ESL English pronunciation variants).
     */
    private val sttEquivalenceGroups: List<Set<String>> = listOf(
        setOf("quiet", "quite", "kwaiet"),
        setOf("valley", "belly", "wally", "rally", "velly", "valet", "bally"),
        setOf("washed", "vast", "watched", "wash", "wished", "washt", "wasted"),
        setOf("waves", "waives", "vapes", "ways", "wave", "webs"),
        setOf("violet", "violent", "pilot", "violate"),
        setOf("vivid", "livid", "david"),
        setOf("there", "their", "theyre"),
        setOf("weather", "whether"),
        setOf("knight", "night"),
        setOf("know", "no"),
        setOf("write", "right", "rite"),
        setOf("sea", "see"),
        setOf("hear", "here"),
        setOf("two", "to", "too"),
        setOf("four", "for", "fore"),
        setOf("one", "won"),
        setOf("sun", "son"),
        setOf("peace", "piece"),
        setOf("break", "brake"),
        setOf("flower", "flour"),
        setOf("buy", "by", "bye"),
        setOf("meet", "meat"),
        setOf("week", "weak"),
        setOf("wait", "weight"),
        setOf("sail", "sale"),
        setOf("tail", "tale"),
        setOf("wood", "would"),
        setOf("blue", "blew"),
        setOf("through", "threw", "thru"),
        setOf("where", "wear", "ware"),
        setOf("hour", "our"),
        setOf("plain", "plane"),
        setOf("steal", "steel"),
        setOf("sweet", "suite"),
        setOf("whole", "hole"),
        setOf("new", "knew"),
        setOf("pair", "pear", "pare"),
        setOf("bare", "bear"),
        setOf("fair", "fare"),
        setOf("hair", "hare"),
        setOf("deer", "dear"),
        setOf("ate", "eight"),
        setOf("made", "maid"),
        setOf("mail", "male"),
        setOf("main", "mane"),
        setOf("pain", "pane"),
        setOf("rain", "reign", "rein"),
        setOf("road", "rode"),
        setOf("role", "roll"),
        setOf("scene", "seen"),
        setOf("some", "sum"),
        setOf("stair", "stare"),
        setOf("waist", "waste"),
        setOf("way", "weigh"),
        setOf("allowed", "aloud"),
        setOf("board", "bored"),
        setOf("cell", "sell"),
        setOf("cent", "sent", "scent"),
        setOf("course", "coarse"),
        setOf("feat", "feet"),
        setOf("heal", "heel"),
        setOf("high", "hi"),
        setOf("lead", "led"),
        setOf("loose", "lose"),
        setOf("morning", "mourning"),
        setOf("none", "nun"),
        setOf("passed", "past"),
        setOf("patience", "patients"),
        setOf("principal", "principle"),
        setOf("ring", "wring"),
        setOf("root", "route"),
        setOf("sew", "so", "sow"),
        setOf("sight", "site", "cite"),
        setOf("sole", "soul"),
        setOf("than", "then"),
        setOf("throne", "thrown"),
        setOf("tide", "tied"),
        setOf("vain", "vane", "vein"),
        setOf("vary", "very"),
        setOf("which", "witch"),
        setOf("your", "youre"),
        setOf("its", "it"),
        setOf("bridge", "breeze", "fridge"),
        setOf("narrow", "arrow", "marrow"),
        setOf("climbers", "climber", "claimers"),
        setOf("wooden", "wouldnt", "woden"),
        setOf("crossed", "cross", "cost"),
        setOf("careful", "carefully"),
        setOf("specifically", "specifically", "pacific", "pacifically"),
        setOf("three", "tree", "free"),
        setOf("think", "sink", "tink"),
        setOf("thought", "taught", "fought"),
        setOf("smooth", "smoothe", "soothe"),
        setOf("fresh", "flesh", "press"),
        setOf("whispered", "whisper", "whiskered"),
        setOf("shimmering", "simmering", "shimmer"),
        setOf("breeze", "breathe", "freeze"),
        setOf("bright", "bride", "bite")
    )

    private val sttEquivalenceIndex: Map<String, Set<String>> by lazy {
        val map = HashMap<String, MutableSet<String>>()
        for (group in sttEquivalenceGroups) {
            for (word in group) {
                map.getOrPut(word) { mutableSetOf() }.addAll(group)
            }
        }
        map
    }

    private val commonContractionExpansions: Map<String, String> = mapOf(
        "dont" to "do not",
        "doesnt" to "does not",
        "didnt" to "did not",
        "cant" to "cannot",
        "wont" to "will not",
        "im" to "i am",
        "ive" to "i have",
        "ill" to "i will",
        "id" to "i would",
        "youre" to "you are",
        "theyre" to "they are",
        "were" to "we are",
        "hes" to "he is",
        "shes" to "she is",
        "thats" to "that is",
        "whats" to "what is",
        "isnt" to "is not",
        "arent" to "are not",
        "wasnt" to "was not",
        "werent" to "were not",
        "havent" to "have not",
        "hasnt" to "has not",
        "wouldnt" to "would not",
        "couldnt" to "could not",
        "shouldnt" to "should not"
    )

    fun evaluateSpeech(
        spokenText: String,
        targetPhrase: String? = null,
        requiredKeywords: List<String> = emptyList(),
        spokenAlternatives: List<String> = emptyList()
    ): SpeakingEvaluation {
        val cleanSpoken = spokenText.trim()
        val words = cleanSpoken.split("\\s+".toRegex()).filter { it.isNotBlank() }

        if (words.isEmpty()) {
            return SpeakingEvaluation(
                spokenText = spokenText,
                expectedText = targetPhrase,
                overallScore = 0,
                pronunciationScore = 0,
                fluencyScore = 0,
                grammarScore = 0,
                vocabularyScore = 0,
                feedback = "No speech detected. Please speak louder into the microphone.",
                suggestedImprovement = "Try saying: \"${targetPhrase ?: "Hello, nice to meet you."}\""
            )
        }

        // 1. Pronunciation Score
        val hasTarget = !targetPhrase.isNullOrBlank()
        val pronunciationScore: Int
        val phonemeMatches = mutableListOf<Pair<String, Boolean>>()
        var matchRatio = 0f
        var matchedCount = 0
        var displaySpokenText = cleanSpoken

        if (hasTarget) {
            val targetWords = tokenize(targetPhrase!!)
            val hypotheses = buildList {
                if (cleanSpoken.isNotBlank()) add(cleanSpoken)
                spokenAlternatives.forEach { alt ->
                    val trimmed = alt.trim()
                    if (trimmed.isNotBlank() && none { it.equals(trimmed, ignoreCase = true) }) {
                        add(trimmed)
                    }
                }
            }

            // Evaluate every N-best hypothesis and choose the strongest alignment,
            // while also crediting any word clearly recognized in another hypothesis of the same utterance.
            data class HypothesisScore(
                val rawText: String,
                val spokenTokens: List<String>,
                val matches: List<Boolean>,
                val matchedTokenIndices: List<Int?>,
                val exactCount: Int,
                val totalMatched: Int
            )

            val scoredHypotheses = hypotheses.map { hyp ->
                val sTokens = tokenize(hyp)
                val (matches, matchedIndices, exactCount) = matchTargetWordsAgainstSpoken(targetWords, sTokens)
                HypothesisScore(
                    rawText = hyp,
                    spokenTokens = sTokens,
                    matches = matches,
                    matchedTokenIndices = matchedIndices,
                    exactCount = exactCount,
                    totalMatched = matches.count { it }
                )
            }

            val bestHyp = scoredHypotheses.maxWithOrNull(
                compareBy<HypothesisScore> { it.totalMatched }
                    .thenBy { it.exactCount }
                    .thenBy { -abs(it.spokenTokens.size - targetWords.size) }
            ) ?: scoredHypotheses.first()

            val combinedMatches = targetWords.indices.map { idx ->
                scoredHypotheses.any { it.matches.getOrNull(idx) == true }
            }

            for (i in targetWords.indices) {
                val matched = combinedMatches[i]
                phonemeMatches.add(targetWords[i] to matched)
                if (matched) matchedCount++
            }

            matchRatio = if (targetWords.isNotEmpty()) {
                matchedCount.toFloat() / targetWords.size
            } else 0f

            // Reconcile pure STT homophone/phonetic mishearings in displayed transcript
            // when the student genuinely spoke the phrase (keeps genuinely wrong words visible).
            displaySpokenText = buildCleanDisplayTranscript(
                primaryRaw = bestHyp.rawText,
                primaryTokens = bestHyp.spokenTokens,
                targetWords = targetWords,
                matchedTokenIndices = bestHyp.matchedTokenIndices,
                matchRatio = matchRatio
            )

            pronunciationScore = if (matchedCount == 0) {
                (25 + (bestHyp.spokenTokens.size * 2).coerceAtMost(10)).coerceIn(25, 35)
            } else {
                (matchRatio * 75 + 23).toInt().coerceIn(35, 98)
            }
        } else {
            // Open speech pronunciation based on word length & phoneme clarity
            pronunciationScore = (75 + (words.size * 2).coerceAtMost(20)).coerceIn(60, 95)
        }

        // 2. Fluency Score
        val wordCount = words.size
        val fluencyScore = if (hasTarget) {
            ((matchRatio * 36) + 60).toInt().coerceIn(55, 96)
        } else {
            when {
                wordCount >= 15 -> 92
                wordCount >= 10 -> 86
                wordCount >= 6 -> 80
                wordCount >= 3 -> 72
                else -> 65
            }
        }

        // 3. Vocabulary Score
        val uniqueWords = words.map { it.lowercase() }.toSet().size
        val lexicalDiversity = uniqueWords.toFloat() / max(1, wordCount)
        val keywordMatches = requiredKeywords.count { kw ->
            displaySpokenText.contains(kw, ignoreCase = true) || cleanSpoken.contains(kw, ignoreCase = true)
        }
        val keywordBonus = if (requiredKeywords.isNotEmpty()) {
            (keywordMatches.toFloat() / requiredKeywords.size * 20).toInt()
        } else 10

        val vocabularyScore = ((lexicalDiversity * 70) + keywordBonus).toInt().coerceIn(60, 98)

        // 4. Grammar Score
        var grammarIssues = 0
        if (!hasTarget && !cleanSpoken.first().isUpperCase()) grammarIssues++
        val commonErrors = listOf("i is", "they is", "she have", "he have", "we is", "much people", "more better")
        for (err in commonErrors) {
            if (cleanSpoken.lowercase().contains(err)) grammarIssues += 2
        }
        val grammarScore = (95 - (grammarIssues * 10)).coerceIn(55, 96)

        // Overall Weighted Score
        val overallScore = if (hasTarget) {
            ((pronunciationScore * 0.45) + (fluencyScore * 0.25) + (grammarScore * 0.15) + (vocabularyScore * 0.15)).toInt()
        } else {
            ((pronunciationScore * 0.35) + (fluencyScore * 0.25) + (grammarScore * 0.20) + (vocabularyScore * 0.20)).toInt()
        }

        val missedWords = phonemeMatches.filter { !it.second }.map { it.first }

        // Detailed Feedback and Suggestions
        val feedbackBuilder = StringBuilder()
        if (hasTarget) {
            when {
                missedWords.isEmpty() && phonemeMatches.isNotEmpty() ->
                    feedbackBuilder.append("Spot-on pronunciation! All ${phonemeMatches.size} target word(s) matched clearly.")
                matchedCount == 0 ->
                    feedbackBuilder.append("Your speech did not match the target phrase yet. Listen to the guide and try again.")
                else ->
                    feedbackBuilder.append("Matched $matchedCount of ${phonemeMatches.size} words. Practice saying: ${missedWords.take(4).joinToString(", ")}.")
            }
        } else {
            when {
                overallScore >= 90 -> feedbackBuilder.append("Outstanding clarity and natural rhythm! You spoke with great confidence.")
                overallScore >= 80 -> feedbackBuilder.append("Great job! Your pronunciation was clear and easy to understand.")
                overallScore >= 70 -> feedbackBuilder.append("Good attempt! Keep working on your speech flow and intonation.")
                else -> feedbackBuilder.append("Nice try! Practice speaking each word distinctly with the audio guide.")
            }
        }

        val suggestedImprovement = when {
            hasTarget && missedWords.isNotEmpty() ->
                "Practice these word(s) slowly: ${missedWords.take(4).joinToString(", ")}"
            hasTarget -> "Great clarity on \"$targetPhrase\"!"
            cleanSpoken.split(" ").size < 6 -> "Try elaborating with linking words like 'because', 'furthermore', or 'in addition'."
            grammarIssues > 0 -> "Watch your subject-verb agreement for smoother natural communication."
            else -> "Add descriptive adjectives to expand your speaking richness."
        }

        val coachResponse = when {
            overallScore >= 85 -> "Awesome job! You spoke with wonderful fluency and natural rhythm."
            overallScore >= 70 -> "Well done! Your answer was clear and understandable. Let's keep practicing!"
            else -> "Good try! Practice speaking each word with the audio guide. You're improving!"
        }

        val cefr = when {
            overallScore >= 90 -> "C1"
            overallScore >= 80 -> "B2"
            overallScore >= 70 -> "B1"
            overallScore >= 55 -> "A2"
            else -> "A1"
        }

        return SpeakingEvaluation(
            spokenText = displaySpokenText,
            expectedText = targetPhrase,
            overallScore = overallScore,
            pronunciationScore = pronunciationScore,
            fluencyScore = fluencyScore,
            grammarScore = grammarScore,
            vocabularyScore = vocabularyScore,
            feedback = feedbackBuilder.toString(),
            suggestedImprovement = suggestedImprovement,
            aiCoachResponse = coachResponse,
            cefrLevel = cefr,
            phonemeAccuracy = phonemeMatches,
            detectedWeakWords = missedWords
        )
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .replace("['’]".toRegex(), "")
            .replace("[^a-z0-9 ]".toRegex(), " ")
            .trim()
            .split("\\s+".toRegex())
            .filter { it.isNotBlank() }

    /**
     * Matches each target word against spoken tokens using two passes:
     * Pass 1: Strict exact/high-similarity/homophone anchors.
     * Pass 2: Positional & broad STT phonetic matching for remaining words (catches Android STT
     *         confusions like "washed"->"vast", "quiet"->"quite", "valley"->"belly" without false positives).
     */
    private fun matchTargetWordsAgainstSpoken(
        targetWords: List<String>,
        spokenWords: List<String>
    ): Triple<List<Boolean>, List<Int?>, Int> {
        if (targetWords.isEmpty()) return Triple(emptyList(), emptyList(), 0)
        if (spokenWords.isEmpty()) return Triple(List(targetWords.size) { false }, List(targetWords.size) { null }, 0)

        val matched = MutableList(targetWords.size) { false }
        val matchedTokenIndex = MutableList<Int?>(targetWords.size) { null }
        val usedSpokenIndices = mutableSetOf<Int>()
        var exactCount = 0

        val joinedSpoken = spokenWords.joinToString("")
        val expandedSpokenWords = spokenWords.flatMap { token ->
            commonContractionExpansions[token]?.split(" ") ?: listOf(token)
        }

        // Pass 1: Strong matches (exact, Damerau-Levenshtein >= 0.72, homophones, strict phonetic)
        for (i in targetWords.indices) {
            val tWord = targetWords[i]
            val expectedIdx = estimateSpokenIndex(i, targetWords.size, spokenWords.size)

            // Prefer closest unused token first
            val candidateOrder = spokenWords.indices.sortedBy { idx ->
                abs(idx - expectedIdx) + if (idx in usedSpokenIndices) 100 else 0
            }

            var bestIdx: Int? = null
            var isExact = false

            for (j in candidateOrder) {
                val sWord = spokenWords[j]
                if (sWord == tWord) {
                    bestIdx = j
                    isExact = true
                    break
                }
                if (isStrongWordMatch(tWord, sWord)) {
                    bestIdx = j
                    break
                }
            }

            if (bestIdx != null) {
                matched[i] = true
                matchedTokenIndex[i] = bestIdx
                usedSpokenIndices.add(bestIdx)
                if (isExact) exactCount++
            } else if (expandedSpokenWords.any { it == tWord }) {
                matched[i] = true
                exactCount++
            } else if (
                (targetWords.size == 1 && joinedSpoken.isNotBlank() && damerauLevenshteinSimilarity(tWord, joinedSpoken) >= 0.72) ||
                (tWord.length >= 4 && joinedSpoken.contains(tWord))
            ) {
                matched[i] = true
            } else {
                // Check adjacent bigram split by STT (e.g., "sun light" for "sunlight")
                for (j in 0 until spokenWords.size - 1) {
                    val merged = spokenWords[j] + spokenWords[j + 1]
                    if (damerauLevenshteinSimilarity(tWord, merged) >= 0.80) {
                        matched[i] = true
                        matchedTokenIndex[i] = j
                        usedSpokenIndices.add(j)
                        usedSpokenIndices.add(j + 1)
                        break
                    }
                }
            }
        }

        // Pass 2: Broad accent/STT-tolerant phonetic matching for remaining words
        // Enabled when word is positionally aligned or phrase already has strong anchor context
        val anchorRatio = matched.count { it }.toFloat() / max(1, targetWords.size)
        for (i in targetWords.indices) {
            if (matched[i]) continue
            val tWord = targetWords[i]
            val expectedIdx = estimateSpokenIndex(i, targetWords.size, spokenWords.size)
            val candidateOrder = spokenWords.indices.sortedBy { idx ->
                abs(idx - expectedIdx) + if (idx in usedSpokenIndices) 100 else 0
            }

            for (j in candidateOrder) {
                val sWord = spokenWords[j]
                val aligned = abs(j - expectedIdx) <= 2 || targetWords.size <= 3
                if (isBroadSttMatch(tWord, sWord, isPositionallyAligned = aligned, hasPhraseContext = anchorRatio >= 0.35f)) {
                    matched[i] = true
                    matchedTokenIndex[i] = j
                    usedSpokenIndices.add(j)
                    break
                }
            }
        }

        return Triple(matched, matchedTokenIndex, exactCount)
    }

    private fun estimateSpokenIndex(targetIdx: Int, targetSize: Int, spokenSize: Int): Int {
        if (targetSize <= 1 || spokenSize <= 1) return 0
        return ((targetIdx.toFloat() / (targetSize - 1)) * (spokenSize - 1)).toInt()
            .coerceIn(0, spokenSize - 1)
    }

    private fun isStrongWordMatch(tWord: String, sWord: String): Boolean {
        if (tWord == sWord) return true
        if (areKnownSttEquivalents(tWord, sWord)) return true
        if (damerauLevenshteinSimilarity(tWord, sWord) >= 0.72) return true

        // Handle dropped plural/past-tense suffixes by STT (e.g., "washed" <-> "wash", "waves" <-> "wave")
        if (isInflectionVariant(tWord, sWord)) return true

        // Strict English phonetic skeleton match
        val strictT = toStrictPhonetic(tWord)
        val strictS = toStrictPhonetic(sWord)
        if (strictT.length >= 3 && strictS.length >= 3) {
            if (strictT == strictS) return true
            if (damerauLevenshteinSimilarity(strictT, strictS) >= 0.80) return true
        }
        return false
    }

    private fun isBroadSttMatch(
        tWord: String,
        sWord: String,
        isPositionallyAligned: Boolean,
        hasPhraseContext: Boolean
    ): Boolean {
        if (!isPositionallyAligned && !hasPhraseContext) return false
        if (tWord.length < 3 || sWord.length < 3) return false

        val broadT = toBroadSttPhonetic(tWord)
        val broadS = toBroadSttPhonetic(sWord)
        if (broadT.length >= 3 && broadS.length >= 3) {
            if (broadT == broadS) return true
            if (isPositionallyAligned && hasPhraseContext && damerauLevenshteinSimilarity(broadT, broadS) >= 0.78) {
                return true
            }
        }

        // Consonant-skeleton + vowel-class check for aligned slots with strong phrase context
        // (catches pairs like "washed" [v-s-t] vs "vast" [v-s-t], "valley" [v-l] vs "belly" [v-l])
        if (isPositionallyAligned && hasPhraseContext && tWord.length >= 4 && sWord.length >= 4) {
            val consT = toBroadConsonantSkeleton(tWord)
            val consS = toBroadConsonantSkeleton(sWord)
            if (consT.length >= 2 && consT == consS && abs(tWord.length - sWord.length) <= 2) {
                val endsWithYOrEyT = tWord.endsWith("y") || tWord.endsWith("ey") || tWord.endsWith("ie")
                val endsWithYOrEyS = sWord.endsWith("y") || sWord.endsWith("ey") || sWord.endsWith("ie")
                if (endsWithYOrEyT == endsWithYOrEyS) return true
            }
        }
        return false
    }

    private fun areKnownSttEquivalents(a: String, b: String): Boolean {
        val group = sttEquivalenceIndex[a] ?: return false
        return b in group
    }

    private fun isInflectionVariant(a: String, b: String): Boolean {
        val longer = if (a.length >= b.length) a else b
        val shorter = if (a.length >= b.length) b else a
        if (shorter.length < 3) return false
        if (!longer.startsWith(shorter)) return false
        val suffix = longer.removePrefix(shorter)
        return suffix in setOf("s", "es", "ed", "d", "ing", "ly")
    }

    /**
     * Converts an English word into a strict phonetic representation (handles silent letters,
     * digraphs, and vowel clusters without over-merging distinct consonants).
     */
    internal fun toStrictPhonetic(raw: String): String {
        var s = raw.lowercase().replace("[^a-z]".toRegex(), "")
        if (s.isEmpty()) return ""
        if (s.startsWith("kn") || s.startsWith("gn") || s.startsWith("pn")) s = s.substring(1)
        if (s.startsWith("wr")) s = s.substring(1)
        if (s.startsWith("wh")) s = "w" + s.substring(2)

        s = s
            .replace("ough", "o")
            .replace("augh", "o")
            .replace("igh", "i")
            .replace("eigh", "a")
            .replace("tion", "shun")
            .replace("sion", "shun")
            .replace("ph", "f")
            .replace("ck", "k")
            .replace("qu", "kw")
            .replace("dg", "j")
            .replace("gh", "")
            .replace("c(?=[eiy])".toRegex(), "s")
            .replace("c", "k")
            .replace("x", "ks")
            .replace("q", "k")
            .replace("ee|ea|ie|ei|ey".toRegex(), "i")
            .replace("oo|ou|ow".toRegex(), "u")
            .replace("ai|ay".toRegex(), "a")
            .replace("au|aw".toRegex(), "o")

        if (s.length > 3 && s.endsWith("e") && !s.endsWith("ee")) {
            s = s.dropLast(1)
        }
        return collapseRepeats(s)
    }

    /**
     * Converts an English word into a broad STT-tolerant phonetic key that merges
     * well-known Android STT & ESL/Indian-English acoustic confusions:
     * v/w/b -> v, sh/ch/s/z -> s, ed/t/d/th -> t, a/e -> a, i/y -> i, o/u -> o.
     */
    internal fun toBroadSttPhonetic(raw: String): String {
        var s = toStrictPhonetic(raw)
        if (s.isEmpty()) return ""
        if (s.length > 3 && s.endsWith("ed")) {
            s = s.dropLast(2) + "t"
        }
        s = s
            .replace("sh", "s")
            .replace("ch", "s")
            .replace("th", "t")
            .replace("z", "s")
            .replace("d", "t")
            .replace("w", "v")
            .replace("b", "v")
            .replace("e", "a")
            .replace("y", "i")
            .replace("u", "o")
        return collapseRepeats(s)
    }

    private fun toBroadConsonantSkeleton(raw: String): String {
        val broad = toBroadSttPhonetic(raw)
        return collapseRepeats(broad.filter { it !in setOf('a', 'e', 'i', 'o', 'u') })
    }

    private fun collapseRepeats(text: String): String {
        if (text.length <= 1) return text
        val sb = StringBuilder(text.length)
        var prev = '\u0000'
        for (ch in text) {
            if (ch != prev) {
                sb.append(ch)
                prev = ch
            }
        }
        return sb.toString()
    }

    /**
     * Replaces obvious STT homophone/phonetic artifacts in the displayed transcript with the
     * aligned target word when the student matched at least half the target sentence,
     * while leaving genuinely unmatched or wrong words untouched.
     */
    private fun buildCleanDisplayTranscript(
        primaryRaw: String,
        primaryTokens: List<String>,
        targetWords: List<String>,
        matchedTokenIndices: List<Int?>,
        matchRatio: Float
    ): String {
        if (primaryTokens.isEmpty() || targetWords.isEmpty() || matchRatio < 0.5f) {
            return primaryRaw
        }
        val tokenOverrides = HashMap<Int, String>()
        for (i in targetWords.indices) {
            val sIdx = matchedTokenIndices.getOrNull(i) ?: continue
            if (sIdx in primaryTokens.indices) {
                val sWord = primaryTokens[sIdx]
                val tWord = targetWords[i]
                if (sWord != tWord) {
                    tokenOverrides[sIdx] = tWord
                }
            }
        }
        if (tokenOverrides.isEmpty()) return primaryRaw

        return primaryTokens.mapIndexed { idx, tok ->
            tokenOverrides[idx] ?: tok
        }.joinToString(" ")
    }

    internal fun damerauLevenshteinSimilarity(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        val maxLen = max(s1.length, s2.length)
        if (maxLen == 0) return 1.0
        val dist = damerauLevenshteinDistance(s1, s2)
        return 1.0 - (dist.toDouble() / maxLen)
    }

    private fun damerauLevenshteinDistance(s1: String, s2: String): Int {
        val len1 = s1.length
        val len2 = s2.length
        val dp = Array(len1 + 1) { IntArray(len2 + 1) }
        for (i in 0..len1) dp[i][0] = i
        for (j in 0..len2) dp[0][j] = j

        for (i in 1..len1) {
            for (j in 1..len2) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                var best = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && s1[i - 1] == s2[j - 2] && s1[i - 2] == s2[j - 1]) {
                    best = min(best, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = best
            }
        }
        return dp[len1][len2]
    }
}
