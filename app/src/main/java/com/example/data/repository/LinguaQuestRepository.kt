package com.example.data.repository

import com.example.data.local.AppPreferences
import com.example.data.model.*
import com.example.util.AdventureMissionHelper
import com.example.util.DeletedEntityKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class StudentClassChangeResult(
    val classChanged: Boolean,
    val updatedStudent: StudentManagementInfo,
    val clearedSubmissionIds: List<String> = emptyList(),
    val appliedToActivePanel: Boolean = false
)

class LinguaQuestRepository(private val appPreferences: AppPreferences? = null) {

    private val deletedTombstones: MutableSet<String> =
        appPreferences?.getDeletedEntityTombstones()?.toMutableSet() ?: mutableSetOf()

    fun getDeletedTombstones(): Set<String> = synchronized(deletedTombstones) { deletedTombstones.toSet() }

    private fun isTombstoned(key: String): Boolean = synchronized(deletedTombstones) { key in deletedTombstones }

    private fun isStudentTombstoned(id: String, email: String): Boolean {
        val idKey = DeletedEntityKeys.student(id)
        val emailKey = if (email.isNotBlank()) DeletedEntityKeys.studentEmail(email) else ""
        return synchronized(deletedTombstones) {
            idKey in deletedTombstones || (emailKey.isNotBlank() && emailKey in deletedTombstones)
        }
    }

    private fun isTeacherTombstoned(id: String, email: String): Boolean {
        val idKey = DeletedEntityKeys.teacher(id)
        val emailKey = if (email.isNotBlank()) DeletedEntityKeys.teacherEmail(email) else ""
        return synchronized(deletedTombstones) {
            idKey in deletedTombstones || (emailKey.isNotBlank() && emailKey in deletedTombstones)
        }
    }

    fun recordDeletedTombstones(keys: Collection<String>) {
        val clean = keys.map { it.trim() }.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        synchronized(deletedTombstones) {
            deletedTombstones.addAll(clean)
        }
        appPreferences?.addDeletedEntityTombstones(clean)
    }

    fun clearDeletedTombstones(keys: Collection<String>) {
        val clean = keys.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (clean.isEmpty()) return
        synchronized(deletedTombstones) {
            deletedTombstones.removeAll(clean)
        }
        appPreferences?.removeDeletedEntityTombstones(clean)
    }

    // Current logged-in user & role (restores from local preferences if present)
    private val _currentUser = MutableStateFlow(
        appPreferences?.getSavedUser() ?: User(
            id = "std_001",
            name = "Alex Morgan",
            email = "alex.morgan@linguaquest.edu",
            role = Role.STUDENT,
            avatarEmoji = "🦉",
            batch = AcademicClasses.DEFAULT_CLASS,
            securityPin = "1234"
        )
    )
    val currentUser: StateFlow<User> = _currentUser.asStateFlow()

    // Persistent Admin Session tracker (true if logged in as Admin or unlocked by Admin PIN)
    private val _isAdminSession = MutableStateFlow(
        appPreferences?.isAdminSession() ?: (_currentUser.value.role == Role.ADMIN)
    )
    val isAdminSession: StateFlow<Boolean> = _isAdminSession.asStateFlow()

    fun setAdminSession(isAdmin: Boolean) {
        _isAdminSession.value = isAdmin
        appPreferences?.setAdminSession(isAdmin)
    }

    companion object {
        fun getTodayDateString(): String {
            return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        }

        fun getYesterdayDateString(): String {
            return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(System.currentTimeMillis() - 86400000L))
        }

        fun calculateCefrLevel(overallScore: Int): LearningLevel {
            return when {
                overallScore >= 90 -> LearningLevel.ADVANCED          // C2
                overallScore >= 82 -> LearningLevel.UPPER_INTERMEDIATE// C1
                overallScore >= 72 -> LearningLevel.INTERMEDIATE      // B2
                overallScore >= 58 -> LearningLevel.PRE_INTERMEDIATE  // B1
                overallScore >= 45 -> LearningLevel.ELEMENTARY        // A2
                else -> LearningLevel.BEGINNER                         // A1
            }
        }
    }

    // Student Profile
    private val _studentProfile = MutableStateFlow(
        loadInitialProfile()
    )
    val studentProfile: StateFlow<StudentProfile> = _studentProfile.asStateFlow()

    private val _pendingClassRecap = MutableStateFlow<ClassTransitionRecap?>(
        appPreferences?.getSavedUser()
            ?.takeIf { it.role == Role.STUDENT }
            ?.let { appPreferences.getPendingClassRecap(it.id) }
    )
    val pendingClassRecap: StateFlow<ClassTransitionRecap?> = _pendingClassRecap.asStateFlow()

    private val _lastClassRecap = MutableStateFlow<ClassTransitionRecap?>(
        appPreferences?.getSavedUser()
            ?.takeIf { it.role == Role.STUDENT }
            ?.let { appPreferences.getLastClassRecap(it.id) }
    )
    val lastClassRecap: StateFlow<ClassTransitionRecap?> = _lastClassRecap.asStateFlow()

    fun openSavedClassRecap() {
        val saved = _lastClassRecap.value ?: _currentUser.value.id
            .takeIf { it.isNotBlank() }
            ?.let { appPreferences?.getLastClassRecap(it) }
        if (saved != null) {
            _lastClassRecap.value = saved
            _pendingClassRecap.value = saved
        }
    }

    fun dismissPendingClassRecap() {
        val currentRecap = _pendingClassRecap.value
        val activeId = currentRecap?.studentId ?: _currentUser.value.id
        if (activeId.isNotBlank()) {
            appPreferences?.clearPendingClassRecap(activeId)
        }
        _pendingClassRecap.value = null
    }

    private fun loadInitialProfile(): StudentProfile {
        val savedUser = appPreferences?.getSavedUser()
        if (savedUser != null && savedUser.role == Role.STUDENT) {
            val savedProfile = appPreferences.getStudentProfile(savedUser.id)
            if (savedProfile != null) return savedProfile
        }
        return StudentProfile(
            userId = "std_001",
            currentLevel = LearningLevel.INTERMEDIATE,
            streakDays = 7,
            xpPoints = 1450,
            coins = 420,
            league = "Gold League",
            overallScore = 85,
            speakingScore = 82,
            pronunciationScore = 85,
            fluencyScore = 79,
            grammarScore = 88,
            vocabularyScore = 86,
            listeningScore = 90,
            readingScore = 84,
            completedStagesCount = 14,
            speakingPracticeMinutes = 168,
            lastPracticeDate = getTodayDateString()
        )
    }

    // Learning Worlds
    private val _worlds = MutableStateFlow(
        listOf(
            World(1, "English Explorer", "Foundational speaking & daily greetings", 0xFF2563EB, "🧭", 5, 5, true),
            World(2, "Vocabulary Kingdom", "Rich descriptive words & everyday situations", 0xFF8B5CF6, "🏰", 5, 4, true),
            World(3, "Grammar Adventure", "Master past, present & future sentence structures", 0xFF10B981, "🗺️", 5, 3, true),
            World(4, "Pronunciation Planet", "Accent reduction, intonation & phonetics", 0xFFF59E0B, "🪐", 5, 2, true),
            World(5, "Speaking City", "Fluent discussions, debates & professional English", 0xFFFF5733, "🏙️", 5, 0, false),
            World(6, "Fluent Master", "Idioms, nuanced storytelling & native fluency", 0xFF06B6D4, "👑", 5, 0, false)
        )
    )
    val worlds: StateFlow<List<World>> = _worlds.asStateFlow()

    // Stages for World 1 & 2
    private val _stages = MutableStateFlow(
        listOf(
            LessonStage("w1_s1", 1, 1, "Warm-up Greetings", "Say hello & introduce yourself confidently", StageType.SPEAKING, 40, 10, 3, true, true),
            LessonStage("w1_s2", 1, 2, "Essential Words", "Top 20 daily vocabulary & phrases", StageType.VOCABULARY, 40, 10, 3, true, true),
            LessonStage("w1_s3", 1, 3, "Present Simple", "Describe daily habits and routines", StageType.GRAMMAR, 50, 15, 3, true, true),
            LessonStage("w1_s4", 1, 4, "Clear Vowels Drill", "Master short and long vowel sounds", StageType.PRONUNCIATION, 50, 15, 2, true, true),
            LessonStage("w1_s5", 1, 5, "Cafe Roleplay", "Order coffee and ask for the bill", StageType.SPEAKING, 60, 20, 3, true, true),

            LessonStage("w2_s1", 2, 1, "Emotions & Feelings", "Express mood with descriptive adjectives", StageType.VOCABULARY, 50, 15, 3, true, true),
            LessonStage("w2_s2", 2, 2, "Past Experiences", "Tell what you did yesterday", StageType.GRAMMAR, 50, 15, 3, true, true),
            LessonStage("w2_s3", 2, 3, "Th-Sound Mastery", "Conquer 'think', 'this', 'weather'", StageType.PRONUNCIATION, 55, 15, 2, true, true),
            LessonStage("w2_s4", 2, 4, "Airport Check-in", "Ask boarding questions & check luggage", StageType.SPEAKING, 60, 20, 0, true, false),
            LessonStage("w2_s5", 2, 5, "Vocabulary Boss Quiz", "Speed test your acquired vocabulary", StageType.CHALLENGE, 80, 30, 0, false, false),

            LessonStage("w3_s1", 3, 1, "Sentence Connectors", "Use 'although', 'however', 'moreover'", StageType.GRAMMAR, 60, 20, 2, true, true),
            LessonStage("w3_s2", 3, 2, "Story Builder", "Recount an adventure using past tenses", StageType.STORY, 65, 25, 0, true, false)
        )
    )
    val stages: StateFlow<List<LessonStage>> = _stages.asStateFlow()

    // Speaking Challenges & Conversation Topics
    private val defaultSpeakingPrompts = listOf(
        SpeakingPrompt(
            id = "topic_time_words",
            title = "Time Words (In, On, At)",
            category = "Grammar & Speaking",
            question = "When do you usually go to school?",
            followUpTip = "Practice using time prepositions: 'at 8 o'clock', 'in the morning', or 'on weekdays'.",
            recommendedKeywords = listOf("in the morning", "at 8:00 AM", "on weekdays", "usually", "schedule"),
            minSpeakingSeconds = 20,
            emoji = "🕒",
            difficultyLevel = "Beginner",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_hobbies",
            title = "Hobbies & Passions",
            category = "Personal Life",
            question = "Could you tell me about your favorite hobbies and why you enjoy spending time on them?",
            followUpTip = "Talk about how you got started, how often you do it, and how it makes you feel.",
            recommendedKeywords = listOf("relaxing", "creative", "passion", "weekend", "enjoyment"),
            minSpeakingSeconds = 25,
            emoji = "💖",
            difficultyLevel = "Beginner",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_career",
            title = "Career & Ambitions",
            category = "Professional",
            question = "What kind of job or profession do you do, and what do you like most about your work or studies?",
            followUpTip = "Mention your goals, skills you are developing, and your dream project.",
            recommendedKeywords = listOf("profession", "ambition", "collaborate", "milestone", "career"),
            minSpeakingSeconds = 30,
            emoji = "💼",
            difficultyLevel = "Intermediate",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_travel",
            title = "Dream Travel & Vacation",
            category = "Travel & Culture",
            question = "If you could travel anywhere in the world tomorrow with all expenses paid, where would you go and why?",
            followUpTip = "Describe the sights you would visit, local foods you want to try, and who you would take along.",
            recommendedKeywords = listOf("destination", "breathtaking", "culture", "explore", "scenery"),
            minSpeakingSeconds = 25,
            emoji = "✈️",
            difficultyLevel = "Beginner",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_food",
            title = "Favorite Cuisine & Dining",
            category = "Food & Culture",
            question = "What is your all-time favorite meal, and how is it traditionally prepared in your home or culture?",
            followUpTip = "Use descriptive sensory words like savory, aromatic, crispy, flavorful, or seasoned.",
            recommendedKeywords = listOf("ingredients", "aromatic", "flavorful", "traditional", "recipe"),
            minSpeakingSeconds = 25,
            emoji = "🍕",
            difficultyLevel = "Beginner",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_ai_tech",
            title = "AI & Future of Technology",
            category = "Technology",
            question = "How do you think Artificial Intelligence and modern smartphones will change our daily lives in the next five years?",
            followUpTip = "Give specific examples: education, transportation, communication, or creative hobbies.",
            recommendedKeywords = listOf("artificial intelligence", "innovation", "automation", "future", "convenient"),
            minSpeakingSeconds = 35,
            emoji = "🤖",
            difficultyLevel = "Advanced",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_movies",
            title = "Movies & Storytelling",
            category = "Entertainment",
            question = "Tell me about a memorable movie or book that left a strong impression on you. What was the core message?",
            followUpTip = "Explain the plot briefly, highlight the main character's dilemma, and share your takeaway.",
            recommendedKeywords = listOf("character", "inspiring", "plot twist", "cinematography", "emotion"),
            minSpeakingSeconds = 30,
            emoji = "🎬",
            difficultyLevel = "Intermediate",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_routine",
            title = "Daily Routine & Productivity",
            category = "Daily Habits",
            question = "Walk me through your ideal morning and evening routine. How do you stay organized and motivated?",
            followUpTip = "Use time transitions: 'First thing in the morning', 'Following that', 'Towards the evening'.",
            recommendedKeywords = listOf("routine", "habits", "productive", "discipline", "schedule"),
            minSpeakingSeconds = 25,
            emoji = "⏰",
            difficultyLevel = "Beginner",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_festivals",
            title = "Festivals & Celebrations",
            category = "Culture",
            question = "Describe the most colorful holiday or festival celebrated in your region. How do families come together?",
            followUpTip = "Describe the music, traditional clothing, special dishes, and festive decorations.",
            recommendedKeywords = listOf("celebration", "gathering", "tradition", "fireworks", "joyful"),
            minSpeakingSeconds = 30,
            emoji = "🎆",
            difficultyLevel = "Intermediate",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_nature",
            title = "Nature & Environment",
            category = "Environment",
            question = "What simple everyday habits can people adopt to help protect the environment and keep our cities clean?",
            followUpTip = "Discuss recycling, saving electricity, walking more, or reducing plastic waste.",
            recommendedKeywords = listOf("sustainability", "conservation", "eco-friendly", "renewable", "protect"),
            minSpeakingSeconds = 30,
            emoji = "🌿",
            difficultyLevel = "Intermediate",
            createdBy = "Faculty"
        ),
        SpeakingPrompt(
            id = "topic_challenges",
            title = "Overcoming Obstacles",
            category = "Personal Growth",
            question = "Can you share a time when you faced a difficult challenge and how you managed to overcome it?",
            followUpTip = "Reflect on what you learned from the experience and what advice you would give others.",
            recommendedKeywords = listOf("perseverance", "resilience", "overcome", "valuable lesson", "growth"),
            minSpeakingSeconds = 35,
            emoji = "💡",
            difficultyLevel = "Advanced",
            createdBy = "Faculty"
        )
    )
    private val _speakingPrompts = MutableStateFlow(
        run {
            val saved = appPreferences?.getSpeakingPrompts()
            if (!saved.isNullOrEmpty()) {
                if (saved.none { it.id == "topic_time_words" }) {
                    listOf(defaultSpeakingPrompts.first()) + saved
                } else saved
            } else defaultSpeakingPrompts
        }
    )
    val speakingPrompts: StateFlow<List<SpeakingPrompt>> = _speakingPrompts.asStateFlow()

    private fun loadInitialSpeakingWeeks(): List<SpeakingWeek> {
        val base = appPreferences?.getSpeakingWeeks()?.takeIf { it.isNotEmpty() }
            ?: listOf(
                SpeakingWeek(
                    weekNumber = 1,
                    title = "Week 1",
                    subtitle = "Tap any topic to speak with Nova AI Coach",
                    sectionLabel = "SECTION 1",
                    createdBy = "Faculty"
                )
            )
        val merged = base.toMutableList()
        if (merged.none { it.weekNumber == 1 }) {
            merged.add(0, SpeakingWeek(weekNumber = 1, title = "Week 1", sectionLabel = "SECTION 1"))
        }
        _speakingPrompts.value.forEach { p ->
            val wk = p.weekNumber.coerceAtLeast(1)
            if (merged.none { it.weekNumber == wk }) {
                merged.add(SpeakingWeek(weekNumber = wk, title = "Week $wk", sectionLabel = "SECTION $wk"))
            }
        }
        return merged.sortedBy { it.weekNumber }
    }

    private val _speakingWeeks = MutableStateFlow(loadInitialSpeakingWeeks())
    val speakingWeeks: StateFlow<List<SpeakingWeek>> = _speakingWeeks.asStateFlow()

    // Roleplay Scenarios
    private val _roleplays = MutableStateFlow(
        listOf(
            RoleplayScenario(
                id = "rp_cafe",
                title = "Ordering at a Trendy London Café",
                situation = "You just walked into a busy café in Covent Garden.",
                partnerRole = "Barista (Liam)",
                userRole = "Customer",
                difficulty = "Beginner",
                emoji = "☕",
                turns = listOf(
                    DialogueTurn("AI", "Hi there! Welcome to The Daily Roast. What can I get started for you today?"),
                    DialogueTurn("USER", "Hi! I would like a flat white with oat milk, please.", listOf("flat white", "oat milk")),
                    DialogueTurn("AI", "Sure thing! Would you like a small or large, and can I get you any pastries with that?"),
                    DialogueTurn("USER", "A large, please. And could I also have a chocolate croissant?", listOf("large", "croissant")),
                    DialogueTurn("AI", "Perfect! That'll be six pounds fifty. Are you paying by card?"),
                    DialogueTurn("USER", "Yes, contactless card please. Here you go.", listOf("card", "contactless"))
                )
            ),
            RoleplayScenario(
                id = "rp_interview",
                title = "Software Engineer Job Interview",
                situation = "You are interviewing with a senior hiring manager at an international tech firm.",
                partnerRole = "Hiring Director (Sarah)",
                userRole = "Job Candidate",
                difficulty = "Intermediate",
                emoji = "💼",
                turns = listOf(
                    DialogueTurn("AI", "Welcome Alex! Thanks for taking the time today. Could you tell me about your background?"),
                    DialogueTurn("USER", "Thank you Sarah. I have been developing applications for three years, focusing on clean architecture and user experience.", listOf("developing", "architecture")),
                    DialogueTurn("AI", "Impressive. Can you describe a challenging project you solved recently?"),
                    DialogueTurn("USER", "We had a latency issue with our data sync. I redesigned our caching pipeline, which cut load times by 40 percent.", listOf("caching", "pipeline", "latency")),
                    DialogueTurn("AI", "That's fantastic initiative! Where do you see yourself contributing most in our team?"),
                    DialogueTurn("USER", "I want to collaborate closely with product teams to build fast, intuitive mobile experiences.", listOf("collaborate", "intuitive"))
                )
            ),
            RoleplayScenario(
                id = "rp_hotel",
                title = "Checking In at a Boutique Hotel",
                situation = "You have arrived at the reception desk in New York City.",
                partnerRole = "Front Desk Concierge (David)",
                userRole = "Guest",
                difficulty = "Elementary",
                emoji = "🏨",
                turns = listOf(
                    DialogueTurn("AI", "Good afternoon! Welcome to the Grand Central Hotel. Do you have a reservation?"),
                    DialogueTurn("USER", "Good afternoon! Yes, I booked a deluxe room under the name Alex Morgan.", listOf("reservation", "booked")),
                    DialogueTurn("AI", "Found it right here! Room 402 on the fourth floor with a skyline view. Breakfast is served from 7 to 10 AM."),
                    DialogueTurn("USER", "Wonderful, thank you. Could you let me know the Wi-Fi password?", listOf("password", "wifi"))
                )
            )
        )
    )
    val roleplays: StateFlow<List<RoleplayScenario>> = _roleplays.asStateFlow()

    // English Adventure Worlds & Progress
    private val _adventureWorlds = MutableStateFlow(
        run {
            val saved = appPreferences?.getAdventureWorlds()
            val defaults = AdventureDataDefaults.createDefaultWorlds()
            if (!saved.isNullOrEmpty()) {
                val defaultVocab = defaults.find { it.id == "world_vocab" } ?: defaults.first()
                val savedVocab = saved.find { it.id == "world_vocab" } ?: defaultVocab

                // Gather default 5 levels
                val defaultIds = defaultVocab.levels.map { it.id }.toSet()
                val existingSavedVocabLevels = savedVocab.levels

                // Levels in savedVocab that match defaults (preserving completed status)
                val defaultLevelsInVocab = defaultVocab.levels.map { defLvl ->
                    existingSavedVocabLevels.find { it.id == defLvl.id } ?: defLvl
                }

                // Custom teacher-added levels already in savedVocab
                val customLevelsInVocab = existingSavedVocabLevels.filter { it.id !in defaultIds }

                // Any custom levels added in other worlds (e.g. from user testing in other realms)
                val customLevelsFromOtherWorlds = saved.filter { it.id != "world_vocab" }
                    .flatMap { it.levels }
                    .filter { lvl -> lvl.id !in defaultIds && existingSavedVocabLevels.none { it.id == lvl.id } }

                // Combine: Default 1..5 FIRST, followed by all teacher-added games BELOW THEM!
                val allCombinedLevels = (defaultLevelsInVocab + customLevelsInVocab + customLevelsFromOtherWorlds)
                    .mapIndexed { idx, lvl ->
                        lvl.copy(levelNumber = idx + 1, worldId = "world_vocab")
                    }

                val mergedVocabWorld = savedVocab.copy(levels = allCombinedLevels)

                listOf(mergedVocabWorld) + saved.filter { it.id != "world_vocab" }
            } else {
                defaults
            }
        }
    )
    val adventureWorlds: StateFlow<List<AdventureWorld>> = _adventureWorlds.asStateFlow()

    private fun defaultAdventureMissionTypes(): List<AdventureMissionTypeConfig> =
        AdventureMissionType.values().map { type ->
            AdventureMissionTypeConfig(
                id = type.name,
                displayName = type.displayName,
                emoji = type.emoji,
                baseType = type,
                isDefault = true
            )
        }

    private val _adventureMissionTypes = MutableStateFlow(
        appPreferences?.getAdventureMissionTypes()?.takeIf { it.isNotEmpty() }
            ?: defaultAdventureMissionTypes()
    )
    val adventureMissionTypes: StateFlow<List<AdventureMissionTypeConfig>> = _adventureMissionTypes.asStateFlow()

    private val _adventureProgress = MutableStateFlow(
        run {
            val saved = appPreferences?.getAdventureProgress()
            saved ?: AdventureProgress(
                studentId = "std_001",
                completedLevelIds = emptySet(),
                completedMissionIds = emptySet(),
                unlockedWorldIds = setOf("world_vocab"),
                levelStars = emptyMap(),
                totalStars = 0,
                totalCoins = 0,
                totalXp = 0
            )
        }
    )
    val adventureProgress: StateFlow<AdventureProgress> = _adventureProgress.asStateFlow()

    private val _adventureBadges = MutableStateFlow(AdventureDataDefaults.createDefaultBadges())
    val adventureBadges: StateFlow<List<AdventureBadge>> = _adventureBadges.asStateFlow()

    private val _adventureLeaderboard = MutableStateFlow(AdventureDataDefaults.createDefaultLeaderboard())
    val adventureLeaderboard: StateFlow<List<AdventureLeaderboardEntry>> = _adventureLeaderboard.asStateFlow()

    // Pronunciation Drills
    private val defaultPronunciationDrills = listOf(
        PronunciationDrill("pd1", "Comfortable", "/ˈkʌmftəbl/", "Silent 'or'", "Medium", "Native speakers drop the middle syllables: say 'KUMF-tuh-bl'."),
        PronunciationDrill("pd2", "Specifically", "/spəˈsɪfɪkli/", "Consonant cluster", "Hard", "Start with a crisp 'spuh', stress 'SIF', end quickly with 'ik-lee'."),
        PronunciationDrill("pd3", "Thoughtful", "/θɔːtful/", "Soft 'th' sound", "Medium", "Place tongue gently between teeth with breath for the 'th' sound."),
        PronunciationDrill("pd4", "Phenomenon", "/fəˈnɒmɪnən/", "Vowel reduction", "Hard", "Stress the second syllable: 'fuh-NAH-muh-non'."),
        PronunciationDrill("pd5", "Entrepreneur", "/ˌɒntrəprəˈnɜːr/", "Stress placement", "Hard", "Stress the final syllable: 'on-truh-pruh-NUR'."),
        PronunciationDrill("pd6", "World", "/wɜːld/", "r + l blend", "Hard", "Curl your tongue slightly for 'er', then glide smoothly to 'ld'."),
        PronunciationDrill("pd7", "Schedule", "/ˈskedʒuːl/", "Soft 'dge'", "Easy", "In American English, it starts with 'sked' like 'skeleton'.")
    )
    private val _pronunciationDrills = MutableStateFlow(
        run {
            val saved = appPreferences?.getPronunciationDrills()
            if (!saved.isNullOrEmpty()) saved else defaultPronunciationDrills
        }
    )
    val pronunciationDrills: StateFlow<List<PronunciationDrill>> = _pronunciationDrills.asStateFlow()

    // Vocabulary Words
    val defaultVocabularyWords = listOf(
        VocabularyWord(
            id = "v1",
            word = "Eloquence",
            phonetic = "/ˈel.ə.kwəns/",
            partOfSpeech = "noun",
            meaning = "Fluent or persuasive speaking or writing.",
            exampleSentence = "Her natural eloquence held the entire audience spellbound.",
            category = "Communication",
            synonyms = listOf("fluency", "articulateness"),
            isFavorite = true,
            assameseMeaning = "বাগ্মীতা / স্পষ্ট আৰু সাৱলীল কথা কোৱাৰ ক্ষমতা",
            assameseTransliteration = "Bagmita / Sabolil kotha kowar khomota",
            syllables = "El • o • quence",
            coachingTip = "Emphasize the first syllable 'EL' with open vocal delivery.",
            addedByTeacher = "Faculty Instructor"
        ),
        VocabularyWord(
            id = "v2",
            word = "Resilience",
            phonetic = "/rɪˈzɪl.jəns/",
            partOfSpeech = "noun",
            meaning = "The capacity to recover quickly from difficulties.",
            exampleSentence = "Courage and resilience are key to learning any language.",
            category = "Mindset",
            synonyms = listOf("tenacity", "strength"),
            assameseMeaning = "স্থিতিস্থাপকতা / টান পৰিস্থিতিত হাৰ নমনা সাহস",
            assameseTransliteration = "Sthitisthapakata / Sahakh",
            syllables = "Re • sil • ience",
            coachingTip = "Stress the second syllable 'ZIL' with a vibrating /z/ sound.",
            addedByTeacher = "Faculty Instructor"
        ),
        VocabularyWord(
            id = "v3",
            word = "Collaborate",
            phonetic = "/kəˈlæb.ə.reɪt/",
            partOfSpeech = "verb",
            meaning = "To work jointly on an activity or project.",
            exampleSentence = "Students love to collaborate on speaking roleplays.",
            category = "Workplace",
            synonyms = listOf("cooperate", "team up"),
            isFavorite = true,
            assameseMeaning = "সহযোগিতা কৰা / একেলগে কাম কৰা",
            assameseTransliteration = "Hohujogita kora / Ekeloge kam kora",
            syllables = "Col • lab • o • rate",
            coachingTip = "Link 'col' and 'lab' smoothly without pausing in between.",
            addedByTeacher = "Faculty Instructor"
        ),
        VocabularyWord(
            id = "v4",
            word = "Pragmatic",
            phonetic = "/præɡˈmæt.ɪk/",
            partOfSpeech = "adjective",
            meaning = "Dealing with things sensibly and realistically.",
            exampleSentence = "A pragmatic approach to speaking is to prioritize being understood over perfection.",
            category = "Academic",
            synonyms = listOf("practical", "sensible"),
            assameseMeaning = "বাস্তৱবাদী / ব্যৱহাৰিক",
            assameseTransliteration = "Bastob-badi / Byoboharik",
            syllables = "Prag • mat • ic",
            coachingTip = "Pronounce the hard /g/ clearly before transitioning to /m/.",
            addedByTeacher = "Faculty Instructor"
        ),
        VocabularyWord(
            id = "v5",
            word = "Articulate",
            phonetic = "/ɑːˈtɪk.jə.lət/",
            partOfSpeech = "adjective",
            meaning = "Having or showing the ability to speak fluently and coherently.",
            exampleSentence = "She gave an articulate summary of the proposal.",
            category = "Communication",
            synonyms = listOf("expressive", "lucid"),
            assameseMeaning = "স্পষ্টভাষী / সাৱলীলভাৱে প্ৰকাশ কৰিব পৰা",
            assameseTransliteration = "Spashtobhasi / Sabolil prokash",
            syllables = "Ar • tic • u • late",
            coachingTip = "Crisp consonants at syllable borders give this word its punch.",
            addedByTeacher = "Faculty Instructor"
        ),
        VocabularyWord(
            id = "v6",
            word = "Fostering",
            phonetic = "/ˈfɒs.tər.ɪŋ/",
            partOfSpeech = "verb",
            meaning = "Encouraging the development or growth of ideas or skills.",
            exampleSentence = "Daily speaking practice is essential for fostering fluency.",
            category = "Growth",
            synonyms = listOf("nurturing", "cultivating"),
            assameseMeaning = "উৎসাদন / বিকাশ বা বৃদ্ধিত সহায় কৰা",
            assameseTransliteration = "Bikash ba bridhit xohai kora",
            syllables = "Fos • ter • ing",
            coachingTip = "Keep the vowel in 'Fos' short and open.",
            addedByTeacher = "Faculty Instructor"
        ),
        VocabularyWord(
            id = "v7",
            word = "Metaphor",
            phonetic = "/ˈmet.ə.fɔːr/",
            partOfSpeech = "noun",
            meaning = "A figure of speech in which a word or phrase is applied to an object or action.",
            exampleSentence = "Language learning is often described with the metaphor of a mountain climb.",
            category = "Literature",
            synonyms = listOf("analogy", "symbol"),
            assameseMeaning = "ৰূপক / উপমা",
            assameseTransliteration = "Rupok / Upoma",
            syllables = "Met • a • phor",
            coachingTip = "Pronounce 'ph' as a soft /f/ sound, ending in /ɔːr/.",
            addedByTeacher = "Faculty Instructor"
        ),
        VocabularyWord(
            id = "v8",
            word = "Serendipity",
            phonetic = "/ˌser.ənˈdɪp.ə.ti/",
            partOfSpeech = "noun",
            meaning = "The occurrence of events by chance in a happy or beneficial way.",
            exampleSentence = "Meeting an English conversational partner at the train station was pure serendipity.",
            category = "General",
            synonyms = listOf("chance", "fluke"),
            assameseMeaning = "আকস্মিক সৌভাগ্য / হঠাৎ ঘটা সুখকৰ ঘটনা",
            assameseTransliteration = "Akosmik soubhagya / Hothat ghota xukh",
            syllables = "Ser • en • dip • i • ty",
            coachingTip = "Primary accent on 'DIP'. Rhythm: ser-en-DIP-i-ty.",
            addedByTeacher = "Faculty Instructor"
        )
    )

    private val _vocabularyWords = MutableStateFlow<List<VocabularyWord>>(
        run {
            val saved = appPreferences?.getVocabularyWords()
            if (saved != null && saved.isNotEmpty()) {
                saved
            } else {
                appPreferences?.saveVocabularyWords(defaultVocabularyWords)
                defaultVocabularyWords
            }
        }
    )
    val vocabularyWords: StateFlow<List<VocabularyWord>> = _vocabularyWords.asStateFlow()

    // Grammar Topics
    private val _grammarTopics = MutableStateFlow(
        listOf(
            GrammarTopic(
                id = "gt1",
                title = "Present Simple vs Continuous",
                level = LearningLevel.BEGINNER,
                category = "Tenses",
                explanation = "Use Present Simple for general facts and daily habits. Use Present Continuous for actions happening right at this very moment or temporary situations.",
                rules = listOf(
                    "Habits: I drink tea every morning (Simple)",
                    "Now: I am drinking tea right now (Continuous)",
                    "Stative verbs (like 'know', 'believe', 'want') rarely take continuous form: say 'I understand', not 'I am understanding'."
                ),
                exampleSentences = listOf(
                    "I live in Boston." to "I am living in Boston for two months.",
                    "He speaks three languages." to "He is speaking on the phone right now."
                ),
                questions = listOf(
                    QuizQuestion("q1", "Listen! The birds ___ outside in the garden.", listOf("sing", "are singing", "is singing", "sang"), 1, "Because it is happening right now ('Listen!')."),
                    QuizQuestion("q2", "My brother usually ___ to work by bicycle.", listOf("goes", "is going", "go", "gone"), 0, "Use present simple for habitual actions ('usually').")
                )
            ),
            GrammarTopic(
                id = "gt2",
                title = "Past Simple vs Present Perfect",
                level = LearningLevel.PRE_INTERMEDIATE,
                category = "Tenses",
                explanation = "Past Simple refers to actions finished at a specific stated past time. Present Perfect connects past actions to the present, or mentions unspecified past experiences.",
                rules = listOf(
                    "Specific past time: 'I visited Paris in 2022' (Past Simple)",
                    "Life experience (any time until now): 'I have visited Paris three times' (Present Perfect)",
                    "Never use Present Perfect with specific past time indicators like 'yesterday', 'last night', 'in 1999'."
                ),
                exampleSentences = listOf(
                    "I saw that movie yesterday." to "I have already seen that movie.",
                    "She graduated two years ago." to "She has recently graduated."
                ),
                questions = listOf(
                    QuizQuestion("q3", "I ___ my keys! I cannot find them anywhere right now.", listOf("lost", "have lost", "was losing", "had lost"), 1, "The result affects the present moment, so use Present Perfect."),
                    QuizQuestion("q4", "We ___ our final exams last Friday.", listOf("finished", "have finished", "are finishing", "finish"), 0, "Because of the specific past time 'last Friday'.")
                )
            ),
            GrammarTopic(
                id = "gt3",
                title = "Prepositions of Time & Place",
                level = LearningLevel.ELEMENTARY,
                category = "Prepositions",
                explanation = "Master IN, ON, and AT for both temporal and spatial clarity.",
                rules = listOf(
                    "AT: specific points in time or location (at 5 PM, at the station)",
                    "ON: days, dates, and surfaces (on Monday, on May 4th, on the table)",
                    "IN: months, years, seasons, enclosed spaces (in July, in 2026, in the room)"
                ),
                exampleSentences = listOf(
                    "Our speaking session begins at 3 PM." to "Don't say 'in 3 PM'.",
                    "We meet on Mondays." to "Don't say 'at Mondays'."
                ),
                questions = listOf(
                    QuizQuestion("q5", "The annual English conference starts ___ October 12th.", listOf("at", "on", "in", "by"), 1, "Use 'on' for specific calendar dates.")
                )
            )
        )
    )
    val grammarTopics: StateFlow<List<GrammarTopic>> = _grammarTopics.asStateFlow()

    // Teacher Assignments
    private val defaultAssignments = listOf(
        Assignment("asg_1", "3-Minute Impromptu Speech: Climate Action", "Prof. Eleanor Vance", "Class 10", "Tomorrow, 6 PM", "Record a 2-3 minute audio response explaining two small eco-habits you practice.", "Speaking", 100, 20, 24),
        Assignment("asg_2", "Business Pitch Presentation Dialogue", "Prof. Eleanor Vance", "All Classes", "Friday, 11:59 PM", "Present your imaginary startup product in clear, persuasive English.", "Presentation", 100, 14, 24),
        Assignment("asg_3", "Pronunciation Drill: Minimal Pairs (P vs B)", "Dr. Marcus Reed", "Class 9", "In 3 Days", "Record 10 sample sentences focusing on explosive /p/ and voiced /b/ sounds.", "Pronunciation", 50, 18, 20),
        Assignment("asg_4", "Everyday English: Ordering at a Restaurant", "Prof. Eleanor Vance", "Class 8", "In 4 Days", "Practice ordering a three-course dinner and asking for the bill politely.", "Speaking", 60, 12, 22)
    )

    private fun loadInitialAssignments(): List<Assignment> {
        val saved = appPreferences?.getAssignments()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultAssignments.filter { it.id !in savedIds }
            return saved + missingDefaults
        }
        appPreferences?.saveAssignments(defaultAssignments)
        return defaultAssignments
    }

    private val _assignments = MutableStateFlow(loadInitialAssignments())
    val assignments: StateFlow<List<Assignment>> = _assignments.asStateFlow()

    fun addAssignment(
        title: String,
        instructions: String,
        targetClass: String,
        dueDate: String,
        teacherName: String,
        topicType: String = "Speaking"
    ): Assignment {
        val newAsg = Assignment(
            id = "asg_${System.currentTimeMillis()}",
            title = title.trim(),
            teacherName = teacherName.ifBlank { "Faculty Instructor" },
            batch = targetClass.trim().ifBlank { AcademicClasses.DEFAULT_CLASS },
            dueDate = dueDate.ifBlank { "In 2 Days" },
            instructions = instructions.trim(),
            topicType = topicType,
            maxPoints = 100,
            submissionsCount = 0,
            totalAssigned = 25
        )
        _assignments.value = listOf(newAsg) + _assignments.value
        appPreferences?.saveAssignments(_assignments.value)
        return newAsg
    }

    // --- MCQ ONLINE EXAMS & CERTIFICATES ---
    private val defaultExams = listOf(
            Exam(
                id = "exm_grammar_8",
                title = "English Grammar Test",
                description = "Official Spoken English Learning & Academic Portal comprehensive grammar examination covering tenses, voice, speech, vocabulary, and syntax.",
                teacherName = "Prof. Eleanor Vance",
                targetClass = "Class 8",
                subjectCategory = "English",
                durationMinutes = 20,
                totalMarks = 100,
                passingPercentage = 60,
                createdAt = "27 Nov 2026",
                dueDate = "Completed",
                isPublished = true,
                questions = listOf(
                    ExamQuestion(
                        id = "qg8_1",
                        question = "Choose the correct sentence in Present Perfect Continuous Tense:",
                        options = listOf(
                            "She is reading a novel since morning.",
                            "She has been reading a novel for three hours.",
                            "She had been reading the novel yesterday.",
                            "She will be reading a novel."
                        ),
                        correctOptionIndex = 1,
                        marks = 10,
                        explanation = "Present perfect continuous tense uses 'has/have been + verb-ing' to express continuous action up to present."
                    ),
                    ExamQuestion(
                        id = "qg8_2",
                        question = "Which word correctly completes: 'The principal congratulated Fariha ______ her exceptional speech.'?",
                        options = listOf("for", "on", "at", "with"),
                        correctOptionIndex = 1,
                        marks = 10,
                        explanation = "The standard preposition with congratulate is 'on'."
                    ),
                    ExamQuestion(
                        id = "qg8_3",
                        question = "Convert to Passive: 'The teacher praised the students for their high score.'",
                        options = listOf(
                            "The students were praised by the teacher for their high score.",
                            "The students had been praised by the teacher.",
                            "The teacher was praising the students.",
                            "The students are praised by teacher."
                        ),
                        correctOptionIndex = 0,
                        marks = 10,
                        explanation = "Past simple active becomes 'were praised' in passive voice."
                    ),
                    ExamQuestion(
                        id = "qg8_4",
                        question = "Select the Complex sentence:",
                        options = listOf(
                            "The bell rang and students entered.",
                            "Although it rained heavily, she achieved first place in the debate.",
                            "He likes literature, but his sister prefers math.",
                            "The morning sunlight was warm and pleasant."
                        ),
                        correctOptionIndex = 1,
                        marks = 10,
                        explanation = "Subordinating conjunction 'Although' introduces a dependent clause."
                    ),
                    ExamQuestion(
                        id = "qg8_5",
                        question = "Choose the correct conditional sentence (Type 2):",
                        options = listOf(
                            "If I have time, I would travel.",
                            "If I had more time, I would travel across the world.",
                            "If I would have time, I will travel.",
                            "If I had time, I travel."
                        ),
                        correctOptionIndex = 1,
                        marks = 10,
                        explanation = "Type 2 conditional takes past simple in if-clause and would + base verb in main clause."
                    ),
                    ExamQuestion(
                        id = "qg8_6",
                        question = "Identify the antonym of 'Meticulous':",
                        options = listOf("Careful", "Careless", "Thorough", "Precise"),
                        correctOptionIndex = 1,
                        marks = 10,
                        explanation = "'Careless' is the direct opposite of 'Meticulous'."
                    ),
                    ExamQuestion(
                        id = "qg8_7",
                        question = "Choose the correct indirect speech for: He said, 'I am studying English.'",
                        options = listOf(
                            "He said that he was studying English.",
                            "He said that he is studying English.",
                            "He said that I was studying English.",
                            "He told that he studies English."
                        ),
                        correctOptionIndex = 0,
                        marks = 10,
                        explanation = "Present continuous shifts back to past continuous in indirect reported speech."
                    ),
                    ExamQuestion(
                        id = "qg8_8",
                        question = "Which word is an Adverb in: 'She spoke quite eloquently at the academic seminar.'?",
                        options = listOf("spoke", "quite", "eloquently", "Both 'quite' and 'eloquently'"),
                        correctOptionIndex = 3,
                        marks = 10,
                        explanation = "'Eloquently' is an adverb of manner and 'quite' is an adverb of degree modifying it."
                    ),
                    ExamQuestion(
                        id = "qg8_9",
                        question = "Select the sentence with correct subject-verb agreement:",
                        options = listOf(
                            "Neither the teacher nor the students was present.",
                            "Neither the teacher nor the students were present.",
                            "Either the book or the pens is on table.",
                            "The group of students are waiting."
                        ),
                        correctOptionIndex = 1,
                        marks = 10,
                        explanation = "With 'neither... nor', the verb agrees with the closer subject ('students')."
                    ),
                    ExamQuestion(
                        id = "qg8_10",
                        question = "Identify the idiom meaning 'to face a difficult situation with courage':",
                        options = listOf("Bite the bullet", "Break the ice", "Spill the beans", "Burn the bridge"),
                        correctOptionIndex = 0,
                        marks = 10,
                        explanation = "'Bite the bullet' means to bravely endure a difficult situation."
                    )
                )
            ),
            Exam(
                id = "exm_1",
                title = "Class 10 Comprehensive English Grammar & Tenses Test",
                description = "Assessment covering Present & Past tenses, active/passive voice, complex clauses, prepositions, and reported speech.",
                teacherName = "Prof. Eleanor Vance",
                targetClass = "Class 10",
                subjectCategory = "English Grammar",
                durationMinutes = 15,
                totalMarks = 50,
                passingPercentage = 60,
                createdAt = "Nov 2026",
                dueDate = "Tomorrow, 6 PM",
                isPublished = true,
                questions = listOf(
                    ExamQuestion(
                        id = "q1_1",
                        question = "Identify the sentence written in the Present Perfect Continuous Tense:",
                        options = listOf(
                            "She is reading a novel since early morning.",
                            "She has been reading a novel for three hours.",
                            "She had been reading the novel yesterday.",
                            "She will have read the novel by tomorrow."
                        ),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "Present perfect continuous tense uses 'has/have + been + verb-ing' to denote an action starting in the past and continuing into the present."
                    ),
                    ExamQuestion(
                        id = "q1_2",
                        question = "Choose the appropriate preposition: 'The principal congratulated Maya ______ winning the public speaking trophy.'",
                        options = listOf("for", "at", "on", "about"),
                        correctOptionIndex = 2,
                        marks = 5,
                        explanation = "The verb 'congratulate' takes the preposition 'on' (congratulate someone ON an achievement)."
                    ),
                    ExamQuestion(
                        id = "q1_3",
                        question = "Which of the following sentences is a Complex Sentence?",
                        options = listOf(
                            "The bell rang and the students entered the classroom.",
                            "Although it was pouring rain, the debate team arrived on schedule.",
                            "He likes reading classic literature, but his brother prefers poetry.",
                            "The early morning breeze felt refreshing along the riverbank."
                        ),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "A complex sentence contains an independent clause and at least one dependent clause introduced by a subordinating conjunction like 'Although'."
                    ),
                    ExamQuestion(
                        id = "q1_4",
                        question = "Transform to Passive Voice: 'The headmaster delivered an inspiring lecture on integrity.'",
                        options = listOf(
                            "An inspiring lecture on integrity was delivered by the headmaster.",
                            "An inspiring lecture on integrity had been delivered by the headmaster.",
                            "The headmaster was delivering an inspiring lecture.",
                            "An inspiring lecture had delivered by the headmaster."
                        ),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "Past simple active ('delivered') becomes 'was delivered' in passive voice with past participle."
                    ),
                    ExamQuestion(
                        id = "q1_5",
                        question = "Choose the grammatically sound Type 2 conditional sentence:",
                        options = listOf(
                            "If I would have more time, I will travel across Europe.",
                            "If I had more time, I would travel across Europe.",
                            "If I have more time, I would have traveled across Europe.",
                            "If I will have time, I would travel across Europe."
                        ),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "Second conditional (hypothetical present) follows the pattern: 'If + past simple, ... would + base verb'."
                    ),
                    ExamQuestion(
                        id = "q1_6",
                        question = "Select the antonym for the vocabulary word 'METICULOUS':",
                        options = listOf("Scrupulous", "Careless", "Diligent", "Exacting"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "Meticulous means showing great attention to detail. Its opposite is 'Careless'."
                    ),
                    ExamQuestion(
                        id = "q1_7",
                        question = "Select the correct modal: 'You ______ talk while the examination is in progress.'",
                        options = listOf("might not", "must not", "needn't", "would not"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "'Must not' expresses explicit institutional prohibition and strict rule obligation."
                    ),
                    ExamQuestion(
                        id = "q1_8",
                        question = "Identify the correctly punctuated sentence:",
                        options = listOf(
                            "Its time to submit you're completed assignment.",
                            "It's time to submit your completed assignment.",
                            "Its time to submit your completed assignment.",
                            "It's time to submit you're completed assignment."
                        ),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "'It's' is the contraction for 'It is', and 'your' is the possessive adjective."
                    ),
                    ExamQuestion(
                        id = "q1_9",
                        question = "Identify the figure of speech: 'The ancient oak tree stood like a silent guardian of the village.'",
                        options = listOf("Metaphor", "Simile", "Personification", "Hyperbole"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "A comparison between two different objects using the comparative word 'like' or 'as' is a Simile."
                    ),
                    ExamQuestion(
                        id = "q1_10",
                        question = "Change to Indirect Speech: He said, 'I have lived in London for five years.'",
                        options = listOf(
                            "He said that he has lived in London for five years.",
                            "He said that he had lived in London for five years.",
                            "He said that he lived in London for five years.",
                            "He asked if he had lived in London for five years."
                        ),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "Present perfect ('have lived') shifts back to past perfect ('had lived') in indirect speech."
                    )
                )
            ),
            Exam(
                id = "exm_2",
                title = "Phonetics & Pronunciation IPA Symbol Mastery",
                description = "Interactive test on English phonemes, silent letters, diphthongs, and syllable stress rules.",
                teacherName = "Dr. Marcus Reed",
                targetClass = "All Classes",
                subjectCategory = "Phonetics & Pronunciation",
                durationMinutes = 10,
                totalMarks = 40,
                passingPercentage = 60,
                createdAt = "Nov 2026",
                dueDate = "Friday, 11:59 PM",
                isPublished = true,
                questions = listOf(
                    ExamQuestion(
                        id = "q2_1",
                        question = "Which sound does the IPA symbol /θ/ represent?",
                        options = listOf(
                            "The voiced 'th' in 'this' and 'feather'",
                            "The voiceless 'th' in 'think' and 'theater'",
                            "The 'sh' sound in 'ship'",
                            "The 'ch' sound in 'chair'"
                        ),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "/θ/ (theta) is the voiceless dental fricative found in words like 'think', 'bath', and 'theater'."
                    ),
                    ExamQuestion(
                        id = "q2_2",
                        question = "Which of the following words contains a silent letter 'b'?",
                        options = listOf("Marble", "Doubt", "Cabbage", "Timber"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "In 'Doubt' (and 'debt', 'subtle'), the letter 'b' is completely silent."
                    ),
                    ExamQuestion(
                        id = "q2_3",
                        question = "On which syllable does primary stress fall in the noun 'PHOTOGRAPH'?",
                        options = listOf("First syllable (PHO-to-graph)", "Second syllable (pho-TO-graph)", "Third syllable (pho-to-GRAPH)", "Equal stress"),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "The noun 'photograph' has primary stress on the first syllable (/ˈfoʊ.tə.ɡræf/)."
                    ),
                    ExamQuestion(
                        id = "q2_4",
                        question = "Which word contains the diphthong /aɪ/?",
                        options = listOf("Day", "Sky", "Boy", "Now"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "'Sky' /skaɪ/ contains the closing diphthong /aɪ/."
                    ),
                    ExamQuestion(
                        id = "q2_5",
                        question = "What is the schwa sound /ə/ primarily known for in English?",
                        options = listOf(
                            "The most common unstressed, neutral vowel in English",
                            "A sharp explosive consonant",
                            "A long stressed back vowel",
                            "A nasal consonant"
                        ),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "Schwa /ə/ is the most frequently spoken vowel in English, appearing only in unstressed syllables (e.g. 'about', 'banana')."
                    ),
                    ExamQuestion(
                        id = "q2_6",
                        question = "Which word has a voiced 's' pronounced as /z/?",
                        options = listOf("Cats", "Music", "Bus", "Pass"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "In 'Music' (/ˈmjuː.zɪk/), the 's' is voiced as a /z/ sound."
                    ),
                    ExamQuestion(
                        id = "q2_7",
                        question = "In the word 'KNIGHT', which letters are silent?",
                        options = listOf("k only", "k and gh", "gh only", "t only"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "In 'knight' (/naɪt/), the initial 'k' and the digraph 'gh' are both silent."
                    ),
                    ExamQuestion(
                        id = "q2_8",
                        question = "Which minimal pair contrasts the short /ɪ/ and long /iː/ vowel sounds?",
                        options = listOf("Ship vs Sheep", "Bat vs Bet", "Cat vs Cut", "Hot vs Hat"),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "'Ship' contains short lax /ɪ/ while 'Sheep' contains long tense /iː/."
                    )
                )
            ),
            Exam(
                id = "exm_3",
                title = "Advanced English Vocabulary, Idioms & Collocations",
                description = "Test your grasp on high-frequency idioms, academic vocabulary, and natural collocations.",
                teacherName = "Prof. Eleanor Vance",
                targetClass = "Class 10",
                subjectCategory = "Vocabulary & Idioms",
                durationMinutes = 20,
                totalMarks = 50,
                passingPercentage = 60,
                createdAt = "Nov 2026",
                dueDate = "In 3 Days",
                isPublished = true,
                questions = listOf(
                    ExamQuestion(
                        id = "q3_1",
                        question = "What is the meaning of the idiom 'To bite the bullet'?",
                        options = listOf(
                            "To engage in a physical fight",
                            "To face a difficult or unpleasant situation with courage",
                            "To make a hasty, impulsive decision",
                            "To waste valuable time on trivial matters"
                        ),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "'To bite the bullet' means to bravely accept an unpleasant or unavoidable grim reality."
                    ),
                    ExamQuestion(
                        id = "q3_2",
                        question = "Select the natural English collocation: 'The scientist made a ______ discovery.'",
                        options = listOf("groundbreaking", "earthfalling", "soilbreaking", "landcracking"),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "'Groundbreaking discovery' is the standard idiomatic collocation in academic and professional English."
                    ),
                    ExamQuestion(
                        id = "q3_3",
                        question = "Choose the word closest in meaning to 'UBIQUITOUS':",
                        options = listOf("Omnipresent", "Scarce", "Fictional", "Temporary"),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "Ubiquitous means found or existing everywhere at the same time (omnipresent)."
                    ),
                    ExamQuestion(
                        id = "q3_4",
                        question = "What does the expression 'Once in a blue moon' signify?",
                        options = listOf("Frequently", "Every month", "Very rarely", "During clear nights"),
                        correctOptionIndex = 2,
                        marks = 5,
                        explanation = "'Once in a blue moon' denotes an event that happens extremely rarely."
                    ),
                    ExamQuestion(
                        id = "q3_5",
                        question = "Which word correctly completes: 'She gave a very ______ and convincing argument.'",
                        options = listOf("eloquent", "clumsy", "murky", "hesitant"),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "Eloquent describes fluent, expressive, and persuasive speech or writing."
                    ),
                    ExamQuestion(
                        id = "q3_6",
                        question = "What is the meaning of the idiom 'Burn the midnight oil'?",
                        options = listOf("Cause a fire hazard", "Work or study late into the night", "Waste electric energy", "Cook an elaborate meal"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "'Burn the midnight oil' refers to working or studying late into the night."
                    ),
                    ExamQuestion(
                        id = "q3_7",
                        question = "Select the appropriate phrasal verb: 'We decided to ______ the meeting until next Tuesday.'",
                        options = listOf("call out", "put off", "take off", "look up"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "'Put off' means to postpone or delay an event."
                    ),
                    ExamQuestion(
                        id = "q3_8",
                        question = "What does the idiom 'See eye to eye' mean?",
                        options = listOf("To have strong eye contact", "To agree with someone completely", "To watch someone closely", "To challenge a rival"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "'To see eye to eye' means to have the same viewpoint or agree fully with someone."
                    ),
                    ExamQuestion(
                        id = "q3_9",
                        question = "Select the correct adjective for someone who recovers quickly from difficulties:",
                        options = listOf("Vulnerable", "Resilient", "Fragile", "Stagnant"),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "'Resilient' means able to withstand or recover quickly from difficult conditions."
                    ),
                    ExamQuestion(
                        id = "q3_10",
                        question = "Fill in the correct collocation: 'He paid me a sincere ______ on my presentation.'",
                        options = listOf("compliment", "complement", "agreement", "reprimand"),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "To 'pay a compliment' is the standard polite English collocation."
                    )
                )
            ),
            Exam(
                id = "exm_4",
                title = "Class 9 Conversational English & Sentence Structure Quiz",
                description = "Fundamental speaking etiquette, greeting responses, polite requests, and question tags.",
                teacherName = "Prof. Eleanor Vance",
                targetClass = "Class 9",
                subjectCategory = "Spoken English & Fluency",
                durationMinutes = 12,
                totalMarks = 30,
                passingPercentage = 60,
                createdAt = "Nov 2026",
                dueDate = "In 4 Days",
                isPublished = true,
                questions = listOf(
                    ExamQuestion(
                        id = "q4_1",
                        question = "What is the most polite way to ask for assistance in a formal setting?",
                        options = listOf(
                            "Help me now, please.",
                            "Could you possibly assist me with this document?",
                            "I want your help immediately.",
                            "Give me a hand here."
                        ),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "'Could you possibly...' is an established polite indirect request formula in English."
                    ),
                    ExamQuestion(
                        id = "q4_2",
                        question = "Select the correct question tag: 'You haven't seen my notebook, ______?'",
                        options = listOf("did you", "haven't you", "have you", "do you"),
                        correctOptionIndex = 2,
                        marks = 5,
                        explanation = "A negative main clause takes a positive question tag with the same auxiliary verb ('haven't' -> 'have you?')."
                    ),
                    ExamQuestion(
                        id = "q4_3",
                        question = "What is the natural reply to: 'How do you do?'",
                        options = listOf(
                            "I am doing my homework.",
                            "How do you do?",
                            "Yes, I do.",
                            "I am 16 years old."
                        ),
                        correctOptionIndex = 1,
                        marks = 5,
                        explanation = "In traditional formal English etiquette, the standard response to 'How do you do?' is 'How do you do?'."
                    ),
                    ExamQuestion(
                        id = "q4_4",
                        question = "Choose the correct connector: 'She was exhausted; ______, she finished the project.'",
                        options = listOf("nevertheless", "because", "so", "since"),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "'Nevertheless' signifies contrast with the preceding statement."
                    ),
                    ExamQuestion(
                        id = "q4_5",
                        question = "Select the appropriate response when someone says 'Thank you so much!':",
                        options = listOf(
                            "You're very welcome!",
                            "Why are you saying that?",
                            "No problem, you must pay.",
                            "Yes, I know."
                        ),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "'You're very welcome!' is the polite standard response to expressions of gratitude."
                    ),
                    ExamQuestion(
                        id = "q4_6",
                        question = "Choose the correct phrase for agreeing with a negative statement: 'I don't like bitter coffee.' - '______'",
                        options = listOf("Neither do I.", "So do I.", "Me too neither.", "Nor I am."),
                        correctOptionIndex = 0,
                        marks = 5,
                        explanation = "'Neither do I' is used to agree with a negative statement."
                    )
                )
            )
        )

    private fun loadInitialExams(): List<Exam> {
        val saved = appPreferences?.getExams()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultExams.filter { it.id !in savedIds }
            return saved + missingDefaults
        }
        appPreferences?.saveExams(defaultExams)
        return defaultExams
    }

    private val _exams = MutableStateFlow(loadInitialExams())
    val exams: StateFlow<List<Exam>> = _exams.asStateFlow()

    // Submissions and Completed Certificates
    private val defaultSubmissions = listOf(
            ExamSubmission(
                id = "sub_fariha_1",
                examId = "exm_grammar_8",
                examTitle = "English Grammar Test",
                studentId = "stu_fariha",
                studentName = "Fariha Yesmin",
                studentClass = "VIII",
                studentAvatar = "🎓",
                selectedAnswers = mapOf(
                    "qg8_1" to 1, "qg8_2" to 1, "qg8_3" to 0, "qg8_4" to 1,
                    "qg8_5" to 1, "qg8_6" to 1, "qg8_7" to 0, "qg8_8" to 3,
                    "qg8_9" to 1
                ),
                scoreObtained = 88,
                totalMarks = 100,
                percentage = 88,
                isPassed = true,
                grade = "A",
                performanceTitle = "Excellent Performance",
                timeTakenSeconds = 810,
                completedAt = "27 Nov 2026",
                certificateId = "SPK-2026-000368"
            ),
            ExamSubmission(
                id = "sub_exm_1",
                examId = "exm_1",
                examTitle = "Class 10 Comprehensive English Grammar & Tenses Test",
                studentId = "stu_alex_1",
                studentName = "Alex Morgan",
                studentClass = "Class 10",
                studentAvatar = "🦉",
                selectedAnswers = mapOf(
                    "q1_1" to 1, "q1_2" to 2, "q1_3" to 1, "q1_4" to 0, "q1_5" to 1,
                    "q1_6" to 1, "q1_7" to 1, "q1_8" to 1, "q1_9" to 1, "q1_10" to 0 // 9/10 correct = 45 marks
                ),
                scoreObtained = 45,
                totalMarks = 50,
                percentage = 90,
                isPassed = true,
                grade = "A+",
                performanceTitle = "Outstanding Distinction",
                timeTakenSeconds = 540,
                completedAt = "Today, 10:15 AM",
                certificateId = "SPK-EXM-2026-7841"
            ),
            ExamSubmission(
                id = "sub_exm_2",
                examId = "exm_1",
                examTitle = "Class 10 Comprehensive English Grammar & Tenses Test",
                studentId = "stu_sofia_2",
                studentName = "Sofia Martinez",
                studentClass = "Class 10",
                studentAvatar = "🦊",
                selectedAnswers = mapOf(
                    "q1_1" to 1, "q1_2" to 2, "q1_3" to 1, "q1_4" to 0, "q1_5" to 1,
                    "q1_6" to 1, "q1_7" to 1, "q1_8" to 1, "q1_9" to 0, "q1_10" to 1 // 40 marks
                ),
                scoreObtained = 40,
                totalMarks = 50,
                percentage = 80,
                isPassed = true,
                grade = "A",
                performanceTitle = "Distinction with Honors",
                timeTakenSeconds = 612,
                completedAt = "Yesterday, 3:30 PM",
                certificateId = "SPK-EXM-2026-6429"
            ),
            ExamSubmission(
                id = "sub_exm_3",
                examId = "exm_1",
                examTitle = "Class 10 Comprehensive English Grammar & Tenses Test",
                studentId = "stu_kenji_3",
                studentName = "Kenji Sato",
                studentClass = "Class 10",
                studentAvatar = "🦁",
                selectedAnswers = emptyMap(),
                scoreObtained = 35,
                totalMarks = 50,
                percentage = 70,
                isPassed = true,
                grade = "A",
                performanceTitle = "First Class Distinction",
                timeTakenSeconds = 720,
                completedAt = "Yesterday, 5:45 PM",
                certificateId = "SPK-EXM-2026-5120"
            )
        )

    private fun loadInitialSubmissions(): List<ExamSubmission> {
        val suppressedIds = appPreferences?.getSuppressedDefaultSubmissionIds() ?: emptySet()
        val saved = appPreferences?.getExamSubmissions()
        if (saved != null) {
            val validSaved = saved.filter { it.id.isNotBlank() && it.examId.isNotBlank() }
            val savedIds = validSaved.map { it.id }.toSet()
            val missingDefaults = defaultSubmissions.filter { it.id !in savedIds && it.id !in suppressedIds }
            return validSaved + missingDefaults
        }
        val initial = defaultSubmissions.filter { it.id !in suppressedIds }
        appPreferences?.saveExamSubmissions(initial)
        return initial
    }

    private val _examSubmissions = MutableStateFlow(loadInitialSubmissions())
    val examSubmissions: StateFlow<List<ExamSubmission>> = _examSubmissions.asStateFlow()

    fun createExam(
        title: String,
        description: String,
        teacherName: String,
        targetClass: String,
        subjectCategory: String,
        durationMinutes: Int,
        passingPercentage: Int = 60,
        questions: List<ExamQuestion>,
        availableFromMillis: Long = 0L,
        availableUntilMillis: Long = 0L,
        dueDate: String = "Next Week",
        autoDeclareResults: Boolean = true
    ): Exam {
        val totalMarks = questions.sumOf { it.marks }.let { if (it > 0) it else 50 }
        val newExam = Exam(
            id = "exm_${System.currentTimeMillis()}",
            title = title.trim(),
            description = description.trim(),
            teacherName = teacherName.ifBlank { "Prof. Eleanor Vance" },
            targetClass = targetClass.trim().ifBlank { AcademicClasses.DEFAULT_CLASS },
            subjectCategory = subjectCategory.ifBlank { "English Grammar" },
            durationMinutes = if (durationMinutes > 0) durationMinutes else 15,
            totalMarks = totalMarks,
            passingPercentage = passingPercentage,
            questions = questions,
            createdAt = "Nov 2026",
            dueDate = dueDate,
            isPublished = true,
            availableFromMillis = availableFromMillis,
            availableUntilMillis = availableUntilMillis,
            autoDeclareResults = autoDeclareResults,
            resultsDeclared = autoDeclareResults,
            resultsDeclaredAtMillis = 0L
        )
        _exams.value = listOf(newExam) + _exams.value
        appPreferences?.saveExams(_exams.value)
        return newExam
    }

    fun updateExam(
        examId: String,
        title: String,
        description: String,
        targetClass: String,
        subjectCategory: String,
        durationMinutes: Int,
        passingPercentage: Int,
        questions: List<ExamQuestion>,
        availableFromMillis: Long = 0L,
        availableUntilMillis: Long = 0L,
        dueDate: String? = null,
        autoDeclareResults: Boolean? = null
    ): Exam? {
        val current = _exams.value.toMutableList()
        val normExamId = examId.trim()
        val idx = current.indexOfFirst { it.id.trim().equals(normExamId, ignoreCase = true) }
        if (idx < 0) return null
        val existing = current[idx]
        val totalMarks = questions.sumOf { it.marks }.let { if (it > 0) it else existing.totalMarks }
        val resolvedAutoDeclare = autoDeclareResults ?: existing.autoDeclareResults
        val resolvedDeclared = when {
            resolvedAutoDeclare -> true
            existing.autoDeclareResults && !resolvedAutoDeclare -> false
            else -> existing.resultsDeclared
        }
        val resolvedDeclaredAt = if (resolvedDeclared) existing.resultsDeclaredAtMillis else 0L
        val updated = existing.copy(
            title = title.trim(),
            description = description.trim(),
            targetClass = targetClass.trim().ifBlank { AcademicClasses.DEFAULT_CLASS },
            subjectCategory = subjectCategory.ifBlank { existing.subjectCategory },
            durationMinutes = if (durationMinutes > 0) durationMinutes else existing.durationMinutes,
            totalMarks = totalMarks,
            passingPercentage = passingPercentage,
            questions = questions,
            dueDate = dueDate ?: existing.dueDate,
            availableFromMillis = availableFromMillis,
            availableUntilMillis = availableUntilMillis,
            autoDeclareResults = resolvedAutoDeclare,
            resultsDeclared = resolvedDeclared,
            resultsDeclaredAtMillis = resolvedDeclaredAt
        )
        current[idx] = updated
        _exams.value = current
        appPreferences?.saveExams(current)
        return updated
    }

    fun setExamResultsDeclared(examId: String, declared: Boolean): Exam? {
        val current = _exams.value.toMutableList()
        val normExamId = examId.trim()
        val idx = current.indexOfFirst { it.id.trim().equals(normExamId, ignoreCase = true) }
        if (idx < 0) return null
        val existing = current[idx]
        val updated = existing.copy(
            // If hiding/undeclaring results, ensure exam is in manual mode so results actually stay hidden
            autoDeclareResults = if (!declared) false else existing.autoDeclareResults,
            resultsDeclared = declared,
            resultsDeclaredAtMillis = if (declared) System.currentTimeMillis() else 0L
        )
        current[idx] = updated
        _exams.value = current
        appPreferences?.saveExams(current)
        return updated
    }

    fun setExamResultDeclarationMode(examId: String, autoDeclareResults: Boolean): Exam? {
        val current = _exams.value.toMutableList()
        val normExamId = examId.trim()
        val idx = current.indexOfFirst { it.id.trim().equals(normExamId, ignoreCase = true) }
        if (idx < 0) return null
        val existing = current[idx]
        val updated = existing.copy(
            autoDeclareResults = autoDeclareResults,
            resultsDeclared = if (autoDeclareResults) true else false,
            resultsDeclaredAtMillis = if (autoDeclareResults) existing.resultsDeclaredAtMillis else 0L
        )
        current[idx] = updated
        _exams.value = current
        appPreferences?.saveExams(current)
        return updated
    }

    fun deleteExam(examId: String) {
        val normExamId = examId.trim()
        _exams.value = _exams.value.filterNot { it.id.trim().equals(normExamId, ignoreCase = true) }
        _examSubmissions.value = _examSubmissions.value.filterNot { it.examId.trim().equals(normExamId, ignoreCase = true) }
        appPreferences?.saveExams(_exams.value)
        appPreferences?.saveExamSubmissions(_examSubmissions.value)
    }

    fun submitExam(
        examId: String,
        studentId: String,
        studentName: String,
        studentClass: String,
        studentAvatar: String,
        selectedAnswers: Map<String, Int>,
        timeTakenSeconds: Int,
        writtenAnswers: Map<String, String> = emptyMap(),
        fallbackExam: Exam? = null
    ): ExamSubmission {
        val cleanExamId = examId.trim()
        val exam = _exams.value.find { it.id.trim().equals(cleanExamId, ignoreCase = true) }
            ?: fallbackExam?.takeIf { it.id.trim().equals(cleanExamId, ignoreCase = true) }
            ?: Exam(
                id = cleanExamId,
                title = fallbackExam?.title?.ifBlank { "Online Exam" } ?: "Online Exam",
                description = "",
                teacherName = "Faculty",
                targetClass = studentClass
            )

        var calculatedScore = 0
        var totalMarksPossible = 0

        exam.questions.forEach { q ->
            totalMarksPossible += q.marks
            if (q.questionType == ExamQuestionType.MCQ) {
                val selected = selectedAnswers[q.id]
                if (selected != null && selected == q.correctOptionIndex) {
                    calculatedScore += q.marks
                }
            }
        }
        if (totalMarksPossible <= 0) totalMarksPossible = exam.totalMarks

        val cleanedWritten = writtenAnswers
            .mapValues { it.value.trim() }
            .filterValues { it.isNotEmpty() }

        val hasLongQuestions = exam.hasLongQuestions
        val gradingStatus = if (hasLongQuestions) "PENDING_REVIEW" else "AUTO_GRADED"

        val percentage = if (totalMarksPossible > 0) (calculatedScore * 100) / totalMarksPossible else 0
        val isPassed = !hasLongQuestions && percentage >= exam.passingPercentage

        val grade = computeExamGrade(percentage, isPassed)
        val performanceTitle = computeExamPerformanceTitle(percentage, isPassed)

        val randomCertNum = String.format("%06d", (100..999999).random())
        val certificateId = "SPK-2026-$randomCertNum"

        val resolvedExamId = exam.id.trim().ifBlank { cleanExamId }
        val submission = ExamSubmission(
            id = "sub_exm_${System.currentTimeMillis()}",
            examId = resolvedExamId,
            examTitle = exam.title,
            studentId = studentId.trim(),
            studentName = studentName.trim(),
            studentClass = studentClass.trim(),
            studentAvatar = studentAvatar,
            selectedAnswers = selectedAnswers,
            writtenAnswers = cleanedWritten,
            longAnswerScores = emptyMap(),
            gradingStatus = gradingStatus,
            teacherFeedback = "",
            scoreObtained = calculatedScore,
            totalMarks = totalMarksPossible,
            percentage = percentage,
            isPassed = isPassed,
            grade = grade,
            performanceTitle = performanceTitle,
            timeTakenSeconds = timeTakenSeconds,
            completedAt = "Today",
            certificateId = certificateId
        )

        // Replace any existing submission for this student on this exam, or prepend
        val normStudentId = studentId.trim()
        val normStudentName = studentName.trim()
        val normResolvedExamId = resolvedExamId.lowercase()
        _examSubmissions.value = listOf(submission) + _examSubmissions.value.filterNot {
            it.examId.trim().lowercase() == normResolvedExamId && (
                (normStudentId.isNotEmpty() && it.studentId.trim().equals(normStudentId, ignoreCase = true)) ||
                    (normStudentId.equals("std_001", ignoreCase = true) && it.studentId.trim().equals("stu_alex_1", ignoreCase = true)) ||
                    (normStudentId.equals("stu_alex_1", ignoreCase = true) && it.studentId.trim().equals("std_001", ignoreCase = true)) ||
                    (normStudentName.isNotEmpty() && it.studentName.trim().equals(normStudentName, ignoreCase = true))
                )
        }
        appPreferences?.saveExamSubmissions(_examSubmissions.value)

        return submission
    }

    fun gradeExamSubmission(
        submissionId: String,
        longAnswerScores: Map<String, Int>,
        teacherFeedback: String = ""
    ): ExamSubmission? {
        val currentList = _examSubmissions.value.toMutableList()
        val idx = currentList.indexOfFirst { it.id == submissionId }
        if (idx < 0) return null

        val existing = currentList[idx]
        val exam = _exams.value.find { it.id == existing.examId }

        var recalculatedScore = 0
        var totalMarksPossible = 0
        val clampedLongScores = mutableMapOf<String, Int>()

        if (exam != null && exam.questions.isNotEmpty()) {
            exam.questions.forEach { q ->
                totalMarksPossible += q.marks
                if (q.questionType == ExamQuestionType.LONG_ANSWER) {
                    val awarded = (longAnswerScores[q.id] ?: 0).coerceIn(0, q.marks)
                    clampedLongScores[q.id] = awarded
                    recalculatedScore += awarded
                } else {
                    val selected = existing.selectedAnswers[q.id]
                    if (selected != null && selected == q.correctOptionIndex) {
                        recalculatedScore += q.marks
                    }
                }
            }
        } else {
            longAnswerScores.forEach { (k, v) ->
                val clean = v.coerceAtLeast(0)
                clampedLongScores[k] = clean
                recalculatedScore += clean
            }
            totalMarksPossible = existing.totalMarks
        }

        if (totalMarksPossible <= 0) totalMarksPossible = existing.totalMarks.coerceAtLeast(1)
        val passingPct = exam?.passingPercentage ?: 60
        val percentage = (recalculatedScore * 100) / totalMarksPossible
        val isPassed = percentage >= passingPct

        val updated = existing.copy(
            longAnswerScores = clampedLongScores,
            gradingStatus = "GRADED",
            teacherFeedback = teacherFeedback.trim(),
            scoreObtained = recalculatedScore,
            totalMarks = totalMarksPossible,
            percentage = percentage,
            isPassed = isPassed,
            grade = computeExamGrade(percentage, isPassed),
            performanceTitle = computeExamPerformanceTitle(percentage, isPassed)
        )

        currentList[idx] = updated
        _examSubmissions.value = currentList
        appPreferences?.saveExamSubmissions(currentList)
        return updated
    }

    private fun computeExamGrade(percentage: Int, isPassed: Boolean = false): String = when {
        percentage >= 90 -> "A+"
        percentage >= 80 -> "A"
        percentage >= 70 -> "B+"
        percentage >= 60 -> "B"
        percentage >= 50 -> "C"
        percentage >= 40 -> "D"
        isPassed -> "D"
        else -> "F"
    }

    private fun computeExamPerformanceTitle(percentage: Int, isPassed: Boolean = false): String = when {
        percentage >= 90 -> "Outstanding Performance"
        percentage >= 80 -> "Excellent Performance"
        percentage >= 70 -> "First Class Distinction"
        percentage >= 60 -> "Higher Merit"
        percentage >= 50 -> "Merit Pass"
        percentage >= 40 -> "Passing Grade"
        isPassed -> "Passing Grade"
        else -> "Course Completion"
    }


    // Submissions for Teacher Review
    private val _submissions = MutableStateFlow(
        listOf(
            StudentSubmission(
                id = "sub_1",
                assignmentId = "asg_1",
                studentName = "Alex Morgan",
                studentAvatar = "🦉",
                audioDurationSeconds = 142,
                studentTranscript = "Hello Professor, today I want to share my thoughts on reducing single-use plastics. In my household, we replaced all plastic grocery bags with canvas totes and started carrying reusable stainless steel water bottles.",
                submittedDate = "Today, 10:24 AM",
                score = null,
                teacherFeedback = null,
                status = "PENDING"
            ),
            StudentSubmission(
                id = "sub_2",
                assignmentId = "asg_1",
                studentName = "Sofia Martinez",
                studentAvatar = "🦊",
                audioDurationSeconds = 160,
                studentTranscript = "Good morning everyone. Climate change requires collective commitment. In our neighborhood, we organized a weekend community composting drive.",
                submittedDate = "Yesterday, 4:15 PM",
                score = 92,
                teacherFeedback = "Superb diction, Sofia! Your pacing was very natural and expressive.",
                status = "GRADED"
            ),
            StudentSubmission(
                id = "sub_3",
                assignmentId = "asg_1",
                studentName = "Kenji Sato",
                studentAvatar = "🐼",
                audioDurationSeconds = 110,
                studentTranscript = "I believe we can save energy by walking or taking the electric tram instead of driving private cars every morning.",
                submittedDate = "Yesterday, 2:30 PM",
                score = 85,
                teacherFeedback = "Good vocabulary! Watch the rhythm on multi-syllable adjectives like 'electric'.",
                status = "GRADED"
            )
        )
    )
    val submissions: StateFlow<List<StudentSubmission>> = _submissions.asStateFlow()

    // Live Classes
    private val _liveClasses = MutableStateFlow(
        listOf(
            LiveClassSession("lc_1", "Live Conversational Debate: Remote Work vs Office", "Prof. Eleanor Vance", "Today at 7:00 PM", 45, "Interactive group discussion focusing on argumentation and polite disagreement phrases.", "UPCOMING", 18),
            LiveClassSession("lc_2", "Mastering British vs American Intonation", "Dr. Marcus Reed", "Tomorrow at 4:30 PM", 60, "Live ear-training and speech resonance workshop with real-time student participation.", "UPCOMING", 26),
            LiveClassSession("lc_3", "Idiomatic English in Real-World Situations", "Prof. Chloe Bennett", "Yesterday", 45, "Review of 20 modern colloquial expressions used by native speakers.", "COMPLETED", 32)
        )
    )
    val liveClasses: StateFlow<List<LiveClassSession>> = _liveClasses.asStateFlow()

    // Announcements
    private val _announcements = MutableStateFlow(
        listOf(
            AnnouncementItem("an_1", "Weekly Spoken English Tournament Begins!", "Compete in the 30-Second Speaking Challenge to win 500 bonus XP and the Diamond League crown.", "Admin", "2 hours ago", isUrgent = true),
            AnnouncementItem("an_2", "New Roleplay Scenarios Added", "Check out the new Hotel Check-in and Job Interview dialogues in your Speaking Hub.", "Teacher Team", "1 day ago"),
            AnnouncementItem("an_3", "System Maintenance Notice", "Server maintenance scheduled on Sunday 2:00 AM UTC for 15 minutes. Offline mode will remain fully accessible.", "System Admin", "3 days ago")
        )
    )
    val announcements: StateFlow<List<AnnouncementItem>> = _announcements.asStateFlow()

    // Leaderboard state
    private val _leaderboard = MutableStateFlow<List<LeaderboardUser>>(emptyList())
    val leaderboard: StateFlow<List<LeaderboardUser>> = _leaderboard.asStateFlow()

    // Achievement Badges (dynamically computed from live student progress)
    private val _badges = MutableStateFlow<List<AchievementBadge>>(emptyList())
    val badges: StateFlow<List<AchievementBadge>> = _badges.asStateFlow()

    private val defaultStudents = listOf(
        StudentManagementInfo("std_001", "Alex Morgan", "alex.morgan@linguaquest.edu", "🦉", "Class 10", LearningLevel.INTERMEDIATE, true, 82, 85, 79, 88, 86, 90, 7, 1450, "Nov 2026", "Consistently practices speaking. Excellent rhythm and confidence.", "1234"),
        StudentManagementInfo("std_002", "Elena Rostova", "elena.r@linguaquest.edu", "🦄", "Class 10", LearningLevel.ADVANCED, true, 94, 96, 92, 90, 95, 96, 19, 2850, "Oct 2026", "Top class fluency. Demonstrates near-native sentence intonation.", "1234"),
        StudentManagementInfo("std_003", "David Chen", "david.c@linguaquest.edu", "🐯", "Class 9", LearningLevel.UPPER_INTERMEDIATE, true, 88, 89, 85, 91, 87, 92, 14, 2420, "Oct 2026", "Strong analytical vocabulary. Recommended for advanced debate roleplays.", "1234"),
        StudentManagementInfo("std_004", "Amira Al-Mansoor", "amira.m@linguaquest.edu", "🦁", "Class 10", LearningLevel.INTERMEDIATE, true, 78, 80, 74, 82, 80, 85, 8, 1390, "Nov 2026", "Needs extra practice on past tense irregular verbs and voiced /th/ sounds.", "1234"),
        StudentManagementInfo("std_005", "Lucas Silva", "lucas.s@linguaquest.edu", "🐺", "Class 8", LearningLevel.PRE_INTERMEDIATE, true, 71, 72, 68, 75, 74, 80, 5, 1210, "Nov 2026", "Improving quickly. Benefit from daily sentence builder and word match games.", "1234"),
        StudentManagementInfo("std_006", "Hana Tanaka", "hana.t@linguaquest.edu", "🌸", "Class 7", LearningLevel.PRE_INTERMEDIATE, false, 65, 68, 62, 70, 71, 76, 3, 980, "Nov 2026", "Temporarily paused. Needs supportive speaking drills on basic greetings.", "1234")
    )

    private data class LeaderboardDraft(
        val id: String,
        val name: String,
        val avatarEmoji: String,
        val xp: Int,
        val streak: Int,
        val league: String,
        val isCurrentUser: Boolean,
        val studentClass: String,
        val cefrLevel: String
    )

    private fun generateLeaderboard(
        students: List<StudentManagementInfo>,
        activeProfile: StudentProfile,
        curUser: User
    ): List<LeaderboardUser> {
        val activeStudentId = if (curUser.role == Role.STUDENT) curUser.id else activeProfile.userId

        val activeList = students.filter { it.isActive }
        val allStudents = if (curUser.role == Role.STUDENT && activeList.none { it.id == curUser.id || it.email.equals(curUser.email, ignoreCase = true) }) {
            activeList + StudentManagementInfo(
                id = curUser.id,
                name = curUser.name,
                email = curUser.email,
                avatarEmoji = curUser.avatarEmoji,
                batch = curUser.batch,
                level = activeProfile.currentLevel,
                isActive = true,
                speakingScore = activeProfile.speakingScore,
                pronunciationScore = activeProfile.pronunciationScore,
                fluencyScore = activeProfile.fluencyScore,
                grammarScore = activeProfile.grammarScore,
                vocabularyScore = activeProfile.vocabularyScore,
                listeningScore = activeProfile.listeningScore,
                streakDays = activeProfile.streakDays,
                xpPoints = activeProfile.xpPoints,
                joinedDate = curUser.joinedDate
            )
        } else {
            activeList
        }

        val drafts = allStudents.map { s ->
            val isCur = (s.id == activeStudentId || s.email.equals(curUser.email, ignoreCase = true) || (curUser.role == Role.STUDENT && s.id == curUser.id))
            val xp = if (isCur && curUser.role == Role.STUDENT) activeProfile.xpPoints else s.xpPoints
            val streak = if (isCur && curUser.role == Role.STUDENT) activeProfile.streakDays else s.streakDays
            val league = when {
                xp >= 2500 -> "Diamond League"
                xp >= 1800 -> "Platinum League"
                xp >= 1200 -> "Gold League"
                xp >= 700 -> "Silver League"
                else -> "Bronze League"
            }
            val cefr = if (isCur && curUser.role == Role.STUDENT) activeProfile.currentLevel.cefr else s.level.cefr
            LeaderboardDraft(
                id = s.id,
                name = s.name,
                avatarEmoji = s.avatarEmoji,
                xp = xp,
                streak = streak,
                league = league,
                isCurrentUser = isCur,
                studentClass = s.batch,
                cefrLevel = cefr
            )
        }

        val sorted = drafts.sortedWith(
            compareByDescending<LeaderboardDraft> { it.xp }
                .thenByDescending { it.streak }
        )

        return sorted.mapIndexed { index, draft ->
            LeaderboardUser(
                rank = index + 1,
                name = draft.name,
                avatarEmoji = draft.avatarEmoji,
                xp = draft.xp,
                streak = draft.streak,
                league = draft.league,
                isCurrentUser = draft.isCurrentUser,
                studentClass = draft.studentClass,
                studentId = draft.id,
                cefrLevel = draft.cefrLevel
            )
        }
    }

    fun refreshLeaderboard() {
        _leaderboard.value = generateLeaderboard(_adminStudents.value, _studentProfile.value, _currentUser.value)
        refreshAchievementBadges()
    }

    fun refreshAchievementBadges() {
        val profile = _studentProfile.value
        val adv = _adventureProgress.value
        val clearedStages = maxOf(profile.completedStagesCount, adv.completedLevelIds.size)

        val streakProgress = (profile.streakDays / 7f).coerceIn(0f, 1f)
        val speechProgress = (((profile.speakingScore / 85f).coerceIn(0f, 1f) + (profile.speakingPracticeMinutes / 60f).coerceIn(0f, 1f)) / 2f).coerceIn(0f, 1f)
        val vocabProgress = (profile.vocabularyScore / 85f).coerceIn(0f, 1f)
        val stageProgress = (clearedStages / 10f).coerceIn(0f, 1f)
        val pronProgress = (profile.pronunciationScore / 90f).coerceIn(0f, 1f)
        val xpProgress = (profile.xpPoints / 2000f).coerceIn(0f, 1f)

        _badges.value = listOf(
            AchievementBadge(
                id = "b1",
                title = "7-Day Streak Warrior",
                description = "Practice spoken English for 7 days (${profile.streakDays}/7 days)",
                iconEmoji = "🔥",
                isUnlocked = profile.streakDays >= 7,
                progress = streakProgress
            ),
            AchievementBadge(
                id = "b2",
                title = "Speech Virtuoso",
                description = "Reach 85%+ speaking & 60m practice (${profile.speakingScore}% • ${profile.speakingPracticeMinutes}m)",
                iconEmoji = "🎙️",
                isUnlocked = profile.speakingScore >= 85 && profile.speakingPracticeMinutes >= 60,
                progress = speechProgress
            ),
            AchievementBadge(
                id = "b3",
                title = "Word Wizard",
                description = "Achieve 85%+ Vocabulary Breadth (${profile.vocabularyScore}% / 85%)",
                iconEmoji = "📚",
                isUnlocked = profile.vocabularyScore >= 85,
                progress = vocabProgress
            ),
            AchievementBadge(
                id = "b4",
                title = "Stage Conqueror",
                description = "Clear 10 speaking & adventure stages ($clearedStages/10 stages)",
                iconEmoji = "🎭",
                isUnlocked = clearedStages >= 10,
                progress = stageProgress
            ),
            AchievementBadge(
                id = "b5",
                title = "Pronunciation Ace",
                description = "Achieve 90%+ Pronunciation Accuracy (${profile.pronunciationScore}% / 90%)",
                iconEmoji = "🎯",
                isUnlocked = profile.pronunciationScore >= 90,
                progress = pronProgress
            ),
            AchievementBadge(
                id = "b6",
                title = "XP Grandmaster",
                description = "Earn 2,000+ Total XP in Spoken English (${profile.xpPoints}/2,000 XP)",
                iconEmoji = "🌟",
                isUnlocked = profile.xpPoints >= 2000,
                progress = xpProgress
            )
        )
    }

    private val defaultTeachers = listOf(
        User("tch_001", "Prof. Eleanor Vance", "e.vance@linguaquest.edu", Role.TEACHER, "👩‍🏫", "Class 10 & 9", true, securityPin = "7321"),
        User("tch_002", "Dr. Marcus Reed", "m.reed@linguaquest.edu", Role.TEACHER, "👨‍🏫", "Class 8 & 7", true, securityPin = "7321"),
        User("tch_003", "Prof. Chloe Bennett", "c.bennett@linguaquest.edu", Role.TEACHER, "👩‍💼", "Class 11 & 12", true, securityPin = "7321")
    )

    private fun loadInitialStudents(): List<StudentManagementInfo> {
        val saved = appPreferences?.getStudents()
        if (saved != null) {
            return saved.filterNot { isStudentTombstoned(it.id, it.email) }
        }
        val initial = defaultStudents.filterNot { isStudentTombstoned(it.id, it.email) }
        appPreferences?.saveStudents(initial)
        return initial
    }

    private fun loadInitialTeachers(): List<User> {
        val saved = appPreferences?.getTeachers()
        if (saved != null) {
            return saved.filterNot { isTeacherTombstoned(it.id, it.email) }
        }
        val initial = defaultTeachers.filterNot { isTeacherTombstoned(it.id, it.email) }
        appPreferences?.saveTeachers(initial)
        return initial
    }

    // Admin & Teacher Managed Students
    private val _adminStudents = MutableStateFlow(loadInitialStudents())
    val adminStudents: StateFlow<List<StudentManagementInfo>> = _adminStudents.asStateFlow()

    // Admin Managed Teachers
    private val _adminTeachers = MutableStateFlow(loadInitialTeachers())
    val adminTeachers: StateFlow<List<User>> = _adminTeachers.asStateFlow()

    // Admin & Teacher Managed Classes
    private val _academicClasses = MutableStateFlow(
        AcademicClasses.sortClasses(appPreferences?.getClasses() ?: AcademicClasses.DEFAULT_CLASSES)
    )
    val academicClasses: StateFlow<List<String>> = _academicClasses.asStateFlow()

    // Self-registration permissions (Admin controllable)
    private val _allowStudentRegistration = MutableStateFlow(true)
    val allowStudentRegistration: StateFlow<Boolean> = _allowStudentRegistration.asStateFlow()

    private val _allowTeacherRegistration = MutableStateFlow(false)
    val allowTeacherRegistration: StateFlow<Boolean> = _allowTeacherRegistration.asStateFlow()

    fun setAllowStudentRegistration(allow: Boolean) {
        _allowStudentRegistration.value = allow
    }

    fun setAllowTeacherRegistration(allow: Boolean) {
        _allowTeacherRegistration.value = allow
    }

    // Dynamic Game Content Collections - 5 Interactive Vocabulary Challenge Modes
    private val defaultWordMatchChallenges = listOf(
        // 1. Meaning Matching (wm_1..6 preserved for backward compatibility)
        WordMatchChallenge(
            id = "wm_1", word = "Eloquence", definition = "Fluent or persuasive speaking and writing",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🎙️",
            synonym = "Fluency", antonym = "Inarticulateness",
            distractors = listOf("Physical strength and speed", "Quiet hesitation in speech", "Written mathematical proof")
        ),
        WordMatchChallenge(
            id = "wm_2", word = "Resilience", definition = "Ability to recover quickly from hardship",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🌱",
            synonym = "Toughness", antonym = "Fragility",
            distractors = listOf("Giving up after the first mistake", "Speaking without thinking", "Avoiding every challenge")
        ),
        WordMatchChallenge(
            id = "wm_3", word = "Articulation", definition = "Clear and effective pronunciation of words",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🗣️",
            synonym = "Clarity", antonym = "Mumbling",
            distractors = listOf("Reading silently in a library", "Writing in cursive script", "Drawing geometric diagrams")
        ),
        WordMatchChallenge(
            id = "wm_4", word = "Pragmatic", definition = "Sensible and practical rather than theoretical",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🧭",
            synonym = "Practical", antonym = "Idealistic",
            distractors = listOf("Filled with wild imagination", "Impossible to understand", "Strictly following old traditions")
        ),
        WordMatchChallenge(
            id = "wm_5", word = "Meticulous", definition = "Showing great attention to detail and care",
            category = "General", createdBy = "Prof. Eleanor Vance",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🔍",
            synonym = "Thorough", antonym = "Careless",
            distractors = listOf("Doing work in a rush", "Forgetting key instructions", "Guessing without checking")
        ),
        WordMatchChallenge(
            id = "wm_6", word = "Serendipity", definition = "Finding pleasant things unexpectedly",
            category = "General", createdBy = "Dean Arthur Pendelton",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🍀",
            synonym = "Good fortune", antonym = "Misfortune",
            distractors = listOf("Careful long-term scheduling", "Disappointment after hard work", "Losing something valuable")
        ),
        WordMatchChallenge(
            id = "wm_7", word = "Empathy", definition = "Understanding and sharing another person's feelings",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🤝",
            synonym = "Compassion", antonym = "Indifference",
            distractors = listOf("Ignoring everyone around you", "Competing fiercely for prizes", "Memorizing historical dates")
        ),
        WordMatchChallenge(
            id = "wm_8", word = "Curiosity", definition = "Strong desire to learn or discover something new",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "✨",
            synonym = "Inquisitiveness", antonym = "Apathy",
            distractors = listOf("Refusing to ask questions", "Sleeping through the afternoon", "Repeating the same mistake")
        ),
        WordMatchChallenge(
            id = "wm_9", word = "Perseverance", definition = "Continued steady effort despite obstacles or delays",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "⛰️",
            synonym = "Persistence", antonym = "Surrender",
            distractors = listOf("Stopping as soon as work gets hard", "Talking loudly in class", "Choosing the easiest shortcut")
        ),
        WordMatchChallenge(
            id = "wm_10", word = "Collaborate", definition = "Work jointly with others toward a shared goal",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🧩",
            synonym = "Cooperate", antonym = "Oppose",
            distractors = listOf("Working strictly alone in silence", "Canceling a team meeting", "Hiding notes from classmates")
        ),
        WordMatchChallenge(
            id = "wm_11", word = "Innovate", definition = "Introduce fresh ideas, methods, or original solutions",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "💡",
            synonym = "Invent", antonym = "Imitate",
            distractors = listOf("Copying an old answer word for word", "Deleting finished homework", "Avoiding new technology")
        ),
        WordMatchChallenge(
            id = "wm_12", word = "Integrity", definition = "Honesty and strong moral principles in daily action",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "⚖️",
            synonym = "Honesty", antonym = "Deceit",
            distractors = listOf("Breaking promises when convenient", "Collecting rare postage stamps", "Speaking at a fast pace")
        ),
        WordMatchChallenge(
            id = "wm_13", word = "Adaptable", definition = "Able to adjust smoothly to changing conditions",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🌊",
            synonym = "Flexible", antonym = "Rigid",
            distractors = listOf("Refusing to change any habit", "Forgetting familiar routines", "Measuring distances accurately")
        ),
        WordMatchChallenge(
            id = "wm_14", word = "Lucid", definition = "Expressed clearly and very easy to understand",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "💎",
            synonym = "Clear", antonym = "Confusing",
            distractors = listOf("Written in a secret code", "Spoken too softly to hear", "Filled with spelling errors")
        ),
        WordMatchChallenge(
            id = "wm_15", word = "Altruism", definition = "Selfless concern for the wellbeing of other people",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "❤️",
            synonym = "Selflessness", antonym = "Selfishness",
            distractors = listOf("Keeping every reward for yourself", "Studying ancient architecture", "Traveling across continents")
        ),
        WordMatchChallenge(
            id = "wm_16", word = "Catalyst", definition = "Something that sparks rapid progress or positive change",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "⚡",
            synonym = "Spark", antonym = "Obstacle",
            distractors = listOf("A heavy stone that slows movement", "A quiet afternoon nap", "A list of classroom rules")
        ),
        WordMatchChallenge(
            id = "wm_17", word = "Synthesize", definition = "Combine separate ideas into one unified whole",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🧪",
            synonym = "Integrate", antonym = "Separate",
            distractors = listOf("Splitting a book into loose pages", "Forgetting a memorized speech", "Erasing notes on a whiteboard")
        ),
        WordMatchChallenge(
            id = "wm_18", word = "Tenacious", definition = "Holding firmly to a goal without giving up easily",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🦁",
            synonym = "Determined", antonym = "Hesitant",
            distractors = listOf("Changing your mind every minute", "Walking slowly through a park", "Losing focus during a quiz")
        ),
        WordMatchChallenge(
            id = "wm_19", word = "Concise", definition = "Giving lots of information clearly in just a few words",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "✂️",
            synonym = "Brief", antonym = "Wordy",
            distractors = listOf("Repeating the same story ten times", "Whispering behind a curtain", "Drawing colorful borders")
        ),
        WordMatchChallenge(
            id = "wm_20", word = "Gratitude", definition = "Warm feeling of thankfulness and appreciation",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.MEANING_MATCHING.name, pictureEmoji = "🙏",
            synonym = "Thankfulness", antonym = "Ingratitude",
            distractors = listOf("Complaining about every gift", "Running a long marathon", "Organizing metal tools")
        ),

        // 2. Picture Matching
        WordMatchChallenge(
            id = "wm_pic_1", word = "Telescope", definition = "Optical instrument for viewing distant stars",
            category = "Science", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🔭",
            distractors = listOf("Microscope", "Compass", "Thermometer")
        ),
        WordMatchChallenge(
            id = "wm_pic_2", word = "Compass", definition = "Navigation tool showing magnetic north",
            category = "Travel", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🧭",
            distractors = listOf("Stopwatch", "Telescope", "Anchor")
        ),
        WordMatchChallenge(
            id = "wm_pic_3", word = "Volcano", definition = "Mountain with an opening that erupts lava",
            category = "Nature", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🌋",
            distractors = listOf("Waterfall", "Glacier", "Desert")
        ),
        WordMatchChallenge(
            id = "wm_pic_4", word = "Microscope", definition = "Lab instrument used to magnify tiny cells",
            category = "Science", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🔬",
            distractors = listOf("Binoculars", "Stethoscope", "Camera")
        ),
        WordMatchChallenge(
            id = "wm_pic_5", word = "Trophy", definition = "Award cup given for winning a competition",
            category = "Achievements", createdBy = "Prof. Eleanor Vance",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🏆",
            distractors = listOf("Briefcase", "Lantern", "Hourglass")
        ),
        WordMatchChallenge(
            id = "wm_pic_6", word = "Lighthouse", definition = "Tall coastal tower guiding ships safely",
            category = "Travel", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🗼",
            distractors = listOf("Windmill", "Bridge", "Fountain")
        ),
        WordMatchChallenge(
            id = "wm_pic_7", word = "Stethoscope", definition = "Medical tool used by doctors to listen to heartbeats",
            category = "Science", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🩺",
            distractors = listOf("Microscope", "Thermometer", "Headphones")
        ),
        WordMatchChallenge(
            id = "wm_pic_8", word = "Hourglass", definition = "Sand timer used to measure passing minutes",
            category = "History", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "⏳",
            distractors = listOf("Compass", "Lantern", "Telescope")
        ),
        WordMatchChallenge(
            id = "wm_pic_9", word = "Anchor", definition = "Heavy metal hook that keeps a ship in place",
            category = "Travel", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "⚓",
            distractors = listOf("Paddle", "Compass", "Bridge")
        ),
        WordMatchChallenge(
            id = "wm_pic_10", word = "Umbrella", definition = "Folding canopy that shields you from rain or sun",
            category = "Daily Life", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "☂️",
            distractors = listOf("Parachute", "Backpack", "Raincoat")
        ),
        WordMatchChallenge(
            id = "wm_pic_11", word = "Backpack", definition = "Bag carried on the shoulders for books or travel",
            category = "Daily Life", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🎒",
            distractors = listOf("Briefcase", "Suitcase", "Envelope")
        ),
        WordMatchChallenge(
            id = "wm_pic_12", word = "Parachute", definition = "Fabric canopy used to descend safely through the air",
            category = "Travel", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🪂",
            distractors = listOf("Umbrella", "Balloon", "Helicopter")
        ),
        WordMatchChallenge(
            id = "wm_pic_13", word = "Violin", definition = "Four-stringed wooden instrument played with a bow",
            category = "Music", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🎻",
            distractors = listOf("Trumpet", "Keyboard", "Drum")
        ),
        WordMatchChallenge(
            id = "wm_pic_14", word = "Lantern", definition = "Portable glowing lamp enclosed in protective glass or paper",
            category = "Daily Life", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🏮",
            distractors = listOf("Hourglass", "Trophy", "Candle")
        ),
        WordMatchChallenge(
            id = "wm_pic_15", word = "Globe", definition = "Spherical model showing Earth's continents and oceans",
            category = "Geography", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🌍",
            distractors = listOf("Compass", "Satellite", "Calendar")
        ),
        WordMatchChallenge(
            id = "wm_pic_16", word = "Crown", definition = "Jeweled headpiece worn by a monarch or champion",
            category = "History", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "👑",
            distractors = listOf("Trophy", "Shield", "Helmet")
        ),
        WordMatchChallenge(
            id = "wm_pic_17", word = "Rocket", definition = "Spacecraft launched high into orbit by powerful engines",
            category = "Science", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🚀",
            distractors = listOf("Airplane", "Satellite", "Submarine")
        ),
        WordMatchChallenge(
            id = "wm_pic_18", word = "Palette", definition = "Flat board used by painters to mix vibrant colors",
            category = "Art", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🎨",
            distractors = listOf("Notebook", "Camera", "Easel")
        ),
        WordMatchChallenge(
            id = "wm_pic_19", word = "Magnet", definition = "Object that creates a field attracting iron and steel",
            category = "Science", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "🧲",
            distractors = listOf("Battery", "Wrench", "Compass")
        ),
        WordMatchChallenge(
            id = "wm_pic_20", word = "Camera", definition = "Optical device used to capture photographs and memories",
            category = "Technology", createdBy = "System",
            activityType = VocabularyActivityType.PICTURE_MATCHING.name, pictureEmoji = "📷",
            distractors = listOf("Telescope", "Projector", "Binoculars")
        ),

        // 3. Synonyms
        WordMatchChallenge(
            id = "wm_syn_1", word = "Vibrant", definition = "Full of energy, brightness, and life",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🌈",
            synonym = "Lively", antonym = "Dull",
            distractors = listOf("Sluggish", "Faded", "Silent")
        ),
        WordMatchChallenge(
            id = "wm_syn_2", word = "Diligent", definition = "Showing steady and careful effort in work",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "📚",
            synonym = "Hardworking", antonym = "Lazy",
            distractors = listOf("Negligent", "Reluctant", "Hasty")
        ),
        WordMatchChallenge(
            id = "wm_syn_3", word = "Brief", definition = "Lasting for only a short time",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "⏱️",
            synonym = "Concise", antonym = "Lengthy",
            distractors = listOf("Endless", "Detailed", "Slow")
        ),
        WordMatchChallenge(
            id = "wm_syn_4", word = "Courageous", definition = "Not deterred by danger or fear",
            category = "Character", createdBy = "Prof. Eleanor Vance",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🦁",
            synonym = "Brave", antonym = "Timid",
            distractors = listOf("Fearful", "Shy", "Doubtful")
        ),
        WordMatchChallenge(
            id = "wm_syn_5", word = "Genuine", definition = "Truly what something is said to be; real",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "💎",
            synonym = "Authentic", antonym = "Fake",
            distractors = listOf("Artificial", "Uncertain", "Shallow")
        ),
        WordMatchChallenge(
            id = "wm_syn_6", word = "Enormous", definition = "Very large in size, quantity, or extent",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🐋",
            synonym = "Immense", antonym = "Tiny",
            distractors = listOf("Minute", "Narrow", "Fragile")
        ),
        WordMatchChallenge(
            id = "wm_syn_7", word = "Radiant", definition = "Shining brightly with warmth, light, or joy",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "☀️",
            synonym = "Glowing", antonym = "Dim",
            distractors = listOf("Gloomy", "Cloudy", "Silent")
        ),
        WordMatchChallenge(
            id = "wm_syn_8", word = "Swift", definition = "Happening quickly or moving with great speed",
            category = "Actions", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "⚡",
            synonym = "Rapid", antonym = "Slow",
            distractors = listOf("Sluggish", "Delayed", "Heavy")
        ),
        WordMatchChallenge(
            id = "wm_syn_9", word = "Tranquil", definition = "Free from disturbance; calm and serene",
            category = "Nature", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🌿",
            synonym = "Peaceful", antonym = "Chaotic",
            distractors = listOf("Noisy", "Stormy", "Restless")
        ),
        WordMatchChallenge(
            id = "wm_syn_10", word = "Clever", definition = "Quick to understand, learn, and devise smart ideas",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🧠",
            synonym = "Ingenious", antonym = "Foolish",
            distractors = listOf("Clumsy", "Boring", "Careless")
        ),
        WordMatchChallenge(
            id = "wm_syn_11", word = "Generous", definition = "Willing to give and share freely with others",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🎁",
            synonym = "Charitable", antonym = "Selfish",
            distractors = listOf("Greedy", "Stingy", "Harsh")
        ),
        WordMatchChallenge(
            id = "wm_syn_12", word = "Cautious", definition = "Careful to avoid potential problems or dangers",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🛡️",
            synonym = "Careful", antonym = "Reckless",
            distractors = listOf("Careless", "Hasty", "Bold")
        ),
        WordMatchChallenge(
            id = "wm_syn_13", word = "Fragile", definition = "Easily broken, shattered, or damaged",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🫧",
            synonym = "Delicate", antonym = "Sturdy",
            distractors = listOf("Solid", "Tough", "Rigid")
        ),
        WordMatchChallenge(
            id = "wm_syn_14", word = "Humble", definition = "Having a modest view of one's own importance",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🌾",
            synonym = "Modest", antonym = "Arrogant",
            distractors = listOf("Boastful", "Proud", "Loud")
        ),
        WordMatchChallenge(
            id = "wm_syn_15", word = "Wealthy", definition = "Having a great deal of money or valuable resources",
            category = "General", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "💰",
            synonym = "Affluent", antonym = "Poor",
            distractors = listOf("Needy", "Scarce", "Empty")
        ),
        WordMatchChallenge(
            id = "wm_syn_16", word = "Benevolent", definition = "Well-meaning, warm, and kindly toward others",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "💛",
            synonym = "Kindhearted", antonym = "Cruel",
            distractors = listOf("Hostile", "Cold", "Bitter")
        ),
        WordMatchChallenge(
            id = "wm_syn_17", word = "Eloquent", definition = "Fluent, expressive, and persuasive in speech",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🎙️",
            synonym = "Articulate", antonym = "Tongue-tied",
            distractors = listOf("Mumbling", "Unclear", "Quiet")
        ),
        WordMatchChallenge(
            id = "wm_syn_18", word = "Abundant", definition = "Present in large, generous quantities",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🌻",
            synonym = "Plentiful", antonym = "Scarce",
            distractors = listOf("Rare", "Limited", "Sparse")
        ),
        WordMatchChallenge(
            id = "wm_syn_19", word = "Sturdy", definition = "Strongly and solidly built to last",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🪨",
            synonym = "Durable", antonym = "Flimsy",
            distractors = listOf("Weak", "Brittle", "Loose")
        ),
        WordMatchChallenge(
            id = "wm_syn_20", word = "Curious", definition = "Eager to explore, question, and learn more",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.SYNONYMS.name, pictureEmoji = "🔎",
            synonym = "Inquisitive", antonym = "Indifferent",
            distractors = listOf("Bored", "Sleepy", "Distracted")
        ),

        // 4. Opposite Words
        WordMatchChallenge(
            id = "wm_opp_1", word = "Ancient", definition = "Belonging to the very distant past",
            category = "History", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🏛️",
            synonym = "Antique", antonym = "Modern",
            distractors = listOf("Historic", "Classic", "Old")
        ),
        WordMatchChallenge(
            id = "wm_opp_2", word = "Abundant", definition = "Existing in very large quantities",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🌾",
            synonym = "Plentiful", antonym = "Scarce",
            distractors = listOf("Generous", "Rich", "Common")
        ),
        WordMatchChallenge(
            id = "wm_opp_3", word = "Optimistic", definition = "Hopeful and confident about the future",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "☀️",
            synonym = "Hopeful", antonym = "Pessimistic",
            distractors = listOf("Cheerful", "Positive", "Confident")
        ),
        WordMatchChallenge(
            id = "wm_opp_4", word = "Transparent", definition = "Allowing light through; easy to perceive",
            category = "Descriptive", createdBy = "Prof. Eleanor Vance",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🔮",
            synonym = "Clear", antonym = "Opaque",
            distractors = listOf("Bright", "Smooth", "Visible")
        ),
        WordMatchChallenge(
            id = "wm_opp_5", word = "Expand", definition = "Become or make larger or more extensive",
            category = "Actions", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🎈",
            synonym = "Grow", antonym = "Shrink",
            distractors = listOf("Spread", "Extend", "Widen")
        ),
        WordMatchChallenge(
            id = "wm_opp_6", word = "Permanent", definition = "Lasting or intended to remain unchanged",
            category = "General", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🪨",
            synonym = "Lasting", antonym = "Temporary",
            distractors = listOf("Steady", "Fixed", "Constant")
        ),
        WordMatchChallenge(
            id = "wm_opp_7", word = "Generous", definition = "Ready to give more than is strictly necessary",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🎁",
            synonym = "Giving", antonym = "Selfish",
            distractors = listOf("Kind", "Helpful", "Warm")
        ),
        WordMatchChallenge(
            id = "wm_opp_8", word = "Courageous", definition = "Showing bravery in facing fear or difficulty",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🦁",
            synonym = "Fearless", antonym = "Cowardly",
            distractors = listOf("Bold", "Heroic", "Daring")
        ),
        WordMatchChallenge(
            id = "wm_opp_9", word = "Ascend", definition = "Climb or move steadily upward",
            category = "Actions", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "⛰️",
            synonym = "Rise", antonym = "Descend",
            distractors = listOf("Climb", "Soar", "Elevate")
        ),
        WordMatchChallenge(
            id = "wm_opp_10", word = "Complex", definition = "Made of many interconnected and intricate parts",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🧩",
            synonym = "Intricate", antonym = "Simple",
            distractors = listOf("Detailed", "Layered", "Elaborate")
        ),
        WordMatchChallenge(
            id = "wm_opp_11", word = "Victory", definition = "Success achieved in a contest or challenge",
            category = "Achievements", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🏆",
            synonym = "Triumph", antonym = "Defeat",
            distractors = listOf("Glory", "Success", "Win")
        ),
        WordMatchChallenge(
            id = "wm_opp_12", word = "Harmony", definition = "State of peaceful agreement and balance",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🎶",
            synonym = "Unity", antonym = "Conflict",
            distractors = listOf("Peace", "Accord", "Balance")
        ),
        WordMatchChallenge(
            id = "wm_opp_13", word = "Artificial", definition = "Made by humans rather than occurring in nature",
            category = "Science", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🤖",
            synonym = "Synthetic", antonym = "Natural",
            distractors = listOf("Plastic", "Manmade", "Simulated")
        ),
        WordMatchChallenge(
            id = "wm_opp_14", word = "Flexible", definition = "Capable of bending or adapting easily without breaking",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🌿",
            synonym = "Supple", antonym = "Rigid",
            distractors = listOf("Elastic", "Fluid", "Adaptable")
        ),
        WordMatchChallenge(
            id = "wm_opp_15", word = "Innocent", definition = "Free from blame or wrongdoing",
            category = "General", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🕊️",
            synonym = "Blameless", antonym = "Guilty",
            distractors = listOf("Pure", "Honest", "Gentle")
        ),
        WordMatchChallenge(
            id = "wm_opp_16", word = "Include", definition = "Make someone or something part of a group",
            category = "Actions", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "➕",
            synonym = "Welcome", antonym = "Exclude",
            distractors = listOf("Contain", "Invite", "Join")
        ),
        WordMatchChallenge(
            id = "wm_opp_17", word = "Fragile", definition = "Delicate and easily broken",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🫧",
            synonym = "Delicate", antonym = "Sturdy",
            distractors = listOf("Brittle", "Thin", "Tender")
        ),
        WordMatchChallenge(
            id = "wm_opp_18", word = "Bright", definition = "Giving out or reflecting plenty of light",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🌟",
            synonym = "Luminous", antonym = "Dim",
            distractors = listOf("Radiant", "Shiny", "Glowing")
        ),
        WordMatchChallenge(
            id = "wm_opp_19", word = "Create", definition = "Bring something new into existence",
            category = "Actions", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🎨",
            synonym = "Build", antonym = "Destroy",
            distractors = listOf("Design", "Craft", "Invent")
        ),
        WordMatchChallenge(
            id = "wm_opp_20", word = "Humble", definition = "Modest and respectful rather than boastful",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.OPPOSITE_WORDS.name, pictureEmoji = "🙏",
            synonym = "Modest", antonym = "Arrogant",
            distractors = listOf("Polite", "Quiet", "Gentle")
        ),

        // 5. Word Scramble
        WordMatchChallenge(
            id = "wm_scr_1", word = "FLUENCY", definition = "Ability to speak smoothly and effortlessly",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "💬",
            scrambleHint = "Speaking English smoothly without awkward pauses"
        ),
        WordMatchChallenge(
            id = "wm_scr_2", word = "COURAGE", definition = "Strength in the face of fear or difficulty",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🛡️",
            scrambleHint = "Bravery when facing a tough speaking stage"
        ),
        WordMatchChallenge(
            id = "wm_scr_3", word = "HARMONY", definition = "Pleasant agreement or peaceful combination",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🎶",
            scrambleHint = "When people or musical notes blend peacefully"
        ),
        WordMatchChallenge(
            id = "wm_scr_4", word = "JOURNEY", definition = "Act of traveling or progressing from place to place",
            category = "Travel", createdBy = "Prof. Eleanor Vance",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "✈️",
            scrambleHint = "A long trip or learning adventure"
        ),
        WordMatchChallenge(
            id = "wm_scr_5", word = "WISDOM", definition = "Quality of having experience, knowledge, and good judgment",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🦉",
            scrambleHint = "Deep understanding gained from learning"
        ),
        WordMatchChallenge(
            id = "wm_scr_6", word = "VICTORY", definition = "Act of defeating an opponent or overcoming a challenge",
            category = "Achievements", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🥇",
            scrambleHint = "Winning a competition or milestone"
        ),
        WordMatchChallenge(
            id = "wm_scr_7", word = "BALANCE", definition = "An even and steady distribution of weight or effort",
            category = "Mindset", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "⚖️",
            scrambleHint = "Keeping study, rest, and play in steady harmony"
        ),
        WordMatchChallenge(
            id = "wm_scr_8", word = "CLARITY", definition = "Quality of being clear, sharp, and easy to understand",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "✨",
            scrambleHint = "Speaking so every listener understands immediately"
        ),
        WordMatchChallenge(
            id = "wm_scr_9", word = "EXPLORE", definition = "Travel through or study an unfamiliar area to learn",
            category = "Travel", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🧭",
            scrambleHint = "To venture out and discover new places or ideas"
        ),
        WordMatchChallenge(
            id = "wm_scr_10", word = "INSPIRE", definition = "Fill someone with enthusiasm and creative motivation",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🌟",
            scrambleHint = "To spark motivation and big dreams in others"
        ),
        WordMatchChallenge(
            id = "wm_scr_11", word = "LIBRARY", definition = "Quiet room or building housing collections of books",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "📚",
            scrambleHint = "A peaceful place filled with shelves of books to borrow"
        ),
        WordMatchChallenge(
            id = "wm_scr_12", word = "HORIZON", definition = "Line where the earth's surface and the sky appear to meet",
            category = "Nature", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🌅",
            scrambleHint = "The distant line where the rising sun greets the sky"
        ),
        WordMatchChallenge(
            id = "wm_scr_13", word = "SPEAKER", definition = "Person who delivers a talk or presentation to listeners",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🎤",
            scrambleHint = "Someone addressing an audience on stage"
        ),
        WordMatchChallenge(
            id = "wm_scr_14", word = "SUCCESS", definition = "Accomplishment of an aim, goal, or worthy purpose",
            category = "Achievements", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🏆",
            scrambleHint = "Reaching your goal through steady daily practice"
        ),
        WordMatchChallenge(
            id = "wm_scr_15", word = "FREEDOM", definition = "State of being free to act, speak, and think independently",
            category = "Values", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🕊️",
            scrambleHint = "Liberty to choose your own path and express ideas"
        ),
        WordMatchChallenge(
            id = "wm_scr_16", word = "SCIENCE", definition = "Systematic study of the natural world through observation",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🔬",
            scrambleHint = "Discovering how the universe works via experiments"
        ),
        WordMatchChallenge(
            id = "wm_scr_17", word = "CHAPTER", definition = "Main numbered division of a book or life story",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "📖",
            scrambleHint = "A distinct section inside a novel or textbook"
        ),
        WordMatchChallenge(
            id = "wm_scr_18", word = "GRAMMAR", definition = "System and structure of rules governing a language",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "📝",
            scrambleHint = "Rules that organize words into accurate sentences"
        ),
        WordMatchChallenge(
            id = "wm_scr_19", word = "MENTOR", definition = "Experienced and trusted adviser who guides learners",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "🎓",
            scrambleHint = "A wise guide who helps students grow in confidence"
        ),
        WordMatchChallenge(
            id = "wm_scr_20", word = "DIAMOND", definition = "Precious crystal known for extraordinary brilliance and hardness",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.WORD_SCRAMBLE.name, pictureEmoji = "💎",
            scrambleHint = "A sparkling gemstone formed deep beneath the earth"
        ),

        // 6. Antonyms (20 curated contrasting word pairs for 2 fresh 10-question rounds)
        WordMatchChallenge(
            id = "wm_ant_1", word = "Victory", definition = "Success in defeating an opponent or overcoming a challenge",
            category = "General", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Defeat", distractors = listOf("Triumph", "Success", "Glory")
        ),
        WordMatchChallenge(
            id = "wm_ant_2", word = "Generous", definition = "Willing to give and share freely with others",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Stingy", distractors = listOf("Kind", "Giving", "Helpful")
        ),
        WordMatchChallenge(
            id = "wm_ant_3", word = "Courage", definition = "The strength to face danger or difficulty without fear",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Cowardice", distractors = listOf("Bravery", "Valor", "Boldness")
        ),
        WordMatchChallenge(
            id = "wm_ant_4", word = "Harmony", definition = "Peaceful agreement and smooth cooperation",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Conflict", distractors = listOf("Unity", "Peace", "Balance")
        ),
        WordMatchChallenge(
            id = "wm_ant_5", word = "Ascend", definition = "To climb or move upward toward a higher level",
            category = "Action", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Descend", distractors = listOf("Rise", "Climb", "Soar")
        ),
        WordMatchChallenge(
            id = "wm_ant_6", word = "Artificial", definition = "Made by humans rather than occurring naturally",
            category = "Science", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Natural", distractors = listOf("Synthetic", "Manmade", "Plastic")
        ),
        WordMatchChallenge(
            id = "wm_ant_7", word = "Humble", definition = "Modest and respectful without arrogance",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Arrogant", distractors = listOf("Modest", "Polite", "Gentle")
        ),
        WordMatchChallenge(
            id = "wm_ant_8", word = "Permanent", definition = "Lasting or remaining unchanged indefinitely",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Temporary", distractors = listOf("Lasting", "Enduring", "Eternal")
        ),
        WordMatchChallenge(
            id = "wm_ant_9", word = "Visible", definition = "Able to be clearly seen by the eye",
            category = "Science", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Invisible", distractors = listOf("Clear", "Bright", "Obvious")
        ),
        WordMatchChallenge(
            id = "wm_ant_10", word = "Innocent", definition = "Free from guilt or wrongdoing",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Guilty", distractors = listOf("Pure", "Honest", "Blameless")
        ),
        WordMatchChallenge(
            id = "wm_ant_11", word = "Flexible", definition = "Capable of bending easily or adapting to change",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Rigid", distractors = listOf("Elastic", "Supple", "Adaptable")
        ),
        WordMatchChallenge(
            id = "wm_ant_12", word = "Frequent", definition = "Occurring or done many times at short intervals",
            category = "General", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Rare", distractors = listOf("Regular", "Common", "Often")
        ),
        WordMatchChallenge(
            id = "wm_ant_13", word = "Arrival", definition = "The act of reaching a destination",
            category = "Travel", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Departure", distractors = listOf("Entry", "Welcome", "Landing")
        ),
        WordMatchChallenge(
            id = "wm_ant_14", word = "Create", definition = "To bring something new into existence",
            category = "Action", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Destroy", distractors = listOf("Build", "Invent", "Design")
        ),
        WordMatchChallenge(
            id = "wm_ant_15", word = "Polite", definition = "Showing good manners and respectful behavior",
            category = "Communication", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Rude", distractors = listOf("Courteous", "Civil", "Gracious")
        ),
        WordMatchChallenge(
            id = "wm_ant_16", word = "Shallow", definition = "Of little depth from top to bottom",
            category = "Nature", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Deep", distractors = listOf("Flat", "Low", "Thin")
        ),
        WordMatchChallenge(
            id = "wm_ant_17", word = "Include", definition = "To contain or make part of a whole group",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Exclude", distractors = listOf("Add", "Involve", "Contain")
        ),
        WordMatchChallenge(
            id = "wm_ant_18", word = "Cheerful", definition = "Noticeably happy, bright, and optimistic",
            category = "Character", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Gloomy", distractors = listOf("Joyful", "Lively", "Sunny")
        ),
        WordMatchChallenge(
            id = "wm_ant_19", word = "Ancient", definition = "Belonging to the very distant past",
            category = "Academic", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Modern", distractors = listOf("Antique", "Historic", "Old")
        ),
        WordMatchChallenge(
            id = "wm_ant_20", word = "Abundant", definition = "Existing or available in large quantities",
            category = "Descriptive", createdBy = "System",
            activityType = VocabularyActivityType.ANTONYMS.name, pictureEmoji = "🆚",
            antonym = "Scarce", distractors = listOf("Plentiful", "Rich", "Ample")
        )
    )

    private fun loadInitialWordMatches(): List<WordMatchChallenge> {
        val saved = appPreferences?.getWordMatchChallenges()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultWordMatchChallenges.filter { it.id !in savedIds }
            val merged = saved + missingDefaults
            if (missingDefaults.isNotEmpty()) {
                appPreferences?.saveWordMatchChallenges(merged)
            }
            return merged
        }
        appPreferences?.saveWordMatchChallenges(defaultWordMatchChallenges)
        return defaultWordMatchChallenges
    }

    private val _wordMatchChallenges = MutableStateFlow(loadInitialWordMatches())
    val wordMatchChallenges: StateFlow<List<WordMatchChallenge>> = _wordMatchChallenges.asStateFlow()

    private val defaultVocabularyModeConfigs = VocabularyActivityType.values().map { type ->
        VocabularyModeConfig(
            activityType = type,
            title = type.title,
            subtitle = type.subtitle,
            xpReward = when (type) {
                VocabularyActivityType.PICTURE_MATCHING -> 45
                VocabularyActivityType.MEANING_MATCHING -> 50
                VocabularyActivityType.SYNONYMS -> 55
                VocabularyActivityType.OPPOSITE_WORDS -> 55
                VocabularyActivityType.ANTONYMS -> 55
                VocabularyActivityType.WORD_SCRAMBLE -> 65
            },
            questionsPerRound = 10,
            isEnabled = true
        )
    }

    private fun loadInitialVocabularyModeConfigs(): List<VocabularyModeConfig> {
        val saved = appPreferences?.getVocabularyModeConfigs()
        if (!saved.isNullOrEmpty()) {
            val savedTypes = saved.map { it.activityType }.toSet()
            val missing = defaultVocabularyModeConfigs.filter { it.activityType !in savedTypes }
            val merged = (saved + missing).sortedBy { it.activityType.ordinal }
            if (missing.isNotEmpty()) {
                appPreferences?.saveVocabularyModeConfigs(merged)
            }
            return merged
        }
        appPreferences?.saveVocabularyModeConfigs(defaultVocabularyModeConfigs)
        return defaultVocabularyModeConfigs
    }

    private val _vocabularyModeConfigs = MutableStateFlow(loadInitialVocabularyModeConfigs())
    val vocabularyModeConfigs: StateFlow<List<VocabularyModeConfig>> = _vocabularyModeConfigs.asStateFlow()

    private val _vocabularyChallengeProgress = MutableStateFlow(
        appPreferences?.getVocabularyChallengeProgress() ?: VocabularyChallengeProgress()
    )
    val vocabularyChallengeProgress: StateFlow<VocabularyChallengeProgress> = _vocabularyChallengeProgress.asStateFlow()

    private val defaultMissingLettersChallenges = listOf(
        // Animals Category (20 words -> supports fresh 10-word rounds on Play Again)
        MissingLettersChallenge("ml_a1", "ELEPHANT", "The largest living land animal with large ears and a trunk", listOf(1, 4, 6), "Animals", "System"),
        MissingLettersChallenge("ml_a2", "GIRAFFE", "Tallest living terrestrial animal with an extremely long neck", listOf(2, 4), "Animals", "System"),
        MissingLettersChallenge("ml_a3", "KANGAROO", "Large Australian marsupial that hops on powerful hind legs", listOf(2, 5), "Animals", "Prof. Eleanor Vance"),
        MissingLettersChallenge("ml_a4", "DOLPHIN", "Highly intelligent aquatic marine mammal known for playful acrobatics", listOf(1, 4), "Animals", "Dr. Marcus Reed"),
        MissingLettersChallenge("ml_a5", "LEOPARD", "Graceful solitary big cat with a spotted coat and stealthy hunter", listOf(2, 5), "Animals", "System"),
        MissingLettersChallenge("ml_a6", "PENGUIN", "Flightless black-and-white seabird that swims gracefully in cold oceans", listOf(1, 4), "Animals", "System"),
        MissingLettersChallenge("ml_a7", "CHEETAH", "The fastest land animal capable of explosive bursts of speed", listOf(2, 5), "Animals", "System"),
        MissingLettersChallenge("ml_a8", "OCTOPUS", "Clever sea creature with eight flexible arms and three hearts", listOf(1, 4), "Animals", "System"),
        MissingLettersChallenge("ml_a9", "PANTHER", "Sleek dark-coated wild cat known for moving silently through forests", listOf(1, 4), "Animals", "System"),
        MissingLettersChallenge("ml_a10", "GAZELLE", "Swift and graceful antelope found across open African savannas", listOf(2, 5), "Animals", "System"),
        MissingLettersChallenge("ml_a11", "BUFFALO", "Large heavily built wild ox with curved horns that travels in herds", listOf(1, 4), "Animals", "System"),
        MissingLettersChallenge("ml_a12", "FLAMINGO", "Tall wading bird famous for its bright pink feathers and curved beak", listOf(2, 5), "Animals", "System"),
        MissingLettersChallenge("ml_a13", "SQUIRREL", "Agile tree-climbing rodent with a bushy tail that gathers nuts", listOf(1, 4, 6), "Animals", "System"),
        MissingLettersChallenge("ml_a14", "TORTOISE", "Slow-moving land reptile protected by a hard domed shell", listOf(1, 4, 6), "Animals", "System"),
        MissingLettersChallenge("ml_a15", "HEDGEHOG", "Small nocturnal mammal covered in protective spines that rolls into a ball", listOf(2, 5), "Animals", "System"),
        MissingLettersChallenge("ml_a16", "CROCODILE", "Large aquatic reptile with armored scales and powerful jaws", listOf(2, 5, 7), "Animals", "System"),
        MissingLettersChallenge("ml_a17", "PEACOCK", "Vibrant bird famous for fanning out iridescent blue-green tail feathers", listOf(2, 4), "Animals", "System"),
        MissingLettersChallenge("ml_a18", "RACCOON", "Curious nocturnal mammal recognized by its dark eye mask and ringed tail", listOf(1, 4), "Animals", "System"),
        MissingLettersChallenge("ml_a19", "LOBSTER", "Marine crustacean with a hard shell and two large front claws", listOf(2, 5), "Animals", "System"),
        MissingLettersChallenge("ml_a20", "PELICAN", "Large coastal bird with a deep throat pouch used for scooping fish", listOf(1, 4), "Animals", "System"),

        // Vegetables Category (20 words -> supports fresh 10-word rounds on Play Again)
        MissingLettersChallenge("ml_v1", "BROCCOLI", "Edible green plant in the cabbage family with large flowering head", listOf(2, 5), "Vegetables", "System"),
        MissingLettersChallenge("ml_v2", "CUCUMBER", "Widely cultivated creeping vine plant bearing cylindrical green fruit", listOf(1, 4, 6), "Vegetables", "System"),
        MissingLettersChallenge("ml_v3", "SPINACH", "Nutritious leafy green flowering plant rich in iron and vitamins", listOf(2, 5), "Vegetables", "Prof. Eleanor Vance"),
        MissingLettersChallenge("ml_v4", "CABBAGE", "Leafy green or purple biennial plant grown as an annual vegetable", listOf(1, 4), "Vegetables", "Dean Arthur Pendelton"),
        MissingLettersChallenge("ml_v5", "CARROT", "Crisp root vegetable usually orange in color with sweet earthy taste", listOf(1, 3), "Vegetables", "Dr. Marcus Reed"),
        MissingLettersChallenge("ml_v6", "POTATO", "Starchy underground tuber cooked by baking, boiling, or roasting", listOf(1, 3), "Vegetables", "System"),
        MissingLettersChallenge("ml_v7", "TOMATO", "Juicy red kitchen staple used in salads, curries, and sauces", listOf(2, 4), "Vegetables", "System"),
        MissingLettersChallenge("ml_v8", "RADISH", "Crunchy peppery root vegetable often sliced fresh into salads", listOf(1, 4), "Vegetables", "System"),
        MissingLettersChallenge("ml_v9", "TURNIP", "Round white-and-purple root vegetable commonly added to hearty soups", listOf(1, 3), "Vegetables", "System"),
        MissingLettersChallenge("ml_v10", "GARLIC", "Aromatic bulb made of pungent cloves used to season savory dishes", listOf(2, 4), "Vegetables", "System"),
        MissingLettersChallenge("ml_v11", "GINGER", "Fragrant spicy root used in tea, stir-fries, and traditional remedies", listOf(1, 4), "Vegetables", "System"),
        MissingLettersChallenge("ml_v12", "CELERY", "Crisp pale-green stalk vegetable enjoyed raw or simmered in broth", listOf(1, 4), "Vegetables", "System"),
        MissingLettersChallenge("ml_v13", "PEPPER", "Colorful crisp garden pod that can taste either sweet or fiery", listOf(1, 4), "Vegetables", "System"),
        MissingLettersChallenge("ml_v14", "LETTUCE", "Fresh leafy salad green forming crisp layered heads", listOf(1, 4), "Vegetables", "System"),
        MissingLettersChallenge("ml_v15", "PUMPKIN", "Large ribbed orange squash harvested in autumn for soups and pies", listOf(1, 4), "Vegetables", "System"),
        MissingLettersChallenge("ml_v16", "BEETROOT", "Deep crimson root vegetable prized for its earthy sweetness and color", listOf(2, 5), "Vegetables", "System"),
        MissingLettersChallenge("ml_v17", "EGGPLANT", "Glossy purple vegetable also called aubergine or brinjal", listOf(2, 5), "Vegetables", "System"),
        MissingLettersChallenge("ml_v18", "MUSHROOM", "Savory umbrella-shaped edible fungus cooked in curries and pastas", listOf(1, 4, 6), "Vegetables", "System"),
        MissingLettersChallenge("ml_v19", "ZUCCHINI", "Tender dark-green summer squash often grilled or sauteed", listOf(1, 4, 6), "Vegetables", "System"),
        MissingLettersChallenge("ml_v20", "CAULIFLOWER", "Compact white flowering vegetable related to broccoli and cabbage", listOf(2, 5, 8), "Vegetables", "System"),

        // Fruits Category (20 words -> supports fresh 10-word rounds on Play Again)
        MissingLettersChallenge("ml_f1", "PINEAPPLE", "Tropical plant with edible fruit comprising coalesced berries", listOf(2, 6), "Fruits", "System"),
        MissingLettersChallenge("ml_f2", "STRAWBERRY", "Sweet, soft red fruit with small seeds on its surface", listOf(3, 7), "Fruits", "Prof. Eleanor Vance"),
        MissingLettersChallenge("ml_f3", "WATERMELON", "Large sweet fruit with smooth green rind and juicy red flesh", listOf(2, 5, 8), "Fruits", "System"),
        MissingLettersChallenge("ml_f4", "BANANA", "Curved yellow tropical fruit packed with natural potassium and energy", listOf(1, 4), "Fruits", "System"),
        MissingLettersChallenge("ml_f5", "ORANGE", "Bright citrus fruit rich in vitamin C and refreshing sweet juice", listOf(1, 4), "Fruits", "System"),
        MissingLettersChallenge("ml_f6", "PAPAYA", "Soft golden-orange tropical fruit filled with glossy black seeds", listOf(2, 4), "Fruits", "System"),
        MissingLettersChallenge("ml_f7", "CHERRY", "Small round ruby-red stone fruit grown on blossoming orchard trees", listOf(1, 4), "Fruits", "System"),
        MissingLettersChallenge("ml_f8", "LYCHEE", "Fragrant tropical fruit with bumpy red peel and translucent sweet flesh", listOf(1, 3), "Fruits", "System"),
        MissingLettersChallenge("ml_f9", "GRAPES", "Sweet juicy berries growing in clusters on climbing vines", listOf(2, 4), "Fruits", "System"),
        MissingLettersChallenge("ml_f10", "AVOCADO", "Creamy green fruit containing a single large pit and healthy fats", listOf(1, 4), "Fruits", "System"),
        MissingLettersChallenge("ml_f11", "APRICOT", "Velvety golden-orange stone fruit with a mildly tart sweet flavor", listOf(2, 5), "Fruits", "System"),
        MissingLettersChallenge("ml_f12", "COCONUT", "Hard-shelled palm fruit filled with refreshing water and white meat", listOf(1, 4), "Fruits", "System"),
        MissingLettersChallenge("ml_f13", "BLUEBERRY", "Tiny deep-indigo berry loaded with antioxidants and sweet flavor", listOf(2, 5, 7), "Fruits", "System"),
        MissingLettersChallenge("ml_f14", "RASPBERRY", "Delicate ruby-pink berry made of tiny clustered juicy beads", listOf(2, 5, 7), "Fruits", "System"),
        MissingLettersChallenge("ml_f15", "JACKFRUIT", "Giant spiky tropical fruit holding sweet golden pods inside", listOf(1, 4, 7), "Fruits", "System"),
        MissingLettersChallenge("ml_f16", "GRAPEFRUIT", "Large tangy citrus fruit with rosy pink or golden juicy segments", listOf(2, 5, 8), "Fruits", "System"),
        MissingLettersChallenge("ml_f17", "TANGERINE", "Easy-to-peel sweet orange citrus fruit smaller than a regular orange", listOf(2, 5, 7), "Fruits", "System"),
        MissingLettersChallenge("ml_f18", "NECTARINE", "Smooth-skinned cousin of the peach with sweet fragrant golden flesh", listOf(1, 4, 7), "Fruits", "System"),
        MissingLettersChallenge("ml_f19", "CRANBERRY", "Tart bright-red berry commonly used in sauces and juices", listOf(2, 5, 7), "Fruits", "System"),
        MissingLettersChallenge("ml_f20", "POMEGRANATE", "Leathery crimson fruit packed with sparkling jewel-like edible seeds", listOf(2, 5, 8), "Fruits", "System"),

        // General Vocabulary Category (20 words -> supports fresh 10-word rounds on Play Again)
        MissingLettersChallenge("ml_1", "CONVERSATION", "An informal spoken exchange between people", listOf(2, 5, 8), "General", "System"),
        MissingLettersChallenge("ml_2", "PRONUNCIATION", "The correct way in which a word or language is spoken", listOf(2, 6, 9), "General", "System"),
        MissingLettersChallenge("ml_3", "FLUENCY", "Ability to speak smoothly, easily, and naturally", listOf(1, 4), "General", "Prof. Eleanor Vance"),
        MissingLettersChallenge("ml_4", "VOCABULARY", "The body of words used in a particular language", listOf(1, 5, 8), "General", "System"),
        MissingLettersChallenge("ml_5", "INTELLIGENT", "Having or showing mental alertness and capacity", listOf(3, 7), "General", "Dr. Marcus Reed"),
        MissingLettersChallenge("ml_6", "CONFIDENCE", "Strong self-assurance when speaking or taking on challenges", listOf(2, 5, 8), "General", "System"),
        MissingLettersChallenge("ml_7", "KNOWLEDGE", "Facts, understanding, and skills gained through study or experience", listOf(1, 4, 7), "General", "System"),
        MissingLettersChallenge("ml_8", "ADVENTURE", "An exciting and daring journey filled with new experiences", listOf(2, 5, 7), "General", "System"),
        MissingLettersChallenge("ml_9", "EDUCATION", "The process of learning, teaching, and developing useful skills", listOf(1, 4, 7), "General", "System"),
        MissingLettersChallenge("ml_10", "CREATIVE", "Using imagination to produce original and inventive ideas", listOf(2, 5), "General", "System"),
        MissingLettersChallenge("ml_11", "COURAGE", "Bravery and inner strength to face difficulty without giving up", listOf(2, 5), "General", "System"),
        MissingLettersChallenge("ml_12", "DISCOVERY", "The act of finding or learning something important for the first time", listOf(2, 5, 7), "General", "System"),
        MissingLettersChallenge("ml_13", "GRATITUDE", "Warm feeling of thankfulness and appreciation for kindness", listOf(2, 5, 7), "General", "System"),
        MissingLettersChallenge("ml_14", "HARMONY", "Peaceful agreement or pleasing blend of sounds and ideas", listOf(2, 4), "General", "System"),
        MissingLettersChallenge("ml_15", "INSPIRE", "To motivate and fill someone with enthusiasm to achieve more", listOf(1, 4), "General", "System"),
        MissingLettersChallenge("ml_16", "JOURNEY", "A meaningful trip or personal path of steady progress", listOf(2, 5), "General", "System"),
        MissingLettersChallenge("ml_17", "LANGUAGE", "A structured system of spoken and written words used to communicate", listOf(2, 4, 6), "General", "System"),
        MissingLettersChallenge("ml_18", "PRACTICE", "Repeated daily effort done to master and sharpen a skill", listOf(2, 5), "General", "System"),
        MissingLettersChallenge("ml_19", "SOLUTION", "A clear and effective answer that resolves a problem", listOf(2, 4, 6), "General", "System"),
        MissingLettersChallenge("ml_20", "STRATEGY", "A thoughtful plan of action designed to reach an important goal", listOf(2, 5), "General", "System")
    )

    private fun loadInitialMissingLetters(): List<MissingLettersChallenge> {
        val saved = appPreferences?.getMissingLettersChallenges()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultMissingLettersChallenges.filter { it.id !in savedIds }
            val merged = saved + missingDefaults
            if (missingDefaults.isNotEmpty()) {
                appPreferences?.saveMissingLettersChallenges(merged)
            }
            return merged
        }
        appPreferences?.saveMissingLettersChallenges(defaultMissingLettersChallenges)
        return defaultMissingLettersChallenges
    }

    private val _missingLettersChallenges = MutableStateFlow(loadInitialMissingLetters())
    val missingLettersChallenges: StateFlow<List<MissingLettersChallenge>> = _missingLettersChallenges.asStateFlow()

    private val _missingLettersCustomCategories = MutableStateFlow(
        appPreferences?.getMissingLettersCategories() ?: listOf("Animals", "Vegetables", "Fruits", "General")
    )
    val missingLettersCustomCategories: StateFlow<List<String>> = _missingLettersCustomCategories.asStateFlow()

    fun addMissingLettersCategory(category: String): Boolean {
        val trimmed = category.trim()
        if (trimmed.isBlank()) return false
        if (_missingLettersCustomCategories.value.any { it.equals(trimmed, ignoreCase = true) }) return false
        _missingLettersCustomCategories.update { it + trimmed }
        appPreferences?.saveMissingLettersCategories(_missingLettersCustomCategories.value)
        return true
    }

    fun deleteMissingLettersCategory(category: String): Boolean {
        val trimmed = category.trim()
        if (trimmed.isBlank()) return false
        if (trimmed.equals("General", ignoreCase = true)) return false // Keep General as system default
        val exists = _missingLettersCustomCategories.value.any { it.equals(trimmed, ignoreCase = true) }
        if (!exists) return false
        _missingLettersCustomCategories.update { list ->
            val updated = list.filterNot { it.equals(trimmed, ignoreCase = true) }
            if (updated.isEmpty()) listOf("General") else updated
        }
        // Reassign challenges belonging to deleted category to "General"
        _missingLettersChallenges.update { list ->
            list.map { item ->
                if (item.category.equals(trimmed, ignoreCase = true)) item.copy(category = "General")
                else item
            }
        }
        appPreferences?.saveMissingLettersCategories(_missingLettersCustomCategories.value)
        return true
    }

    private val defaultSentenceBuilderPacks = listOf(
        SentenceBuilderPack(
            id = "sb_pack_easy",
            title = "Easy Challenge",
            description = "Build simple and short sentences.",
            difficulty = "Easy",
            xpReward = 40,
            createdBy = "System"
        ),
        SentenceBuilderPack(
            id = "sb_pack_medium",
            title = "Medium Challenge",
            description = "Build longer and more meaningful sentences.",
            difficulty = "Medium",
            xpReward = 60,
            createdBy = "System"
        ),
        SentenceBuilderPack(
            id = "sb_pack_hard",
            title = "Hard Challenge",
            description = "Build complex sentences with proper grammar.",
            difficulty = "Hard",
            xpReward = 100,
            createdBy = "System"
        )
    )

    private fun loadInitialSentenceBuilderPacks(): List<SentenceBuilderPack> {
        val saved = appPreferences?.getSentenceBuilderPacks()
        if (!saved.isNullOrEmpty()) {
            return saved
        }
        appPreferences?.saveSentenceBuilderPacks(defaultSentenceBuilderPacks)
        return defaultSentenceBuilderPacks
    }

    private val _sentenceBuilderPacks = MutableStateFlow(loadInitialSentenceBuilderPacks())
    val sentenceBuilderPacks: StateFlow<List<SentenceBuilderPack>> = _sentenceBuilderPacks.asStateFlow()

    private val defaultSentenceBuilderChallenges = listOf(
        // ==================== EASY CHALLENGE (20 Sentences) ====================
        SentenceBuilderChallenge("sb_1", "She speaks English with natural confidence and clarity", "Daily speaking practice", "তাই স্বাভাৱিক আত্মবিশ্বাস আৰু স্পষ্টতাৰে ইংৰাজী কয়।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_5", "We drink warm tea every morning", "Present simple routine", "আমি প্ৰতিদিনে ৰাতিপুৱা গৰম চাহ খাওঁ।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_3", "I wake up early every single day", "Morning routine", "মই প্ৰতিদিনে ৰাতিপুৱা সোনকালে সাৰ পাওঁ।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_4", "My friend reads a storybook after school", "After-school habit", "মোৰ বন্ধুৱে স্কুলৰ পিছত গল্পৰ কিতাপ পঢ়ে।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_5", "The bright sun rises in the east", "Simple natural fact", "উজ্জ্বল সূৰ্যটো পূব দিশত উদয় হয়।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_6", "They play football in the green park", "Outdoor hobby", "তেওঁলোকে সেউজীয়া উদ্যানত ফুটবল খেলে।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_7", "Our teacher explains every lesson very clearly", "Classroom learning", "আমাৰ শিক্ষকে প্ৰতিটো পাঠ অতি স্পষ্টকৈ বুজাই দিয়ে।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_8", "He writes neat notes in his notebook", "Study habit", "সি নিজৰ বহীত পৰিষ্কাৰকৈ টোকা লিখে।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_9", "Birds sing sweet songs in the morning", "Nature observation", "চৰাইবোৰে ৰাতিপুৱা মিঠা গান গায়।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_10", "Please close the window before it rains", "Polite request", "অনুগ্ৰহ কৰি বৰষুণ দিয়াৰ আগতে খিৰিকীখন বন্ধ কৰক।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_11", "We listen carefully to the English audio", "Listening practice", "আমি ইংৰাজী অডিঅ'টো মনোযোগেৰে শুনোঁ।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_12", "My mother cooks delicious food at home", "Family daily life", "মোৰ মায়ে ঘৰত সুস্বাদু খাদ্য ৰান্ধে।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_13", "Students greet their teachers with a smile", "Polite manners", "ছাত্ৰ-ছাত্ৰীসকলে হাঁহিৰে শিক্ষকক অভিবাদন জনায়।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_14", "I enjoy learning five new words daily", "Vocabulary building", "মই প্ৰতিদিনে পাঁচটা নতুন শব্দ শিকি ভাল পাওঁ।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_15", "The library is a quiet place to study", "Describing places", "পুথিভঁৰাল অধ্যয়নৰ বাবে এটা শান্ত ঠাই।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_16", "She helps her younger brother with homework", "Helping family", "তাই সৰু ভায়েকক গৃহকৰ্মত সহায় কৰে।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_17", "Clean water is essential for good health", "Health fact", "সুস্থ স্বাস্থ্যৰ বাবে বিশুদ্ধ পানী অতি প্ৰয়োজনীয়।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_18", "We walk to school together every morning", "Daily commute", "আমি প্ৰতিদিনে ৰাতিপুৱা একেলগে খোজকাঢ়ি স্কুললৈ যাওঁ।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_19", "He always arrives at class on time", "Punctuality habit", "সি সদায় সময়মতে শ্ৰেণীত উপস্থিত হয়।", "System", "sb_pack_easy"),
        SentenceBuilderChallenge("sb_easy_20", "Good habits make every student feel confident", "Positive mindset", "ভাল অভ্যাসে প্ৰতিজন ছাত্ৰক আত্মবিশ্বাসী কৰি তোলে।", "System", "sb_pack_easy"),

        // ==================== MEDIUM CHALLENGE (20 Sentences) ====================
        SentenceBuilderChallenge("sb_2", "Clear pronunciation helps listeners understand your message easily", "Pronunciation guide", "স্পষ্ট উচ্চাৰণে শ্ৰোতাসকলক আপোনাৰ বাৰ্তা সহজে বুজিবলৈ সহায় কৰে।", "Prof. Eleanor Vance", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_3", "We practice speaking English every day to build fluency", "Study habits", "সাবলীলতা গঢ়ি তুলিবলৈ আমি প্ৰতিদিনে ইংৰাজী কোৱা অনুশীলন কৰোঁ।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_7", "Speaking clearly every day builds strong confidence", "Daily fluency habit", "প্ৰতিদিনে স্পষ্টকৈ ক'লে শক্তিশালী আত্মবিশ্বাস গঢ়ি উঠে।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_4", "Reading aloud for ten minutes improves your spoken rhythm", "Fluency technique", "দহ মিনিট জোৰেৰে পঢ়িলে আপোনাৰ কোৱাৰ ছন্দ উন্নত হয়।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_5", "Could you please repeat that sentence a little more slowly", "Polite classroom question", "অনুগ্ৰহ কৰি সেই বাক্যটো অলপ লাহে লাহে পুনৰ ক'ব পাৰিবনে?", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_6", "She prepared carefully for her first English stage presentation", "Past simple achievement", "তাই প্ৰথম ইংৰাজী মঞ্চ উপস্থাপনৰ বাবে যত্নসহকাৰে প্ৰস্তুতি চলাইছিল।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_7", "Listening to short podcasts helps you learn natural expressions", "Everyday listening", "চুটি পডকাষ্ট শুনিলে আপুনি স্বাভাৱিক অভিব্যক্তি শিকিব পাৰে।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_8", "Regular revision keeps new vocabulary fresh in your memory", "Memory strategy", "নিয়মীয়া পুনৰীক্ষণে নতুন শব্দসমূহ আপোনাৰ স্মৃতিত সজীৱ কৰি ৰাখে।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_9", "Our study group meets every weekend to discuss interesting topics", "Group learning", "আমাৰ অধ্যয়ন গোটটো প্ৰতি সপ্তাহান্তত আকৰ্ষণীয় বিষয় আলোচনা কৰিবলৈ মিলিত হয়।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_10", "Making mistakes is a natural part of learning any language", "Growth mindset", "ভুল কৰাটো যিকোনো ভাষা শিকাৰ এটা স্বাভাৱিক অংশ।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_11", "He thanked his mentor for giving helpful pronunciation feedback", "Expressing gratitude", "তেওঁ সহায়ক উচ্চাৰণ পৰামৰ্শ দিয়াৰ বাবে নিজৰ গুৰুক ধন্যবাদ জনালে।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_12", "Good eye contact makes your conversation feel warm and friendly", "Communication skill", "সঠিক চকুৰ সংযোগে আপোনাৰ কথোপকথনক আন্তৰিক আৰু বন্ধুত্বপূৰ্ণ কৰি তোলে।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_13", "We should check our grammar carefully before submitting the essay", "Writing accuracy", "ৰচনাখন জমা দিয়াৰ আগতে আমি ব্যাকৰণ যত্নসহকাৰে পৰীক্ষা কৰা উচিত।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_14", "Traveling to new places teaches us about different cultures", "Cultural learning", "নতুন ঠাই ভ্ৰমণ কৰিলে আমি বিভিন্ন সংস্কৃতিৰ বিষয়ে শিকোঁ।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_15", "She asked the librarian where to find English grammar books", "Indirect question", "তাই পুথিভঁৰালীক ইংৰাজী ব্যাকৰণৰ কিতাপ ক'ত পাব সুধিলে।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_16", "Practicing dialogues with a partner builds real conversation speed", "Partner practice", "সংগীৰ সৈতে সংলাপ অনুশীলন কৰিলে কথোপকথনৰ গতি বৃদ্ধি পায়।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_17", "They decided to organize a debate competition next Friday", "Future planning", "তেওঁলোকে অহা শুক্ৰবাৰে এখন তৰ্ক প্ৰতিযোগিতা আয়োজন কৰিবলৈ সিদ্ধান্ত ল'লে।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_18", "Using simple words clearly is better than memorizing difficult terms", "Smart communication", "কঠিন শব্দ মুখস্থ কৰাতকৈ সহজ শব্দ স্পষ্টকৈ ব্যৱহাৰ কৰা ভাল।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_19", "The weather became pleasant after the sudden afternoon shower", "Describing weather", "হঠাৎ অহা আবেলিৰ বৰষুণৰ পিছত বতৰটো মনোৰম হৈ পৰিল।", "System", "sb_pack_medium"),
        SentenceBuilderChallenge("sb_med_20", "Consistent daily effort brings remarkable progress within a few months", "Consistency tip", "নিয়মীয়া দৈনিক প্ৰচেষ্টাই কেইমাহমানৰ ভিতৰতে উল্লেখযোগ্য অগ্ৰগতি আনে।", "System", "sb_pack_medium"),

        // ==================== HARD CHALLENGE (20 Sentences) ====================
        SentenceBuilderChallenge("sb_4", "Collaborative conversations improve confidence in professional workplace settings", "Workplace English", "পাৰস্পৰিক কথোপকথনে পেছাদাৰী কৰ্মক্ষেত্ৰত আত্মবিশ্বাস বৃদ্ধি কৰে।", "Dean Arthur Pendelton", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_6", "Although the weather was stormy we arrived on time", "Complex clause", "বতৰ ধুমুহাময় আছিল যদিও আমি সময়মতে উপস্থিত হ'লোঁ।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_3", "Despite feeling nervous initially she delivered an inspiring keynote speech", "Contrastive clause", "আৰম্ভণিতে ভয় লাগিলেও তাই এটা অনুপ্ৰেৰণাদায়ক মূল ভাষণ প্ৰদান কৰিলে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_4", "Effective leaders listen attentively before offering thoughtful constructive solutions", "Leadership communication", "দক্ষ নেতাসকলে সুচিন্তিত গঠনমূলক সমাধান আগবঢ়োৱাৰ আগতে মনোযোগেৰে শুনে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_5", "Had we left earlier we would have avoided the heavy traffic", "Inverted conditional", "আমি আগতেই ওলালোঁহেঁতেন তেন্তে প্ৰচণ্ড যান-জঁট এৰাই চলিব পাৰিলোঁহেঁতেন।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_6", "Mastering intonation patterns allows speakers to express subtle emotions accurately", "Advanced phonetics", "সুৰৰ ধৰণ আয়ত্ত কৰিলে বক্তাই সূক্ষ্ম অনুভূতি সঠিকভাৱে প্ৰকাশ কৰিব পাৰে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_7", "Whenever students encounter unfamiliar idioms they should examine the surrounding context", "Reading comprehension", "যেতিয়াই ছাত্ৰ-ছাত্ৰীয়ে অপৰিচিত ফকৰা-যোজনা পায়, চাৰিওফালৰ প্ৰসংগ চোৱা উচিত।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_8", "Not only did he win the debate but he also earned praise", "Correlative conjunction", "তেওঁ কেৱল তৰ্ক প্ৰতিযোগিতাত জয়ী হোৱাই নহয়, প্ৰশংসাও অৰ্জন কৰিলে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_9", "Consistent immersion in authentic English media accelerates natural language acquisition", "Academic vocabulary", "প্ৰকৃত ইংৰাজী মাধ্যমত নিয়মীয়া অনুশীলনে স্বাভাৱিক ভাষা শিক্ষা দ্ৰুততৰ কৰে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_10", "Because the instructions were ambiguous several participants requested further clarification", "Cause and effect", "নিৰ্দেশনাবোৰ অস্পষ্ট হোৱাৰ বাবে কেইবাজনো অংশগ্ৰহণকাৰীয়ে অধিক স্পষ্টীকৰণ বিচাৰিলে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_11", "The committee unanimously approved the proposal after reviewing every financial detail", "Formal reporting", "প্ৰতিটো বিত্তীয় বিৱৰণ পৰ্যালোচনা কৰাৰ পিছত সমিতিখনে সৰ্বসন্মতিক্ৰমে প্ৰস্তাৱটো অনুমোদন জনালে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_12", "Unless you practice speaking aloud regularly passive vocabulary rarely becomes active", "Conditional syntax", "নিয়মীয়াকৈ জোৰেৰে কোৱা অনুশীলন নকৰিলে নিষ্ক্ৰিয় শব্দভাণ্ডাৰ সহজে সক্ৰিয় নহয়।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_13", "Articulating complex ideas concisely is a hallmark of persuasive communication", "Executive speaking", "জটিল ধাৰণাবোৰ সংক্ষেপে স্পষ্টকৈ প্ৰকাশ কৰাটো প্ৰভাৱশালী যোগাযোগৰ লক্ষণ।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_14", "By the time the conference concluded everyone had exchanged valuable insights", "Past perfect sequence", "সম্মিলনখন সমাপ্ত হোৱালৈকে সকলোৱে মূল্যৱান ধাৰণা বিনিময় কৰিছিল।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_15", "Thoughtful pauses during a presentation give listeners space to absorb key points", "Public speaking", "উপস্থাপনৰ মাজত সুচিন্তিত বিৰতিয়ে শ্ৰোতাক মূল কথাবোৰ বুজিবলৈ সময় দিয়ে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_16", "Even though technology simplifies translation genuine human fluency remains deeply valuable", "Concessive clause", "প্ৰযুক্তিয়ে অনুবাদ সহজ কৰিলেও প্ৰকৃত মানৱীয় ভাষিক দক্ষতা অতি মূল্যৱান হৈয়েই আছে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_17", "Structuring your argument logically ensures your audience follows every supporting reason", "Debate structure", "যুক্তিটো যুক্তিসংগতভাৱে সজালে শ্ৰোতাই প্ৰতিটো সহায়ক কাৰণ সহজে অনুসৰণ কৰিব পাৰে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_18", "She demonstrated remarkable resilience while overcoming every obstacle during her preparation", "Formal narrative", "প্ৰস্তুতিৰ সময়ত প্ৰতিটো বাধা অতিক্ৰম কৰোঁতে তাই অসাধাৰণ সহনশীলতা প্ৰদৰ্শন কৰিলে।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_19", "Should any unexpected issues arise please inform the coordinator immediately", "Formal conditional", "যদি কোনো অপ্ৰত্যাশিত সমস্যাৰ উদ্ভৱ হয় তেন্তে অনুগ্ৰহ কৰি সমন্বয়কক লগে লগে জনাওক।", "System", "sb_pack_hard"),
        SentenceBuilderChallenge("sb_hard_20", "Cultivating curiosity and discipline together transforms ordinary learners into eloquent speakers", "Inspirational rhetoric", "কৌতূহল আৰু শৃংখলা একেলগে গঢ়ি তুলিলে সাধাৰণ শিক্ষাৰ্থীও সুবক্তালৈ ৰূপান্তৰিত হয়।", "System", "sb_pack_hard")
    )

    private fun loadInitialSentenceBuilders(): List<SentenceBuilderChallenge> {
        val saved = appPreferences?.getSentenceBuilderChallenges()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultSentenceBuilderChallenges.filter { it.id !in savedIds }
            val merged = saved + missingDefaults
            if (missingDefaults.isNotEmpty()) {
                appPreferences?.saveSentenceBuilderChallenges(merged)
            }
            return merged
        }
        appPreferences?.saveSentenceBuilderChallenges(defaultSentenceBuilderChallenges)
        return defaultSentenceBuilderChallenges
    }

    private val _sentenceBuilderChallenges = MutableStateFlow(loadInitialSentenceBuilders())
    val sentenceBuilderChallenges: StateFlow<List<SentenceBuilderChallenge>> = _sentenceBuilderChallenges.asStateFlow()

    private val defaultListenChooseChallenges = listOf(
        ListenChooseChallenge(
            id = "lc_1",
            audioScript = "Could you please tell me how to get to the nearest subway station?",
            question = "What is the speaker asking for directions to?",
            options = listOf("The airport terminal", "The nearest subway station", "A nearby coffee shop", "The central library"),
            correctIndex = 1,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_2",
            audioScript = "I would like a large cappuccino with oat milk and cinnamon sprinkle, please.",
            question = "What coffee beverage did the customer request?",
            options = listOf("Iced mocha with cream", "Hot black Americano", "Large cappuccino with oat milk", "Espresso double shot"),
            correctIndex = 2,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_3",
            audioScript = "The flight to Chicago will be boarding through gate 24 in fifteen minutes.",
            question = "What gate is the flight boarding through?",
            options = listOf("Gate 14", "Gate 24", "Gate 42", "Gate 34"),
            correctIndex = 1,
            createdBy = "Prof. Eleanor Vance"
        ),
        ListenChooseChallenge(
            id = "lc_4",
            audioScript = "Our quarterly academic review will be held next Tuesday morning at nine sharp.",
            question = "When is the team academic review scheduled?",
            options = listOf("Next Tuesday at 9:00 AM", "This Friday at 3:00 PM", "Tomorrow at noon", "Next Monday at 10:00 AM"),
            correctIndex = 0,
            createdBy = "Dean Arthur Pendelton"
        ),
        ListenChooseChallenge(
            id = "lc_5",
            audioScript = "Heavy rain is expected across the coastal region this evening, so please carry an umbrella.",
            question = "What weather is expected this evening?",
            options = listOf("Sunny and dry skies", "Heavy rain along the coast", "Light snowfall overnight", "Strong desert winds"),
            correctIndex = 1,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_6",
            audioScript = "Welcome to Grand Horizon Hotel. Your room is on the sixth floor, and breakfast is served from seven to ten.",
            question = "Which floor is the guest's room located on?",
            options = listOf("The third floor", "The fifth floor", "The sixth floor", "The eighth floor"),
            correctIndex = 2,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_7",
            audioScript = "Your dental checkup has been rescheduled from Wednesday afternoon to Thursday at eleven thirty.",
            question = "When is the rescheduled dental checkup?",
            options = listOf("Thursday at 11:30 AM", "Wednesday afternoon", "Friday at 11:30 AM", "Tuesday at 10:30 AM"),
            correctIndex = 0,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_8",
            audioScript = "The express train to Boston will depart from platform nine instead of platform four due to track maintenance.",
            question = "Which platform will the Boston express train leave from?",
            options = listOf("Platform 4", "Platform 6", "Platform 9", "Platform 12"),
            correctIndex = 2,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_9",
            audioScript = "We have reserved a quiet corner table for four people under the name Sarah Miller at seven thirty tonight.",
            question = "How many people is the table reserved for?",
            options = listOf("Two people", "Four people", "Six people", "Eight people"),
            correctIndex = 1,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_10",
            audioScript = "Please remember that borrowed reference books must be returned within seven days to avoid a late fee.",
            question = "Within how many days must the books be returned?",
            options = listOf("Three days", "Five days", "Seven days", "Fourteen days"),
            correctIndex = 2,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_11",
            audioScript = "All winter jackets are thirty percent off today, and loyalty members receive an extra ten percent discount.",
            question = "What items are thirty percent off today?",
            options = listOf("Summer sandals", "Winter jackets", "Sports backpacks", "Formal trousers"),
            correctIndex = 1,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_12",
            audioScript = "Before submitting your science report on Friday, please double-check that every chart includes a clear title.",
            question = "When is the science report due?",
            options = listOf("Monday", "Wednesday", "Friday", "Saturday"),
            correctIndex = 2,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_13",
            audioScript = "Take one tablet after dinner with a full glass of water, and store the bottle in a cool dry place.",
            question = "When should the patient take the tablet?",
            options = listOf("Before breakfast", "After dinner", "At midnight", "Every two hours"),
            correctIndex = 1,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_14",
            audioScript = "The guided tour of the ancient history gallery begins in the main lobby in ten minutes.",
            question = "Where does the guided museum tour begin?",
            options = listOf("In the rooftop cafe", "At the gift shop", "In the main lobby", "Outside the parking gate"),
            correctIndex = 2,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_15",
            audioScript = "A courier left two sealed parcels for the marketing department at the front reception desk.",
            question = "Where were the parcels left?",
            options = listOf("In the conference room", "At the front reception desk", "Inside the cafeteria", "Near the elevator"),
            correctIndex = 1,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_16",
            audioScript = "Our evening yoga class starts at six fifteen in Studio B, and mats are provided free of charge.",
            question = "Where is the evening yoga class held?",
            options = listOf("Studio A", "Studio B", "The swimming pool deck", "The main courtyard"),
            correctIndex = 1,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_17",
            audioScript = "Could you pick up fresh tomatoes, whole wheat bread, and a dozen eggs on your way home from work?",
            question = "Which item did the speaker ask for?",
            options = listOf("A dozen eggs", "A bottle of honey", "Frozen strawberries", "A bag of pasta"),
            correctIndex = 0,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_18",
            audioScript = "If the router light stays orange, unplug the power cable for thirty seconds and then plug it back in.",
            question = "How long should the router stay unplugged?",
            options = listOf("Ten seconds", "Thirty seconds", "Two minutes", "Five minutes"),
            correctIndex = 1,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_19",
            audioScript = "The inter-school basketball final has been moved indoors to the community arena because of strong winds.",
            question = "Why was the basketball final moved indoors?",
            options = listOf("Because of strong winds", "Because of a broken scoreboard", "Because of heavy snow", "Because of road construction"),
            correctIndex = 0,
            createdBy = "System"
        ),
        ListenChooseChallenge(
            id = "lc_20",
            audioScript = "Thank you for coming in today. Our hiring manager will review your portfolio and email you our decision by Monday.",
            question = "How will the candidate receive the hiring decision?",
            options = listOf("By regular mail", "By phone call tonight", "By email by Monday", "In person tomorrow"),
            correctIndex = 2,
            createdBy = "System"
        )
    )

    private fun loadInitialListenChooses(): List<ListenChooseChallenge> {
        val saved = appPreferences?.getListenChooseChallenges()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultListenChooseChallenges.filter { it.id !in savedIds }
            val merged = saved + missingDefaults
            if (missingDefaults.isNotEmpty()) {
                appPreferences?.saveListenChooseChallenges(merged)
            }
            return merged
        }
        appPreferences?.saveListenChooseChallenges(defaultListenChooseChallenges)
        return defaultListenChooseChallenges
    }

    private val _listenChooseChallenges = MutableStateFlow(loadInitialListenChooses())
    val listenChooseChallenges: StateFlow<List<ListenChooseChallenge>> = _listenChooseChallenges.asStateFlow()

    private val defaultPronunciationBattleChallenges = listOf(
        PronunciationBattleChallenge("pb_1", "The courageous astronaut explored uncharted territory", "Consonant clusters 'str', 'ch', 'pl'", "Medium", 80, "System"),
        PronunciationBattleChallenge("pb_2", "Peter Piper picked a peck of pickled peppers", "Crisp explosive /p/ consonant rhythm", "Hard", 85, "System"),
        PronunciationBattleChallenge("pb_3", "Thoughtful philosophers thoroughly examine their theories", "Voiced and voiceless 'th' phonemes", "Hard", 85, "Prof. Eleanor Vance"),
        PronunciationBattleChallenge("pb_4", "She sells seashells by the shimmering seashore", "Sibilants /s/ vs /ʃ/ distinction", "Medium", 80, "System"),
        PronunciationBattleChallenge("pb_5", "World development requires extraordinary perseverance", "Liquid 'r' and 'l' consonant blends", "Hard", 85, "Dean Arthur Pendelton"),
        PronunciationBattleChallenge("pb_6", "Vivid violet waves washed over the quiet valley", "Crisp /v/ vs /w/ lip articulation", "Medium", 80, "System"),
        PronunciationBattleChallenge("pb_7", "Bright blue butterflies balanced on blooming branches", "Initial 'br' and 'bl' consonant blends", "Easy", 75, "System"),
        PronunciationBattleChallenge("pb_8", "Thirty-three athletes ran through the misty forest", "Voiceless /θ/ and /r/ transitions", "Medium", 80, "System"),
        PronunciationBattleChallenge("pb_9", "Fresh fruit smoothies taste wonderful every morning", "Smooth /f/ and /fr/ airflow control", "Easy", 75, "System"),
        PronunciationBattleChallenge("pb_10", "Generous judges gently guided the joyful chorus", "Clear /dʒ/ vs /tʃ/ affricate sounds", "Medium", 80, "System"),
        PronunciationBattleChallenge("pb_11", "Singing students practiced rhythmic evening melodies", "Nasal /ŋ/ endings and clear syllables", "Easy", 75, "System"),
        PronunciationBattleChallenge("pb_12", "Quick squirrels quietly gathered acorns by the creek", "Sharp /kw/ and /kr/ onset clusters", "Medium", 80, "System"),
        PronunciationBattleChallenge("pb_13", "The brilliant scientist verified the remarkable discovery", "Multisyllabic word stress and rhythm", "Hard", 85, "System"),
        PronunciationBattleChallenge("pb_14", "Careful climbers crossed the narrow wooden bridge", "Hard /k/ and /kr/ consonant clarity", "Easy", 75, "System"),
        PronunciationBattleChallenge("pb_15", "Zebras zigzagged past dazzling golden horizons", "Buzzing /z/ vs sharp /s/ contrast", "Medium", 80, "System"),
        PronunciationBattleChallenge("pb_16", "Confident speakers deliver clear and persuasive speeches", "Final -s and -ed consonant accuracy", "Medium", 80, "System"),
        PronunciationBattleChallenge("pb_17", "Red lorries and yellow trolleys rolled along the lane", "Rapid /r/ and /l/ tongue agility", "Hard", 85, "System"),
        PronunciationBattleChallenge("pb_18", "Green leaves gleamed brightly after the gentle shower", "Long /iː/ vs short /ɪ/ vowel clarity", "Easy", 75, "System"),
        PronunciationBattleChallenge("pb_19", "Curious travelers photographed ancient mountain temples", "Aspirated /t/, /p/, and /k/ stops", "Medium", 80, "System"),
        PronunciationBattleChallenge("pb_20", "Consistent daily practice builds natural spoken fluency", "Connected speech linking and intonation", "Easy", 75, "System")
    )

    private fun loadInitialPronunciationBattles(): List<PronunciationBattleChallenge> {
        val saved = appPreferences?.getPronunciationBattleChallenges()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultPronunciationBattleChallenges.filter { it.id !in savedIds }
            val merged = saved + missingDefaults
            if (missingDefaults.isNotEmpty()) {
                appPreferences?.savePronunciationBattleChallenges(merged)
            }
            return merged
        }
        appPreferences?.savePronunciationBattleChallenges(defaultPronunciationBattleChallenges)
        return defaultPronunciationBattleChallenges
    }

    private val _pronunciationBattleChallenges = MutableStateFlow(loadInitialPronunciationBattles())
    val pronunciationBattleChallenges: StateFlow<List<PronunciationBattleChallenge>> = _pronunciationBattleChallenges.asStateFlow()

    private val defaultFastVocabularyPacks = listOf(
        FastVocabularyPack(
            id = "fv_pack_easy",
            title = "Easy",
            description = "Core everyday words for quick recall.",
            themeStyle = "Easy",
            durationSeconds = 60,
            xpReward = 40,
            createdBy = "System"
        ),
        FastVocabularyPack(
            id = "fv_pack_medium",
            title = "Medium",
            description = "Expressive academic vocabulary at speed.",
            themeStyle = "Medium",
            durationSeconds = 90,
            xpReward = 60,
            createdBy = "System"
        ),
        FastVocabularyPack(
            id = "fv_pack_hard",
            title = "Hard",
            description = "Advanced precision & formal words.",
            themeStyle = "Hard",
            durationSeconds = 120,
            xpReward = 80,
            createdBy = "System"
        ),
        FastVocabularyPack(
            id = "fv_pack_mixed",
            title = "Mixed",
            description = "Mixed synonyms, meanings & smart contexts.",
            themeStyle = "Mixed",
            durationSeconds = 90,
            xpReward = 70,
            createdBy = "System"
        )
    )

    private fun loadInitialFastVocabularyPacks(): List<FastVocabularyPack> {
        val saved = appPreferences?.getFastVocabularyPacks()
        if (!saved.isNullOrEmpty()) {
            return saved
        }
        appPreferences?.saveFastVocabularyPacks(defaultFastVocabularyPacks)
        return defaultFastVocabularyPacks
    }

    private val _fastVocabularyPacks = MutableStateFlow(loadInitialFastVocabularyPacks())
    val fastVocabularyPacks: StateFlow<List<FastVocabularyPack>> = _fastVocabularyPacks.asStateFlow()

    private fun loadInitialFastVocabularyProgress(): FastVocabularyProgress {
        return appPreferences?.getFastVocabularyProgress() ?: FastVocabularyProgress()
    }

    private val _fastVocabularyProgress = MutableStateFlow(loadInitialFastVocabularyProgress())
    val fastVocabularyProgress: StateFlow<FastVocabularyProgress> = _fastVocabularyProgress.asStateFlow()

    private val defaultFastVocabularyChallenges = listOf(
        // --- 1. Easy Pack (10 Questions) ---
        FastVocabularyChallenge("fv_1", "Articulate", "Choose the closest synonym for 'Articulate':", listOf("Expressive & clear", "Confused & hesitant", "Quiet & shy", "Angry & rude"), 0, "System", "fv_pack_easy"),
        FastVocabularyChallenge("fv_2", "Eloquent", "What does 'Eloquent' describe?", listOf("Persuasive & graceful speaking", "Very fast running", "Complicated math", "Ancient architecture"), 0, "System", "fv_pack_easy"),
        FastVocabularyChallenge("fv_3", "Pragmatic", "A 'Pragmatic' solution is one that is:", listOf("Practical & realistic", "Expensive & luxurious", "Theoretical & untested", "Careless & hurried"), 0, "Prof. Eleanor Vance", "fv_pack_easy"),
        FastVocabularyChallenge("fv_4", "Resilience", "What is the best definition of 'Resilience'?", listOf("Bouncing back from hardship", "Forgetting the past", "Giving up easily", "Avoiding all conflict"), 0, "System", "fv_pack_easy"),
        FastVocabularyChallenge("fv_5", "Collaborate", "When two people 'Collaborate', they:", listOf("Work jointly on a task", "Argue loudly", "Compete against each other", "Work completely alone"), 0, "Dean Arthur Pendelton", "fv_pack_easy"),
        FastVocabularyChallenge("fv_e6", "Generous", "Choose the best meaning of 'Generous':", listOf("Willing to share freely", "Selfish & greedy", "Extremely tired", "Afraid of crowds"), 0, "System", "fv_pack_easy"),
        FastVocabularyChallenge("fv_e7", "Curious", "A 'Curious' learner is eager to:", listOf("Learn and explore new things", "Sleep during class", "Avoid all questions", "Copy someone else"), 0, "System", "fv_pack_easy"),
        FastVocabularyChallenge("fv_e8", "Diligent", "Someone who is 'Diligent' works in a way that is:", listOf("Careful & hardworking", "Lazy & late", "Noisy & careless", "Quick & sloppy"), 0, "System", "fv_pack_easy"),
        FastVocabularyChallenge("fv_e9", "Brief", "Choose the closest synonym for 'Brief':", listOf("Short in duration", "Endless & slow", "Heavy to carry", "Brightly colored"), 0, "System", "fv_pack_easy"),
        FastVocabularyChallenge("fv_e10", "Grateful", "Feeling 'Grateful' means feeling:", listOf("Thankful & appreciative", "Bored & annoyed", "Jealous of others", "Uncertain about plans"), 0, "System", "fv_pack_easy"),

        // --- 2. Medium Pack (15 Questions) ---
        FastVocabularyChallenge("fv_m1", "Ambiguous", "What does 'Ambiguous' mean?", listOf("Open to more than one meaning", "Crystal clear & direct", "Completely impossible", "Happening every morning"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m2", "Candid", "A 'Candid' remark is always:", listOf("Honest & straightforward", "Secretive & coded", "Rude & dishonest", "Repeated too often"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m3", "Coherent", "An essay is 'Coherent' when its ideas are:", listOf("Logical & well connected", "Random & confusing", "Written in capital letters", "Very short"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m4", "Alleviate", "To 'Alleviate' stress means to:", listOf("Make it less severe", "Make it twice as strong", "Ignore it forever", "Write a report about it"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m5", "Innovative", "An 'Innovative' product introduces:", listOf("Fresh & original ideas", "Broken old parts", "Strict classroom rules", "Heavy metal boxes"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m6", "Lucid", "Choose the closest synonym for 'Lucid':", listOf("Clear & easy to understand", "Dark & stormy", "Silent & lonely", "Slow & clumsy"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m7", "Meticulous", "A 'Meticulous' researcher pays great attention to:", listOf("Small details & accuracy", "Loud music", "Gossip & rumors", "Fast shortcuts"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m8", "Persistent", "What describes a 'Persistent' student?", listOf("Continues trying despite difficulty", "Quits after one mistake", "Rarely attends school", "Forgets homework"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m9", "Plausible", "A 'Plausible' explanation seems:", listOf("Believable & reasonable", "Completely absurd", "Funny & playful", "Outdated by centuries"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m10", "Redundant", "Information is 'Redundant' if it is:", listOf("Unnecessarily repetitive", "Top secret", "Proven by science", "Inspired by poetry"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m11", "Skeptical", "Being 'Skeptical' means feeling:", listOf("Doubtful & questioning", "Immediately convinced", "Overjoyed & excited", "Sleepy & calm"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m12", "Substantial", "A 'Substantial' improvement is:", listOf("Considerable & significant", "Barely noticeable", "Imaginary", "Temporary for a second"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m13", "Tactful", "A 'Tactful' speaker shows skill in:", listOf("Avoiding unnecessary offense", "Shouting across the room", "Solving math puzzles", "Memorizing dates"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m14", "Versatile", "A 'Versatile' tool can be used for:", listOf("Many different tasks", "Only one tiny screw", "Decoration in winter", "Nothing practical"), 0, "System", "fv_pack_medium"),
        FastVocabularyChallenge("fv_m15", "Vivid", "A 'Vivid' memory is:", listOf("Clear & lively in detail", "Faded & forgotten", "Boring & dull", "Impossible to describe"), 0, "System", "fv_pack_medium"),

        // --- 3. Hard Pack (20 Questions) ---
        FastVocabularyChallenge("fv_h1", "Ubiquitous", "Something 'Ubiquitous' appears to be:", listOf("Found everywhere", "Extremely rare", "Hidden underground", "Broken beyond repair"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h2", "Ephemeral", "Choose the best meaning of 'Ephemeral':", listOf("Lasting a very short time", "Surviving for centuries", "Carved into marble", "Heavy & immovable"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h3", "Fastidious", "A 'Fastidious' editor is:", listOf("Very attentive to accuracy", "Reckless with facts", "Unable to read quickly", "Indifferent to quality"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h4", "Magnanimous", "A 'Magnanimous' winner is:", listOf("Generous & forgiving", "Petty & vengeful", "Boastful & proud", "Fearful of losing"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h5", "Obfuscate", "To 'Obfuscate' a topic is to:", listOf("Make it unclear & confusing", "Explain it with diagrams", "Summarize it cleanly", "Publish it worldwide"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h6", "Pernicious", "A 'Pernicious' habit causes:", listOf("Gradual & serious harm", "Instant happiness", "Mild amusement", "Athletic stamina"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h7", "Quixotic", "A 'Quixotic' plan is:", listOf("Idealistic & impractical", "Simple & profitable", "Scientifically tested", "Strict & military"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h8", "Reticent", "A 'Reticent' person tends to be:", listOf("Reserved & slow to speak", "Loud & talkative", "Quick to interrupt", "Fond of debates"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h9", "Sagacious", "Choose the synonym for 'Sagacious':", listOf("Wise & insightful", "Foolish & hasty", "Timid & fragile", "Noisy & restless"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h10", "Tenacious", "A 'Tenacious' debater is:", listOf("Firm & determined to hold on", "Quick to surrender", "Absent-minded", "Fond of jokes"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h11", "Venerable", "A 'Venerable' scholar deserves:", listOf("Deep respect for wisdom", "Frequent punishment", "Sudden replacement", "Silent suspicion"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h12", "Zealous", "A 'Zealous' volunteer feels:", listOf("Great energy & enthusiasm", "Total indifference", "Mild irritation", "Constant exhaustion"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h13", "Acumen", "Business 'Acumen' refers to:", listOf("Keen insight & quick judgment", "Heavy debt", "Office furniture", "Slow paperwork"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h14", "Benevolent", "A 'Benevolent' mentor acts with:", listOf("Kindness & goodwill", "Harshness & anger", "Suspicion & greed", "Cold indifference"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h15", "Capricious", "Weather that is 'Capricious' changes:", listOf("Suddenly & unpredictably", "Once every hundred years", "According to a schedule", "Never at all"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h16", "Didactic", "A 'Didactic' story is intended to:", listOf("Teach a moral or lesson", "Frighten the reader", "Sell luxury goods", "Hide historical facts"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h17", "Erudite", "An 'Erudite' lecture displays:", listOf("Deep scholarly knowledge", "Childish humor", "Lack of preparation", "Simple slang"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h18", "Frugal", "Living a 'Frugal' life means being:", listOf("Careful & economical with money", "Wasteful & extravagant", "Loud at parties", "Afraid of travel"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h19", "Gregarious", "A 'Gregarious' host is naturally:", listOf("Sociable & fond of company", "Reclusive & shy", "Rude to visitors", "Strict with silence"), 0, "System", "fv_pack_hard"),
        FastVocabularyChallenge("fv_h20", "Impeccable", "An 'Impeccable' performance has:", listOf("Zero flaws or faults", "Many careless errors", "Poor sound quality", "Low audience interest"), 0, "System", "fv_pack_hard"),

        // --- 4. Mixed Pack (15 Questions) ---
        FastVocabularyChallenge("fv_x1", "Concise", "A 'Concise' summary gives info:", listOf("Briefly & clearly", "With endless repetition", "In secret code", "Without verbs"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x2", "Empathy", "Showing 'Empathy' means:", listOf("Understanding another's feelings", "Ignoring everyone nearby", "Debating every rule", "Memorizing poems"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x3", "Nuance", "A subtle 'Nuance' in tone is a:", listOf("Slight shade of difference", "Giant shout", "Spelling typo", "Loud echo"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x4", "Paradox", "Which describes a 'Paradox'?", listOf("A seemingly contradictory truth", "A simple arithmetic sum", "A pair of shoes", "A map legend"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x5", "Catalyst", "A 'Catalyst' for change:", listOf("Sparks or speeds up action", "Stops all movement", "Hides the outcome", "Collects old dust"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x6", "Antonym:Expand", "Choose the antonym (opposite) of 'Expand':", listOf("Shrink", "Enlarge", "Stretch", "Broadcast"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x7", "Antonym:Scarce", "Choose the antonym (opposite) of 'Scarce':", listOf("Abundant", "Tiny", "Costly", "Hidden"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x8", "Break the ice", "The idiom 'Break the ice' means to:", listOf("Start friendly conversation", "Drop ice cubes outdoors", "End a friendship", "Freeze lake water"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x9", "On cloud nine", "If someone is 'On cloud nine', they feel:", listOf("Extremely happy", "Deeply worried", "Fast asleep", "Hungry for lunch"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x10", "Prolific", "A 'Prolific' author produces:", listOf("Many works abundantly", "One page per decade", "Only blank notebooks", "Silent films"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x11", "Discern", "To 'Discern' the truth is to:", listOf("Perceive or recognize clearly", "Invent a wild rumor", "Forget yesterday", "Shout blindly"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x12", "Reconcile", "To 'Reconcile' two friends means to:", listOf("Restore harmony between them", "Start a louder fight", "Separate them forever", "Write a test"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x13", "Dilemma", "Facing a 'Dilemma' means choosing between:", listOf("Two difficult alternatives", "Ten free desserts", "Simple colors", "Warm jackets"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x14", "Foster", "Schools 'Foster' creativity when they:", listOf("Encourage its growth", "Ban drawing & art", "Punish curiosity", "Close the library"), 0, "System", "fv_pack_mixed"),
        FastVocabularyChallenge("fv_x15", "Exemplify", "To 'Exemplify' a rule is to:", listOf("Illustrate it by example", "Erase it completely", "Break it on purpose", "Keep it secret"), 0, "System", "fv_pack_mixed")
    )

    private fun loadInitialFastVocabulary(): List<FastVocabularyChallenge> {
        val saved = appPreferences?.getFastVocabularyChallenges()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultFastVocabularyChallenges.filter { it.id !in savedIds }
            val normalizedSaved = saved.map { q ->
                if (q.packId.isBlank()) q.copy(packId = "fv_pack_easy") else q
            }
            return normalizedSaved + missingDefaults
        }
        appPreferences?.saveFastVocabularyChallenges(defaultFastVocabularyChallenges)
        return defaultFastVocabularyChallenges
    }

    private val _fastVocabularyChallenges = MutableStateFlow(loadInitialFastVocabulary())
    val fastVocabularyChallenges: StateFlow<List<FastVocabularyChallenge>> = _fastVocabularyChallenges.asStateFlow()

    private val defaultGrammarChallengePacks = listOf(
        GrammarChallengePack(
            id = "gc_pack_tenses",
            title = "Tenses Challenge",
            description = "Practice Present, Past and Future Tenses.",
            themeStyle = "Tenses",
            xpReward = 40,
            createdBy = "System"
        ),
        GrammarChallengePack(
            id = "gc_pack_narration",
            title = "Narration Challenge",
            description = "Change Direct and Indirect Speech.",
            themeStyle = "Narration",
            xpReward = 40,
            createdBy = "System"
        ),
        GrammarChallengePack(
            id = "gc_pack_determiners",
            title = "Determiners Challenge",
            description = "Use Correct Determiners (a, an, the etc.).",
            themeStyle = "Determiners",
            xpReward = 40,
            createdBy = "System"
        ),
        GrammarChallengePack(
            id = "gc_pack_prepositions",
            title = "Prepositions Challenge",
            description = "Choose the correct Prepositions.",
            themeStyle = "Prepositions",
            xpReward = 40,
            createdBy = "System"
        )
    )

    private fun loadInitialGrammarChallengePacks(): List<GrammarChallengePack> {
        val saved = appPreferences?.getGrammarChallengePacks()
        if (!saved.isNullOrEmpty()) {
            return saved
        }
        appPreferences?.saveGrammarChallengePacks(defaultGrammarChallengePacks)
        return defaultGrammarChallengePacks
    }

    private val _grammarChallengePacks = MutableStateFlow(loadInitialGrammarChallengePacks())
    val grammarChallengePacks: StateFlow<List<GrammarChallengePack>> = _grammarChallengePacks.asStateFlow()

    private val defaultGrammarChallenges = listOf(
        // --- 1. Tenses Challenge (10 Questions) ---
        GrammarChallengeQuestion("gc_1", "If I ___ more time, I would practice conversational English every evening.", listOf("have", "had", "will have", "would have"), 1, "Second conditional uses past simple ('had') in the 'if' clause for hypothetical situations.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_3", "Listen! The professor ___ the key grammar points on the board.", listOf("explains", "is explaining", "explained", "has explained"), 1, "Present continuous is used for actions taking place right at this moment ('Listen!').", "Tenses", "Prof. Eleanor Vance", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t3", "She ___ English at this academy since 2023.", listOf("teaches", "is teaching", "has been teaching", "taught"), 2, "Use Present Perfect Continuous ('has been teaching') for an action that started in the past and continues now.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t4", "By the time we arrived at the hall, the seminar ___.", listOf("already started", "had already started", "has already started", "starts"), 1, "Past Perfect ('had started') describes an action completed before another past action.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t5", "Tomorrow at 10 AM, our class ___ the speaking assessment.", listOf("will take", "will be taking", "took", "has taken"), 1, "Future Continuous ('will be taking') expresses an action in progress at a specific future time.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t6", "Water ___ at 100 degrees Celsius at standard pressure.", listOf("boil", "is boiling", "boils", "boiled"), 2, "Use Present Simple ('boils') for universal truths and scientific facts.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t7", "While I ___ to school, I saw a rainbow in the sky.", listOf("walk", "was walking", "have walked", "walked"), 1, "Use Past Continuous ('was walking') for an ongoing background action interrupted by a past event.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t8", "They ___ their project before the deadline next Friday.", listOf("finish", "will have finished", "finished", "are finishing"), 1, "Future Perfect ('will have finished') shows an action completed before a future deadline.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t9", "My brother usually ___ to work by bicycle.", listOf("go", "goes", "is going", "went"), 1, "Use Present Simple ('goes') for regular habits and routines ('usually').", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t10", "We ___ our final grammar exam last Monday.", listOf("completed", "have completed", "complete", "are completing"), 0, "Use Past Simple ('completed') when a specific finished past time ('last Monday') is mentioned.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t11", "She ___ to the library every Saturday morning.", listOf("go", "goes", "is going", "has gone"), 1, "Use Present Simple ('goes') with third-person singular subjects for regular routines.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t12", "Look at those dark clouds! It ___ rain very soon.", listOf("is going to", "rained", "has rained", "was going to"), 0, "Use 'be going to' for predictions backed by clear present evidence ('dark clouds').", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t13", "I ___ never ___ such an inspiring speech before today.", listOf("have / heard", "had / hear", "was / hearing", "am / heard"), 0, "Use Present Perfect ('have heard') for life experiences up to the present moment.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t14", "When the teacher entered the room, the students ___ quietly.", listOf("read", "were reading", "have read", "will read"), 1, "Past Continuous ('were reading') describes an action already in progress when another past event occurred.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t15", "By next year, Ananya ___ her spoken English diploma.", listOf("earns", "earned", "will have earned", "is earning"), 2, "Future Perfect ('will have earned') describes an action finished before a future point ('by next year').", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t16", "He ___ for two hours before his friends finally arrived.", listOf("has waited", "had been waiting", "waits", "is waiting"), 1, "Past Perfect Continuous ('had been waiting') highlights duration leading up to another past event.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t17", "Right now, the debate team ___ their opening arguments.", listOf("rehearses", "rehearsed", "is rehearsing", "has rehearsed"), 2, "Use Present Continuous ('is rehearsing') for actions happening right now.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t18", "If you heat ice to zero degrees, it ___ into water.", listOf("melted", "melts", "will melting", "had melted"), 1, "Zero conditional uses Present Simple ('melts') in both clauses for general scientific facts.", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t19", "They ___ in Guwahati for five years before moving to Shillong.", listOf("live", "have lived", "had lived", "are living"), 2, "Use Past Perfect ('had lived') for a past period completed before another past action ('moving').", "Tenses", "System", "gc_pack_tenses"),
        GrammarChallengeQuestion("gc_t20", "Don't worry—I ___ you carry those heavy textbooks.", listOf("help", "will help", "helped", "was helping"), 1, "Use 'will' ('will help') for spontaneous offers and instant decisions made at the moment of speaking.", "Tenses", "System", "gc_pack_tenses"),

        // --- 2. Narration Challenge (10 Questions) ---
        GrammarChallengeQuestion("gc_n1", "He said, \"I am studying English.\" → Indirect: He said that he ___ English.", listOf("is studying", "was studying", "has studied", "will study"), 1, "In indirect speech, Present Continuous ('am studying') backshifts to Past Continuous ('was studying').", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n2", "She said, \"I have finished my homework.\" → She said that she ___ her homework.", listOf("finished", "had finished", "has finished", "was finishing"), 1, "Present Perfect ('have finished') changes to Past Perfect ('had finished') in reported speech.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n3", "The teacher said to us, \"Open your books.\" → The teacher ___ us to open our books.", listOf("said", "ordered", "told", "asked if"), 2, "Imperative sentences use reporting verbs like 'told' or 'instructed' + object + 'to'-infinitive.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n4", "Rohan asked me, \"Where do you live?\" → Rohan asked me where I ___.", listOf("live", "lived", "did live", "am living"), 1, "Reported wh-questions keep statement word order (subject + verb) and backshift Present Simple to Past Simple.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n5", "Mother said, \"The sun rises in the east.\" → Mother said that the sun ___ in the east.", listOf("rose", "rises", "had risen", "was rising"), 1, "Universal truths do not change tense in indirect speech; Present Simple ('rises') stays unchanged.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n6", "She asked him, \"Are you coming today?\" → She asked him ___ coming that day.", listOf("that he was", "if he was", "was he", "whether is he"), 1, "Yes/no questions use 'if' or 'whether' with statement word order ('if he was') and 'today' becomes 'that day'.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n7", "Amit said, \"I will call you tomorrow.\" → Amit said that he ___ me the next day.", listOf("will call", "would call", "called", "can call"), 1, "In indirect speech, 'will' changes to 'would' and 'tomorrow' becomes 'the next day'.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n8", "The coach said, \"Bravo! You played well.\" → The coach ___ them that they had played well.", listOf("exclaimed", "applauded", "asked", "warned"), 1, "Exclamatory praise with 'Bravo!' is reported with 'applauded' or 'praised'.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n9", "She said, \"I can speak three languages.\" → She said that she ___ speak three languages.", listOf("can", "could", "may", "might"), 1, "The modal 'can' changes to 'could' in indirect speech when the reporting verb is in the past.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n10", "He said to me, \"Please help me.\" → He ___ me to help him.", listOf("ordered", "requested", "told", "shouted"), 1, "Polite requests starting with 'Please' are reported using 'requested' + object + 'to'-infinitive.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n11", "Priya said, \"I bought a new dictionary yesterday.\" → Priya said that she ___ a new dictionary the previous day.", listOf("bought", "had bought", "has bought", "buys"), 1, "Past Simple ('bought') backshifts to Past Perfect ('had bought'), and 'yesterday' changes to 'the previous day'.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n12", "The doctor said to him, \"Do not skip breakfast.\" → The doctor advised him ___ breakfast.", listOf("not to skip", "to not skipped", "don't skip", "not skipping"), 0, "Negative imperatives in indirect speech use 'not to' + base verb ('not to skip').", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n13", "She said, \"I may visit the museum this weekend.\" → She said that she ___ visit the museum that weekend.", listOf("may", "might", "will", "shall"), 1, "In indirect speech, 'may' changes to 'might' and 'this' becomes 'that'.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n14", "He asked her, \"Did you enjoy the workshop?\" → He asked her whether she ___ the workshop.", listOf("enjoyed", "had enjoyed", "has enjoyed", "enjoys"), 1, "Past Simple yes/no questions ('Did you enjoy') backshift to Past Perfect ('had enjoyed') in reported speech.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n15", "The captain said, \"Hurrah! We have won the cup!\" → The captain exclaimed with joy that they ___ the cup.", listOf("won", "have won", "had won", "will win"), 2, "Exclamations of joy use 'exclaimed with joy' and backshift Present Perfect ('have won') to Past Perfect ('had won').", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n16", "Rahul said, \"I must finish this essay tonight.\" → Rahul said that he ___ finish that essay that night.", listOf("has to", "had to", "will have to", "musted"), 1, "'Must' expressing obligation typically changes to 'had to' in indirect speech, and 'tonight' becomes 'that night'.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n17", "Teacher: \"Why are you late, Kabir?\" → The teacher asked Kabir why ___ late.", listOf("was he", "he was", "is he", "he is"), 1, "Indirect wh-questions place the subject before the verb ('why he was late') with no question mark.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n18", "Neha said to me, \"Let us practice together.\" → Neha ___ that we should practice together.", listOf("ordered", "suggested", "asked", "warned"), 1, "Proposals beginning with 'Let us' are reported using 'suggested' or 'proposed' + 'that ... should'.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n19", "Grandfather said, \"May you succeed in life!\" → Grandfather ___ that I might succeed in life.", listOf("commanded", "prayed", "enquired", "denied"), 1, "Optative sentences expressing blessings or wishes use reporting verbs like 'prayed' or 'wished' with 'might'.", "Narration", "System", "gc_pack_narration"),
        GrammarChallengeQuestion("gc_n20", "She says, \"I love reading poetry.\" → She says that she ___ reading poetry.", listOf("loved", "loves", "had loved", "was loving"), 1, "When the reporting verb is in the present tense ('says'), the tense of the reported clause does not change.", "Narration", "System", "gc_pack_narration"),

        // --- 3. Determiners Challenge (10 Questions) ---
        GrammarChallengeQuestion("gc_d1", "She is ___ honest student who always speaks clearly.", listOf("a", "an", "the", "any"), 1, "Use 'an' before words starting with a vowel sound; the 'h' in 'honest' is silent.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d2", "___ Brahmaputra is one of the longest rivers in Asia.", listOf("A", "An", "The", "Some"), 2, "Use the definite article 'The' before the names of rivers, oceans, and mountain ranges.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d3", "He joined ___ university in London to study literature.", listOf("a", "an", "the", "many"), 0, "'University' begins with a consonant 'yoo' sound (/juː/), so it takes 'a', not 'an'.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d4", "Could you lend me ___ sugar for my morning tea?", listOf("many", "a few", "some", "several"), 2, "'Sugar' is an uncountable noun; 'some' is used in polite requests for uncountable nouns.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d5", "There isn't ___ milk left in the refrigerator.", listOf("many", "some", "much", "few"), 2, "Use 'much' with uncountable nouns ('milk') in negative sentences and questions.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d6", "___ student in the classroom received a speaking certificate.", listOf("All", "Many", "Every", "Both"), 2, "'Every' is used with a singular countable noun ('student') and singular verb.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d7", "We have ___ time left before the bell rings, so hurry up!", listOf("a few", "few", "little", "many"), 2, "'Little' (without 'a') means almost none, used with uncountable nouns like 'time'.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d8", "I bought ___ new books from the book fair yesterday.", listOf("much", "a little", "a few", "every"), 2, "'A few' means a small positive number and is used with plural countable nouns ('books').", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d9", "Have you read ___ storybooks on that top shelf?", listOf("much", "any", "little", "a"), 1, "'Any' is commonly used in questions with plural or uncountable nouns.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d10", "She plays ___ piano beautifully at school concerts.", listOf("a", "an", "the", "few"), 2, "Use 'the' before musical instruments when talking about playing them ('play the piano').", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d11", "My uncle waited for ___ hour outside the auditorium.", listOf("a", "an", "the", "many"), 1, "'Hour' starts with a silent 'h' and a vowel sound, so it requires the indefinite article 'an'.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d12", "___ Himalayas form a magnificent mountain barrier in the north.", listOf("A", "An", "The", "Few"), 2, "Use 'The' before the names of plural mountain ranges ('The Himalayas').", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d13", "Only ___ seats remained empty during the annual debate.", listOf("a little", "a few", "much", "every"), 1, "Use 'a few' with plural countable nouns like 'seats'.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d14", "___ of the two answers is acceptable for this question.", listOf("Every", "Either", "All", "Many"), 1, "'Either' refers to one or the other of exactly two choices and takes a singular verb.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d15", "He gave me ___ useful advice before my interview.", listOf("an", "many", "some", "a few"), 2, "'Advice' is an uncountable noun in English, so use 'some' rather than 'an' or 'many'.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d16", "It was ___ one-way street, so we turned around carefully.", listOf("a", "an", "the", "few"), 0, "'One' begins with a consonant /w/ sound ('wun'), so it takes 'a', not 'an'.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d17", "___ knowledge is a dangerous thing, says the famous proverb.", listOf("A few", "A little", "Many", "Several"), 1, "'Knowledge' is uncountable; 'a little' expresses a small amount of an uncountable noun.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d18", "___ players on the winning squad shook hands respectfully.", listOf("Every", "Each", "All", "Much"), 2, "'All' works with plural countable nouns ('players'), whereas 'every' and 'each' take singular nouns.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d19", "How ___ pages do we need to read for tomorrow's lesson?", listOf("much", "many", "little", "any"), 1, "Use 'many' with plural countable nouns ('pages') in questions.", "Determiners", "System", "gc_pack_determiners"),
        GrammarChallengeQuestion("gc_d20", "She is ___ tallest speaker in our entire English club.", listOf("a", "an", "the", "some"), 2, "Superlative adjectives ('tallest') are always preceded by the definite article 'the'.", "Determiners", "System", "gc_pack_determiners"),

        // --- 4. Prepositions Challenge (10 Questions) ---
        GrammarChallengeQuestion("gc_2", "She has been living in London ___ over three years.", listOf("since", "for", "during", "in"), 1, "Use 'for' to express a duration of time ('over three years').", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_4", "The English workshop starts ___ Monday morning at 9 AM.", listOf("at", "in", "on", "by"), 2, "Use 'on' before specific days of the week and parts of specific days ('on Monday morning').", "Prepositions", "Dean Arthur Pendelton", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p3", "The principal congratulated Fariha ___ her exceptional speech.", listOf("for", "on", "at", "with"), 1, "The correct preposition following 'congratulate' is always 'on' (congratulate someone on something).", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p4", "The cat jumped ___ the box and hid quietly inside.", listOf("on", "into", "under", "between"), 1, "'Into' expresses movement from outside to the inside of an enclosed space.", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p5", "Divide these practice worksheets equally ___ the four students.", listOf("between", "among", "beside", "across"), 1, "Use 'among' when referring to more than two people or things; 'between' is for two.", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p6", "Our train arrives ___ the central station at 6:30 PM.", listOf("in", "at", "on", "to"), 1, "Use 'arrive at' for specific buildings, stations, or airports, and 'arrive in' for cities/countries.", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p7", "She is very fond ___ reading classic English novels.", listOf("with", "of", "for", "about"), 1, "The adjective 'fond' is always followed by the preposition 'of' ('fond of').", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p8", "We usually go on a family picnic ___ December.", listOf("at", "on", "in", "since"), 2, "Use 'in' for months, years, and seasons ('in December').", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p9", "Please write your answers ___ a blue or black pen.", listOf("by", "with", "from", "on"), 1, "Use 'with' to indicate the instrument or tool used to perform an action ('with a pen').", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p10", "The library is situated ___ the science lab and the auditorium.", listOf("among", "between", "through", "into"), 1, "Use 'between' when locating something relative to two distinct places.", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p11", "He has been practicing public speaking ___ last January.", listOf("for", "since", "from", "by"), 1, "Use 'since' with a specific starting point in time ('last January').", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p12", "She is very good ___ explaining complex grammar rules simply.", listOf("in", "at", "on", "for"), 1, "Use 'good at' when describing skill or ability in an activity.", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p13", "The bridge was built ___ the wide river in 2019.", listOf("into", "across", "between", "among"), 1, "'Across' indicates spanning from one side of a river or road to the other.", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p14", "Students must submit their essays ___ Friday evening at the latest.", listOf("by", "since", "into", "among"), 0, "'By' indicates a deadline—at or before a specific time.", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p15", "This English workbook belongs ___ the school library.", listOf("for", "with", "to", "at"), 2, "The verb 'belong' is always paired with the preposition 'to' ('belongs to').", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p16", "We walked quietly ___ the shaded forest path at sunrise.", listOf("through", "between", "at", "on"), 0, "'Through' describes movement inside and out the other side of an area like a forest or tunnel.", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p17", "Are you interested ___ joining the weekend debate club?", listOf("on", "at", "in", "of"), 2, "The adjective 'interested' always takes the preposition 'in' ('interested in').", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p18", "The painting hangs neatly ___ the wooden study desk.", listOf("above", "into", "since", "among"), 0, "'Above' indicates a higher position directly over something without touching it.", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p19", "She apologized ___ arriving five minutes late to the session.", listOf("to", "for", "with", "on"), 1, "Use 'apologize for' before the reason or action ('apologize for arriving late').", "Prepositions", "System", "gc_pack_prepositions"),
        GrammarChallengeQuestion("gc_p20", "My sister prefers reading books ___ watching television.", listOf("than", "from", "to", "over"), 2, "The verb 'prefer' takes 'to' when comparing two nouns or gerunds ('prefer A to B').", "Prepositions", "System", "gc_pack_prepositions")
    )

    private fun inferGrammarPackId(category: String): String {
        return when {
            category.contains("narration", ignoreCase = true) || category.contains("speech", ignoreCase = true) -> "gc_pack_narration"
            category.contains("determiner", ignoreCase = true) || category.contains("article", ignoreCase = true) -> "gc_pack_determiners"
            category.contains("preposition", ignoreCase = true) -> "gc_pack_prepositions"
            else -> "gc_pack_tenses"
        }
    }

    private fun loadInitialGrammarChallenges(): List<GrammarChallengeQuestion> {
        val saved = appPreferences?.getGrammarChallenges()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultGrammarChallenges.filter { it.id !in savedIds }
            val normalizedSaved = saved.map { q ->
                if (q.packId.isBlank()) q.copy(packId = inferGrammarPackId(q.category)) else q
            }
            val merged = normalizedSaved + missingDefaults
            if (missingDefaults.isNotEmpty()) {
                appPreferences?.saveGrammarChallenges(merged)
            }
            return merged
        }
        appPreferences?.saveGrammarChallenges(defaultGrammarChallenges)
        return defaultGrammarChallenges
    }

    private val _grammarChallenges = MutableStateFlow(loadInitialGrammarChallenges())
    val grammarChallenges: StateFlow<List<GrammarChallengeQuestion>> = _grammarChallenges.asStateFlow()

    private val defaultPictureVocabChallenges = listOf(
        PictureVocabChallenge("pv_1", "🩺", "Stethoscope", "/ˈsteθ.ə.skəʊp/", "An instrument used by medical doctors to listen to heart and lungs", listOf("Stethoscope", "Microscope", "Thermometer", "Telescope"), "System"),
        PictureVocabChallenge("pv_2", "✈️", "Airplane", "/ˈeə.pleɪn/", "A powered flying vehicle with fixed wings", listOf("Airplane", "Helicopter", "Submarine", "Spaceship"), "System"),
        PictureVocabChallenge("pv_3", "📚", "Library", "/ˈlaɪ.brər.i/", "A quiet room or building containing books for reading or study", listOf("Library", "Bakery", "Auditorium", "Laboratory"), "System"),
        PictureVocabChallenge("pv_4", "🍳", "Cooking", "/ˈkʊk.ɪŋ/", "The practice or skill of preparing food by combining ingredients", listOf("Cooking", "Gardening", "Sewing", "Painting"), "System"),
        PictureVocabChallenge("pv_5", "🎸", "Guitar", "/ɡɪˈtɑːr/", "A musical instrument having six strings played with fingers or pick", listOf("Guitar", "Violin", "Drum", "Saxophone"), "System"),
        PictureVocabChallenge("pv_6", "🏃", "Sprinting", "/ˈsprɪn.tɪŋ/", "Running at full speed over a short distance", listOf("Sprinting", "Swimming", "Jumping", "Climbing"), "System"),
        PictureVocabChallenge("pv_7", "🔬", "Microscope", "/ˈmaɪ.krə.skəʊp/", "A laboratory instrument used to view tiny organisms and cells up close", listOf("Microscope", "Telescope", "Binoculars", "Magnifier"), "System"),
        PictureVocabChallenge("pv_8", "🧭", "Compass", "/ˈkʌm.pəs/", "A navigation tool with a magnetic needle that points toward north", listOf("Compass", "Stopwatch", "Thermometer", "Barometer"), "System"),
        PictureVocabChallenge("pv_9", "🔭", "Telescope", "/ˈtel.ɪ.skəʊp/", "An optical instrument designed to observe distant stars and planets", listOf("Telescope", "Microscope", "Periscope", "Projector"), "System"),
        PictureVocabChallenge("pv_10", "🌋", "Volcano", "/vɒlˈkeɪ.nəʊ/", "A mountain with an opening through which molten lava and ash erupt", listOf("Volcano", "Glacier", "Waterfall", "Canyon"), "System"),
        PictureVocabChallenge("pv_11", "🎒", "Backpack", "/ˈbæk.pæk/", "A durable bag worn on the shoulders to carry books and travel gear", listOf("Backpack", "Suitcase", "Briefcase", "Handbag"), "System"),
        PictureVocabChallenge("pv_12", "🎻", "Violin", "/ˌvaɪ.əˈlɪn/", "A wooden stringed instrument played with a bow held against the chin", listOf("Violin", "Guitar", "Trumpet", "Flute"), "System"),
        PictureVocabChallenge("pv_13", "⚓", "Anchor", "/ˈæŋ.kər/", "A heavy metal hook dropped into the sea to hold a ship in place", listOf("Anchor", "Paddle", "Rudder", "Lantern"), "System"),
        PictureVocabChallenge("pv_14", "🦋", "Butterfly", "/ˈbʌt.ə.flaɪ/", "A colorful insect with broad patterned wings that feeds on flower nectar", listOf("Butterfly", "Dragonfly", "Grasshopper", "Ladybug"), "System"),
        PictureVocabChallenge("pv_15", "🏛️", "Museum", "/mjuːˈziː.əm/", "A public building where historical artifacts and artworks are displayed", listOf("Museum", "Stadium", "Pharmacy", "Factory"), "System"),
        PictureVocabChallenge("pv_16", "☂️", "Umbrella", "/ʌmˈbrel.ə/", "A folding canopy supported on ribs to protect you from rain or sun", listOf("Umbrella", "Raincoat", "Parachute", "Curtain"), "System"),
        PictureVocabChallenge("pv_17", "🚂", "Locomotive", "/ˌləʊ.kəˈməʊ.tɪv/", "A powered railway engine built to pull passenger or freight train cars", listOf("Locomotive", "Submarine", "Tractor", "Scooter"), "System"),
        PictureVocabChallenge("pv_18", "🕰️", "Clock", "/klɒk/", "A mechanical or digital device used to measure and display the time", listOf("Clock", "Calendar", "Calculator", "Thermometer"), "System"),
        PictureVocabChallenge("pv_19", "🎨", "Palette", "/ˈpæl.ət/", "A flat wooden board on which an artist mixes paint colors before brushing", listOf("Palette", "Easel", "Sculpture", "Sketchbook"), "System"),
        PictureVocabChallenge("pv_20", "🌵", "Cactus", "/ˈkæk.təs/", "A hardy desert plant with thick water-storing stems and sharp spines", listOf("Cactus", "Bamboo", "Fern", "Orchid"), "System")
    )

    private fun loadInitialPictureVocabChallenges(): List<PictureVocabChallenge> {
        val saved = appPreferences?.getPictureVocabChallenges()
        if (!saved.isNullOrEmpty()) {
            val savedIds = saved.map { it.id }.toSet()
            val missingDefaults = defaultPictureVocabChallenges.filter { it.id !in savedIds }
            val merged = saved + missingDefaults
            if (missingDefaults.isNotEmpty()) {
                appPreferences?.savePictureVocabChallenges(merged)
            }
            return merged
        }
        appPreferences?.savePictureVocabChallenges(defaultPictureVocabChallenges)
        return defaultPictureVocabChallenges
    }

    private val _pictureVocabChallenges = MutableStateFlow(loadInitialPictureVocabChallenges())
    val pictureVocabChallenges: StateFlow<List<PictureVocabChallenge>> = _pictureVocabChallenges.asStateFlow()

    init {
        refreshLeaderboard()
        _vocabularyWords.value.forEach { w ->
            registerWordInEngines(w)
        }
    }

    fun switchRole(newRole: Role) {
        val updatedUser = when (newRole) {
            Role.STUDENT -> {
                val std = _adminStudents.value.find { it.id == "std_001" }
                User(
                    id = std?.id ?: "std_001",
                    name = std?.name ?: "Alex Morgan",
                    email = std?.email ?: "alex.morgan@linguaquest.edu",
                    role = Role.STUDENT,
                    avatarEmoji = std?.avatarEmoji ?: "🦉",
                    batch = std?.batch ?: AcademicClasses.DEFAULT_CLASS,
                    isActive = std?.isActive ?: true,
                    joinedDate = std?.joinedDate ?: "Nov 2026",
                    securityPin = std?.securityPin?.ifBlank { "1234" } ?: "1234"
                )
            }
            Role.TEACHER -> _adminTeachers.value.firstOrNull { it.isActive }
                ?: _adminTeachers.value.firstOrNull()
                ?: User("tch_001", "Prof. Eleanor Vance", "e.vance@linguaquest.edu", Role.TEACHER, "👩‍🏫", "Lead Instructor", securityPin = "7321")
            Role.ADMIN -> User("adm_001", "Dean Arthur Pendelton", "admin@linguaquest.edu", Role.ADMIN, "🛡️", "Head of Academics", securityPin = "9842")
        }
        _currentUser.value = updatedUser
        if (newRole == Role.ADMIN) {
            setAdminSession(true)
        }
        if (newRole == Role.STUDENT) {
            setStudentProfileUserId(updatedUser.id, updatedUser.name)
            applyPendingStudentPanelResetIfNeeded(updatedUser.id, updatedUser.email)
        } else {
            refreshLeaderboard()
        }
    }

    fun setCurrentUser(user: User) {
        _currentUser.value = user
        if (user.role == Role.ADMIN) {
            setAdminSession(true)
            _pendingClassRecap.value = null
            _lastClassRecap.value = null
        } else if (user.role == Role.STUDENT) {
            _pendingClassRecap.value = appPreferences?.getPendingClassRecap(user.id)
            _lastClassRecap.value = appPreferences?.getLastClassRecap(user.id)
        } else {
            _pendingClassRecap.value = null
            _lastClassRecap.value = null
        }
        refreshLeaderboard()
    }

    fun setStudentProfile(profile: StudentProfile) {
        _studentProfile.value = profile
        appPreferences?.saveStudentProfile(profile)
        refreshLeaderboard()
    }

    private fun createCleanStudentProfile(studentId: String, level: LearningLevel = LearningLevel.BEGINNER): StudentProfile {
        return StudentProfile(
            userId = studentId,
            currentLevel = level,
            streakDays = 0,
            xpPoints = 0,
            coins = 0,
            league = "Bronze League",
            overallScore = 0,
            speakingScore = 0,
            pronunciationScore = 0,
            fluencyScore = 0,
            grammarScore = 0,
            vocabularyScore = 0,
            listeningScore = 0,
            readingScore = 0,
            completedStagesCount = 0,
            speakingPracticeMinutes = 0,
            lastPracticeDate = ""
        )
    }

    fun setStudentProfileUserId(studentId: String, studentName: String) {
        val info = _adminStudents.value.find { it.id == studentId || it.email.equals(studentId, ignoreCase = true) || it.name.equals(studentName, ignoreCase = true) }
        val saved = appPreferences?.getStudentProfile(studentId)
        val isResetStarter = info != null && info.xpPoints == 0 && info.streakDays == 0 && info.speakingScore == 0
        val initialOrSaved = if (isResetStarter) {
            if (saved != null && saved.xpPoints == 0 && saved.streakDays == 0) {
                saved.copy(currentLevel = info!!.level, league = "Bronze League")
            } else {
                createCleanStudentProfile(studentId, info!!.level)
            }
        } else if (saved != null) {
            if (info != null) {
                val overall = (info.speakingScore + info.pronunciationScore + info.fluencyScore + info.grammarScore + info.vocabularyScore + info.listeningScore) / 6
                saved.copy(
                    currentLevel = info.level,
                    streakDays = maxOf(saved.streakDays, info.streakDays),
                    xpPoints = maxOf(saved.xpPoints, info.xpPoints),
                    overallScore = if (saved.overallScore > 0) saved.overallScore else overall,
                    speakingScore = if (saved.speakingScore > 0) saved.speakingScore else info.speakingScore,
                    pronunciationScore = if (saved.pronunciationScore > 0) saved.pronunciationScore else info.pronunciationScore,
                    fluencyScore = if (saved.fluencyScore > 0) saved.fluencyScore else info.fluencyScore,
                    grammarScore = if (saved.grammarScore > 0) saved.grammarScore else info.grammarScore,
                    vocabularyScore = if (saved.vocabularyScore > 0) saved.vocabularyScore else info.vocabularyScore,
                    listeningScore = if (saved.listeningScore > 0) saved.listeningScore else info.listeningScore
                )
            } else saved
        } else {
            if (info != null) {
                val overall = (info.speakingScore + info.pronunciationScore + info.fluencyScore + info.grammarScore + info.vocabularyScore + info.listeningScore) / 6
                StudentProfile(
                    userId = studentId,
                    currentLevel = info.level,
                    streakDays = maxOf(info.streakDays, 1),
                    xpPoints = info.xpPoints,
                    coins = (info.xpPoints / 4).coerceAtLeast(100),
                    league = when {
                        info.xpPoints >= 2500 -> "Diamond League"
                        info.xpPoints >= 1800 -> "Platinum League"
                        info.xpPoints >= 1200 -> "Gold League"
                        info.xpPoints >= 700 -> "Silver League"
                        else -> "Bronze League"
                    },
                    overallScore = overall,
                    speakingScore = info.speakingScore,
                    pronunciationScore = info.pronunciationScore,
                    fluencyScore = info.fluencyScore,
                    grammarScore = info.grammarScore,
                    vocabularyScore = info.vocabularyScore,
                    listeningScore = info.listeningScore,
                    readingScore = 80,
                    completedStagesCount = if (info.xpPoints > 1500) 14 else 5,
                    speakingPracticeMinutes = (info.xpPoints / 10).coerceAtLeast(30),
                    lastPracticeDate = getTodayDateString()
                )
            } else {
                StudentProfile(
                    userId = studentId,
                    currentLevel = LearningLevel.BEGINNER,
                    streakDays = 1,
                    xpPoints = 100,
                    coins = 50,
                    league = "Bronze League",
                    overallScore = 75,
                    speakingScore = 75,
                    pronunciationScore = 78,
                    fluencyScore = 72,
                    grammarScore = 80,
                    vocabularyScore = 76,
                    listeningScore = 82,
                    readingScore = 75,
                    completedStagesCount = 0,
                    speakingPracticeMinutes = 0,
                    lastPracticeDate = getTodayDateString()
                )
            }
        }
        _studentProfile.value = initialOrSaved
        appPreferences?.saveStudentProfile(initialOrSaved)
        refreshLeaderboard()
    }

    // Dynamic Speaking Practice Evaluation Recording & CEFR Progression
    fun recordSpeakingPracticeResult(
        eval: com.example.data.model.SpeakingEvaluation,
        practiceMinutesToAdd: Int = 2
    ) {
        if (eval.overallScore <= 0) return

        val today = getTodayDateString()
        val yesterday = getYesterdayDateString()

        _studentProfile.update { current ->
            // Smooth dynamic rolling average based on student's actual performance
            val newSpeaking = ((current.speakingScore * 2 + eval.overallScore) / 3).coerceIn(40, 99)
            val newPronunciation = ((current.pronunciationScore * 2 + eval.pronunciationScore) / 3).coerceIn(40, 99)
            val newFluency = ((current.fluencyScore * 2 + eval.fluencyScore) / 3).coerceIn(40, 99)
            val newGrammar = if (eval.grammarScore > 0) ((current.grammarScore * 2 + eval.grammarScore) / 3).coerceIn(40, 99) else current.grammarScore
            val newVocab = if (eval.vocabularyScore > 0) ((current.vocabularyScore * 2 + eval.vocabularyScore) / 3).coerceIn(40, 99) else current.vocabularyScore
            val newListening = current.listeningScore
            val newOverall = (newSpeaking + newPronunciation + newFluency + newGrammar + newVocab + newListening) / 6

            // Dynamic CEFR Level calculation according to international CEFR standard
            val newCefrLevel = calculateCefrLevel(newOverall)

            // Daily practice streak logic: increment once per day, or maintain if already practiced today
            val newStreak = when (current.lastPracticeDate) {
                today -> current.streakDays
                yesterday -> current.streakDays + 1
                else -> if (current.lastPracticeDate.isBlank()) maxOf(current.streakDays, 1) else current.streakDays + 1
            }

            val newMinutes = current.speakingPracticeMinutes + practiceMinutesToAdd

            current.copy(
                speakingScore = newSpeaking,
                pronunciationScore = newPronunciation,
                fluencyScore = newFluency,
                grammarScore = newGrammar,
                vocabularyScore = newVocab,
                overallScore = newOverall,
                currentLevel = newCefrLevel,
                streakDays = newStreak,
                speakingPracticeMinutes = newMinutes,
                lastPracticeDate = today
            )
        }

        val updatedProfile = _studentProfile.value
        appPreferences?.saveStudentProfile(updatedProfile)

        // Sync with admin/teacher student roster so teachers & admins see the student's updated streak, scores, and CEFR level!
        val curId = _currentUser.value.id
        _adminStudents.update { list ->
            list.map {
                if (it.id == curId || it.email.equals(_currentUser.value.email, ignoreCase = true)) {
                    it.copy(
                        speakingScore = updatedProfile.speakingScore,
                        pronunciationScore = updatedProfile.pronunciationScore,
                        fluencyScore = updatedProfile.fluencyScore,
                        grammarScore = updatedProfile.grammarScore,
                        vocabularyScore = updatedProfile.vocabularyScore,
                        listeningScore = updatedProfile.listeningScore,
                        level = updatedProfile.currentLevel,
                        streakDays = updatedProfile.streakDays,
                        xpPoints = updatedProfile.xpPoints
                    )
                } else it
            }
        }
        appPreferences?.saveStudents(_adminStudents.value)
        refreshLeaderboard()
    }

    fun incrementDailyStreak(forceIncrementToday: Boolean = false) {
        val today = getTodayDateString()
        _studentProfile.update { current ->
            val updatedStreak = if (!forceIncrementToday && current.lastPracticeDate == today) {
                current.streakDays
            } else {
                current.streakDays + 1
            }
            current.copy(
                streakDays = updatedStreak,
                lastPracticeDate = today
            )
        }
        val updatedProf = _studentProfile.value
        appPreferences?.saveStudentProfile(updatedProf)
        val curId = _currentUser.value.id
        _adminStudents.update { list ->
            list.map {
                if (it.id == curId || it.email.equals(_currentUser.value.email, ignoreCase = true)) {
                    it.copy(streakDays = updatedProf.streakDays)
                } else it
            }
        }
        appPreferences?.saveStudents(_adminStudents.value)
        refreshLeaderboard()
    }

    // Gamification Updates: Add XP and Coins
    fun addRewards(xp: Int, coins: Int) {
        _studentProfile.update {
            val newXp = it.xpPoints + xp
            val newLeague = when {
                newXp >= 2500 -> "Diamond League"
                newXp >= 1800 -> "Platinum League"
                newXp >= 1200 -> "Gold League"
                newXp >= 700 -> "Silver League"
                else -> "Bronze League"
            }
            it.copy(
                xpPoints = newXp,
                coins = it.coins + coins,
                league = newLeague
            )
        }
        appPreferences?.saveStudentProfile(_studentProfile.value)
        val curId = _currentUser.value.id
        _adminStudents.update { list ->
            list.map {
                if (it.id == curId || it.email.equals(_currentUser.value.email, ignoreCase = true)) {
                    it.copy(xpPoints = _studentProfile.value.xpPoints)
                } else it
            }
        }
        appPreferences?.saveStudents(_adminStudents.value)
        refreshLeaderboard()
    }

    fun spendXpPoints(points: Int): Boolean {
        if (points <= 0) return true
        var deducted = false
        _studentProfile.update { current ->
            if (current.xpPoints < points) {
                current
            } else {
                deducted = true
                val newXp = current.xpPoints - points
                current.copy(xpPoints = newXp)
            }
        }
        if (!deducted) return false
        appPreferences?.saveStudentProfile(_studentProfile.value)
        val curId = _currentUser.value.id
        _adminStudents.update { list ->
            list.map {
                if (it.id == curId || it.email.equals(_currentUser.value.email, ignoreCase = true)) {
                    it.copy(xpPoints = _studentProfile.value.xpPoints)
                } else it
            }
        }
        appPreferences?.saveStudents(_adminStudents.value)
        refreshLeaderboard()
        return true
    }

    // Official CEFR Diagnostic assessment
    fun runCefrDiagnostic(
        speaking: Int,
        pronunciation: Int,
        fluency: Int,
        grammar: Int,
        vocab: Int,
        listening: Int = _studentProfile.value.listeningScore
    ): LearningLevel {
        val overall = (speaking + pronunciation + fluency + grammar + vocab + listening) / 6
        val newLevel = calculateCefrLevel(overall)
        _studentProfile.update { current ->
            current.copy(
                speakingScore = speaking,
                pronunciationScore = pronunciation,
                fluencyScore = fluency,
                grammarScore = grammar,
                vocabularyScore = vocab,
                listeningScore = listening,
                overallScore = overall,
                currentLevel = newLevel
            )
        }
        val updated = _studentProfile.value
        appPreferences?.saveStudentProfile(updated)
        val curId = _currentUser.value.id
        _adminStudents.update { list ->
            list.map {
                if (it.id == curId || it.email.equals(_currentUser.value.email, ignoreCase = true)) {
                    it.copy(
                        speakingScore = speaking,
                        pronunciationScore = pronunciation,
                        fluencyScore = fluency,
                        grammarScore = grammar,
                        vocabularyScore = vocab,
                        listeningScore = listening,
                        level = newLevel
                    )
                } else it
            }
        }
        appPreferences?.saveStudents(_adminStudents.value)
        refreshLeaderboard()
        return newLevel
    }

    // Complete a stage
    fun completeStage(stageId: String, stars: Int, xpEarned: Int, coinsEarned: Int) {
        _stages.update { list ->
            list.map { stage ->
                if (stage.id == stageId) {
                    stage.copy(
                        isCompleted = true,
                        stars = maxOf(stage.stars, stars)
                    )
                } else stage
            }
        }
        addRewards(xpEarned, coinsEarned)
        _studentProfile.update {
            it.copy(
                completedStagesCount = it.completedStagesCount + 1,
                streakDays = it.streakDays + 1
            )
        }
        appPreferences?.saveStudentProfile(_studentProfile.value)
        refreshAchievementBadges()
    }

    // Toggle Vocabulary Favorite
    fun toggleWordFavorite(wordId: String) {
        _vocabularyWords.update { words ->
            words.map {
                if (it.id == wordId) it.copy(isFavorite = !it.isFavorite) else it
            }
        }
        appPreferences?.saveVocabularyWords(_vocabularyWords.value)
    }

    // Teacher & Faculty vocabulary word addition with Assamese meaning
    fun addVocabularyWord(word: VocabularyWord) {
        _vocabularyWords.update { currentList ->
            val index = currentList.indexOfFirst { it.id == word.id || it.word.equals(word.word, ignoreCase = true) }
            if (index >= 0) {
                currentList.toMutableList().apply { set(index, word) }
            } else {
                listOf(word) + currentList
            }
        }
        appPreferences?.saveVocabularyWords(_vocabularyWords.value)
        registerWordInEngines(word)
    }

    /**
     * Batch-adds or updates vocabulary words in a single state update and single persistence write.
     * Returns the final list of saved words (preserving existing IDs when updating an existing word).
     */
    fun addVocabularyWords(words: List<VocabularyWord>): List<VocabularyWord> {
        if (words.isEmpty()) return emptyList()
        val resolvedBatch = mutableListOf<VocabularyWord>()
        _vocabularyWords.update { currentList ->
            val mutable = currentList.toMutableList()
            val newlyAdded = mutableListOf<VocabularyWord>()
            words.forEach { incoming ->
                val cleanKey = incoming.word.trim().lowercase()
                if (cleanKey.isBlank()) return@forEach
                val existingIdx = mutable.indexOfFirst {
                    it.id == incoming.id || it.word.trim().lowercase() == cleanKey
                }
                if (existingIdx >= 0) {
                    val existing = mutable[existingIdx]
                    val merged = incoming.copy(id = existing.id)
                    mutable[existingIdx] = merged
                    resolvedBatch.add(merged)
                } else {
                    val pendingIdx = newlyAdded.indexOfFirst {
                        it.id == incoming.id || it.word.trim().lowercase() == cleanKey
                    }
                    if (pendingIdx >= 0) {
                        val merged = incoming.copy(id = newlyAdded[pendingIdx].id)
                        newlyAdded[pendingIdx] = merged
                        val batchIdx = resolvedBatch.indexOfFirst { it.id == merged.id }
                        if (batchIdx >= 0) resolvedBatch[batchIdx] = merged else resolvedBatch.add(merged)
                    } else {
                        newlyAdded.add(incoming)
                        resolvedBatch.add(incoming)
                    }
                }
            }
            newlyAdded + mutable
        }
        appPreferences?.saveVocabularyWords(_vocabularyWords.value)
        resolvedBatch.forEach { registerWordInEngines(it) }
        return resolvedBatch
    }

    fun deleteVocabularyWord(wordId: String) {
        val wordToDelete = _vocabularyWords.value.find { it.id == wordId }
        _vocabularyWords.update { list -> list.filterNot { it.id == wordId } }
        appPreferences?.saveVocabularyWords(_vocabularyWords.value)
        wordToDelete?.let {
            com.example.service.PhoneticsAiEngine.removeCustomPhoneticWord(it.word)
            com.example.util.AssameseTranslator.removeCustomWord(it.word)
        }
    }

    fun registerWordInEngines(word: VocabularyWord) {
        val cleanWord = word.word.trim().replaceFirstChar { it.uppercase() }
        com.example.service.PhoneticsAiEngine.addCustomPhoneticWord(
            com.example.service.PhoneticSearchResult(
                word = cleanWord,
                ipa = word.phonetic.ifBlank { "/${word.word.lowercase()}/" },
                syllables = word.syllables.ifBlank { word.word },
                audioFocus = "Vocabulary Word",
                difficulty = "Medium",
                phoneticBreakdown = "${word.partOfSpeech.replaceFirstChar { it.uppercase() }} • Added by ${word.addedByTeacher.ifBlank { "Faculty Instructor" }}",
                coachingTip = word.coachingTip.ifBlank { "Practice clear articulation and use it in your daily English speaking practice." },
                exampleSentence = word.exampleSentence,
                meaning = word.meaning,
                assameseMeaning = word.assameseMeaning,
                assameseTransliteration = word.assameseTransliteration,
                soundTags = listOf(word.category, if (word.addedByTeacher.isNotBlank()) "Teacher Added" else "Core Lexicon")
            )
        )
        if (word.assameseMeaning.isNotBlank()) {
            com.example.util.AssameseTranslator.addCustomWord(cleanWord, word.assameseMeaning, word.assameseTransliteration)
        }
    }

    fun mergeRemoteVocabulary(remoteWords: List<VocabularyWord>) {
        if (remoteWords.isEmpty()) return
        val activeRemote = remoteWords.filterNot { isTombstoned(DeletedEntityKeys.vocabulary(it.id)) }
        if (activeRemote.isEmpty()) return
        _vocabularyWords.update { currentList ->
            val idMap = currentList.associateBy { it.id }.toMutableMap()
            val textMap = currentList.associateBy { it.word.lowercase().trim() }.toMutableMap()
            activeRemote.forEach { rw ->
                val existing = idMap[rw.id] ?: textMap[rw.word.lowercase().trim()]
                if (existing != null) {
                    idMap[existing.id] = rw
                } else {
                    idMap[rw.id] = rw
                }
            }
            idMap.values.toList()
        }
        appPreferences?.saveVocabularyWords(_vocabularyWords.value)
        _vocabularyWords.value.forEach { registerWordInEngines(it) }
    }

    // Teacher grades a submission
    fun gradeSubmission(submissionId: String, score: Int, feedback: String) {
        _submissions.update { list ->
            list.map {
                if (it.id == submissionId) {
                    it.copy(
                        score = score,
                        teacherFeedback = feedback,
                        status = "GRADED"
                    )
                } else it
            }
        }
    }

    fun addStudentSubmission(submission: StudentSubmission) {
        _submissions.update { list -> listOf(submission) + list }
    }

    // --- STUDENT MANAGEMENT METHODS ---
    fun addStudent(name: String, email: String, batch: String, level: LearningLevel = LearningLevel.BEGINNER, notes: String = ""): StudentManagementInfo {
        val newId = "std_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isNotBlank()) {
            clearDeletedTombstones(listOf(DeletedEntityKeys.studentEmail(cleanEmail)))
        }
        val newStudent = StudentManagementInfo(
            id = newId,
            name = name.trim(),
            email = cleanEmail,
            avatarEmoji = listOf("🎓", "🌟", "🚀", "💡", "🌿", "🦋").random(),
            batch = batch,
            level = level,
            isActive = true,
            speakingScore = 75,
            pronunciationScore = 78,
            fluencyScore = 72,
            grammarScore = 80,
            vocabularyScore = 76,
            listeningScore = 82,
            streakDays = 1,
            xpPoints = 100,
            joinedDate = "Nov 2026",
            teacherNotes = notes.ifBlank { "Newly enrolled student. Initial speaking diagnostic scheduled." }
        )
        _adminStudents.update { it + newStudent }
        appPreferences?.saveStudents(_adminStudents.value)
        refreshLeaderboard()
        return newStudent
    }

    fun updateStudent(updated: StudentManagementInfo) {
        updateStudentAndResetIfClassChanged(updated)
    }

    fun updateStudentAndResetIfClassChanged(updated: StudentManagementInfo): StudentClassChangeResult {
        val currentList = _adminStudents.value
        val existingIdx = currentList.indexOfFirst { it.id == updated.id }
        val existing = if (existingIdx >= 0) currentList[existingIdx] else null
        val cleanBatch = updated.batch.trim().ifBlank { AcademicClasses.DEFAULT_CLASS }
        val classChanged = existing != null && !existing.batch.trim().equals(cleanBatch, ignoreCase = true)

        if (classChanged && existing != null) {
            val resetStudent = existing.copy(
                name = updated.name.trim().ifBlank { existing.name },
                email = updated.email.trim().ifBlank { existing.email },
                batch = cleanBatch,
                level = LearningLevel.BEGINNER,
                isActive = updated.isActive,
                speakingScore = 0,
                pronunciationScore = 0,
                fluencyScore = 0,
                grammarScore = 0,
                vocabularyScore = 0,
                listeningScore = 0,
                streakDays = 0,
                xpPoints = 0,
                teacherNotes = updated.teacherNotes
            )
            _adminStudents.update { list ->
                list.map { if (it.id == resetStudent.id) resetStudent else it }
            }
            appPreferences?.saveStudents(_adminStudents.value)
            val (clearedIds, appliedToActive) = performStudentClassChangeReset(existing, resetStudent)
            return StudentClassChangeResult(
                classChanged = true,
                updatedStudent = resetStudent,
                clearedSubmissionIds = clearedIds,
                appliedToActivePanel = appliedToActive
            )
        } else {
            val normalizedUpdated = updated.copy(batch = cleanBatch)
            _adminStudents.update { list ->
                list.map { if (it.id == normalizedUpdated.id) normalizedUpdated else it }
            }
            appPreferences?.saveStudents(_adminStudents.value)
            if (_currentUser.value.id == normalizedUpdated.id ||
                (_currentUser.value.email.isNotBlank() && _currentUser.value.email.equals(normalizedUpdated.email, ignoreCase = true))
            ) {
                val nextUser = _currentUser.value.copy(
                    name = normalizedUpdated.name,
                    email = normalizedUpdated.email,
                    batch = normalizedUpdated.batch,
                    isActive = normalizedUpdated.isActive
                )
                _currentUser.value = nextUser
                if (appPreferences?.getSavedUser()?.id == normalizedUpdated.id) {
                    appPreferences.saveSession(nextUser)
                }
            }
            if (_studentProfile.value.userId == normalizedUpdated.id) {
                _studentProfile.update {
                    it.copy(
                        currentLevel = normalizedUpdated.level,
                        streakDays = normalizedUpdated.streakDays,
                        speakingScore = normalizedUpdated.speakingScore,
                        pronunciationScore = normalizedUpdated.pronunciationScore,
                        fluencyScore = normalizedUpdated.fluencyScore,
                        grammarScore = normalizedUpdated.grammarScore,
                        vocabularyScore = normalizedUpdated.vocabularyScore,
                        listeningScore = normalizedUpdated.listeningScore,
                        overallScore = (normalizedUpdated.speakingScore + normalizedUpdated.pronunciationScore + normalizedUpdated.fluencyScore + normalizedUpdated.grammarScore + normalizedUpdated.vocabularyScore + normalizedUpdated.listeningScore) / 6
                    )
                }
                appPreferences?.saveStudentProfile(_studentProfile.value)
            }
            refreshLeaderboard()
            return StudentClassChangeResult(
                classChanged = false,
                updatedStudent = normalizedUpdated
            )
        }
    }

    private fun performStudentClassChangeReset(
        oldStudent: StudentManagementInfo,
        resetStudent: StudentManagementInfo
    ): Pair<List<String>, Boolean> {
        val prevClassClean = oldStudent.batch.trim()
        val newClassClean = resetStudent.batch.trim()
        val currentUserMatches = _currentUser.value.id == resetStudent.id ||
            (_currentUser.value.email.isNotBlank() && _currentUser.value.email.equals(resetStudent.email, ignoreCase = true))
        val isActivePanelStudent = currentUserMatches ||
            _studentProfile.value.userId == resetStudent.id ||
            _adventureProgress.value.studentId == resetStudent.id

        // Snapshot previous class progress BEFORE resetting profile and exam submissions
        val matchingExistingSubs = _examSubmissions.value.filter { sub ->
            sub.studentId == resetStudent.id ||
                sub.studentName.equals(resetStudent.name, ignoreCase = true) ||
                sub.studentName.equals(oldStudent.name, ignoreCase = true) ||
                (resetStudent.id == "std_001" && sub.studentId == "stu_alex_1")
        }
        val shouldCreateRecap = prevClassClean.isNotBlank() &&
            newClassClean.isNotBlank() &&
            !prevClassClean.equals(newClassClean, ignoreCase = true) &&
            !prevClassClean.equals("All Classes", ignoreCase = true) &&
            !newClassClean.equals("All Classes", ignoreCase = true)
        if (shouldCreateRecap) {
            val activeProfile = if (_studentProfile.value.userId == resetStudent.id || currentUserMatches) {
                _studentProfile.value
            } else null
            val avgExamPct = if (matchingExistingSubs.isNotEmpty()) {
                matchingExistingSubs.map { it.percentage }.average().toInt().coerceIn(0, 100)
            } else 0
            val vocabCount = if (isActivePanelStudent) _vocabularyWords.value.count { it.isMastered } else 0
            val recap = ClassTransitionRecap(
                studentId = resetStudent.id,
                studentName = resetStudent.name.ifBlank { oldStudent.name },
                previousClass = prevClassClean,
                newClass = newClassClean,
                xpPoints = maxOf(oldStudent.xpPoints, activeProfile?.xpPoints ?: 0),
                coins = activeProfile?.coins ?: (oldStudent.xpPoints / 4),
                streakDays = maxOf(oldStudent.streakDays, activeProfile?.streakDays ?: 0),
                speakingScore = maxOf(oldStudent.speakingScore, activeProfile?.speakingScore ?: 0),
                pronunciationScore = maxOf(oldStudent.pronunciationScore, activeProfile?.pronunciationScore ?: 0),
                fluencyScore = maxOf(oldStudent.fluencyScore, activeProfile?.fluencyScore ?: 0),
                grammarScore = maxOf(oldStudent.grammarScore, activeProfile?.grammarScore ?: 0),
                vocabularyScore = maxOf(oldStudent.vocabularyScore, activeProfile?.vocabularyScore ?: 0),
                examsCompleted = matchingExistingSubs.size,
                averageExamPercent = avgExamPct,
                vocabMastered = vocabCount,
                timestampMillis = System.currentTimeMillis()
            )
            appPreferences?.savePendingClassRecap(recap)
            if (isActivePanelStudent && _currentUser.value.role == Role.STUDENT) {
                _pendingClassRecap.value = recap
                _lastClassRecap.value = recap
            }
        }

        val cleanProfile = createCleanStudentProfile(resetStudent.id, LearningLevel.BEGINNER)
        appPreferences?.saveStudentProfile(cleanProfile)

        appPreferences?.clearNovaSessionsForStudent(resetStudent.id, resetStudent.email)
        if (!oldStudent.email.equals(resetStudent.email, ignoreCase = true) && oldStudent.email.isNotBlank()) {
            appPreferences?.clearNovaSessionsForStudent(oldStudent.id, oldStudent.email)
        }
        appPreferences?.clearDailyStreakBonusClaimed(resetStudent.id, resetStudent.email)

        // Remove this student's exam submissions & certificates
        val matchingSubmissionIds = mutableListOf<String>()
        val remainingSubmissions = _examSubmissions.value.filterNot { sub ->
            val matches = sub.studentId == resetStudent.id ||
                sub.studentName.equals(resetStudent.name, ignoreCase = true) ||
                sub.studentName.equals(oldStudent.name, ignoreCase = true) ||
                (resetStudent.id == "std_001" && sub.studentId == "stu_alex_1")
            if (matches) matchingSubmissionIds.add(sub.id)
            matches
        }
        if (matchingSubmissionIds.isNotEmpty() || _examSubmissions.value.size != remainingSubmissions.size) {
            _examSubmissions.value = remainingSubmissions
            appPreferences?.saveExamSubmissions(remainingSubmissions)
            val suppressedDefaults = matchingSubmissionIds.filter { removedId ->
                defaultSubmissions.any { it.id == removedId }
            }.toSet()
            appPreferences?.addSuppressedDefaultSubmissionIds(suppressedDefaults)
        }

        // Remove this student's assignment submissions
        _submissions.update { list ->
            list.filterNot { sub ->
                sub.studentName.equals(resetStudent.name, ignoreCase = true) ||
                    sub.studentName.equals(oldStudent.name, ignoreCase = true)
            }
        }

        // Sync saved session if it belongs to the changed student
        val savedUser = appPreferences?.getSavedUser()
        if (savedUser != null && (savedUser.id == resetStudent.id ||
                (savedUser.email.isNotBlank() && savedUser.email.equals(resetStudent.email, ignoreCase = true)))
        ) {
            appPreferences.saveSession(
                savedUser.copy(
                    name = resetStudent.name,
                    email = resetStudent.email,
                    batch = resetStudent.batch,
                    isActive = resetStudent.isActive
                )
            )
        }

        if (currentUserMatches) {
            _currentUser.value = _currentUser.value.copy(
                name = resetStudent.name,
                email = resetStudent.email,
                batch = resetStudent.batch,
                isActive = resetStudent.isActive
            )
        }

        if (isActivePanelStudent) {
            resetActiveStudentPanelState(resetStudent.id, cleanProfile)
        } else {
            appPreferences?.markStudentPendingPanelReset(resetStudent.id, resetStudent.email)
        }

        refreshLeaderboard()
        return matchingSubmissionIds to isActivePanelStudent
    }

    fun applyPendingStudentPanelResetIfNeeded(studentId: String, email: String = ""): Boolean {
        val consumed = appPreferences?.consumeStudentPendingPanelReset(studentId, email) ?: false
        if (!consumed) return false
        val studentInfo = _adminStudents.value.find {
            it.id == studentId || (email.isNotBlank() && it.email.equals(email, ignoreCase = true))
        }
        val cleanProfile = createCleanStudentProfile(studentId, studentInfo?.level ?: LearningLevel.BEGINNER)
        resetActiveStudentPanelState(studentId, cleanProfile)
        refreshLeaderboard()
        return true
    }

    fun resetActiveStudentPanelState(
        studentId: String,
        cleanProfile: StudentProfile = createCleanStudentProfile(studentId)
    ) {
        _studentProfile.value = cleanProfile
        appPreferences?.saveStudentProfile(cleanProfile)

        // Reset Learning Worlds & Stages progress while preserving world/stage curriculum definitions
        _worlds.value = _worlds.value.map { w ->
            w.copy(completedStages = 0, isUnlocked = (w.id == 1))
        }
        _stages.value = _stages.value.map { s ->
            s.copy(stars = 0, isCompleted = false, isUnlocked = (s.worldId == 1 && s.stageNumber == 1))
        }

        // Reset Adventure Worlds unlock/completion/stars while keeping Teacher/Admin custom worlds, levels & missions
        val resetWorlds = _adventureWorlds.value.mapIndexed { wIdx, w ->
            val worldUnlocked = w.requiredTotalStars == 0 || wIdx == 0 || w.id == "world_vocab"
            val resetLevels = w.levels.mapIndexed { lIdx, lvl ->
                lvl.copy(
                    isUnlocked = worldUnlocked && lIdx == 0,
                    isCompleted = false,
                    starsEarned = 0
                )
            }
            w.copy(
                isUnlocked = worldUnlocked,
                levels = resetLevels
            )
        }
        _adventureWorlds.value = resetWorlds
        val unlockedWorldIds = resetWorlds.filter { it.isUnlocked }.map { it.id }.toSet().ifEmpty { setOf("world_vocab") }

        _adventureProgress.value = AdventureProgress(
            studentId = studentId,
            completedLevelIds = emptySet(),
            completedMissionIds = emptySet(),
            unlockedWorldIds = unlockedWorldIds,
            levelStars = emptyMap(),
            totalStars = 0,
            totalCoins = 0,
            totalXp = 0,
            badges = emptyList(),
            claimedChestWorldIds = emptySet()
        )
        saveAdventureStateToPreferences()

        _adventureBadges.value = AdventureDataDefaults.createDefaultBadges()
        _adventureLeaderboard.update { list ->
            list.map { entry ->
                if (entry.isCurrentUser || entry.studentId == studentId) {
                    entry.copy(
                        totalStars = 0,
                        coins = 0,
                        xp = 0,
                        currentWorld = "Vocabulary Island"
                    )
                } else entry
            }.sortedByDescending { it.totalStars }
                .mapIndexed { idx, entry -> entry.copy(rank = idx + 1) }
        }

        // Reset game challenge progression & word notebook mastery/favorites
        _vocabularyChallengeProgress.value = VocabularyChallengeProgress()
        appPreferences?.saveVocabularyChallengeProgress(_vocabularyChallengeProgress.value)

        _fastVocabularyProgress.value = FastVocabularyProgress()
        appPreferences?.saveFastVocabularyProgress(_fastVocabularyProgress.value)

        _vocabularyWords.value = _vocabularyWords.value.map { word ->
            word.copy(isFavorite = false, isMastered = false)
        }
        appPreferences?.saveVocabularyWords(_vocabularyWords.value)
    }

    fun deleteStudent(studentId: String) {
        val target = _adminStudents.value.firstOrNull { it.id == studentId }
        val keys = buildList {
            add(DeletedEntityKeys.student(studentId))
            target?.email?.takeIf { it.isNotBlank() }?.let { add(DeletedEntityKeys.studentEmail(it)) }
        }
        recordDeletedTombstones(keys)
        _adminStudents.update { list ->
            list.filterNot { it.id == studentId }
        }
        appPreferences?.saveStudents(_adminStudents.value)
        refreshLeaderboard()
    }

    fun toggleStudentActive(studentId: String) {
        _adminStudents.update { list ->
            list.map {
                if (it.id == studentId) it.copy(isActive = !it.isActive) else it
            }
        }
        appPreferences?.saveStudents(_adminStudents.value)
        refreshLeaderboard()
    }

    fun bulkImportStudents(count: Int) {
        val sampleNames = listOf("Liam O'Connor", "Zoe Kravitz", "Carlos Mendez", "Fatima Zahra", "Min-jun Park", "Aisha Diallo")
        val classes = AcademicClasses.ALL_CLASSES
        val levels = listOf(LearningLevel.BEGINNER, LearningLevel.ELEMENTARY, LearningLevel.PRE_INTERMEDIATE)
        val newStudents = sampleNames.take(count).mapIndexed { i, name ->
            val id = "std_${System.currentTimeMillis() % 1000 + i}"
            StudentManagementInfo(
                id = id,
                name = name,
                email = "${name.lowercase().replace(" ", ".")}@linguaquest.edu",
                avatarEmoji = listOf("🦄", "🦁", "🦊", "🐬", "🌸").random(),
                batch = classes[i % classes.size],
                level = levels[i % levels.size],
                isActive = true,
                speakingScore = (70..90).random(),
                pronunciationScore = (72..92).random(),
                fluencyScore = (68..88).random(),
                grammarScore = (75..95).random(),
                vocabularyScore = (70..90).random(),
                listeningScore = (75..95).random(),
                streakDays = (1..10).random(),
                xpPoints = (500..2000).random(),
                joinedDate = "Nov 2026",
                teacherNotes = "Enrolled via batch CSV import. Standard diagnostic profile created."
            )
        }
        _adminStudents.update { it + newStudents }
        appPreferences?.saveStudents(_adminStudents.value)
    }

    // --- ACADEMIC CLASS MANAGEMENT METHODS ---
    fun addClass(className: String): Boolean {
        val clean = className.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank() || clean.equals("All Classes", ignoreCase = true)) return false
        if (_academicClasses.value.any { it.equals(clean, ignoreCase = true) }) return false
        clearDeletedTombstones(listOf(DeletedEntityKeys.academicClass(clean)))
        _academicClasses.update { AcademicClasses.sortClasses(it + clean) }
        appPreferences?.saveClasses(_academicClasses.value)
        return true
    }

    fun deleteClass(className: String): Boolean {
        val clean = className.trim()
        if (_academicClasses.value.none { it.equals(clean, ignoreCase = true) }) return false
        _academicClasses.update { list ->
            AcademicClasses.sortClasses(list.filterNot { it.equals(clean, ignoreCase = true) })
        }
        appPreferences?.saveClasses(_academicClasses.value)
        return true
    }

    // --- GAME ADDITION & MANAGEMENT METHODS ---
    fun addWordMatchChallenge(
        word: String,
        definition: String,
        category: String = "General",
        createdBy: String,
        activityType: String = VocabularyActivityType.MEANING_MATCHING.name,
        pictureEmoji: String = "✨",
        synonym: String = "",
        antonym: String = "",
        distractors: List<String> = emptyList(),
        scrambleHint: String = ""
    ): WordMatchChallenge {
        val id = "wm_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(4)}"
        val item = WordMatchChallenge(
            id = id,
            word = word.trim(),
            definition = definition.trim(),
            category = category.trim().ifBlank { "General" },
            createdBy = createdBy,
            activityType = VocabularyActivityType.fromName(activityType).name,
            pictureEmoji = pictureEmoji.trim().ifBlank { "✨" },
            synonym = synonym.trim(),
            antonym = antonym.trim(),
            distractors = distractors.map { it.trim() }.filter { it.isNotEmpty() },
            scrambleHint = scrambleHint.trim()
        )
        _wordMatchChallenges.update { it + item }
        appPreferences?.saveWordMatchChallenges(_wordMatchChallenges.value)
        return item
    }

    fun deleteWordMatchChallenge(id: String) {
        _wordMatchChallenges.update { it.filterNot { item -> item.id == id } }
        appPreferences?.saveWordMatchChallenges(_wordMatchChallenges.value)
    }

    fun updateWordMatchChallenge(updated: WordMatchChallenge) {
        val normalized = updated.copy(
            word = updated.word.trim(),
            definition = updated.definition.trim(),
            category = updated.category.trim().ifBlank { "General" },
            activityType = VocabularyActivityType.fromName(updated.activityType).name,
            pictureEmoji = updated.pictureEmoji.trim().ifBlank { "✨" },
            synonym = updated.synonym.trim(),
            antonym = updated.antonym.trim(),
            distractors = updated.distractors.map { it.trim() }.filter { it.isNotEmpty() },
            scrambleHint = updated.scrambleHint.trim()
        )
        _wordMatchChallenges.update { list ->
            list.map { if (it.id == normalized.id) normalized else it }
        }
        appPreferences?.saveWordMatchChallenges(_wordMatchChallenges.value)
    }

    fun updateVocabularyModeConfig(updated: VocabularyModeConfig) {
        val normalized = updated.copy(
            title = updated.title.trim().ifBlank { updated.activityType.title },
            subtitle = updated.subtitle.trim().ifBlank { updated.activityType.subtitle },
            xpReward = updated.xpReward.coerceIn(10, 500),
            questionsPerRound = updated.questionsPerRound.coerceIn(1, 30)
        )
        _vocabularyModeConfigs.update { list ->
            list.map { if (it.activityType == normalized.activityType) normalized else it }
        }
        appPreferences?.saveVocabularyModeConfigs(_vocabularyModeConfigs.value)
    }

    fun recordVocabularyChallengeResult(
        activityType: VocabularyActivityType,
        correctCount: Int,
        totalCount: Int,
        xpAwarded: Int
    ) {
        val accuracy = if (totalCount > 0) ((correctCount * 100f) / totalCount).toInt().coerceIn(0, 100) else 0
        _vocabularyChallengeProgress.update { current ->
            current.copy(
                completedModes = current.completedModes + activityType.name,
                totalRoundsPlayed = current.totalRoundsPlayed + 1,
                totalXpEarned = current.totalXpEarned + xpAwarded.coerceAtLeast(0),
                bestAccuracyPercent = maxOf(current.bestAccuracyPercent, accuracy)
            )
        }
        appPreferences?.saveVocabularyChallengeProgress(_vocabularyChallengeProgress.value)
    }

    fun addWordMatchChallengesBatch(
        rows: List<com.example.util.ParsedGameImportRow.WordMatchRow>,
        createdBy: String
    ): List<WordMatchChallenge> {
        if (rows.isEmpty()) return emptyList()
        val timestamp = System.currentTimeMillis()
        val batchNonce = java.util.UUID.randomUUID().toString().take(6)
        val newItems = rows.mapIndexedNotNull { index, row ->
            val word = row.word.trim()
            if (word.isBlank()) return@mapIndexedNotNull null
            WordMatchChallenge(
                id = "wm_${timestamp}_${batchNonce}_$index",
                word = word,
                definition = row.definition.trim(),
                category = row.category.trim().ifBlank { "General" },
                createdBy = createdBy,
                activityType = VocabularyActivityType.fromName(row.activityType.name).name,
                pictureEmoji = row.pictureEmoji.trim().ifBlank { "✨" },
                synonym = row.synonym.trim(),
                antonym = row.antonym.trim(),
                distractors = row.distractors.map { it.trim() }.filter { it.isNotEmpty() },
                scrambleHint = row.scrambleHint.trim()
            )
        }
        if (newItems.isNotEmpty()) {
            _wordMatchChallenges.update { it + newItems }
            appPreferences?.saveWordMatchChallenges(_wordMatchChallenges.value)
        }
        return newItems
    }

    fun addMissingLettersChallenge(
        fullWord: String,
        hint: String,
        category: String = "General",
        createdBy: String,
        xpReward: Int = 40,
        coinReward: Int = 15
    ): MissingLettersChallenge {
        val id = "ml_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
        val cleaned = fullWord.trim().uppercase()
        // Automatically choose 2-3 vowel or interior indices to mask if length permits
        val indices = if (cleaned.length >= 6) {
            listOf(1, cleaned.length / 2, cleaned.length - 2)
        } else if (cleaned.length >= 4) {
            listOf(1, cleaned.length - 2)
        } else {
            listOf(1)
        }
        val targetCat = category.trim().ifBlank { "General" }
        addMissingLettersCategory(targetCat)
        val item = MissingLettersChallenge(
            id = id,
            fullWord = cleaned,
            hint = hint.trim(),
            missingIndices = indices,
            category = targetCat,
            createdBy = createdBy,
            xpReward = xpReward.coerceIn(0, 50000),
            coinReward = coinReward.coerceIn(0, 50000)
        )
        _missingLettersChallenges.update { it + item }
        appPreferences?.saveMissingLettersChallenges(_missingLettersChallenges.value)
        return item
    }

    fun bulkImportMissingLettersReturningItems(
        rows: List<Triple<String, String, String>>,
        createdBy: String
    ): List<MissingLettersChallenge> {
        if (rows.isEmpty()) return emptyList()
        val timestamp = System.currentTimeMillis()
        val batchNonce = java.util.UUID.randomUUID().toString().take(6)
        val newChallenges = mutableListOf<MissingLettersChallenge>()
        val categoriesToAdd = linkedSetOf<String>()

        rows.forEachIndexed { index, (word, hint, cat) ->
            val cleaned = word.trim().uppercase()
            if (cleaned.isNotBlank()) {
                val indices = if (cleaned.length >= 6) {
                    listOf(1, cleaned.length / 2, cleaned.length - 2)
                } else if (cleaned.length >= 4) {
                    listOf(1, cleaned.length - 2)
                } else {
                    listOf(1)
                }
                val targetCat = cat.trim().ifBlank { "General" }
                categoriesToAdd.add(targetCat)
                val finalHint = hint.trim().ifBlank { "English Vocabulary Word" }
                val id = "ml_${timestamp}_${batchNonce}_$index"
                newChallenges.add(MissingLettersChallenge(id, cleaned, finalHint, indices, targetCat, createdBy))
            }
        }

        categoriesToAdd.forEach { addMissingLettersCategory(it) }
        if (newChallenges.isNotEmpty()) {
            _missingLettersChallenges.update { it + newChallenges }
            appPreferences?.saveMissingLettersChallenges(_missingLettersChallenges.value)
        }
        return newChallenges
    }

    fun bulkImportMissingLetters(
        rows: List<Triple<String, String, String>>,
        createdBy: String
    ): Int {
        return bulkImportMissingLettersReturningItems(rows, createdBy).size
    }

    fun deleteMissingLettersChallenge(id: String) {
        _missingLettersChallenges.update { it.filterNot { item -> item.id == id } }
        appPreferences?.saveMissingLettersChallenges(_missingLettersChallenges.value)
    }

    fun updateMissingLettersChallenge(updated: MissingLettersChallenge) {
        val sanitized = updated.copy(
            xpReward = updated.xpReward.coerceIn(0, 50000),
            coinReward = updated.coinReward.coerceIn(0, 50000)
        )
        _missingLettersChallenges.update { list ->
            list.map { if (it.id == sanitized.id) sanitized else it }
        }
        appPreferences?.saveMissingLettersChallenges(_missingLettersChallenges.value)
    }

    fun updateAllMissingLettersRewards(xpReward: Int, coinReward: Int): List<MissingLettersChallenge> {
        val safeXp = xpReward.coerceIn(0, 50000)
        val safeCoins = coinReward.coerceIn(0, 50000)
        val updatedList = _missingLettersChallenges.value.map {
            it.copy(xpReward = safeXp, coinReward = safeCoins)
        }
        _missingLettersChallenges.value = updatedList
        appPreferences?.saveMissingLettersChallenges(updatedList)
        return updatedList
    }

    fun addSentenceBuilderPack(
        title: String,
        description: String,
        difficulty: String = "Easy",
        xpReward: Int = 40,
        createdBy: String
    ): SentenceBuilderPack {
        val id = "sb_pack_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
        val pack = SentenceBuilderPack(
            id = id,
            title = title.trim().ifBlank { "Custom Challenge" },
            description = description.trim().ifBlank { "Arrange words into grammatical sentences." },
            difficulty = difficulty.trim().ifBlank { "Easy" },
            xpReward = xpReward.coerceIn(10, 500),
            createdBy = createdBy
        )
        _sentenceBuilderPacks.update { it + pack }
        appPreferences?.saveSentenceBuilderPacks(_sentenceBuilderPacks.value)
        return pack
    }

    fun updateSentenceBuilderPack(updated: SentenceBuilderPack) {
        _sentenceBuilderPacks.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
        appPreferences?.saveSentenceBuilderPacks(_sentenceBuilderPacks.value)
    }

    fun deleteSentenceBuilderPack(packId: String): List<String> {
        val removedSentenceIds = _sentenceBuilderChallenges.value
            .filter { it.packId == packId }
            .map { it.id }
        _sentenceBuilderPacks.update { it.filterNot { pack -> pack.id == packId } }
        appPreferences?.saveSentenceBuilderPacks(_sentenceBuilderPacks.value)

        if (removedSentenceIds.isNotEmpty()) {
            _sentenceBuilderChallenges.update { it.filterNot { item -> item.packId == packId } }
            appPreferences?.saveSentenceBuilderChallenges(_sentenceBuilderChallenges.value)
        }
        return removedSentenceIds
    }

    fun addSentenceBuilderChallenge(
        targetSentence: String,
        hint: String = "Assemble syntax",
        assameseTranslation: String = "",
        createdBy: String,
        packId: String = "sb_pack_easy"
    ): SentenceBuilderChallenge {
        val id = "sb_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
        val resolvedPackId = packId.ifBlank { "sb_pack_easy" }
        val item = SentenceBuilderChallenge(
            id = id,
            targetSentence = targetSentence.trim(),
            hint = hint.trim(),
            assameseTranslation = assameseTranslation.trim(),
            createdBy = createdBy,
            packId = resolvedPackId
        )
        _sentenceBuilderChallenges.update { it + item }
        appPreferences?.saveSentenceBuilderChallenges(_sentenceBuilderChallenges.value)
        return item
    }

    fun bulkImportSentenceBuildersReturningItems(
        rows: List<Triple<String, String, String>>,
        createdBy: String,
        packId: String = "sb_pack_easy"
    ): List<SentenceBuilderChallenge> {
        if (rows.isEmpty()) return emptyList()
        val timestamp = System.currentTimeMillis()
        val batchNonce = java.util.UUID.randomUUID().toString().take(6)
        val resolvedPackId = packId.ifBlank { "sb_pack_easy" }
        val newChallenges = mutableListOf<SentenceBuilderChallenge>()

        rows.forEachIndexed { index, (sentence, hint, assamese) ->
            val cleaned = sentence.trim()
            if (cleaned.isNotBlank()) {
                val finalHint = hint.trim().ifBlank { "Assemble syntax" }
                val finalAssamese = assamese.trim()
                val id = "sb_${timestamp}_${batchNonce}_$index"
                newChallenges.add(
                    SentenceBuilderChallenge(
                        id = id,
                        targetSentence = cleaned,
                        hint = finalHint,
                        assameseTranslation = finalAssamese,
                        createdBy = createdBy,
                        packId = resolvedPackId
                    )
                )
            }
        }

        if (newChallenges.isNotEmpty()) {
            _sentenceBuilderChallenges.update { it + newChallenges }
            appPreferences?.saveSentenceBuilderChallenges(_sentenceBuilderChallenges.value)
        }
        return newChallenges
    }

    fun bulkImportSentenceBuilders(
        rows: List<Triple<String, String, String>>,
        createdBy: String,
        packId: String = "sb_pack_easy"
    ): Int {
        return bulkImportSentenceBuildersReturningItems(rows, createdBy, packId).size
    }

    fun deleteSentenceBuilderChallenge(id: String) {
        _sentenceBuilderChallenges.update { it.filterNot { item -> item.id == id } }
        appPreferences?.saveSentenceBuilderChallenges(_sentenceBuilderChallenges.value)
    }

    fun updateSentenceBuilderChallenge(updated: SentenceBuilderChallenge) {
        _sentenceBuilderChallenges.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
        appPreferences?.saveSentenceBuilderChallenges(_sentenceBuilderChallenges.value)
    }

    fun addListenChooseChallenge(
        audioScript: String,
        question: String,
        options: List<String>,
        correctIndex: Int,
        createdBy: String,
        xpReward: Int = 40,
        coinReward: Int = 15
    ): ListenChooseChallenge {
        val id = "lc_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
        val item = ListenChooseChallenge(
            id = id,
            audioScript = audioScript.trim(),
            question = question.trim(),
            options = options.map { it.trim() },
            correctIndex = correctIndex,
            createdBy = createdBy,
            xpReward = xpReward.coerceIn(0, 50000),
            coinReward = coinReward.coerceIn(0, 50000)
        )
        _listenChooseChallenges.update { it + item }
        appPreferences?.saveListenChooseChallenges(_listenChooseChallenges.value)
        return item
    }

    fun addListenChooseChallengesBatch(
        rows: List<com.example.util.ParsedGameImportRow.ListenChooseRow>,
        createdBy: String
    ): List<ListenChooseChallenge> {
        if (rows.isEmpty()) return emptyList()
        val timestamp = System.currentTimeMillis()
        val batchNonce = java.util.UUID.randomUUID().toString().take(6)
        val newItems = rows.mapIndexedNotNull { index, row ->
            val script = row.audioScript.trim()
            val q = row.question.trim()
            val opts = row.options.map { it.trim() }.filter { it.isNotEmpty() }
            if (script.isBlank() || q.isBlank() || opts.isEmpty()) return@mapIndexedNotNull null
            ListenChooseChallenge(
                id = "lc_${timestamp}_${batchNonce}_$index",
                audioScript = script,
                question = q,
                options = opts,
                correctIndex = row.correctIndex.coerceIn(0, opts.lastIndex),
                createdBy = createdBy
            )
        }
        if (newItems.isNotEmpty()) {
            _listenChooseChallenges.update { it + newItems }
            appPreferences?.saveListenChooseChallenges(_listenChooseChallenges.value)
        }
        return newItems
    }

    fun deleteListenChooseChallenge(id: String) {
        _listenChooseChallenges.update { it.filterNot { item -> item.id == id } }
        appPreferences?.saveListenChooseChallenges(_listenChooseChallenges.value)
    }

    fun updateListenChooseChallenge(updated: ListenChooseChallenge) {
        val sanitized = updated.copy(
            xpReward = updated.xpReward.coerceIn(0, 50000),
            coinReward = updated.coinReward.coerceIn(0, 50000)
        )
        _listenChooseChallenges.update { list ->
            list.map { if (it.id == sanitized.id) sanitized else it }
        }
        appPreferences?.saveListenChooseChallenges(_listenChooseChallenges.value)
    }

    fun updateAllListenChooseRewards(xpReward: Int, coinReward: Int): List<ListenChooseChallenge> {
        val safeXp = xpReward.coerceIn(0, 50000)
        val safeCoins = coinReward.coerceIn(0, 50000)
        val updatedList = _listenChooseChallenges.value.map {
            it.copy(xpReward = safeXp, coinReward = safeCoins)
        }
        _listenChooseChallenges.value = updatedList
        appPreferences?.saveListenChooseChallenges(updatedList)
        return updatedList
    }

    fun addPronunciationBattleChallenge(
        sentence: String,
        phonemeFocus: String,
        difficulty: String = "Medium",
        passingScore: Int = 80,
        createdBy: String,
        xpReward: Int = 60,
        coinReward: Int = 20
    ): PronunciationBattleChallenge {
        val id = "pb_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
        val item = PronunciationBattleChallenge(
            id = id,
            challengeSentence = sentence.trim(),
            targetPhonemeFocus = phonemeFocus.trim(),
            difficulty = difficulty,
            passingScore = passingScore,
            createdBy = createdBy,
            xpReward = xpReward.coerceIn(0, 50000),
            coinReward = coinReward.coerceIn(0, 50000)
        )
        _pronunciationBattleChallenges.update { it + item }
        appPreferences?.savePronunciationBattleChallenges(_pronunciationBattleChallenges.value)
        return item
    }

    fun addPronunciationBattleChallengesBatch(
        rows: List<com.example.util.ParsedGameImportRow.PronunciationBattleRow>,
        createdBy: String
    ): List<PronunciationBattleChallenge> {
        if (rows.isEmpty()) return emptyList()
        val timestamp = System.currentTimeMillis()
        val batchNonce = java.util.UUID.randomUUID().toString().take(6)
        val newItems = rows.mapIndexedNotNull { index, row ->
            val sentence = row.sentence.trim()
            if (sentence.isBlank()) return@mapIndexedNotNull null
            PronunciationBattleChallenge(
                id = "pb_${timestamp}_${batchNonce}_$index",
                challengeSentence = sentence,
                targetPhonemeFocus = row.phonemeFocus.trim(),
                difficulty = row.difficulty.trim().ifBlank { "Medium" },
                passingScore = row.passingScore.coerceIn(40, 100),
                createdBy = createdBy
            )
        }
        if (newItems.isNotEmpty()) {
            _pronunciationBattleChallenges.update { it + newItems }
            appPreferences?.savePronunciationBattleChallenges(_pronunciationBattleChallenges.value)
        }
        return newItems
    }

    fun deletePronunciationBattleChallenge(id: String) {
        _pronunciationBattleChallenges.update { it.filterNot { item -> item.id == id } }
        appPreferences?.savePronunciationBattleChallenges(_pronunciationBattleChallenges.value)
    }

    fun updatePronunciationBattleChallenge(updated: PronunciationBattleChallenge) {
        val sanitized = updated.copy(
            xpReward = updated.xpReward.coerceIn(0, 50000),
            coinReward = updated.coinReward.coerceIn(0, 50000)
        )
        _pronunciationBattleChallenges.update { list ->
            list.map { if (it.id == sanitized.id) sanitized else it }
        }
        appPreferences?.savePronunciationBattleChallenges(_pronunciationBattleChallenges.value)
    }

    fun updateAllPronunciationBattleRewards(xpReward: Int, coinReward: Int): List<PronunciationBattleChallenge> {
        val safeXp = xpReward.coerceIn(0, 50000)
        val safeCoins = coinReward.coerceIn(0, 50000)
        val updatedList = _pronunciationBattleChallenges.value.map {
            it.copy(xpReward = safeXp, coinReward = safeCoins)
        }
        _pronunciationBattleChallenges.value = updatedList
        appPreferences?.savePronunciationBattleChallenges(updatedList)
        return updatedList
    }

    fun addFastVocabularyPack(
        title: String,
        description: String,
        themeStyle: String = "Easy",
        durationSeconds: Int = 60,
        xpReward: Int = 40,
        createdBy: String
    ): FastVocabularyPack {
        val id = "fv_pack_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val pack = FastVocabularyPack(
            id = id,
            title = title.trim().ifBlank { "Vocabulary Blitz" },
            description = description.trim().ifBlank { "Think fast & pick the right meaning!" },
            themeStyle = themeStyle.trim().ifBlank { "Easy" },
            durationSeconds = durationSeconds.coerceIn(15, 300),
            xpReward = xpReward.coerceIn(10, 500),
            createdBy = createdBy
        )
        _fastVocabularyPacks.update { it + pack }
        appPreferences?.saveFastVocabularyPacks(_fastVocabularyPacks.value)
        return pack
    }

    fun updateFastVocabularyPack(updated: FastVocabularyPack) {
        _fastVocabularyPacks.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
        appPreferences?.saveFastVocabularyPacks(_fastVocabularyPacks.value)
    }

    fun deleteFastVocabularyPack(packId: String): List<String> {
        val removedQuestionIds = _fastVocabularyChallenges.value
            .filter { it.packId == packId }
            .map { it.id }
        _fastVocabularyPacks.update { it.filterNot { pack -> pack.id == packId } }
        appPreferences?.saveFastVocabularyPacks(_fastVocabularyPacks.value)

        if (removedQuestionIds.isNotEmpty()) {
            _fastVocabularyChallenges.update { it.filterNot { item -> item.packId == packId } }
            appPreferences?.saveFastVocabularyChallenges(_fastVocabularyChallenges.value)
        }
        return removedQuestionIds
    }

    fun recordFastVocabularyResult(
        packId: String,
        correctCount: Int,
        totalCount: Int,
        xpAwarded: Int
    ) {
        val scorePercent = if (totalCount > 0) ((correctCount * 100) / totalCount).coerceIn(0, 100) else 0
        _fastVocabularyProgress.update { current ->
            val updated = current.copy(
                playedPackIds = current.playedPackIds + packId,
                totalXpEarned = current.totalXpEarned + xpAwarded.coerceAtLeast(0),
                bestScorePercent = maxOf(current.bestScorePercent, scorePercent)
            )
            appPreferences?.saveFastVocabularyProgress(updated)
            updated
        }
    }

    fun addFastVocabularyChallenge(
        word: String,
        prompt: String,
        options: List<String>,
        correctIndex: Int,
        createdBy: String,
        packId: String = "fv_pack_easy"
    ): FastVocabularyChallenge {
        val id = "fv_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Option A", "Option B") }
        val safeIndex = correctIndex.coerceIn(0, cleanOptions.lastIndex)
        val item = FastVocabularyChallenge(
            id = id,
            word = word.trim(),
            prompt = prompt.trim().ifBlank { "Choose the closest meaning:" },
            options = cleanOptions,
            correctIndex = safeIndex,
            createdBy = createdBy,
            packId = packId.ifBlank { "fv_pack_easy" }
        )
        _fastVocabularyChallenges.update { it + item }
        appPreferences?.saveFastVocabularyChallenges(_fastVocabularyChallenges.value)
        return item
    }

    fun deleteFastVocabularyChallenge(id: String) {
        _fastVocabularyChallenges.update { it.filterNot { item -> item.id == id } }
        appPreferences?.saveFastVocabularyChallenges(_fastVocabularyChallenges.value)
    }

    fun updateFastVocabularyChallenge(updated: FastVocabularyChallenge) {
        _fastVocabularyChallenges.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
        appPreferences?.saveFastVocabularyChallenges(_fastVocabularyChallenges.value)
    }

    fun addGrammarChallengePack(
        title: String,
        description: String,
        themeStyle: String = "Tenses",
        xpReward: Int = 40,
        createdBy: String
    ): GrammarChallengePack {
        val id = "gc_pack_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val pack = GrammarChallengePack(
            id = id,
            title = title.trim().ifBlank { "Grammar Challenge" },
            description = description.trim().ifBlank { "Test your grammar skills with fun quizzes!" },
            themeStyle = themeStyle.trim().ifBlank { "Tenses" },
            xpReward = xpReward.coerceIn(10, 500),
            createdBy = createdBy
        )
        _grammarChallengePacks.update { it + pack }
        appPreferences?.saveGrammarChallengePacks(_grammarChallengePacks.value)
        return pack
    }

    fun updateGrammarChallengePack(updated: GrammarChallengePack) {
        _grammarChallengePacks.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
        appPreferences?.saveGrammarChallengePacks(_grammarChallengePacks.value)
    }

    fun deleteGrammarChallengePack(packId: String): List<String> {
        val removedQuestionIds = _grammarChallenges.value
            .filter { it.packId == packId }
            .map { it.id }
        _grammarChallengePacks.update { it.filterNot { pack -> pack.id == packId } }
        appPreferences?.saveGrammarChallengePacks(_grammarChallengePacks.value)

        if (removedQuestionIds.isNotEmpty()) {
            _grammarChallenges.update { it.filterNot { item -> item.packId == packId } }
            appPreferences?.saveGrammarChallenges(_grammarChallenges.value)
        }
        return removedQuestionIds
    }

    fun addGrammarChallenge(
        question: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        category: String = "Tenses",
        createdBy: String,
        packId: String = "gc_pack_tenses"
    ): GrammarChallengeQuestion {
        val id = "gc_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val resolvedPackId = packId.ifBlank { inferGrammarPackId(category) }
        val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Option A", "Option B") }
        val safeIndex = correctIndex.coerceIn(0, cleanOptions.lastIndex)
        val item = GrammarChallengeQuestion(
            id = id,
            question = question.trim(),
            options = cleanOptions,
            correctIndex = safeIndex,
            explanation = explanation.trim(),
            category = category.trim().ifBlank { "Grammar" },
            createdBy = createdBy,
            packId = resolvedPackId
        )
        _grammarChallenges.update { it + item }
        appPreferences?.saveGrammarChallenges(_grammarChallenges.value)
        return item
    }

    fun deleteGrammarChallenge(id: String) {
        _grammarChallenges.update { it.filterNot { item -> item.id == id } }
        appPreferences?.saveGrammarChallenges(_grammarChallenges.value)
    }

    fun updateGrammarChallenge(updated: GrammarChallengeQuestion) {
        _grammarChallenges.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
        appPreferences?.saveGrammarChallenges(_grammarChallenges.value)
    }

    fun addFastVocabularyChallengesBatch(
        rows: List<com.example.util.ParsedGameImportRow.FastVocabularyRow>,
        createdBy: String,
        packId: String = "fv_pack_easy"
    ): List<FastVocabularyChallenge> {
        if (rows.isEmpty()) return emptyList()
        val timestamp = System.currentTimeMillis()
        val batchNonce = java.util.UUID.randomUUID().toString().take(6)
        val resolvedPackId = packId.ifBlank { "fv_pack_easy" }
        val newItems = rows.mapIndexedNotNull { index, row ->
            val cleanWord = row.word.trim()
            if (cleanWord.isBlank()) return@mapIndexedNotNull null
            val cleanOptions = row.options.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Option A", "Option B") }
            val safeIndex = row.correctIndex.coerceIn(0, cleanOptions.lastIndex)
            FastVocabularyChallenge(
                id = "fv_${timestamp}_${batchNonce}_$index",
                word = cleanWord,
                prompt = row.prompt.trim().ifBlank { "Choose the closest meaning:" },
                options = cleanOptions,
                correctIndex = safeIndex,
                createdBy = createdBy,
                packId = resolvedPackId
            )
        }
        if (newItems.isNotEmpty()) {
            _fastVocabularyChallenges.update { it + newItems }
            appPreferences?.saveFastVocabularyChallenges(_fastVocabularyChallenges.value)
        }
        return newItems
    }

    fun addGrammarChallengesBatch(
        rows: List<com.example.util.ParsedGameImportRow.GrammarChallengeRow>,
        createdBy: String,
        packId: String = "gc_pack_tenses"
    ): List<GrammarChallengeQuestion> {
        if (rows.isEmpty()) return emptyList()
        val timestamp = System.currentTimeMillis()
        val batchNonce = java.util.UUID.randomUUID().toString().take(6)
        val newItems = rows.mapIndexedNotNull { index, row ->
            val q = row.question.trim()
            if (q.isBlank()) return@mapIndexedNotNull null
            val resolvedCategory = row.category.trim().ifBlank { "Grammar" }
            val resolvedPackId = packId.ifBlank { inferGrammarPackId(resolvedCategory) }
            val cleanOptions = row.options.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Option A", "Option B") }
            val safeIndex = row.correctIndex.coerceIn(0, cleanOptions.lastIndex)
            GrammarChallengeQuestion(
                id = "gc_${timestamp}_${batchNonce}_$index",
                question = q,
                options = cleanOptions,
                correctIndex = safeIndex,
                explanation = row.explanation.trim(),
                category = resolvedCategory,
                createdBy = createdBy,
                packId = resolvedPackId
            )
        }
        if (newItems.isNotEmpty()) {
            _grammarChallenges.update { it + newItems }
            appPreferences?.saveGrammarChallenges(_grammarChallenges.value)
        }
        return newItems
    }

    fun addPictureVocabChallenge(
        emoji: String,
        word: String,
        phonetic: String,
        clue: String,
        options: List<String>,
        createdBy: String,
        xpReward: Int = 40,
        coinReward: Int = 15
    ): PictureVocabChallenge {
        val id = "pv_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
        val item = PictureVocabChallenge(
            id = id,
            emoji = emoji.trim().ifBlank { "🖼️" },
            word = word.trim(),
            phonetic = phonetic.trim().ifBlank { "/${word.trim().lowercase()}/" },
            clue = clue.trim(),
            options = options.map { it.trim() }.filter { it.isNotBlank() },
            createdBy = createdBy,
            xpReward = xpReward.coerceIn(0, 5000),
            coinReward = coinReward.coerceIn(0, 5000)
        )
        _pictureVocabChallenges.update { it + item }
        appPreferences?.savePictureVocabChallenges(_pictureVocabChallenges.value)
        return item
    }

    fun addPictureVocabChallengesBatch(
        rows: List<com.example.util.ParsedGameImportRow.PictureVocabRow>,
        createdBy: String
    ): List<PictureVocabChallenge> {
        if (rows.isEmpty()) return emptyList()
        val timestamp = System.currentTimeMillis()
        val batchNonce = java.util.UUID.randomUUID().toString().take(6)
        val newItems = rows.mapIndexedNotNull { index, row ->
            val cleanWord = row.word.trim()
            if (cleanWord.isBlank()) return@mapIndexedNotNull null
            val opts = row.options.map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf(cleanWord) }
            PictureVocabChallenge(
                id = "pv_${timestamp}_${batchNonce}_$index",
                emoji = row.emoji.trim().ifBlank { "🖼️" },
                word = cleanWord,
                phonetic = row.phonetic.trim().ifBlank { "/${cleanWord.lowercase()}/" },
                clue = row.clue.trim(),
                options = opts,
                createdBy = createdBy,
                xpReward = row.xpReward.coerceIn(0, 5000),
                coinReward = row.coinReward.coerceIn(0, 5000)
            )
        }
        if (newItems.isNotEmpty()) {
            _pictureVocabChallenges.update { it + newItems }
            appPreferences?.savePictureVocabChallenges(_pictureVocabChallenges.value)
        }
        return newItems
    }

    fun deletePictureVocabChallenge(id: String) {
        _pictureVocabChallenges.update { it.filterNot { item -> item.id == id } }
        appPreferences?.savePictureVocabChallenges(_pictureVocabChallenges.value)
    }

    fun updatePictureVocabChallenge(updated: PictureVocabChallenge) {
        val sanitized = updated.copy(
            xpReward = updated.xpReward.coerceIn(0, 5000),
            coinReward = updated.coinReward.coerceIn(0, 5000)
        )
        _pictureVocabChallenges.update { list ->
            list.map { if (it.id == sanitized.id) sanitized else it }
        }
        appPreferences?.savePictureVocabChallenges(_pictureVocabChallenges.value)
    }

    fun updateAllPictureVocabRewards(xpReward: Int, coinReward: Int): List<PictureVocabChallenge> {
        val safeXp = xpReward.coerceIn(0, 5000)
        val safeCoins = coinReward.coerceIn(0, 5000)
        val updatedList = _pictureVocabChallenges.value.map {
            it.copy(xpReward = safeXp, coinReward = safeCoins)
        }
        _pictureVocabChallenges.value = updatedList
        appPreferences?.savePictureVocabChallenges(updatedList)
        return updatedList
    }

    // Admin: Add Teacher with Security PIN
    fun addTeacher(name: String, email: String, department: String, securityPin: String = "7321"): User {
        val newId = "tch_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val pin = if (securityPin.isNotBlank()) securityPin.trim() else "7321"
        val newTeacher = User(
            id = newId,
            name = name.trim(),
            email = email.trim().lowercase(),
            role = Role.TEACHER,
            avatarEmoji = listOf("👩‍🏫", "👨‍🏫", "👩‍💼", "🧑‍🏫").random(),
            batch = department.trim().ifBlank { "Spoken English Dept" },
            isActive = true,
            securityPin = pin
        )
        _adminTeachers.update { it + newTeacher }
        appPreferences?.saveTeachers(_adminTeachers.value)
        return newTeacher
    }

    // Admin: Update Teacher
    fun updateTeacher(updated: User) {
        _adminTeachers.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
        if (_currentUser.value.id == updated.id) {
            _currentUser.value = updated
        }
        appPreferences?.saveTeachers(_adminTeachers.value)
    }

    // Admin: Delete Teacher
    fun deleteTeacher(teacherId: String) {
        val target = _adminTeachers.value.firstOrNull { it.id == teacherId }
        val keys = buildList {
            add(DeletedEntityKeys.teacher(teacherId))
            target?.email?.takeIf { it.isNotBlank() }?.let { add(DeletedEntityKeys.teacherEmail(it)) }
        }
        recordDeletedTombstones(keys)
        _adminTeachers.update { list ->
            list.filterNot { it.id == teacherId }
        }
        if (_currentUser.value.id == teacherId) {
            _currentUser.value = _adminTeachers.value.firstOrNull { it.isActive }
                ?: User("tch_001", "Prof. Eleanor Vance", "e.vance@linguaquest.edu", Role.TEACHER, "👩‍🏫", "Classes 9 & 10", true, securityPin = "7321")
        }
        appPreferences?.saveTeachers(_adminTeachers.value)
    }

    // Admin: Toggle Teacher Active Status
    fun toggleTeacherActive(teacherId: String) {
        _adminTeachers.update { list ->
            list.map { if (it.id == teacherId) it.copy(isActive = !it.isActive) else it }
        }
        if (_currentUser.value.id == teacherId) {
            _currentUser.value = _currentUser.value.copy(isActive = !_currentUser.value.isActive)
        }
        appPreferences?.saveTeachers(_adminTeachers.value)
    }

    // Self-registration for Teacher
    fun registerTeacher(name: String, email: String, department: String, securityPin: String): User {
        val newId = "tch_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val pin = if (securityPin.isNotBlank()) securityPin.trim() else "7321"
        val newTeacher = User(
            id = newId,
            name = name.trim(),
            email = email.trim().lowercase(),
            role = Role.TEACHER,
            avatarEmoji = listOf("👩‍🏫", "👨‍🏫", "👩‍💼", "🧑‍🏫").random(),
            batch = department.trim().ifBlank { "Spoken English Dept" },
            isActive = true,
            securityPin = pin
        )
        _adminTeachers.update { it + newTeacher }
        _currentUser.value = newTeacher
        appPreferences?.saveTeachers(_adminTeachers.value)
        return newTeacher
    }

    // Self-registration for Student
    fun registerStudent(
        name: String,
        email: String,
        batch: String,
        securityPin: String,
        customId: String? = null
    ): User {
        val newId = customId?.trim()?.takeIf { it.isNotBlank() }
            ?: "std_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val pin = if (securityPin.isNotBlank()) securityPin.trim() else "1234"
        val chosenBatch = batch.trim().ifBlank { AcademicClasses.DEFAULT_CLASS }
        val newStudent = StudentManagementInfo(
            id = newId,
            name = name.trim(),
            email = email.trim().lowercase(),
            avatarEmoji = listOf("🎓", "🌟", "🚀", "💡", "🌿", "🦋").random(),
            batch = chosenBatch,
            level = LearningLevel.BEGINNER,
            isActive = true,
            speakingScore = 75,
            pronunciationScore = 78,
            fluencyScore = 72,
            grammarScore = 80,
            vocabularyScore = 76,
            listeningScore = 82,
            streakDays = 1,
            xpPoints = 100,
            joinedDate = "Nov 2026",
            teacherNotes = "New student registered via portal.",
            securityPin = pin
        )
        _adminStudents.update { it + newStudent }
        appPreferences?.saveStudents(_adminStudents.value)

        val studentUser = User(
            id = newId,
            name = newStudent.name,
            email = newStudent.email,
            role = Role.STUDENT,
            avatarEmoji = newStudent.avatarEmoji,
            batch = newStudent.batch,
            isActive = true,
            securityPin = pin
        )
        _currentUser.value = studentUser

        val newProfile = StudentProfile(
            userId = newId,
            currentLevel = LearningLevel.BEGINNER,
            streakDays = 1,
            xpPoints = 100,
            coins = 50,
            league = "Bronze League",
            overallScore = 75,
            speakingScore = 75,
            pronunciationScore = 78,
            fluencyScore = 72,
            grammarScore = 80,
            vocabularyScore = 76,
            listeningScore = 82,
            readingScore = 75,
            completedStagesCount = 0,
            speakingPracticeMinutes = 0,
            lastPracticeDate = getTodayDateString()
        )
        _studentProfile.value = newProfile
        appPreferences?.saveStudentProfile(newProfile)
        refreshLeaderboard()

        return studentUser
    }

    // -----------------------------------------------------------------
    // Admin & Teacher: AI Speaking & Phonetics Management
    // -----------------------------------------------------------------

    fun addSpeakingPrompt(
        title: String,
        category: String,
        question: String,
        followUpTip: String,
        recommendedKeywords: List<String>,
        minSpeakingSeconds: Int = 20,
        emoji: String = "💬",
        difficultyLevel: String = "Intermediate",
        createdBy: String = "Faculty",
        milestoneTurns: Int = 0,
        weekNumber: Int = 1
    ): SpeakingPrompt {
        val cleanWeek = weekNumber.coerceAtLeast(1)
        ensureSpeakingWeekExists(cleanWeek, createdBy)
        val newPrompt = SpeakingPrompt(
            id = "sp_${System.currentTimeMillis()}",
            title = title.trim(),
            category = category.trim().ifBlank { "General Speaking" },
            question = question.trim(),
            followUpTip = followUpTip.trim(),
            recommendedKeywords = recommendedKeywords.map { it.trim() }.filter { it.isNotBlank() },
            minSpeakingSeconds = minSpeakingSeconds,
            emoji = emoji.trim().ifBlank { "💬" },
            difficultyLevel = difficultyLevel.trim().ifBlank { "Intermediate" },
            createdBy = createdBy.trim().ifBlank { "Faculty" },
            milestoneTurns = if (milestoneTurns > 0) milestoneTurns.coerceIn(1, 30) else 0,
            weekNumber = cleanWeek
        )
        _speakingPrompts.update { it + newPrompt }
        appPreferences?.saveSpeakingPrompts(_speakingPrompts.value)
        return newPrompt
    }

    fun updateSpeakingPrompt(prompt: SpeakingPrompt) {
        val cleanWeek = prompt.weekNumber.coerceAtLeast(1)
        ensureSpeakingWeekExists(cleanWeek, prompt.createdBy)
        val normalized = prompt.copy(weekNumber = cleanWeek)
        _speakingPrompts.update { list ->
            list.map { if (it.id == normalized.id) normalized else it }
        }
        appPreferences?.saveSpeakingPrompts(_speakingPrompts.value)
    }

    fun deleteSpeakingPrompt(promptId: String) {
        _speakingPrompts.update { list ->
            list.filterNot { it.id == promptId }
        }
        appPreferences?.saveSpeakingPrompts(_speakingPrompts.value)
    }

    private fun ensureSpeakingWeekExists(weekNumber: Int, createdBy: String = "Faculty") {
        val clean = weekNumber.coerceAtLeast(1)
        if (_speakingWeeks.value.none { it.weekNumber == clean }) {
            val added = SpeakingWeek(
                weekNumber = clean,
                title = "Week $clean",
                subtitle = "Tap any topic to speak with Nova AI Coach",
                sectionLabel = "SECTION $clean",
                createdBy = createdBy.ifBlank { "Faculty" }
            )
            val next = (_speakingWeeks.value + added).sortedBy { it.weekNumber }
            _speakingWeeks.value = next
            appPreferences?.saveSpeakingWeeks(next)
        }
    }

    fun addOrUpdateSpeakingWeek(
        weekNumber: Int,
        title: String,
        subtitle: String = "Tap any topic to speak with Nova AI Coach",
        sectionLabel: String = "SECTION ${weekNumber.coerceAtLeast(1)}",
        createdBy: String = "Faculty"
    ): SpeakingWeek {
        val cleanNum = weekNumber.coerceAtLeast(1)
        val item = SpeakingWeek(
            weekNumber = cleanNum,
            title = title.trim().ifBlank { "Week $cleanNum" },
            subtitle = subtitle.trim().ifBlank { "Tap any topic to speak with Nova AI Coach" },
            sectionLabel = sectionLabel.trim().ifBlank { "SECTION $cleanNum" },
            createdBy = createdBy.trim().ifBlank { "Faculty" }
        )
        val updated = _speakingWeeks.value
            .filterNot { it.weekNumber == cleanNum }
            .plus(item)
            .sortedBy { it.weekNumber }
        _speakingWeeks.value = updated
        appPreferences?.saveSpeakingWeeks(updated)
        clearDeletedTombstones(listOf(DeletedEntityKeys.speakingWeek(cleanNum)))
        return item
    }

    fun deleteSpeakingWeek(weekNumber: Int): List<SpeakingPrompt> {
        val cleanNum = weekNumber.coerceAtLeast(1)
        if (cleanNum <= 1) return emptyList()
        recordDeletedTombstones(listOf(DeletedEntityKeys.speakingWeek(cleanNum)))
        val updatedWeeks = _speakingWeeks.value.filterNot { it.weekNumber == cleanNum }
        _speakingWeeks.value = updatedWeeks
        appPreferences?.saveSpeakingWeeks(updatedWeeks)

        // Move any topics in deleted week back to Week 1 so student topics are never lost
        val reassigned = mutableListOf<SpeakingPrompt>()
        val updatedPrompts = _speakingPrompts.value.map { prompt ->
            if (prompt.weekNumber == cleanNum) {
                val moved = prompt.copy(weekNumber = 1)
                reassigned.add(moved)
                moved
            } else {
                prompt
            }
        }
        if (reassigned.isNotEmpty()) {
            _speakingPrompts.value = updatedPrompts
            appPreferences?.saveSpeakingPrompts(updatedPrompts)
        }
        return reassigned
    }

    fun addPronunciationDrill(
        wordOrSentence: String,
        ipaPhonetic: String,
        audioFocus: String,
        difficulty: String,
        tips: String
    ): PronunciationDrill {
        val newDrill = PronunciationDrill(
            id = "pd_${System.currentTimeMillis()}",
            wordOrSentence = wordOrSentence.trim(),
            ipaPhonetic = ipaPhonetic.trim().ifBlank { "/.../" },
            audioFocus = audioFocus.trim().ifBlank { "Standard Pronunciation" },
            difficulty = difficulty.trim().ifBlank { "Medium" },
            tips = tips.trim()
        )
        _pronunciationDrills.update { it + newDrill }
        appPreferences?.savePronunciationDrills(_pronunciationDrills.value)
        return newDrill
    }

    fun updatePronunciationDrill(drill: PronunciationDrill) {
        _pronunciationDrills.update { list ->
            list.map { if (it.id == drill.id) drill else it }
        }
        appPreferences?.savePronunciationDrills(_pronunciationDrills.value)
    }

    fun deletePronunciationDrill(drillId: String) {
        _pronunciationDrills.update { list ->
            list.filterNot { it.id == drillId }
        }
        appPreferences?.savePronunciationDrills(_pronunciationDrills.value)
    }

    fun addRoleplayScenario(
        title: String,
        situation: String,
        partnerRole: String,
        userRole: String,
        difficulty: String,
        emoji: String,
        turns: List<DialogueTurn>
    ): RoleplayScenario {
        val newScenario = RoleplayScenario(
            id = "rp_${System.currentTimeMillis()}",
            title = title.trim(),
            situation = situation.trim(),
            partnerRole = partnerRole.trim(),
            userRole = userRole.trim(),
            difficulty = difficulty.trim().ifBlank { "Intermediate" },
            emoji = emoji.ifBlank { "🎭" },
            turns = turns
        )
        _roleplays.update { it + newScenario }
        return newScenario
    }

    fun deleteRoleplayScenario(scenarioId: String) {
        _roleplays.update { list ->
            list.filterNot { it.id == scenarioId }
        }
    }

    // =========================================================================
    // REMOTE SUPABASE CLOUD SYNC MERGERS & TOMBSTONE ENFORCEMENT
    // =========================================================================

    fun applyDeletedTombstones(
        remoteKeys: Set<String>,
        protectedSubmissionIds: Set<String> = emptySet(),
        protectedStudentIds: Set<String> = emptySet(),
        protectedClassNames: Set<String> = emptySet()
    ) {
        if (remoteKeys.isNotEmpty()) {
            recordDeletedTombstones(remoteKeys)
        }
        val allDeleted = getDeletedTombstones()
        if (allDeleted.isEmpty()) return

        // 1. Students
        val filteredStudents = _adminStudents.value.filterNot { isStudentTombstoned(it.id, it.email) }
        if (filteredStudents.size != _adminStudents.value.size) {
            _adminStudents.value = filteredStudents
            appPreferences?.saveStudents(filteredStudents)
            refreshLeaderboard()
        }

        // 2. Teachers
        val filteredTeachers = _adminTeachers.value.filterNot { isTeacherTombstoned(it.id, it.email) }
        if (filteredTeachers.size != _adminTeachers.value.size) {
            _adminTeachers.value = filteredTeachers
            appPreferences?.saveTeachers(filteredTeachers)
        }

        // 3. Academic Classes
        val protectedClassKeys = protectedClassNames
            .map { DeletedEntityKeys.academicClass(it) }
            .toSet()
        val filteredClasses = _academicClasses.value.filterNot {
            val key = DeletedEntityKeys.academicClass(it)
            key in allDeleted && key !in protectedClassKeys
        }
        if (filteredClasses.size != _academicClasses.value.size) {
            _academicClasses.value = filteredClasses
            appPreferences?.saveClasses(filteredClasses)
        }

        // 4. Game Challenges & Packs
        val filteredWm = _wordMatchChallenges.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredWm.size != _wordMatchChallenges.value.size) {
            _wordMatchChallenges.value = filteredWm
            appPreferences?.saveWordMatchChallenges(filteredWm)
        }

        val filteredMl = _missingLettersChallenges.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredMl.size != _missingLettersChallenges.value.size) {
            _missingLettersChallenges.value = filteredMl
            appPreferences?.saveMissingLettersChallenges(filteredMl)
        }

        val filteredMlCats = _missingLettersCustomCategories.value.filterNot {
            DeletedEntityKeys.missingLettersCategory(it) in allDeleted
        }
        if (filteredMlCats.size != _missingLettersCustomCategories.value.size) {
            _missingLettersCustomCategories.value = filteredMlCats
            appPreferences?.saveMissingLettersCategories(filteredMlCats)
        }

        val filteredSbPacks = _sentenceBuilderPacks.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredSbPacks.size != _sentenceBuilderPacks.value.size) {
            _sentenceBuilderPacks.value = filteredSbPacks
            appPreferences?.saveSentenceBuilderPacks(filteredSbPacks)
        }

        val filteredSb = _sentenceBuilderChallenges.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredSb.size != _sentenceBuilderChallenges.value.size) {
            _sentenceBuilderChallenges.value = filteredSb
            appPreferences?.saveSentenceBuilderChallenges(filteredSb)
        }

        val filteredLc = _listenChooseChallenges.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredLc.size != _listenChooseChallenges.value.size) {
            _listenChooseChallenges.value = filteredLc
            appPreferences?.saveListenChooseChallenges(filteredLc)
        }

        val filteredPb = _pronunciationBattleChallenges.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredPb.size != _pronunciationBattleChallenges.value.size) {
            _pronunciationBattleChallenges.value = filteredPb
            appPreferences?.savePronunciationBattleChallenges(filteredPb)
        }

        val filteredFvPacks = _fastVocabularyPacks.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredFvPacks.size != _fastVocabularyPacks.value.size) {
            _fastVocabularyPacks.value = filteredFvPacks
            appPreferences?.saveFastVocabularyPacks(filteredFvPacks)
        }

        val filteredFv = _fastVocabularyChallenges.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredFv.size != _fastVocabularyChallenges.value.size) {
            _fastVocabularyChallenges.value = filteredFv
            appPreferences?.saveFastVocabularyChallenges(filteredFv)
        }

        val filteredGcPacks = _grammarChallengePacks.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredGcPacks.size != _grammarChallengePacks.value.size) {
            _grammarChallengePacks.value = filteredGcPacks
            appPreferences?.saveGrammarChallengePacks(filteredGcPacks)
        }

        val filteredGc = _grammarChallenges.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredGc.size != _grammarChallenges.value.size) {
            _grammarChallenges.value = filteredGc
            appPreferences?.saveGrammarChallenges(filteredGc)
        }

        val filteredPv = _pictureVocabChallenges.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredPv.size != _pictureVocabChallenges.value.size) {
            _pictureVocabChallenges.value = filteredPv
            appPreferences?.savePictureVocabChallenges(filteredPv)
        }

        // 5. Adventure Worlds, Levels, Missions & Mission Types
        var adventureChanged = false
        val filteredWorlds = _adventureWorlds.value
            .filterNot { w ->
                val drop = DeletedEntityKeys.challenge(w.id) in allDeleted
                if (drop) adventureChanged = true
                drop
            }
            .map { world ->
                val filteredLevels = world.levels
                    .filterNot { lvl ->
                        val drop = DeletedEntityKeys.challenge(lvl.id) in allDeleted
                        if (drop) adventureChanged = true
                        drop
                    }
                    .map { lvl ->
                        val filteredMissions = lvl.missions.filterNot { m ->
                            val drop = DeletedEntityKeys.challenge(m.id) in allDeleted
                            if (drop) adventureChanged = true
                            drop
                        }
                        if (filteredMissions.size != lvl.missions.size) lvl.copy(missions = filteredMissions) else lvl
                    }
                if (filteredLevels != world.levels) world.copy(levels = filteredLevels) else world
            }
        if (adventureChanged) {
            _adventureWorlds.value = filteredWorlds
            appPreferences?.saveAdventureWorlds(filteredWorlds)
        }

        val filteredMissionTypes = _adventureMissionTypes.value.filterNot { DeletedEntityKeys.challenge(it.id) in allDeleted }
        if (filteredMissionTypes.size != _adventureMissionTypes.value.size) {
            _adventureMissionTypes.value = filteredMissionTypes
            appPreferences?.saveAdventureMissionTypes(filteredMissionTypes)
        }

        // 6. Vocabulary, Pronunciation Drills, Speaking Prompts & Weeks
        val filteredVocab = _vocabularyWords.value.filterNot { DeletedEntityKeys.vocabulary(it.id) in allDeleted }
        if (filteredVocab.size != _vocabularyWords.value.size) {
            _vocabularyWords.value = filteredVocab
            appPreferences?.saveVocabularyWords(filteredVocab)
        }

        val filteredDrills = _pronunciationDrills.value.filterNot { DeletedEntityKeys.pronunciationDrill(it.id) in allDeleted }
        if (filteredDrills.size != _pronunciationDrills.value.size) {
            _pronunciationDrills.value = filteredDrills
            appPreferences?.savePronunciationDrills(filteredDrills)
        }

        val filteredPrompts = _speakingPrompts.value.filterNot { DeletedEntityKeys.speakingPrompt(it.id) in allDeleted }
        if (filteredPrompts.size != _speakingPrompts.value.size) {
            _speakingPrompts.value = filteredPrompts
            appPreferences?.saveSpeakingPrompts(filteredPrompts)
        }

        val filteredWeeks = _speakingWeeks.value.filterNot { DeletedEntityKeys.speakingWeek(it.weekNumber) in allDeleted }
        if (filteredWeeks.size != _speakingWeeks.value.size) {
            _speakingWeeks.value = filteredWeeks
            appPreferences?.saveSpeakingWeeks(filteredWeeks)
        }

        // 7. Exams, Exam Submissions, Assignments & Roleplays
        val filteredExams = _exams.value.filterNot { DeletedEntityKeys.exam(it.id) in allDeleted }
        if (filteredExams.size != _exams.value.size) {
            _exams.value = filteredExams
            appPreferences?.saveExams(filteredExams)
        }

        val normProtectedStudentIds = protectedStudentIds.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val filteredExamSubs = _examSubmissions.value.filterNot { sub ->
            val subProtected = sub.id in protectedSubmissionIds
            val studentProtected = sub.studentId.trim().lowercase() in normProtectedStudentIds
            val examDeleted = DeletedEntityKeys.exam(sub.examId.trim()) in allDeleted
            val studentDeleted = DeletedEntityKeys.student(sub.studentId.trim()) in allDeleted
            !subProtected && (examDeleted || (studentDeleted && !studentProtected))
        }
        if (filteredExamSubs.size != _examSubmissions.value.size) {
            _examSubmissions.value = filteredExamSubs
            appPreferences?.saveExamSubmissions(filteredExamSubs)
        }

        val filteredAssignments = _assignments.value.filterNot { DeletedEntityKeys.assignment(it.id) in allDeleted }
        if (filteredAssignments.size != _assignments.value.size) {
            _assignments.value = filteredAssignments
            appPreferences?.saveAssignments(filteredAssignments)
        }

        val filteredRoleplays = _roleplays.value.filterNot { DeletedEntityKeys.roleplay(it.id) in allDeleted }
        if (filteredRoleplays.size != _roleplays.value.size) {
            _roleplays.value = filteredRoleplays
        }
    }

    private var hasSyncedRemoteStudents = false

    fun mergeRemoteStudents(
        remoteStudents: List<StudentManagementInfo>,
        protectedStudentIds: Set<String> = emptySet()
    ): List<StudentManagementInfo> {
        if (remoteStudents.isEmpty()) return emptyList()
        val normProtected = protectedStudentIds.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        fun normalizeClassLabel(raw: String): String = raw.trim().replace(Regex("\\s+"), " ").lowercase()
        val hasLocalStudentHistory = hasSyncedRemoteStudents || (appPreferences?.getStudents() != null)
        val current = _adminStudents.value.toMutableList()
        var changed = false
        val classChangedPairs = mutableListOf<Pair<StudentManagementInfo, StudentManagementInfo>>()
        for (remote in remoteStudents) {
            if (isStudentTombstoned(remote.id, remote.email)) continue
            if (remote.id.trim().lowercase() in normProtected) continue
            val existingIndex = current.indexOfFirst {
                it.id == remote.id || (it.email.isNotBlank() && it.email.equals(remote.email, ignoreCase = true))
            }
            if (existingIndex >= 0) {
                val existing = current[existingIndex]
                val remoteBatch = remote.batch.trim()
                val normRemoteBatch = normalizeClassLabel(remoteBatch)
                val normExistingBatch = normalizeClassLabel(existing.batch)
                val remoteClassChanged = normRemoteBatch.isNotEmpty() &&
                    normRemoteBatch != "batch alpha" &&
                    normRemoteBatch != "all classes" &&
                    normRemoteBatch != normExistingBatch
                val remoteIsResetRecord = remote.xpPoints == 0 && remote.streakDays == 0 && remote.speakingScore == 0
                // Only perform a destructive class-change wipe when the remote record is explicitly a reset record
                // (never wipe a student's local exam submissions solely due to a stale/non-reset cloud batch string).
                if (remoteClassChanged && remoteIsResetRecord) {
                    val resetStudent = existing.copy(
                        name = remote.name.ifBlank { existing.name },
                        email = remote.email.ifBlank { existing.email },
                        batch = remoteBatch,
                        level = LearningLevel.BEGINNER,
                        isActive = remote.isActive,
                        speakingScore = 0,
                        pronunciationScore = 0,
                        fluencyScore = 0,
                        grammarScore = 0,
                        vocabularyScore = 0,
                        listeningScore = 0,
                        streakDays = 0,
                        xpPoints = 0,
                        securityPin = if (remote.securityPin.isNotBlank()) remote.securityPin else existing.securityPin
                    )
                    current[existingIndex] = resetStudent
                    classChangedPairs.add(existing to resetStudent)
                    changed = true
                } else {
                    val adoptRemoteBatchDirectly = remoteClassChanged && !remoteIsResetRecord && !hasLocalStudentHistory
                    val hasRemoteScores = remote.speakingScore > 0 || remoteIsResetRecord
                    val mergedStudent = existing.copy(
                        id = remote.id.ifBlank { existing.id },
                        name = remote.name.ifBlank { existing.name },
                        email = remote.email.ifBlank { existing.email },
                        isActive = remote.isActive,
                        xpPoints = if (adoptRemoteBatchDirectly || remoteIsResetRecord) remote.xpPoints else maxOf(existing.xpPoints, remote.xpPoints),
                        streakDays = if (adoptRemoteBatchDirectly || remoteIsResetRecord) remote.streakDays else maxOf(existing.streakDays, remote.streakDays),
                        speakingScore = if (remoteIsResetRecord) 0 else if (hasRemoteScores && remote.speakingScore > existing.speakingScore) remote.speakingScore else existing.speakingScore,
                        securityPin = if (remote.securityPin.isNotBlank()) remote.securityPin else existing.securityPin,
                        batch = if (adoptRemoteBatchDirectly) remoteBatch else existing.batch,
                        joinedDate = existing.joinedDate.ifBlank { remote.joinedDate }
                    )
                    if (mergedStudent != existing) {
                        current[existingIndex] = mergedStudent
                        changed = true
                    }
                }
            } else {
                current.add(remote)
                changed = true
            }
        }
        hasSyncedRemoteStudents = true
        val activePanelResets = mutableListOf<StudentManagementInfo>()
        if (changed) {
            _adminStudents.value = current
            appPreferences?.saveStudents(current)
            classChangedPairs.forEach { (oldStudent, resetStudent) ->
                val (_, appliedToActive) = performStudentClassChangeReset(oldStudent, resetStudent)
                if (appliedToActive) activePanelResets.add(resetStudent)
            }
            if (classChangedPairs.isEmpty()) {
                refreshLeaderboard()
            }
        }
        return activePanelResets
    }

    fun mergeRemoteClasses(
        remoteClasses: List<String>,
        deletedKeys: Set<String> = emptySet(),
        protectedClassNames: Set<String> = emptySet()
    ) {
        val protectedClassKeys = protectedClassNames
            .map { DeletedEntityKeys.academicClass(it) }
            .toSet()
        val allDeleted = getDeletedTombstones() + deletedKeys
        val updated = _academicClasses.value.toMutableList()
        var changed = false

        // Remove classes deleted remotely (unless protected by a pending local add)
        val removed = updated.removeAll { cls ->
            val key = DeletedEntityKeys.academicClass(cls)
            key in allDeleted && key !in protectedClassKeys
        }
        if (removed) changed = true

        // Append any new classes fetched from Supabase (case-insensitive dedup)
        for (raw in remoteClasses) {
            val clean = raw.trim()
            if (clean.isBlank() || clean.equals("All Classes", ignoreCase = true)) continue
            val key = DeletedEntityKeys.academicClass(clean)
            if (key in allDeleted && key !in protectedClassKeys) continue
            if (updated.none { it.equals(clean, ignoreCase = true) }) {
                updated.add(clean)
                changed = true
            }
        }

        val sorted = AcademicClasses.sortClasses(updated)
        if (changed || sorted != _academicClasses.value) {
            _academicClasses.value = sorted
            appPreferences?.saveClasses(sorted)
        }
    }

    fun mergeRemoteTeachers(remoteTeachers: List<User>) {
        if (remoteTeachers.isEmpty()) return
        val current = _adminTeachers.value.toMutableList()
        var changed = false
        for (remote in remoteTeachers) {
            if (isTeacherTombstoned(remote.id, remote.email)) continue
            val existingIndex = current.indexOfFirst {
                it.id == remote.id || (it.email.isNotBlank() && it.email.equals(remote.email, ignoreCase = true))
            }
            if (existingIndex >= 0) {
                val existing = current[existingIndex]
                current[existingIndex] = remote.copy(
                    securityPin = if (remote.securityPin.isNotBlank()) remote.securityPin else existing.securityPin
                )
                changed = true
            } else {
                current.add(remote)
                changed = true
            }
        }
        if (changed) {
            _adminTeachers.value = current
            appPreferences?.saveTeachers(current)
        }
    }

    fun mergeRemoteAssignments(remoteAssignments: List<Assignment>) {
        if (remoteAssignments.isEmpty()) return
        val current = _assignments.value.toMutableList()
        var changed = false
        for (remote in remoteAssignments) {
            if (isTombstoned(DeletedEntityKeys.assignment(remote.id))) continue
            val existingIndex = current.indexOfFirst { it.id == remote.id }
            if (existingIndex >= 0) {
                current[existingIndex] = remote
                changed = true
            } else {
                current.add(0, remote)
                changed = true
            }
        }
        if (changed) {
            _assignments.value = current
            appPreferences?.saveAssignments(current)
        }
    }

    fun mergeRemoteGameChallenges(remoteChallenges: List<SupabaseGameChallenge>) {
        if (remoteChallenges.isEmpty()) return
        var sbPackChanged = false
        var sbChanged = false
        var wmChanged = false
        var vocabModeChanged = false
        var mlChanged = false
        var lcChanged = false
        var pbChanged = false
        var fvPackChanged = false
        var fvChanged = false
        var gcPackChanged = false
        var gcChanged = false
        var pvChanged = false
        var adventureChanged = false

        val currentSbPacks = _sentenceBuilderPacks.value.toMutableList()
        val currentSb = _sentenceBuilderChallenges.value.toMutableList()
        val currentWm = _wordMatchChallenges.value.toMutableList()
        val currentVocabModes = _vocabularyModeConfigs.value.toMutableList()
        val currentMl = _missingLettersChallenges.value.toMutableList()
        val currentLc = _listenChooseChallenges.value.toMutableList()
        val currentPb = _pronunciationBattleChallenges.value.toMutableList()
        val currentFvPacks = _fastVocabularyPacks.value.toMutableList()
        val currentFv = _fastVocabularyChallenges.value.toMutableList()
        val currentGcPacks = _grammarChallengePacks.value.toMutableList()
        val currentGc = _grammarChallenges.value.toMutableList()
        val currentPv = _pictureVocabChallenges.value.toMutableList()
        val currentAdventureWorlds = _adventureWorlds.value.toMutableList()
        val currentAdventureMissionTypes = _adventureMissionTypes.value.toMutableList()
        var adventureMissionTypesChanged = false

        val adventureWorldRecords = mutableListOf<SupabaseGameChallenge>()
        val adventureLevelRecords = mutableListOf<SupabaseGameChallenge>()
        val adventureMissionRecords = mutableListOf<SupabaseGameChallenge>()
        val adventureMissionTypeRecords = mutableListOf<SupabaseGameChallenge>()

        for (rc in remoteChallenges) {
            if (isTombstoned(DeletedEntityKeys.challenge(rc.id))) continue
            when (rc.type.uppercase()) {
                "SENTENCE_BUILDER_PACK" -> {
                    val idx = currentSbPacks.indexOfFirst { it.id == rc.id }
                    val pack = SentenceBuilderPack(
                        id = rc.id,
                        title = rc.titleOrWord.ifBlank { "Sentence Challenge" },
                        description = rc.hintOrMeaning.ifBlank { "Build grammatically correct sentences." },
                        difficulty = rc.category.ifBlank { "Easy" },
                        xpReward = if (rc.correctIndex > 0) rc.correctIndex else 40,
                        createdBy = rc.createdBy
                    )
                    if (idx >= 0) {
                        currentSbPacks[idx] = pack
                    } else {
                        currentSbPacks.add(pack)
                    }
                    sbPackChanged = true
                }
                "SENTENCE_BUILDER" -> {
                    val resolvedPackId = if (
                        rc.category.isBlank() ||
                        rc.category.equals("Syntax", ignoreCase = true) ||
                        rc.category.equals("General", ignoreCase = true)
                    ) {
                        "sb_pack_easy"
                    } else {
                        rc.category
                    }
                    val idx = currentSb.indexOfFirst { it.id == rc.id || (it.targetSentence.isNotBlank() && it.targetSentence.equals(rc.titleOrWord, ignoreCase = true) && it.packId == resolvedPackId) }
                    val item = SentenceBuilderChallenge(
                        id = rc.id,
                        targetSentence = rc.titleOrWord,
                        hint = rc.hintOrMeaning.ifBlank { "Form a grammatically correct sentence" },
                        assameseTranslation = rc.extraData,
                        createdBy = rc.createdBy,
                        packId = resolvedPackId
                    )
                    if (idx >= 0) {
                        currentSb[idx] = item
                    } else {
                        currentSb.add(item)
                    }
                    sbChanged = true
                }
                "WORD_MATCH" -> {
                    var parsedActivity = VocabularyActivityType.MEANING_MATCHING.name
                    var parsedEmoji = "✨"
                    var parsedSynonym = ""
                    var parsedAntonym = ""
                    var parsedScrambleHint = ""
                    if (rc.extraData.trim().startsWith("{")) {
                        try {
                            val obj = org.json.JSONObject(rc.extraData)
                            parsedActivity = VocabularyActivityType.fromName(obj.optString("activityType", "")).name
                            parsedEmoji = obj.optString("pictureEmoji", "✨").ifBlank { "✨" }
                            parsedSynonym = obj.optString("synonym", "")
                            parsedAntonym = obj.optString("antonym", "")
                            parsedScrambleHint = obj.optString("scrambleHint", "")
                        } catch (_: Exception) {}
                    }
                    val idx = currentWm.indexOfFirst {
                        it.id == rc.id || (it.word.isNotBlank() && it.word.equals(rc.titleOrWord, ignoreCase = true) && it.activityType == parsedActivity)
                    }
                    val item = WordMatchChallenge(
                        id = rc.id,
                        word = rc.titleOrWord,
                        definition = rc.hintOrMeaning,
                        category = rc.category.ifBlank { "General" },
                        createdBy = rc.createdBy,
                        activityType = parsedActivity,
                        pictureEmoji = parsedEmoji,
                        synonym = parsedSynonym,
                        antonym = parsedAntonym,
                        distractors = rc.options,
                        scrambleHint = parsedScrambleHint
                    )
                    if (idx >= 0) {
                        currentWm[idx] = item
                    } else {
                        currentWm.add(item)
                    }
                    wmChanged = true
                }
                "VOCAB_MODE_CONFIG" -> {
                    val modeType = VocabularyActivityType.fromName(rc.category.ifBlank { rc.id.removePrefix("vm_mode_") })
                    var parsedQuestions = 10
                    var parsedEnabled = true
                    if (rc.extraData.trim().startsWith("{")) {
                        try {
                            val obj = org.json.JSONObject(rc.extraData)
                            parsedQuestions = obj.optInt("questionsPerRound", 10).coerceIn(1, 30)
                            parsedEnabled = obj.optBoolean("isEnabled", true)
                        } catch (_: Exception) {}
                    }
                    val cfg = VocabularyModeConfig(
                        activityType = modeType,
                        title = rc.titleOrWord.ifBlank { modeType.title },
                        subtitle = rc.hintOrMeaning.ifBlank { modeType.subtitle },
                        xpReward = if (rc.correctIndex > 0) rc.correctIndex.coerceIn(10, 500) else 50,
                        questionsPerRound = parsedQuestions,
                        isEnabled = parsedEnabled
                    )
                    val idx = currentVocabModes.indexOfFirst { it.activityType == modeType }
                    if (idx >= 0) {
                        currentVocabModes[idx] = cfg
                    } else {
                        currentVocabModes.add(cfg)
                    }
                    vocabModeChanged = true
                }
                "MISSING_LETTERS" -> {
                    val idx = currentMl.indexOfFirst { it.id == rc.id || (it.fullWord.isNotBlank() && it.fullWord.equals(rc.titleOrWord, ignoreCase = true) && it.category.equals(rc.category, ignoreCase = true)) }
                    val extraJson = if (rc.extraData.trim().startsWith("{")) {
                        try { org.json.JSONObject(rc.extraData) } catch (_: Exception) { null }
                    } else null
                    val rawIndices = extraJson?.optString("missingIndices", "") ?: rc.extraData
                    val parsedIndices = rawIndices.split(",").mapNotNull { it.trim().toIntOrNull() }
                    val wordLen = rc.titleOrWord.length
                    val indices = if (parsedIndices.isNotEmpty()) {
                        parsedIndices.filter { it in 0 until wordLen }.ifEmpty { if (wordLen > 1) listOf(1) else listOf(0) }
                    } else {
                        if (wordLen > 3) listOf(1, wordLen - 2) else if (wordLen > 1) listOf(1) else listOf(0)
                    }
                    val parsedXp = (extraJson?.optInt("xpReward", 40) ?: 40).coerceIn(0, 50000)
                    val parsedCoins = (extraJson?.optInt("coinReward", 15) ?: 15).coerceIn(0, 50000)
                    val item = MissingLettersChallenge(
                        id = rc.id,
                        fullWord = rc.titleOrWord,
                        hint = rc.hintOrMeaning,
                        missingIndices = indices,
                        category = rc.category.ifBlank { "General" },
                        createdBy = rc.createdBy,
                        xpReward = parsedXp,
                        coinReward = parsedCoins
                    )
                    if (rc.category.isNotBlank()) {
                        addMissingLettersCategory(rc.category)
                    }
                    if (idx >= 0) {
                        currentMl[idx] = item
                    } else {
                        currentMl.add(item)
                    }
                    mlChanged = true
                }
                "LISTEN_CHOOSE" -> {
                    val idx = currentLc.indexOfFirst { it.id == rc.id }
                    val extraJson = if (rc.extraData.trim().startsWith("{")) {
                        try { org.json.JSONObject(rc.extraData) } catch (_: Exception) { null }
                    } else null
                    val parsedXp = (extraJson?.optInt("xpReward", 40) ?: 40).coerceIn(0, 50000)
                    val parsedCoins = (extraJson?.optInt("coinReward", 15) ?: 15).coerceIn(0, 50000)
                    val item = ListenChooseChallenge(
                        id = rc.id,
                        audioScript = rc.titleOrWord,
                        question = rc.hintOrMeaning,
                        options = rc.options,
                        correctIndex = rc.correctIndex,
                        createdBy = rc.createdBy,
                        xpReward = parsedXp,
                        coinReward = parsedCoins
                    )
                    if (idx >= 0) {
                        currentLc[idx] = item
                    } else {
                        currentLc.add(item)
                    }
                    lcChanged = true
                }
                "PRONUNCIATION_BATTLE" -> {
                    val idx = currentPb.indexOfFirst { it.id == rc.id }
                    val extraJson = if (rc.extraData.trim().startsWith("{")) {
                        try { org.json.JSONObject(rc.extraData) } catch (_: Exception) { null }
                    } else null
                    val passingScore = if (extraJson != null && extraJson.has("passingScore")) {
                        extraJson.optInt("passingScore", 80)
                    } else {
                        rc.extraData.toIntOrNull() ?: 80
                    }
                    val parsedXp = (extraJson?.optInt("xpReward", 60) ?: 60).coerceIn(0, 50000)
                    val parsedCoins = (extraJson?.optInt("coinReward", 20) ?: 20).coerceIn(0, 50000)
                    val item = PronunciationBattleChallenge(
                        id = rc.id,
                        challengeSentence = rc.titleOrWord,
                        targetPhonemeFocus = rc.hintOrMeaning,
                        difficulty = rc.category.ifBlank { "Medium" },
                        passingScore = passingScore,
                        createdBy = rc.createdBy,
                        xpReward = parsedXp,
                        coinReward = parsedCoins
                    )
                    if (idx >= 0) {
                        currentPb[idx] = item
                    } else {
                        currentPb.add(item)
                    }
                    pbChanged = true
                }
                "FAST_VOCABULARY_PACK" -> {
                    val idx = currentFvPacks.indexOfFirst { it.id == rc.id }
                    val duration = rc.extraData.toIntOrNull()?.coerceIn(15, 300) ?: 60
                    val pack = FastVocabularyPack(
                        id = rc.id,
                        title = rc.titleOrWord.ifBlank { "Easy" },
                        description = rc.hintOrMeaning.ifBlank { "Think fast & pick the right meaning!" },
                        themeStyle = rc.category.ifBlank { "Easy" },
                        durationSeconds = duration,
                        xpReward = if (rc.correctIndex > 0) rc.correctIndex else 40,
                        createdBy = rc.createdBy
                    )
                    if (idx >= 0) {
                        currentFvPacks[idx] = pack
                    } else {
                        currentFvPacks.add(pack)
                    }
                    fvPackChanged = true
                }
                "FAST_VOCABULARY" -> {
                    val idx = currentFv.indexOfFirst { it.id == rc.id }
                    val resolvedPackId = rc.extraData.ifBlank { "fv_pack_easy" }
                    val item = FastVocabularyChallenge(
                        id = rc.id,
                        word = rc.titleOrWord,
                        prompt = rc.hintOrMeaning,
                        options = rc.options,
                        correctIndex = rc.correctIndex,
                        createdBy = rc.createdBy,
                        packId = resolvedPackId
                    )
                    if (idx >= 0) {
                        currentFv[idx] = item
                    } else {
                        currentFv.add(item)
                    }
                    fvChanged = true
                }
                "GRAMMAR_CHALLENGE_PACK" -> {
                    val idx = currentGcPacks.indexOfFirst { it.id == rc.id }
                    val pack = GrammarChallengePack(
                        id = rc.id,
                        title = rc.titleOrWord.ifBlank { "Grammar Challenge" },
                        description = rc.hintOrMeaning.ifBlank { "Test your grammar skills with fun quizzes!" },
                        themeStyle = rc.category.ifBlank { "Tenses" },
                        xpReward = if (rc.correctIndex > 0) rc.correctIndex else 40,
                        createdBy = rc.createdBy
                    )
                    if (idx >= 0) {
                        currentGcPacks[idx] = pack
                    } else {
                        currentGcPacks.add(pack)
                    }
                    gcPackChanged = true
                }
                "GRAMMAR_CHALLENGE" -> {
                    val resolvedCategory = rc.category.ifBlank { "Grammar" }
                    val resolvedPackId = rc.extraData.takeIf { it.isNotBlank() } ?: inferGrammarPackId(resolvedCategory)
                    val idx = currentGc.indexOfFirst { it.id == rc.id }
                    val item = GrammarChallengeQuestion(
                        id = rc.id,
                        question = rc.titleOrWord,
                        options = rc.options,
                        correctIndex = rc.correctIndex,
                        explanation = rc.hintOrMeaning,
                        category = resolvedCategory,
                        createdBy = rc.createdBy,
                        packId = resolvedPackId
                    )
                    if (idx >= 0) {
                        currentGc[idx] = item
                    } else {
                        currentGc.add(item)
                    }
                    gcChanged = true
                }
                "PICTURE_VOCAB" -> {
                    val idx = currentPv.indexOfFirst { it.id == rc.id || (it.word.isNotBlank() && it.word.equals(rc.titleOrWord, ignoreCase = true)) }
                    val extraJson = if (rc.extraData.trim().startsWith("{")) {
                        try { org.json.JSONObject(rc.extraData) } catch (_: Exception) { null }
                    } else null
                    val parsedPhonetic = extraJson?.optString("phonetic", "")?.ifBlank { null }
                        ?: rc.extraData.takeIf { it.isNotBlank() && !it.trim().startsWith("{") }
                        ?: "/${rc.titleOrWord.lowercase()}/"
                    val parsedXp = (
                        if (extraJson != null && extraJson.has("xpReward")) extraJson.optInt("xpReward", 40)
                        else if (rc.correctIndex > 0) rc.correctIndex
                        else 40
                    ).coerceIn(0, 5000)
                    val parsedCoins = (
                        if (extraJson != null && extraJson.has("coinReward")) extraJson.optInt("coinReward", 15)
                        else 15
                    ).coerceIn(0, 5000)
                    val item = PictureVocabChallenge(
                        id = rc.id,
                        emoji = if (rc.category.isNotBlank() && rc.category != "General") rc.category else "🖼️",
                        word = rc.titleOrWord,
                        phonetic = parsedPhonetic,
                        clue = rc.hintOrMeaning,
                        options = if (rc.options.isNotEmpty()) rc.options else listOf(rc.titleOrWord),
                        createdBy = rc.createdBy,
                        xpReward = parsedXp,
                        coinReward = parsedCoins
                    )
                    if (idx >= 0) {
                        currentPv[idx] = item
                    } else {
                        currentPv.add(item)
                    }
                    pvChanged = true
                }
                "ADVENTURE_WORLD" -> adventureWorldRecords.add(rc)
                "ADVENTURE_LEVEL" -> adventureLevelRecords.add(rc)
                "ADVENTURE_MISSION" -> adventureMissionRecords.add(rc)
                "ADVENTURE_MISSION_TYPE" -> adventureMissionTypeRecords.add(rc)
            }
        }

        for (rc in adventureMissionTypeRecords) {
            val extra = if (rc.extraData.trim().startsWith("{")) {
                try { org.json.JSONObject(rc.extraData) } catch (_: Exception) { null }
            } else null
            val baseTypeName = extra?.optString("baseType", rc.category).orEmpty()
                .ifBlank { AdventureMissionType.QUIZ.name }
            val baseType = try {
                AdventureMissionType.valueOf(baseTypeName)
            } catch (_: Exception) {
                AdventureMissionType.QUIZ
            }
            val displayName = rc.titleOrWord.trim().ifBlank { baseType.displayName }
            val emoji = extra?.optString("emoji", rc.hintOrMeaning).orEmpty()
                .ifBlank { baseType.emoji }
            val isDefault = extra?.optBoolean("isDefault", false) ?: false
            val merged = AdventureMissionTypeConfig(
                id = rc.id,
                displayName = displayName,
                emoji = emoji,
                baseType = baseType,
                isDefault = isDefault
            )
            val idx = currentAdventureMissionTypes.indexOfFirst { it.id == rc.id }
            if (idx >= 0) {
                currentAdventureMissionTypes[idx] = merged
            } else {
                currentAdventureMissionTypes.add(merged)
            }
            adventureMissionTypesChanged = true
        }

        // Merge English Adventure Worlds -> Levels -> Missions in order so parent entities exist first
        val advProgress = _adventureProgress.value
        for (rc in adventureWorldRecords) {
            val extra = if (rc.extraData.trim().startsWith("{")) {
                try { org.json.JSONObject(rc.extraData) } catch (_: Exception) { null }
            } else null
            val idx = currentAdventureWorlds.indexOfFirst { it.id == rc.id }
            val existing = if (idx >= 0) currentAdventureWorlds[idx] else null
            val parsedOrder = extra?.optInt("order", existing?.order ?: (currentAdventureWorlds.size + 1))
                ?: (existing?.order ?: (currentAdventureWorlds.size + 1))
            val parsedEmoji = extra?.optString("emoji", existing?.emoji ?: "🗺️").orEmpty().ifBlank { existing?.emoji ?: "🗺️" }
            val parsedTheme = extra?.optLong("themeColorHex", existing?.themeColorHex ?: 0xFF7C3AEDL)
                ?: (existing?.themeColorHex ?: 0xFF7C3AEDL)
            val parsedStart = extra?.optLong("gradientStartHex", existing?.gradientStartHex ?: 0xFF6366F1L)
                ?: (existing?.gradientStartHex ?: 0xFF6366F1L)
            val parsedEnd = extra?.optLong("gradientEndHex", existing?.gradientEndHex ?: 0xFF9333EAL)
                ?: (existing?.gradientEndHex ?: 0xFF9333EAL)
            val parsedUnlocked = extra?.optBoolean("isUnlocked", rc.correctIndex == 0) ?: (rc.correctIndex == 0)

            val world = AdventureWorld(
                id = rc.id,
                name = rc.titleOrWord.ifBlank { existing?.name ?: "Adventure World" },
                order = parsedOrder,
                description = rc.hintOrMeaning.ifBlank { existing?.description ?: "" },
                tagline = rc.category.ifBlank { existing?.tagline ?: "" },
                emoji = parsedEmoji,
                themeColorHex = parsedTheme,
                gradientStartHex = parsedStart,
                gradientEndHex = parsedEnd,
                requiredTotalStars = rc.correctIndex.coerceAtLeast(0),
                isUnlocked = (existing?.isUnlocked == true) || parsedUnlocked || rc.correctIndex == 0 || (rc.id in advProgress.unlockedWorldIds),
                levels = existing?.levels ?: emptyList()
            )
            if (idx >= 0) {
                currentAdventureWorlds[idx] = world
            } else {
                currentAdventureWorlds.add(world)
            }
            adventureChanged = true
        }

        for (rc in adventureLevelRecords) {
            val extra = if (rc.extraData.trim().startsWith("{")) {
                try { org.json.JSONObject(rc.extraData) } catch (_: Exception) { null }
            } else null
            val resolvedWorldId = extra?.optString("worldId", "").orEmpty()
                .ifBlank { rc.category }
                .ifBlank { currentAdventureWorlds.firstOrNull()?.id ?: "world_vocab" }

            var worldIdx = currentAdventureWorlds.indexOfFirst { it.id == resolvedWorldId }
            if (worldIdx < 0) {
                // Ensure a parent container world exists if a level synced before its world
                val fallbackWorld = AdventureWorld(
                    id = resolvedWorldId,
                    name = "Adventure World",
                    order = currentAdventureWorlds.size + 1,
                    description = "Synced English Adventure World",
                    tagline = "Explore & Master English",
                    emoji = "🗺️",
                    themeColorHex = 0xFF7C3AED,
                    gradientStartHex = 0xFF6366F1,
                    gradientEndHex = 0xFF9333EA,
                    requiredTotalStars = 0,
                    isUnlocked = true,
                    levels = emptyList()
                )
                currentAdventureWorlds.add(fallbackWorld)
                worldIdx = currentAdventureWorlds.lastIndex
            }
            val targetWorld = currentAdventureWorlds[worldIdx]
            val updatedLevels = targetWorld.levels.toMutableList()
            val existingIdx = updatedLevels.indexOfFirst { it.id == rc.id }
            val existingLevel = if (existingIdx >= 0) updatedLevels[existingIdx] else null

            val parsedLevelNum = extra?.optInt("levelNumber", existingLevel?.levelNumber ?: (updatedLevels.size + 1))
                ?: (existingLevel?.levelNumber ?: (updatedLevels.size + 1))
            val parsedEmoji = extra?.optString("iconEmoji", existingLevel?.iconEmoji ?: "⭐").orEmpty().ifBlank { existingLevel?.iconEmoji ?: "⭐" }
            val parsedCoins = extra?.optInt("coinsReward", existingLevel?.coinsReward ?: 30)
                ?: (existingLevel?.coinsReward ?: 30)
            val parsedReqStars = extra?.optInt("requiredStars", existingLevel?.requiredStars ?: 0)
                ?: (existingLevel?.requiredStars ?: 0)
            val parsedUnlocked = extra?.optBoolean("isUnlocked", updatedLevels.isEmpty()) ?: updatedLevels.isEmpty()

            val mergedLevel = AdventureLevel(
                id = rc.id,
                worldId = resolvedWorldId,
                levelNumber = parsedLevelNum,
                title = rc.titleOrWord.ifBlank { existingLevel?.title ?: "Adventure Level" },
                description = rc.hintOrMeaning.ifBlank { existingLevel?.description ?: "" },
                iconEmoji = parsedEmoji,
                missions = existingLevel?.missions ?: emptyList(),
                xpReward = if (rc.correctIndex > 0) rc.correctIndex else (existingLevel?.xpReward ?: 100),
                coinsReward = parsedCoins,
                requiredStars = parsedReqStars,
                isUnlocked = (existingLevel?.isUnlocked == true) || parsedUnlocked || (rc.id in advProgress.completedLevelIds),
                isCompleted = (existingLevel?.isCompleted == true) || (rc.id in advProgress.completedLevelIds),
                starsEarned = maxOf(existingLevel?.starsEarned ?: 0, advProgress.levelStars[rc.id] ?: 0)
            )
            if (existingIdx >= 0) {
                updatedLevels[existingIdx] = mergedLevel
            } else {
                updatedLevels.add(mergedLevel)
            }
            currentAdventureWorlds[worldIdx] = targetWorld.copy(levels = updatedLevels.sortedBy { it.levelNumber })
            adventureChanged = true
        }

        for (rc in adventureMissionRecords) {
            val extra = if (rc.extraData.trim().startsWith("{")) {
                try { org.json.JSONObject(rc.extraData) } catch (_: Exception) { null }
            } else null
            val catParts = rc.category.split("::")
            val resolvedWorldId = extra?.optString("worldId", "").orEmpty()
                .ifBlank { catParts.getOrNull(0).orEmpty() }
            val resolvedLevelId = extra?.optString("levelId", "").orEmpty()
                .ifBlank { catParts.getOrNull(1).orEmpty() }

            if (resolvedLevelId.isBlank()) continue
            var worldIdx = currentAdventureWorlds.indexOfFirst { it.id == resolvedWorldId }
            if (worldIdx < 0) {
                worldIdx = currentAdventureWorlds.indexOfFirst { w -> w.levels.any { it.id == resolvedLevelId } }
            }
            if (worldIdx < 0) continue

            val targetWorld = currentAdventureWorlds[worldIdx]
            val levelIdx = targetWorld.levels.indexOfFirst { it.id == resolvedLevelId }
            if (levelIdx < 0) continue

            val targetLevel = targetWorld.levels[levelIdx]
            val missionTypeName = extra?.optString("missionType", AdventureMissionType.SPEAKING_CHALLENGE.name).orEmpty()
            val missionType = try {
                AdventureMissionType.valueOf(missionTypeName)
            } catch (_: Exception) {
                AdventureMissionType.SPEAKING_CHALLENGE
            }
            val scrambledList = mutableListOf<String>()
            val scrambledJson = extra?.optJSONArray("scrambledWords")
            if (scrambledJson != null) {
                for (j in 0 until scrambledJson.length()) {
                    val s = scrambledJson.optString(j, "")
                    if (s.isNotBlank()) scrambledList.add(s)
                }
            }
            val targetSentence = extra?.optString("targetSentence", "").orEmpty()
            val mergedMission = AdventureMissionHelper.normalizeMission(
                AdventureMission(
                    id = rc.id,
                    levelId = resolvedLevelId,
                    worldId = targetWorld.id,
                    title = rc.titleOrWord.ifBlank { "Adventure Quest" },
                    description = rc.hintOrMeaning,
                    type = missionType,
                    targetSentence = targetSentence,
                    options = rc.options,
                    correctAnswer = extra?.optString("correctAnswer", "").orEmpty(),
                    clue = extra?.optString("clue", "").orEmpty(),
                    xp = extra?.optInt("xp", if (rc.correctIndex > 0) rc.correctIndex else 40) ?: 40,
                    coins = extra?.optInt("coins", 20) ?: 20,
                    scrambledWords = scrambledList,
                    audioPrompt = extra?.optString("audioPrompt", targetSentence).orEmpty().ifBlank { targetSentence },
                    explanation = extra?.optString("explanation", "").orEmpty(),
                    missionTypeId = extra?.optString("missionTypeId", missionType.name).orEmpty().ifBlank { missionType.name },
                    customTypeName = extra?.optString("customTypeName", "").orEmpty(),
                    customTypeEmoji = extra?.optString("customTypeEmoji", "").orEmpty()
                )
            )
            val updatedMissions = targetLevel.missions.toMutableList()
            val existingMissionIdx = updatedMissions.indexOfFirst { it.id == rc.id }
            if (existingMissionIdx >= 0) {
                updatedMissions[existingMissionIdx] = mergedMission
            } else {
                updatedMissions.add(mergedMission)
            }
            val updatedLevels = targetWorld.levels.toMutableList()
            updatedLevels[levelIdx] = targetLevel.copy(missions = updatedMissions)
            currentAdventureWorlds[worldIdx] = targetWorld.copy(levels = updatedLevels)
            adventureChanged = true
        }

        if (sbPackChanged) {
            _sentenceBuilderPacks.value = currentSbPacks
            appPreferences?.saveSentenceBuilderPacks(currentSbPacks)
        }
        if (sbChanged) {
            _sentenceBuilderChallenges.value = currentSb
            appPreferences?.saveSentenceBuilderChallenges(currentSb)
        }
        if (wmChanged) {
            _wordMatchChallenges.value = currentWm
            appPreferences?.saveWordMatchChallenges(currentWm)
        }
        if (vocabModeChanged) {
            _vocabularyModeConfigs.value = currentVocabModes.sortedBy { it.activityType.ordinal }
            appPreferences?.saveVocabularyModeConfigs(_vocabularyModeConfigs.value)
        }
        if (mlChanged) {
            _missingLettersChallenges.value = currentMl
            appPreferences?.saveMissingLettersChallenges(currentMl)
        }
        if (lcChanged) {
            _listenChooseChallenges.value = currentLc
            appPreferences?.saveListenChooseChallenges(currentLc)
        }
        if (pbChanged) {
            _pronunciationBattleChallenges.value = currentPb
            appPreferences?.savePronunciationBattleChallenges(currentPb)
        }
        if (fvPackChanged) {
            _fastVocabularyPacks.value = currentFvPacks
            appPreferences?.saveFastVocabularyPacks(currentFvPacks)
        }
        if (fvChanged) {
            _fastVocabularyChallenges.value = currentFv
            appPreferences?.saveFastVocabularyChallenges(currentFv)
        }
        if (gcPackChanged) {
            _grammarChallengePacks.value = currentGcPacks
            appPreferences?.saveGrammarChallengePacks(currentGcPacks)
        }
        if (gcChanged) {
            _grammarChallenges.value = currentGc
            appPreferences?.saveGrammarChallenges(currentGc)
        }
        if (pvChanged) {
            _pictureVocabChallenges.value = currentPv
            appPreferences?.savePictureVocabChallenges(currentPv)
        }
        if (adventureChanged) {
            val sortedWorlds = currentAdventureWorlds.sortedBy { it.order }
            _adventureWorlds.value = sortedWorlds
            appPreferences?.saveAdventureWorlds(sortedWorlds)
        }
        if (adventureMissionTypesChanged) {
            _adventureMissionTypes.value = currentAdventureMissionTypes
            appPreferences?.saveAdventureMissionTypes(currentAdventureMissionTypes)
        }
    }

    fun mergeRemotePronunciationDrills(remoteDrills: List<PronunciationDrill>) {
        if (remoteDrills.isEmpty()) return
        val current = _pronunciationDrills.value.toMutableList()
        var changed = false
        for (item in remoteDrills) {
            if (isTombstoned(DeletedEntityKeys.pronunciationDrill(item.id))) continue
            val idx = current.indexOfFirst { it.id == item.id || it.wordOrSentence.equals(item.wordOrSentence, ignoreCase = true) }
            if (idx >= 0) {
                current[idx] = item
                changed = true
            } else {
                current.add(item)
                changed = true
            }
        }
        if (changed) {
            _pronunciationDrills.value = current
            appPreferences?.savePronunciationDrills(current)
        }
    }

    fun mergeRemoteSpeakingPrompts(remotePrompts: List<SpeakingPrompt>) {
        if (remotePrompts.isEmpty()) return
        val current = _speakingPrompts.value.toMutableList()
        var changed = false
        for (item in remotePrompts) {
            if (isTombstoned(DeletedEntityKeys.speakingPrompt(item.id))) continue
            val normalizedItem = if (item.weekNumber > 1 && isTombstoned(DeletedEntityKeys.speakingWeek(item.weekNumber))) {
                item.copy(weekNumber = 1)
            } else {
                item
            }
            if (!isTombstoned(DeletedEntityKeys.speakingWeek(normalizedItem.weekNumber))) {
                ensureSpeakingWeekExists(normalizedItem.weekNumber, normalizedItem.createdBy)
            }
            val idx = current.indexOfFirst { it.id == normalizedItem.id || it.title.equals(normalizedItem.title, ignoreCase = true) }
            if (idx >= 0) {
                current[idx] = normalizedItem
                changed = true
            } else {
                current.add(normalizedItem)
                changed = true
            }
        }
        if (changed) {
            _speakingPrompts.value = current
            appPreferences?.saveSpeakingPrompts(current)
        }
    }

    fun mergeRemoteSpeakingWeeks(remoteWeeks: List<SpeakingWeek>) {
        if (remoteWeeks.isEmpty()) return
        val current = _speakingWeeks.value.toMutableList()
        var changed = false
        for (item in remoteWeeks) {
            val cleanNum = item.weekNumber.coerceAtLeast(1)
            if (isTombstoned(DeletedEntityKeys.speakingWeek(cleanNum))) continue
            val normalized = item.copy(weekNumber = cleanNum)
            val idx = current.indexOfFirst { it.weekNumber == cleanNum }
            if (idx >= 0) {
                if (current[idx] != normalized) {
                    current[idx] = normalized
                    changed = true
                }
            } else {
                current.add(normalized)
                changed = true
            }
        }
        if (changed) {
            val sorted = current.sortedBy { it.weekNumber }
            _speakingWeeks.value = sorted
            appPreferences?.saveSpeakingWeeks(sorted)
        }
    }

    fun mergeRemoteExams(
        remoteExams: List<Exam>,
        protectedExamIds: Set<String> = emptySet()
    ) {
        if (remoteExams.isEmpty()) return
        val current = _exams.value.toMutableList()
        var changed = false
        val normProtectedExamIds = protectedExamIds.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        for (item in remoteExams) {
            val cleanId = item.id.trim()
            if (cleanId.isEmpty()) continue
            val normalizedItem = if (cleanId != item.id) item.copy(id = cleanId) else item
            if (isTombstoned(DeletedEntityKeys.exam(cleanId))) continue
            // Match strictly by exam ID (case-insensitive trimmed) so distinct exams with similar/same titles
            // never overwrite each other's ID and orphan existing student submissions.
            val idx = current.indexOfFirst { it.id.trim().equals(cleanId, ignoreCase = true) }
            if (idx >= 0) {
                if (cleanId.lowercase() in normProtectedExamIds) continue
                if (current[idx] != normalizedItem) {
                    current[idx] = normalizedItem
                    changed = true
                }
            } else {
                current.add(normalizedItem)
                changed = true
            }
        }
        if (changed) {
            _exams.value = current
            appPreferences?.saveExams(current)
        }
    }

    fun mergeRemoteExamSubmissions(
        remoteSubmissions: List<ExamSubmission>,
        protectedSubmissionIds: Set<String> = emptySet(),
        protectedStudentIds: Set<String> = emptySet()
    ) {
        if (remoteSubmissions.isEmpty()) return
        val suppressedIds = appPreferences?.getSuppressedDefaultSubmissionIds() ?: emptySet()
        val normProtectedSubIds = protectedSubmissionIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val normProtectedStudentIds = protectedStudentIds.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val current = _examSubmissions.value.toMutableList()
        var changed = false
        for (rawItem in remoteSubmissions) {
            val cleanId = rawItem.id.trim()
            val cleanExamId = rawItem.examId.trim()
            if (cleanId.isEmpty() || cleanExamId.isEmpty()) continue
            val item = if (cleanId != rawItem.id || cleanExamId != rawItem.examId) {
                rawItem.copy(id = cleanId, examId = cleanExamId)
            } else rawItem
            if (item.id in suppressedIds) continue
            val examDeleted = isTombstoned(DeletedEntityKeys.exam(item.examId))
            val studentDeleted = isTombstoned(DeletedEntityKeys.student(item.studentId.trim())) &&
                item.studentId.trim().lowercase() !in normProtectedStudentIds
            if (examDeleted || studentDeleted) continue
            if (item.id in normProtectedSubIds) continue
            val idx = current.indexOfFirst { it.id.trim() == item.id }
            if (idx >= 0) {
                val local = current[idx]
                // Never let a stale PENDING_REVIEW remote copy downgrade a locally GRADED submission
                val localIsNewerGraded = local.gradingStatus == "GRADED" && item.gradingStatus != "GRADED"
                if (!localIsNewerGraded && local != item) {
                    current[idx] = item
                    changed = true
                }
            } else {
                val supersededByProtectedLocal = current.any { local ->
                    val localSubId = local.id.trim()
                    val sameStudent = (local.studentId.isNotBlank() && (
                        local.studentId.trim().equals(item.studentId.trim(), ignoreCase = true) ||
                            (local.studentId.trim().equals("std_001", ignoreCase = true) && item.studentId.trim().equals("stu_alex_1", ignoreCase = true)) ||
                            (local.studentId.trim().equals("stu_alex_1", ignoreCase = true) && item.studentId.trim().equals("std_001", ignoreCase = true))
                        )) || (local.studentName.isNotBlank() && local.studentName.trim().equals(item.studentName.trim(), ignoreCase = true))
                    localSubId in normProtectedSubIds &&
                        local.examId.trim().equals(item.examId, ignoreCase = true) &&
                        sameStudent
                }
                if (!supersededByProtectedLocal) {
                    current.add(item)
                    changed = true
                }
            }
        }
        if (changed) {
            _examSubmissions.value = current
            appPreferences?.saveExamSubmissions(current)
        }
    }

    // =========================================================================
    // ENGLISH ADVENTURE PROGRESSION, REWARDS & ADMIN/TEACHER OPERATIONS
    // =========================================================================

    fun completeAdventureMission(
        worldId: String,
        levelId: String,
        missionId: String,
        scorePercent: Int
    ): Pair<Int, Boolean> { // returns Pair(starsEarned, isLevelCompleted)
        val stars = when {
            scorePercent >= 85 -> 3
            scorePercent >= 65 -> 2
            else -> 1
        }

        val currentProgress = _adventureProgress.value
        val newCompletedMissions = currentProgress.completedMissionIds + missionId

        // Find world and level
        var levelJustCompleted = false
        val worlds = _adventureWorlds.value.map { world ->
            if (world.id == worldId) {
                val updatedLevels = world.levels.mapIndexed { idx, lvl ->
                    if (lvl.id == levelId) {
                        val allMissionsDone = lvl.missions.all { it.id in newCompletedMissions }
                        val prevStars = currentProgress.levelStars[levelId] ?: 0
                        val finalStars = maxOf(prevStars, stars)
                        if (allMissionsDone) levelJustCompleted = true
                        lvl.copy(
                            isCompleted = allMissionsDone || lvl.isCompleted,
                            starsEarned = finalStars
                        )
                    } else {
                        lvl
                    }
                }

                // If level is completed, unlock next level in this world
                val finalizedLevels = updatedLevels.mapIndexed { idx, lvl ->
                    if (idx > 0 && updatedLevels[idx - 1].isCompleted) {
                        lvl.copy(isUnlocked = true)
                    } else {
                        lvl
                    }
                }
                world.copy(levels = finalizedLevels)
            } else {
                world
            }
        }

        // Calculate new stars map
        val currentStarsMap = currentProgress.levelStars.toMutableMap()
        val prevStarsForLevel = currentStarsMap[levelId] ?: 0
        currentStarsMap[levelId] = maxOf(prevStarsForLevel, stars)
        val newTotalStars = currentStarsMap.values.sum()

        // Unlock next worlds based on required total stars
        val unlockedWorlds = worlds.map { world ->
            if (newTotalStars >= world.requiredTotalStars) {
                val levelsWithFirstUnlocked = world.levels.mapIndexed { idx, lvl ->
                    if (idx == 0) lvl.copy(isUnlocked = true) else lvl
                }
                world.copy(isUnlocked = true, levels = levelsWithFirstUnlocked)
            } else {
                world
            }
        }
        _adventureWorlds.value = unlockedWorlds

        // Credit XP and Coins
        val earnedXp = 40 + (stars * 10)
        val earnedCoins = 20 + (stars * 5)
        addRewards(earnedXp, earnedCoins)

        val completedLevelIds = currentProgress.completedLevelIds.toMutableSet()
        if (levelJustCompleted) {
            completedLevelIds.add(levelId)
        }

        val unlockedWorldIds = unlockedWorlds.filter { it.isUnlocked }.map { it.id }.toSet()

        // Unlock Badges
        val updatedBadges = _adventureBadges.value.map { badge ->
            when (badge.id) {
                "b_island" -> badge.copy(isUnlocked = newTotalStars >= 3)
                "b_knight" -> badge.copy(isUnlocked = newTotalStars >= 8)
                "b_listener" -> badge.copy(isUnlocked = newTotalStars >= 14)
                "b_orator" -> badge.copy(isUnlocked = newTotalStars >= 20)
                "b_monarch" -> badge.copy(isUnlocked = newTotalStars >= 25)
                else -> badge
            }
        }
        _adventureBadges.value = updatedBadges

        // Update progress state
        val updatedProgress = currentProgress.copy(
            completedMissionIds = newCompletedMissions,
            completedLevelIds = completedLevelIds,
            unlockedWorldIds = unlockedWorldIds,
            levelStars = currentStarsMap,
            totalStars = newTotalStars,
            totalCoins = currentProgress.totalCoins + earnedCoins,
            totalXp = currentProgress.totalXp + earnedXp
        )
        _adventureProgress.value = updatedProgress
        saveAdventureStateToPreferences()
        refreshAchievementBadges()

        // Update current user in leaderboard
        _adventureLeaderboard.update { list ->
            list.map { entry ->
                if (entry.isCurrentUser) {
                    val highestWorld = unlockedWorlds.lastOrNull { it.isUnlocked }?.name ?: "Vocabulary Island"
                    entry.copy(
                        totalStars = newTotalStars,
                        coins = entry.coins + earnedCoins,
                        xp = entry.xp + earnedXp,
                        currentWorld = highestWorld
                    )
                } else {
                    entry
                }
            }.sortedByDescending { it.totalStars }
                .mapIndexed { index, entry -> entry.copy(rank = index + 1) }
        }

        return Pair(stars, levelJustCompleted)
    }

    fun saveAdventureStateToPreferences() {
        appPreferences?.saveAdventureProgress(_adventureProgress.value)
        appPreferences?.saveAdventureWorlds(_adventureWorlds.value)
    }

    fun addAdventureRewards(xp: Int, coins: Int) {
        _adventureProgress.update { curr ->
            curr.copy(
                totalCoins = curr.totalCoins + coins,
                totalXp = curr.totalXp + xp
            )
        }
        saveAdventureStateToPreferences()
    }

    fun isAdventureWorldTasksCompleted(
        world: AdventureWorld,
        progress: AdventureProgress = _adventureProgress.value
    ): Boolean {
        if (world.levels.isEmpty()) return false
        return world.levels.all { lvl ->
            lvl.isCompleted ||
                (progress.levelStars[lvl.id] ?: 0) > 0 ||
                progress.completedLevelIds.contains(lvl.id)
        }
    }

    fun getWorldTaskCompletionCounts(
        world: AdventureWorld,
        progress: AdventureProgress = _adventureProgress.value
    ): Pair<Int, Int> {
        val completed = world.levels.count { lvl ->
            lvl.isCompleted ||
                (progress.levelStars[lvl.id] ?: 0) > 0 ||
                progress.completedLevelIds.contains(lvl.id)
        }
        return completed to world.levels.size
    }

    fun claimAdventureChest(worldId: String, xp: Int, coins: Int): Boolean {
        val curr = _adventureProgress.value
        if (curr.claimedChestWorldIds.contains(worldId)) {
            return false // Already claimed for this world
        }
        val world = _adventureWorlds.value.firstOrNull { it.id == worldId }
        if (world == null || !isAdventureWorldTasksCompleted(world, curr)) {
            return false // Student must complete all tasks in this world before claiming treasure loot
        }
        var actuallyClaimed = false
        _adventureProgress.update { current ->
            val currentWorld = _adventureWorlds.value.firstOrNull { it.id == worldId }
            if (current.claimedChestWorldIds.contains(worldId) ||
                currentWorld == null ||
                !isAdventureWorldTasksCompleted(currentWorld, current)
            ) {
                current
            } else {
                actuallyClaimed = true
                current.copy(
                    claimedChestWorldIds = current.claimedChestWorldIds + worldId,
                    totalCoins = current.totalCoins + coins,
                    totalXp = current.totalXp + xp
                )
            }
        }
        if (actuallyClaimed) {
            saveAdventureStateToPreferences()
        }
        return actuallyClaimed
    }

    // Admin World Management
    fun addAdventureWorld(
        name: String,
        description: String,
        tagline: String,
        emoji: String,
        requiredStars: Int
    ): AdventureWorld {
        val newWorld = AdventureWorld(
            id = "world_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            order = _adventureWorlds.value.size + 1,
            description = description.trim(),
            tagline = tagline.trim(),
            emoji = emoji.ifBlank { "🗺️" },
            themeColorHex = 0xFF7C3AED,
            gradientStartHex = 0xFF6366F1,
            gradientEndHex = 0xFF9333EA,
            requiredTotalStars = requiredStars,
            isUnlocked = requiredStars == 0,
            levels = emptyList()
        )
        _adventureWorlds.update { it + newWorld }
        saveAdventureStateToPreferences()
        return newWorld
    }

    fun updateAdventureWorld(updated: AdventureWorld) {
        _adventureWorlds.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
        saveAdventureStateToPreferences()
    }

    fun deleteAdventureWorld(worldId: String): List<String> {
        val existing = _adventureWorlds.value.firstOrNull { it.id == worldId }
        val removedIds = buildList {
            if (existing != null) {
                add(existing.id)
                existing.levels.forEach { lvl ->
                    add(lvl.id)
                    lvl.missions.forEach { m -> add(m.id) }
                }
            } else {
                add(worldId)
            }
        }
        _adventureWorlds.update { list ->
            list.filterNot { it.id == worldId }
        }
        saveAdventureStateToPreferences()
        return removedIds
    }

    // Admin Level Management
    fun addAdventureLevel(
        worldId: String,
        title: String,
        description: String,
        emoji: String,
        xpReward: Int,
        coinsReward: Int
    ): AdventureLevel? {
        val world = _adventureWorlds.value.find { it.id == worldId } ?: return null
        val levelNum = world.levels.size + 1
        val levelId = "lvl_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"

        val defaultMissions = listOf(
            AdventureMission(
                id = "m_${levelId}_1",
                levelId = levelId,
                worldId = worldId,
                title = "$title Speaking Quest",
                description = "Speak this English sentence clearly to master $title.",
                type = AdventureMissionType.SPEAKING_CHALLENGE,
                targetSentence = "I am excited to explore $title and master English speaking.",
                audioPrompt = "I am excited to explore $title and master English speaking.",
                correctAnswer = "I am excited to explore $title and master English speaking.",
                xp = (xpReward / 2).coerceAtLeast(20),
                coins = (coinsReward / 2).coerceAtLeast(10)
            ),
            AdventureMission(
                id = "m_${levelId}_2",
                levelId = levelId,
                worldId = worldId,
                title = "$title Vocabulary Quiz",
                description = "Choose the best synonym or meaning for $title.",
                type = AdventureMissionType.QUIZ,
                options = listOf("Fluent and confident", "Hesitant", "Silent", "Unprepared"),
                correctAnswer = "Fluent and confident",
                explanation = "Practicing spoken English adventure quests helps you speak fluently and confidently.",
                xp = (xpReward / 2).coerceAtLeast(20),
                coins = (coinsReward / 2).coerceAtLeast(10)
            )
        )

        val newLevel = AdventureLevel(
            id = levelId,
            worldId = worldId,
            levelNumber = levelNum,
            title = title.trim(),
            description = description.trim(),
            iconEmoji = emoji.ifBlank { "⭐" },
            xpReward = xpReward,
            coinsReward = coinsReward,
            isUnlocked = world.levels.isEmpty() || world.levels.all { it.isCompleted },
            missions = defaultMissions
        )
        _adventureWorlds.update { list ->
            list.map { w ->
                if (w.id == worldId) {
                    w.copy(levels = w.levels + newLevel)
                } else w
            }
        }
        saveAdventureStateToPreferences()
        return newLevel
    }

    fun addAdventureLevelsBatch(
        worldId: String,
        rows: List<com.example.util.ParsedGameImportRow.EnglishAdventureRow>
    ): List<AdventureLevel> {
        if (rows.isEmpty()) return emptyList()
        val world = _adventureWorlds.value.find { it.id == worldId } ?: return emptyList()
        val timestamp = System.currentTimeMillis()
        val batchNonce = java.util.UUID.randomUUID().toString().take(6)
        val startLevelNum = world.levels.size + 1
        val canUnlockFirst = world.levels.isEmpty() || world.levels.all { it.isCompleted }

        val newLevels = rows.mapIndexedNotNull { index, row ->
            val cleanTitle = row.title.trim()
            if (cleanTitle.isBlank()) return@mapIndexedNotNull null
            val levelId = "lvl_${timestamp}_${batchNonce}_$index"
            val coinsReward = (row.xp / 2).coerceAtLeast(20)
            val baseMissions = mutableListOf(
                AdventureMission(
                    id = "m_${levelId}_1",
                    levelId = levelId,
                    worldId = worldId,
                    title = "$cleanTitle Speaking Quest",
                    description = "Speak this English sentence clearly to master $cleanTitle.",
                    type = AdventureMissionType.SPEAKING_CHALLENGE,
                    targetSentence = "I am excited to explore $cleanTitle and master English speaking.",
                    audioPrompt = "I am excited to explore $cleanTitle and master English speaking.",
                    correctAnswer = "I am excited to explore $cleanTitle and master English speaking.",
                    xp = (row.xp / 2).coerceAtLeast(20),
                    coins = (coinsReward / 2).coerceAtLeast(10)
                ),
                AdventureMission(
                    id = "m_${levelId}_2",
                    levelId = levelId,
                    worldId = worldId,
                    title = "$cleanTitle Vocabulary Quiz",
                    description = "Choose the best synonym or meaning for $cleanTitle.",
                    type = AdventureMissionType.QUIZ,
                    options = listOf("Fluent and confident", "Hesitant", "Silent", "Unprepared"),
                    correctAnswer = "Fluent and confident",
                    explanation = "Practicing spoken English adventure quests helps you speak fluently and confidently.",
                    xp = (row.xp / 2).coerceAtLeast(20),
                    coins = (coinsReward / 2).coerceAtLeast(10)
                )
            )
            if (row.targetSentence.isNotBlank()) {
                val sentence = row.targetSentence.trim()
                baseMissions.add(
                    AdventureMission(
                        id = "m_${levelId}_3",
                        levelId = levelId,
                        worldId = worldId,
                        title = "$cleanTitle Speaking Challenge",
                        description = "Speak this sentence with clear pronunciation.",
                        type = AdventureMissionType.SPEAKING_CHALLENGE,
                        targetSentence = sentence,
                        audioPrompt = sentence,
                        correctAnswer = sentence,
                        clue = "Listen closely and enunciate clearly.",
                        xp = (row.xp / 2).coerceAtLeast(20),
                        coins = 20
                    )
                )
            }
            AdventureLevel(
                id = levelId,
                worldId = worldId,
                levelNumber = startLevelNum + index,
                title = cleanTitle,
                description = row.description.trim(),
                iconEmoji = row.emoji.ifBlank { "⭐" },
                xpReward = row.xp,
                coinsReward = coinsReward,
                isUnlocked = index == 0 && canUnlockFirst,
                missions = baseMissions
            )
        }

        if (newLevels.isNotEmpty()) {
            _adventureWorlds.update { list ->
                list.map { w ->
                    if (w.id == worldId) w.copy(levels = w.levels + newLevels) else w
                }
            }
            saveAdventureStateToPreferences()
        }
        return newLevels
    }

    fun ensureLevelHasMissions(worldId: String, levelId: String, title: String): List<AdventureMission> {
        val world = _adventureWorlds.value.find { it.id == worldId }
        val lvl = world?.levels?.find { it.id == levelId }
        if (lvl != null && lvl.missions.isNotEmpty()) return lvl.missions

        val defaultMissions = listOf(
            AdventureMission(
                id = "m_${levelId}_1",
                levelId = levelId,
                worldId = worldId,
                title = "$title Speaking Quest",
                description = "Speak this English sentence clearly to master $title.",
                type = AdventureMissionType.SPEAKING_CHALLENGE,
                targetSentence = "I am excited to explore $title and master English speaking.",
                audioPrompt = "I am excited to explore $title and master English speaking.",
                correctAnswer = "I am excited to explore $title and master English speaking.",
                xp = 35,
                coins = 15
            ),
            AdventureMission(
                id = "m_${levelId}_2",
                levelId = levelId,
                worldId = worldId,
                title = "$title Vocabulary Quiz",
                description = "Choose the best synonym or meaning for $title.",
                type = AdventureMissionType.QUIZ,
                options = listOf("Fluent and confident", "Hesitant", "Silent", "Unprepared"),
                correctAnswer = "Fluent and confident",
                explanation = "Practicing spoken English adventure quests helps you speak fluently and confidently.",
                xp = 35,
                coins = 15
            )
        )
        _adventureWorlds.update { list ->
            list.map { w ->
                if (w.id == worldId) {
                    w.copy(levels = w.levels.map { l ->
                        if (l.id == levelId) l.copy(missions = defaultMissions) else l
                    })
                } else w
            }
        }
        saveAdventureStateToPreferences()
        return defaultMissions
    }

    fun deleteAdventureLevel(worldId: String, levelId: String): List<String> {
        val targetLevel = _adventureWorlds.value
            .firstOrNull { it.id == worldId }
            ?.levels
            ?.firstOrNull { it.id == levelId }
        val removedIds = buildList {
            add(levelId)
            targetLevel?.missions?.forEach { add(it.id) }
        }
        _adventureWorlds.update { list ->
            list.map { w ->
                if (w.id == worldId) {
                    w.copy(levels = w.levels.filterNot { it.id == levelId })
                } else w
            }
        }
        saveAdventureStateToPreferences()
        return removedIds
    }

    // Admin Mission Type Management (Add / Edit / Delete)
    fun addAdventureMissionType(
        displayName: String,
        emoji: String,
        baseType: AdventureMissionType
    ): AdventureMissionTypeConfig {
        val cleanName = displayName.trim().ifBlank { baseType.displayName }
        val cleanEmoji = emoji.trim().ifBlank { baseType.emoji }
        val created = AdventureMissionTypeConfig(
            id = "mt_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}",
            displayName = cleanName,
            emoji = cleanEmoji,
            baseType = baseType,
            isDefault = false
        )
        _adventureMissionTypes.update { it + created }
        appPreferences?.saveAdventureMissionTypes(_adventureMissionTypes.value)
        return created
    }

    fun updateAdventureMissionType(
        id: String,
        displayName: String,
        emoji: String,
        baseType: AdventureMissionType
    ): AdventureMissionTypeConfig? {
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) return null
        val cleanEmoji = emoji.trim().ifBlank { baseType.emoji }
        var updatedConfig: AdventureMissionTypeConfig? = null

        _adventureMissionTypes.update { list ->
            list.map { item ->
                if (item.id == id) {
                    item.copy(
                        displayName = cleanName,
                        emoji = cleanEmoji,
                        baseType = baseType
                    ).also { updatedConfig = it }
                } else {
                    item
                }
            }
        }

        if (updatedConfig != null) {
            appPreferences?.saveAdventureMissionTypes(_adventureMissionTypes.value)
            var worldsUpdated = false
            _adventureWorlds.update { worlds ->
                worlds.map { world ->
                    world.copy(
                        levels = world.levels.map { level ->
                            level.copy(
                                missions = level.missions.map { mission ->
                                    if (mission.missionTypeId == id) {
                                        worldsUpdated = true
                                        AdventureMissionHelper.normalizeMission(
                                            mission.copy(
                                                type = baseType,
                                                customTypeName = cleanName,
                                                customTypeEmoji = cleanEmoji
                                            )
                                        )
                                    } else {
                                        mission
                                    }
                                }
                            )
                        }
                    )
                }
            }
            if (worldsUpdated) {
                saveAdventureStateToPreferences()
            }
        }
        return updatedConfig
    }

    fun deleteAdventureMissionType(id: String): Boolean {
        val current = _adventureMissionTypes.value
        if (current.size <= 1) return false
        val remaining = current.filterNot { it.id == id }
        if (remaining.size == current.size) return false
        _adventureMissionTypes.value = remaining
        appPreferences?.saveAdventureMissionTypes(remaining)
        return true
    }

    fun resetAdventureMissionTypesToDefault() {
        val defaults = defaultAdventureMissionTypes()
        _adventureMissionTypes.value = defaults
        appPreferences?.saveAdventureMissionTypes(defaults)
    }

    // Admin Mission Management
    fun addAdventureMission(
        worldId: String,
        levelId: String,
        title: String,
        description: String,
        type: AdventureMissionType,
        targetSentence: String,
        options: List<String>,
        correctAnswer: String,
        clue: String,
        xp: Int,
        coins: Int,
        missionTypeId: String = type.name,
        customTypeName: String = "",
        customTypeEmoji: String = ""
    ): AdventureMission? {
        val matchedConfig = _adventureMissionTypes.value.firstOrNull { it.id == missionTypeId }
        val resolvedTypeName = customTypeName.trim().ifBlank { matchedConfig?.displayName ?: type.displayName }
        val resolvedTypeEmoji = customTypeEmoji.trim().ifBlank { matchedConfig?.emoji ?: type.emoji }
        val newMission = AdventureMissionHelper.normalizeMission(
            AdventureMission(
                id = "m_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}",
                levelId = levelId,
                worldId = worldId,
                title = title.trim(),
                description = description.trim(),
                type = type,
                targetSentence = targetSentence.trim(),
                options = options.filter { it.isNotBlank() },
                correctAnswer = correctAnswer.trim(),
                clue = clue.trim(),
                xp = xp,
                coins = coins,
                audioPrompt = targetSentence.trim(),
                missionTypeId = missionTypeId.ifBlank { type.name },
                customTypeName = resolvedTypeName,
                customTypeEmoji = resolvedTypeEmoji
            )
        )

        _adventureWorlds.update { list ->
            list.map { w ->
                if (w.id == worldId) {
                    w.copy(
                        levels = w.levels.map { lvl ->
                            if (lvl.id == levelId) {
                                lvl.copy(missions = lvl.missions + newMission)
                            } else lvl
                        }
                    )
                } else w
            }
        }
        saveAdventureStateToPreferences()
        return newMission
    }

    fun deleteAdventureMission(worldId: String, levelId: String, missionId: String) {
        _adventureWorlds.update { list ->
            list.map { w ->
                if (w.id == worldId) {
                    w.copy(
                        levels = w.levels.map { lvl ->
                            if (lvl.id == levelId) {
                                lvl.copy(missions = lvl.missions.filterNot { it.id == missionId })
                            } else lvl
                        }
                    )
                } else w
            }
        }
        saveAdventureStateToPreferences()
    }

    fun updateAdventureLevel(
        worldId: String,
        levelId: String,
        title: String,
        description: String,
        emoji: String,
        xpReward: Int,
        coinsReward: Int
    ) {
        _adventureWorlds.update { list ->
            list.map { w ->
                if (w.id == worldId) {
                    w.copy(
                        levels = w.levels.map { lvl ->
                            if (lvl.id == levelId) {
                                lvl.copy(
                                    title = title.trim(),
                                    description = description.trim(),
                                    iconEmoji = emoji.ifBlank { lvl.iconEmoji },
                                    xpReward = xpReward,
                                    coinsReward = coinsReward
                                )
                            } else lvl
                        }
                    )
                } else w
            }
        }
        saveAdventureStateToPreferences()
    }

    fun updateAdventureMission(
        worldId: String,
        levelId: String,
        missionId: String,
        title: String,
        description: String,
        type: AdventureMissionType,
        targetSentence: String,
        options: List<String>,
        correctAnswer: String,
        clue: String,
        xp: Int,
        coins: Int,
        missionTypeId: String = type.name,
        customTypeName: String = "",
        customTypeEmoji: String = ""
    ) {
        val matchedConfig = _adventureMissionTypes.value.firstOrNull { it.id == missionTypeId }
        val resolvedTypeName = customTypeName.trim().ifBlank { matchedConfig?.displayName ?: type.displayName }
        val resolvedTypeEmoji = customTypeEmoji.trim().ifBlank { matchedConfig?.emoji ?: type.emoji }
        _adventureWorlds.update { list ->
            list.map { w ->
                if (w.id == worldId) {
                    w.copy(
                        levels = w.levels.map { lvl ->
                            if (lvl.id == levelId) {
                                lvl.copy(
                                    missions = lvl.missions.map { m ->
                                        if (m.id == missionId) {
                                            AdventureMissionHelper.normalizeMission(
                                                m.copy(
                                                    title = title.trim(),
                                                    description = description.trim(),
                                                    type = type,
                                                    targetSentence = targetSentence.trim(),
                                                    audioPrompt = targetSentence.trim(),
                                                    options = options.filter { it.isNotBlank() },
                                                    correctAnswer = correctAnswer.trim(),
                                                    clue = clue.trim(),
                                                    xp = xp,
                                                    coins = coins,
                                                    scrambledWords = emptyList(),
                                                    missionTypeId = missionTypeId.ifBlank { type.name },
                                                    customTypeName = resolvedTypeName,
                                                    customTypeEmoji = resolvedTypeEmoji
                                                )
                                            )
                                        } else m
                                    }
                                )
                            } else lvl
                        }
                    )
                } else w
            }
        }
        saveAdventureStateToPreferences()
    }

    fun resetAdventureWorldsToDefault() {
        _adventureWorlds.value = AdventureDataDefaults.createDefaultWorlds()
        saveAdventureStateToPreferences()
    }

    // Teacher Student Adventure Monitoring Reports
    fun getTeacherAdventureReports(): List<StudentAdventureProgressSummary> {
        val students = _adminStudents.value
        val worlds = _adventureWorlds.value
        val totalLevels = worlds.sumOf { it.levels.size }

        return students.mapIndexed { idx, s ->
            val isActiveAdv = s.id == _adventureProgress.value.studentId
            val isResetStarter = s.xpPoints == 0 && s.streakDays == 0 && (!isActiveAdv || _adventureProgress.value.completedLevelIds.isEmpty())
            val compLevels = if (isResetStarter) {
                0
            } else if (isActiveAdv) {
                _adventureProgress.value.completedLevelIds.size
            } else {
                when (idx) {
                    0 -> 3 // Alex Morgan
                    1 -> 2
                    2 -> 2
                    3 -> 1
                    else -> 0
                }
            }
            val stars = if (isResetStarter) {
                0
            } else if (isActiveAdv) {
                _adventureProgress.value.totalStars
            } else {
                when (idx) {
                    0 -> _adventureProgress.value.totalStars.coerceAtLeast(8)
                    1 -> 5
                    2 -> 6
                    3 -> 3
                    else -> 1
                }
            }
            val worldName = if (isResetStarter) {
                "Vocabulary Island"
            } else {
                when (idx) {
                    0 -> "Speaking City"
                    1 -> "Grammar Kingdom"
                    2 -> "Listening Forest"
                    3 -> "Vocabulary Island"
                    else -> "Vocabulary Island"
                }
            }
            StudentAdventureProgressSummary(
                studentId = s.id,
                studentName = s.name,
                avatar = s.avatarEmoji,
                className = s.batch,
                currentWorld = worldName,
                completedLevelsCount = compLevels,
                totalLevelsCount = totalLevels,
                totalStars = stars,
                coinsEarned = if (isResetStarter) 0 else s.xpPoints / 4,
                xpEarned = s.xpPoints,
                lastActiveMission = if (compLevels > 0) "Level $compLevels Completed" else "Just Began",
                completionPercent = if (totalLevels > 0) compLevels.toFloat() / totalLevels else 0f
            )
        }
    }
}


