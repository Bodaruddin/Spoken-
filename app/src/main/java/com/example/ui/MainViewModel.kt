package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.LinguaQuestRepository
import com.example.service.EvaluationEngine
import com.example.service.SpeechRecognizerManager
import com.example.service.SpeechState
import com.example.service.TtsManager
import com.example.service.PhoneticsAiEngine
import com.example.service.PhoneticSearchResult
import com.example.service.GeminiSpeechEvaluator
import com.example.service.HumanConversationEngine
import com.example.util.DeletedEntityKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class StudentTab(val label: String, val iconEmoji: String) {
    HOME("Home", "🏠"),
    EXAMS("Exams", "📝"),
    PRACTICE("Speaking", "🎙️"),
    NOVA_AI("Nova AI", "✨"),
    GAMES("Games", "🎮"),
    LEADERBOARD("Ranks", "🏆"),
    PROFILE("Profile", "👤")
}

enum class TeacherTab(val label: String, val iconEmoji: String) {
    DASHBOARD("Overview", "📊"),
    STUDENTS("Students", "👥"),
    GAMES("Games Hub", "🎮"),
    SPEAKING_REVIEW("Speaking & Review", "🎙️"),
    EXAMS("Exams", "📝")
}

enum class AdminTab(val label: String, val iconEmoji: String) {
    DASHBOARD("Dashboard", "📈"),
    STUDENTS("Students", "🎓"),
    GAMES("Games Hub", "🎮"),
    TEACHERS("Faculty", "👨‍🏫"),
    CURRICULUM("Courses & AI", "📚")
}

enum class TeacherSpeakingSection(val title: String, val emoji: String) {
    SUBMISSIONS("Student Recordings", "🎧"),
    MANAGE_SPEAKING("AI Speaking Prompts", "🎙️"),
    MANAGE_PHONETICS("Phonetics & Drills", "🎯"),
    ADVENTURE_WORLDS("English Adventure", "🗺️")
}

enum class AdminSpeakingSection(val title: String, val emoji: String) {
    SPEAKING_PROMPTS("AI Speaking Prompts", "🎙️"),
    PHONETICS_DRILLS("Phonetics & Drills", "🎯"),
    ADVENTURE_WORLDS("English Adventure Worlds", "🗺️")
}

enum class SpeakingSubTab {
    TOPICS_ROADMAP,
    AI_PARTNER,
    DAILY_CHALLENGE,
    VOCABULARY,
    ENGLISH_ADVENTURE,
    PRONUNCIATION_COACH,
    PICTURE_DESCRIPTION
}

enum class ActiveGameType(val title: String, val desc: String, val emoji: String) {
    WORD_MATCH("Vocabulary Challenge", "Picture Match, Meanings, Synonyms, Opposites, Antonyms & Scramble", "🧩"),
    MISSING_LETTERS("Missing Letters", "Complete the word spelling correctly", "🔤"),
    SENTENCE_BUILDER("Sentence Builder", "Arrange words into grammatical syntax", "🏗️"),
    LISTEN_CHOOSE("Listen & Choose", "Listen to audio speech & select answer", "🎧"),
    PRONUNCIATION_BATTLE("Pronunciation Battle", "Speak with high phoneme accuracy", "⚔️"),
    PICTURE_VOCAB("Picture Vocabulary", "Identify everyday objects & actions", "🖼️"),
    GRAMMAR_CHALLENGE("Grammar Challenge", "Rapid-fire tenses and prepositions quiz", "⚡"),
    FAST_VOCABULARY("Fast Vocabulary", "30-second rapid word recognition blitz", "⏱️"),
    SPEAK_30_SECONDS("Speak 30s", "Impromptu speaking on a surprise topic", "🗣️"),
    STORY_BUILDER("Story Builder", "Construct a spoken story with target keywords", "📖"),
    CONVERSATION_CHALLENGE("Dialogue Challenge", "Complete the missing conversational reply", "💬"),
    SPELLING_CHALLENGE("Spelling Challenge", "Listen to the word and spell it right", "✍️")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val appPreferences = com.example.data.local.AppPreferences(application)
    val repository = LinguaQuestRepository(appPreferences)
    val ttsManager = TtsManager(application)
    val speechManager = SpeechRecognizerManager(application)
    val supabaseService = com.example.data.remote.SupabaseService()

    private val _supabaseStatus = MutableStateFlow<com.example.data.remote.SupabaseConnectionState>(
        if (supabaseService.isConfigured())
            com.example.data.remote.SupabaseConnectionState.Connected(supabaseService.supabaseUrl, "Connected to Supabase PostgreSQL database")
        else
            com.example.data.remote.SupabaseConnectionState.Disconnected
    )
    val supabaseStatus: StateFlow<com.example.data.remote.SupabaseConnectionState> = _supabaseStatus.asStateFlow()

    val novaVoicePersona: StateFlow<com.example.service.NovaVoicePersona> = ttsManager.voicePersona
    val voiceSpeedPreset: StateFlow<com.example.service.VoiceSpeedPreset> = ttsManager.voiceSpeedPreset
    val activeVoiceLabel: StateFlow<String> = ttsManager.activeVoiceLabel
    val cloudHumanVoiceEnabled: StateFlow<Boolean> = ttsManager.cloudHumanVoiceEnabled

    private val _selectedStudentAvatarId = MutableStateFlow<String?>(null)
    val selectedStudentAvatarId: StateFlow<String?> = _selectedStudentAvatarId.asStateFlow()

    private val _studentAvatarsById = MutableStateFlow<Map<String, String>>(appPreferences.getAllStudentAvatarIds())
    val studentAvatarsById: StateFlow<Map<String, String>> = _studentAvatarsById.asStateFlow()

    private val _unlockedStudentAvatarIds = MutableStateFlow<Set<String>>(emptySet())
    val unlockedStudentAvatarIds: StateFlow<Set<String>> = _unlockedStudentAvatarIds.asStateFlow()

    data class AvatarPurchaseEvent(
        val avatarId: String,
        val pricePaid: Int,
        val remainingPoints: Int,
        val isFreeClaim: Boolean,
        val timestampMillis: Long = System.currentTimeMillis()
    )

    sealed class AvatarBuyResult {
        data class Success(val remainingPoints: Int) : AvatarBuyResult()
        data object AlreadyOwned : AvatarBuyResult()
        data class InsufficientPoints(val neededMore: Int) : AvatarBuyResult()
    }

    private val _avatarPurchaseEvent = MutableStateFlow<AvatarPurchaseEvent?>(null)
    val avatarPurchaseEvent: StateFlow<AvatarPurchaseEvent?> = _avatarPurchaseEvent.asStateFlow()
    fun dismissAvatarPurchaseEvent() {
        _avatarPurchaseEvent.value = null
    }

    private val pendingAvatarSyncIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val _pendingVocabularySyncCount = MutableStateFlow(0)
    val pendingVocabularySyncCount: StateFlow<Int> = _pendingVocabularySyncCount.asStateFlow()

    private val _isSyncingVocabulary = MutableStateFlow(false)
    val isSyncingVocabulary: StateFlow<Boolean> = _isSyncingVocabulary.asStateFlow()

    private val pendingVocabSyncMutex = Mutex()
    private val cloudSyncMutex = Mutex()
    private val examSyncMutex = Mutex()
    private val submissionUploadMutex = Mutex()
    @Volatile
    private var lastCloudSyncMillis: Long = 0L
    @Volatile
    private var lastGameChallengesFetchMillis: Long = 0L
    @Volatile
    private var lastExamsFetchMillis: Long = 0L
    @Volatile
    private var lastForceLogoutCheckMillis: Long = 0L
    @Volatile
    private var lastMaintenanceCheckMillis: Long = 0L
    @Volatile
    private var lastStudentXpCheckMillis: Long = 0L

    private val _maintenanceMode = MutableStateFlow(appPreferences.getMaintenanceModeConfig())
    val maintenanceMode: StateFlow<MaintenanceModeConfig> = _maintenanceMode.asStateFlow()

    private val _isCheckingMaintenance = MutableStateFlow(false)
    val isCheckingMaintenance: StateFlow<Boolean> = _isCheckingMaintenance.asStateFlow()

    private val _showMaintenancePreview = MutableStateFlow(false)
    val showMaintenancePreview: StateFlow<Boolean> = _showMaintenancePreview.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private val _lastCloudSyncError = MutableStateFlow<String?>(null)
    val lastCloudSyncError: StateFlow<String?> = _lastCloudSyncError.asStateFlow()

    private val _lastCloudSyncAtMillis = MutableStateFlow(0L)
    val lastCloudSyncAtMillis: StateFlow<Long> = _lastCloudSyncAtMillis.asStateFlow()

    init {
        appPreferences.getSupabaseUrl()?.let { savedUrl ->
            supabaseService.supabaseUrl = supabaseService.normalizeSupabaseUrl(savedUrl).ifBlank {
                savedUrl.trim().removeSuffix("/")
            }
        }
        appPreferences.getSupabaseAnonKey()?.let { supabaseService.supabaseAnonKey = it.trim() }
        if (supabaseService.isConfigured()) {
            _supabaseStatus.value = com.example.data.remote.SupabaseConnectionState.Connected(
                supabaseService.supabaseUrl,
                "Connected to Supabase PostgreSQL database"
            )
        }
        _pendingVocabularySyncCount.value = appPreferences.getPendingVocabularySyncs().size
        ttsManager.setGeminiApiKeyProvider {
            if (_aiProviderType.value == "CUSTOM_ENDPOINT") "" else getEffectiveGeminiApiKey()
        }
        val initialUser = repository.currentUser.value
        val initialVoiceId = if (initialUser.id.isNotBlank()) {
            appPreferences.getStudentVoicePersona(initialUser.id)
        } else {
            com.example.service.NovaVoicePersona.DEFAULT.id
        }
        ttsManager.setVoicePersona(
            com.example.service.NovaVoicePersona.fromId(initialVoiceId)
        )
        _selectedStudentAvatarId.value = if (initialUser.id.isNotBlank()) {
            appPreferences.getStudentAvatarId(initialUser.id)
        } else {
            null
        }
        _unlockedStudentAvatarIds.value = if (initialUser.id.isNotBlank()) {
            loadEffectiveUnlockedAvatars(initialUser.id, _selectedStudentAvatarId.value)
        } else {
            emptySet()
        }
        ttsManager.setVoiceSpeedPreset(
            com.example.service.VoiceSpeedPreset.fromId(appPreferences.getNovaVoiceSpeedPreset())
        )
        ttsManager.setCloudHumanVoiceEnabled(appPreferences.isCloudHumanVoiceEnabled())
    }

    private suspend fun flushPendingDeletedTombstones() {
        if (!supabaseService.isConfigured()) return
        val pending = appPreferences.getPendingDeletedTombstones()
        if (pending.isEmpty()) return
        val ok = supabaseService.saveDeletedEntityTombstones(pending)
        if (ok) {
            appPreferences.removePendingDeletedTombstones(pending)
        }
    }

