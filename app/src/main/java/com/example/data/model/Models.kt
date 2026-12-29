package com.example.data.model

enum class Role {
    STUDENT,
    TEACHER,
    ADMIN
}

enum class LearningLevel(val displayName: String, val cefr: String) {
    BEGINNER("Beginner", "A1"),
    ELEMENTARY("Elementary", "A2"),
    PRE_INTERMEDIATE("Pre-Intermediate", "B1"),
    INTERMEDIATE("Intermediate", "B2"),
    UPPER_INTERMEDIATE("Upper-Intermediate", "C1"),
    ADVANCED("Advanced", "C2")
}

object AcademicClasses {
    val DEFAULT_CLASSES = listOf(
        "Class 6",
        "Class 7",
        "Class 8",
        "Class 9",
        "Class 10",
        "Class 11",
        "Class 12"
    )
    val ALL_CLASSES: List<String> get() = DEFAULT_CLASSES
    val ASSIGNMENT_TARGETS: List<String> get() = listOf("All Classes") + DEFAULT_CLASSES
    const val DEFAULT_CLASS = "Class 10"

    private val FIRST_NUMBER_REGEX = Regex("^(.*?)(\\d+)(.*)$")

    /**
     * Sorts academic classes serially in natural numeric order
     * (e.g. "Class 5", "Class 6", "Class 7", "Class 8", "Class 10", "Class 10 A"),
     * with unnumbered custom batch names sorted alphabetically after numbered classes.
     */
    fun sortClasses(classes: Collection<String>): List<String> {
        val seenLower = mutableSetOf<String>()
        val deduped = mutableListOf<String>()
        for (raw in classes) {
            val clean = raw.trim().replace(Regex("\\s+"), " ")
            if (clean.isEmpty()) continue
            val key = clean.lowercase()
            if (seenLower.add(key)) {
                deduped.add(clean)
            }
        }
        return deduped.sortedWith(
            Comparator { a, b ->
                val ma = FIRST_NUMBER_REGEX.matchEntire(a)
                val mb = FIRST_NUMBER_REGEX.matchEntire(b)
                when {
                    ma != null && mb != null -> {
                        val prefixCmp = ma.groupValues[1].trim().lowercase()
                            .compareTo(mb.groupValues[1].trim().lowercase())
                        if (prefixCmp != 0) return@Comparator prefixCmp
                        val numA = ma.groupValues[2].toLongOrNull() ?: Long.MAX_VALUE
                        val numB = mb.groupValues[2].toLongOrNull() ?: Long.MAX_VALUE
                        val numCmp = numA.compareTo(numB)
                        if (numCmp != 0) return@Comparator numCmp
                        ma.groupValues[3].trim().lowercase()
                            .compareTo(mb.groupValues[3].trim().lowercase())
                    }
                    ma != null -> -1
                    mb != null -> 1
                    else -> a.lowercase().compareTo(b.lowercase())
                }
            }
        )
    }
}

data class User(
    val id: String,
    val name: String,
    val email: String,
    val role: Role,
    val avatarEmoji: String = "🦉",
    val batch: String = AcademicClasses.DEFAULT_CLASS,
    val isActive: Boolean = true,
    val joinedDate: String = "Nov 2026",
    val securityPin: String = ""
) {
    val studentClass: String get() = batch
}