    private fun persistDeletedTombstonesToCloud(keys: Collection<String>) {
        val clean = keys.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty()) return
        repository.recordDeletedTombstones(clean)
        appPreferences.enqueuePendingDeletedTombstones(clean)
        if (!supabaseService.isConfigured()) return
        viewModelScope.launch(Dispatchers.IO) {
            val ok = supabaseService.saveDeletedEntityTombstones(clean)
            if (ok) {
                appPreferences.removePendingDeletedTombstones(clean)
            }
        }
    }

    private fun clearDeletedTombstonesInCloud(keys: Collection<String>) {
        val clean = keys.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty()) return
        repository.clearDeletedTombstones(clean)
        appPreferences.removePendingDeletedTombstones(clean)
        if (!supabaseService.isConfigured()) return
        viewModelScope.launch(Dispatchers.IO) {
            supabaseService.removeDeletedEntityTombstones(clean)
        }
    }

    fun triggerCloudSync(force: Boolean = false) {
        if (!supabaseService.isConfigured()) {
            if (force) {
                _lastCloudSyncError.value = "Cloud database is not configured."
            }
            return
        }
        val now = System.currentTimeMillis()
        val lastPersisted = maxOf(lastCloudSyncMillis, appPreferences.getCloudTableLastFetchMillis("full_sync"))
        val minCooldown = if (hasStaffAuthority()) 2 * 60_000L else 60 * 60_000L
        val isStudentSession = _isLoggedIn.value && repository.currentUser.value.role == Role.STUDENT && !hasStaffAuthority()
        if (isStudentSession) {
            val maintElapsed = now - lastMaintenanceCheckMillis
            if (_maintenanceMode.value.enabled) {
                if (force || maintElapsed >= 60_000L) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val stillEnabled = checkRemoteMaintenanceMode(force = force)
                        if (!stillEnabled) {
                            syncWithSupabase(force = false)
                        }
                    }
                }
                return
            }
            val logoutElapsed = now - lastForceLogoutCheckMillis
            if (force || logoutElapsed >= 30 * 60_000L) {
                viewModelScope.launch(Dispatchers.IO) {
                    checkRemoteForceLogoutIfStudent(force = force)
                }
            }
            refreshOwnStudentXpIfNeeded(force = force)
        }
        if (!force && (now - lastPersisted < minCooldown || _isSyncingCloud.value)) {
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            syncWithSupabase(force = force)
        }
    }

    /**
     * Ultra-lightweight (~70 byte) check so teacher/admin-awarded XP appears in the student panel
     * within seconds instead of waiting for the 60-minute full sync cooldown.
     */
    fun refreshOwnStudentXpIfNeeded(force: Boolean = false) {
        if (!supabaseService.isConfigured()) return
        val user = repository.currentUser.value
        if (!_isLoggedIn.value || user.role != Role.STUDENT) return
        val studentId = user.id.trim()
        val studentEmail = user.email.trim().lowercase()
        if (studentId.isBlank() && studentEmail.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastStudentXpCheckMillis) < 3 * 60_000L) return
        lastStudentXpCheckMillis = now
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Flush any unsynced local spend or reward first so stale remote XP never refunds spent points
                val pendingXp = appPreferences.getPendingStudentXpPush(studentId)
                if (pendingXp != null) {
                    val coins = repository.studentProfile.value.coins
                    val xpOk = supabaseService.patchStudentXp(studentId, studentEmail, pendingXp)
                    val progOk = supabaseService.patchStudentProgressXp(studentId, studentEmail, pendingXp, coins = coins)
                    if (xpOk && progOk) {
                        appPreferences.setPendingStudentXpPush(studentId, null)
                    }
                    return@launch
                }
                val remoteXp = supabaseService.fetchStudentXp(studentId, studentEmail)
                if (remoteXp != null && remoteXp >= 0) {
                    withContext(Dispatchers.Main) {
                        repository.applyRemoteStudentXp(studentId, remoteXp, studentEmail)
                    }
                }
            } catch (_: Exception) {}
        }
    }

    /**
     * Persistent shuffled-deck (bag randomizer) selector shared by all game activities.
     * Guarantees every question/picture added by teachers/admins is shown before any repeats,
     * persists across game exits and app restarts, and immediately prioritizes newly added items.
     */
    fun pickNextGameRoundIds(
        gameKey: String,
        poolIds: List<String>,
        roundSize: Int = 10
    ): List<String> {
        val cleanPool = poolIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanPool.isEmpty()) return emptyList()
        val targetCount = minOf(roundSize.coerceAtLeast(1), cleanPool.size)
        val poolSet = cleanPool.toSet()
        val studentId = repository.currentUser.value.id.trim()

        val saved = appPreferences.getGameRoundDeck(studentId, gameKey)
        val validSeen = saved.seenInCycle.filter { it in poolSet }.toMutableSet()
        val validQueue = saved.queue.filter { it in poolSet && it !in validSeen }.distinct()
        val validQueueSet = validQueue.toSet()

        // Any teacher/admin items added since the deck was built jump straight to the front
        val brandNew = cleanPool.filter { it !in validQueueSet && it !in validSeen }.shuffled()
        val activeQueue = (brandNew + validQueue).toMutableList()

        val drawn = ArrayList<String>(targetCount)
        while (drawn.size < targetCount && activeQueue.isNotEmpty()) {
            drawn.add(activeQueue.removeAt(0))
        }

        if (drawn.size < targetCount) {
            // Exhausted current full cycle — build a brand-new shuffled cycle excluding already-drawn items
            // and placing items from the immediately preceding round at the very back.
            val drawnSet = drawn.toSet()
            val lastSet = saved.lastRound.toSet()
            val notInLast = cleanPool.filter { it !in drawnSet && it !in lastSet }.shuffled()
            val inLast = cleanPool.filter { it !in drawnSet && it in lastSet }.shuffled()
            val freshDeck = (notInLast + inLast).toMutableList()
            while (drawn.size < targetCount && freshDeck.isNotEmpty()) {
                drawn.add(freshDeck.removeAt(0))
            }
            val lastFirst = saved.lastRound.firstOrNull()
            if (drawn.size > 1 && lastFirst != null && drawn.first() == lastFirst) {
                val swapIdx = drawn.indexOfFirst { it != lastFirst }
                if (swapIdx > 0) {
                    val tmp = drawn[0]
                    drawn[0] = drawn[swapIdx]
                    drawn[swapIdx] = tmp
                }
            }
            appPreferences.saveGameRoundDeck(
                studentId = studentId,
                gameKey = gameKey,
                state = com.example.data.local.AppPreferences.GameRoundDeckState(
                    queue = freshDeck,
                    seenInCycle = drawn.toSet(),
                    lastRound = drawn.toList()
                )
            )
        } else {
            val lastFirst = saved.lastRound.firstOrNull()
            if (drawn.size > 1 && lastFirst != null && drawn.first() == lastFirst) {
                val swapIdx = drawn.indexOfFirst { it != lastFirst }
                if (swapIdx > 0) {
                    val tmp = drawn[0]
                    drawn[0] = drawn[swapIdx]
                    drawn[swapIdx] = tmp
                }
            }
            validSeen.addAll(drawn)
            appPreferences.saveGameRoundDeck(
                studentId = studentId,
                gameKey = gameKey,
                state = com.example.data.local.AppPreferences.GameRoundDeckState(
                    queue = activeQueue,
                    seenInCycle = validSeen,
                    lastRound = drawn.toList()
                )
            )
        }
        return drawn
    }

    fun markGameRoundIdsSeen(gameKey: String, ids: List<String>) {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return
        val studentId = repository.currentUser.value.id.trim()
        val saved = appPreferences.getGameRoundDeck(studentId, gameKey)
        val idSet = cleanIds.toSet()
        val updatedQueue = saved.queue.filterNot { it in idSet }
        val updatedSeen = saved.seenInCycle + cleanIds
        val updatedLast = (saved.lastRound + cleanIds).distinct()
        appPreferences.saveGameRoundDeck(
            studentId = studentId,
            gameKey = gameKey,
            state = com.example.data.local.AppPreferences.GameRoundDeckState(
                queue = updatedQueue,
                seenInCycle = updatedSeen,
                lastRound = updatedLast
            )
        )
        _gameMasteryRevision.value = _gameMasteryRevision.value + 1
    }

    private suspend fun shouldPullCloudTable(
        cacheKey: String,
        tablePathWithFilter: String,
        keyColumn: String = "id",
        orderParam: String? = "id.desc",
        force: Boolean = false,
        maxCacheAgeMillis: Long = 6 * 60 * 60_000L
    ): Pair<Boolean, String?> {
        if (force) return true to null
        val now = System.currentTimeMillis()
        val lastFetch = appPreferences.getCloudTableLastFetchMillis(cacheKey)
        val cachedSig = appPreferences.getCloudTableSignature(cacheKey)
        val sig = try {
            supabaseService.fetchTableSignature(tablePathWithFilter, keyColumn, orderParam)
        } catch (_: Exception) {
            null
        }
        if (sig != null && cachedSig == sig && (now - lastFetch) < maxCacheAgeMillis) {
            return false to sig
        }
        // On weak/flaky network where signature probe failed, keep using local cache if still fresh
        // instead of blindly re-downloading the entire table
        if (sig == null && lastFetch > 0L && (now - lastFetch) < maxCacheAgeMillis) {
            return false to cachedSig
        }
        return true to sig
    }

    private fun markCloudTableSynced(cacheKey: String, signature: String?) {
        val now = System.currentTimeMillis()
        appPreferences.setCloudTableLastFetchMillis(cacheKey, now)
        if (!signature.isNullOrBlank()) {
            appPreferences.setCloudTableSignature(cacheKey, signature)
        }
    }

    private fun buildExamSubmissionsSigFilter(isStaff: Boolean, studentId: String): Pair<String, String> {
        if (isStaff) return "exam_submissions_staff" to "exam_submissions"
        val cleanId = studentId.trim().replace(Regex("[,()]"), "")
        if (cleanId.isBlank()) return "exam_submissions_std" to "exam_submissions"
        val encoded = try { java.net.URLEncoder.encode(cleanId, "UTF-8") } catch (_: Exception) { cleanId }
        return "exam_submissions_std_$cleanId" to "exam_submissions?student_id=eq.$encoded"
    }

    private suspend fun flushPendingStudentSyncs() {
        if (!supabaseService.isConfigured()) return
        val pending = appPreferences.getPendingStudentSyncs()
        for (item in pending) {
            val ok = if (item.isUpdate) {
                val local = repository.adminStudents.value.firstOrNull { it.id == item.id }
                val target = local ?: StudentManagementInfo(
                    id = item.id,
                    name = item.name,
                    email = item.email,
                    avatarEmoji = "🎓",
                    batch = item.batch,
                    level = LearningLevel.BEGINNER,
                    isActive = item.isActive,
                    speakingScore = if (item.xpPoints == 0) 0 else 75,
                    pronunciationScore = if (item.xpPoints == 0) 0 else 75,
                    fluencyScore = if (item.xpPoints == 0) 0 else 75,
                    grammarScore = if (item.xpPoints == 0) 0 else 75,
                    vocabularyScore = if (item.xpPoints == 0) 0 else 75,
                    listeningScore = if (item.xpPoints == 0) 0 else 75,
                    streakDays = if (item.xpPoints == 0) 0 else 1,
                    xpPoints = item.xpPoints,
                    joinedDate = "Today",
                    teacherNotes = "",
                    securityPin = item.securityPin
                )
                val acctOk = supabaseService.updateStudentAccount(target, resetProgress = item.resetProgress)
                if (!item.resetProgress) {
                    val xpOk = supabaseService.patchStudentXp(
                        studentId = target.id,
                        studentEmail = target.email,
                        xpPoints = target.xpPoints
                    )
                    val progOk = supabaseService.patchStudentProgressXp(
                        studentId = target.id,
                        studentEmail = target.email,
                        xpPoints = target.xpPoints
                    )
                    acctOk && (xpOk || progOk)
                } else {
                    acctOk
                }
            } else {
                supabaseService.saveStudentAccount(
                    id = item.id,
                    name = item.name,
                    email = item.email,
                    batch = item.batch,
                    securityPin = item.securityPin,
                    xpPoints = item.xpPoints,
                    coins = item.coins,
                    isActive = item.isActive
                )
            }
            if (ok) {
                appPreferences.removePendingStudentSyncId(item.id)
            }
        }
    }

    private suspend fun flushPendingTeacherSyncs() {
        if (!supabaseService.isConfigured()) return
        val pending = appPreferences.getPendingTeacherSyncs()
        for (item in pending) {
            val ok = supabaseService.saveTeacherAccount(
                id = item.id,
                name = item.name,
                email = item.email,
                department = item.department,
                securityPin = item.securityPin,
                isActive = item.isActive
            )
            if (ok) {
                appPreferences.removePendingTeacherSyncId(item.id)
            }
        }
    }

    private suspend fun flushPendingAssignmentSyncs() {
        if (!supabaseService.isConfigured()) return
        val pendingIds = appPreferences.getPendingAssignmentSyncIds()
        if (pendingIds.isEmpty()) return
        val byId = repository.assignments.value.associateBy { it.id }
        for (id in pendingIds) {
            val item = byId[id]
            if (item == null) {
                appPreferences.removePendingAssignmentSyncId(id)
            } else if (supabaseService.saveAssignment(item)) {
                appPreferences.removePendingAssignmentSyncId(id)
            }
        }
    }

    private suspend fun flushPendingExamSyncs() {
        if (!supabaseService.isConfigured()) return
        val pendingIds = appPreferences.getPendingExamSyncIds()
        if (pendingIds.isEmpty()) return
        val byId = repository.exams.value.associateBy { it.id }
        for (id in pendingIds) {
            val item = byId[id]
            if (item == null) {
                appPreferences.removePendingExamSyncId(id)
            } else if (supabaseService.saveExam(item)) {
                appPreferences.removePendingExamSyncId(id)
            }
        }
    }

    private fun protectedSubmissionStudentIds(): Set<String> = buildSet {
        val user = repository.currentUser.value
        if (user.role == Role.STUDENT && user.id.isNotBlank()) {
            add(user.id.trim())
        }
        val savedUser = appPreferences.getSavedUser()
        if (savedUser?.role == Role.STUDENT && savedUser.id.isNotBlank()) {
            add(savedUser.id.trim())
        }
        if (isAdminSession.value) {
            add("std_001")
            add("stu_alex_1")
        }
    }

    private suspend fun flushPendingExamSubmissionSyncs() {
        if (!supabaseService.isConfigured()) return
        submissionUploadMutex.withLock {
            val pendingIds = appPreferences.getPendingExamSubmissionSyncIds()
            if (pendingIds.isEmpty()) return
            val byId = repository.examSubmissions.value.associateBy { it.id.trim() }
            for (id in pendingIds) {
                val cleanId = id.trim()
                val item = byId[cleanId]
                if (item == null) {
                    appPreferences.removePendingExamSubmissionSyncId(cleanId)
                } else if (supabaseService.saveExamSubmission(item)) {
                    appPreferences.removePendingExamSubmissionSyncId(cleanId)
                }
            }
        }
    }

    private suspend fun flushPendingSpeakingPromptSyncs() {
        if (!supabaseService.isConfigured()) return
        val pendingIds = appPreferences.getPendingSpeakingPromptSyncIds()
        if (pendingIds.isEmpty()) return
        val byId = repository.speakingPrompts.value.associateBy { it.id }
        for (id in pendingIds) {
            val item = byId[id]
            if (item == null) {
                appPreferences.removePendingSpeakingPromptSyncId(id)
            } else if (supabaseService.saveSpeakingPrompt(item)) {
                appPreferences.removePendingSpeakingPromptSyncId(id)
            }
        }
    }

    private suspend fun flushPendingDrillSyncs() {
        if (!supabaseService.isConfigured()) return
        val pendingIds = appPreferences.getPendingDrillSyncIds()
        if (pendingIds.isEmpty()) return
        val byId = repository.pronunciationDrills.value.associateBy { it.id }
        for (id in pendingIds) {
            val item = byId[id]
            if (item == null) {
                appPreferences.removePendingDrillSyncId(id)
            } else if (supabaseService.savePronunciationDrill(item)) {
                appPreferences.removePendingDrillSyncId(id)
            }
        }
    }

    private fun pushAiRuntimeConfigToCloud() {
        if (!supabaseService.isConfigured()) return
        val config = com.example.data.remote.AiRuntimeConfig(
            providerType = _aiProviderType.value,
            activeModel = _activeAiModel.value,
            customModelName = _customModelName.value
        )
        viewModelScope.launch(Dispatchers.IO) {
            supabaseService.saveAiRuntimeConfig(config)
        }
    }

    suspend fun syncWithSupabase(force: Boolean = false) {
        if (!supabaseService.isConfigured()) return
        if (!cloudSyncMutex.tryLock()) return
        val nowStart = System.currentTimeMillis()
        val isStaff = hasStaffAuthority()
        val fullCooldownMs = if (isStaff) 2 * 60_000L else 60 * 60_000L
        if (!isStaff && _isLoggedIn.value && repository.currentUser.value.role == Role.STUDENT) {
            try {
                if (checkRemoteMaintenanceMode(force = force)) {
                    cloudSyncMutex.unlock()
                    return
                }
                if (checkRemoteForceLogoutIfStudent(force = force)) {
                    cloudSyncMutex.unlock()
                    return
                }
            } catch (_: Exception) { }
            if (_maintenanceMode.value.enabled) {
                cloudSyncMutex.unlock()
                return
            }
        } else if (isStaff) {
            try {
                checkRemoteMaintenanceMode(force = force)
            } catch (_: Exception) { }
        }
        val lastFull = maxOf(lastCloudSyncMillis, appPreferences.getCloudTableLastFetchMillis("full_sync"))
        if (!force && lastFull > 0L && (nowStart - lastFull) < fullCooldownMs) {
            cloudSyncMutex.unlock()
            return
        }
        _isSyncingCloud.value = true
        supabaseService.lastSyncError = null
        try {
            try { flushPendingDeletedTombstones() } catch (_: Exception) { }
            try { flushPendingClassSyncs() } catch (_: Exception) { }
            try { flushPendingTeacherSyncs() } catch (_: Exception) { }
            try { flushPendingStudentSyncs() } catch (_: Exception) { }
            try { flushPendingAssignmentSyncs() } catch (_: Exception) { }
            try { flushPendingExamSyncs() } catch (_: Exception) { }
            try { flushPendingExamSubmissionSyncs() } catch (_: Exception) { }
            try { flushPendingSpeakingPromptSyncs() } catch (_: Exception) { }
            try { flushPendingDrillSyncs() } catch (_: Exception) { }
            try { flushPendingGameChallengeSyncs() } catch (_: Exception) { }
            try { flushPendingVocabularySyncs() } catch (_: Exception) { }

            val maxStaticAge = if (isStaff) 30 * 60_000L else 24 * 60 * 60_000L
            val (pullDeleted, deletedSig) = shouldPullCloudTable(
                cacheKey = "deleted_tombstones",
                tablePathWithFilter = "speaking_evaluations?student_id=eq.DELETED_ENTITY_SYNC",
                keyColumn = "target_phrase,created_at",
                orderParam = "created_at.desc",
                force = force,
                maxCacheAgeMillis = maxStaticAge
            )
            var remoteDeleted = emptySet<String>()
            if (pullDeleted) {
                try {
                    remoteDeleted = supabaseService.fetchDeletedEntityTombstones()
                    if (remoteDeleted.isNotEmpty() || deletedSig?.startsWith("0|") == true) {
                        markCloudTableSynced("deleted_tombstones", deletedSig)
                    }
                } catch (_: Exception) { }
            }

            val (pullClasses, classesSig) = shouldPullCloudTable(
                cacheKey = "academic_classes",
                tablePathWithFilter = "speaking_evaluations?student_id=eq.ACADEMIC_CLASS_SYNC",
                keyColumn = "target_phrase,created_at",
                orderParam = "created_at.desc",
                force = force,
                maxCacheAgeMillis = maxStaticAge
            )
            val remoteClasses = if (pullClasses) {
                try {
                    supabaseService.fetchAcademicClasses().also {
                        if (it.isNotEmpty()) markCloudTableSynced("academic_classes", classesSig)
                    }
                } catch (_: Exception) { emptyList() }
            } else emptyList()

            val (pullTeachers, teachersSig) = shouldPullCloudTable(
                cacheKey = "teachers_${if (isStaff) "staff" else "std"}",
                tablePathWithFilter = "teachers",
                keyColumn = "id",
                orderParam = "id.desc",
                force = force,
                maxCacheAgeMillis = if (isStaff) 10 * 60_000L else 24 * 60 * 60_000L
            )
            val remoteTeachers = if (pullTeachers) {
                try {
                    supabaseService.fetchTeachers(includePrivateFields = isStaff).also {
                        if (it.isNotEmpty()) markCloudTableSynced("teachers_${if (isStaff) "staff" else "std"}", teachersSig)
                    }
                } catch (_: Exception) { emptyList() }
            } else emptyList()

            val (pullStudents, studentsSig) = shouldPullCloudTable(
                cacheKey = "students_${if (isStaff) "staff" else "std"}",
                tablePathWithFilter = "students",
                keyColumn = "id",
                orderParam = "id.desc",
                force = force,
                maxCacheAgeMillis = if (isStaff) 15 * 60_000L else 12 * 60 * 60_000L
            )
            val remoteStudents = if (pullStudents) {
                try {
                    supabaseService.fetchStudents(includePrivateFields = isStaff).also {
                        if (it.isNotEmpty()) markCloudTableSynced("students_${if (isStaff) "staff" else "std"}", studentsSig)
                    }
                } catch (_: Exception) { emptyList() }
            } else emptyList()

            if (!isStaff) {
                val ownUser = repository.currentUser.value
                val ownStudentId = ownUser.id.trim()
                val ownEmail = ownUser.email.trim().lowercase()
                if (ownStudentId.isNotBlank() || ownEmail.isNotBlank()) {
                    try {
                        val pendingXp = appPreferences.getPendingStudentXpPush(ownStudentId)
                        if (pendingXp != null) {
                            val coins = repository.studentProfile.value.coins
                            val xpOk = supabaseService.patchStudentXp(ownStudentId, ownEmail, pendingXp)
                            val progOk = supabaseService.patchStudentProgressXp(ownStudentId, ownEmail, pendingXp, coins = coins)
                            if (xpOk && progOk) {
                                appPreferences.setPendingStudentXpPush(ownStudentId, null)
                            }
                        } else {
                            val remoteOwnXp = supabaseService.fetchStudentXp(ownStudentId, ownEmail)
                            if (remoteOwnXp != null && remoteOwnXp >= 0) {
                                withContext(Dispatchers.Main) {
                                    repository.applyRemoteStudentXp(ownStudentId, remoteOwnXp, ownEmail)
                                }
                            }
                        }
                    } catch (_: Exception) {}
                }
            }

            val pendingClassNames = appPreferences.getPendingClassSyncs()
            val staleEmailTombstones = mutableSetOf<String>()
            var effectiveDeleted = remoteDeleted
            if (remoteDeleted.isNotEmpty()) {
                remoteStudents.forEach { s ->
                    val idKey = DeletedEntityKeys.student(s.id)
                    val emailKey = if (s.email.isNotBlank()) DeletedEntityKeys.studentEmail(s.email) else ""
                    if (idKey !in remoteDeleted && emailKey.isNotBlank() && emailKey in remoteDeleted) {
                        staleEmailTombstones.add(emailKey)
                    }
                }
                remoteTeachers.forEach { t ->
                    val idKey = DeletedEntityKeys.teacher(t.id)
                    val emailKey = if (t.email.isNotBlank()) DeletedEntityKeys.teacherEmail(t.email) else ""
                    if (idKey !in remoteDeleted && emailKey.isNotBlank() && emailKey in remoteDeleted) {
                        staleEmailTombstones.add(emailKey)
                    }
                }
                effectiveDeleted = remoteDeleted - staleEmailTombstones
                val protectedSubIds = appPreferences.getPendingExamSubmissionSyncIds()
                val protectedStdIds = protectedSubmissionStudentIds()
                withContext(Dispatchers.Main) {
                    if (staleEmailTombstones.isNotEmpty()) {
                        repository.clearDeletedTombstones(staleEmailTombstones)
                        appPreferences.removePendingDeletedTombstones(staleEmailTombstones)
                    }
                    if (effectiveDeleted.isNotEmpty()) {
                        repository.applyDeletedTombstones(
                            remoteKeys = effectiveDeleted,
                            protectedSubmissionIds = protectedSubIds,
                            protectedStudentIds = protectedStdIds,
                            protectedClassNames = pendingClassNames
                        )
                    }
                }
                if (staleEmailTombstones.isNotEmpty()) {
                    try { supabaseService.removeDeletedEntityTombstones(staleEmailTombstones) } catch (_: Exception) { }
                }
            }
            if (remoteClasses.isNotEmpty() || effectiveDeleted.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    repository.mergeRemoteClasses(
                        remoteClasses = remoteClasses,
                        deletedKeys = effectiveDeleted,
                        protectedClassNames = pendingClassNames
                    )
                }
            }
            if (isStaff && pullClasses) {
                val remoteLower = remoteClasses.map { it.trim().lowercase(java.util.Locale.US) }.toSet()
                val defaultsLower = AcademicClasses.DEFAULT_CLASSES.map { it.lowercase(java.util.Locale.US) }.toSet()
                val localCustomToBackfill = repository.academicClasses.value.filter { cls ->
                    val clean = cls.trim()
                    val norm = clean.lowercase(java.util.Locale.US)
                    val key = DeletedEntityKeys.academicClass(clean)
                    clean.isNotBlank() &&
                        norm !in defaultsLower &&
                        norm !in remoteLower &&
                        key !in effectiveDeleted
                }
                for (cls in localCustomToBackfill) {
                    try {
                        val saved = supabaseService.saveAcademicClass(cls)
                        if (saved) appPreferences.removePendingClassSync(cls)
                    } catch (_: Exception) { }
                }
            }
            if (remoteTeachers.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    repository.mergeRemoteTeachers(remoteTeachers)
                }
            }
            if (remoteStudents.isNotEmpty()) {
                val pendingStudentIds = appPreferences.getPendingStudentSyncs().map { it.id }.toMutableSet()
                val ownId = repository.currentUser.value.id.trim()
                if (ownId.isNotBlank() && appPreferences.getPendingStudentXpPush(ownId) != null) {
                    pendingStudentIds.add(ownId)
                }
                withContext(Dispatchers.Main) {
                    val activeResets = repository.mergeRemoteStudents(
                        remoteStudents = remoteStudents,
                        protectedStudentIds = pendingStudentIds
                    )
                    if (activeResets.isNotEmpty()) {
                        resetStudentPanelViewModelState()
                    }
                }
            }
            try {
                val (pullAssignments, assignSig) = shouldPullCloudTable(
                    cacheKey = "assignments",
                    tablePathWithFilter = "assignments",
                    keyColumn = "id",
                    orderParam = "id.desc",
                    force = force,
                    maxCacheAgeMillis = maxStaticAge
                )
                if (pullAssignments) {
                    val remoteAssignments = supabaseService.fetchAssignments()
                    if (supabaseService.lastAssignmentsFetchComplete) {
                        markCloudTableSynced("assignments", assignSig)
                    }
                    if (remoteAssignments.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            repository.mergeRemoteAssignments(remoteAssignments)
                        }
                    }
                }
            } catch (_: Exception) { }
            try {
                val (pullVocab, vocabSig) = shouldPullCloudTable(
                    cacheKey = "vocabulary_words",
                    tablePathWithFilter = "vocabulary_words",
                    keyColumn = "id",
                    orderParam = "id.desc",
                    force = force,
                    maxCacheAgeMillis = if (isStaff) 60 * 60_000L else 24 * 60 * 60_000L
                )
                if (pullVocab) {
                    val remoteVocab = supabaseService.fetchVocabularyWords()
                    if (supabaseService.lastVocabFetchComplete) {
                        markCloudTableSynced("vocabulary_words", vocabSig)
                    }
                    if (remoteVocab.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            repository.mergeRemoteVocabulary(remoteVocab)
                        }
                    }
                }
            } catch (_: Exception) { }
            try {
                syncGameChallengesInternal(isStaff = isStaff, force = force)
            } catch (_: Exception) { }
            try {
                val (pullDrills, drillSig) = shouldPullCloudTable(
                    cacheKey = "pronunciation_drills",
                    tablePathWithFilter = "pronunciation_drills",
                    keyColumn = "id",
                    orderParam = "id.desc",
                    force = force,
                    maxCacheAgeMillis = maxStaticAge
                )
                if (pullDrills) {
                    val remoteDrills = supabaseService.fetchPronunciationDrills()
                    if (supabaseService.lastDrillsFetchComplete) {
                        markCloudTableSynced("pronunciation_drills", drillSig)
                    }
                    if (remoteDrills.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            repository.mergeRemotePronunciationDrills(remoteDrills)
                        }
                    }
                }
            } catch (_: Exception) { }
            try {
                val (pullPrompts, promptSig) = shouldPullCloudTable(
                    cacheKey = "speaking_prompts",
                    tablePathWithFilter = "speaking_prompts",
                    keyColumn = "id",
                    orderParam = "id.desc",
                    force = force,
                    maxCacheAgeMillis = maxStaticAge
                )
                if (pullPrompts) {
                    val remotePrompts = supabaseService.fetchSpeakingPrompts()
                    if (supabaseService.lastPromptsFetchComplete) {
                        markCloudTableSynced("speaking_prompts", promptSig)
                    }
                    if (remotePrompts.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            val previousPrompts = repository.speakingPrompts.value
                            repository.mergeRemoteSpeakingPrompts(remotePrompts)
                            val updatedPrompts = repository.speakingPrompts.value
                            updatedPrompts.forEach { updated ->
                                val prev = previousPrompts.firstOrNull { it.id == updated.id }
                                if (prev != null && (
                                        !prev.title.trim().equals(updated.title.trim(), ignoreCase = true) ||
                                            !prev.question.trim().equals(updated.question.trim(), ignoreCase = true)
                                        )
                                ) {
                                    appPreferences.clearNovaSessionsForTopic(updated.id)
                                }
                            }
                            val currentActive = _activeConversationTopic.value
                            if (currentActive != null) {
                                val refreshed = updatedPrompts.firstOrNull { it.id == currentActive.id }
                                if (refreshed != null && refreshed != currentActive) {
                                    _activeConversationTopic.value = refreshed
                                    if (!refreshed.title.trim().equals(currentActive.title.trim(), ignoreCase = true) ||
                                        !refreshed.question.trim().equals(currentActive.question.trim(), ignoreCase = true)
                                    ) {
                                        loadNovaSession(refreshed, autoSpeak = false)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) { }
            try {
                val (pullWeeks, weekSig) = shouldPullCloudTable(
                    cacheKey = "speaking_weeks",
                    tablePathWithFilter = "speaking_evaluations?student_id=eq.WEEK_SYNC",
                    keyColumn = "target_phrase,created_at",
                    orderParam = "created_at.desc",
                    force = force,
                    maxCacheAgeMillis = maxStaticAge
                )
                if (pullWeeks) {
                    val remoteWeeks = supabaseService.fetchSpeakingWeeks()
                    if (remoteWeeks.isNotEmpty() || weekSig?.startsWith("0|") == true) {
                        markCloudTableSynced("speaking_weeks", weekSig)
                    }
                    if (remoteWeeks.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            repository.mergeRemoteSpeakingWeeks(remoteWeeks)
                        }
                    }
                }
            } catch (_: Exception) { }
            try {
                val (pullMilestone, milestoneSig) = shouldPullCloudTable(
                    cacheKey = "nova_milestone_target",
                    tablePathWithFilter = "speaking_evaluations?student_id=eq.NOVA_CONFIG_SYNC&target_phrase=eq.milestone_turns",
                    keyColumn = "overall_score",
                    orderParam = null,
                    force = force,
                    maxCacheAgeMillis = if (isStaff) 60 * 60_000L else 24 * 60 * 60_000L
                )
                if (pullMilestone) {
                    val remoteMilestone = supabaseService.fetchNovaMilestoneTarget()
                    markCloudTableSynced("nova_milestone_target", milestoneSig)
                    if (remoteMilestone != null && remoteMilestone in 1..30) {
                        withContext(Dispatchers.Main) {
                            _novaMilestoneTarget.value = remoteMilestone
                            appPreferences.setNovaMilestoneTarget(remoteMilestone)
                        }
                    }
                }
            } catch (_: Exception) { }
            try {
                val (pullAvatars, avatarSig) = shouldPullCloudTable(
                    cacheKey = "student_avatars",
                    tablePathWithFilter = "speaking_evaluations?student_id=eq.AVATAR_SYNC",
                    keyColumn = "target_phrase,created_at",
                    orderParam = "created_at.desc",
                    force = force,
                    maxCacheAgeMillis = if (isStaff) 30 * 60_000L else 24 * 60 * 60_000L
                )
                val curStudentId = repository.currentUser.value.id.trim()
                val curLocalAvatar = if (curStudentId.isNotBlank()) {
                    appPreferences.getStudentAvatarId(curStudentId)
                } else {
                    null
                }
                // Upload student's own pending avatar directly without downloading everyone else's avatars
                if (curStudentId.isNotBlank() && !curLocalAvatar.isNullOrBlank() && pendingAvatarSyncIds.contains(curStudentId)) {
                    if (supabaseService.syncStudentAvatar(curStudentId, curLocalAvatar)) {
                        pendingAvatarSyncIds.remove(curStudentId)
                    }
                }
                if (pullAvatars) {
                    val remoteAvatars = supabaseService.fetchStudentAvatars()
                    if (remoteAvatars.isNotEmpty() || avatarSig?.startsWith("0|") == true) {
                        markCloudTableSynced("student_avatars", avatarSig)
                    }
                    if (curStudentId.isNotBlank() && !curLocalAvatar.isNullOrBlank() && !remoteAvatars.containsKey(curStudentId)) {
                        if (supabaseService.syncStudentAvatar(curStudentId, curLocalAvatar)) {
                            pendingAvatarSyncIds.remove(curStudentId)
                        }
                    }
                    if (remoteAvatars.isNotEmpty()) {
                        remoteAvatars.forEach { (studentId, avatarId) ->
                            if (studentId.isNotBlank() && avatarId.isNotBlank() && !pendingAvatarSyncIds.contains(studentId)) {
                                appPreferences.setStudentAvatarId(studentId, avatarId)
                            }
                        }
                        val mergedAvatars = appPreferences.getAllStudentAvatarIds()
                        withContext(Dispatchers.Main) {
                            _studentAvatarsById.value = mergedAvatars
                            if (curStudentId.isNotBlank() && !pendingAvatarSyncIds.contains(curStudentId)) {
                                mergedAvatars[curStudentId]?.let { remoteOwnAvatar ->
                                    _selectedStudentAvatarId.value = remoteOwnAvatar
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) { }
            try {
                val (pullAiCfg, aiCfgSig) = shouldPullCloudTable(
                    cacheKey = "nova_ai_runtime_config",
                    tablePathWithFilter = "speaking_evaluations?student_id=eq.NOVA_CONFIG_SYNC&target_phrase=eq.ai_runtime_config",
                    keyColumn = "created_at",
                    orderParam = "created_at.desc",
                    force = force,
                    maxCacheAgeMillis = if (isStaff) 60 * 60_000L else 24 * 60 * 60_000L
                )
                if (pullAiCfg) {
                    val remoteAiConfig = supabaseService.fetchAiRuntimeConfig()
                    markCloudTableSynced("nova_ai_runtime_config", aiCfgSig)
                    if (remoteAiConfig != null) {
                        withContext(Dispatchers.Main) {
                            if (remoteAiConfig.providerType.isNotBlank()) {
                                appPreferences.setAiProviderType(remoteAiConfig.providerType)
                                _aiProviderType.value = remoteAiConfig.providerType
                            }
                            if (remoteAiConfig.activeModel.isNotBlank()) {
                                appPreferences.setSelectedAiModel(remoteAiConfig.activeModel)
                                _activeAiModel.value = remoteAiConfig.activeModel
                            }
                            if (remoteAiConfig.customModelName.isNotBlank()) {
                                appPreferences.setCustomModelName(remoteAiConfig.customModelName)
                                _customModelName.value = remoteAiConfig.customModelName
                            }
                            _isGeminiConfigured.value = isGeminiApiKeyConfigured()
                            _apiKeySource.value = getApiKeySourceDescription()
                        }
                    }
                }
            } catch (_: Exception) { }
            if (isAdminSession.value || currentUser.value.role == Role.ADMIN) {
                try {
                    if (appPreferences.isPendingAdminCredentialsSync()) {
                        flushPendingAdminCredentialsSync()
                    } else {
                        val (pullAdminCreds, adminCredsSig) = shouldPullCloudTable(
                            cacheKey = "admin_credentials",
                            tablePathWithFilter = "speaking_evaluations?student_id=eq.ADMIN_CREDENTIALS_SYNC&target_phrase=eq.GLOBAL",
                            keyColumn = "created_at",
                            orderParam = "created_at.desc",
                            force = force,
                            maxCacheAgeMillis = 15 * 60_000L
                        )
                        if (pullAdminCreds) {
                            refreshAdminCredentialsFromCloud(force = true)
                            markCloudTableSynced("admin_credentials", adminCredsSig)
                        }
                    }
                } catch (_: Exception) { }
            }
            var examsSyncOk = true
            examSyncMutex.withLock {
                try { flushPendingExamSyncs() } catch (_: Exception) { }
                try { flushPendingExamSubmissionSyncs() } catch (_: Exception) { }
                try {
                    val (pullExams, examSig) = shouldPullCloudTable(
                        cacheKey = "exams",
                        tablePathWithFilter = "exams",
                        keyColumn = "id,title",
                        orderParam = "id.desc",
                        force = force,
                        maxCacheAgeMillis = if (isStaff) 10 * 60_000L else 2 * 60 * 60_000L
                    )
                    if (pullExams) {
                        val remoteExams = supabaseService.fetchExams()
                        examsSyncOk = supabaseService.lastExamsFetchComplete
                        if (examsSyncOk) {
                            markCloudTableSynced("exams", examSig)
                        }
                        if (remoteExams.isNotEmpty()) {
                            val protectedExamIds = appPreferences.getPendingExamSyncIds()
                            withContext(Dispatchers.Main) {
                                repository.mergeRemoteExams(remoteExams, protectedExamIds)
                            }
                        }
                    }
                } catch (_: Exception) {
                    examsSyncOk = false
                }
                try {
                    val curUser = repository.currentUser.value
                    val (subCacheKey, subSigPath) = buildExamSubmissionsSigFilter(isStaff, curUser.id)
                    val (pullSubs, subSig) = shouldPullCloudTable(
                        cacheKey = subCacheKey,
                        tablePathWithFilter = subSigPath,
                        keyColumn = "id,grading_status",
                        orderParam = "completed_at.desc.nullslast",
                        force = force,
                        maxCacheAgeMillis = if (isStaff) 10 * 60_000L else 2 * 60 * 60_000L
                    )
                    if (pullSubs) {
                        val remoteSubmissions = if (isStaff) {
                            supabaseService.fetchExamSubmissions()
                        } else {
                            supabaseService.fetchExamSubmissions(
                                studentIdFilter = curUser.id,
                                studentNameFilter = curUser.name
                            )
                        }
                        if (supabaseService.lastExamSubmissionsFetchComplete) {
                            markCloudTableSynced(subCacheKey, subSig)
                        }
                        if (remoteSubmissions.isNotEmpty()) {
                            val protectedSubmissionIds = appPreferences.getPendingExamSubmissionSyncIds()
                            val protectedStudentIds = protectedSubmissionStudentIds()
                            withContext(Dispatchers.Main) {
                                repository.mergeRemoteExamSubmissions(
                                    remoteSubmissions = remoteSubmissions,
                                    protectedSubmissionIds = protectedSubmissionIds,
                                    protectedStudentIds = protectedStudentIds
                                )
                            }
                        }
                    }
                    if (examsSyncOk) {
                        lastExamsFetchMillis = System.currentTimeMillis()
                    }
                } catch (_: Exception) { }
            }
            if (examsSyncOk) {
                lastCloudSyncMillis = System.currentTimeMillis()
                appPreferences.setCloudTableLastFetchMillis("full_sync", lastCloudSyncMillis)
                _lastCloudSyncAtMillis.value = lastCloudSyncMillis
            }
            _lastCloudSyncError.value = supabaseService.lastSyncError
        } finally {
            _isSyncingCloud.value = false
            cloudSyncMutex.unlock()
        }
    }

    private fun parseSigCount(sig: String?): Int? =
        sig?.substringBefore("|")?.trim()?.toIntOrNull()

    private fun parseSigSecondary(sig: String?): String? =
        sig?.split("|")?.getOrNull(2)?.trim()?.takeIf { it.isNotBlank() }

    private fun invalidateGameChallengesCloudCache() {
        lastGameChallengesFetchMillis = 0L
        appPreferences.clearCloudTableSignature("game_challenges")
        appPreferences.clearCloudTableSignature("game_challenges_primary")
        appPreferences.clearCloudTableSignature("game_challenges_fallback")
    }

    private suspend fun syncGameChallengesInternal(isStaff: Boolean, force: Boolean) {
        if (!supabaseService.isConfigured()) return
        val now = System.currentTimeMillis()
        val maxCacheAgeMillis = if (isStaff) 30 * 60_000L else 6 * 60 * 60_000L
        val lastFetch = appPreferences.getCloudTableLastFetchMillis("game_challenges")
        val cachedPrimarySig = appPreferences.getCloudTableSignature("game_challenges_primary")
        val cachedFallbackSig = appPreferences.getCloudTableSignature("game_challenges_fallback")
        val cachedFallbackIso = appPreferences.getCloudTableSignature("game_challenges_fallback_iso")
        val cacheExpired = lastFetch <= 0L || (now - lastFetch) >= maxCacheAgeMillis

        // 1. Two lightweight ~45-byte probes (primary game_challenges + CHALLENGE_SYNC mirror)
        // Detects new uploads (any ID order), edits (fresh created_at), and fallback-only saves.
        val primarySig = if (force) {
            null
        } else {
            try {
                supabaseService.fetchTableSignature(
                    tablePathWithFilter = "game_challenges",
                    keyColumn = "id,created_at",
                    orderParam = "created_at.desc"
                ) ?: supabaseService.fetchTableSignature(
                    tablePathWithFilter = "game_challenges",
                    keyColumn = "id",
                    orderParam = "id.desc"
                )
            } catch (_: Exception) { null }
        }
        val fallbackSig = if (force) {
            null
        } else {
            try {
                supabaseService.fetchTableSignature(
                    tablePathWithFilter = "speaking_evaluations?student_id=eq.CHALLENGE_SYNC",
                    keyColumn = "id,created_at",
                    orderParam = "created_at.desc"
                )
            } catch (_: Exception) { null }
        }

        val primaryChanged = primarySig != null && primarySig != cachedPrimarySig
        val fallbackChanged = fallbackSig != null && fallbackSig != cachedFallbackSig
        val primaryCount = parseSigCount(primarySig)
        val fallbackCount = parseSigCount(fallbackSig)
        val cachedPrimaryCount = parseSigCount(cachedPrimarySig)
        val cachedFallbackCount = parseSigCount(cachedFallbackSig)
        val isFirstSync = cachedPrimarySig == null && cachedFallbackSig == null
        val hasFallbackCursor = !cachedFallbackIso.isNullOrBlank()

        val fetchPrimary: Boolean
        val fetchFallbackFull: Boolean
        val fallbackSinceIso: String?

        when {
            force -> {
                fetchPrimary = true
                fetchFallbackFull = true
                fallbackSinceIso = null
            }
            primarySig == null && fallbackSig == null -> {
                // Weak/offline network: skip hammering full tables unless cache is expired
                if (!cacheExpired) {
                    lastGameChallengesFetchMillis = now
                    return
                }
                fetchPrimary = true
                fetchFallbackFull = false
                fallbackSinceIso = null
            }
            !primaryChanged && !fallbackChanged -> {
                // Both signatures match what we already synced (or one was null while the other matched unchanged)
                lastGameChallengesFetchMillis = now
                if (primarySig != null || fallbackSig != null) {
                    appPreferences.setCloudTableLastFetchMillis("game_challenges", now)
                }
                return
            }
            isFirstSync -> {
                fetchPrimary = true
                fetchFallbackFull = (fallbackCount ?: 0) > 0 || fallbackSig == null
                fallbackSinceIso = null
            }
            fallbackChanged && hasFallbackCursor &&
                (fallbackCount == null || fallbackCount >= (cachedFallbackCount ?: 0)) &&
                !((primaryCount ?: 0) > (fallbackCount ?: 0) && primaryChanged && (primaryCount ?: 0) > (cachedPrimaryCount ?: 0)) -> {
                // Fast incremental delta path (~300 bytes per added/edited game instead of full table!)
                fetchPrimary = false
                fetchFallbackFull = false
                fallbackSinceIso = cachedFallbackIso
            }
            fallbackChanged -> {
                val primaryHasExtraRows = primaryCount != null && fallbackCount != null && primaryCount > fallbackCount
                fetchPrimary = primaryChanged || primaryHasExtraRows || cacheExpired
                fetchFallbackFull = true
                fallbackSinceIso = null
            }
            else -> {
                // Only primary changed (e.g., direct edit in Supabase dashboard or CHALLENGE_SYNC unchanged/empty)
                fetchPrimary = true
                fetchFallbackFull = false
                fallbackSinceIso = null
            }
        }

        val remoteChallenges = supabaseService.fetchGameChallenges(
            fetchPrimary = fetchPrimary,
            fetchFallbackFull = fetchFallbackFull,
            fallbackSinceIso = fallbackSinceIso
        )

        if (supabaseService.lastChallengesFetchComplete) {
            val doneAt = System.currentTimeMillis()
            lastGameChallengesFetchMillis = doneAt
            appPreferences.setCloudTableLastFetchMillis("game_challenges", doneAt)
            if (primarySig != null && (!fetchPrimary || supabaseService.lastChallengesPrimarySucceeded)) {
                appPreferences.setCloudTableSignature("game_challenges_primary", primarySig)
            }
            val ranFallback = !fetchPrimary || fetchFallbackFull || !fallbackSinceIso.isNullOrBlank() ||
                !supabaseService.lastChallengesPrimarySucceeded || supabaseService.lastChallengesFallbackSucceeded
            if (fallbackSig != null && (!ranFallback || supabaseService.lastChallengesFallbackSucceeded)) {
                appPreferences.setCloudTableSignature("game_challenges_fallback", fallbackSig)
            }
            if (supabaseService.lastChallengesFallbackSucceeded) {
                val newCursor = supabaseService.lastChallengesFallbackMaxCreatedAt
                    ?.takeIf { it.isNotBlank() }
                    ?: if (remoteChallenges.isEmpty()) parseSigSecondary(fallbackSig) else null
                if (!newCursor.isNullOrBlank()) {
                    appPreferences.setCloudTableSignature("game_challenges_fallback_iso", newCursor)
                }
            }
        }

        if (remoteChallenges.isNotEmpty()) {
            withContext(Dispatchers.Main) {
                repository.mergeRemoteGameChallenges(remoteChallenges)
            }
        }
    }

    fun refreshGameChallengesFromCloud(force: Boolean = false) {
        if (!supabaseService.isConfigured()) return
        val isStaff = hasStaffAuthority()
        if (!isStaff && _maintenanceMode.value.enabled) return
        val now = System.currentTimeMillis()
        val lastProbe = lastGameChallengesFetchMillis
        val cooldownMs = if (isStaff) 60_000L else 15 * 60_000L
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Always flush outbound writes immediately even during read cooldown
                flushPendingGameChallengeSyncs()
                if (!force && lastProbe > 0L && (now - lastProbe) < cooldownMs) return@launch

                flushPendingDeletedTombstones()
                val (pullDeleted, deletedSig) = shouldPullCloudTable(
                    cacheKey = "deleted_tombstones",
                    tablePathWithFilter = "speaking_evaluations?student_id=eq.DELETED_ENTITY_SYNC",
                    keyColumn = "target_phrase,created_at",
                    orderParam = "created_at.desc",
                    force = force,
                    maxCacheAgeMillis = if (isStaff) 30 * 60_000L else 24 * 60 * 60_000L
                )
                if (pullDeleted) {
                    val remoteDeleted = supabaseService.fetchDeletedEntityTombstones()
                    if (remoteDeleted.isNotEmpty() || deletedSig?.startsWith("0|") == true) {
                        markCloudTableSynced("deleted_tombstones", deletedSig)
                    }
                    if (remoteDeleted.isNotEmpty()) {
                        val protectedSubIds = appPreferences.getPendingExamSubmissionSyncIds()
                        val protectedStdIds = protectedSubmissionStudentIds()
                        withContext(Dispatchers.Main) {
                            repository.applyDeletedTombstones(
                                remoteKeys = remoteDeleted,
                                protectedSubmissionIds = protectedSubIds,
                                protectedStudentIds = protectedStdIds
                            )
                        }
                    }
                }
                syncGameChallengesInternal(isStaff = isStaff, force = force)
            } catch (_: Exception) {}
        }
    }

    fun refreshExamsFromCloud(force: Boolean = false) {
        if (!supabaseService.isConfigured()) return
        val isStaff = hasStaffAuthority()
        if (!isStaff && _maintenanceMode.value.enabled) return
        val now = System.currentTimeMillis()
        val cooldownMs = if (isStaff) 45_000L else 20 * 60_000L
        viewModelScope.launch(Dispatchers.IO) {
            examSyncMutex.withLock {
                // Always flush outbound exam/submission writes immediately (never risk losing submissions)
                try { flushPendingExamSyncs() } catch (_: Exception) {}
                try { flushPendingExamSubmissionSyncs() } catch (_: Exception) {}
                if (!force && lastExamsFetchMillis > 0L && (now - lastExamsFetchMillis) < cooldownMs) {
                    return@withLock
                }
                try {
                    flushPendingDeletedTombstones()
                    val (pullDeleted, deletedSig) = shouldPullCloudTable(
                        cacheKey = "deleted_tombstones",
                        tablePathWithFilter = "speaking_evaluations?student_id=eq.DELETED_ENTITY_SYNC",
                        keyColumn = "target_phrase,created_at",
                        orderParam = "created_at.desc",
                        force = force,
                        maxCacheAgeMillis = if (isStaff) 15 * 60_000L else 24 * 60 * 60_000L
                    )
                    if (pullDeleted) {
                        val remoteDeleted = supabaseService.fetchDeletedEntityTombstones()
                        if (remoteDeleted.isNotEmpty() || deletedSig?.startsWith("0|") == true) {
                            markCloudTableSynced("deleted_tombstones", deletedSig)
                        }
                        if (remoteDeleted.isNotEmpty()) {
                            val protectedSubIds = appPreferences.getPendingExamSubmissionSyncIds()
                            val protectedStdIds = protectedSubmissionStudentIds()
                            withContext(Dispatchers.Main) {
                                repository.applyDeletedTombstones(
                                    remoteKeys = remoteDeleted,
                                    protectedSubmissionIds = protectedSubIds,
                                    protectedStudentIds = protectedStdIds
                                )
                            }
                        }
                    }
                } catch (_: Exception) {}
                var examsSyncOk = true
                try {
                    val (pullExams, examSig) = shouldPullCloudTable(
                        cacheKey = "exams",
                        tablePathWithFilter = "exams",
                        keyColumn = "id,title",
                        orderParam = "id.desc",
                        force = force,
                        maxCacheAgeMillis = if (isStaff) 5 * 60_000L else 15 * 60_000L
                    )
                    if (pullExams) {
                        val remoteExams = supabaseService.fetchExams()
                        examsSyncOk = supabaseService.lastExamsFetchComplete
                        if (examsSyncOk) {
                            markCloudTableSynced("exams", examSig)
                        }
                        if (remoteExams.isNotEmpty()) {
                            val protectedExamIds = appPreferences.getPendingExamSyncIds()
                            withContext(Dispatchers.Main) {
                                repository.mergeRemoteExams(remoteExams, protectedExamIds)
                            }
                        }
                    }
                } catch (_: Exception) {
                    examsSyncOk = false
                }
                try {
                    val curUser = repository.currentUser.value
                    val (subCacheKey, subSigPath) = buildExamSubmissionsSigFilter(isStaff, curUser.id)
                    val (pullSubs, subSig) = shouldPullCloudTable(
                        cacheKey = subCacheKey,
                        tablePathWithFilter = subSigPath,
                        keyColumn = "id,grading_status",
                        orderParam = "completed_at.desc.nullslast",
                        force = force,
                        maxCacheAgeMillis = if (isStaff) 10 * 60_000L else 30 * 60_000L
                    )
                    if (pullSubs) {
                        val remoteSubmissions = if (isStaff) {
                            supabaseService.fetchExamSubmissions()
                        } else {
                            supabaseService.fetchExamSubmissions(
                                studentIdFilter = curUser.id,
                                studentNameFilter = curUser.name
                            )
                        }
                        if (supabaseService.lastExamSubmissionsFetchComplete) {
                            markCloudTableSynced(subCacheKey, subSig)
                        }
                        if (remoteSubmissions.isNotEmpty()) {
                            val protectedSubmissionIds = appPreferences.getPendingExamSubmissionSyncIds()
                            val protectedStudentIds = protectedSubmissionStudentIds()
                            withContext(Dispatchers.Main) {
                                repository.mergeRemoteExamSubmissions(
                                    remoteSubmissions = remoteSubmissions,
                                    protectedSubmissionIds = protectedSubmissionIds,
                                    protectedStudentIds = protectedStudentIds
                                )
                            }
                        }
                    }
                } catch (_: Exception) {}
                if (examsSyncOk) {
                    lastExamsFetchMillis = System.currentTimeMillis()
                }
            }
        }
    }

    private val _showSupabaseModal = MutableStateFlow(false)
    val showSupabaseModal: StateFlow<Boolean> = _showSupabaseModal.asStateFlow()

    fun toggleSupabaseModal(show: Boolean) {
        if (show && !hasAdminAuthority()) {
            _showSupabaseModal.value = false
            return
        }
        _showSupabaseModal.value = show
    }

    fun connectSupabase(url: String, key: String) {
        if (!hasAdminAuthority()) {
            _supabaseStatus.value = com.example.data.remote.SupabaseConnectionState.Error("Access Restricted: Only Administrators can configure and connect the database.")
            return
        }
        viewModelScope.launch {
            _supabaseStatus.value = com.example.data.remote.SupabaseConnectionState.Connecting
            val result = supabaseService.testConnection(url, key)
            _supabaseStatus.value = result
            if (result is com.example.data.remote.SupabaseConnectionState.Connected) {
                val cleanKey = com.example.data.remote.SupabaseService.stripInvisibleChars(key).trim()
                appPreferences.saveSupabaseConfig(result.url, cleanKey)
                syncWithSupabase(force = true)
                val p = studentProfile.value
                supabaseService.syncStudentProgress(p.userId, p.xpPoints, p.coins, p.speakingScore, p.completedStagesCount)
            }
        }
    }

    // Reactive State from Repository
    val currentUser = repository.currentUser
    val isAdminSession = repository.isAdminSession
    val studentProfile = repository.studentProfile
    val worlds = repository.worlds
    val stages = repository.stages
    val speakingPrompts = repository.speakingPrompts
    val speakingWeeks = repository.speakingWeeks
    val roleplays = repository.roleplays
    val adventureWorlds = repository.adventureWorlds
    val adventureMissionTypes = repository.adventureMissionTypes
    val adventureProgress = repository.adventureProgress
    val adventureBadges = repository.adventureBadges
    val adventureLeaderboard = repository.adventureLeaderboard
    val pronunciationDrills = repository.pronunciationDrills
    val vocabularyWords = repository.vocabularyWords
    val grammarTopics = repository.grammarTopics
    val assignments = repository.assignments
    val submissions = repository.submissions
    val exams = repository.exams
    val examSubmissions = repository.examSubmissions
    val liveClasses = repository.liveClasses
    val announcements = repository.announcements
    val leaderboard = repository.leaderboard
    val badges = repository.badges
    val adminStudents = repository.adminStudents
    val adminTeachers = repository.adminTeachers
    val academicClasses = repository.academicClasses

    // Registration Permissions
    val allowStudentRegistration = repository.allowStudentRegistration
    val allowTeacherRegistration = repository.allowTeacherRegistration

    fun setAllowStudentRegistration(allow: Boolean) {
        if (!hasAdminAuthority()) return
        repository.setAllowStudentRegistration(allow)
    }

    fun setAllowTeacherRegistration(allow: Boolean) {
        if (!hasAdminAuthority()) return
        repository.setAllowTeacherRegistration(allow)
    }

    // Academic Class Management
    private var lastClassRefreshMillis: Long = 0L

    private suspend fun flushPendingClassSyncs() {
        if (!supabaseService.isConfigured()) return
        val pending = appPreferences.getPendingClassSyncs()
        for (className in pending) {
            val clean = className.trim()
            if (clean.isBlank()) {
                appPreferences.removePendingClassSync(className)
                continue
            }
            val tombstoneKey = DeletedEntityKeys.academicClass(clean)
            try { supabaseService.removeDeletedEntityTombstones(listOf(tombstoneKey)) } catch (_: Exception) { }
            val ok = supabaseService.saveAcademicClass(clean)
            if (ok) {
                appPreferences.removePendingClassSync(clean)
            }
        }
    }

    fun refreshAcademicClassesFromCloud(force: Boolean = false) {
        if (!supabaseService.isConfigured()) return
        val now = System.currentTimeMillis()
        val lastPersisted = maxOf(lastClassRefreshMillis, appPreferences.getCloudTableLastFetchMillis("academic_classes"))
        if (!force && lastPersisted > 0L && (now - lastPersisted) < 10 * 60_000L) return
        lastClassRefreshMillis = now
        viewModelScope.launch(Dispatchers.IO) {
            try {
                flushPendingClassSyncs()
                val (pullClasses, classesSig) = shouldPullCloudTable(
                    cacheKey = "academic_classes",
                    tablePathWithFilter = "speaking_evaluations?student_id=eq.ACADEMIC_CLASS_SYNC",
                    keyColumn = "target_phrase,created_at",
                    orderParam = "created_at.desc",
                    force = force,
                    maxCacheAgeMillis = 60 * 60_000L
                )
                if (!pullClasses) return@launch
                val remoteDeleted = try {
                    supabaseService.fetchDeletedEntityTombstones(prefixFilter = DeletedEntityKeys.PREFIX_CLASS)
                } catch (_: Exception) {
                    emptySet()
                }
                val remoteClasses = try {
                    supabaseService.fetchAcademicClasses()
                } catch (_: Exception) {
                    emptyList()
                }
                if (remoteClasses.isNotEmpty()) {
                    markCloudTableSynced("academic_classes", classesSig)
                }
                val deletedClassKeys = remoteDeleted.filter {
                    it.startsWith(DeletedEntityKeys.PREFIX_CLASS)
                }.toSet()
                val pendingClassNames = appPreferences.getPendingClassSyncs()
                withContext(Dispatchers.Main) {
                    repository.mergeRemoteClasses(
                        remoteClasses = remoteClasses,
                        deletedKeys = deletedClassKeys,
                        protectedClassNames = pendingClassNames
                    )
                }
            } catch (_: Exception) { }
        }
    }

    fun addClass(className: String): Boolean {
        if (!hasStaffAuthority()) return false
        val clean = className.trim()
        val added = repository.addClass(clean)
        if (added) {
            val tombstoneKey = DeletedEntityKeys.academicClass(clean)
            appPreferences.removePendingDeletedTombstones(listOf(tombstoneKey))
            appPreferences.enqueuePendingClassSync(clean)
            clearDeletedTombstonesInCloud(listOf(tombstoneKey))
            if (supabaseService.isConfigured()) {
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        supabaseService.removeDeletedEntityTombstones(listOf(tombstoneKey))
                        val ok = supabaseService.saveAcademicClass(clean)
                        if (ok) appPreferences.removePendingClassSync(clean)
                    } catch (_: Exception) { }
                }
            }
        }
        return added
    }

    fun deleteClass(className: String): Boolean {
        if (!hasStaffAuthority()) return false
        val clean = className.trim()
        val removed = repository.deleteClass(clean)
        if (removed) {
            appPreferences.removePendingClassSync(clean)
            persistDeletedTombstonesToCloud(listOf(DeletedEntityKeys.academicClass(clean)))
            if (supabaseService.isConfigured()) {
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        supabaseService.deleteAcademicClass(clean)
                    } catch (_: Exception) { }
                }
            }
        }
        return removed
    }

    // Dynamic Game Content Flows
    val wordMatchChallenges = repository.wordMatchChallenges
    val vocabularyModeConfigs = repository.vocabularyModeConfigs
    val vocabularyChallengeProgress = repository.vocabularyChallengeProgress
    val missingLettersChallenges = repository.missingLettersChallenges
    val missingLettersCategories = repository.missingLettersCustomCategories
    val sentenceBuilderPacks = repository.sentenceBuilderPacks
    val sentenceBuilderChallenges = repository.sentenceBuilderChallenges
    val listenChooseChallenges = repository.listenChooseChallenges
    val pronunciationBattleChallenges = repository.pronunciationBattleChallenges
    val fastVocabularyPacks = repository.fastVocabularyPacks
    val fastVocabularyProgress = repository.fastVocabularyProgress
    val fastVocabularyChallenges = repository.fastVocabularyChallenges
    val grammarChallengePacks = repository.grammarChallengePacks
    val grammarChallenges = repository.grammarChallenges
    val pictureVocabChallenges = repository.pictureVocabChallenges

    // Student Management helpers
    fun addStudent(
        name: String,
        email: String,
        batch: String,
        level: LearningLevel = LearningLevel.BEGINNER,
        notes: String = ""
    ) {
        if (!hasStaffAuthority()) return
        val created = repository.addStudent(name, email, batch, level, notes)
        if (created.email.isNotBlank()) {
            clearDeletedTombstonesInCloud(listOf(DeletedEntityKeys.studentEmail(created.email)))
        }
        val pendingItem = com.example.data.local.AppPreferences.PendingStudentSync(
            id = created.id,
            name = created.name,
            email = created.email,
            batch = created.batch,
            securityPin = created.securityPin,
            isActive = created.isActive,
            xpPoints = created.xpPoints,
            coins = 50,
            isUpdate = false,
            resetProgress = false
        )
        appPreferences.enqueuePendingStudentSync(pendingItem)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.saveStudentAccount(
                    id = created.id,
                    name = created.name,
                    email = created.email,
                    batch = created.batch,
                    securityPin = created.securityPin,
                    xpPoints = created.xpPoints,
                    coins = 50,
                    isActive = created.isActive
                )
                if (ok) appPreferences.removePendingStudentSyncId(created.id)
            }
        }
    }

    fun toggleStudentActive(studentId: String) {
        if (!hasStaffAuthority()) return
        repository.toggleStudentActive(studentId)
        val updated = repository.adminStudents.value.firstOrNull { it.id == studentId } ?: return
        appPreferences.enqueuePendingStudentSync(
            com.example.data.local.AppPreferences.PendingStudentSync(
                id = updated.id,
                name = updated.name,
                email = updated.email,
                batch = updated.batch,
                securityPin = updated.securityPin,
                isActive = updated.isActive,
                xpPoints = updated.xpPoints,
                coins = updated.xpPoints / 4,
                isUpdate = true,
                resetProgress = false
            )
        )
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.updateStudentAccount(updated, resetProgress = false)
                if (ok) appPreferences.removePendingStudentSyncId(updated.id)
            }
        }
    }

    fun updateStudent(student: StudentManagementInfo): Boolean {
        val actorRole = currentUser.value.role
        if (actorRole != Role.TEACHER && actorRole != Role.ADMIN && !isAdminSession.value) {
            return false
        }
        val result = repository.updateStudentAndResetIfClassChanged(student)
        if (result.classChanged && result.appliedToActivePanel) {
            resetStudentPanelViewModelState()
        }
        appPreferences.enqueuePendingStudentSync(
            com.example.data.local.AppPreferences.PendingStudentSync(
                id = result.updatedStudent.id,
                name = result.updatedStudent.name,
                email = result.updatedStudent.email,
                batch = result.updatedStudent.batch,
                securityPin = result.updatedStudent.securityPin,
                isActive = result.updatedStudent.isActive,
                xpPoints = if (result.classChanged) 0 else result.updatedStudent.xpPoints,
                coins = if (result.classChanged) 0 else (result.updatedStudent.xpPoints / 4),
                isUpdate = true,
                resetProgress = result.classChanged
            )
        )
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val ok = supabaseService.updateStudentAccount(
                        student = result.updatedStudent,
                        resetProgress = result.classChanged
                    )
                    if (ok) appPreferences.removePendingStudentSyncId(result.updatedStudent.id)
                    if (result.classChanged) {
                        supabaseService.syncAdventureProgress(
                            studentId = result.updatedStudent.id,
                            currentWorld = "Vocabulary Island",
                            completedLevels = 0,
                            totalStars = 0,
                            totalCoins = 0,
                            totalXp = 0
                        )
                        supabaseService.deleteStudentExamSubmissions(
                            studentId = result.updatedStudent.id,
                            studentName = result.updatedStudent.name,
                            clearedSubmissionIds = result.clearedSubmissionIds
                        )
                    }
                } catch (_: Exception) {}
            }
        }
        return true
    }

    fun awardStudentXpPoints(
        studentId: String,
        deltaXp: Int,
        reason: String = "",
        studentEmail: String = ""
    ): StudentManagementInfo? {
        val actorRole = currentUser.value.role
        if (actorRole != Role.TEACHER && actorRole != Role.ADMIN && !isAdminSession.value) {
            _cloudSyncNotice.value = "Only teachers or admins can award XP points."
            return null
        }
        val safeDelta = deltaXp.coerceIn(1, 500_000)
        val updated = repository.awardStudentXpPoints(
            studentId = studentId,
            deltaXp = safeDelta,
            reason = reason,
            studentEmail = studentEmail
        ) ?: run {
            _cloudSyncNotice.value = "Could not find this student to add XP. Please refresh and try again."
            return null
        }

        appPreferences.enqueuePendingStudentSync(
            com.example.data.local.AppPreferences.PendingStudentSync(
                id = updated.id,
                name = updated.name,
                email = updated.email,
                batch = updated.batch,
                securityPin = updated.securityPin,
                isActive = updated.isActive,
                xpPoints = updated.xpPoints,
                coins = updated.xpPoints / 4,
                isUpdate = true,
                resetProgress = false
            )
        )
        appPreferences.clearCloudTableSignature("students_staff")
        appPreferences.clearCloudTableSignature("students_std")

        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                var xpSaved = false
                var finalXp = updated.xpPoints
                try {
                    // Read live balance first so a teacher grant never restores XP the student already spent
                    val liveRemoteXp = supabaseService.fetchStudentXp(updated.id, updated.email)
                    if (liveRemoteXp != null && liveRemoteXp >= 0) {
                        val computed = (liveRemoteXp.toLong() + safeDelta.toLong())
                            .coerceAtMost(Int.MAX_VALUE.toLong())
                            .toInt()
                        if (computed != finalXp) {
                            finalXp = computed
                            withContext(Dispatchers.Main) {
                                repository.setStudentXpTotal(
                                    studentId = updated.id,
                                    newTotalXp = finalXp,
                                    studentEmail = updated.email
                                )
                            }
                        }
                    }
                    val xpOk = supabaseService.patchStudentXp(
                        studentId = updated.id,
                        studentEmail = updated.email,
                        xpPoints = finalXp
                    )
                    val progOk = supabaseService.patchStudentProgressXp(
                        studentId = updated.id,
                        studentEmail = updated.email,
                        xpPoints = finalXp
                    )
                    if (!xpOk) {
                        // Ensure student row exists if patch found no row yet
                        supabaseService.updateStudentAccount(
                            student = updated.copy(xpPoints = finalXp),
                            resetProgress = false
                        )
                    }
                    xpSaved = xpOk || progOk
                    if (xpSaved) {
                        appPreferences.removePendingStudentSyncId(updated.id)
                    }
                } catch (_: Exception) {}
                withContext(Dispatchers.Main) {
                    _cloudSyncNotice.value = if (xpSaved) {
                        "Added +$safeDelta XP to ${updated.name} (New total: $finalXp XP) & synced to database!"
                    } else {
                        "Added +$safeDelta XP locally for ${updated.name}. Will retry cloud sync automatically."
                    }
                }
            }
        } else {
            _cloudSyncNotice.value = "Added +$safeDelta XP to ${updated.name} locally (Connect Supabase to sync)."
        }
        return updated
    }

    private fun resetStudentPanelViewModelState() {
        ttsManager.stop()
        speechManager.reset()
        evaluationJob?.cancel()
        evaluationJob = null
        _lastEvaluation.value = null
        _isAiEvaluating.value = false
        _activePronunciationBattleTarget.value = null
        _celebrationReward.value = null
        _activeGame.value = null
        _activeRoleplay.value = null
        roleplayTurnIndex.value = 0
        _activeStudentExam.value = null
        _activeExamReview.value = null
        _activeExamCertificate.value = null
        _selectedAdventureWorld.value = null
        _activeAdventureLevel.value = null
        _activeAdventureMission.value = null
        _activePronunciationDrill.value = repository.pronunciationDrills.value.firstOrNull()
        _pendingNovaAttachments.value = emptyList()
        _novaAttachmentThumbnails.value = emptyMap()
        _novaGeminiModelUsed.value = ""
        _dailyStreakBonusClaimedToday.value = false
        _speakingSubTab.value = SpeakingSubTab.TOPICS_ROADMAP
        _currentStudentTab.value = StudentTab.HOME

        val initialTopic = repository.speakingPrompts.value.firstOrNull()
        _activeConversationTopic.value = initialTopic
        if (initialTopic != null) {
            loadNovaSession(initialTopic, autoSpeak = false)
        } else {
            _novaChatMessages.value = emptyList()
            _novaTurnCount.value = 1
            _novaCurrentHint.value = ""
            _novaCurrentExamples.value = emptyList()
        }
        loadNovaGeminiSession()
    }

    fun deleteStudent(studentId: String) {
        if (!hasStaffAuthority()) return
        val target = repository.adminStudents.value.firstOrNull { it.id == studentId }
        val targetEmail = target?.email.orEmpty()
        val tombstoneKeys = buildList {
            add(DeletedEntityKeys.student(studentId))
            if (targetEmail.isNotBlank()) add(DeletedEntityKeys.studentEmail(targetEmail))
        }
        repository.deleteStudent(studentId)
        persistDeletedTombstonesToCloud(tombstoneKeys)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                supabaseService.deleteStudentAccount(studentId, targetEmail)
            }
        }
    }

    fun createAssignment(
        title: String,
        instructions: String,
        targetClass: String,
        dueDate: String,
        topicType: String = "Speaking"
    ): Assignment {
        val teacherName = currentUser.value.name.ifBlank { "Faculty Instructor" }
        val asg = repository.addAssignment(
            title = title,
            instructions = instructions,
            targetClass = targetClass,
            dueDate = dueDate,
            teacherName = teacherName,
            topicType = topicType
        )
        appPreferences.enqueuePendingAssignmentSyncId(asg.id)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.saveAssignment(asg)
                if (ok) appPreferences.removePendingAssignmentSyncId(asg.id)
            }
        }
        return asg
    }

    // --- Exam Operations ---
    fun createExam(
        title: String,
        description: String,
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
        val teacherName = currentUser.value.name.ifBlank { "Prof. Eleanor Vance" }
        val created = repository.createExam(
            title = title,
            description = description,
            teacherName = teacherName,
            targetClass = targetClass,
            subjectCategory = subjectCategory,
            durationMinutes = durationMinutes,
            passingPercentage = passingPercentage,
            questions = questions,
            availableFromMillis = availableFromMillis,
            availableUntilMillis = availableUntilMillis,
            dueDate = dueDate,
            autoDeclareResults = autoDeclareResults
        )
        appPreferences.enqueuePendingExamSyncId(created.id)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val ok = supabaseService.saveExam(created)
                    if (ok) appPreferences.removePendingExamSyncId(created.id)
                } catch (_: Exception) {}
            }
        }
        return created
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
        val updated = repository.updateExam(
            examId = examId,
            title = title,
            description = description,
            targetClass = targetClass,
            subjectCategory = subjectCategory,
            durationMinutes = durationMinutes,
            passingPercentage = passingPercentage,
            questions = questions,
            availableFromMillis = availableFromMillis,
            availableUntilMillis = availableUntilMillis,
            dueDate = dueDate,
            autoDeclareResults = autoDeclareResults
        )
        if (updated != null) {
            appPreferences.enqueuePendingExamSyncId(updated.id)
            if (supabaseService.isConfigured()) {
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        val ok = supabaseService.saveExam(updated)
                        if (ok) appPreferences.removePendingExamSyncId(updated.id)
                    } catch (_: Exception) {}
                }
            }
        }
        return updated
    }

    fun setExamResultsDeclared(examId: String, declared: Boolean): Exam? {
        val updated = repository.setExamResultsDeclared(examId, declared)
        if (updated != null) {
            appPreferences.enqueuePendingExamSyncId(updated.id)
            if (supabaseService.isConfigured()) {
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        val ok = supabaseService.saveExam(updated)
                        if (ok) appPreferences.removePendingExamSyncId(updated.id)
                    } catch (_: Exception) {}
                }
            }
        }
        return updated
    }

    fun setExamResultDeclarationMode(examId: String, autoDeclareResults: Boolean): Exam? {
        val updated = repository.setExamResultDeclarationMode(examId, autoDeclareResults)
        if (updated != null) {
            appPreferences.enqueuePendingExamSyncId(updated.id)
            if (supabaseService.isConfigured()) {
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        val ok = supabaseService.saveExam(updated)
                        if (ok) appPreferences.removePendingExamSyncId(updated.id)
                    } catch (_: Exception) {}
                }
            }
        }
        return updated
    }

    fun deleteExam(examId: String) {
        repository.deleteExam(examId)
        persistDeletedTombstonesToCloud(listOf(DeletedEntityKeys.exam(examId)))
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    supabaseService.deleteExam(examId)
                } catch (_: Exception) {}
            }
        }
    }

    fun submitStudentExam(
        examId: String,
        selectedAnswers: Map<String, Int>,
        timeTakenSeconds: Int,
        writtenAnswers: Map<String, String> = emptyMap()
    ): ExamSubmission {
        val student = currentUser.value
        val fallbackExam = _activeStudentExam.value?.takeIf { it.id.trim() == examId.trim() }
        val submission = repository.submitExam(
            examId = examId,
            studentId = student.id,
            studentName = student.name,
            studentClass = student.studentClass,
            studentAvatar = student.avatarEmoji,
            selectedAnswers = selectedAnswers,
            timeTakenSeconds = timeTakenSeconds,
            writtenAnswers = writtenAnswers,
            fallbackExam = fallbackExam
        )
        appPreferences.enqueuePendingExamSubmissionSyncId(submission.id)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    submissionUploadMutex.withLock {
                        val ok = supabaseService.saveExamSubmission(submission)
                        if (ok) appPreferences.removePendingExamSubmissionSyncId(submission.id)
                    }
                } catch (_: Exception) {}
            }
        }
        return submission
    }

    fun gradeExamSubmission(
        submissionId: String,
        longAnswerScores: Map<String, Int>,
        teacherFeedback: String = ""
    ): ExamSubmission? {
        val graded = repository.gradeExamSubmission(
            submissionId = submissionId,
            longAnswerScores = longAnswerScores,
            teacherFeedback = teacherFeedback
        )
        if (graded != null) {
            appPreferences.enqueuePendingExamSubmissionSyncId(graded.id)
            if (supabaseService.isConfigured()) {
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        submissionUploadMutex.withLock {
                            val ok = supabaseService.saveExamSubmission(graded)
                            if (ok) appPreferences.removePendingExamSubmissionSyncId(graded.id)
                        }
                    } catch (_: Exception) {}
                }
            }
        }
        return graded
    }

    // Game Management helpers & Cloud Batch Sync
    private val pendingGameSyncMutex = Mutex()

    private fun encodeWordMatchExtraData(item: WordMatchChallenge): String {
        return org.json.JSONObject().apply {
            put("activityType", item.activityType)
            put("pictureEmoji", item.pictureEmoji)
            put("synonym", item.synonym)
            put("antonym", item.antonym)
            put("scrambleHint", item.scrambleHint)
        }.toString()
    }

    private fun WordMatchChallenge.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "WORD_MATCH",
        titleOrWord = word,
        hintOrMeaning = definition,
        category = category,
        options = distractors,
        extraData = encodeWordMatchExtraData(this),
        createdBy = createdBy
    )

    private fun MissingLettersChallenge.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "MISSING_LETTERS",
        titleOrWord = fullWord,
        hintOrMeaning = hint,
        category = category,
        extraData = org.json.JSONObject().apply {
            put("missingIndices", missingIndices.joinToString(","))
            put("xpReward", xpReward.coerceIn(0, 50000))
            put("coinReward", coinReward.coerceIn(0, 50000))
        }.toString(),
        createdBy = createdBy
    )

    private fun SentenceBuilderPack.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "SENTENCE_BUILDER_PACK",
        titleOrWord = title,
        hintOrMeaning = description,
        category = difficulty,
        correctIndex = xpReward,
        createdBy = createdBy
    )

    private fun SentenceBuilderChallenge.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "SENTENCE_BUILDER",
        titleOrWord = targetSentence,
        hintOrMeaning = hint,
        category = packId,
        extraData = assameseTranslation,
        createdBy = createdBy
    )

    private fun ListenChooseChallenge.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "LISTEN_CHOOSE",
        titleOrWord = audioScript,
        hintOrMeaning = question,
        options = options,
        correctIndex = correctIndex,
        extraData = org.json.JSONObject().apply {
            put("xpReward", xpReward.coerceIn(0, 50000))
            put("coinReward", coinReward.coerceIn(0, 50000))
        }.toString(),
        createdBy = createdBy
    )

    private fun PronunciationBattleChallenge.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "PRONUNCIATION_BATTLE",
        titleOrWord = challengeSentence,
        hintOrMeaning = targetPhonemeFocus,
        category = difficulty,
        extraData = org.json.JSONObject().apply {
            put("passingScore", passingScore)
            put("xpReward", xpReward.coerceIn(0, 50000))
            put("coinReward", coinReward.coerceIn(0, 50000))
        }.toString(),
        createdBy = createdBy
    )

    private fun FastVocabularyPack.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "FAST_VOCABULARY_PACK",
        titleOrWord = title,
        hintOrMeaning = description,
        category = themeStyle,
        correctIndex = xpReward,
        extraData = durationSeconds.toString(),
        createdBy = createdBy
    )

    private fun FastVocabularyChallenge.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "FAST_VOCABULARY",
        titleOrWord = word,
        hintOrMeaning = prompt,
        options = options,
        correctIndex = correctIndex,
        extraData = packId,
        createdBy = createdBy
    )

    private fun GrammarChallengePack.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "GRAMMAR_CHALLENGE_PACK",
        titleOrWord = title,
        hintOrMeaning = description,
        category = themeStyle,
        correctIndex = xpReward,
        createdBy = createdBy
    )

    private fun GrammarChallengeQuestion.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "GRAMMAR_CHALLENGE",
        titleOrWord = question,
        hintOrMeaning = explanation,
        category = category,
        options = options,
        correctIndex = correctIndex,
        extraData = packId,
        createdBy = createdBy
    )

    private fun PictureVocabChallenge.toSupabaseChallenge(): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "PICTURE_VOCAB",
        titleOrWord = word,
        hintOrMeaning = clue,
        category = emoji,
        options = options,
        correctIndex = xpReward.coerceIn(0, 5000),
        extraData = org.json.JSONObject().apply {
            put("phonetic", phonetic)
            put("xpReward", xpReward.coerceIn(0, 5000))
            put("coinReward", coinReward.coerceIn(0, 5000))
        }.toString(),
        createdBy = createdBy
    )

    private fun AdventureWorld.toSupabaseChallenge(author: String): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "ADVENTURE_WORLD",
        titleOrWord = name,
        hintOrMeaning = description,
        category = tagline,
        correctIndex = requiredTotalStars,
        extraData = org.json.JSONObject().apply {
            put("order", order)
            put("emoji", emoji)
            put("themeColorHex", themeColorHex)
            put("gradientStartHex", gradientStartHex)
            put("gradientEndHex", gradientEndHex)
            put("isUnlocked", isUnlocked)
        }.toString(),
        createdBy = author
    )

    private fun AdventureLevel.toSupabaseChallenge(author: String): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "ADVENTURE_LEVEL",
        titleOrWord = title,
        hintOrMeaning = description,
        category = worldId,
        correctIndex = xpReward,
        extraData = org.json.JSONObject().apply {
            put("worldId", worldId)
            put("levelNumber", levelNumber)
            put("iconEmoji", iconEmoji)
            put("coinsReward", coinsReward)
            put("requiredStars", requiredStars)
            put("isUnlocked", isUnlocked)
        }.toString(),
        createdBy = author
    )

    private fun AdventureMission.toSupabaseChallenge(author: String): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "ADVENTURE_MISSION",
        titleOrWord = title,
        hintOrMeaning = description,
        category = "$worldId::$levelId",
        options = options,
        correctIndex = xp,
        extraData = org.json.JSONObject().apply {
            put("worldId", worldId)
            put("levelId", levelId)
            put("missionType", type.name)
            put("missionTypeId", missionTypeId)
            put("customTypeName", customTypeName)
            put("customTypeEmoji", customTypeEmoji)
            put("targetSentence", targetSentence)
            put("correctAnswer", correctAnswer)
            put("clue", clue)
            put("xp", xp)
            put("coins", coins)
            put("audioPrompt", audioPrompt)
            put("explanation", explanation)
            put("scrambledWords", org.json.JSONArray(scrambledWords))
        }.toString(),
        createdBy = author
    )

    private fun AdventureMissionTypeConfig.toSupabaseChallenge(author: String): SupabaseGameChallenge = SupabaseGameChallenge(
        id = id,
        type = "ADVENTURE_MISSION_TYPE",
        titleOrWord = displayName,
        hintOrMeaning = emoji,
        category = baseType.name,
        options = emptyList(),
        correctIndex = 0,
        extraData = org.json.JSONObject().apply {
            put("baseType", baseType.name)
            put("emoji", emoji)
            put("isDefault", isDefault)
        }.toString(),
        createdBy = author
    )

    suspend fun flushPendingGameChallengeSyncs(): com.example.data.remote.SupabaseBatchSyncResult {
        if (!supabaseService.isConfigured()) {
            return com.example.data.remote.SupabaseBatchSyncResult(0, 0)
        }
        return pendingGameSyncMutex.withLock {
            val pending = appPreferences.getPendingGameChallengeSyncs()
            if (pending.isEmpty()) {
                return@withLock com.example.data.remote.SupabaseBatchSyncResult(0, 0)
            }
            val result = supabaseService.saveGameChallengesBatch(pending)
            val succeededIds = pending.map { it.id }.filterNot { it in result.failedIds }.toSet()
            appPreferences.removePendingGameChallengeSyncIds(succeededIds)
            if (succeededIds.isNotEmpty()) {
                invalidateGameChallengesCloudCache()
            }
            result
        }
    }

    private fun syncGameChallengesWithFallback(
        challenges: List<SupabaseGameChallenge>,
        itemLabel: String
    ) {
        if (challenges.isEmpty()) return
        appPreferences.enqueuePendingGameChallengeSyncs(challenges)
        if (!supabaseService.isConfigured()) {
            _cloudSyncNotice.value = "Saved locally. Connect Supabase in Admin Panel to sync games to students."
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val result = pendingGameSyncMutex.withLock {
                val pending = appPreferences.getPendingGameChallengeSyncs().ifEmpty { challenges }
                val res = supabaseService.saveGameChallengesBatch(pending)
                val succeededIds = pending.map { it.id }.filterNot { it in res.failedIds }.toSet()
                appPreferences.removePendingGameChallengeSyncIds(succeededIds)
                if (succeededIds.isNotEmpty()) {
                    invalidateGameChallengesCloudCache()
                }
                res
            }
            withContext(Dispatchers.Main) {
                val warningText = result.warning?.takeIf { it.isNotBlank() }
                _cloudSyncNotice.value = when {
                    result.allSucceeded && warningText == null -> {
                        if (result.savedCount == 1) {
                            "Synced $itemLabel to Supabase database! 🚀"
                        } else {
                            "Synced ${result.savedCount} $itemLabel to Supabase database! 🚀"
                        }
                    }
                    result.allSucceeded -> {
                        "Synced ${result.savedCount} $itemLabel (backup active: $warningText)"
                    }
                    else -> {
                        "Saved locally; ${result.failedIds.size}/${result.totalCount} failed DB sync (${result.errorSummary ?: "network error"}). Will retry automatically."
                    }
                }
            }
        }
    }

    private fun deleteGameChallengesWithCloud(ids: List<String>) {
        val cleanIds = ids.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return
        appPreferences.removePendingGameChallengeSyncIds(cleanIds.toSet())
        persistDeletedTombstonesToCloud(cleanIds.map { DeletedEntityKeys.challenge(it) })
        if (!supabaseService.isConfigured()) return
        viewModelScope.launch(Dispatchers.IO) {
            val deleted = if (cleanIds.size == 1) {
                supabaseService.deleteGameChallenge(cleanIds.first())
            } else {
                supabaseService.deleteGameChallengesBatch(cleanIds)
            }
            invalidateGameChallengesCloudCache()
            if (!deleted) {
                withContext(Dispatchers.Main) {
                    _cloudSyncNotice.value = "Removed locally; cloud delete queued via tombstone sync."
                }
            }
        }
    }

    fun bulkImportParsedGames(
        rows: List<com.example.util.ParsedGameImportRow>,
        authorName: String,
        grammarPackId: String,
        fastVocabPackId: String,
        adventureWorldId: String
    ): Int {
        if (rows.isEmpty()) return 0
        val cleanAuthor = authorName.trim().ifBlank { currentUser.value.name.ifBlank { "Faculty Instructor" } }
        var importedCount = 0
        val challengesToSync = mutableListOf<SupabaseGameChallenge>()

        val wmRows = rows.filterIsInstance<com.example.util.ParsedGameImportRow.WordMatchRow>()
        if (wmRows.isNotEmpty()) {
            val created = repository.addWordMatchChallengesBatch(wmRows, cleanAuthor)
            importedCount += created.size
            created.forEach { challengesToSync.add(it.toSupabaseChallenge()) }
        }

        val lcRows = rows.filterIsInstance<com.example.util.ParsedGameImportRow.ListenChooseRow>()
        if (lcRows.isNotEmpty()) {
            val created = repository.addListenChooseChallengesBatch(lcRows, cleanAuthor)
            importedCount += created.size
            created.forEach { challengesToSync.add(it.toSupabaseChallenge()) }
        }

        val pbRows = rows.filterIsInstance<com.example.util.ParsedGameImportRow.PronunciationBattleRow>()
        if (pbRows.isNotEmpty()) {
            val created = repository.addPronunciationBattleChallengesBatch(pbRows, cleanAuthor)
            importedCount += created.size
            created.forEach { challengesToSync.add(it.toSupabaseChallenge()) }
        }

        val fvRows = rows.filterIsInstance<com.example.util.ParsedGameImportRow.FastVocabularyRow>()
        if (fvRows.isNotEmpty()) {
            val created = repository.addFastVocabularyChallengesBatch(fvRows, cleanAuthor, fastVocabPackId)
            importedCount += created.size
            created.forEach { challengesToSync.add(it.toSupabaseChallenge()) }
        }

        val pvRows = rows.filterIsInstance<com.example.util.ParsedGameImportRow.PictureVocabRow>()
        if (pvRows.isNotEmpty()) {
            val created = repository.addPictureVocabChallengesBatch(pvRows, cleanAuthor)
            importedCount += created.size
            created.forEach { challengesToSync.add(it.toSupabaseChallenge()) }
        }

        val gcRows = rows.filterIsInstance<com.example.util.ParsedGameImportRow.GrammarChallengeRow>()
        if (gcRows.isNotEmpty()) {
            val created = repository.addGrammarChallengesBatch(gcRows, cleanAuthor, grammarPackId)
            importedCount += created.size
            created.forEach { challengesToSync.add(it.toSupabaseChallenge()) }
        }

        val advRows = rows.filterIsInstance<com.example.util.ParsedGameImportRow.EnglishAdventureRow>()
        if (advRows.isNotEmpty()) {
            val createdLevels = repository.addAdventureLevelsBatch(adventureWorldId, advRows)
            importedCount += createdLevels.size
            val updatedWorld = repository.adventureWorlds.value.find { it.id == adventureWorldId }
            if (updatedWorld != null) {
                _selectedAdventureWorld.value = updatedWorld
                if (createdLevels.isNotEmpty()) {
                    challengesToSync.add(updatedWorld.toSupabaseChallenge(cleanAuthor))
                }
            }
            createdLevels.forEach { lvl ->
                challengesToSync.add(lvl.toSupabaseChallenge(cleanAuthor))
                lvl.missions.forEach { mission ->
                    challengesToSync.add(mission.toSupabaseChallenge(cleanAuthor))
                }
            }
        }

        if (challengesToSync.isNotEmpty()) {
            syncGameChallengesWithFallback(challengesToSync, "game items")
        }
        return importedCount
    }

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
        val created = repository.addWordMatchChallenge(
            word = word,
            definition = definition,
            category = category,
            createdBy = createdBy,
            activityType = activityType,
            pictureEmoji = pictureEmoji,
            synonym = synonym,
            antonym = antonym,
            distractors = distractors,
            scrambleHint = scrambleHint
        )
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "'${created.word}'")
        return created
    }
    fun deleteWordMatchChallenge(id: String) {
        repository.deleteWordMatchChallenge(id)
        deleteGameChallengesWithCloud(listOf(id))
    }
    fun updateVocabularyModeConfig(config: VocabularyModeConfig) {
        repository.updateVocabularyModeConfig(config)
        val extra = org.json.JSONObject().apply {
            put("questionsPerRound", config.questionsPerRound)
            put("isEnabled", config.isEnabled)
        }.toString()
        val challenge = SupabaseGameChallenge(
            id = "vm_mode_${config.activityType.name}",
            type = "VOCAB_MODE_CONFIG",
            titleOrWord = config.title,
            hintOrMeaning = config.subtitle,
            category = config.activityType.name,
            correctIndex = config.xpReward,
            extraData = extra,
            createdBy = currentUser.value.name
        )
        syncGameChallengesWithFallback(listOf(challenge), "'${config.title}' settings")
    }
    fun recordVocabularyChallengeResult(
        activityType: VocabularyActivityType,
        correctCount: Int,
        totalCount: Int,
        xpAwarded: Int
    ) {
        repository.recordVocabularyChallengeResult(activityType, correctCount, totalCount, xpAwarded)
        val coins = (correctCount * 4).coerceAtLeast(5)
        rewardGameWin(xpAwarded, coins)
    }

    fun addMissingLettersChallenge(
        fullWord: String,
        hint: String,
        category: String = "General",
        createdBy: String,
        xpReward: Int = 40,
        coinReward: Int = 15
    ) {
        val created = repository.addMissingLettersChallenge(fullWord, hint, category, createdBy, xpReward, coinReward)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "'${created.fullWord}'")
    }
    fun deleteMissingLettersChallenge(id: String) {
        repository.deleteMissingLettersChallenge(id)
        deleteGameChallengesWithCloud(listOf(id))
    }
    fun addMissingLettersCategory(category: String): Boolean {
        val added = repository.addMissingLettersCategory(category)
        if (added) {
            clearDeletedTombstonesInCloud(listOf(DeletedEntityKeys.missingLettersCategory(category)))
        }
        return added
    }
    fun deleteMissingLettersCategory(category: String): Boolean {
        val removed = repository.deleteMissingLettersCategory(category)
        if (removed) {
            persistDeletedTombstonesToCloud(listOf(DeletedEntityKeys.missingLettersCategory(category)))
        }
        return removed
    }
    fun bulkImportMissingLetters(
        rows: List<Triple<String, String, String>>,
        createdBy: String
    ): Int {
        val createdItems = repository.bulkImportMissingLettersReturningItems(rows, createdBy)
        if (createdItems.isNotEmpty()) {
            syncGameChallengesWithFallback(
                challenges = createdItems.map { it.toSupabaseChallenge() },
                itemLabel = "Missing Letters items"
            )
        }
        return createdItems.size
    }

    fun addSentenceBuilderPack(
        title: String,
        description: String,
        difficulty: String = "Easy",
        xpReward: Int = 40,
        createdBy: String
    ): SentenceBuilderPack {
        val created = repository.addSentenceBuilderPack(title, description, difficulty, xpReward, createdBy)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "'${created.title}' pack")
        return created
    }

    fun updateSentenceBuilderPack(updated: SentenceBuilderPack) {
        repository.updateSentenceBuilderPack(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "'${updated.title}' pack")
    }

    fun deleteSentenceBuilderPack(packId: String) {
        val removedSentenceIds = repository.deleteSentenceBuilderPack(packId)
        deleteGameChallengesWithCloud(listOf(packId) + removedSentenceIds)
    }

    fun addSentenceBuilderChallenge(
        targetSentence: String,
        hint: String,
        assameseTranslation: String = "",
        createdBy: String,
        packId: String = "sb_pack_easy"
    ) {
        val created = repository.addSentenceBuilderChallenge(targetSentence, hint, assameseTranslation, createdBy, packId)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "Sentence Builder item")
    }

    fun bulkImportSentenceBuilders(
        rows: List<Triple<String, String, String>>,
        createdBy: String,
        packId: String = "sb_pack_easy"
    ): Int {
        val createdItems = repository.bulkImportSentenceBuildersReturningItems(rows, createdBy, packId)
        if (createdItems.isNotEmpty()) {
            syncGameChallengesWithFallback(
                challenges = createdItems.map { it.toSupabaseChallenge() },
                itemLabel = "Sentence Builder items"
            )
        }
        return createdItems.size
    }
    fun deleteSentenceBuilderChallenge(id: String) {
        repository.deleteSentenceBuilderChallenge(id)
        deleteGameChallengesWithCloud(listOf(id))
    }

    fun addListenChooseChallenge(
        audioScript: String,
        question: String,
        options: List<String>,
        correctIndex: Int,
        createdBy: String,
        xpReward: Int = 40,
        coinReward: Int = 15
    ) {
        val created = repository.addListenChooseChallenge(audioScript, question, options, correctIndex, createdBy, xpReward, coinReward)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "Listen & Choose item")
    }
    fun deleteListenChooseChallenge(id: String) {
        repository.deleteListenChooseChallenge(id)
        deleteGameChallengesWithCloud(listOf(id))
    }

    fun addPronunciationBattleChallenge(
        sentence: String,
        phonemeFocus: String,
        difficulty: String,
        passingScore: Int,
        createdBy: String,
        xpReward: Int = 60,
        coinReward: Int = 20
    ) {
        val created = repository.addPronunciationBattleChallenge(sentence, phonemeFocus, difficulty, passingScore, createdBy, xpReward, coinReward)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "Pronunciation Battle item")
    }
    fun deletePronunciationBattleChallenge(id: String) {
        repository.deletePronunciationBattleChallenge(id)
        deleteGameChallengesWithCloud(listOf(id))
    }

    fun addFastVocabularyPack(
        title: String,
        description: String,
        themeStyle: String = "Easy",
        durationSeconds: Int = 60,
        xpReward: Int = 40,
        createdBy: String
    ): FastVocabularyPack {
        val created = repository.addFastVocabularyPack(title, description, themeStyle, durationSeconds, xpReward, createdBy)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "'${created.title}' pack")
        return created
    }

    fun updateFastVocabularyPack(updated: FastVocabularyPack) {
        repository.updateFastVocabularyPack(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "'${updated.title}' pack")
    }

    fun deleteFastVocabularyPack(packId: String) {
        val removedQuestionIds = repository.deleteFastVocabularyPack(packId)
        deleteGameChallengesWithCloud(listOf(packId) + removedQuestionIds)
    }

    fun recordFastVocabularyResult(packId: String, correctCount: Int, totalCount: Int, xpAwarded: Int) {
        repository.recordFastVocabularyResult(packId, correctCount, totalCount, xpAwarded)
    }

    fun addFastVocabularyChallenge(
        word: String,
        prompt: String,
        options: List<String>,
        correctIndex: Int,
        createdBy: String,
        packId: String = "fv_pack_easy"
    ) {
        val created = repository.addFastVocabularyChallenge(word, prompt, options, correctIndex, createdBy, packId)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "'${created.word}'")
    }
    fun deleteFastVocabularyChallenge(id: String) {
        repository.deleteFastVocabularyChallenge(id)
        deleteGameChallengesWithCloud(listOf(id))
    }

    fun addGrammarChallengePack(
        title: String,
        description: String,
        themeStyle: String = "Tenses",
        xpReward: Int = 40,
        createdBy: String
    ): GrammarChallengePack {
        val created = repository.addGrammarChallengePack(title, description, themeStyle, xpReward, createdBy)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "'${created.title}' pack")
        return created
    }

    fun updateGrammarChallengePack(updated: GrammarChallengePack) {
        repository.updateGrammarChallengePack(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "'${updated.title}' pack")
    }

    fun deleteGrammarChallengePack(packId: String) {
        val removedQuestionIds = repository.deleteGrammarChallengePack(packId)
        deleteGameChallengesWithCloud(listOf(packId) + removedQuestionIds)
    }

    fun addGrammarChallenge(
        question: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        category: String,
        createdBy: String,
        packId: String = "gc_pack_tenses"
    ) {
        val created = repository.addGrammarChallenge(question, options, correctIndex, explanation, category, createdBy, packId)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "Grammar Challenge item")
    }
    fun deleteGrammarChallenge(id: String) {
        repository.deleteGrammarChallenge(id)
        deleteGameChallengesWithCloud(listOf(id))
    }

    fun updateWordMatchChallenge(updated: WordMatchChallenge) {
        repository.updateWordMatchChallenge(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "'${updated.word}'")
    }
    fun updateMissingLettersChallenge(updated: MissingLettersChallenge) {
        repository.updateMissingLettersChallenge(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "'${updated.fullWord}'")
    }
    fun updateAllMissingLettersRewards(xpReward: Int, coinReward: Int): Int {
        val updatedList = repository.updateAllMissingLettersRewards(xpReward, coinReward)
        if (updatedList.isNotEmpty()) {
            syncGameChallengesWithFallback(
                updatedList.map { it.toSupabaseChallenge() },
                "Missing Letters items (+${xpReward.coerceIn(0, 50000)} XP • +${coinReward.coerceIn(0, 50000)} Coins)"
            )
        }
        return updatedList.size
    }
    fun updateSentenceBuilderChallenge(updated: SentenceBuilderChallenge) {
        repository.updateSentenceBuilderChallenge(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "Sentence Builder item")
    }
    fun updateListenChooseChallenge(updated: ListenChooseChallenge) {
        repository.updateListenChooseChallenge(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "Listen & Choose item")
    }
    fun updateAllListenChooseRewards(xpReward: Int, coinReward: Int): Int {
        val updatedList = repository.updateAllListenChooseRewards(xpReward, coinReward)
        if (updatedList.isNotEmpty()) {
            syncGameChallengesWithFallback(
                updatedList.map { it.toSupabaseChallenge() },
                "Listen & Choose items (+${xpReward.coerceIn(0, 50000)} XP • +${coinReward.coerceIn(0, 50000)} Coins)"
            )
        }
        return updatedList.size
    }
    fun updatePronunciationBattleChallenge(updated: PronunciationBattleChallenge) {
        repository.updatePronunciationBattleChallenge(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "Pronunciation Battle item")
    }
    fun updateAllPronunciationBattleRewards(xpReward: Int, coinReward: Int): Int {
        val updatedList = repository.updateAllPronunciationBattleRewards(xpReward, coinReward)
        if (updatedList.isNotEmpty()) {
            syncGameChallengesWithFallback(
                updatedList.map { it.toSupabaseChallenge() },
                "Pronunciation Battle items (+${xpReward.coerceIn(0, 50000)} XP • +${coinReward.coerceIn(0, 50000)} Coins)"
            )
        }
        return updatedList.size
    }
    fun updateFastVocabularyChallenge(updated: FastVocabularyChallenge) {
        repository.updateFastVocabularyChallenge(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "'${updated.word}'")
    }
    fun updateGrammarChallenge(updated: GrammarChallengeQuestion) {
        repository.updateGrammarChallenge(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "Grammar Challenge item")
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
    ) {
        val created = repository.addPictureVocabChallenge(emoji, word, phonetic, clue, options, createdBy, xpReward, coinReward)
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge()), "'${created.word}'")
    }
    fun deletePictureVocabChallenge(id: String) {
        repository.deletePictureVocabChallenge(id)
        deleteGameChallengesWithCloud(listOf(id))
    }
    fun updatePictureVocabChallenge(updated: com.example.data.model.PictureVocabChallenge) {
        repository.updatePictureVocabChallenge(updated)
        syncGameChallengesWithFallback(listOf(updated.toSupabaseChallenge()), "'${updated.word}'")
    }
    fun updateAllPictureVocabRewards(xpReward: Int, coinReward: Int): Int {
        val updatedList = repository.updateAllPictureVocabRewards(xpReward, coinReward)
        if (updatedList.isNotEmpty()) {
            syncGameChallengesWithFallback(
                updatedList.map { it.toSupabaseChallenge() },
                "Picture Vocabulary items (+${xpReward.coerceIn(0, 5000)} XP • +${coinReward.coerceIn(0, 5000)} Coins)"
            )
        }
        return updatedList.size
    }

    // Navigation States
    private val _currentStudentTab = MutableStateFlow(StudentTab.HOME)
    val currentStudentTab: StateFlow<StudentTab> = _currentStudentTab.asStateFlow()

    private val _currentTeacherTab = MutableStateFlow(TeacherTab.DASHBOARD)
    val currentTeacherTab: StateFlow<TeacherTab> = _currentTeacherTab.asStateFlow()

    private val _currentAdminTab = MutableStateFlow(AdminTab.DASHBOARD)
    val currentAdminTab: StateFlow<AdminTab> = _currentAdminTab.asStateFlow()

    private val _speakingSubTab = MutableStateFlow(SpeakingSubTab.TOPICS_ROADMAP)
    val speakingSubTab: StateFlow<SpeakingSubTab> = _speakingSubTab.asStateFlow()

    // Active Interactive States
    private val _activeGame = MutableStateFlow<ActiveGameType?>(null)
    val activeGame: StateFlow<ActiveGameType?> = _activeGame.asStateFlow()

    private val _activeRoleplay = MutableStateFlow<RoleplayScenario?>(null)
    val activeRoleplay: StateFlow<RoleplayScenario?> = _activeRoleplay.asStateFlow()
    val roleplayTurnIndex = MutableStateFlow(0)

    // English Adventure Selection States
    private val _selectedAdventureWorld = MutableStateFlow<AdventureWorld?>(null)
    val selectedAdventureWorld: StateFlow<AdventureWorld?> = _selectedAdventureWorld.asStateFlow()

    private val _activeAdventureLevel = MutableStateFlow<AdventureLevel?>(null)
    val activeAdventureLevel: StateFlow<AdventureLevel?> = _activeAdventureLevel.asStateFlow()

    private val _activeAdventureMission = MutableStateFlow<AdventureMission?>(null)
    val activeAdventureMission: StateFlow<AdventureMission?> = _activeAdventureMission.asStateFlow()

    private val _activePronunciationDrill = MutableStateFlow<PronunciationDrill?>(
        repository.pronunciationDrills.value.find { it.wordOrSentence.equals("Specifically", ignoreCase = true) }
            ?: repository.pronunciationDrills.value.firstOrNull()
    )
    val activePronunciationDrill: StateFlow<PronunciationDrill?> = _activePronunciationDrill.asStateFlow()

    private val _activePronunciationBattleTarget = MutableStateFlow<String?>(null)
    val activePronunciationBattleTarget: StateFlow<String?> = _activePronunciationBattleTarget.asStateFlow()

    private var evaluationJob: kotlinx.coroutines.Job? = null

    // Speech Evaluation Result
    private val _lastEvaluation = MutableStateFlow<SpeakingEvaluation?>(null)
    val lastEvaluation: StateFlow<SpeakingEvaluation?> = _lastEvaluation.asStateFlow()

    // Real-Time Gemini AI Speech Evaluation State
    private val _isAiEvaluating = MutableStateFlow(false)
    val isAiEvaluating: StateFlow<Boolean> = _isAiEvaluating.asStateFlow()

    private val _geminiApiKey = MutableStateFlow(appPreferences.getCustomGeminiApiKey() ?: "")
    val geminiApiKey: StateFlow<String> = _geminiApiKey.asStateFlow()

    private val _isGeminiConfigured = MutableStateFlow(false)
    val isGeminiConfigured: StateFlow<Boolean> = _isGeminiConfigured.asStateFlow()

    private val _apiKeySource = MutableStateFlow("")
    val apiKeySource: StateFlow<String> = _apiKeySource.asStateFlow()

    private val _activeAiModel = MutableStateFlow(appPreferences.getSelectedAiModel())
    val activeAiModel: StateFlow<String> = _activeAiModel.asStateFlow()

    private val _aiVoiceReplyEnabled = MutableStateFlow(appPreferences.isAiVoiceReplyEnabled())
    val aiVoiceReplyEnabled: StateFlow<Boolean> = _aiVoiceReplyEnabled.asStateFlow()

    private val _aiProviderType = MutableStateFlow(appPreferences.getAiProviderType())
    val aiProviderType: StateFlow<String> = _aiProviderType.asStateFlow()

    private val _customEndpointUrl = MutableStateFlow(appPreferences.getCustomEndpointUrl())
    val customEndpointUrl: StateFlow<String> = _customEndpointUrl.asStateFlow()

    private val _customModelName = MutableStateFlow(appPreferences.getCustomModelName())
    val customModelName: StateFlow<String> = _customModelName.asStateFlow()

    private val _showAiKeyDialog = MutableStateFlow(false)
    val showAiKeyDialog: StateFlow<Boolean> = _showAiKeyDialog.asStateFlow()

    private val _isTestingKey = MutableStateFlow(false)
    val isTestingKey: StateFlow<Boolean> = _isTestingKey.asStateFlow()

    private val _aiKeyTestResult = MutableStateFlow<String?>(null)
    val aiKeyTestResult: StateFlow<String?> = _aiKeyTestResult.asStateFlow()

    private val _activeCoachQuestion = MutableStateFlow("Hi Alex! How was your weekend? Did you do anything fun or exciting?")
    val activeCoachQuestion: StateFlow<String> = _activeCoachQuestion.asStateFlow()

    private val _activeConversationTopic = MutableStateFlow<SpeakingPrompt?>(null)
    val activeConversationTopic: StateFlow<SpeakingPrompt?> = _activeConversationTopic.asStateFlow()

    // Nova AI Multi-Turn Dynamic Conversation State
    private val _novaChatMessages = MutableStateFlow<List<NovaChatMessage>>(emptyList())
    val novaChatMessages: StateFlow<List<NovaChatMessage>> = _novaChatMessages.asStateFlow()

    private val _novaTurnCount = MutableStateFlow(1)
    val novaTurnCount: StateFlow<Int> = _novaTurnCount.asStateFlow()

    private val _novaMilestoneTarget = MutableStateFlow(appPreferences.getNovaMilestoneTarget())
    val novaMilestoneTarget: StateFlow<Int> = _novaMilestoneTarget.asStateFlow()

    private val _novaCurrentHint = MutableStateFlow("")
    val novaCurrentHint: StateFlow<String> = _novaCurrentHint.asStateFlow()

    private val _novaCurrentExamples = MutableStateFlow<List<String>>(emptyList())
    val novaCurrentExamples: StateFlow<List<String>> = _novaCurrentExamples.asStateFlow()

    // Nova Gemini-style General AI Assistant State
    private val _novaGeminiMessages = MutableStateFlow<List<NovaChatMessage>>(emptyList())
    val novaGeminiMessages: StateFlow<List<NovaChatMessage>> = _novaGeminiMessages.asStateFlow()

    private val _novaGeminiHistory = MutableStateFlow<List<NovaGeminiChatSession>>(emptyList())
    val novaGeminiHistory: StateFlow<List<NovaGeminiChatSession>> = _novaGeminiHistory.asStateFlow()

    private val _activeNovaGeminiSessionId = MutableStateFlow("")
    val activeNovaGeminiSessionId: StateFlow<String> = _activeNovaGeminiSessionId.asStateFlow()

    private val _isNovaGeminiThinking = MutableStateFlow(false)
    val isNovaGeminiThinking: StateFlow<Boolean> = _isNovaGeminiThinking.asStateFlow()

    private val _isNovaGeminiStreaming = MutableStateFlow(false)
    val isNovaGeminiStreaming: StateFlow<Boolean> = _isNovaGeminiStreaming.asStateFlow()

    private var novaGeminiJob: kotlinx.coroutines.Job? = null

    private val _novaGeminiMode = MutableStateFlow("General AI")
    val novaGeminiMode: StateFlow<String> = _novaGeminiMode.asStateFlow()

    private val _novaGeminiLanguage = MutableStateFlow(appPreferences.getNovaGeminiLanguage())
    val novaGeminiLanguage: StateFlow<String> = _novaGeminiLanguage.asStateFlow()

    private val _novaGeminiModelUsed = MutableStateFlow("")
    val novaGeminiModelUsed: StateFlow<String> = _novaGeminiModelUsed.asStateFlow()

    private val _pendingNovaAttachments = MutableStateFlow<List<com.example.util.NovaAttachment>>(emptyList())
    val pendingNovaAttachments: StateFlow<List<com.example.util.NovaAttachment>> = _pendingNovaAttachments.asStateFlow()

    private val _novaAttachmentThumbnails = MutableStateFlow<Map<String, android.graphics.Bitmap>>(emptyMap())
    val novaAttachmentThumbnails: StateFlow<Map<String, android.graphics.Bitmap>> = _novaAttachmentThumbnails.asStateFlow()

    // Celebration modal state
    private val _celebrationReward = MutableStateFlow<Pair<Int, Int>?>(null) // XP, Coins
    val celebrationReward: StateFlow<Pair<Int, Int>?> = _celebrationReward.asStateFlow()

    private val _dailyStreakBonusClaimedToday = MutableStateFlow(false)
    val dailyStreakBonusClaimedToday: StateFlow<Boolean> = _dailyStreakBonusClaimedToday.asStateFlow()

    // Engagement Suite State (Daily Missions, Streak Freeze, Word of the Day, Teacher Kudos, Game Mastery)
    private val _dailyMissionState = MutableStateFlow(
        DailyMissionState(date = LinguaQuestRepository.getTodayDateString())
    )
    val dailyMissionState: StateFlow<DailyMissionState> = _dailyMissionState.asStateFlow()

    private val _streakFreezes = MutableStateFlow(0)
    val streakFreezes: StateFlow<Int> = _streakFreezes.asStateFlow()

    private val _wordOfDayClaimedToday = MutableStateFlow(false)
    val wordOfDayClaimedToday: StateFlow<Boolean> = _wordOfDayClaimedToday.asStateFlow()

    private val _activeKudos = MutableStateFlow<TeacherKudos?>(null)
    val activeKudos: StateFlow<TeacherKudos?> = _activeKudos.asStateFlow()

    private val _totalKudosReceived = MutableStateFlow(0)
    val totalKudosReceived: StateFlow<Int> = _totalKudosReceived.asStateFlow()

    private val _gameMasteryRevision = MutableStateFlow(0)
    val gameMasteryRevision: StateFlow<Int> = _gameMasteryRevision.asStateFlow()

    private var lastKudosCheckMillis: Long = 0L

    // Authentication State (restores automatically from persistent storage)
    private val _isLoggedIn = MutableStateFlow(appPreferences.isLoggedIn())
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    // Role Switcher Dialog
    private val _showRoleSwitcher = MutableStateFlow(false)
    val showRoleSwitcher: StateFlow<Boolean> = _showRoleSwitcher.asStateFlow()

    // Full-screen Student Exam Flow Overlays (rendered at Activity root for reliable edge-to-edge insets)
    private val _activeStudentExam = MutableStateFlow<Exam?>(null)
    val activeStudentExam: StateFlow<Exam?> = _activeStudentExam.asStateFlow()

    private val _activeExamReview = MutableStateFlow<Pair<Exam, ExamSubmission>?>(null)
    val activeExamReview: StateFlow<Pair<Exam, ExamSubmission>?> = _activeExamReview.asStateFlow()

    private val _activeExamCertificate = MutableStateFlow<ExamSubmission?>(null)
    val activeExamCertificate: StateFlow<ExamSubmission?> = _activeExamCertificate.asStateFlow()

    data class ExamAutoSubmitNotice(
        val exam: Exam,
        val submission: ExamSubmission,
        val answeredCount: Int,
        val totalQuestions: Int,
        val reason: com.example.util.ExamLeaveReason
    )

    data class ExamSubmittedPendingNotice(
        val exam: Exam,
        val submission: ExamSubmission
    )

    private val _examAutoSubmitNotice = MutableStateFlow<ExamAutoSubmitNotice?>(null)
    val examAutoSubmitNotice: StateFlow<ExamAutoSubmitNotice?> = _examAutoSubmitNotice.asStateFlow()

    private val _examSubmittedPendingNotice = MutableStateFlow<ExamSubmittedPendingNotice?>(null)
    val examSubmittedPendingNotice: StateFlow<ExamSubmittedPendingNotice?> = _examSubmittedPendingNotice.asStateFlow()

    val pendingClassRecap: StateFlow<ClassTransitionRecap?> = repository.pendingClassRecap
    val lastClassRecap: StateFlow<ClassTransitionRecap?> = repository.lastClassRecap
    fun dismissClassRecap() {
        repository.dismissPendingClassRecap()
    }
    fun openSavedClassRecap() {
        repository.openSavedClassRecap()
    }

    private val _forceLogoutNotice = MutableStateFlow<String?>(null)
    val forceLogoutNotice: StateFlow<String?> = _forceLogoutNotice.asStateFlow()
    fun clearForceLogoutNotice() {
        _forceLogoutNotice.value = null
    }

    fun openStudentExam(exam: Exam) {
        _examAutoSubmitNotice.value = null
        _examSubmittedPendingNotice.value = null
        _activeStudentExam.value = exam
    }

    fun closeStudentExam() {
        _activeStudentExam.value = null
    }

    fun showExamAutoSubmitNotice(
        exam: Exam,
        submission: ExamSubmission,
        answeredCount: Int,
        totalQuestions: Int,
        reason: com.example.util.ExamLeaveReason
    ) {
        _examAutoSubmitNotice.value = ExamAutoSubmitNotice(
            exam = exam,
            submission = submission,
            answeredCount = answeredCount,
            totalQuestions = totalQuestions,
            reason = reason
        )
    }

    fun dismissExamAutoSubmitNotice() {
        _examAutoSubmitNotice.value = null
    }

    fun showExamSubmittedPendingNotice(exam: Exam, submission: ExamSubmission) {
        _examSubmittedPendingNotice.value = ExamSubmittedPendingNotice(
            exam = exam,
            submission = submission
        )
    }

    fun dismissExamSubmittedPendingNotice() {
        _examSubmittedPendingNotice.value = null
    }

    fun openExamReview(exam: Exam, submission: ExamSubmission) {
        _activeExamReview.value = Pair(exam, submission)
    }

    fun closeExamReview() {
        _activeExamReview.value = null
    }

    fun openExamCertificate(submission: ExamSubmission) {
        _activeExamCertificate.value = submission
    }

    fun closeExamCertificate() {
        _activeExamCertificate.value = null
    }

    init {
        // 1. Ensure any legacy plaintext staff credentials are migrated to salted PBKDF2 hashes
        appPreferences.hasCustomAdminCredentials()

        // 2. Seamless Session Restoration: Keep users logged in across app restarts
        if (appPreferences.isLoggedIn()) {
            val savedUser = appPreferences.getSavedUser()
            if (savedUser != null) {
                val refreshedUser = if (savedUser.role == Role.STUDENT) {
                    val latestStudent = repository.adminStudents.value.find {
                        it.id == savedUser.id || (savedUser.email.isNotBlank() && it.email.equals(savedUser.email, ignoreCase = true))
                    }
                    if (latestStudent != null) {
                        savedUser.copy(
                            name = latestStudent.name,
                            email = latestStudent.email,
                            batch = latestStudent.batch,
                            avatarEmoji = latestStudent.avatarEmoji,
                            isActive = latestStudent.isActive
                        )
                    } else savedUser
                } else savedUser
                repository.setCurrentUser(refreshedUser)
                when (refreshedUser.role) {
                    Role.STUDENT -> {
                        repository.applyPendingStudentPanelResetIfNeeded(refreshedUser.id, refreshedUser.email)
                        repository.setStudentProfileUserId(refreshedUser.id, refreshedUser.name)
                        appPreferences.saveSession(refreshedUser)
                        _currentStudentTab.value = StudentTab.HOME
                    }
                    Role.TEACHER -> {
                        _currentTeacherTab.value = TeacherTab.DASHBOARD
                    }
                    Role.ADMIN -> {
                        _currentAdminTab.value = AdminTab.DASHBOARD
                    }
                }
                _isLoggedIn.value = true
            }
        }

        // 3. Collect speech success and evaluate automatically (or send to Nova Gemini Assistant)
        viewModelScope.launch {
            speechManager.speechState.collect { state ->
                if (state is SpeechState.Success) {
                    val capturedSpeech = state.spokenText.trim()
                    val capturedAlternatives = state.alternatives
                    speechManager.reset()
                    if (capturedSpeech.isNotBlank()) {
                        if (_currentStudentTab.value == StudentTab.NOVA_AI) {
                            sendNovaGeminiMessage(capturedSpeech)
                        } else {
                            evaluateInputSpeech(
                                spoken = capturedSpeech,
                                isVoiceInput = true,
                                spokenAlternatives = capturedAlternatives
                            )
                        }
                    }
                }
            }
        }

        // 4. Initialize Gemini AI Key status
        _isGeminiConfigured.value = isGeminiApiKeyConfigured()
        _apiKeySource.value = getApiKeySourceDescription()

        // 5. Initialize default conversation topic and restore session quietly (never auto-speak on app launch/install)
        val initialTopic = repository.speakingPrompts.value.firstOrNull()
        if (initialTopic != null) {
            _activeConversationTopic.value = initialTopic
            loadNovaSession(initialTopic, autoSpeak = false)
        }
        loadNovaGeminiSession()

        // 6. Keep daily streak bonus claimed status synced whenever user changes
        viewModelScope.launch {
            currentUser.collect { user ->
                val studentId = user.id.ifBlank { "default_student" }
                val today = LinguaQuestRepository.getTodayDateString()
                _dailyStreakBonusClaimedToday.value = appPreferences.isDailyStreakBonusClaimedToday(studentId, today)
                _selectedStudentAvatarId.value = if (user.id.isNotBlank()) {
                    appPreferences.getStudentAvatarId(user.id)
                } else {
                    null
                }
                refreshEngagementStateLocal(studentId)
            }
        }

        // 7. Run signature-aware initial cloud sync (never force=true so students reuse local cache & stay low-egress)
        triggerCloudSync(force = false)
    }


    fun selectStudentTab(tab: StudentTab) {
        if (tab != StudentTab.PRACTICE && tab != StudentTab.NOVA_AI) {
            ttsManager.stop()
        }
        if (tab == StudentTab.PRACTICE) {
            _speakingSubTab.value = SpeakingSubTab.TOPICS_ROADMAP
        } else if (tab == StudentTab.NOVA_AI) {
            loadNovaGeminiSession()
        }
        _currentStudentTab.value = tab
        triggerCloudSync(force = false)
    }

    fun startTopicConversation(topic: SpeakingPrompt) {
        selectSpeakingSubTab(SpeakingSubTab.AI_PARTNER)
        selectConversationTopic(topic, autoSpeak = true)
    }

    fun selectTeacherTab(tab: TeacherTab) {
        ttsManager.stop()
        _currentTeacherTab.value = tab
        triggerCloudSync(force = false)
    }

    fun selectAdminTab(tab: AdminTab) {
        ttsManager.stop()
        _currentAdminTab.value = tab
        triggerCloudSync(force = false)
    }

    fun selectSpeakingSubTab(subTab: SpeakingSubTab) {
        if (_speakingSubTab.value != subTab) {
            ttsManager.stop()
        }
        evaluationJob?.cancel()
        evaluationJob = null
        _isAiEvaluating.value = false
        _speakingSubTab.value = subTab
        _currentStudentTab.value = StudentTab.PRACTICE
        _lastEvaluation.value = null
        speechManager.reset()
    }

    fun toggleRoleSwitcher(show: Boolean) {
        if (show && currentUser.value.role == Role.STUDENT && !isAdminSession.value) {
            _showRoleSwitcher.value = false
            return
        }
        _showRoleSwitcher.value = show
    }

    companion object {
        private const val DEFAULT_PREVIEW_ADMIN_PASSWORD = "admin123"
        private const val DEFAULT_PREVIEW_ADMIN_PIN = "9842"
        private const val DEFAULT_PREVIEW_ADMIN_QUICK_PIN = "1234"
        private val EMAIL_FORMAT_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    }

    @Volatile
    private var pendingVerifiedRoleSwitch: Role? = null

    private fun hasAdminAuthority(): Boolean {
        return isAdminSession.value || currentUser.value.role == Role.ADMIN
    }

    private fun hasStaffAuthority(): Boolean {
        return hasAdminAuthority() || currentUser.value.role == Role.TEACHER
    }

    data class AdminCredentialsSaveResult(
        val savedLocally: Boolean,
        val syncedToCloud: Boolean,
        val message: String
    )

    fun isCloudDatabaseConfigured(): Boolean = supabaseService.isConfigured()

    fun isAdminCredentialsPendingSync(): Boolean = appPreferences.isPendingAdminCredentialsSync()

    fun hasCustomAdminCredentials(): Boolean = appPreferences.hasCustomAdminCredentials()

    private fun matchesAdminIdentifier(idClean: String): Boolean {
        val savedEmail = appPreferences.getAdminEmail()?.trim()?.lowercase().orEmpty()
        return idClean == "admin@linguaquest.edu" ||
            idClean == "admin" ||
            idClean == "dean.arthur" ||
            (savedEmail.isNotBlank() && idClean == savedEmail) ||
            (repository.currentUser.value.role == Role.ADMIN &&
                idClean == repository.currentUser.value.email.trim().lowercase())
    }

    private fun buildAdminUser(): User {
        val current = repository.currentUser.value
        val savedName = appPreferences.getAdminName()
        val savedEmail = appPreferences.getAdminEmail()
        return User(
            id = "adm_001",
            name = savedName ?: if (current.role == Role.ADMIN) current.name else "Dean Arthur Pendelton",
            email = savedEmail ?: if (current.role == Role.ADMIN) current.email else "admin@linguaquest.edu",
            role = Role.ADMIN,
            avatarEmoji = "🛡️",
            batch = "Head of Academics",
            isActive = true,
            securityPin = ""
        )
    }

    private suspend fun applyRemoteAdminCredentialsIfNewer(
        remote: com.example.data.remote.SupabaseService.AdminCredentialsRecord
    ): Boolean {
        if (appPreferences.isPendingAdminCredentialsSync()) return false
        val localUpdated = appPreferences.getAdminCredentialsUpdatedAt()
        if (localUpdated > 0L && remote.updatedAtMillis > 0L && remote.updatedAtMillis < localUpdated) {
            return false
        }
        val effectiveUpdated = if (remote.updatedAtMillis > 0L) remote.updatedAtMillis else localUpdated.coerceAtLeast(1L)
        appPreferences.saveAdminCredentialsHashed(
            name = remote.name.takeIf { it.isNotBlank() },
            email = remote.email.takeIf { it.isNotBlank() },
            passwordHash = remote.passwordHash.takeIf { it.isNotBlank() },
            pinHash = remote.pinHash.takeIf { it.isNotBlank() },
            updatedAtMillis = effectiveUpdated,
            markPendingSync = false
        )
        if (repository.currentUser.value.role == Role.ADMIN) {
            val current = repository.currentUser.value
            val refreshed = current.copy(
                name = remote.name.takeIf { it.isNotBlank() } ?: current.name,
                email = remote.email.takeIf { it.isNotBlank() } ?: current.email,
                securityPin = ""
            )
            withContext(Dispatchers.Main) {
                repository.setCurrentUser(refreshed)
                appPreferences.saveSession(refreshed)
            }
        }
        return true
    }

    private suspend fun flushPendingAdminCredentialsSync(): Boolean {
        if (!supabaseService.isConfigured()) return false
        if (!appPreferences.isPendingAdminCredentialsSync()) return true
        val pwHash = appPreferences.getAdminPasswordHash().orEmpty()
        val pinHash = appPreferences.getAdminPinHash().orEmpty()
        if (pwHash.isBlank() && pinHash.isBlank()) {
            appPreferences.setPendingAdminCredentialsSync(false)
            return false
        }
        val record = com.example.data.remote.SupabaseService.AdminCredentialsRecord(
            name = appPreferences.getAdminName()
                ?: repository.currentUser.value.takeIf { it.role == Role.ADMIN }?.name
                ?: "Dean Arthur Pendelton",
            email = appPreferences.getAdminEmail()
                ?: repository.currentUser.value.takeIf { it.role == Role.ADMIN }?.email
                ?: "admin@linguaquest.edu",
            passwordHash = pwHash,
            pinHash = pinHash,
            updatedAtMillis = appPreferences.getAdminCredentialsUpdatedAt().coerceAtLeast(System.currentTimeMillis())
        )
        val ok = supabaseService.syncAdminCredentials(record)
        if (ok) {
            appPreferences.setPendingAdminCredentialsSync(false)
        }
        return ok
    }

    suspend fun refreshAdminCredentialsFromCloud(force: Boolean = false): Boolean {
        if (!supabaseService.isConfigured()) return false
        if (appPreferences.isPendingAdminCredentialsSync() && hasAdminAuthority()) {
            return flushPendingAdminCredentialsSync()
        }
        val remote = supabaseService.fetchAdminCredentials()
        if (remote != null) {
            return applyRemoteAdminCredentialsIfNewer(remote)
        }
        // Back up pre-existing local custom admin hashes automatically if database row doesn't exist yet
        if (appPreferences.hasCustomAdminCredentials() && hasAdminAuthority()) {
            val pwHash = appPreferences.getAdminPasswordHash().orEmpty()
            val pinHash = appPreferences.getAdminPinHash().orEmpty()
            if (pwHash.isNotBlank() || pinHash.isNotBlank()) {
                val backupRecord = com.example.data.remote.SupabaseService.AdminCredentialsRecord(
                    name = appPreferences.getAdminName()
                        ?: repository.currentUser.value.takeIf { it.role == Role.ADMIN }?.name
                        ?: "Dean Arthur Pendelton",
                    email = appPreferences.getAdminEmail()
                        ?: repository.currentUser.value.takeIf { it.role == Role.ADMIN }?.email
                        ?: "admin@linguaquest.edu",
                    passwordHash = pwHash,
                    pinHash = pinHash,
                    updatedAtMillis = appPreferences.getAdminCredentialsUpdatedAt().coerceAtLeast(System.currentTimeMillis())
                )
                return supabaseService.syncAdminCredentials(backupRecord)
            }
        }
        return false
    }

    private fun verifyAdminSecret(candidate: String): Boolean {
        val clean = candidate.trim()
        if (clean.isBlank()) return false
        if (appPreferences.hasCustomAdminCredentials()) {
            return appPreferences.verifyAdminPassword(clean) || appPreferences.verifyAdminPin(clean)
        }
        // Unconfigured preview-only defaults until administrator sets custom credentials
        return com.example.util.SecurityUtils.constantTimeEquals(clean, DEFAULT_PREVIEW_ADMIN_PASSWORD) ||
            com.example.util.SecurityUtils.constantTimeEquals(clean, DEFAULT_PREVIEW_ADMIN_PIN) ||
            com.example.util.SecurityUtils.constantTimeEquals(clean, DEFAULT_PREVIEW_ADMIN_QUICK_PIN)
    }

    private fun verifyAccountSecret(candidate: String, storedSecret: String): Boolean {
        val cleanCandidate = candidate.trim()
        val cleanStored = storedSecret.trim()
        if (cleanCandidate.isBlank() || cleanStored.isBlank()) return false
        return com.example.util.SecurityUtils.verifySecret(cleanCandidate, cleanStored)
    }

    private val _showAdminCredentialsModal = MutableStateFlow(false)
    val showAdminCredentialsModal: StateFlow<Boolean> = _showAdminCredentialsModal.asStateFlow()

    fun toggleAdminCredentialsModal(show: Boolean) {
        if (show && !hasAdminAuthority()) {
            _showAdminCredentialsModal.value = false
            return
        }
        _showAdminCredentialsModal.value = show
        if (show && supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                refreshAdminCredentialsFromCloud(force = true)
            }
        }
    }

    suspend fun updateAdminCredentialsAsync(
        name: String,
        email: String,
        newPassword: String,
        newPin: String
    ): AdminCredentialsSaveResult = withContext(Dispatchers.IO) {
        if (!hasAdminAuthority()) {
            return@withContext AdminCredentialsSaveResult(
                savedLocally = false,
                syncedToCloud = false,
                message = "Only administrators can update admin credentials."
            )
        }
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        val cleanPassword = newPassword.trim()
        val cleanPin = newPin.trim()

        if (cleanName.isBlank()) {
            return@withContext AdminCredentialsSaveResult(false, false, "Administrator name cannot be empty.")
        }
        if (cleanEmail.isBlank() || (cleanEmail.contains("@") && !isValidEmailFormat(cleanEmail))) {
            return@withContext AdminCredentialsSaveResult(false, false, "Please enter a valid admin email or login identifier.")
        }
        if (cleanPassword.isNotEmpty() && cleanPassword.length < 4) {
            return@withContext AdminCredentialsSaveResult(false, false, "Password must be at least 4 characters.")
        }
        if (cleanPin.isNotEmpty() && cleanPin.length < 4) {
            return@withContext AdminCredentialsSaveResult(false, false, "Security PIN must be at least 4 digits.")
        }
        if (!appPreferences.hasCustomAdminCredentials() && (cleanPassword.length < 4 || cleanPin.length < 4)) {
            return@withContext AdminCredentialsSaveResult(false, false, "Please set both a password and a 4–6 digit security PIN.")
        }

        val now = System.currentTimeMillis()
        val passwordHash = if (cleanPassword.isNotEmpty()) {
            com.example.util.SecurityUtils.hashSecret(cleanPassword)
        } else {
            appPreferences.getAdminPasswordHash().orEmpty()
        }
        val pinHash = if (cleanPin.isNotEmpty()) {
            com.example.util.SecurityUtils.hashSecret(cleanPin)
        } else {
            appPreferences.getAdminPinHash().orEmpty()
        }

        val current = currentUser.value
        val updated = current.copy(
            name = cleanName,
            email = cleanEmail,
            securityPin = ""
        )

        appPreferences.saveAdminCredentialsHashed(
            name = cleanName,
            email = cleanEmail,
            passwordHash = passwordHash,
            pinHash = pinHash,
            updatedAtMillis = now,
            markPendingSync = true
        )
        withContext(Dispatchers.Main) {
            repository.setCurrentUser(updated)
            appPreferences.saveSession(updated)
        }

        if (!supabaseService.isConfigured()) {
            return@withContext AdminCredentialsSaveResult(
                savedLocally = true,
                syncedToCloud = false,
                message = "Saved on this device only. Connect your Supabase database to sync admin credentials across devices."
            )
        }

        val record = com.example.data.remote.SupabaseService.AdminCredentialsRecord(
            name = cleanName,
            email = cleanEmail,
            passwordHash = passwordHash,
            pinHash = pinHash,
            updatedAtMillis = now
        )
        val cloudOk = supabaseService.syncAdminCredentials(record)
        if (cloudOk) {
            appPreferences.setPendingAdminCredentialsSync(false)
            AdminCredentialsSaveResult(
                savedLocally = true,
                syncedToCloud = true,
                message = "Admin credentials saved securely to database!"
            )
        } else {
            AdminCredentialsSaveResult(
                savedLocally = true,
                syncedToCloud = false,
                message = "Saved locally, but database sync failed. Will retry automatically when online."
            )
        }
    }

    fun updateAdminCredentials(
        name: String,
        email: String,
        newPassword: String,
        newPin: String
    ): Boolean {
        if (!hasAdminAuthority()) return false
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        val cleanPassword = newPassword.trim()
        val cleanPin = newPin.trim()
        if (cleanPassword.isNotEmpty() && cleanPassword.length < 4) return false
        if (cleanPin.isNotEmpty() && cleanPin.length < 4) return false
        if (!appPreferences.hasCustomAdminCredentials() && (cleanPassword.length < 4 || cleanPin.length < 4)) {
            return false
        }
        val now = System.currentTimeMillis()
        val passwordHash = if (cleanPassword.isNotEmpty()) {
            com.example.util.SecurityUtils.hashSecret(cleanPassword)
        } else {
            appPreferences.getAdminPasswordHash().orEmpty()
        }
        val pinHash = if (cleanPin.isNotEmpty()) {
            com.example.util.SecurityUtils.hashSecret(cleanPin)
        } else {
            appPreferences.getAdminPinHash().orEmpty()
        }
        val current = currentUser.value
        val updated = current.copy(
            name = cleanName.ifBlank { current.name },
            email = cleanEmail.ifBlank { current.email },
            securityPin = ""
        )
        repository.setCurrentUser(updated)
        appPreferences.saveAdminCredentialsHashed(
            name = updated.name,
            email = updated.email,
            passwordHash = passwordHash,
            pinHash = pinHash,
            updatedAtMillis = now,
            markPendingSync = true
        )
        appPreferences.saveSession(updated)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                flushPendingAdminCredentialsSync()
            }
        }
        return true
    }

    sealed class UnifiedLoginResult {
        data class Success(val role: Role, val user: User) : UnifiedLoginResult()
        data class Error(val message: String) : UnifiedLoginResult()
    }

    private fun isValidEmailFormat(email: String): Boolean {
        val clean = email.trim()
        return EMAIL_FORMAT_REGEX.matches(clean)
    }

    private suspend fun finalizeStudentLogin(matchedStudent: StudentManagementInfo): User {
        val studentUser = User(
            id = matchedStudent.id,
            name = matchedStudent.name,
            email = matchedStudent.email,
            role = Role.STUDENT,
            avatarEmoji = matchedStudent.avatarEmoji,
            batch = matchedStudent.batch,
            isActive = matchedStudent.isActive,
            securityPin = ""
        )
        withContext(Dispatchers.Main) {
            repository.setAdminSession(false)
            val pendingReset = repository.applyPendingStudentPanelResetIfNeeded(matchedStudent.id, matchedStudent.email)
            repository.setCurrentUser(studentUser)
            repository.setStudentProfileUserId(matchedStudent.id, matchedStudent.name)
            appPreferences.saveSession(studentUser)
            appPreferences.saveStudentProfile(repository.studentProfile.value)
            applyVoicePersonaForStudent(studentUser.id)
            if (pendingReset) {
                resetStudentPanelViewModelState()
            } else {
                val initialTopic = repository.speakingPrompts.value.firstOrNull()
                if (initialTopic != null) {
                    _activeConversationTopic.value = initialTopic
                    loadNovaSession(initialTopic, autoSpeak = false)
                }
                loadNovaGeminiSession()
            }
            _isLoggedIn.value = true
            _showRoleSwitcher.value = false
        }
        return studentUser
    }

    private suspend fun finalizeTeacherLogin(matchedTeacher: User): User {
        val sanitizedTeacher = matchedTeacher.copy(securityPin = "")
        withContext(Dispatchers.Main) {
            repository.setAdminSession(false)
            repository.setCurrentUser(sanitizedTeacher)
            appPreferences.saveSession(sanitizedTeacher)
            _isLoggedIn.value = true
            _showRoleSwitcher.value = false
        }
        return sanitizedTeacher
    }

    suspend fun unifiedLoginAsync(
        identifier: String,
        pinOrPassword: String,
        preferredRole: Role? = null
    ): UnifiedLoginResult = withContext(Dispatchers.IO) {
        val idClean = com.example.data.remote.SupabaseService.normalizeIdentifier(identifier)
        val secretClean = com.example.data.remote.SupabaseService.stripInvisibleChars(pinOrPassword).trim()

        if (idClean.isBlank() || secretClean.isBlank()) {
            return@withContext UnifiedLoginResult.Error("Please enter both email/ID and security PIN.")
        }

        // 1. Check Administrator Access (verifies salted PBKDF2 hashes; pulls latest cloud record if needed)
        var checkedRemoteAdminCredentials = false
        if (preferredRole == null || preferredRole == Role.ADMIN) {
            if (matchesAdminIdentifier(idClean) && verifyAdminSecret(secretClean)) {
                val adminUser = buildAdminUser()
                withContext(Dispatchers.Main) {
                    repository.setAdminSession(true)
                    repository.setCurrentUser(adminUser)
                    appPreferences.saveSession(adminUser)
                    _isLoggedIn.value = true
                    _showRoleSwitcher.value = false
                }
                triggerCloudSync(force = false)
                return@withContext UnifiedLoginResult.Success(Role.ADMIN, adminUser)
            }

            // Pull latest admin credentials from Supabase when logging in as Admin on a new device
            // or after password/email changes (zero extra egress for normal student/teacher logins).
            if (supabaseService.isConfigured() && (preferredRole == Role.ADMIN || matchesAdminIdentifier(idClean))) {
                checkedRemoteAdminCredentials = true
                val remoteAdmin = supabaseService.fetchAdminCredentials()
                if (remoteAdmin != null) {
                    applyRemoteAdminCredentialsIfNewer(remoteAdmin)
                    if (matchesAdminIdentifier(idClean) && verifyAdminSecret(secretClean)) {
                        val adminUser = buildAdminUser()
                        withContext(Dispatchers.Main) {
                            repository.setAdminSession(true)
                            repository.setCurrentUser(adminUser)
                            appPreferences.saveSession(adminUser)
                            _isLoggedIn.value = true
                            _showRoleSwitcher.value = false
                        }
                        triggerCloudSync(force = false)
                        return@withContext UnifiedLoginResult.Success(Role.ADMIN, adminUser)
                    }
                }
            }
        }

        var remoteLookupError: String? = null
        var remoteTeacherFoundButWrongPin = false
        var remoteStudentFoundButWrongPin = false
        var remoteAccountRemovedByAdmin = false

        // 2. Direct targeted cloud lookup so sign-in on another device never fails due to a busy background sync
        if (supabaseService.isConfigured()) {
            if (preferredRole == null || preferredRole == Role.TEACHER) {
                when (val lookup = supabaseService.fetchTeacherByIdentifier(idClean)) {
                    is com.example.data.remote.RemoteAccountLookup.Found -> {
                        val remoteTeacher = lookup.account
                        val idKey = DeletedEntityKeys.teacher(remoteTeacher.id)
                        val emailKey = if (remoteTeacher.email.isNotBlank()) DeletedEntityKeys.teacherEmail(remoteTeacher.email) else ""
                        val tombstoneKeys = listOf(idKey, emailKey).filter { it.isNotBlank() }
                        val tombstoneTimes = supabaseService.fetchMatchingDeletedTombstoneTimestamps(tombstoneKeys)
                        val genuinelyDeleted = com.example.data.remote.SupabaseService.isAccountDeletedByTombstones(
                            idKey = idKey,
                            emailKey = emailKey,
                            accountCreatedAtMillis = lookup.createdAtMillis,
                            tombstoneTimestamps = tombstoneTimes
                        )
                        if (!genuinelyDeleted) {
                            withContext(Dispatchers.Main) {
                                repository.clearDeletedTombstones(tombstoneKeys)
                                appPreferences.removePendingDeletedTombstones(tombstoneKeys)
                                repository.mergeRemoteTeachers(listOf(remoteTeacher))
                            }
                            if (tombstoneTimes.isNotEmpty()) {
                                viewModelScope.launch(Dispatchers.IO) {
                                    supabaseService.removeDeletedEntityTombstones(tombstoneTimes.keys)
                                }
                            }
                            if (verifyAccountSecret(secretClean, remoteTeacher.securityPin)) {
                                if (!remoteTeacher.isActive) {
                                    return@withContext UnifiedLoginResult.Error("This faculty account has been deactivated. Please contact Administration.")
                                }
                                val user = finalizeTeacherLogin(remoteTeacher)
                                triggerCloudSync(force = false)
                                return@withContext UnifiedLoginResult.Success(Role.TEACHER, user)
                            } else {
                                remoteTeacherFoundButWrongPin = true
                            }
                        } else {
                            remoteAccountRemovedByAdmin = true
                        }
                    }
                    is com.example.data.remote.RemoteAccountLookup.Error -> {
                        remoteLookupError = lookup.message
                    }
                    com.example.data.remote.RemoteAccountLookup.NotFound -> Unit
                }
            }

            if (preferredRole == null || preferredRole == Role.STUDENT) {
                when (val lookup = supabaseService.fetchStudentByIdentifier(idClean)) {
                    is com.example.data.remote.RemoteAccountLookup.Found -> {
                        val remoteStudent = lookup.account
                        val idKey = DeletedEntityKeys.student(remoteStudent.id)
                        val emailKey = if (remoteStudent.email.isNotBlank()) DeletedEntityKeys.studentEmail(remoteStudent.email) else ""
                        val tombstoneKeys = listOf(idKey, emailKey).filter { it.isNotBlank() }
                        val tombstoneTimes = supabaseService.fetchMatchingDeletedTombstoneTimestamps(tombstoneKeys)
                        val genuinelyDeleted = com.example.data.remote.SupabaseService.isAccountDeletedByTombstones(
                            idKey = idKey,
                            emailKey = emailKey,
                            accountCreatedAtMillis = lookup.createdAtMillis,
                            tombstoneTimestamps = tombstoneTimes
                        )
                        if (!genuinelyDeleted) {
                            withContext(Dispatchers.Main) {
                                repository.clearDeletedTombstones(tombstoneKeys)
                                appPreferences.removePendingDeletedTombstones(tombstoneKeys)
                                repository.mergeRemoteStudents(listOf(remoteStudent))
                            }
                            if (tombstoneTimes.isNotEmpty()) {
                                viewModelScope.launch(Dispatchers.IO) {
                                    supabaseService.removeDeletedEntityTombstones(tombstoneTimes.keys)
                                }
                            }
                            if (verifyAccountSecret(secretClean, remoteStudent.securityPin)) {
                                if (!remoteStudent.isActive) {
                                    return@withContext UnifiedLoginResult.Error("This student account has been deactivated. Please contact Administration.")
                                }
                                val studentUser = finalizeStudentLogin(remoteStudent)
                                triggerCloudSync(force = false)
                                return@withContext UnifiedLoginResult.Success(Role.STUDENT, studentUser)
                            } else {
                                remoteStudentFoundButWrongPin = true
                            }
                        } else {
                            remoteAccountRemovedByAdmin = true
                        }
                    }
                    is com.example.data.remote.RemoteAccountLookup.Error -> {
                        if (remoteLookupError == null) {
                            remoteLookupError = lookup.message
                        }
                    }
                    com.example.data.remote.RemoteAccountLookup.NotFound -> Unit
                }
            }

            if (remoteTeacherFoundButWrongPin || remoteStudentFoundButWrongPin) {
                return@withContext UnifiedLoginResult.Error("Incorrect security PIN for this registered account. Please check and try again.")
            }
        }

        // 3. Check local cached Faculty / Teacher Accounts (offline fallback or local-only mode)
        if (preferredRole == null || preferredRole == Role.TEACHER) {
            val teachers = repository.adminTeachers.value
            val matchedTeacher = teachers.find {
                (it.email.trim().lowercase() == idClean || it.id.trim().lowercase() == idClean) &&
                verifyAccountSecret(secretClean, it.securityPin)
            }
            if (matchedTeacher != null) {
                if (!matchedTeacher.isActive) {
                    return@withContext UnifiedLoginResult.Error("This faculty account has been deactivated. Please contact Administration.")
                }
                val user = finalizeTeacherLogin(matchedTeacher)
                triggerCloudSync(force = false)
                return@withContext UnifiedLoginResult.Success(Role.TEACHER, user)
            }
        }

        // 4. Check local cached Student Accounts (offline fallback or accounts pending upload)
        if (preferredRole == null || preferredRole == Role.STUDENT) {
            val students = repository.adminStudents.value
            val matchedStudent = students.find {
                (it.email.trim().lowercase() == idClean || it.id.trim().lowercase() == idClean) &&
                verifyAccountSecret(secretClean, it.securityPin)
            }
            if (matchedStudent != null) {
                if (!matchedStudent.isActive) {
                    return@withContext UnifiedLoginResult.Error("This student account has been deactivated. Please contact Administration.")
                }
                val studentUser = finalizeStudentLogin(matchedStudent)
                triggerCloudSync(force = false)
                return@withContext UnifiedLoginResult.Success(Role.STUDENT, studentUser)
            }
        }

        // 5. Fallback ONLY when default std_001 record does not exist in adminStudents
        val alexRecordMissing = repository.adminStudents.value.none {
            it.id == "std_001" || it.email.trim().lowercase() == "alex.morgan@linguaquest.edu"
        }
        if (alexRecordMissing &&
            (idClean == "alex.morgan@linguaquest.edu" || idClean == "alex") &&
            com.example.util.SecurityUtils.constantTimeEquals(secretClean, "1234")
        ) {
            val studentUser = User(
                id = "std_001",
                name = "Alex Morgan",
                email = "alex.morgan@linguaquest.edu",
                role = Role.STUDENT,
                avatarEmoji = "🦉",
                batch = AcademicClasses.DEFAULT_CLASS,
                isActive = true,
                securityPin = ""
            )
            withContext(Dispatchers.Main) {
                repository.setAdminSession(false)
                val pendingReset = repository.applyPendingStudentPanelResetIfNeeded(studentUser.id, studentUser.email)
                repository.setCurrentUser(studentUser)
                repository.setStudentProfileUserId(studentUser.id, studentUser.name)
                appPreferences.saveSession(studentUser)
                appPreferences.saveStudentProfile(repository.studentProfile.value)
                applyVoicePersonaForStudent(studentUser.id)
                if (pendingReset) {
                    resetStudentPanelViewModelState()
                }
                _isLoggedIn.value = true
                _showRoleSwitcher.value = false
            }
            return@withContext UnifiedLoginResult.Success(Role.STUDENT, studentUser)
        }

        // Final remote admin credential check if no teacher/student matched (handles custom admin email on a fresh device)
        if (!checkedRemoteAdminCredentials && supabaseService.isConfigured() && (preferredRole == null || preferredRole == Role.ADMIN)) {
            val remoteAdmin = supabaseService.fetchAdminCredentials()
            if (remoteAdmin != null) {
                applyRemoteAdminCredentialsIfNewer(remoteAdmin)
                if (matchesAdminIdentifier(idClean) && verifyAdminSecret(secretClean)) {
                    val adminUser = buildAdminUser()
                    withContext(Dispatchers.Main) {
                        repository.setAdminSession(true)
                        repository.setCurrentUser(adminUser)
                        appPreferences.saveSession(adminUser)
                        _isLoggedIn.value = true
                        _showRoleSwitcher.value = false
                    }
                    triggerCloudSync(force = false)
                    return@withContext UnifiedLoginResult.Success(Role.ADMIN, adminUser)
                }
            }
        }

        // Check if account email exists locally but PIN was incorrect
        val existingTeacher = repository.adminTeachers.value.find { it.email.trim().lowercase() == idClean || it.id.trim().lowercase() == idClean }
        val existingStudent = repository.adminStudents.value.find { it.email.trim().lowercase() == idClean || it.id.trim().lowercase() == idClean }
        if (existingTeacher != null || existingStudent != null || matchesAdminIdentifier(idClean)) {
            return@withContext UnifiedLoginResult.Error("Incorrect security PIN for this registered account. Please check and try again.")
        }

        if (remoteAccountRemovedByAdmin) {
            return@withContext UnifiedLoginResult.Error("This account was previously removed by your administrator. Please contact your school or create a new account.")
        }

        if (!supabaseService.isConfigured()) {
            return@withContext UnifiedLoginResult.Error("Cloud database is not connected on this device, so accounts created on another device cannot be verified. Ask your administrator to set SUPABASE_URL and SUPABASE_ANON_KEY in Secrets (or connect Supabase in the Admin panel) and try again.")
        }

        if (remoteLookupError != null) {
            return@withContext UnifiedLoginResult.Error("Could not reach the server to verify your account. Please check your internet connection and try again.")
        }

        if (supabaseService.lastStudentLookupSawEmptyTable) {
            return@withContext UnifiedLoginResult.Error("Could not verify your account because the cloud database returned no readable student records. Ask your administrator to run FIX_SUPABASE_DATABASE_PERMISSIONS.sql in Supabase to enable SELECT access.")
        }

        return@withContext UnifiedLoginResult.Error("No registered account found with email/ID: $idClean. Please check spelling or create an account.")
    }

    fun unifiedLogin(identifier: String, pinOrPassword: String): UnifiedLoginResult {
        val idClean = com.example.data.remote.SupabaseService.normalizeIdentifier(identifier)
        val secretClean = com.example.data.remote.SupabaseService.stripInvisibleChars(pinOrPassword).trim()

        if (idClean.isBlank() || secretClean.isBlank()) {
            return UnifiedLoginResult.Error("Please enter both email/ID and security PIN.")
        }

        // 1. Check Administrator Access (no backdoor once custom admin credentials are set)
        if (matchesAdminIdentifier(idClean) && verifyAdminSecret(secretClean)) {
            val adminUser = buildAdminUser()
            repository.setAdminSession(true)
            repository.setCurrentUser(adminUser)
            appPreferences.saveSession(adminUser)
            _isLoggedIn.value = true
            _showRoleSwitcher.value = false
            triggerCloudSync(force = false)
            return UnifiedLoginResult.Success(Role.ADMIN, adminUser)
        }

        // 2. Check Faculty / Teacher Accounts (strictly per-account PIN verification)
        val teachers = repository.adminTeachers.value
        val matchedTeacher = teachers.find {
            (it.email.trim().lowercase() == idClean || it.id.trim().lowercase() == idClean) &&
            verifyAccountSecret(secretClean, it.securityPin)
        }
        if (matchedTeacher != null) {
            if (!matchedTeacher.isActive) {
                return UnifiedLoginResult.Error("This faculty account has been deactivated. Please contact Administration.")
            }
            val sanitized = matchedTeacher.copy(securityPin = "")
            repository.setAdminSession(false)
            repository.setCurrentUser(sanitized)
            appPreferences.saveSession(sanitized)
            _isLoggedIn.value = true
            _showRoleSwitcher.value = false
            triggerCloudSync(force = false)
            return UnifiedLoginResult.Success(Role.TEACHER, sanitized)
        }

        // 3. Check Student Accounts (strictly per-account PIN verification)
        val students = repository.adminStudents.value
        val matchedStudent = students.find {
            (it.email.trim().lowercase() == idClean || it.id.trim().lowercase() == idClean) &&
            verifyAccountSecret(secretClean, it.securityPin)
        }
        if (matchedStudent != null) {
            if (!matchedStudent.isActive) {
                return UnifiedLoginResult.Error("This student account has been deactivated. Please contact Administration.")
            }
            val studentUser = User(
                id = matchedStudent.id,
                name = matchedStudent.name,
                email = matchedStudent.email,
                role = Role.STUDENT,
                avatarEmoji = matchedStudent.avatarEmoji,
                batch = matchedStudent.batch,
                isActive = matchedStudent.isActive,
                securityPin = ""
            )
            repository.setAdminSession(false)
            val pendingReset = repository.applyPendingStudentPanelResetIfNeeded(matchedStudent.id, matchedStudent.email)
            repository.setCurrentUser(studentUser)
            repository.setStudentProfileUserId(matchedStudent.id, matchedStudent.name)
            appPreferences.saveSession(studentUser)
            appPreferences.saveStudentProfile(repository.studentProfile.value)
            applyVoicePersonaForStudent(studentUser.id)
            if (pendingReset) {
                resetStudentPanelViewModelState()
            } else {
                val initialTopic = repository.speakingPrompts.value.firstOrNull()
                if (initialTopic != null) {
                    _activeConversationTopic.value = initialTopic
                    loadNovaSession(initialTopic, autoSpeak = false)
                }
                loadNovaGeminiSession()
            }
            _isLoggedIn.value = true
            _showRoleSwitcher.value = false
            triggerCloudSync(force = false)
            return UnifiedLoginResult.Success(Role.STUDENT, studentUser)
        }

        // Fallback ONLY when default std_001 record is absent from adminStudents
        val alexRecordMissing = repository.adminStudents.value.none {
            it.id == "std_001" || it.email.trim().lowercase() == "alex.morgan@linguaquest.edu"
        }
        if (alexRecordMissing &&
            (idClean == "alex.morgan@linguaquest.edu" || idClean == "alex") &&
            com.example.util.SecurityUtils.constantTimeEquals(secretClean, "1234")
        ) {
            val studentUser = User(
                id = "std_001",
                name = "Alex Morgan",
                email = "alex.morgan@linguaquest.edu",
                role = Role.STUDENT,
                avatarEmoji = "🦉",
                batch = AcademicClasses.DEFAULT_CLASS,
                isActive = true,
                securityPin = ""
            )
            repository.setAdminSession(false)
            val pendingReset = repository.applyPendingStudentPanelResetIfNeeded(studentUser.id, studentUser.email)
            repository.setCurrentUser(studentUser)
            repository.setStudentProfileUserId(studentUser.id, studentUser.name)
            appPreferences.saveSession(studentUser)
            appPreferences.saveStudentProfile(repository.studentProfile.value)
            applyVoicePersonaForStudent(studentUser.id)
            if (pendingReset) {
                resetStudentPanelViewModelState()
            }
            _isLoggedIn.value = true
            _showRoleSwitcher.value = false
            triggerCloudSync(force = false)
            return UnifiedLoginResult.Success(Role.STUDENT, studentUser)
        }

        // Trigger background sync in case this account was created in database
        viewModelScope.launch(Dispatchers.IO) { syncWithSupabase() }

        val anyTeacher = repository.adminTeachers.value.find { it.email.trim().lowercase() == idClean || it.id.trim().lowercase() == idClean }
        val anyStudent = repository.adminStudents.value.find { it.email.trim().lowercase() == idClean || it.id.trim().lowercase() == idClean }
        if (anyTeacher != null || anyStudent != null || idClean == "admin@linguaquest.edu" || idClean == "admin") {
            return UnifiedLoginResult.Error("Incorrect security PIN for this registered account. Please check and try again.")
        }

        return UnifiedLoginResult.Error("No account found with this email/ID. Please verify or try again.")
    }

    suspend fun registerStudentAsync(
        name: String,
        email: String,
        batch: String,
        pin: String
    ): UnifiedLoginResult = withContext(Dispatchers.IO) {
        if (!allowStudentRegistration.value) {
            return@withContext UnifiedLoginResult.Error("Student self-registration is currently restricted by Administrator.")
        }
        val cleanName = name.trim()
        val cleanEmail = com.example.data.remote.SupabaseService.normalizeIdentifier(email)
        val cleanBatch = batch.trim().ifBlank { AcademicClasses.DEFAULT_CLASS }
        val cleanPin = com.example.data.remote.SupabaseService.stripInvisibleChars(pin).trim()
        if (cleanName.isBlank() || cleanEmail.isBlank() || cleanPin.isBlank()) {
            return@withContext UnifiedLoginResult.Error("All fields and security PIN are required.")
        }
        if (!isValidEmailFormat(cleanEmail)) {
            return@withContext UnifiedLoginResult.Error("Please enter a valid email address.")
        }
        if (cleanPin.length < 4) {
            return@withContext UnifiedLoginResult.Error("Security PIN must be at least 4 digits.")
        }
        val localExisting = repository.adminStudents.value.find { it.email.trim().lowercase() == cleanEmail }
        if (localExisting != null) {
            return@withContext UnifiedLoginResult.Error("An account with this email already exists. Please Sign In.")
        }

        val hashedPin = com.example.util.SecurityUtils.hashSecret(cleanPin)
        var studentId = "std_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        var allowOverwriteDeletedGhost = false

        if (supabaseService.isConfigured()) {
            when (val existingLookup = supabaseService.fetchStudentByIdentifier(cleanEmail)) {
                is com.example.data.remote.RemoteAccountLookup.Found -> {
                    val existingRemote = existingLookup.account
                    val idKey = DeletedEntityKeys.student(existingRemote.id)
                    val emailKey = if (existingRemote.email.isNotBlank()) DeletedEntityKeys.studentEmail(existingRemote.email) else ""
                    val tombstoneKeys = listOf(idKey, emailKey).filter { it.isNotBlank() }
                    val tombstoneTimes = supabaseService.fetchMatchingDeletedTombstoneTimestamps(tombstoneKeys)
                    val genuinelyDeleted = com.example.data.remote.SupabaseService.isAccountDeletedByTombstones(
                        idKey = idKey,
                        emailKey = emailKey,
                        accountCreatedAtMillis = existingLookup.createdAtMillis,
                        tombstoneTimestamps = tombstoneTimes
                    )
                    if (!genuinelyDeleted) {
                        withContext(Dispatchers.Main) {
                            repository.clearDeletedTombstones(tombstoneKeys)
                            appPreferences.removePendingDeletedTombstones(tombstoneKeys)
                            repository.mergeRemoteStudents(listOf(existingRemote))
                        }
                        if (tombstoneTimes.isNotEmpty()) {
                            supabaseService.removeDeletedEntityTombstones(tombstoneTimes.keys)
                        }
                        return@withContext UnifiedLoginResult.Error("An account with this email already exists. Please Sign In.")
                    } else {
                        allowOverwriteDeletedGhost = true
                        studentId = existingRemote.id
                        supabaseService.removeDeletedEntityTombstones(tombstoneKeys)
                    }
                }
                is com.example.data.remote.RemoteAccountLookup.Error -> {
                    return@withContext UnifiedLoginResult.Error("Could not reach the server to create your account. Please check your internet connection and try again.")
                }
                com.example.data.remote.RemoteAccountLookup.NotFound -> {
                    supabaseService.removeDeletedEntityTombstones(listOf(DeletedEntityKeys.studentEmail(cleanEmail)))
                }
            }

            val saved = supabaseService.saveStudentAccount(
                id = studentId,
                name = cleanName,
                email = cleanEmail,
                batch = cleanBatch,
                securityPin = hashedPin,
                xpPoints = 100,
                coins = 50,
                isActive = true,
                allowOverwriteExistingEmail = allowOverwriteDeletedGhost
            )
            if (!saved) {
                val err = supabaseService.lastSyncError.orEmpty()
                val message = when {
                    err.contains("409") || err.contains("duplicate", ignoreCase = true) ->
                        "An account with this email already exists. Please Sign In."
                    err.contains("401") || err.contains("403") ->
                        "Could not save your account to the cloud database. Please contact your administrator."
                    else ->
                        "Could not save your account right now. Please check your internet connection and try again."
                }
                return@withContext UnifiedLoginResult.Error(message)
            }
        }

        val registeredUser = withContext(Dispatchers.Main) {
            val tombstoneKeys = listOf(
                DeletedEntityKeys.student(studentId),
                DeletedEntityKeys.studentEmail(cleanEmail)
            )
            repository.clearDeletedTombstones(tombstoneKeys)
            appPreferences.removePendingDeletedTombstones(tombstoneKeys)
            val user = repository.registerStudent(cleanName, cleanEmail, cleanBatch, hashedPin, customId = studentId)
            val sanitizedUser = user.copy(securityPin = "")
            repository.setCurrentUser(sanitizedUser)
            appPreferences.saveSession(sanitizedUser)
            appPreferences.saveStudentProfile(repository.studentProfile.value)
            applyVoicePersonaForStudent(studentId)
            _isLoggedIn.value = true
            _showRoleSwitcher.value = false
            sanitizedUser
        }
        triggerCloudSync(force = false)
        return@withContext UnifiedLoginResult.Success(Role.STUDENT, registeredUser)
    }

    fun registerStudent(name: String, email: String, batch: String, pin: String): UnifiedLoginResult {
        if (!allowStudentRegistration.value) {
            return UnifiedLoginResult.Error("Student self-registration is currently restricted by Administrator.")
        }
        val cleanName = name.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanBatch = batch.trim().ifBlank { AcademicClasses.DEFAULT_CLASS }
        val cleanPin = pin.trim()
        if (cleanName.isBlank() || cleanEmail.isBlank() || cleanPin.isBlank()) {
            return UnifiedLoginResult.Error("All fields and security PIN are required.")
        }
        if (!isValidEmailFormat(cleanEmail)) {
            return UnifiedLoginResult.Error("Please enter a valid email address.")
        }
        if (cleanPin.length < 4) {
            return UnifiedLoginResult.Error("Security PIN must be at least 4 digits.")
        }
        val existing = repository.adminStudents.value.find { it.email.trim().lowercase() == cleanEmail }
        if (existing != null) {
            return UnifiedLoginResult.Error("An account with this email already exists. Please Sign In.")
        }

        val hashedPin = com.example.util.SecurityUtils.hashSecret(cleanPin)
        val user = repository.registerStudent(cleanName, cleanEmail, cleanBatch, hashedPin)
        val sanitizedUser = user.copy(securityPin = "")
        clearDeletedTombstonesInCloud(listOf(DeletedEntityKeys.studentEmail(cleanEmail)))
        repository.setCurrentUser(sanitizedUser)
        appPreferences.saveSession(sanitizedUser)
        appPreferences.saveStudentProfile(repository.studentProfile.value)
        _isLoggedIn.value = true
        _showRoleSwitcher.value = false

        // Queue persistently so registration always reaches Supabase even on flaky networks
        appPreferences.enqueuePendingStudentSync(
            com.example.data.local.AppPreferences.PendingStudentSync(
                id = user.id,
                name = user.name,
                email = user.email,
                batch = user.batch,
                securityPin = hashedPin,
                isActive = true,
                xpPoints = 100,
                coins = 50,
                isUpdate = false,
                resetProgress = false
            )
        )
        viewModelScope.launch(Dispatchers.IO) {
            supabaseService.removeDeletedEntityTombstones(listOf(DeletedEntityKeys.studentEmail(cleanEmail)))
            val ok = supabaseService.saveStudentAccount(
                id = user.id,
                name = user.name,
                email = user.email,
                batch = user.batch,
                securityPin = hashedPin,
                xpPoints = 100,
                coins = 50,
                isActive = true,
                allowOverwriteExistingEmail = false
            )
            if (ok) appPreferences.removePendingStudentSyncId(user.id)
        }

        return UnifiedLoginResult.Success(Role.STUDENT, sanitizedUser)
    }

    fun registerTeacher(name: String, email: String, department: String, pin: String): UnifiedLoginResult {
        if (!allowTeacherRegistration.value) {
            return UnifiedLoginResult.Error("Faculty self-registration is currently restricted by Administrator.")
        }
        if (name.isBlank() || email.isBlank() || pin.isBlank()) {
            return UnifiedLoginResult.Error("All fields and security PIN are required.")
        }
        val cleanEmail = email.trim().lowercase()
        val existing = repository.adminTeachers.value.find { it.email.trim().lowercase() == cleanEmail }
        if (existing != null) {
            return UnifiedLoginResult.Error("A faculty account with this email already exists. Please Sign In.")
        }

        val user = repository.registerTeacher(name, email, department, pin)
        clearDeletedTombstonesInCloud(listOf(DeletedEntityKeys.teacherEmail(cleanEmail)))
        appPreferences.saveSession(user)
        _isLoggedIn.value = true
        _showRoleSwitcher.value = false

        appPreferences.enqueuePendingTeacherSync(
            com.example.data.local.AppPreferences.PendingTeacherSync(
                id = user.id,
                name = user.name,
                email = user.email,
                department = department,
                securityPin = pin,
                isActive = true
            )
        )
        viewModelScope.launch(Dispatchers.IO) {
            val ok = supabaseService.saveTeacherAccount(
                id = user.id,
                name = user.name,
                email = user.email,
                department = department,
                securityPin = pin,
                isActive = true
            )
            if (ok) appPreferences.removePendingTeacherSyncId(user.id)
        }

        return UnifiedLoginResult.Success(Role.TEACHER, user)
    }

    fun addTeacher(name: String, email: String, department: String, securityPin: String): User? {
        if (!hasAdminAuthority()) return null
        val teacher = repository.addTeacher(name, email, department, securityPin)
        if (teacher.email.isNotBlank()) {
            clearDeletedTombstonesInCloud(listOf(DeletedEntityKeys.teacherEmail(teacher.email)))
        }
        appPreferences.enqueuePendingTeacherSync(
            com.example.data.local.AppPreferences.PendingTeacherSync(
                id = teacher.id,
                name = teacher.name,
                email = teacher.email,
                department = department,
                securityPin = securityPin,
                isActive = true
            )
        )
        viewModelScope.launch(Dispatchers.IO) {
            val ok = supabaseService.saveTeacherAccount(
                id = teacher.id,
                name = teacher.name,
                email = teacher.email,
                department = department,
                securityPin = securityPin,
                isActive = true
            )
            if (ok) appPreferences.removePendingTeacherSyncId(teacher.id)
        }
        return teacher
    }

    fun updateTeacher(teacher: User) {
        if (!hasAdminAuthority()) return
        repository.updateTeacher(teacher)
        appPreferences.enqueuePendingTeacherSync(
            com.example.data.local.AppPreferences.PendingTeacherSync(
                id = teacher.id,
                name = teacher.name,
                email = teacher.email,
                department = teacher.batch,
                securityPin = teacher.securityPin,
                isActive = teacher.isActive
            )
        )
        viewModelScope.launch(Dispatchers.IO) {
            val ok = supabaseService.saveTeacherAccount(
                id = teacher.id,
                name = teacher.name,
                email = teacher.email,
                department = teacher.batch,
                securityPin = teacher.securityPin,
                isActive = teacher.isActive
            )
            if (ok) appPreferences.removePendingTeacherSyncId(teacher.id)
        }
    }

    fun deleteTeacher(teacherId: String) {
        if (!hasAdminAuthority()) return
        val target = repository.adminTeachers.value.firstOrNull { it.id == teacherId }
        val targetEmail = target?.email.orEmpty()
        val tombstoneKeys = buildList {
            add(DeletedEntityKeys.teacher(teacherId))
            if (targetEmail.isNotBlank()) add(DeletedEntityKeys.teacherEmail(targetEmail))
        }
        repository.deleteTeacher(teacherId)
        persistDeletedTombstonesToCloud(tombstoneKeys)
        viewModelScope.launch(Dispatchers.IO) {
            supabaseService.deleteTeacherAccount(teacherId, targetEmail)
        }
    }

    fun toggleTeacherActive(teacherId: String) {
        if (!hasAdminAuthority()) return
        repository.toggleTeacherActive(teacherId)
        val updated = repository.adminTeachers.value.find { it.id == teacherId }
        if (updated != null) {
            appPreferences.enqueuePendingTeacherSync(
                com.example.data.local.AppPreferences.PendingTeacherSync(
                    id = updated.id,
                    name = updated.name,
                    email = updated.email,
                    department = updated.batch,
                    securityPin = updated.securityPin,
                    isActive = updated.isActive
                )
            )
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.saveTeacherAccount(
                    id = updated.id,
                    name = updated.name,
                    email = updated.email,
                    department = updated.batch,
                    securityPin = updated.securityPin,
                    isActive = updated.isActive
                )
                if (ok) appPreferences.removePendingTeacherSyncId(updated.id)
            }
        }
    }

    fun authenticateAndLogin(role: Role, passwordInput: String): Boolean {
        if (isAdminSession.value) {
            repository.switchRole(role)
            appPreferences.saveSession(repository.currentUser.value)
            _isLoggedIn.value = true
            _showRoleSwitcher.value = false
            return true
        }
        val cleanInput = passwordInput.trim()
        val isValid = when (role) {
            Role.ADMIN -> verifyAdminSecret(cleanInput)
            Role.TEACHER -> {
                val currentTeacherPin = repository.currentUser.value.let {
                    if (it.role == Role.TEACHER) it.securityPin else ""
                }
                verifyAccountSecret(cleanInput, currentTeacherPin) || verifyAdminSecret(cleanInput)
            }
            Role.STUDENT -> true
        }
        if (isValid) {
            if (role == Role.ADMIN) repository.setAdminSession(true)
            repository.switchRole(role)
            appPreferences.saveSession(repository.currentUser.value)
            _isLoggedIn.value = true
            _showRoleSwitcher.value = false
            return true
        }
        return false
    }

    fun verifyRolePin(role: Role, pinInput: String): Boolean {
        // Full Admin Session: Admin has instant access and does not require security PIN
        if (isAdminSession.value || currentUser.value.role == Role.ADMIN) {
            pendingVerifiedRoleSwitch = role
            return true
        }
        val input = pinInput.trim()
        val isValid = when (role) {
            Role.ADMIN -> verifyAdminSecret(input)
            Role.TEACHER -> {
                val currentTeacherPin = repository.currentUser.value.let {
                    if (it.role == Role.TEACHER) it.securityPin else ""
                }
                verifyAccountSecret(input, currentTeacherPin) || verifyAdminSecret(input)
            }
            Role.STUDENT -> true
        }
        if (isValid) {
            pendingVerifiedRoleSwitch = role
            if (role == Role.ADMIN) {
                repository.setAdminSession(true)
            }
        }
        return isValid
    }

    fun login(role: Role) {
        if (!isRoleSwitchAuthorized(role)) return
        pendingVerifiedRoleSwitch = null
        repository.switchRole(role)
        appPreferences.saveSession(repository.currentUser.value)
        _isLoggedIn.value = true
        _showRoleSwitcher.value = false
    }

    private fun isRoleSwitchAuthorized(targetRole: Role): Boolean {
        val adminPrivileged = hasAdminAuthority()
        return when (targetRole) {
            Role.ADMIN -> adminPrivileged || pendingVerifiedRoleSwitch == Role.ADMIN
            Role.TEACHER -> adminPrivileged || currentUser.value.role == Role.TEACHER || pendingVerifiedRoleSwitch == Role.TEACHER
            Role.STUDENT -> true
        }
    }

    fun updateOwnStudentName(newName: String): Boolean {
        val clean = newName.trim()
        if (clean.length < 2) return false
        val current = currentUser.value
        val updatedUser = current.copy(name = clean)
        repository.setCurrentUser(updatedUser)
        repository.setStudentProfileUserId(updatedUser.id, clean)
        appPreferences.saveSession(updatedUser)
        appPreferences.saveStudentProfile(repository.studentProfile.value)

        val existingStudent = repository.adminStudents.value.firstOrNull {
            it.id == updatedUser.id || (updatedUser.email.isNotBlank() && it.email.equals(updatedUser.email, ignoreCase = true))
        }
        if (existingStudent != null) {
            val updatedStudent = existingStudent.copy(name = clean)
            repository.updateStudent(updatedStudent)
            appPreferences.enqueuePendingStudentSync(
                com.example.data.local.AppPreferences.PendingStudentSync(
                    id = updatedStudent.id,
                    name = updatedStudent.name,
                    email = updatedStudent.email,
                    batch = updatedStudent.batch,
                    securityPin = updatedStudent.securityPin,
                    isActive = updatedStudent.isActive,
                    xpPoints = updatedStudent.xpPoints,
                    coins = updatedStudent.xpPoints / 4,
                    isUpdate = true,
                    resetProgress = false
                )
            )
            if (supabaseService.isConfigured()) {
                viewModelScope.launch(Dispatchers.IO) {
                    val ok = supabaseService.updateStudentAccount(updatedStudent, resetProgress = false)
                    if (ok) appPreferences.removePendingStudentSyncId(updatedStudent.id)
                }
            }
        }
        return true
    }

    fun forceLogoutStudent(studentId: String, studentName: String): Boolean {
        val actorRole = currentUser.value.role
        if (actorRole != Role.TEACHER && actorRole != Role.ADMIN && !isAdminSession.value) {
            return false
        }
        val cleanId = studentId.trim()
        if (cleanId.isBlank()) return false
        val logoutAtMillis = System.currentTimeMillis()
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    supabaseService.syncForceLogoutStudent(cleanId, logoutAtMillis)
                } catch (_: Exception) { }
            }
        }
        val activeUser = repository.currentUser.value
        if (activeUser.role == Role.STUDENT && activeUser.id == cleanId && !isAdminSession.value) {
            _forceLogoutNotice.value = "Your session was signed out by your instructor. Please sign in again."
            logout()
        }
        return true
    }

    private suspend fun checkRemoteForceLogoutIfStudent(force: Boolean = false): Boolean {
        if (!supabaseService.isConfigured()) return false
        if (!_isLoggedIn.value) return false
        val curUser = repository.currentUser.value
        if (curUser.role != Role.STUDENT || hasStaffAuthority()) return false
        val cleanId = curUser.id.trim()
        if (cleanId.isBlank()) return false
        val now = System.currentTimeMillis()
        if (!force && lastForceLogoutCheckMillis > 0L && (now - lastForceLogoutCheckMillis) < 30 * 60_000L) {
            return false
        }
        lastForceLogoutCheckMillis = now
        val encodedId = try { java.net.URLEncoder.encode(cleanId, "UTF-8") } catch (_: Exception) { cleanId }
        val cacheKey = "force_logout_$cleanId"
        val (shouldPull, sig) = shouldPullCloudTable(
            cacheKey = cacheKey,
            tablePathWithFilter = "speaking_evaluations?student_id=eq.FORCE_LOGOUT_SYNC&target_phrase=eq.$encodedId",
            keyColumn = "spoken_text,overall_score",
            orderParam = null,
            force = force,
            maxCacheAgeMillis = 30 * 60_000L
        )
        if (!shouldPull) return false
        if (sig != null && sig.startsWith("0|")) {
            markCloudTableSynced(cacheKey, sig)
            return false
        }
        val remoteLogoutTs = supabaseService.fetchForceLogoutTimestamp(cleanId)
        markCloudTableSynced(cacheKey, sig)
        val loginMillis = appPreferences.getStudentLoginMillis(cleanId)
        if (remoteLogoutTs != null && loginMillis > 0L && remoteLogoutTs > loginMillis) {
            withContext(Dispatchers.Main) {
                if (_isLoggedIn.value && repository.currentUser.value.id == cleanId && repository.currentUser.value.role == Role.STUDENT) {
                    _forceLogoutNotice.value = "Your session was signed out by your instructor. Please sign in again."
                    logout()
                }
            }
            return true
        }
        return false
    }

    fun setMaintenancePreviewVisible(visible: Boolean) {
        _showMaintenancePreview.value = visible
    }

    fun updateMaintenanceMode(
        enabled: Boolean,
        estimatedTime: String? = null,
        message: String? = null,
        subMessage: String? = null
    ): Boolean {
        val actorRole = currentUser.value.role
        if (actorRole != Role.TEACHER && actorRole != Role.ADMIN && !isAdminSession.value) {
            return false
        }
        val current = _maintenanceMode.value
        val updated = current.copy(
            enabled = enabled,
            estimatedTime = estimatedTime?.trim()?.ifBlank { "Soon" } ?: current.estimatedTime.ifBlank { "Soon" },
            message = message?.trim()?.ifBlank {
                "Our app is currently under maintenance to bring you a better experience."
            } ?: current.message,
            subMessage = subMessage?.trim()?.ifBlank { "Please check back later." } ?: current.subMessage,
            updatedBy = currentUser.value.name.ifBlank {
                if (actorRole == Role.ADMIN) "Admin" else "Teacher"
            },
            updatedAtMillis = System.currentTimeMillis()
        )
        _maintenanceMode.value = updated
        appPreferences.saveMaintenanceModeConfig(updated)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val ok = supabaseService.syncMaintenanceMode(updated)
                    if (ok) {
                        markCloudTableSynced("maintenance_mode_global", "1|${updated.updatedAtMillis}")
                    }
                } catch (_: Exception) { }
            }
        }
        return true
    }

    fun refreshMaintenanceStatusFromStudent() {
        if (!supabaseService.isConfigured()) return
        if (_isCheckingMaintenance.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isCheckingMaintenance.value = true
            try {
                val stillEnabled = checkRemoteMaintenanceMode(force = true)
                if (!stillEnabled) {
                    syncWithSupabase(force = false)
                }
            } finally {
                _isCheckingMaintenance.value = false
            }
        }
    }

    private suspend fun checkRemoteMaintenanceMode(force: Boolean = false): Boolean {
        if (!supabaseService.isConfigured()) return _maintenanceMode.value.enabled
        val now = System.currentTimeMillis()
        val cooldownMs = if (_maintenanceMode.value.enabled) 60_000L else 10 * 60_000L
        if (!force && lastMaintenanceCheckMillis > 0L && (now - lastMaintenanceCheckMillis) < cooldownMs) {
            return _maintenanceMode.value.enabled
        }
        lastMaintenanceCheckMillis = now
        val cacheKey = "maintenance_mode_global"
        val (shouldPull, sig) = shouldPullCloudTable(
            cacheKey = cacheKey,
            tablePathWithFilter = "speaking_evaluations?student_id=eq.MAINTENANCE_MODE_SYNC&target_phrase=eq.GLOBAL",
            keyColumn = "spoken_text,overall_score",
            orderParam = null,
            force = force,
            maxCacheAgeMillis = if (_maintenanceMode.value.enabled) 60_000L else 30 * 60_000L
        )
        if (!shouldPull) return _maintenanceMode.value.enabled
        if (sig != null && sig.startsWith("0|")) {
            markCloudTableSynced(cacheKey, sig)
            return _maintenanceMode.value.enabled
        }
        val remote = supabaseService.fetchMaintenanceMode()
        markCloudTableSynced(cacheKey, sig)
        if (remote != null) {
            val current = _maintenanceMode.value
            if (remote.updatedAtMillis >= current.updatedAtMillis || current.updatedAtMillis == 0L) {
                _maintenanceMode.value = remote
                appPreferences.saveMaintenanceModeConfig(remote)
            }
        }
        return _maintenanceMode.value.enabled
    }

    fun logout() {
        ttsManager.stop()
        speechManager.reset()
        pendingVerifiedRoleSwitch = null
        appPreferences.clearSession()
        repository.setAdminSession(false)
        _isLoggedIn.value = false
        _showRoleSwitcher.value = false
        _activeGame.value = null
        _activeRoleplay.value = null
        _activeStudentExam.value = null
        _activeExamReview.value = null
        _activeExamCertificate.value = null
        _examAutoSubmitNotice.value = null
        _examSubmittedPendingNotice.value = null
        _showMaintenancePreview.value = false
    }

    fun switchRole(role: Role) {
        if (!isRoleSwitchAuthorized(role)) return
        pendingVerifiedRoleSwitch = null
        ttsManager.stop()
        speechManager.reset()
        repository.switchRole(role)
        appPreferences.saveSession(repository.currentUser.value)
        _isLoggedIn.value = true
        _showRoleSwitcher.value = false
        _activeGame.value = null
        _activeRoleplay.value = null
        _activeStudentExam.value = null
        _activeExamReview.value = null
        _activeExamCertificate.value = null
        _examAutoSubmitNotice.value = null
        _examSubmittedPendingNotice.value = null
        if (role == Role.STUDENT) {
            applyVoicePersonaForStudent(repository.currentUser.value.id)
            _selectedAdventureWorld.value = null
            _activeAdventureLevel.value = null
            _activeAdventureMission.value = null
            _lastEvaluation.value = null
            _celebrationReward.value = null
            _currentStudentTab.value = StudentTab.HOME
            _speakingSubTab.value = SpeakingSubTab.TOPICS_ROADMAP
            val initialTopic = repository.speakingPrompts.value.firstOrNull()
            _activeConversationTopic.value = initialTopic
            if (initialTopic != null) {
                loadNovaSession(initialTopic, autoSpeak = false)
            }
            loadNovaGeminiSession()
        }
    }

    fun returnToAdminPanel() {
        if (!hasAdminAuthority()) return
        switchRole(Role.ADMIN)
    }

    // Interactive Audio & Speaking
    fun startSpeakingPractice() {
        ttsManager.stop()
        speechManager.startListening()
    }

    fun stopSpeakingPractice() {
        speechManager.stopListening()
    }

    fun simulateVoiceInput(text: String) {
        speechManager.simulateSpokenText(text)
    }

    fun speakAudio(text: String, slow: Boolean = false) {
        ttsManager.speak(text, slow)
    }

    // =========================================================================
    // GEMINI AI API KEY INTEGRATION & REAL-TIME SPEECH EVALUATION
    // =========================================================================

    fun getEffectiveGeminiApiKey(): String {
        val custom = appPreferences.getCustomGeminiApiKey()
        if (!custom.isNullOrBlank()) {
            return custom.trim()
        }
        val buildConfigKey = try {
            val field = Class.forName("com.example.BuildConfig").getField("GEMINI_API_KEY")
            (field.get(null) as? String)?.trim() ?: ""
        } catch (_: Throwable) {
            ""
        }
        if (buildConfigKey.isNotBlank() && buildConfigKey != "MY_GEMINI_API_KEY" && buildConfigKey != "your_api_key_here") {
            return buildConfigKey.trim()
        }
        return ""
    }

    fun isGeminiApiKeyConfigured(): Boolean {
        if (_aiProviderType.value == "CUSTOM_ENDPOINT") {
            return _customEndpointUrl.value.isNotBlank() && getEffectiveGeminiApiKey().isNotBlank()
        }
        return getEffectiveGeminiApiKey().isNotBlank()
    }

    fun getApiKeySourceDescription(): String {
        if (_aiProviderType.value == "CUSTOM_ENDPOINT") {
            return if (_customEndpointUrl.value.isNotBlank() && getEffectiveGeminiApiKey().isNotBlank()) {
                "Custom Endpoint (${_customModelName.value})"
            } else {
                "Custom Endpoint Incomplete"
            }
        }
        val custom = appPreferences.getCustomGeminiApiKey()
        if (!custom.isNullOrBlank()) {
            return if (custom.startsWith("cc_")) {
                "Custom Key ('cc_' proxy format)"
            } else {
                "Google Gemini Key (Saved in App)"
            }
        }
        val buildConfigKey = try {
            val field = Class.forName("com.example.BuildConfig").getField("GEMINI_API_KEY")
            (field.get(null) as? String)?.trim() ?: ""
        } catch (_: Throwable) {
            ""
        }
        if (buildConfigKey.isNotBlank() && buildConfigKey != "MY_GEMINI_API_KEY" && buildConfigKey != "your_api_key_here") {
            return "Injected via AI Studio Secrets Panel"
        }
        return "Not Configured (Using Local AI Engine)"
    }

    private fun canManageAiApiConfig(): Boolean {
        val role = currentUser.value.role
        return role == Role.TEACHER || role == Role.ADMIN
    }

    fun openAiKeyDialog() {
        if (!canManageAiApiConfig()) {
            _showAiKeyDialog.value = false
            return
        }
        _aiKeyTestResult.value = null
        _geminiApiKey.value = appPreferences.getCustomGeminiApiKey() ?: ""
        _customEndpointUrl.value = appPreferences.getCustomEndpointUrl()
        _customModelName.value = appPreferences.getCustomModelName()
        _aiProviderType.value = appPreferences.getAiProviderType()
        _isGeminiConfigured.value = isGeminiApiKeyConfigured()
        _apiKeySource.value = getApiKeySourceDescription()
        _showAiKeyDialog.value = true
    }

    fun closeAiKeyDialog() {
        _showAiKeyDialog.value = false
        _aiKeyTestResult.value = null
    }

    fun saveCustomGeminiApiKey(key: String) {
        if (!canManageAiApiConfig()) return
        val clean = key.trim()
        appPreferences.saveGeminiApiKey(clean)
        GeminiSpeechEvaluator.clearModelCache()
        _geminiApiKey.value = clean
        _isGeminiConfigured.value = isGeminiApiKeyConfigured()
        _apiKeySource.value = getApiKeySourceDescription()
        ttsManager.refreshCloudVoiceAvailability()
    }

    fun clearCustomGeminiApiKey() {
        if (!canManageAiApiConfig()) return
        appPreferences.clearCustomGeminiApiKey()
        GeminiSpeechEvaluator.clearModelCache()
        _geminiApiKey.value = ""
        _isGeminiConfigured.value = isGeminiApiKeyConfigured()
        _apiKeySource.value = getApiKeySourceDescription()
        _aiKeyTestResult.value = null
        ttsManager.refreshCloudVoiceAvailability()
    }

    fun setAiProviderType(type: String) {
        if (!canManageAiApiConfig()) return
        appPreferences.setAiProviderType(type)
        _aiProviderType.value = type
        _isGeminiConfigured.value = isGeminiApiKeyConfigured()
        _apiKeySource.value = getApiKeySourceDescription()
        ttsManager.refreshCloudVoiceAvailability()
        pushAiRuntimeConfigToCloud()
    }

    fun setCustomEndpointUrl(url: String): Boolean {
        if (!canManageAiApiConfig()) return false
        val clean = url.trim()
        if (clean.isEmpty()) {
            appPreferences.setCustomEndpointUrl("")
            _customEndpointUrl.value = ""
            _isGeminiConfigured.value = isGeminiApiKeyConfigured()
            _apiKeySource.value = getApiKeySourceDescription()
            return true
        }
        val validated = com.example.util.SecurityUtils.validateCustomAiEndpointUrl(clean).getOrElse { err ->
            _aiKeyTestResult.value = "❌ Invalid Endpoint URL: ${err.message ?: "HTTPS public URL required."}"
            return false
        }
        appPreferences.setCustomEndpointUrl(validated)
        _customEndpointUrl.value = validated
        _isGeminiConfigured.value = isGeminiApiKeyConfigured()
        _apiKeySource.value = getApiKeySourceDescription()
        return true
    }

    fun setCustomModelName(model: String) {
        if (!canManageAiApiConfig()) return
        val clean = model.trim()
        appPreferences.setCustomModelName(clean)
        _customModelName.value = clean
        pushAiRuntimeConfigToCloud()
    }

    fun testGeminiApiKey(keyToTest: String) {
        if (!canManageAiApiConfig()) return
        val key = keyToTest.trim().ifEmpty { getEffectiveGeminiApiKey() }
        if (key.isEmpty()) {
            _aiKeyTestResult.value = "⚠️ Please enter an API key or configure GEMINI_API_KEY in the Secrets panel."
            return
        }
        viewModelScope.launch {
            _isTestingKey.value = true
            _aiKeyTestResult.value = "Connecting to Google Gemini API..."
            val result = GeminiSpeechEvaluator.testApiKey(key, _activeAiModel.value)
            _isTestingKey.value = false
            _aiKeyTestResult.value = if (result.isSuccess) {
                val outcome = result.getOrThrow()
                if (outcome.workingModel != _activeAiModel.value) {
                    setAiModel(outcome.workingModel)
                }
                "✅ " + outcome.message
            } else {
                "❌ Connection Failed: " + com.example.util.SecurityUtils.redactSecrets(
                    result.exceptionOrNull()?.message ?: "Check your API key and network connection.",
                    listOf(key)
                )
            }
        }
    }

    fun testCustomEndpoint(url: String, key: String, model: String) {
        if (!canManageAiApiConfig()) return
        val rawUrl = url.trim().ifEmpty { _customEndpointUrl.value }
        val cleanKey = key.trim().ifEmpty { getEffectiveGeminiApiKey() }
        val cleanModel = model.trim().ifEmpty { _customModelName.value }

        if (rawUrl.isEmpty()) {
            _aiKeyTestResult.value = "⚠️ Please enter your endpoint URL (e.g. https://api.openai.com/v1 or proxy URL)."
            return
        }
        val cleanUrl = com.example.util.SecurityUtils.validateCustomAiEndpointUrl(rawUrl).getOrElse { err ->
            _aiKeyTestResult.value = "❌ Invalid Endpoint URL: ${err.message ?: "HTTPS public URL required."}"
            return
        }
        if (cleanKey.isEmpty()) {
            _aiKeyTestResult.value = "⚠️ Please enter your API key or Bearer token."
            return
        }

        viewModelScope.launch {
            _isTestingKey.value = true
            _aiKeyTestResult.value = "Connecting to custom endpoint ($cleanUrl)..."
            val result = GeminiSpeechEvaluator.testCustomEndpoint(cleanUrl, cleanKey, cleanModel)
            _isTestingKey.value = false
            _aiKeyTestResult.value = if (result.isSuccess) {
                val outcome = result.getOrThrow()
                "✅ " + outcome.message
            } else {
                "❌ Connection Failed: " + com.example.util.SecurityUtils.redactSecrets(
                    result.exceptionOrNull()?.message ?: "Check your endpoint URL, key, and network.",
                    listOf(cleanKey)
                )
            }
        }
    }

    fun setAiModel(model: String) {
        if (!canManageAiApiConfig()) return
        appPreferences.setSelectedAiModel(model)
        GeminiSpeechEvaluator.clearModelCooldown(model)
        _activeAiModel.value = model
        pushAiRuntimeConfigToCloud()
    }

    fun setAiVoiceReplyEnabled(enabled: Boolean) {
        appPreferences.setAiVoiceReplyEnabled(enabled)
        _aiVoiceReplyEnabled.value = enabled
    }

    private fun applyVoicePersonaForStudent(studentId: String) {
        val savedId = appPreferences.getStudentVoicePersona(studentId)
        ttsManager.setVoicePersona(com.example.service.NovaVoicePersona.fromId(savedId))
        val cleanId = studentId.trim()
        val avatarId = if (cleanId.isNotBlank()) appPreferences.getStudentAvatarId(cleanId) else null
        _selectedStudentAvatarId.value = avatarId
        _unlockedStudentAvatarIds.value = if (cleanId.isNotBlank()) {
            loadEffectiveUnlockedAvatars(cleanId, avatarId)
        } else {
            emptySet()
        }
    }

    fun setNovaVoicePersona(persona: com.example.service.NovaVoicePersona) {
        appPreferences.setNovaVoicePersona(persona.id)
        val studentId = repository.currentUser.value.id
        if (studentId.isNotBlank()) {
            appPreferences.setStudentVoicePersona(studentId, persona.id)
        }
        ttsManager.setVoicePersona(persona)
    }

    private fun loadEffectiveUnlockedAvatars(studentId: String, currentAvatarId: String?): Set<String> {
        val saved = appPreferences.getUnlockedStudentAvatars(studentId).toMutableSet()
        if (!currentAvatarId.isNullOrBlank()) {
            saved.add(currentAvatarId.trim())
        }
        return saved
    }

    fun refreshUnlockedAvatarsForCurrentStudent() {
        val studentId = repository.currentUser.value.id.trim()
        _unlockedStudentAvatarIds.value = if (studentId.isNotBlank()) {
            loadEffectiveUnlockedAvatars(studentId, _selectedStudentAvatarId.value)
        } else {
            emptySet()
        }
    }

    fun claimFreeStudentAvatar(avatarId: String): Boolean {
        val cleanId = avatarId.trim()
        if (cleanId.isBlank()) return false
        val studentId = repository.currentUser.value.id.trim()
        if (studentId.isNotBlank()) {
            appPreferences.addUnlockedStudentAvatar(studentId, cleanId)
            _unlockedStudentAvatarIds.value = loadEffectiveUnlockedAvatars(studentId, cleanId)
        }
        updateOwnStudentAvatar(cleanId)
        return true
    }

    fun buyStudentAvatar(avatarId: String, pricePoints: Int): AvatarBuyResult {
        val cleanId = avatarId.trim()
        if (cleanId.isBlank()) return AvatarBuyResult.InsufficientPoints(pricePoints.coerceAtLeast(0))
        val studentId = repository.currentUser.value.id.trim()
        val currentUnlocked = if (studentId.isNotBlank()) {
            loadEffectiveUnlockedAvatars(studentId, _selectedStudentAvatarId.value)
        } else {
            _unlockedStudentAvatarIds.value
        }
        if (cleanId in currentUnlocked) {
            updateOwnStudentAvatar(cleanId)
            return AvatarBuyResult.AlreadyOwned
        }
        if (pricePoints <= 0) {
            claimFreeStudentAvatar(cleanId)
            _avatarPurchaseEvent.value = AvatarPurchaseEvent(
                avatarId = cleanId,
                pricePaid = 0,
                remainingPoints = repository.studentProfile.value.xpPoints,
                isFreeClaim = true
            )
            return AvatarBuyResult.Success(repository.studentProfile.value.xpPoints)
        }
        val currentPoints = repository.studentProfile.value.xpPoints
        if (currentPoints < pricePoints) {
            return AvatarBuyResult.InsufficientPoints(pricePoints - currentPoints)
        }
        val ok = repository.spendXpPoints(pricePoints)
        if (!ok) {
            return AvatarBuyResult.InsufficientPoints(pricePoints - repository.studentProfile.value.xpPoints)
        }
        if (studentId.isNotBlank()) {
            appPreferences.addUnlockedStudentAvatar(studentId, cleanId)
            _unlockedStudentAvatarIds.value = loadEffectiveUnlockedAvatars(studentId, cleanId)
        }
        updateOwnStudentAvatar(cleanId)
        val remaining = repository.studentProfile.value.xpPoints
        if (studentId.isNotBlank()) {
            // Immediately persist & push deducted XP balance so refresh/sync never refunds spent points
            appPreferences.setPendingStudentXpPush(studentId, remaining)
            lastStudentXpCheckMillis = System.currentTimeMillis()
            val email = repository.currentUser.value.email.trim().lowercase()
            val coins = repository.studentProfile.value.coins
            appPreferences.clearCloudTableSignature("students_staff")
            appPreferences.clearCloudTableSignature("students_std")
            if (supabaseService.isConfigured()) {
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        val xpOk = supabaseService.patchStudentXp(
                            studentId = studentId,
                            studentEmail = email,
                            xpPoints = remaining
                        )
                        val progOk = supabaseService.patchStudentProgressXp(
                            studentId = studentId,
                            studentEmail = email,
                            xpPoints = remaining,
                            coins = coins
                        )
                        if (xpOk && progOk) {
                            appPreferences.setPendingStudentXpPush(studentId, null)
                        }
                    } catch (_: Exception) {}
                }
            }
        }
        _avatarPurchaseEvent.value = AvatarPurchaseEvent(
            avatarId = cleanId,
            pricePaid = pricePoints,
            remainingPoints = remaining,
            isFreeClaim = false
        )
        return AvatarBuyResult.Success(remaining)
    }

    fun updateOwnStudentAvatar(avatarId: String) {
        val cleanId = avatarId.trim()
        if (cleanId.isBlank()) return
        val studentId = repository.currentUser.value.id.trim()
        if (studentId.isNotBlank()) {
            appPreferences.setStudentAvatarId(studentId, cleanId)
            appPreferences.addUnlockedStudentAvatar(studentId, cleanId)
            _unlockedStudentAvatarIds.value = loadEffectiveUnlockedAvatars(studentId, cleanId)
            _studentAvatarsById.value = _studentAvatarsById.value + (studentId to cleanId)
            pendingAvatarSyncIds.add(studentId)
            viewModelScope.launch {
                if (supabaseService.isConfigured() && supabaseService.syncStudentAvatar(studentId, cleanId)) {
                    pendingAvatarSyncIds.remove(studentId)
                }
            }
        }
        _selectedStudentAvatarId.value = cleanId
    }

    fun setVoiceSpeedPreset(preset: com.example.service.VoiceSpeedPreset) {
        appPreferences.setNovaVoiceSpeedPreset(preset.id)
        ttsManager.setVoiceSpeedPreset(preset)
    }

    fun setCloudHumanVoiceEnabled(enabled: Boolean) {
        appPreferences.setCloudHumanVoiceEnabled(enabled)
        ttsManager.setCloudHumanVoiceEnabled(enabled)
    }

    fun previewNovaVoice() {
        ttsManager.previewVoice()
    }

    fun setActiveCoachQuestion(question: String) {
        _activeCoachQuestion.value = question
    }

    fun selectConversationTopic(topic: SpeakingPrompt, autoSpeak: Boolean = true) {
        _activeConversationTopic.value = topic
        loadNovaSession(topic, autoSpeak = autoSpeak)
    }

    fun loadNovaSession(topic: SpeakingPrompt, autoSpeak: Boolean = false) {
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        val saved = appPreferences.getNovaSession(studentId, topic.id)
        val cleanTitle = topic.title.trim()
        val cleanInitialQ = topic.question.trim()
        val firstNova = saved?.firstOrNull { it.isNova }
        val firstNovaText = firstNova?.text.orEmpty()
        val greetingTitleMatch = Regex("""(?:Let's practice|Let's talk about|chat(?: with you)? about) [“"]([^”"]+)[”"]""")
            .find(firstNovaText)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
        val isDifferentTopicTitle = greetingTitleMatch != null &&
            cleanTitle.isNotBlank() &&
            !greetingTitleMatch.equals(cleanTitle, ignoreCase = true)
        val isUntouchedInitialQuestionChanged = firstNova != null &&
            cleanInitialQ.isNotBlank() &&
            saved.size == 1 &&
            firstNova.isNova &&
            !firstNovaText.contains(cleanInitialQ, ignoreCase = true)
        val validSaved = if (!saved.isNullOrEmpty() && (isDifferentTopicTitle || isUntouchedInitialQuestionChanged)) {
            appPreferences.clearNovaSession(studentId, topic.id)
            null
        } else {
            saved
        }

        if (!validSaved.isNullOrEmpty()) {
            _novaChatMessages.value = validSaved
            _novaTurnCount.value = validSaved.count { it.isNova }
            val lastNova = validSaved.lastOrNull { it.isNova }
            if (lastNova != null) {
                val activeQ = lastNova.evaluation?.followUpQuestion ?: lastNova.text
                _activeCoachQuestion.value = activeQ
                if (!lastNova.hint.isNullOrBlank()) _novaCurrentHint.value = lastNova.hint
                val activeLower = com.example.util.AssameseTranslator.extractCleanQuestion(activeQ).lowercase()
                val isGreetingQ = activeLower.contains("how are you") || activeLower.startsWith("hello") || activeLower.startsWith("hi!")
                val isStaleGreetingExamples = !isGreetingQ && com.example.util.ExampleAnswerGenerator.isGreetingExampleSet(lastNova.exampleAnswers)
                val resolvedExamples = if (
                    lastNova.exampleAnswers.isNotEmpty() &&
                    !isStaleGreetingExamples &&
                    (lastNova.evaluation != null || !com.example.util.ExampleAnswerGenerator.isLegacyGenericExampleSet(lastNova.exampleAnswers))
                ) {
                    lastNova.exampleAnswers
                } else {
                    com.example.util.ExampleAnswerGenerator.generateForQuestion(activeQ, topic)
                }
                _novaCurrentExamples.value = resolvedExamples
            }
        } else {
            val initialQ = cleanInitialQ.ifBlank { "How's your day going so far? Tell me a little about yourself!" }
            val effectiveTopic = topic.copy(question = initialQ)
            val (greetingText, audioGreeting) = HumanConversationEngine.buildHumanGreeting(
                topic = effectiveTopic,
                studentName = currentUser.value.name
            )
            val initialExamples = com.example.util.ExampleAnswerGenerator.generateForQuestion(initialQ, effectiveTopic)
            val initialTurn = NovaChatMessage(
                id = "msg_init_${topic.id}_${System.currentTimeMillis()}",
                isNova = true,
                text = greetingText,
                audioPrompt = audioGreeting,
                isQuestion = true,
                questionNumber = 1,
                hint = topic.followUpTip.ifBlank { "Respond naturally in 1 or 2 full sentences just like chatting with a friend." },
                exampleAnswers = initialExamples
            )
            _novaChatMessages.value = listOf(initialTurn)
            _novaTurnCount.value = 1
            _novaCurrentHint.value = initialTurn.hint ?: ""
            _novaCurrentExamples.value = initialTurn.exampleAnswers
            _activeCoachQuestion.value = initialQ
            appPreferences.saveNovaSession(studentId, topic.id, listOf(initialTurn))
            if (autoSpeak &&
                _aiVoiceReplyEnabled.value &&
                _isLoggedIn.value &&
                currentUser.value.role == Role.STUDENT &&
                _currentStudentTab.value == StudentTab.PRACTICE
            ) {
                speakAudio(initialTurn.audioPrompt)
            }
        }
    }

    fun restartNovaSession(topic: SpeakingPrompt) {
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        appPreferences.clearNovaSession(studentId, topic.id)
        loadNovaSession(topic, autoSpeak = true)
    }

    // =========================================================================
    // NOVA GEMINI-STYLE PERSONAL AI ASSISTANT (STUDENT FOOTER AI TAB)
    // =========================================================================

    private fun buildNovaGeminiWelcomeMessage(isFreshChat: Boolean): NovaChatMessage {
        val studentName = currentUser.value.name.trim().substringBefore(" ").ifBlank { "Friend" }
        val voiceName = ttsManager.voicePersona.value.displayName
        return if (isFreshChat) {
            NovaChatMessage(
                id = "nova_gemini_welcome_${System.currentTimeMillis()}",
                isNova = true,
                text = "Fresh chat started, $studentName! I'm $voiceName — ask me about any topic: Math, Science, Coding, History, GK, Writing, Photos/PDFs, Translations, or English practice. What can I help you with?",
                audioPrompt = "Fresh chat started, $studentName! Ask me about any topic, from science and math to coding, writing, or languages.",
                isQuestion = false,
                questionNumber = 1
            )
        } else {
            NovaChatMessage(
                id = "nova_gemini_welcome_${System.currentTimeMillis()}",
                isNova = true,
                text = "Hey $studentName! I'm $voiceName, your Nova AI assistant.\n\nAsk me anything — just like Gemini! Math & Science, Coding & Tech, History & GK, Exam Prep, Creative Writing, Brainstorming, Photo/PDF Analysis, Assamese & Hindi Translations, or English practice.",
                audioPrompt = "Hey $studentName! I'm $voiceName, your Nova AI assistant. Ask me anything across science, math, coding, general knowledge, writing, or languages!",
                isQuestion = false,
                questionNumber = 1
            )
        }
    }

    private fun upsertNovaGeminiHistorySession(
        studentId: String,
        sessionId: String,
        messages: List<NovaChatMessage>,
        mode: String
    ) {
        if (sessionId.isBlank()) return
        val userMessages = messages.filter { !it.isNova }
        if (userMessages.isEmpty()) return

        appPreferences.saveNovaSession(studentId, "nova_gemini_chat_$sessionId", messages)

        val firstUserText = userMessages.first().text.trim().replace("\n", " ")
        val title = firstUserText.ifBlank { "Nova AI Chat" }.let {
            if (it.length > 48) it.take(45).trimEnd() + "..." else it
        }
        val lastMsgText = messages.lastOrNull()?.text?.trim()?.replace("\n", " ") ?: ""
        val preview = if (lastMsgText.length > 90) lastMsgText.take(87).trimEnd() + "..." else lastMsgText

        val updatedEntry = NovaGeminiChatSession(
            id = sessionId,
            title = title,
            mode = mode.ifBlank { "General AI" },
            previewText = preview,
            messageCount = messages.size,
            updatedAt = messages.lastOrNull()?.timestamp ?: System.currentTimeMillis()
        )
        val merged = (listOf(updatedEntry) + _novaGeminiHistory.value.filterNot { it.id == sessionId })
            .sortedByDescending { it.updatedAt }
            .take(40)
        _novaGeminiHistory.value = merged
        appPreferences.saveNovaGeminiHistoryIndex(studentId, merged)
    }

    fun loadNovaGeminiSession() {
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        val loadedHistory = appPreferences.getNovaGeminiHistoryIndex(studentId)
        _novaGeminiHistory.value = loadedHistory

        val savedActiveId = appPreferences.getActiveNovaGeminiSessionId(studentId)
        if (!savedActiveId.isNullOrBlank()) {
            val savedMsgs = appPreferences.getNovaSession(studentId, "nova_gemini_chat_$savedActiveId")
            if (!savedMsgs.isNullOrEmpty()) {
                _activeNovaGeminiSessionId.value = savedActiveId
                _novaGeminiMessages.value = savedMsgs
                loadedHistory.firstOrNull { it.id == savedActiveId }?.let { meta ->
                    _novaGeminiMode.value = meta.mode
                }
                if (savedMsgs.any { !it.isNova } && loadedHistory.none { it.id == savedActiveId }) {
                    upsertNovaGeminiHistorySession(studentId, savedActiveId, savedMsgs, _novaGeminiMode.value)
                }
                return
            }
        }

        // Seamless migration from legacy single-session storage if present
        val legacySaved = appPreferences.getNovaSession(studentId, "nova_gemini_assistant_v1")
        if (!legacySaved.isNullOrEmpty()) {
            val migratedId = "gem_chat_${System.currentTimeMillis()}"
            _activeNovaGeminiSessionId.value = migratedId
            _novaGeminiMessages.value = legacySaved
            appPreferences.setActiveNovaGeminiSessionId(studentId, migratedId)
            appPreferences.saveNovaSession(studentId, "nova_gemini_chat_$migratedId", legacySaved)
            if (legacySaved.any { !it.isNova }) {
                upsertNovaGeminiHistorySession(studentId, migratedId, legacySaved, _novaGeminiMode.value)
            }
            appPreferences.clearNovaSession(studentId, "nova_gemini_assistant_v1")
            return
        }

        val freshId = "gem_chat_${System.currentTimeMillis()}"
        val welcome = buildNovaGeminiWelcomeMessage(isFreshChat = false)
        _activeNovaGeminiSessionId.value = freshId
        _novaGeminiMessages.value = listOf(welcome)
        appPreferences.setActiveNovaGeminiSessionId(studentId, freshId)
        appPreferences.saveNovaSession(studentId, "nova_gemini_chat_$freshId", listOf(welcome))
    }

    /**
     * Archives the current conversation into Chat History (if the student sent any messages)
     * and opens a clean new Nova AI chat session.
     * Returns true if the previous chat was archived to History.
     */
    fun clearNovaGeminiSession(): Boolean {
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        val currentMsgs = _novaGeminiMessages.value
        val currentId = _activeNovaGeminiSessionId.value.ifBlank { "gem_chat_${System.currentTimeMillis() - 1}" }
        val hadUserMessages = currentMsgs.any { !it.isNova }

        if (hadUserMessages) {
            upsertNovaGeminiHistorySession(studentId, currentId, currentMsgs, _novaGeminiMode.value)
        } else if (currentId.isNotBlank()) {
            appPreferences.clearNovaSession(studentId, "nova_gemini_chat_$currentId")
        }

        ttsManager.stop()
        _pendingNovaAttachments.value = emptyList()
        _novaGeminiModelUsed.value = ""

        val freshId = "gem_chat_${System.currentTimeMillis()}"
        val welcome = buildNovaGeminiWelcomeMessage(isFreshChat = true)
        _activeNovaGeminiSessionId.value = freshId
        _novaGeminiMessages.value = listOf(welcome)
        appPreferences.setActiveNovaGeminiSessionId(studentId, freshId)
        appPreferences.saveNovaSession(studentId, "nova_gemini_chat_$freshId", listOf(welcome))
        return hadUserMessages
    }

    fun openNovaGeminiHistorySession(sessionId: String) {
        if (sessionId.isBlank()) return
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        val currentId = _activeNovaGeminiSessionId.value
        if (currentId == sessionId) return

        // Save current chat first if it has student messages
        val currentMsgs = _novaGeminiMessages.value
        if (currentId.isNotBlank() && currentMsgs.any { !it.isNova }) {
            upsertNovaGeminiHistorySession(studentId, currentId, currentMsgs, _novaGeminiMode.value)
        }

        val savedMsgs = appPreferences.getNovaSession(studentId, "nova_gemini_chat_$sessionId")
        if (!savedMsgs.isNullOrEmpty()) {
            ttsManager.stop()
            _pendingNovaAttachments.value = emptyList()
            _activeNovaGeminiSessionId.value = sessionId
            _novaGeminiMessages.value = savedMsgs
            appPreferences.setActiveNovaGeminiSessionId(studentId, sessionId)
            _novaGeminiHistory.value.firstOrNull { it.id == sessionId }?.let { meta ->
                _novaGeminiMode.value = meta.mode
            }
        }
    }

    fun deleteNovaGeminiHistorySession(sessionId: String) {
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        appPreferences.deleteNovaGeminiChatSession(studentId, sessionId)
        _novaGeminiHistory.value = _novaGeminiHistory.value.filterNot { it.id == sessionId }

        if (_activeNovaGeminiSessionId.value == sessionId) {
            ttsManager.stop()
            _pendingNovaAttachments.value = emptyList()
            _novaGeminiModelUsed.value = ""
            val freshId = "gem_chat_${System.currentTimeMillis()}"
            val welcome = buildNovaGeminiWelcomeMessage(isFreshChat = true)
            _activeNovaGeminiSessionId.value = freshId
            _novaGeminiMessages.value = listOf(welcome)
            appPreferences.setActiveNovaGeminiSessionId(studentId, freshId)
            appPreferences.saveNovaSession(studentId, "nova_gemini_chat_$freshId", listOf(welcome))
        }
    }

    fun clearAllNovaGeminiHistory() {
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        appPreferences.clearAllNovaGeminiHistory(studentId)
        _novaGeminiHistory.value = emptyList()
        ttsManager.stop()
        _pendingNovaAttachments.value = emptyList()
        _novaGeminiModelUsed.value = ""
        val freshId = "gem_chat_${System.currentTimeMillis()}"
        val welcome = buildNovaGeminiWelcomeMessage(isFreshChat = true)
        _activeNovaGeminiSessionId.value = freshId
        _novaGeminiMessages.value = listOf(welcome)
        appPreferences.setActiveNovaGeminiSessionId(studentId, freshId)
        appPreferences.saveNovaSession(studentId, "nova_gemini_chat_$freshId", listOf(welcome))
    }

    fun setNovaGeminiMode(mode: String) {
        _novaGeminiMode.value = mode
    }

    fun setNovaGeminiLanguage(language: String) {
        val clean = language.trim().ifBlank { "Auto" }
        _novaGeminiLanguage.value = clean
        appPreferences.setNovaGeminiLanguage(clean)
    }

    fun addNovaAttachment(attachment: com.example.util.NovaAttachment) {
        val current = _pendingNovaAttachments.value
        if (current.size >= 4) {
            _pendingNovaAttachments.value = current.drop(1) + attachment
        } else {
            _pendingNovaAttachments.value = current + attachment
        }
    }

    fun removeNovaAttachment(attachmentId: String) {
        _pendingNovaAttachments.value = _pendingNovaAttachments.value.filterNot { it.id == attachmentId }
    }

    fun clearPendingNovaAttachments() {
        _pendingNovaAttachments.value = emptyList()
    }

    fun stopNovaGeminiGeneration() {
        novaGeminiJob?.cancel()
        novaGeminiJob = null
        _isNovaGeminiThinking.value = false
        _isNovaGeminiStreaming.value = false
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        val activeSessionId = _activeNovaGeminiSessionId.value
        val currentMsgs = _novaGeminiMessages.value
        if (activeSessionId.isNotBlank() && currentMsgs.any { !it.isNova }) {
            upsertNovaGeminiHistorySession(studentId, activeSessionId, currentMsgs, _novaGeminiMode.value)
        }
    }

    fun sendNovaGeminiMessage(promptText: String) {
        val attachmentsToSend = _pendingNovaAttachments.value
        val cleanPrompt = promptText.trim().ifBlank {
            if (attachmentsToSend.isNotEmpty()) "Please analyze this attachment and help me understand it." else ""
        }
        if ((cleanPrompt.isBlank() && attachmentsToSend.isEmpty()) || _isNovaGeminiThinking.value) return

        _pendingNovaAttachments.value = emptyList()
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        val activeSessionId = _activeNovaGeminiSessionId.value.ifBlank {
            "gem_chat_${System.currentTimeMillis()}".also {
                _activeNovaGeminiSessionId.value = it
                appPreferences.setActiveNovaGeminiSessionId(studentId, it)
            }
        }
        val priorHistory = _novaGeminiMessages.value
        val msgId = "student_gem_${System.currentTimeMillis()}"
        val attachmentLabel = attachmentsToSend.takeIf { it.isNotEmpty() }?.joinToString(" • ") { att ->
            if (att.isImage) "📷 ${att.displayName}" else "📎 ${att.displayName}"
        }
        attachmentsToSend.firstOrNull { it.previewBitmap != null }?.previewBitmap?.let { bmp ->
            _novaAttachmentThumbnails.value = _novaAttachmentThumbnails.value + (msgId to bmp)
        }

        val userTurn = NovaChatMessage(
            id = msgId,
            isNova = false,
            text = cleanPrompt,
            isQuestion = false,
            questionNumber = priorHistory.size + 1,
            attachmentLabel = attachmentLabel
        )
        val updatedWithUser = priorHistory + userTurn
        _novaGeminiMessages.value = updatedWithUser
        upsertNovaGeminiHistorySession(studentId, activeSessionId, updatedWithUser, _novaGeminiMode.value)

        novaGeminiJob?.cancel()
        novaGeminiJob = viewModelScope.launch {
            _isNovaGeminiThinking.value = true
            _isNovaGeminiStreaming.value = false
            val effectiveKey = getEffectiveGeminiApiKey()
            val studentName = currentUser.value.name.ifBlank { "Student" }
            val studentClass = currentUser.value.studentClass
            val cefrLevel = studentProfile.value.currentLevel.cefr.ifBlank { "B1" }
            val activeMode = _novaGeminiMode.value
            val activeLanguage = _novaGeminiLanguage.value
            val streamingMsgId = "nova_gem_${System.currentTimeMillis()}"
            var lastUiPushMs = 0L

            val onStreamDelta: (String) -> Unit = { partialText ->
                val now = System.currentTimeMillis()
                if (partialText.isNotEmpty() && (now - lastUiPushMs >= 55L || !_isNovaGeminiStreaming.value)) {
                    lastUiPushMs = now
                    _isNovaGeminiStreaming.value = true
                    if (_activeNovaGeminiSessionId.value == activeSessionId) {
                        val liveTurn = NovaChatMessage(
                            id = streamingMsgId,
                            isNova = true,
                            text = partialText,
                            audioPrompt = partialText,
                            isQuestion = false,
                            questionNumber = updatedWithUser.size + 1,
                            hint = "Live • Nova AI"
                        )
                        _novaGeminiMessages.value = updatedWithUser + liveTurn
                    }
                }
            }

            try {
                val (replyText, usedModel) = if (isGeminiApiKeyConfigured()) {
                    val aiResult = kotlinx.coroutines.withTimeoutOrNull(95000L) {
                        if (_aiProviderType.value == "CUSTOM_ENDPOINT") {
                            GeminiSpeechEvaluator.askNovaGeminiCustomEndpointStream(
                                endpointUrl = _customEndpointUrl.value,
                                apiKey = effectiveKey,
                                modelName = _customModelName.value,
                                userPrompt = cleanPrompt,
                                chatHistory = priorHistory,
                                attachments = attachmentsToSend,
                                studentName = studentName,
                                studentClass = studentClass,
                                cefrLevel = cefrLevel,
                                mode = activeMode,
                                responseLanguage = activeLanguage,
                                onDelta = onStreamDelta
                            )
                        } else {
                            GeminiSpeechEvaluator.askNovaGeminiStream(
                                apiKey = effectiveKey,
                                userPrompt = cleanPrompt,
                                chatHistory = priorHistory,
                                attachments = attachmentsToSend,
                                studentName = studentName,
                                studentClass = studentClass,
                                cefrLevel = cefrLevel,
                                mode = activeMode,
                                model = _activeAiModel.value,
                                responseLanguage = activeLanguage,
                                onDelta = onStreamDelta
                            )
                        }
                    } ?: Result.failure(Exception("Request timed out. Please try again."))

                    if (aiResult.isSuccess) {
                        aiResult.getOrThrow()
                    } else {
                        val errDetail = aiResult.exceptionOrNull()?.message?.take(180) ?: "Connection interrupted"
                        android.util.Log.w("MainViewModel", "Nova live AI fallback ($activeMode): $errDetail")
                        val fallbackReply = com.example.service.NovaAssistantBrain.generateSmartReply(
                            prompt = cleanPrompt,
                            mode = activeMode,
                            studentName = studentName,
                            chatHistory = priorHistory,
                            persona = ttsManager.voicePersona.value
                        )
                        val isEnglishSpecializedMode = activeMode in setOf("Roleplay", "Grammar Fix", "Speaking Tutor", "Translator")
                        val displayReply = if (isEnglishSpecializedMode) {
                            fallbackReply
                        } else {
                            "$fallbackReply\n\n_(Live AI is temporarily busy — showing an instant backup reply. Please try again in a moment for a full live answer.)_"
                        }
                        displayReply to "${ttsManager.voicePersona.value.displayName} • Offline Backup"
                    }
                } else {
                    com.example.service.NovaAssistantBrain.generateSmartReply(
                        prompt = cleanPrompt,
                        mode = activeMode,
                        studentName = studentName,
                        chatHistory = priorHistory,
                        persona = ttsManager.voicePersona.value
                    ) to "${ttsManager.voicePersona.value.displayName} • Local Assistant"
                }

                _novaGeminiModelUsed.value = usedModel
                val novaTurn = NovaChatMessage(
                    id = streamingMsgId,
                    isNova = true,
                    text = replyText,
                    audioPrompt = replyText,
                    isQuestion = false,
                    questionNumber = updatedWithUser.size + 1,
                    hint = usedModel
                )
                val finalHistory = updatedWithUser + novaTurn
                if (_activeNovaGeminiSessionId.value == activeSessionId) {
                    _novaGeminiMessages.value = finalHistory
                }
                upsertNovaGeminiHistorySession(studentId, activeSessionId, finalHistory, activeMode)

                if (_aiVoiceReplyEnabled.value) {
                    val cleanedForSpeech = com.example.ui.components.NovaRichTextFormatter.formatForSpeech(replyText)
                    val spokenPreview = HumanConversationEngine.buildSpokenAudioPrompt(
                        cleanedForSpeech.lineSequence().take(6).joinToString(" "),
                        null
                    ).take(420)
                    if (spokenPreview.isNotBlank()) speakAudio(spokenPreview)
                }
            } finally {
                _isNovaGeminiThinking.value = false
                _isNovaGeminiStreaming.value = false
            }
        }
    }

    fun advanceToNextNovaPrompt() {
        if (_isAiEvaluating.value) return
        val topic = _activeConversationTopic.value ?: return
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        viewModelScope.launch {
            val nextTurnNumber = _novaTurnCount.value + 1
            _novaTurnCount.value = nextTurnNumber
            val (nextQuestion, novaPromptText, hintAndAudio) =
                HumanConversationEngine.generateNextTopicQuestion(topic, _novaChatMessages.value)
            val hintText = hintAndAudio.substringBefore("|||")
            val audioText = hintAndAudio.substringAfter("|||", "$novaPromptText")
            val nextExamples = com.example.util.ExampleAnswerGenerator.generateForQuestion(nextQuestion, topic)
            val novaTurn = NovaChatMessage(
                id = "nova_next_${System.currentTimeMillis()}",
                isNova = true,
                text = novaPromptText,
                audioPrompt = audioText,
                isQuestion = true,
                questionNumber = nextTurnNumber,
                hint = hintText,
                exampleAnswers = nextExamples
            )
            val updated = _novaChatMessages.value + novaTurn
            _novaChatMessages.value = updated
            _novaCurrentHint.value = novaTurn.hint ?: ""
            _novaCurrentExamples.value = novaTurn.exampleAnswers
            _activeCoachQuestion.value = nextQuestion
            appPreferences.saveNovaSession(studentId, topic.id, updated)
            if (_aiVoiceReplyEnabled.value) {
                speakAudio(novaTurn.audioPrompt)
            }
        }
    }

    fun selectRandomConversationTopic(): SpeakingPrompt? {
        val list = speakingPrompts.value
        if (list.isNotEmpty()) {
            val candidates = if (list.size > 1 && _activeConversationTopic.value != null) {
                list.filter { it.id != _activeConversationTopic.value?.id }
            } else list
            val randomTopic = candidates.random()
            selectConversationTopic(randomTopic)
            return randomTopic
        }
        return null
    }

    fun clearActiveConversationTopic() {
        _activeConversationTopic.value = null
        _activeCoachQuestion.value = "Hi Alex! How was your weekend? Did you do anything fun or exciting?"
    }

    fun increaseNovaMilestone(topicId: String? = null) {
        if (currentUser.value.role == Role.STUDENT) return
        val topicVal = topicId?.let { id ->
            speakingPrompts.value.firstOrNull { it.id == id }?.milestoneTurns?.takeIf { it > 0 }
        }
        val current = topicVal ?: _novaMilestoneTarget.value
        val next = (current + 1).coerceAtMost(30)
        setNovaMilestoneTarget(next, topicId)
    }

    fun decreaseNovaMilestone(topicId: String? = null) {
        if (currentUser.value.role == Role.STUDENT) return
        val topicVal = topicId?.let { id ->
            speakingPrompts.value.firstOrNull { it.id == id }?.milestoneTurns?.takeIf { it > 0 }
        }
        val current = topicVal ?: _novaMilestoneTarget.value
        val next = (current - 1).coerceAtLeast(1)
        setNovaMilestoneTarget(next, topicId)
    }

    fun setNovaMilestoneTarget(target: Int, topicId: String? = null) {
        if (currentUser.value.role == Role.STUDENT) return
        val oldGlobal = _novaMilestoneTarget.value
        val clean = target.coerceIn(1, 30)
        _novaMilestoneTarget.value = clean
        appPreferences.setNovaMilestoneTarget(clean)
        if (!topicId.isNullOrBlank()) {
            val existing = speakingPrompts.value.firstOrNull { it.id == topicId }
            if (existing != null) {
                val updated = existing.copy(milestoneTurns = clean)
                updateSpeakingPrompt(updated)
            }
        } else {
            // Global milestone changed: keep topics at 0 following global, and update topics that matched oldGlobal
            speakingPrompts.value
                .filter { it.milestoneTurns == oldGlobal }
                .forEach { prompt ->
                    updateSpeakingPrompt(prompt.copy(milestoneTurns = clean))
                }
        }
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                supabaseService.saveNovaMilestoneTarget(clean)
            }
        }
    }

    suspend fun translateToAssamese(englishSentence: String): com.example.util.AssameseTranslator.TranslationResult {
        val apiKey = getEffectiveGeminiApiKey()
        return if (isGeminiApiKeyConfigured()) {
            if (_aiProviderType.value == "CUSTOM_ENDPOINT") {
                com.example.util.AssameseTranslator.translateWithCustomEndpoint(
                    englishSentence = englishSentence,
                    endpointUrl = _customEndpointUrl.value,
                    apiKey = apiKey,
                    modelName = _customModelName.value
                )
            } else {
                com.example.util.AssameseTranslator.translateWithAi(
                    englishSentence = englishSentence,
                    apiKey = apiKey,
                    model = _activeAiModel.value.ifBlank { appPreferences.getSelectedAiModel() }
                )
            }
        } else {
            com.example.util.AssameseTranslator.translate(englishSentence)
        }
    }

    suspend fun generateExamplesForCurrentQuestion(
        question: String,
        topic: SpeakingPrompt?,
        forceRefresh: Boolean = false
    ): List<String> {
        val apiKey = getEffectiveGeminiApiKey()
        return if (apiKey.isNotBlank()) {
            com.example.util.ExampleAnswerGenerator.generateWithAi(
                question = question,
                topic = topic,
                apiKey = apiKey,
                model = appPreferences.getSelectedAiModel(),
                forceRefresh = forceRefresh
            )
        } else {
            com.example.util.ExampleAnswerGenerator.generateForQuestion(question, topic)
        }
    }

    fun evaluateInputSpeech(
        spoken: String,
        isVoiceInput: Boolean = false,
        spokenAlternatives: List<String> = emptyList()
    ) {
        val cleanSpoken = spoken.trim()
        if (cleanSpoken.isBlank()) return
        if (isVoiceInput) {
            recordDailyMissionSpeakingTurn()
        }

        val inGamesTab = _currentStudentTab.value == StudentTab.GAMES
        val inPracticeTab = _currentStudentTab.value == StudentTab.PRACTICE
        val activeGameNow = _activeGame.value
        val activeSubTabNow = _speakingSubTab.value

        val isPronunciationBattleMode =
            (inGamesTab && activeGameNow == ActiveGameType.PRONUNCIATION_BATTLE) ||
                (!inPracticeTab && activeGameNow == ActiveGameType.PRONUNCIATION_BATTLE &&
                    !_activePronunciationBattleTarget.value.isNullOrBlank())

        val isSpeak30Mode = inGamesTab && activeGameNow == ActiveGameType.SPEAK_30_SECONDS
        val isPronunciationCoachMode =
            inPracticeTab && activeSubTabNow == SpeakingSubTab.PRONUNCIATION_COACH
        val isAdventureSpeakingMode =
            inPracticeTab && activeSubTabNow == SpeakingSubTab.ENGLISH_ADVENTURE &&
                _activeAdventureMission.value != null
        val isNovaChat = !inGamesTab && activeSubTabNow == SpeakingSubTab.AI_PARTNER

        if (isNovaChat && _isAiEvaluating.value) return
        if (!isNovaChat) {
            evaluationJob?.cancel()
        }

        val activeTopic = _activeConversationTopic.value
        val effectiveDrillTarget = _activePronunciationDrill.value?.wordOrSentence
            ?: repository.pronunciationDrills.value.find { it.wordOrSentence.equals("Specifically", ignoreCase = true) }?.wordOrSentence
            ?: repository.pronunciationDrills.value.firstOrNull()?.wordOrSentence

        val target: String? = when {
            isPronunciationBattleMode -> _activePronunciationBattleTarget.value
            isSpeak30Mode -> null
            isPronunciationCoachMode -> effectiveDrillTarget
            isAdventureSpeakingMode -> _activeAdventureMission.value?.let { com.example.util.AdventureMissionHelper.effectiveSpeakingTarget(it) }
            isNovaChat -> null
            _activeAdventureMission.value != null -> _activeAdventureMission.value?.let { com.example.util.AdventureMissionHelper.effectiveSpeakingTarget(it) }
            _activePronunciationDrill.value != null -> _activePronunciationDrill.value?.wordOrSentence
            _activeRoleplay.value != null -> {
                val idx = roleplayTurnIndex.value
                val turn = _activeRoleplay.value?.turns?.getOrNull(idx)
                turn?.text
            }
            else -> null
        }

        val isTargetPronunciationMode = !target.isNullOrBlank() &&
            (isPronunciationBattleMode || isPronunciationCoachMode || isAdventureSpeakingMode || !isNovaChat && !isSpeak30Mode)

        // Target-phrase pronunciation drills, battle challenges, and adventure speaking missions
        // evaluate immediately with word-by-word phoneme accuracy against the exact target phrase.
        if (isTargetPronunciationMode) {
            _isAiEvaluating.value = false
            val eval = EvaluationEngine.evaluateSpeech(
                spokenText = cleanSpoken,
                targetPhrase = target,
                spokenAlternatives = spokenAlternatives
            )
            _lastEvaluation.value = eval
            if (eval.overallScore > 0) {
                if (!isPronunciationBattleMode) {
                    repository.recordSpeakingPracticeResult(eval, practiceMinutesToAdd = 2)
                    if (eval.overallScore >= 60) {
                        val xpEarned = (eval.overallScore * 0.4).toInt().coerceAtLeast(10)
                        val coinsEarned = 10
                        repository.addRewards(xpEarned, coinsEarned)
                    }
                    syncCurrentStudentProgressToSupabase()
                } else {
                    val matchedWords = eval.phonemeAccuracy.count { it.second }
                    val wordAccuracy = if (eval.phonemeAccuracy.isNotEmpty()) {
                        (matchedWords * 100) / eval.phonemeAccuracy.size
                    } else {
                        0
                    }
                    val activeTargetBattle = repository.pronunciationBattleChallenges.value
                        .firstOrNull { it.challengeSentence.trim().equals(target.trim(), ignoreCase = true) }
                    val requiredTarget = activeTargetBattle?.passingScore ?: 75
                    if (matchedWords > 0 && eval.pronunciationScore >= requiredTarget && wordAccuracy >= requiredTarget) {
                        repository.recordSpeakingPracticeResult(eval, practiceMinutesToAdd = 2)
                        syncCurrentStudentProgressToSupabase()
                    }
                }
            }
            return
        }

        _isAiEvaluating.value = true

        // Capture conversation context & previous question BEFORE appending the student's current turn
        val historyBeforeStudent = if (isNovaChat) _novaChatMessages.value else emptyList()
        val previousNovaQuestion = if (isNovaChat) _activeCoachQuestion.value else null
        val studentTurnNumber = if (isNovaChat) historyBeforeStudent.count { !it.isNova } + 1 else 1
        val targetTurns = if (isNovaChat && activeTopic != null) {
            (if (activeTopic.milestoneTurns > 0) activeTopic.milestoneTurns else _novaMilestoneTarget.value).coerceAtLeast(1)
        } else {
            6
        }
        val studentCefrLevel = studentProfile.value.currentLevel.cefr.ifBlank { "B1" }

        // If speaking with Nova in AI partner chat, append student's spoken/typed message immediately
        val historyForNova = if (isNovaChat && activeTopic != null) {
            val studentTurn = NovaChatMessage(
                id = "student_${System.currentTimeMillis()}",
                isNova = false,
                text = cleanSpoken,
                isQuestion = false,
                questionNumber = _novaTurnCount.value
            )
            val updated = _novaChatMessages.value + studentTurn
            _novaChatMessages.value = updated
            val studentId = currentUser.value.id.ifBlank { "default_student" }
            appPreferences.saveNovaSession(studentId, activeTopic.id, updated)
            updated
        } else {
            emptyList()
        }

        evaluationJob = viewModelScope.launch {
            _isAiEvaluating.value = true
            try {
                val effectiveKey = getEffectiveGeminiApiKey()

                val eval = if (isGeminiApiKeyConfigured()) {
                    val contextPrompt = if (isNovaChat && activeTopic != null) {
                        "Topic: ${activeTopic.title} (Category: ${activeTopic.category}, Level: ${activeTopic.difficultyLevel})\nTarget Keywords: ${activeTopic.recommendedKeywords.joinToString(", ")}\nFollow-up Coaching Tip: ${activeTopic.followUpTip}"
                    } else null

                    val aiResult = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                        if (_aiProviderType.value == "CUSTOM_ENDPOINT") {
                            GeminiSpeechEvaluator.evaluateSpeechCustomEndpoint(
                                endpointUrl = _customEndpointUrl.value,
                                apiKey = effectiveKey,
                                modelName = _customModelName.value,
                                spokenText = cleanSpoken,
                                targetPhrase = target,
                                conversationContext = contextPrompt,
                                conversationHistory = historyBeforeStudent,
                                previousNovaQuestion = previousNovaQuestion,
                                topicTitle = activeTopic?.title,
                                topicCategory = activeTopic?.category,
                                difficultyLevel = activeTopic?.difficultyLevel,
                                currentTurn = studentTurnNumber,
                                targetTurns = targetTurns,
                                studentCefrLevel = studentCefrLevel,
                                isVoiceInput = isVoiceInput
                            )
                        } else {
                            GeminiSpeechEvaluator.evaluateSpeech(
                                apiKey = effectiveKey,
                                spokenText = cleanSpoken,
                                targetPhrase = target,
                                conversationContext = contextPrompt,
                                conversationHistory = historyBeforeStudent,
                                previousNovaQuestion = previousNovaQuestion,
                                model = _activeAiModel.value,
                                topicTitle = activeTopic?.title,
                                topicCategory = activeTopic?.category,
                                difficultyLevel = activeTopic?.difficultyLevel,
                                currentTurn = studentTurnNumber,
                                targetTurns = targetTurns,
                                studentCefrLevel = studentCefrLevel,
                                isVoiceInput = isVoiceInput
                            )
                        }
                    } ?: Result.failure(Exception("Cloud AI took too long, replied instantly on-device"))

                    if (aiResult.isSuccess) {
                        val rawAiEval = aiResult.getOrThrow()
                        if (isNovaChat && activeTopic != null) {
                            val nextTurn = _novaTurnCount.value + 1
                            _novaTurnCount.value = nextTurn
                            val fallbackEngineEval = if (rawAiEval.aiCoachResponse.isNullOrBlank() || (studentTurnNumber >= targetTurns && !rawAiEval.isSessionSummary)) {
                                HumanConversationEngine.generateReply(
                                    spokenText = cleanSpoken,
                                    topic = activeTopic,
                                    previousMessages = historyBeforeStudent,
                                    lastNovaQuestion = previousNovaQuestion.orEmpty(),
                                    baseEval = rawAiEval,
                                    studentName = currentUser.value.name,
                                    currentTurn = studentTurnNumber,
                                    targetTurns = targetTurns,
                                    isVoiceInput = isVoiceInput
                                )
                            } else null

                            val isSummaryTurn = rawAiEval.isSessionSummary || studentTurnNumber >= targetTurns
                            val rawCoachReply = rawAiEval.aiCoachResponse?.trim()?.takeIf { it.isNotBlank() }
                                ?: fallbackEngineEval?.aiCoachResponse.orEmpty()
                            val extractedQuestion = rawAiEval.followUpQuestion?.trim()?.takeIf { it.isNotBlank() }
                                ?: com.example.util.AssameseTranslator.extractCleanQuestion(rawCoachReply).takeIf { it.isNotBlank() }
                                ?: fallbackEngineEval?.followUpQuestion.orEmpty()
                            val nextCoachQuestion = if (isSummaryTurn && !extractedQuestion.contains("another topic", ignoreCase = true)) {
                                "Would you like to practise another topic?"
                            } else {
                                extractedQuestion
                            }

                            val safetyCheck = if (!rawAiEval.hasGrammarMistake) {
                                HumanConversationEngine.analyzeGrammarDeterministic(
                                    spoken = cleanSpoken,
                                    topic = activeTopic,
                                    isVoiceInput = isVoiceInput,
                                    lastNovaQuestion = previousNovaQuestion
                                ).takeIf { it.hasError && !it.correctedSentence.isNullOrBlank() }
                            } else null

                            val lastNovaEval = historyBeforeStudent.lastOrNull { it.isNova }?.evaluation
                            val alreadyRetriedSameTurn = lastNovaEval?.hasGrammarMistake == true &&
                                lastNovaEval.detectedWeakWords.contains("contextual-retry")
                            val shouldRetryQuestion = safetyCheck?.isContextualMistake == true &&
                                !alreadyRetriedSameTurn &&
                                !previousNovaQuestion.isNullOrBlank() &&
                                !isSummaryTurn

                            val effectiveCorrected = rawAiEval.correctedSentence?.takeIf { it.isNotBlank() }
                                ?: safetyCheck?.correctedSentence
                                ?: fallbackEngineEval?.correctedSentence
                            val effectiveHasMistake = rawAiEval.hasGrammarMistake ||
                                !effectiveCorrected.isNullOrBlank() ||
                                (safetyCheck?.hasError == true) ||
                                (fallbackEngineEval?.hasGrammarMistake == true)
                            val effectiveExplanation = safetyCheck?.explanation?.takeIf { it.isNotBlank() }
                                ?: rawAiEval.grammarExplanation?.takeIf { it.isNotBlank() }
                                ?: fallbackEngineEval?.grammarExplanation
                                ?: if (effectiveHasMistake) rawAiEval.suggestedImprovement else "Your sentence is grammatically correct."
                            val effectiveNatural = rawAiEval.naturalExpression?.takeIf { it.isNotBlank() }
                                ?: safetyCheck?.naturalExpression
                                ?: fallbackEngineEval?.naturalExpression

                            val effectiveFollowUpQuestion = if (shouldRetryQuestion) {
                                com.example.util.AssameseTranslator.extractCleanQuestion(previousNovaQuestion.orEmpty())
                                    .ifBlank { nextCoachQuestion }
                            } else {
                                nextCoachQuestion
                            }

                            val coachReplyBaseRaw = when {
                                isSummaryTurn && !rawAiEval.isSessionSummary && fallbackEngineEval != null ->
                                    fallbackEngineEval.aiCoachResponse.orEmpty()
                                shouldRetryQuestion ->
                                    "Let's try answering that one more time using the example above. $effectiveFollowUpQuestion"
                                effectiveFollowUpQuestion.isNotBlank() && !rawCoachReply.contains("?") ->
                                    "$rawCoachReply $effectiveFollowUpQuestion".trim()
                                else -> rawCoachReply
                            }
                            val coachReplyBase = if (effectiveHasMistake) {
                                coachReplyBaseRaw
                                    .replace(Regex("(?i)your sentence is grammatically correct\\.?\\s*"), "")
                                    .replace(Regex("""^(?i)(excellent|perfect|great job|amazing|wonderful|well done|love that)[!.]?\s*"""), "")
                                    .trim()
                            } else {
                                coachReplyBaseRaw
                            }
                            val coachReply = if (
                                effectiveHasMistake &&
                                !effectiveCorrected.isNullOrBlank() &&
                                !coachReplyBase.contains("❌ Your Sentence:")
                            ) {
                                HumanConversationEngine.formatMandatoryMistakeResponse(
                                    originalSentence = cleanSpoken,
                                    correctedSentence = effectiveCorrected,
                                    explanation = effectiveExplanation,
                                    naturalEnglish = effectiveNatural,
                                    continuationText = HumanConversationEngine.extractContinuationAfterCorrection(coachReplyBase)
                                        .ifBlank { effectiveFollowUpQuestion }
                                )
                            } else {
                                coachReplyBase
                            }

                            val resolvedSuggestions = when {
                                !isSummaryTurn -> emptyList()
                                rawAiEval.improvementSuggestions.isNotEmpty() -> rawAiEval.improvementSuggestions.take(3)
                                !fallbackEngineEval?.improvementSuggestions.isNullOrEmpty() -> fallbackEngineEval!!.improvementSuggestions.take(3)
                                else -> listOf(
                                    rawAiEval.suggestedImprovement.ifBlank { "Use full, clear sentences with accurate linking verbs like 'is' and 'am'." },
                                    "Add one simple reason using 'because' when answering questions on ${activeTopic.title}."
                                )
                            }

                            val adjustedGrammarScore = when {
                                safetyCheck?.isContextualMistake == true -> rawAiEval.grammarScore.coerceAtMost(58)
                                safetyCheck?.hasError == true -> rawAiEval.grammarScore.coerceAtMost(72)
                                else -> rawAiEval.grammarScore
                            }
                            val adjustedVocabScore = if (safetyCheck?.isContextualMistake == true) {
                                rawAiEval.vocabularyScore.coerceAtMost(52)
                            } else {
                                rawAiEval.vocabularyScore
                            }
                            val adjustedOverallScore = when {
                                safetyCheck?.isContextualMistake == true -> rawAiEval.overallScore.coerceAtMost(58)
                                safetyCheck?.hasError == true -> rawAiEval.overallScore.coerceAtMost(84)
                                else -> rawAiEval.overallScore
                            }
                            val adjustedWeakWords = if (shouldRetryQuestion) {
                                (rawAiEval.detectedWeakWords + "contextual-retry").distinct()
                            } else {
                                rawAiEval.detectedWeakWords
                            }

                            val effectiveAiEval = rawAiEval.copy(
                                overallScore = adjustedOverallScore,
                                grammarScore = adjustedGrammarScore,
                                vocabularyScore = adjustedVocabScore,
                                detectedWeakWords = adjustedWeakWords,
                                aiCoachResponse = coachReply,
                                followUpQuestion = effectiveFollowUpQuestion,
                                isSessionSummary = isSummaryTurn,
                                improvementSuggestions = resolvedSuggestions,
                                correctedSentence = effectiveCorrected,
                                naturalExpression = effectiveNatural,
                                hasGrammarMistake = effectiveHasMistake,
                                grammarExplanation = effectiveExplanation,
                                hint = if (shouldRetryQuestion) safetyCheck?.shortTip ?: rawAiEval.hint else rawAiEval.hint
                            )

                            val immediateExamples = if (!shouldRetryQuestion && effectiveAiEval.exampleAnswers.isNotEmpty()) {
                                effectiveAiEval.exampleAnswers
                            } else {
                                com.example.util.ExampleAnswerGenerator.generateForQuestion(effectiveFollowUpQuestion, activeTopic)
                            }
                            val spokenAudioPrompt = HumanConversationEngine.buildSpokenAudioPrompt(coachReply, effectiveAiEval)
                            val novaTurnId = "nova_reply_${System.currentTimeMillis()}"
                            val novaTurn = NovaChatMessage(
                                id = novaTurnId,
                                isNova = true,
                                text = coachReply,
                                audioPrompt = spokenAudioPrompt,
                                evaluation = effectiveAiEval,
                                isQuestion = true,
                                questionNumber = nextTurn,
                                hint = effectiveAiEval.hint ?: _novaCurrentHint.value,
                                exampleAnswers = immediateExamples
                            )
                            val finalHistory = historyForNova + novaTurn
                            _novaChatMessages.value = finalHistory
                            if (!effectiveAiEval.hint.isNullOrBlank()) _novaCurrentHint.value = effectiveAiEval.hint
                            _novaCurrentExamples.value = immediateExamples
                            _activeCoachQuestion.value = effectiveFollowUpQuestion

                            val studentId = currentUser.value.id.ifBlank { "default_student" }
                            appPreferences.saveNovaSession(studentId, activeTopic.id, finalHistory)

                            if (_aiVoiceReplyEnabled.value && spokenAudioPrompt.isNotBlank()) {
                                speakAudio(spokenAudioPrompt)
                            }

                            if (!shouldRetryQuestion &&
                                effectiveAiEval.exampleAnswers.isEmpty() &&
                                effectiveKey.isNotBlank() &&
                                effectiveFollowUpQuestion.isNotBlank() &&
                                com.example.util.ExampleAnswerGenerator.matchCuratedExamples(effectiveFollowUpQuestion, activeTopic) == null
                            ) {
                                val targetTopic = activeTopic
                                val targetModel = _activeAiModel.value
                                viewModelScope.launch {
                                    val aiExamples = try {
                                        com.example.util.ExampleAnswerGenerator.generateWithAi(
                                            question = effectiveFollowUpQuestion,
                                            topic = targetTopic,
                                            apiKey = effectiveKey,
                                            model = targetModel
                                        )
                                    } catch (_: Throwable) {
                                        emptyList()
                                    }
                                    if (aiExamples.isNotEmpty()) {
                                        if (_activeCoachQuestion.value == effectiveFollowUpQuestion) {
                                            _novaCurrentExamples.value = aiExamples
                                        }
                                        val updatedMessages = _novaChatMessages.value.map { msg ->
                                            if (msg.id == novaTurnId) msg.copy(exampleAnswers = aiExamples) else msg
                                        }
                                        _novaChatMessages.value = updatedMessages
                                        appPreferences.saveNovaSession(studentId, targetTopic.id, updatedMessages)
                                    }
                                }
                            }
                            effectiveAiEval
                        } else {
                            if (_aiVoiceReplyEnabled.value && !rawAiEval.aiCoachResponse.isNullOrBlank()) {
                                val spokenAudio = HumanConversationEngine.buildSpokenAudioPrompt(rawAiEval.aiCoachResponse, rawAiEval)
                                speakAudio(spokenAudio)
                                _activeCoachQuestion.value = rawAiEval.aiCoachResponse
                            }
                            rawAiEval
                        }
                    } else {
                        // Graceful human-like fallback when Cloud AI is unreachable/timed out
                        val baseEval = EvaluationEngine.evaluateSpeech(
                            spokenText = cleanSpoken,
                            targetPhrase = target
                        )
                        val errMsg = aiResult.exceptionOrNull()?.message ?: "Network error"
                        if (isNovaChat && activeTopic != null) {
                            val nextTurn = _novaTurnCount.value + 1
                            _novaTurnCount.value = nextTurn
                            val humanEval = HumanConversationEngine.generateReply(
                                spokenText = cleanSpoken,
                                topic = activeTopic,
                                previousMessages = historyBeforeStudent,
                                lastNovaQuestion = previousNovaQuestion.orEmpty(),
                                baseEval = baseEval,
                                studentName = currentUser.value.name,
                                currentTurn = studentTurnNumber,
                                targetTurns = targetTurns,
                                isVoiceInput = isVoiceInput
                            )
                            val fallbackEval = humanEval.copy(
                                feedback = "💡 Cloud AI Notice ($errMsg)\n\nEvaluated on-device:\n${humanEval.feedback}"
                            )
                            val humanReply = fallbackEval.aiCoachResponse.orEmpty()
                            val humanFollowUp = fallbackEval.followUpQuestion.orEmpty()
                            val spokenAudioPrompt = HumanConversationEngine.buildSpokenAudioPrompt(humanReply, fallbackEval)
                            val novaTurn = NovaChatMessage(
                                id = "nova_fb_${System.currentTimeMillis()}",
                                isNova = true,
                                text = humanReply,
                                audioPrompt = spokenAudioPrompt,
                                evaluation = fallbackEval,
                                isQuestion = true,
                                questionNumber = nextTurn,
                                hint = fallbackEval.hint,
                                exampleAnswers = fallbackEval.exampleAnswers
                            )
                            val finalHistory = historyForNova + novaTurn
                            _novaChatMessages.value = finalHistory
                            _activeCoachQuestion.value = humanFollowUp.ifBlank { humanReply }
                            fallbackEval.hint?.let { _novaCurrentHint.value = it }
                            if (fallbackEval.exampleAnswers.isNotEmpty()) _novaCurrentExamples.value = fallbackEval.exampleAnswers
                            val studentId = currentUser.value.id.ifBlank { "default_student" }
                            appPreferences.saveNovaSession(studentId, activeTopic.id, finalHistory)
                            if (_aiVoiceReplyEnabled.value && spokenAudioPrompt.isNotBlank()) {
                                speakAudio(spokenAudioPrompt)
                            }
                            fallbackEval
                        } else {
                            baseEval.copy(
                                feedback = "💡 Cloud AI Notice ($errMsg)\n\nNova evaluated on-device:\n${baseEval.feedback}"
                            )
                        }
                    }
                } else {
                    // On-device Human Conversation Engine when no Cloud AI key is configured
                    val baseEval = EvaluationEngine.evaluateSpeech(
                        spokenText = cleanSpoken,
                        targetPhrase = target
                    )
                    if (isNovaChat && activeTopic != null) {
                        val nextTurn = _novaTurnCount.value + 1
                        _novaTurnCount.value = nextTurn
                        val humanEval = HumanConversationEngine.generateReply(
                            spokenText = cleanSpoken,
                            topic = activeTopic,
                            previousMessages = historyBeforeStudent,
                            lastNovaQuestion = previousNovaQuestion.orEmpty(),
                            baseEval = baseEval,
                            studentName = currentUser.value.name,
                            currentTurn = studentTurnNumber,
                            targetTurns = targetTurns,
                            isVoiceInput = isVoiceInput
                        )
                        val humanReply = humanEval.aiCoachResponse.orEmpty()
                        val humanFollowUp = humanEval.followUpQuestion.orEmpty()
                        val spokenAudioPrompt = HumanConversationEngine.buildSpokenAudioPrompt(humanReply, humanEval)
                        val novaTurn = NovaChatMessage(
                            id = "nova_ondev_${System.currentTimeMillis()}",
                            isNova = true,
                            text = humanReply,
                            audioPrompt = spokenAudioPrompt,
                            evaluation = humanEval,
                            isQuestion = true,
                            questionNumber = nextTurn,
                            hint = humanEval.hint,
                            exampleAnswers = humanEval.exampleAnswers
                        )
                        val finalHistory = historyForNova + novaTurn
                        _novaChatMessages.value = finalHistory
                        _activeCoachQuestion.value = humanFollowUp.ifBlank { humanReply }
                        humanEval.hint?.let { _novaCurrentHint.value = it }
                        if (humanEval.exampleAnswers.isNotEmpty()) _novaCurrentExamples.value = humanEval.exampleAnswers
                        val studentId = currentUser.value.id.ifBlank { "default_student" }
                        appPreferences.saveNovaSession(studentId, activeTopic.id, finalHistory)
                        if (_aiVoiceReplyEnabled.value && spokenAudioPrompt.isNotBlank()) {
                            speakAudio(spokenAudioPrompt)
                        }
                        humanEval
                    } else {
                        baseEval
                    }
                }

                _lastEvaluation.value = eval
            } finally {
                _isAiEvaluating.value = false
            }

            val eval = _lastEvaluation.value ?: return@launch

            if (eval.overallScore > 0) {
                // Dynamically update CEFR spoken proficiency, streaks, and practice metrics according to student's speech
                repository.recordSpeakingPracticeResult(eval, practiceMinutesToAdd = 2)

                // If score is good, reward XP and coins
                if (eval.overallScore >= 60) {
                    val xpEarned = (eval.overallScore * 0.4).toInt().coerceAtLeast(10)
                    val coinsEarned = 10
                    repository.addRewards(xpEarned, coinsEarned)
                }
                syncCurrentStudentProgressToSupabase()
            }
        }
    }


    fun incrementDailyPracticeStreak(): Boolean {
        val studentId = currentUser.value.id.ifBlank { "default_student" }
        val today = LinguaQuestRepository.getTodayDateString()
        if (appPreferences.isDailyStreakBonusClaimedToday(studentId, today)) {
            _dailyStreakBonusClaimedToday.value = true
            return false
        }
        appPreferences.markDailyStreakBonusClaimedToday(studentId, today)
        _dailyStreakBonusClaimedToday.value = true
        repository.incrementDailyStreak(forceIncrementToday = true)
        _streakFreezes.value = appPreferences.getStreakFreezes(studentId)
        rewardGameWin(30, 10)
        return true
    }

    // --- Engagement Suite Actions ---

    private fun activeEngagementStudentId(): String =
        currentUser.value.id.trim().ifBlank { "default_student" }

    private fun refreshEngagementStateLocal(studentId: String = activeEngagementStudentId()) {
        val today = LinguaQuestRepository.getTodayDateString()
        _dailyMissionState.value = appPreferences.getDailyMissionState(studentId, today)
        _streakFreezes.value = appPreferences.getStreakFreezes(studentId)
        _wordOfDayClaimedToday.value = appPreferences.isWordOfDayClaimedToday(studentId, today)
        _totalKudosReceived.value = appPreferences.getTotalKudosReceived(studentId)
        val latest = appPreferences.getLatestKudos(studentId)
        val dismissedId = appPreferences.getDismissedKudosId(studentId)
        _activeKudos.value = latest?.takeIf { it.id.isNotBlank() && it.id != dismissedId }
    }

    fun getTodayWordOfTheDay(): WordOfTheDay {
        val list = EngagementCatalog.WORD_OF_THE_DAY_LIST
        val cal = java.util.Calendar.getInstance()
        val idx = (cal.get(java.util.Calendar.YEAR) * 366 + cal.get(java.util.Calendar.DAY_OF_YEAR)) % list.size
        return list[idx.coerceIn(list.indices)]
    }

    private fun updateTodayMissions(transform: (DailyMissionState) -> DailyMissionState) {
        if (currentUser.value.role != Role.STUDENT) return
        val studentId = activeEngagementStudentId()
        val today = LinguaQuestRepository.getTodayDateString()
        val current = appPreferences.getDailyMissionState(studentId, today)
        val next = transform(current).copy(date = today)
        appPreferences.saveDailyMissionState(studentId, next)
        _dailyMissionState.value = next
    }

    fun recordDailyMissionBattleWin() {
        updateTodayMissions { it.copy(battleWins = (it.battleWins + 1).coerceAtMost(99)) }
    }

    fun recordDailyMissionGameRound() {
        updateTodayMissions { it.copy(gameRounds = (it.gameRounds + 1).coerceAtMost(99)) }
    }

    fun recordDailyMissionSpeakingTurn() {
        updateTodayMissions { it.copy(speakingTurns = (it.speakingTurns + 1).coerceAtMost(99)) }
    }

    fun claimDailyMission(missionId: String): Boolean {
        val spec = EngagementCatalog.DAILY_MISSION_SPECS.firstOrNull { it.id == missionId } ?: return false
        val studentId = activeEngagementStudentId()
        val today = LinguaQuestRepository.getTodayDateString()
        val current = appPreferences.getDailyMissionState(studentId, today)
        if (missionId in current.claimedMissionIds) return false
        if (current.progressFor(missionId) < spec.target) return false
        val next = current.copy(claimedMissionIds = current.claimedMissionIds + missionId)
        appPreferences.saveDailyMissionState(studentId, next)
        _dailyMissionState.value = next
        rewardGameWin(spec.xpReward, spec.coinReward)
        return true
    }

    fun claimDailyMissionChest(): Boolean {
        val studentId = activeEngagementStudentId()
        val today = LinguaQuestRepository.getTodayDateString()
        val current = appPreferences.getDailyMissionState(studentId, today)
        if (current.chestClaimed) return false
        val allClaimed = EngagementCatalog.DAILY_MISSION_SPECS.all { it.id in current.claimedMissionIds }
        if (!allClaimed) return false
        val next = current.copy(chestClaimed = true)
        appPreferences.saveDailyMissionState(studentId, next)
        _dailyMissionState.value = next
        rewardGameWin(EngagementCatalog.DAILY_CHEST_XP, EngagementCatalog.DAILY_CHEST_COINS)
        return true
    }

    fun buyStreakFreeze(costCoins: Int = EngagementCatalog.STREAK_FREEZE_COST_COINS): Boolean {
        val studentId = activeEngagementStudentId()
        val ok = repository.spendCoins(costCoins)
        if (!ok) return false
        val next = appPreferences.getStreakFreezes(studentId) + 1
        appPreferences.setStreakFreezes(studentId, next)
        _streakFreezes.value = next
        syncCurrentStudentProgressToSupabase()
        return true
    }

    fun claimWordOfTheDayBonus(): Boolean {
        val studentId = activeEngagementStudentId()
        val today = LinguaQuestRepository.getTodayDateString()
        if (appPreferences.isWordOfDayClaimedToday(studentId, today)) {
            _wordOfDayClaimedToday.value = true
            return false
        }
        appPreferences.markWordOfDayClaimedToday(studentId, today)
        _wordOfDayClaimedToday.value = true
        rewardGameWin(EngagementCatalog.WORD_OF_DAY_XP, EngagementCatalog.WORD_OF_DAY_COINS)
        return true
    }

    fun dismissActiveKudos() {
        val studentId = activeEngagementStudentId()
        val current = _activeKudos.value ?: return
        appPreferences.dismissKudos(studentId, current.id)
        _activeKudos.value = null
    }

    fun refreshOwnKudosIfNeeded(force: Boolean = false) {
        if (!supabaseService.isConfigured()) return
        val user = currentUser.value
        if (!_isLoggedIn.value || user.role != Role.STUDENT) return
        val studentId = user.id.trim()
        if (studentId.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastKudosCheckMillis) < 15 * 60_000L) return
        lastKudosCheckMillis = now
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val remote = supabaseService.fetchStudentKudos(studentId) ?: return@launch
                appPreferences.saveLatestKudos(studentId, remote)
                appPreferences.recordKudosCountIfNew(studentId, remote.id)
                val dismissedId = appPreferences.getDismissedKudosId(studentId)
                withContext(Dispatchers.Main) {
                    _totalKudosReceived.value = appPreferences.getTotalKudosReceived(studentId)
                    _activeKudos.value = remote.takeIf { it.id != dismissedId }
                }
            } catch (_: Exception) {}
        }
    }

    fun sendTeacherKudos(
        studentId: String,
        studentName: String,
        studentEmail: String,
        emoji: String,
        sticker: String,
        message: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        val sender = currentUser.value
        if (sender.role != Role.TEACHER && sender.role != Role.ADMIN) {
            onResult(false)
            return
        }
        val cleanId = studentId.trim()
        if (cleanId.isBlank() || sticker.isBlank()) {
            onResult(false)
            return
        }
        val kudos = TeacherKudos(
            id = "kudos_${System.currentTimeMillis()}",
            studentId = cleanId,
            studentName = studentName.trim(),
            studentEmail = studentEmail.trim().lowercase(),
            sticker = sticker.trim(),
            emoji = emoji.trim().ifBlank { "🌟" },
            message = message.trim(),
            senderName = sender.name.trim().ifBlank { if (sender.role == Role.ADMIN) "Admin" else "Teacher" },
            createdAtMillis = System.currentTimeMillis()
        )
        appPreferences.saveLatestKudos(cleanId, kudos)
        appPreferences.recordKudosCountIfNew(cleanId, kudos.id)
        if (!supabaseService.isConfigured()) {
            onResult(true)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try {
                supabaseService.syncStudentKudos(kudos)
            } catch (_: Exception) {
                false
            }
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun getGameMasteryForType(gameType: ActiveGameType, totalItems: Int): Pair<Int, Int> {
        if (totalItems <= 0) return 0 to 0
        val studentId = repository.currentUser.value.id.trim()
        val seenCount = when (gameType) {
            ActiveGameType.PICTURE_VOCAB ->
                appPreferences.getGameRoundDeck(studentId, "picture_vocab").seenInCycle.size
            ActiveGameType.LISTEN_CHOOSE ->
                appPreferences.getGameRoundDeck(studentId, "listen_choose").seenInCycle.size
            ActiveGameType.PRONUNCIATION_BATTLE ->
                appPreferences.getGameRoundDeck(studentId, "pronunciation_battle").seenInCycle.size
            ActiveGameType.MISSING_LETTERS -> {
                val cats = listOf("all") + repository.missingLettersChallenges.value.map { it.category.trim().lowercase() }.distinct()
                cats.flatMap { appPreferences.getGameRoundDeck(studentId, "missing_letters_$it").seenInCycle }.distinct().size
            }
            ActiveGameType.SENTENCE_BUILDER -> {
                val ids = repository.sentenceBuilderPacks.value.map { it.id } + "default"
                ids.flatMap { appPreferences.getGameRoundDeck(studentId, "sentence_builder_$it").seenInCycle }.distinct().size
            }
            ActiveGameType.GRAMMAR_CHALLENGE -> {
                val ids = repository.grammarChallengePacks.value.map { it.id } + "default"
                ids.flatMap { appPreferences.getGameRoundDeck(studentId, "grammar_$it").seenInCycle }.distinct().size
            }
            ActiveGameType.FAST_VOCABULARY -> {
                val ids = repository.fastVocabularyPacks.value.map { it.id } + "default"
                ids.flatMap { appPreferences.getGameRoundDeck(studentId, "fast_vocab_$it").seenInCycle }.distinct().size
            }
            ActiveGameType.WORD_MATCH -> {
                val ids = listOf("all") + repository.wordMatchChallenges.value.map { it.category.trim().lowercase() }.distinct()
                ids.flatMap { appPreferences.getGameRoundDeck(studentId, "word_match_$it").seenInCycle }.distinct().size
            }
            else -> 0
        }
        return seenCount.coerceIn(0, totalItems) to totalItems
    }

    fun runCefrDiagnostic(speaking: Int, pronunciation: Int, fluency: Int, grammar: Int, vocab: Int): LearningLevel {
        val level = repository.runCefrDiagnostic(speaking, pronunciation, fluency, grammar, vocab)
        syncCurrentStudentProgressToSupabase()
        return level
    }

    fun syncCurrentStudentProgressToSupabase() {
        if (currentUser.value.role == Role.STUDENT) {
            val p = studentProfile.value
            val user = currentUser.value
            val cleanId = user.id.trim()
            val cleanEmail = user.email.trim().lowercase()
            if (cleanId.isNotBlank()) {
                appPreferences.setPendingStudentXpPush(cleanId, p.xpPoints)
            }
            viewModelScope.launch(Dispatchers.IO) {
                if (!supabaseService.isConfigured()) return@launch
                val progIdOk = supabaseService.syncStudentProgress(
                    studentId = user.id,
                    xp = p.xpPoints,
                    coins = p.coins,
                    speakingScore = p.speakingScore,
                    completedStages = p.completedStagesCount
                )
                if (cleanEmail.isNotBlank() && !cleanEmail.equals(cleanId, ignoreCase = true)) {
                    supabaseService.syncStudentProgress(
                        studentId = cleanEmail,
                        xp = p.xpPoints,
                        coins = p.coins,
                        speakingScore = p.speakingScore,
                        completedStages = p.completedStagesCount
                    )
                }
                val acctXpOk = supabaseService.patchStudentXp(
                    studentId = cleanId,
                    studentEmail = cleanEmail,
                    xpPoints = p.xpPoints
                )
                if (cleanId.isNotBlank() && progIdOk && acctXpOk) {
                    appPreferences.setPendingStudentXpPush(cleanId, null)
                }
            }
        }
    }

    fun completeStage(stageId: String, stars: Int, xpEarned: Int, coinsEarned: Int) {
        repository.completeStage(stageId, stars, xpEarned, coinsEarned)
        syncCurrentStudentProgressToSupabase()
    }

    // Roleplay progression
    fun startRoleplay(scenario: RoleplayScenario) {
        _activeRoleplay.value = scenario
        roleplayTurnIndex.value = 0
        _lastEvaluation.value = null
        // Speak initial greeting
        scenario.turns.firstOrNull()?.text?.let { speakAudio(it) }
    }

    fun nextRoleplayTurn() {
        val scenario = _activeRoleplay.value ?: return
        val currentIdx = roleplayTurnIndex.value
        if (currentIdx + 2 < scenario.turns.size) {
            roleplayTurnIndex.value = currentIdx + 2
            val aiTurn = scenario.turns[currentIdx + 1]
            speakAudio(aiTurn.text)
            _lastEvaluation.value = null
        } else {
            // Completed Roleplay!
            _celebrationReward.value = 80 to 25
            repository.addRewards(80, 25)
            syncCurrentStudentProgressToSupabase()
            _activeRoleplay.value = null
        }
    }

    fun exitRoleplay() {
        _activeRoleplay.value = null
        _lastEvaluation.value = null
    }

    // =========================================================================
    // ENGLISH ADVENTURE ACTIONS & SUPABASE CLOUD SYNC
    // =========================================================================

    fun selectAdventureWorld(world: AdventureWorld?) {
        _selectedAdventureWorld.value = world
        _activeAdventureLevel.value = null
        _activeAdventureMission.value = null
    }

    fun selectAdventureLevel(level: AdventureLevel?) {
        _activeAdventureLevel.value = level
        _activeAdventureMission.value = level?.missions?.firstOrNull()
    }

    fun startAdventureMission(mission: AdventureMission) {
        _activeAdventureMission.value = mission
        _lastEvaluation.value = null
    }

    fun exitAdventureMission() {
        _activeAdventureMission.value = null
        _lastEvaluation.value = null
    }

    fun completeAdventureMission(
        worldId: String,
        levelId: String,
        missionId: String,
        scorePercent: Int
    ): Pair<Int, Boolean> {
        val result = repository.completeAdventureMission(worldId, levelId, missionId, scorePercent)
        val progress = repository.adventureProgress.value
        val world = repository.adventureWorlds.value.find { it.id == worldId }
        val worldName = world?.name ?: "Vocabulary Island"

        // Keep ViewModel state strictly in sync with latest world and level!
        _selectedAdventureWorld.value = world
        val updatedLevel = world?.levels?.find { it.id == levelId }
        _activeAdventureLevel.value = updatedLevel

        // Trigger celebratory reward popup
        _celebrationReward.value = Pair(40 + result.first * 10, 20 + result.first * 5)

        // Sync with Supabase cloud database in background
        viewModelScope.launch {
            supabaseService.syncAdventureProgress(
                studentId = progress.studentId,
                currentWorld = worldName,
                completedLevels = progress.completedLevelIds.size,
                totalStars = progress.totalStars,
                totalCoins = progress.totalCoins,
                totalXp = progress.totalXp
            )
            // also sync general student progress table
            val p = repository.studentProfile.value
            supabaseService.syncStudentProgress(
                studentId = p.userId,
                xp = p.xpPoints,
                coins = p.coins,
                speakingScore = p.speakingScore,
                completedStages = p.completedStagesCount
            )
        }
        return result
    }

    fun claimChestAdventureReward(worldId: String, xp: Int = 50, coins: Int = 25): Boolean {
        val claimed = repository.claimAdventureChest(worldId, xp, coins)
        if (claimed) {
            repository.addRewards(xp, coins)
            _celebrationReward.value = xp to coins
            syncCurrentStudentProgressToSupabase()
            return true
        }
        return false
    }

    fun getTeacherAdventureReports(): List<StudentAdventureProgressSummary> = repository.getTeacherAdventureReports()

    fun addAdventureWorld(name: String, description: String, tagline: String, emoji: String, requiredStars: Int): AdventureWorld {
        val w = repository.addAdventureWorld(name, description, tagline, emoji, requiredStars)
        val vocab = repository.adventureWorlds.value.find { it.id == "world_vocab" }
        _selectedAdventureWorld.value = vocab ?: repository.adventureWorlds.value.firstOrNull() ?: w
        val author = currentUser.value.name.ifBlank { "Faculty Instructor" }
        syncGameChallengesWithFallback(listOf(w.toSupabaseChallenge(author)), "'${w.name}' world")
        return w
    }

    fun updateAdventureWorld(world: AdventureWorld) {
        repository.updateAdventureWorld(world)
        if (_selectedAdventureWorld.value?.id == world.id) {
            _selectedAdventureWorld.value = world
        }
        val author = currentUser.value.name.ifBlank { "Faculty Instructor" }
        syncGameChallengesWithFallback(listOf(world.toSupabaseChallenge(author)), "'${world.name}' world")
    }

    fun deleteAdventureWorld(worldId: String) {
        val removedIds = repository.deleteAdventureWorld(worldId)
        if (_selectedAdventureWorld.value?.id == worldId) {
            _selectedAdventureWorld.value = repository.adventureWorlds.value.find { it.id == "world_vocab" }
                ?: repository.adventureWorlds.value.firstOrNull()
        }
        deleteGameChallengesWithCloud(removedIds)
    }

    fun addAdventureLevel(worldId: String, title: String, description: String, emoji: String, xp: Int, coins: Int): AdventureLevel? {
        val lvl = repository.addAdventureLevel(worldId, title, description, emoji, xp, coins)
        val updatedWorld = repository.adventureWorlds.value.find { it.id == worldId }
        if (updatedWorld != null) {
            _selectedAdventureWorld.value = updatedWorld
        }
        if (lvl != null) {
            val author = currentUser.value.name.ifBlank { "Faculty Instructor" }
            val toSync = buildList {
                updatedWorld?.let { add(it.toSupabaseChallenge(author)) }
                add(lvl.toSupabaseChallenge(author))
                lvl.missions.forEach { add(it.toSupabaseChallenge(author)) }
            }
            syncGameChallengesWithFallback(toSync, "'${lvl.title}' level")
        }
        return lvl
    }

    fun updateAdventureLevel(worldId: String, levelId: String, title: String, description: String, emoji: String, xp: Int, coins: Int) {
        repository.updateAdventureLevel(worldId, levelId, title, description, emoji, xp, coins)
        val updatedWorld = repository.adventureWorlds.value.find { it.id == worldId }
        if (updatedWorld != null && _selectedAdventureWorld.value?.id == worldId) {
            _selectedAdventureWorld.value = updatedWorld
        }
        val updatedLevel = updatedWorld?.levels?.find { it.id == levelId }
        if (updatedLevel != null) {
            val author = currentUser.value.name.ifBlank { "Faculty Instructor" }
            syncGameChallengesWithFallback(listOf(updatedLevel.toSupabaseChallenge(author)), "'${updatedLevel.title}' level")
        }
    }

    fun deleteAdventureLevel(worldId: String, levelId: String) {
        val removedIds = repository.deleteAdventureLevel(worldId, levelId)
        val updatedWorld = repository.adventureWorlds.value.find { it.id == worldId }
        if (updatedWorld != null && _selectedAdventureWorld.value?.id == worldId) {
            _selectedAdventureWorld.value = updatedWorld
        }
        deleteGameChallengesWithCloud(removedIds)
    }

    fun ensureLevelHasMissions(worldId: String, levelId: String, title: String): List<AdventureMission> {
        val missions = repository.ensureLevelHasMissions(worldId, levelId, title)
        val updatedWorld = repository.adventureWorlds.value.find { it.id == worldId }
        if (updatedWorld != null && _selectedAdventureWorld.value?.id == worldId) {
            _selectedAdventureWorld.value = updatedWorld
        }
        return missions
    }

    fun addAdventureMissionType(
        displayName: String,
        emoji: String,
        baseType: AdventureMissionType
    ): AdventureMissionTypeConfig {
        val created = repository.addAdventureMissionType(displayName, emoji, baseType)
        val author = currentUser.value.name.ifBlank { "Faculty Instructor" }
        syncGameChallengesWithFallback(listOf(created.toSupabaseChallenge(author)), "'${created.displayName}' mission type")
        return created
    }

    fun updateAdventureMissionType(
        id: String,
        displayName: String,
        emoji: String,
        baseType: AdventureMissionType
    ): AdventureMissionTypeConfig? {
        val updated = repository.updateAdventureMissionType(id, displayName, emoji, baseType)
        if (updated != null) {
            val author = currentUser.value.name.ifBlank { "Faculty Instructor" }
            val affectedMissions = repository.adventureWorlds.value
                .flatMap { it.levels }
                .flatMap { it.missions }
                .filter { it.missionTypeId == id }
            val toSync = buildList {
                add(updated.toSupabaseChallenge(author))
                affectedMissions.forEach { add(it.toSupabaseChallenge(author)) }
            }
            syncGameChallengesWithFallback(toSync, "'${updated.displayName}' mission type")
        }
        return updated
    }

    fun deleteAdventureMissionType(id: String): Boolean {
        val removed = repository.deleteAdventureMissionType(id)
        if (removed) {
            deleteGameChallengesWithCloud(listOf(id))
        }
        return removed
    }

    fun resetAdventureMissionTypesToDefault() {
        repository.resetAdventureMissionTypesToDefault()
        val restoredKeys = repository.adventureMissionTypes.value.map { DeletedEntityKeys.challenge(it.id) }
        if (restoredKeys.isNotEmpty()) {
            clearDeletedTombstonesInCloud(restoredKeys)
        }
    }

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
        val created = repository.addAdventureMission(
            worldId = worldId,
            levelId = levelId,
            title = title,
            description = description,
            type = type,
            targetSentence = targetSentence,
            options = options,
            correctAnswer = correctAnswer,
            clue = clue,
            xp = xp,
            coins = coins,
            missionTypeId = missionTypeId,
            customTypeName = customTypeName,
            customTypeEmoji = customTypeEmoji
        )
        if (created != null) {
            val author = currentUser.value.name.ifBlank { "Faculty Instructor" }
            val updatedWorld = repository.adventureWorlds.value.find { it.id == worldId }
            val parentLevel = updatedWorld?.levels?.find { it.id == levelId }
            val toSync = buildList {
                updatedWorld?.let { add(it.toSupabaseChallenge(author)) }
                parentLevel?.let { add(it.toSupabaseChallenge(author)) }
                add(created.toSupabaseChallenge(author))
            }
            syncGameChallengesWithFallback(toSync, "'${created.title}' mission")
        }
        return created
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
        repository.updateAdventureMission(
            worldId = worldId,
            levelId = levelId,
            missionId = missionId,
            title = title,
            description = description,
            type = type,
            targetSentence = targetSentence,
            options = options,
            correctAnswer = correctAnswer,
            clue = clue,
            xp = xp,
            coins = coins,
            missionTypeId = missionTypeId,
            customTypeName = customTypeName,
            customTypeEmoji = customTypeEmoji
        )
        val updatedWorld = repository.adventureWorlds.value.find { it.id == worldId }
        val updatedLevel = updatedWorld?.levels?.find { it.id == levelId }
        val updatedMission = updatedLevel?.missions?.find { it.id == missionId }
        if (updatedWorld != null && _selectedAdventureWorld.value?.id == worldId) {
            _selectedAdventureWorld.value = updatedWorld
        }
        if (updatedLevel != null && _activeAdventureLevel.value?.id == levelId) {
            _activeAdventureLevel.value = updatedLevel
        }
        if (updatedMission != null) {
            if (_activeAdventureMission.value?.id == missionId) {
                _activeAdventureMission.value = updatedMission
            }
            val author = currentUser.value.name.ifBlank { "Faculty Instructor" }
            syncGameChallengesWithFallback(listOf(updatedMission.toSupabaseChallenge(author)), "'${updatedMission.title}' mission")
        }
    }

    fun deleteAdventureMission(worldId: String, levelId: String, missionId: String) {
        repository.deleteAdventureMission(worldId, levelId, missionId)
        deleteGameChallengesWithCloud(listOf(missionId))
    }

    fun resetAdventureWorldsToDefault() {
        repository.resetAdventureWorldsToDefault()
        val restoredKeys = buildList {
            repository.adventureWorlds.value.forEach { w ->
                add(DeletedEntityKeys.challenge(w.id))
                w.levels.forEach { l ->
                    add(DeletedEntityKeys.challenge(l.id))
                    l.missions.forEach { m -> add(DeletedEntityKeys.challenge(m.id)) }
                }
            }
        }
        if (restoredKeys.isNotEmpty()) {
            clearDeletedTombstonesInCloud(restoredKeys)
        }
    }

    // Games Management
    fun launchGame(game: ActiveGameType) {
        evaluationJob?.cancel()
        evaluationJob = null
        _isAiEvaluating.value = false
        _activeGame.value = game
        _lastEvaluation.value = null
        if (game != ActiveGameType.PRONUNCIATION_BATTLE) {
            _activePronunciationBattleTarget.value = null
        }
    }

    fun closeGame() {
        evaluationJob?.cancel()
        evaluationJob = null
        _isAiEvaluating.value = false
        _activeGame.value = null
        _activePronunciationBattleTarget.value = null
        _lastEvaluation.value = null
        speechManager.cancel()
    }

    fun setActivePronunciationBattleTarget(sentence: String?) {
        _activePronunciationBattleTarget.value = sentence?.trim()?.takeIf { it.isNotBlank() }
    }

    fun clearEvaluation() {
        evaluationJob?.cancel()
        evaluationJob = null
        _isAiEvaluating.value = false
        _lastEvaluation.value = null
    }

    fun rewardGameWin(xp: Int, coins: Int) {
        repository.addRewards(xp, coins)
        _celebrationReward.value = xp to coins
        syncCurrentStudentProgressToSupabase()
    }

    fun dismissCelebration() {
        _celebrationReward.value = null
    }

    fun submitAssignment(assignmentId: String, transcript: String, audioDurationSecs: Int = 45) {
        val user = currentUser.value
        val newSub = StudentSubmission(
            id = "sub_${System.currentTimeMillis()}",
            assignmentId = assignmentId,
            studentName = user.name,
            studentAvatar = user.avatarEmoji,
            audioDurationSeconds = audioDurationSecs,
            studentTranscript = transcript,
            submittedDate = "Just now",
            score = 95,
            teacherFeedback = "Great speaking effort! Clear pronunciation and natural rhythm.",
            status = "GRADED"
        )
        repository.addStudentSubmission(newSub)
        rewardGameWin(50, 15)
    }

    // Pronunciation Drill
    fun startPronunciationDrill(drill: PronunciationDrill) {
        evaluationJob?.cancel()
        evaluationJob = null
        _isAiEvaluating.value = false
        _activePronunciationDrill.value = drill
        _lastEvaluation.value = null
        speakAudio(drill.wordOrSentence, slow = true)
    }

    fun closePronunciationDrill() {
        evaluationJob?.cancel()
        evaluationJob = null
        _isAiEvaluating.value = false
        _activePronunciationDrill.value = null
        _lastEvaluation.value = null
    }

    // Teacher & Admin Speaking/Phonetics Sections
    private val _teacherSpeakingSection = MutableStateFlow(TeacherSpeakingSection.SUBMISSIONS)
    val teacherSpeakingSection: StateFlow<TeacherSpeakingSection> = _teacherSpeakingSection.asStateFlow()

    fun selectTeacherSpeakingSection(section: TeacherSpeakingSection) {
        _teacherSpeakingSection.value = section
    }

    private val _adminSpeakingSection = MutableStateFlow(AdminSpeakingSection.SPEAKING_PROMPTS)
    val adminSpeakingSection: StateFlow<AdminSpeakingSection> = _adminSpeakingSection.asStateFlow()

    fun selectAdminSpeakingSection(section: AdminSpeakingSection) {
        _adminSpeakingSection.value = section
    }

    // AI Phonetics Word Search
    private val _phoneticSearchQuery = MutableStateFlow("")
    val phoneticSearchQuery: StateFlow<String> = _phoneticSearchQuery.asStateFlow()

    private val _searchedPhoneticResult = MutableStateFlow<PhoneticSearchResult?>(null)
    val searchedPhoneticResult: StateFlow<PhoneticSearchResult?> = _searchedPhoneticResult.asStateFlow()

    private val _isSearchingPhonetics = MutableStateFlow(false)
    val isSearchingPhonetics: StateFlow<Boolean> = _isSearchingPhonetics.asStateFlow()

    fun updatePhoneticSearchQuery(query: String) {
        _phoneticSearchQuery.value = query
    }

    fun searchPhonetics(query: String = _phoneticSearchQuery.value) {
        val q = query.trim()
        if (q.isBlank()) return
        _phoneticSearchQuery.value = q
        _isSearchingPhonetics.value = true
        viewModelScope.launch {
            val result = PhoneticsAiEngine.analyzeWord(q)
            _searchedPhoneticResult.value = result
            _isSearchingPhonetics.value = false
        }
    }

    fun clearPhoneticsSearch() {
        _phoneticSearchQuery.value = ""
        _searchedPhoneticResult.value = null
        _isSearchingPhonetics.value = false
    }

    fun addSearchedWordToDrills(result: PhoneticSearchResult): PronunciationDrill {
        val drill = repository.addPronunciationDrill(
            wordOrSentence = result.word,
            ipaPhonetic = result.ipa,
            audioFocus = result.audioFocus,
            difficulty = result.difficulty,
            tips = result.coachingTip
        )
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.savePronunciationDrill(drill)
                if (ok) _cloudSyncNotice.value = "Synced '${result.word}' to Supabase cloud!"
            }
        }
        return drill
    }

    // Speaking Prompts CRUD (Teacher & Admin)
    fun addSpeakingPrompt(
        title: String,
        category: String,
        question: String,
        followUpTip: String,
        keywords: List<String>,
        minSeconds: Int = 20,
        emoji: String = "💬",
        difficultyLevel: String = "Intermediate",
        createdBy: String = "Faculty",
        milestoneTurns: Int = 0,
        weekNumber: Int = 1
    ): SpeakingPrompt {
        val prompt = repository.addSpeakingPrompt(
            title = title,
            category = category,
            question = question,
            followUpTip = followUpTip,
            recommendedKeywords = keywords,
            minSpeakingSeconds = minSeconds,
            emoji = emoji,
            difficultyLevel = difficultyLevel,
            createdBy = createdBy,
            milestoneTurns = milestoneTurns,
            weekNumber = weekNumber
        )
        appPreferences.enqueuePendingSpeakingPromptSyncId(prompt.id)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.saveSpeakingPrompt(prompt)
                if (ok) {
                    appPreferences.removePendingSpeakingPromptSyncId(prompt.id)
                    _cloudSyncNotice.value = "Published conversation topic to Week ${prompt.weekNumber} & student panel!"
                }
            }
        }
        return prompt
    }

    fun addOrUpdateSpeakingWeek(
        weekNumber: Int,
        title: String,
        subtitle: String = "Tap any topic to speak with Nova AI Coach",
        sectionLabel: String = "SECTION ${weekNumber.coerceAtLeast(1)}"
    ): SpeakingWeek {
        val creator = repository.currentUser.value?.name ?: "Faculty"
        val week = repository.addOrUpdateSpeakingWeek(
            weekNumber = weekNumber,
            title = title,
            subtitle = subtitle,
            sectionLabel = sectionLabel,
            createdBy = creator
        )
        clearDeletedTombstonesInCloud(listOf(DeletedEntityKeys.speakingWeek(week.weekNumber)))
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.saveSpeakingWeek(week)
                if (ok) _cloudSyncNotice.value = "Published '${week.title}' to Supabase cloud & student panel!"
            }
        }
        return week
    }

    fun deleteSpeakingWeek(weekNumber: Int) {
        val reassigned = repository.deleteSpeakingWeek(weekNumber)
        persistDeletedTombstonesToCloud(listOf(DeletedEntityKeys.speakingWeek(weekNumber)))
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                supabaseService.deleteSpeakingWeek(weekNumber)
                reassigned.forEach { supabaseService.saveSpeakingPrompt(it) }
            }
        }
    }

    fun updateSpeakingPrompt(prompt: SpeakingPrompt) {
        val previous = repository.speakingPrompts.value.firstOrNull { it.id == prompt.id }
        val titleOrQuestionChanged = previous == null ||
            !previous.title.trim().equals(prompt.title.trim(), ignoreCase = true) ||
            !previous.question.trim().equals(prompt.question.trim(), ignoreCase = true)
        if (titleOrQuestionChanged) {
            appPreferences.clearNovaSessionsForTopic(prompt.id)
        }
        repository.updateSpeakingPrompt(prompt)
        // Refresh active topic immediately; reload session if title or question changed
        if (_activeConversationTopic.value?.id == prompt.id) {
            _activeConversationTopic.value = prompt
            if (titleOrQuestionChanged) {
                loadNovaSession(prompt, autoSpeak = false)
            }
        }
        appPreferences.enqueuePendingSpeakingPromptSyncId(prompt.id)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.saveSpeakingPrompt(prompt)
                if (ok) {
                    appPreferences.removePendingSpeakingPromptSyncId(prompt.id)
                    _cloudSyncNotice.value = "Updated prompt in Supabase database!"
                }
            }
        }
    }

    fun deleteSpeakingPrompt(promptId: String) {
        repository.deleteSpeakingPrompt(promptId)
        persistDeletedTombstonesToCloud(listOf(DeletedEntityKeys.speakingPrompt(promptId)))
        if (_activeConversationTopic.value?.id == promptId) {
            val fallback = repository.speakingPrompts.value.firstOrNull()
            _activeConversationTopic.value = fallback
            _activeCoachQuestion.value = fallback?.question ?: "When do you usually wake up on weekdays?"
        }
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                supabaseService.deleteSpeakingPrompt(promptId)
            }
        }
    }

    // Pronunciation Drills CRUD (Teacher & Admin)
    fun addPronunciationDrill(
        wordOrSentence: String,
        ipaPhonetic: String,
        audioFocus: String,
        difficulty: String,
        tips: String
    ): PronunciationDrill {
        val drill = repository.addPronunciationDrill(wordOrSentence, ipaPhonetic, audioFocus, difficulty, tips)
        appPreferences.enqueuePendingDrillSyncId(drill.id)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.savePronunciationDrill(drill)
                if (ok) {
                    appPreferences.removePendingDrillSyncId(drill.id)
                    _cloudSyncNotice.value = "Saved drill to Supabase cloud & student panel!"
                }
            }
        }
        return drill
    }

    fun updatePronunciationDrill(drill: PronunciationDrill) {
        repository.updatePronunciationDrill(drill)
        appPreferences.enqueuePendingDrillSyncId(drill.id)
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                val ok = supabaseService.savePronunciationDrill(drill)
                if (ok) {
                    appPreferences.removePendingDrillSyncId(drill.id)
                    _cloudSyncNotice.value = "Updated drill in Supabase database!"
                }
            }
        }
    }

    fun deletePronunciationDrill(drillId: String) {
        repository.deletePronunciationDrill(drillId)
        persistDeletedTombstonesToCloud(listOf(DeletedEntityKeys.pronunciationDrill(drillId)))
        if (_activePronunciationDrill.value?.id == drillId) {
            _activePronunciationDrill.value = null
        }
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                supabaseService.deletePronunciationDrill(drillId)
            }
        }
    }

    // Roleplay Scenarios CRUD (Teacher & Admin)
    fun addRoleplayScenario(
        title: String,
        situation: String,
        partnerRole: String,
        userRole: String,
        difficulty: String,
        emoji: String,
        turns: List<DialogueTurn>
    ): RoleplayScenario {
        return repository.addRoleplayScenario(title, situation, partnerRole, userRole, difficulty, emoji, turns)
    }

    fun deleteRoleplayScenario(id: String) {
        repository.deleteRoleplayScenario(id)
        persistDeletedTombstonesToCloud(listOf(DeletedEntityKeys.roleplay(id)))
    }

    // Cloud sync feedback for Teacher & Student panels
    private val _cloudSyncNotice = MutableStateFlow<String?>(null)
    val cloudSyncNotice: StateFlow<String?> = _cloudSyncNotice.asStateFlow()
    fun clearCloudSyncNotice() { _cloudSyncNotice.value = null }

    // Vocabulary & Assamese Translation Management (Teacher & Admin)
    suspend fun flushPendingVocabularySyncs(): com.example.data.remote.SupabaseBatchSyncResult {
        if (!supabaseService.isConfigured()) {
            val count = appPreferences.getPendingVocabularySyncs().size
            _pendingVocabularySyncCount.value = count
            return com.example.data.remote.SupabaseBatchSyncResult(totalCount = count, savedCount = 0)
        }
        return pendingVocabSyncMutex.withLock {
            val pending = appPreferences.getPendingVocabularySyncs()
            if (pending.isEmpty()) {
                _pendingVocabularySyncCount.value = 0
                return@withLock com.example.data.remote.SupabaseBatchSyncResult(0, 0)
            }
            _isSyncingVocabulary.value = true
            try {
                val result = supabaseService.saveVocabularyWordsBatch(pending)
                val succeededIds = pending.map { it.id }.filterNot { it in result.failedIds }.toSet()
                appPreferences.removePendingVocabularySyncIds(succeededIds)
                _pendingVocabularySyncCount.value = appPreferences.getPendingVocabularySyncs().size
                result
            } finally {
                _isSyncingVocabulary.value = false
            }
        }
    }

    fun syncVocabularyNow() {
        if (!supabaseService.isConfigured()) {
            _cloudSyncNotice.value = "Supabase database is not connected yet. Connect it in Admin Panel to sync words."
            return
        }
        val isStaff = hasStaffAuthority()
        if (!isStaff && _maintenanceMode.value.enabled) return
        viewModelScope.launch(Dispatchers.IO) {
            _isSyncingVocabulary.value = true
            try {
                val pushRes = flushPendingVocabularySyncs()
                val (pullVocab, vocabSig) = shouldPullCloudTable(
                    cacheKey = "vocabulary_words",
                    tablePathWithFilter = "vocabulary_words",
                    keyColumn = "id",
                    orderParam = "id.desc",
                    force = isStaff && pushRes.totalCount > 0,
                    maxCacheAgeMillis = if (isStaff) 60 * 60_000L else 24 * 60 * 60_000L
                )
                val remoteVocab = if (pullVocab) {
                    supabaseService.fetchVocabularyWords().also {
                        if (it.isNotEmpty() || vocabSig?.startsWith("0|") == true) {
                            markCloudTableSynced("vocabulary_words", vocabSig)
                        }
                    }
                } else emptyList()
                if (remoteVocab.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        repository.mergeRemoteVocabulary(remoteVocab)
                    }
                }
                withContext(Dispatchers.Main) {
                    _cloudSyncNotice.value = when {
                        pushRes.totalCount > 0 && pushRes.allSucceeded ->
                            "Synced ${pushRes.savedCount} Assamese words to Supabase & loaded ${remoteVocab.size} cloud entries!"
                        pushRes.totalCount > 0 && !pushRes.allSucceeded ->
                            "Synced ${pushRes.savedCount}/${pushRes.totalCount} words (${pushRes.errorSummary ?: "check Supabase table/RLS"})."
                        remoteVocab.isNotEmpty() ->
                            "Loaded ${remoteVocab.size} Assamese words from Supabase database!"
                        else ->
                            "Connected to Supabase. No additional cloud words found."
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _cloudSyncNotice.value = "Database sync failed: ${e.localizedMessage ?: "Network error"}"
                }
            } finally {
                _isSyncingVocabulary.value = false
            }
        }
    }

    fun addTeacherVocabularyWord(
        word: String,
        assameseMeaning: String,
        assameseTransliteration: String,
        phonetic: String = "",
        syllables: String = "",
        partOfSpeech: String = "noun",
        category: String = "General",
        coachingTip: String = "",
        exampleSentence: String = "",
        meaning: String = ""
    ) {
        val cleanWord = word.trim().replaceFirstChar { it.uppercase() }
        val candidateWord = VocabularyWord(
            id = "vocab_${System.currentTimeMillis()}",
            word = cleanWord,
            phonetic = phonetic.trim().ifBlank { "/${word.trim().lowercase()}/" },
            partOfSpeech = partOfSpeech.trim().ifBlank { "noun" },
            meaning = meaning.trim().ifBlank { "English vocabulary term with Assamese translation." },
            exampleSentence = exampleSentence.trim().ifBlank { "We use '$cleanWord' in daily spoken English." },
            category = category.trim().ifBlank { "General" },
            assameseMeaning = assameseMeaning.trim(),
            assameseTransliteration = assameseTransliteration.trim(),
            syllables = syllables.trim().ifBlank { cleanWord },
            coachingTip = coachingTip.trim().ifBlank { "Focus on clear pronunciation and natural spoken stress." },
            addedByTeacher = currentUser.value.name.ifBlank { "Faculty Instructor" }
        )
        val savedList = repository.addVocabularyWords(listOf(candidateWord))
        val savedWord = savedList.firstOrNull() ?: candidateWord
        appPreferences.enqueuePendingVocabularySyncs(listOf(savedWord))
        _pendingVocabularySyncCount.value = appPreferences.getPendingVocabularySyncs().size

        if (!supabaseService.isConfigured()) {
            _cloudSyncNotice.value = "Saved '${savedWord.word}' on this device. Connect Supabase in Admin Panel to save it to your database."
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val result = pendingVocabSyncMutex.withLock {
                _isSyncingVocabulary.value = true
                try {
                    val res = supabaseService.saveVocabularyWordsBatch(listOf(savedWord))
                    val succeededIds = listOf(savedWord.id).filterNot { it in res.failedIds }.toSet()
                    appPreferences.removePendingVocabularySyncIds(succeededIds)
                    _pendingVocabularySyncCount.value = appPreferences.getPendingVocabularySyncs().size
                    res
                } finally {
                    _isSyncingVocabulary.value = false
                }
            }
            withContext(Dispatchers.Main) {
                if (result.allSucceeded) {
                    _cloudSyncNotice.value = "Synced '${savedWord.word}' to Supabase database!"
                } else {
                    _cloudSyncNotice.value = "Saved '${savedWord.word}' locally; database sync failed (${result.errorSummary ?: "network error"}). Will retry automatically."
                }
            }
        }
    }

    fun deleteTeacherVocabularyWord(wordId: String) {
        repository.deleteVocabularyWord(wordId)
        appPreferences.removePendingVocabularySyncIds(setOf(wordId))
        _pendingVocabularySyncCount.value = appPreferences.getPendingVocabularySyncs().size
        persistDeletedTombstonesToCloud(listOf(DeletedEntityKeys.vocabulary(wordId)))
        if (supabaseService.isConfigured()) {
            viewModelScope.launch(Dispatchers.IO) {
                supabaseService.deleteVocabularyWord(wordId)
            }
        }
    }

    fun batchImportVocabularyWords(
        words: List<com.example.util.ParsedVocabRow>
    ): Int {
        val teacherName = currentUser.value.name.ifBlank { "Faculty Instructor" }
        val baseTimestamp = System.currentTimeMillis()
        val incomingWords = mutableListOf<VocabularyWord>()
        words.forEachIndexed { idx, row ->
            val cleanEng = row.englishWord.trim()
            if (cleanEng.isNotBlank()) {
                val formattedWord = cleanEng.replaceFirstChar { it.uppercase() }
                incomingWords.add(
                    VocabularyWord(
                        id = "vocab_${baseTimestamp}_$idx",
                        word = formattedWord,
                        phonetic = row.ipa.trim().ifBlank { "/${cleanEng.lowercase()}/" },
                        partOfSpeech = row.partOfSpeech.trim().ifBlank { "noun" },
                        meaning = "English vocabulary term with Assamese translation.",
                        exampleSentence = row.exampleSentence.trim().ifBlank { "We use '$formattedWord' in daily spoken English." },
                        category = row.category.trim().ifBlank { "General" },
                        assameseMeaning = row.assameseMeaning.trim().ifBlank { "অৰ্থ" },
                        assameseTransliteration = row.assameseTransliteration.trim(),
                        syllables = row.syllables.trim().ifBlank { formattedWord },
                        coachingTip = row.coachingTip.trim().ifBlank { "Practice clear articulation and natural stress." },
                        addedByTeacher = teacherName
                    )
                )
            }
        }
        if (incomingWords.isEmpty()) return 0

        val savedWords = repository.addVocabularyWords(incomingWords)
        val count = savedWords.size
        appPreferences.enqueuePendingVocabularySyncs(savedWords)
        _pendingVocabularySyncCount.value = appPreferences.getPendingVocabularySyncs().size

        if (!supabaseService.isConfigured()) {
            _cloudSyncNotice.value = "Saved $count Assamese words locally. Connect Supabase in Admin Panel to upload them to your database."
            return count
        }

        viewModelScope.launch(Dispatchers.IO) {
            val result = pendingVocabSyncMutex.withLock {
                _isSyncingVocabulary.value = true
                try {
                    val res = supabaseService.saveVocabularyWordsBatch(savedWords)
                    val succeededIds = savedWords.map { it.id }.filterNot { it in res.failedIds }.toSet()
                    appPreferences.removePendingVocabularySyncIds(succeededIds)
                    _pendingVocabularySyncCount.value = appPreferences.getPendingVocabularySyncs().size
                    res
                } finally {
                    _isSyncingVocabulary.value = false
                }
            }
            withContext(Dispatchers.Main) {
                _cloudSyncNotice.value = if (result.allSucceeded) {
                    "Synced ${result.savedCount} / $count Assamese words to Supabase database!"
                } else {
                    "Saved $count words locally; ${result.failedIds.size}/$count failed DB sync (${result.errorSummary ?: "network error"}). Tap Sync DB to retry."
                }
            }
        }
        return count
    }

    fun toggleWordFavorite(wordId: String) {
        repository.toggleWordFavorite(wordId)
    }

    override fun onCleared() {
        super.onCleared()
        ttsManager.shutdown()
        speechManager.destroy()
    }
}