data class StudentProfile(
    val userId: String,
    val currentLevel: LearningLevel = LearningLevel.BEGINNER,
    val streakDays: Int = 7,
    val xpPoints: Int = 1420,
    val coins: Int = 380,
    val league: String = "Gold League",
    val overallScore: Int = 84, // 0 - 100
    val speakingScore: Int = 82,
    val pronunciationScore: Int = 85,
    val fluencyScore: Int = 78,
    val grammarScore: Int = 88,
    val vocabularyScore: Int = 86,
    val listeningScore: Int = 90,
    val readingScore: Int = 85,
    val completedStagesCount: Int = 14,
    val speakingPracticeMinutes: Int = 165,
    val lastPracticeDate: String = ""
) {
    // Unlimited dynamic level (Level 1, 2, 3, ..., N with no upper cap) based on XP & stages cleared
    val activityLevel: Int
        get() {
            val levelFromXp = when {
                xpPoints < 250 -> 1
                xpPoints < 800 -> 2
                xpPoints < 1500 -> 3
                xpPoints < 2500 -> 4
                xpPoints < 4000 -> 5
                else -> 6 + ((xpPoints - 4000) / 1500)
            }
            val levelFromStages = when {
                completedStagesCount < 2 -> 1
                completedStagesCount < 7 -> 2
                completedStagesCount < 12 -> 3
                completedStagesCount < 20 -> 4
                completedStagesCount < 30 -> 5
                else -> 6 + ((completedStagesCount - 30) / 10)
            }
            return maxOf(levelFromXp, levelFromStages)
        }

    val activityLevelName: String
        get() = "Level $activityLevel"

    val currentLevelMinXp: Int
        get() = xpThresholdForLevel(activityLevel)

    val nextLevelMinXp: Int
        get() = xpThresholdForLevel(activityLevel + 1)

    val xpNeededForNextLevel: Int
        get() = (nextLevelMinXp - xpPoints).coerceAtLeast(0)

    val levelProgressFraction: Float
        get() {
            val span = (nextLevelMinXp - currentLevelMinXp).coerceAtLeast(1)
            return ((xpPoints - currentLevelMinXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }

    companion object {
        fun xpThresholdForLevel(level: Int): Int = when {
            level <= 1 -> 0
            level == 2 -> 250
            level == 3 -> 800
            level == 4 -> 1500
            level == 5 -> 2500
            level == 6 -> 4000
            else -> 4000 + (level - 6) * 1500
        }

        fun formatXpThreshold(xp: Int): String = when {
            xp == 0 -> "0 XP"
            xp < 1000 -> "${xp} XP"
            xp % 1000 == 0 -> "${xp / 1000}k XP"
            else -> "${String.format("%.1f", xp / 1000.0)}k XP"
        }
    }
}

data class World(
    val id: Int,
    val name: String,
    val description: String,
    val themeColorHex: Long,
    val iconEmoji: String,
    val totalStages: Int,
    val completedStages: Int,
    val isUnlocked: Boolean
)

enum class StageType {
    SPEAKING,
    VOCABULARY,
    GRAMMAR,
    PRONUNCIATION,
    LISTENING,
    STORY,
    CHALLENGE
}

data class LessonStage(
    val id: String,
    val worldId: Int,
    val stageNumber: Int,
    val title: String,
    val topicDescription: String,
    val type: StageType,
    val xpReward: Int = 50,
    val coinReward: Int = 15,
    val stars: Int = 0, // 0 to 3
    val isUnlocked: Boolean = false,
    val isCompleted: Boolean = false
)

data class SpeakingEvaluation(
    val spokenText: String,
    val expectedText: String? = null,
    val overallScore: Int,
    val pronunciationScore: Int,
    val fluencyScore: Int,
    val grammarScore: Int,
    val vocabularyScore: Int,
    val feedback: String,
    val suggestedImprovement: String,
    val phonemeAccuracy: List<Pair<String, Boolean>> = emptyList(),
    val isAiEvaluated: Boolean = false,
    val aiModelUsed: String = "",
    val aiCoachResponse: String? = null,
    val cefrLevel: String = "",
    val detectedWeakWords: List<String> = emptyList(),
    val followUpQuestion: String? = null,
    val hint: String? = null,
    val exampleAnswers: List<String> = emptyList(),
    val correctedSentence: String? = null,
    val naturalExpression: String? = null,
    val isSessionSummary: Boolean = false,
    val improvementSuggestions: List<String> = emptyList(),
    val hasGrammarMistake: Boolean = false,
    val grammarExplanation: String? = null
)

data class NovaChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isNova: Boolean,
    val text: String,
    val audioPrompt: String = text,
    val isQuestion: Boolean = false,
    val questionNumber: Int = 1,
    val evaluation: SpeakingEvaluation? = null,
    val hint: String? = null,
    val exampleAnswers: List<String> = emptyList(),
    val attachmentLabel: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class NovaGeminiChatSession(
    val id: String,
    val title: String,
    val mode: String = "General AI",
    val previewText: String = "",
    val messageCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

data class DialogueTurn(
    val speaker: String, // "AI" or "USER"
    val text: String,
    val expectedKeywords: List<String> = emptyList(),
    val sampleAudioPrompt: String = text
)

data class RoleplayScenario(
    val id: String,
    val title: String,
    val situation: String,
    val partnerRole: String,
    val userRole: String,
    val difficulty: String,
    val emoji: String,
    val turns: List<DialogueTurn>
)

data class SpeakingPrompt(
    val id: String,
    val title: String,
    val category: String, // Daily, Business, Travel, Story, Hobbies, College, Technology, Culture
    val question: String,
    val followUpTip: String,
    val recommendedKeywords: List<String>,
    val minSpeakingSeconds: Int = 20,
    val emoji: String = "💬",
    val difficultyLevel: String = "Intermediate", // Beginner, Intermediate, Advanced
    val createdBy: String = "Faculty",
    val milestoneTurns: Int = 0, // 0 = follow global teacher milestone target
    val weekNumber: Int = 1
)

data class SpeakingWeek(
    val weekNumber: Int,
    val title: String,
    val subtitle: String = "Tap any topic to speak with Nova AI Coach",
    val sectionLabel: String = "SECTION $weekNumber",
    val createdBy: String = "Faculty"
)

data class PronunciationDrill(
    val id: String,
    val wordOrSentence: String,
    val ipaPhonetic: String,
    val audioFocus: String, // e.g. "th-sound", "silent letters"
    val difficulty: String,
    val tips: String
)

data class VocabularyWord(
    val id: String,
    val word: String,
    val phonetic: String,
    val partOfSpeech: String,
    val meaning: String,
    val exampleSentence: String,
    val category: String,
    val synonyms: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val isMastered: Boolean = false,
    val assameseMeaning: String = "",
    val assameseTransliteration: String = "",
    val syllables: String = "",
    val coachingTip: String = "",
    val addedByTeacher: String = ""
)

data class QuizQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class GrammarTopic(
    val id: String,
    val title: String,
    val level: LearningLevel,
    val category: String,
    val explanation: String,
    val rules: List<String>,
    val exampleSentences: List<Pair<String, String>>, // Correct vs Common Mistake
    val questions: List<QuizQuestion>
)

data class Assignment(
    val id: String,
    val title: String,
    val teacherName: String,
    val batch: String = AcademicClasses.DEFAULT_CLASS,
    val dueDate: String,
    val instructions: String,
    val topicType: String,
    val maxPoints: Int = 100,
    val submissionsCount: Int = 18,
    val totalAssigned: Int = 24
) {
    val targetClass: String get() = batch
}

data class StudentSubmission(
    val id: String,
    val assignmentId: String,
    val studentName: String,
    val studentAvatar: String,
    val audioDurationSeconds: Int,
    val studentTranscript: String,
    val submittedDate: String,
    val score: Int? = null,
    val teacherFeedback: String? = null,
    val status: String = "PENDING" // "PENDING" or "GRADED"
)

// --- MCQ & Written Online Examination & Certificate Models ---
enum class ExamQuestionType {
    MCQ,
    LONG_ANSWER
}

data class ExamQuestion(
    val id: String,
    val question: String,
    val options: List<String> = emptyList(), // 4 options (A..D) for MCQ; empty for LONG_ANSWER
    val correctOptionIndex: Int = 0, // 0 to 3 for MCQ
    val marks: Int = 5,
    val explanation: String = "",
    val questionType: ExamQuestionType = ExamQuestionType.MCQ,
    val expectedAnswer: String = "" // Optional sample/reference answer for LONG_ANSWER
)

data class Exam(
    val id: String,
    val title: String,
    val description: String,
    val teacherName: String,
    val targetClass: String = AcademicClasses.DEFAULT_CLASS, // e.g. "Class 10" or "All Classes"
    val subjectCategory: String = "English Grammar", // "English Grammar", "Phonetics & Pronunciation", "Vocabulary & Idioms", "Spoken English & Fluency"
    val durationMinutes: Int = 15, // Selected exam time limit in minutes
    val totalMarks: Int = 50,
    val passingPercentage: Int = 60, // e.g. 60%
    val questions: List<ExamQuestion> = emptyList(),
    val createdAt: String = "Nov 2026",
    val dueDate: String = "Tomorrow, 6 PM",
    val isPublished: Boolean = true,
    val availableFromMillis: Long = 0L, // 0L = Available immediately
    val availableUntilMillis: Long = 0L, // 0L = No deadline (always open)
    val autoDeclareResults: Boolean = true, // true = Instant Auto Results; false = Manual declaration by Admin/Teacher
    val resultsDeclared: Boolean = true, // When autoDeclareResults is false, stays false until Admin/Teacher declares results
    val resultsDeclaredAtMillis: Long = 0L // Timestamp when results were manually declared (0L if undeclared/auto)
) {
    val questionsCount: Int get() = questions.size
    val mcqCount: Int get() = questions.count { it.questionType == ExamQuestionType.MCQ }
    val longQuestionCount: Int get() = questions.count { it.questionType == ExamQuestionType.LONG_ANSWER }
    val hasLongQuestions: Boolean get() = questions.any { it.questionType == ExamQuestionType.LONG_ANSWER }
    val questionBreakdownLabel: String
        get() = when {
            longQuestionCount == 0 -> "$questionsCount MCQs"
            mcqCount == 0 -> "$questionsCount Written"
            else -> "$mcqCount MCQ + $longQuestionCount Written"
        }
    val passingMarks: Int get() = (totalMarks * passingPercentage) / 100
    val hasTimeWindow: Boolean get() = availableFromMillis > 0L || availableUntilMillis > 0L
    val isManualResultMode: Boolean get() = !autoDeclareResults
    val areResultsVisibleToStudents: Boolean get() = autoDeclareResults || resultsDeclared

    fun isBeforeStartAt(nowMillis: Long): Boolean =
        availableFromMillis > 0L && nowMillis < availableFromMillis

    fun isExpiredAt(nowMillis: Long): Boolean =
        availableUntilMillis > 0L && nowMillis > availableUntilMillis

    fun isOpenForStudentAt(nowMillis: Long): Boolean =
        isPublished && !isBeforeStartAt(nowMillis) && !isExpiredAt(nowMillis)
}

data class ExamSubmission(
    val id: String,
    val examId: String,
    val examTitle: String,
    val studentId: String,
    val studentName: String,
    val studentClass: String,
    val studentAvatar: String = "🎓",
    val selectedAnswers: Map<String, Int> = emptyMap(), // questionId -> selectedOptionIndex (0..3)
    val writtenAnswers: Map<String, String> = emptyMap(), // questionId -> student's written answer
    val longAnswerScores: Map<String, Int> = emptyMap(), // questionId -> marks awarded by teacher
    val gradingStatus: String = "AUTO_GRADED", // "AUTO_GRADED", "PENDING_REVIEW", "GRADED"
    val teacherFeedback: String = "",
    val scoreObtained: Int,
    val totalMarks: Int,
    val percentage: Int,
    val isPassed: Boolean,
    val grade: String, // "A+", "A", "B+", "B", "C", "D", "F"
    val performanceTitle: String = "Academic Distinction", // "Outstanding Distinction", "Distinction", "Merit", "Satisfactory"
    val timeTakenSeconds: Int = 0,
    val completedAt: String = "Today",
    val certificateId: String = "SPK-EXM-2026-0000"
) {
    val displayGrade: String
        get() = normalizeGrade(grade, percentage, isPassed)

    val displayPerformanceTitle: String
        get() = if (isPassed && (performanceTitle.isBlank() || performanceTitle.equals("Course Completion", ignoreCase = true))) {
            "Passing Grade"
        } else {
            performanceTitle.ifBlank { if (isPassed) "Passing Grade" else "Course Completion" }
        }

    companion object {
        fun normalizeGrade(rawGrade: String, percentage: Int = -1, isPassed: Boolean = false): String {
            val trimmed = rawGrade.trim()
            if (trimmed.equals("O", ignoreCase = true) || trimmed == "0") {
                return "A+"
            }
            if (trimmed.equals("F", ignoreCase = true) && isPassed) {
                return "D"
            }
            if (trimmed.isNotBlank()) return trimmed
            return when {
                percentage >= 90 -> "A+"
                percentage >= 80 -> "A"
                percentage >= 70 -> "B+"
                percentage >= 60 -> "B"
                percentage >= 50 -> "C"
                percentage >= 40 -> "D"
                isPassed -> "D"
                else -> "F"
            }
        }
    }
}


data class LiveClassSession(
    val id: String,
    val title: String,
    val instructorName: String,
    val scheduledTime: String,
    val durationMin: Int,
    val topicDescription: String,
    val status: String, // "LIVE", "UPCOMING", "COMPLETED"
    val participantsCount: Int
)

data class AnnouncementItem(
    val id: String,
    val title: String,
    val message: String,
    val sender: String,
    val timestamp: String,
    val isUrgent: Boolean = false
)

data class LeaderboardUser(
    val rank: Int,
    val name: String,
    val avatarEmoji: String,
    val xp: Int,
    val streak: Int,
    val league: String,
    val isCurrentUser: Boolean = false,
    val studentClass: String = AcademicClasses.DEFAULT_CLASS,
    val studentId: String = "",
    val cefrLevel: String = "A2"
)

data class AchievementBadge(
    val id: String,
    val title: String,
    val description: String,
    val iconEmoji: String,
    val isUnlocked: Boolean,
    val progress: Float = 1.0f // 0.0 to 1.0
)

// Comprehensive student management profile for Admin & Teacher
data class StudentManagementInfo(
    val id: String,
    val name: String,
    val email: String,
    val avatarEmoji: String = "🎓",
    val batch: String = AcademicClasses.DEFAULT_CLASS,
    val level: LearningLevel = LearningLevel.ELEMENTARY,
    val isActive: Boolean = true,
    val speakingScore: Int = 82,
    val pronunciationScore: Int = 85,
    val fluencyScore: Int = 79,
    val grammarScore: Int = 88,
    val vocabularyScore: Int = 86,
    val listeningScore: Int = 90,
    val streakDays: Int = 7,
    val xpPoints: Int = 1450,
    val joinedDate: String = "Nov 2026",
    val teacherNotes: String = "Dedicated learner. Shows high enthusiasm in live speaking roleplays.",
    val securityPin: String = "1234"
) {
    val studentClass: String get() = batch
}

// Dynamic Game Content Models
enum class VocabularyActivityType(
    val title: String,
    val emoji: String,
    val subtitle: String
) {
    PICTURE_MATCHING("Picture Matching", "🖼️", "Match words with visual scenes & icons"),
    MEANING_MATCHING("Meaning Matching", "📖", "Connect English words to accurate meanings"),
    SYNONYMS("Synonyms", "🔁", "Find words with the same or similar meaning"),
    OPPOSITE_WORDS("Opposite Words", "⚖️", "Match words with their exact antonyms"),
    ANTONYMS("Antonyms", "🆚", "Master contrasting words & exact antonyms"),
    WORD_SCRAMBLE("Word Scramble", "🔀", "Unscramble letter tiles to form the word");

    companion object {
        fun fromName(raw: String?): VocabularyActivityType =
            values().firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MEANING_MATCHING
    }
}

data class WordMatchChallenge(
    val id: String,
    val word: String,
    val definition: String,
    val category: String = "General",
    val createdBy: String = "System",
    val activityType: String = VocabularyActivityType.MEANING_MATCHING.name,
    val pictureEmoji: String = "✨",
    val synonym: String = "",
    val antonym: String = "",
    val distractors: List<String> = emptyList(),
    val scrambleHint: String = ""
)

data class VocabularyModeConfig(
    val activityType: VocabularyActivityType,
    val title: String = activityType.title,
    val subtitle: String = activityType.subtitle,
    val xpReward: Int = 50,
    val questionsPerRound: Int = 10,
    val isEnabled: Boolean = true
)

data class VocabularyChallengeProgress(
    val completedModes: Set<String> = emptySet(),
    val totalRoundsPlayed: Int = 0,
    val totalXpEarned: Int = 0,
    val bestAccuracyPercent: Int = 0
)

data class MissingLettersChallenge(
    val id: String,
    val fullWord: String,
    val hint: String,
    val missingIndices: List<Int>,
    val category: String = "General",
    val createdBy: String = "System",
    val xpReward: Int = 40,
    val coinReward: Int = 15
)

data class SentenceBuilderPack(
    val id: String,
    val title: String,
    val description: String = "Build grammatically correct sentences.",
    val difficulty: String = "Easy", // "Easy", "Medium", "Hard"
    val xpReward: Int = 40,
    val createdBy: String = "System"
)

data class SentenceBuilderChallenge(
    val id: String,
    val targetSentence: String,
    val hint: String = "Form a grammatically correct sentence",
    val assameseTranslation: String = "",
    val createdBy: String = "System",
    val packId: String = "sb_pack_easy"
)

data class ListenChooseChallenge(
    val id: String,
    val audioScript: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val createdBy: String = "System",
    val xpReward: Int = 40,
    val coinReward: Int = 15
)

data class PronunciationBattleChallenge(
    val id: String,
    val challengeSentence: String,
    val targetPhonemeFocus: String,
    val difficulty: String = "Medium",
    val passingScore: Int = 80,
    val createdBy: String = "System",
    val xpReward: Int = 60,
    val coinReward: Int = 20
)

data class FastVocabularyPack(
    val id: String,
    val title: String,
    val description: String = "Think fast & pick the right meaning!",
    val themeStyle: String = "Easy", // "Easy", "Medium", "Hard", "Mixed"
    val durationSeconds: Int = 60,
    val xpReward: Int = 40,
    val createdBy: String = "System"
)

data class FastVocabularyChallenge(
    val id: String,
    val word: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val createdBy: String = "System",
    val packId: String = "fv_pack_easy"
)

data class FastVocabularyProgress(
    val playedPackIds: Set<String> = emptySet(),
    val totalXpEarned: Int = 0,
    val bestScorePercent: Int = 0
)

data class GrammarChallengePack(
    val id: String,
    val title: String,
    val description: String = "Test your grammar skills with fun quizzes!",
    val themeStyle: String = "Tenses", // "Tenses", "Narration", "Determiners", "Prepositions"
    val xpReward: Int = 40,
    val createdBy: String = "System"
)

data class GrammarChallengeQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val category: String = "Tenses",
    val createdBy: String = "System",
    val packId: String = "gc_pack_tenses"
)

data class SupabaseGameChallenge(
    val id: String,
    val type: String,
    val titleOrWord: String,
    val hintOrMeaning: String = "",
    val category: String = "General",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val extraData: String = "",
    val createdBy: String = "Faculty"
)

data class PictureVocabChallenge(
    val id: String,
    val emoji: String,
    val word: String,
    val phonetic: String,
    val clue: String,
    val options: List<String>,
    val createdBy: String = "System",
    val xpReward: Int = 40,
    val coinReward: Int = 15
)

data class ClassTransitionRecap(
    val studentId: String,
    val studentName: String,
    val previousClass: String,
    val newClass: String,
    val xpPoints: Int = 0,
    val coins: Int = 0,
    val streakDays: Int = 0,
    val speakingScore: Int = 0,
    val pronunciationScore: Int = 0,
    val fluencyScore: Int = 0,
    val grammarScore: Int = 0,
    val vocabularyScore: Int = 0,
    val examsCompleted: Int = 0,
    val averageExamPercent: Int = 0,
    val vocabMastered: Int = 0,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class MaintenanceModeConfig(
    val enabled: Boolean = false,
    val message: String = "Our app is currently under maintenance to bring you a better experience.",
    val subMessage: String = "Please check back later.",
    val estimatedTime: String = "Soon",
    val updatedBy: String = "",
    val updatedAtMillis: Long = 0L
)

data class DailyMissionSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val target: Int,
    val xpReward: Int,
    val coinReward: Int
)

data class DailyMissionState(
    val date: String = "",
    val battleWins: Int = 0,
    val gameRounds: Int = 0,
    val speakingTurns: Int = 0,
    val claimedMissionIds: Set<String> = emptySet(),
    val chestClaimed: Boolean = false
) {
    fun progressFor(missionId: String): Int = when (missionId) {
        "battle_wins" -> battleWins
        "game_rounds" -> gameRounds
        "speaking_turns" -> speakingTurns
        else -> 0
    }
}

data class TeacherKudos(
    val id: String,
    val studentId: String,
    val studentName: String,
    val studentEmail: String = "",
    val sticker: String,
    val emoji: String,
    val message: String,
    val senderName: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class WordOfTheDay(
    val word: String,
    val phonetic: String,
    val partOfSpeech: String,
    val meaning: String,
    val exampleSentence: String
)

object EngagementCatalog {
    const val STREAK_FREEZE_COST_COINS = 150
    const val DAILY_CHEST_XP = 60
    const val DAILY_CHEST_COINS = 25
    const val WORD_OF_DAY_XP = 15
    const val WORD_OF_DAY_COINS = 5

    val DAILY_MISSION_SPECS = listOf(
        DailyMissionSpec(
            id = "battle_wins",
            title = "Win 2 Pronunciation Battles",
            subtitle = "Hit the target accuracy using your voice",
            emoji = "🎤",
            target = 2,
            xpReward = 40,
            coinReward = 15
        ),
        DailyMissionSpec(
            id = "game_rounds",
            title = "Complete 1 Game Round",
            subtitle = "Finish any vocabulary or grammar game",
            emoji = "🎮",
            target = 1,
            xpReward = 30,
            coinReward = 10
        ),
        DailyMissionSpec(
            id = "speaking_turns",
            title = "Speak 3 Practice Turns",
            subtitle = "Practice with AI Coach, drills, or battles",
            emoji = "💬",
            target = 3,
            xpReward = 35,
            coinReward = 15
        )
    )

    val STREAK_MILESTONES = listOf(3, 7, 14, 30)

    val KUDOS_PRESETS: List<Triple<String, String, String>> = listOf(
        Triple("🌟", "Most Improved Speaker", "Your confidence and clarity jumped noticeably this week!"),
        Triple("🎤", "Pronunciation Pro", "Crisp, clear pronunciation — keep leading by example!"),
        Triple("💪", "Great Effort Today", "Awesome focus and energy during today's practice!"),
        Triple("🙌", "Top Participation", "Thanks for staying active and helping the class shine!"),
        Triple("📚", "Word Master", "Impressive new vocabulary — keep building your word bank!"),
        Triple("🔥", "Unstoppable Streak", "Consistent daily practice is paying off big time!")
    )

    val WORD_OF_THE_DAY_LIST = listOf(
        WordOfTheDay("Resilient", "/rɪˈzɪl.jənt/", "adjective", "Able to recover quickly from difficulties.", "She stayed resilient even after failing her first speech test."),
        WordOfTheDay("Articulate", "/ɑːrˈtɪk.jə.lət/", "adjective", "Expressing ideas clearly and effectively.", "Our team captain gave an articulate presentation today."),
        WordOfTheDay("Eloquent", "/ˈel.ə.kwənt/", "adjective", "Fluent, persuasive, and graceful in speaking.", "He delivered an eloquent thank-you speech to the class."),
        WordOfTheDay("Curious", "/ˈkjʊr.i.əs/", "adjective", "Eager to know, learn, or discover new things.", "Curious learners ask great questions every single day."),
        WordOfTheDay("Confident", "/ˈkɒn.fɪ.dənt/", "adjective", "Feeling sure about your own ability to succeed.", "Take a deep breath and speak in a calm, confident voice."),
        WordOfTheDay("Persevere", "/ˌpɜːr.səˈvɪr/", "verb", "Keep trying steadily despite challenges.", "If a sound feels tricky, listen again and persevere."),
        WordOfTheDay("Vivid", "/ˈvɪv.ɪd/", "adjective", "Producing clear, bright, memorable images.", "She used vivid words to describe her favorite festival."),
        WordOfTheDay("Momentum", "/moʊˈmen.təm/", "noun", "Growing strength or energy that keeps you moving.", "Playing one round a day builds unstoppable momentum."),
        WordOfTheDay("Encourage", "/ɪnˈkɜːr.ɪdʒ/", "verb", "Give someone support, confidence, or hope.", "Good classmates encourage each other to speak up."),
        WordOfTheDay("Fluency", "/ˈfluː.ən.si/", "noun", "The ability to speak smoothly, easily, and naturally.", "Daily speaking turns steadily improve your fluency."),
        WordOfTheDay("Grateful", "/ˈɡreɪt.fəl/", "adjective", "Feeling thankful and appreciative.", "I am grateful for my teacher's helpful feedback today."),
        WordOfTheDay("Clarity", "/ˈklær.ə.ti/", "noun", "The quality of being easy to understand.", "Slowing down slightly adds clarity to every sentence."),
        WordOfTheDay("Diligent", "/ˈdɪl.ɪ.dʒənt/", "adjective", "Showing steady, careful effort in your work.", "Diligent practice turns hard words into easy ones."),
        WordOfTheDay("Inspire", "/ɪnˈspaɪər/", "verb", "Fill someone with the urge to do something great.", "Your improvement can inspire the whole class to try."),
        WordOfTheDay("Versatile", "/ˈvɜːr.sə.taɪl/", "adjective", "Useful in many different situations.", "'Remarkable' is a versatile word for describing great work."),
        WordOfTheDay("Polite", "/pəˈlaɪt/", "adjective", "Showing good manners and respect toward others.", "Using 'Could you please' makes your request sound polite."),
        WordOfTheDay("Enthusiastic", "/ɪnˌθuː.ziˈæs.tɪk/", "adjective", "Showing intense enjoyment and eager interest.", "The students were enthusiastic about the pronunciation battle."),
        WordOfTheDay("Summarize", "/ˈsʌm.ə.raɪz/", "verb", "Give a short statement of the main points.", "Can you summarize that story in two clear sentences?"),
        WordOfTheDay("Genuine", "/ˈdʒen.ju.ɪn/", "adjective", "Real, honest, and sincere.", "A genuine smile makes every greeting warmer."),
        WordOfTheDay("Courage", "/ˈkɜːr.ɪdʒ/", "noun", "Strength to do something even when you feel nervous.", "It takes courage to speak a new language out loud."),
        WordOfTheDay("Collaborate", "/kəˈlæb.ə.reɪt/", "verb", "Work together with others toward a shared goal.", "Let's collaborate on a short dialogue for Friday's class."),
        WordOfTheDay("Precision", "/prɪˈsɪʒ.ən/", "noun", "The quality of being exact and accurate.", "Stressing the right syllable adds precision to your speech."),
        WordOfTheDay("Harmony", "/ˈhɑːr.mə.ni/", "noun", "Working smoothly together in a pleasing way.", "Good rhythm and tone create natural harmony when speaking."),
        WordOfTheDay("Ambitious", "/æmˈbɪʃ.əs/", "adjective", "Having a strong desire to achieve big goals.", "Setting an ambitious weekly XP goal keeps you focused."),
        WordOfTheDay("Observe", "/əbˈzɜːrv/", "verb", "Notice or watch carefully to learn something.", "Observe how the native speaker pauses between phrases."),
        WordOfTheDay("Brilliant", "/ˈbrɪl.jənt/", "adjective", "Exceptionally clever, bright, or impressive.", "That was a brilliant answer to a tough grammar question."),
        WordOfTheDay("Patience", "/ˈpeɪ.ʃəns/", "noun", "Staying calm while learning or waiting.", "Mastery comes from patience and steady daily effort."),
        WordOfTheDay("Expressive", "/ɪkˈspres.ɪv/", "adjective", "Clearly showing thoughts and feelings.", "Read the line aloud with an expressive, natural tone."),
        WordOfTheDay("Adaptable", "/əˈdæp.tə.bəl/", "adjective", "Able to adjust easily to new situations.", "Adaptable speakers can chat comfortably on any topic."),
        WordOfTheDay("Triumph", "/ˈtraɪ.əmf/", "noun", "A great victory or proud achievement.", "Finishing your 7-day streak is a real triumph!")
    )
}
