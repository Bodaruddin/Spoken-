package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.*
import com.example.util.AdventureMissionHelper
import com.example.util.SecurityUtils
import org.json.JSONArray
import org.json.JSONObject

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val examSubmissionsPrefs: SharedPreferences =
        context.getSharedPreferences(EXAM_SUBMISSIONS_PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "speakly_local_db"
        private const val EXAM_SUBMISSIONS_PREFS_NAME = "speakly_exam_submissions_db"

        // Session Keys
        private const val KEY_IS_LOGGED_IN = "key_is_logged_in"
        private const val KEY_SESSION_USER = "key_session_user"
        private const val KEY_SESSION_ROLE = "key_session_role"
        private const val KEY_IS_ADMIN_SESSION = "key_is_admin_session"

        // Account Collections Keys
        private const val KEY_STUDENTS_LIST = "key_students_list"
        private const val KEY_TEACHERS_LIST = "key_teachers_list"
        private const val KEY_ACADEMIC_CLASSES = "key_academic_classes"

        // Staff Credentials Keys (salted PBKDF2 hashes + legacy migration keys)
        private const val KEY_ADMIN_PASSWORD = "key_admin_password"
        private const val KEY_ADMIN_PIN = "key_admin_pin"
        private const val KEY_TEACHER_PASSWORD = "key_teacher_password"
        private const val KEY_TEACHER_PIN = "key_teacher_pin"
        private const val KEY_ADMIN_PASSWORD_HASH = "key_admin_password_hash"
        private const val KEY_ADMIN_PIN_HASH = "key_admin_pin_hash"
        private const val KEY_ADMIN_NAME = "key_admin_name"
        private const val KEY_ADMIN_EMAIL = "key_admin_email"
        private const val KEY_ADMIN_CREDENTIALS_UPDATED_AT = "key_admin_credentials_updated_at"
        private const val KEY_PENDING_ADMIN_CREDENTIALS_SYNC = "key_pending_admin_credentials_sync"
        private const val KEY_TEACHER_PASSWORD_HASH = "key_teacher_password_hash"
        private const val KEY_TEACHER_PIN_HASH = "key_teacher_pin_hash"

        // Per-user profile prefix
        private const val PREFIX_STUDENT_PROFILE = "key_student_profile_"

        // Missing Letters Categories
        private const val KEY_MISSING_LETTERS_CATEGORIES = "key_missing_letters_categories"

        // Teacher Uploaded & Created Content Keys
        private const val KEY_EXAMS_LIST = "key_exams_list"
        private const val KEY_PURGED_LOCAL_EXAMS_V1 = "key_purged_local_exams_v1"
        private const val KEY_EXAM_SUBMISSIONS = "key_exam_submissions"
        private const val KEY_ASSIGNMENTS_LIST = "key_assignments_list"
        private const val KEY_WORD_MATCH_LIST = "key_word_match_list"
        private const val KEY_VOCABULARY_MODE_CONFIGS = "key_vocabulary_mode_configs"
        private const val KEY_VOCABULARY_CHALLENGE_PROGRESS = "key_vocabulary_challenge_progress"
        private const val KEY_MISSING_LETTERS_LIST = "key_missing_letters_list"
        private const val KEY_SENTENCE_BUILDER_LIST = "key_sentence_builder_list"
        private const val KEY_SENTENCE_BUILDER_PACKS = "key_sentence_builder_packs"
        private const val KEY_LISTEN_CHOOSE_LIST = "key_listen_choose_list"
        private const val KEY_PRONUNCIATION_BATTLE_LIST = "key_pronunciation_battle_list"
        private const val KEY_FAST_VOCABULARY_LIST = "key_fast_vocabulary_list"
        private const val KEY_FAST_VOCABULARY_PACKS = "key_fast_vocabulary_packs"
        private const val KEY_FAST_VOCABULARY_PROGRESS = "key_fast_vocabulary_progress"
        private const val KEY_GRAMMAR_CHALLENGE_LIST = "key_grammar_challenge_list"
        private const val KEY_GRAMMAR_CHALLENGE_PACKS = "key_grammar_challenge_packs"
        private const val KEY_PICTURE_VOCAB_LIST = "key_picture_vocab_list"
        private const val KEY_VOCABULARY_WORDS_LIST = "key_vocabulary_words_list"
        private const val KEY_PRONUNCIATION_DRILLS_LIST = "key_pronunciation_drills_list"
        private const val KEY_SPEAKING_PROMPTS_LIST = "key_speaking_prompts_list"
        private const val KEY_SPEAKING_WEEKS_LIST = "key_speaking_weeks_list"
        private const val KEY_ADVENTURE_PROGRESS = "key_adventure_progress"
        private const val KEY_ADVENTURE_WORLDS = "key_adventure_worlds"
        private const val KEY_ADVENTURE_MISSION_TYPES = "key_adventure_mission_types"

        // Gemini AI Integration Keys
        private const val KEY_GEMINI_API_KEY = "key_gemini_api_key"
        private const val KEY_AI_VOICE_REPLY_ENABLED = "key_ai_voice_reply_enabled"
        private const val KEY_AI_MODEL_NAME = "key_ai_model_name"
        private const val KEY_AI_PROVIDER_TYPE = "key_ai_provider_type"
        private const val KEY_AI_CUSTOM_ENDPOINT = "key_ai_custom_endpoint"
        private const val KEY_AI_CUSTOM_MODEL = "key_ai_custom_model"
        private const val KEY_NOVA_MILESTONE_TARGET = "key_nova_milestone_target"
        private const val KEY_SUPABASE_URL = "key_supabase_url"
        private const val KEY_SUPABASE_ANON_KEY = "key_supabase_anon_key"
        private const val KEY_SUPPRESSED_DEFAULT_SUBMISSIONS = "key_suppressed_default_submissions"
        private const val KEY_PENDING_RESET_STUDENTS = "key_pending_reset_students"
        private const val KEY_NOVA_VOICE_PERSONA = "key_nova_voice_persona"
        private const val KEY_STUDENT_VOICE_PERSONA_PREFIX = "key_student_voice_persona_"
        private const val KEY_STUDENT_AVATAR_PREFIX = "key_student_avatar_"
        private const val KEY_STUDENT_UNLOCKED_AVATARS_PREFIX = "key_student_unlocked_avatars_"
        private const val KEY_CLOUD_HUMAN_VOICE = "key_cloud_human_voice"
        private const val KEY_NOVA_VOICE_SPEED = "key_nova_voice_speed"
        private const val KEY_PENDING_GAME_CHALLENGE_SYNCS = "key_pending_game_challenge_syncs"
        private const val KEY_PENDING_VOCAB_SYNCS = "key_pending_vocab_syncs"
        private const val KEY_DELETED_ENTITY_TOMBSTONES = "key_deleted_entity_tombstones"
        private const val KEY_PENDING_DELETED_TOMBSTONES = "key_pending_deleted_tombstones"
        private const val KEY_PENDING_STUDENT_SYNCS = "key_pending_student_syncs"
        private const val KEY_PENDING_TEACHER_SYNCS = "key_pending_teacher_syncs"
        private const val KEY_PENDING_ASSIGNMENT_SYNCS = "key_pending_assignment_syncs"
        private const val KEY_PENDING_EXAM_SYNCS = "key_pending_exam_syncs"
        private const val KEY_PENDING_EXAM_SUBMISSION_SYNCS = "key_pending_exam_submission_syncs"
        private const val KEY_PENDING_SPEAKING_PROMPT_SYNCS = "key_pending_speaking_prompt_syncs"
        private const val KEY_PENDING_DRILL_SYNCS = "key_pending_drill_syncs"
        private const val KEY_PENDING_CLASS_SYNCS = "key_pending_class_syncs"
        private const val KEY_STUDENT_LOGIN_MILLIS_PREFIX = "key_student_login_millis_"
        private const val KEY_PENDING_CLASS_RECAP_PREFIX = "key_pending_class_recap_"
        private const val KEY_LAST_CLASS_RECAP_PREFIX = "key_last_class_recap_"
        private const val KEY_MAINTENANCE_MODE_CONFIG = "key_maintenance_mode_config"
        private const val KEY_GAME_ROUND_DECK_PREFIX = "key_game_round_deck_"
    }

    data class PendingStudentSync(
        val id: String,
        val name: String,
        val email: String,
        val batch: String,
        val securityPin: String,
        val isActive: Boolean = true,
        val xpPoints: Int = 100,
        val coins: Int = 50,
        val isUpdate: Boolean = false,
        val resetProgress: Boolean = false
    )

    data class PendingTeacherSync(
        val id: String,
        val name: String,
        val email: String,
        val department: String,
        val securityPin: String,
        val isActive: Boolean = true
    )


    fun saveMissingLettersCategories(categories: List<String>) {
        val jsonArray = JSONArray()
        categories.forEach { jsonArray.put(it) }
        prefs.edit().putString(KEY_MISSING_LETTERS_CATEGORIES, jsonArray.toString()).apply()
    }

    fun getMissingLettersCategories(): List<String>? {
        val raw = prefs.getString(KEY_MISSING_LETTERS_CATEGORIES, null) ?: return null
        return try {
            val jsonArray = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until jsonArray.length()) {
                list.add(jsonArray.getString(i))
            }
            if (list.isNotEmpty()) list else null
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // SESSION PERSISTENCE (Admin, Teacher, Student)
    // =========================================================================

    fun saveSession(user: User) {
        val sanitizedUser = user.copy(securityPin = "")
        val userJson = userToJson(sanitizedUser).toString()
        val prevLoggedIn = prefs.getBoolean(KEY_IS_LOGGED_IN, false)
        val prevUser = getSavedUser()
        val editor = prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putString(KEY_SESSION_USER, userJson)
            .putString(KEY_SESSION_ROLE, sanitizedUser.role.name)
        if (sanitizedUser.role == Role.ADMIN) {
            editor.putBoolean(KEY_IS_ADMIN_SESSION, true)
        } else if (sanitizedUser.role == Role.STUDENT) {
            val isFreshLogin = !prevLoggedIn ||
                prevUser == null ||
                prevUser.role != Role.STUDENT ||
                prevUser.id != sanitizedUser.id
            val tsKey = "$KEY_STUDENT_LOGIN_MILLIS_PREFIX${sanitizedUser.id.trim()}"
            if (isFreshLogin || prefs.getLong(tsKey, 0L) == 0L) {
                editor.putLong(tsKey, System.currentTimeMillis())
            }
        }
        editor.commit()
    }

    fun setAdminSession(isAdmin: Boolean) {
        prefs.edit().putBoolean(KEY_IS_ADMIN_SESSION, isAdmin).apply()
    }

    fun isAdminSession(): Boolean {
        return prefs.getBoolean(KEY_IS_ADMIN_SESSION, false)
    }

    fun clearSession() {
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, false)
            .remove(KEY_SESSION_USER)
            .remove(KEY_SESSION_ROLE)
            .remove(KEY_IS_ADMIN_SESSION)
            .apply()
    }

    fun isLoggedIn(): Boolean {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false)
    }

    fun getSavedUser(): User? {
        val userJson = prefs.getString(KEY_SESSION_USER, null) ?: return null
        return try {
            jsonToUser(JSONObject(userJson))
        } catch (_: Exception) {
            null
        }
    }

    fun getSavedRole(): Role? {
        val roleStr = prefs.getString(KEY_SESSION_ROLE, null) ?: return null
        return try {
            Role.valueOf(roleStr)
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // STUDENT ACCOUNTS PERSISTENCE
    // =========================================================================

    fun saveStudents(students: List<StudentManagementInfo>) {
        try {
            val jsonArray = JSONArray()
            for (student in students) {
                jsonArray.put(studentToJson(student))
            }
            prefs.edit().putString(KEY_STUDENTS_LIST, jsonArray.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun getStudents(): List<StudentManagementInfo>? {
        val raw = prefs.getString(KEY_STUDENTS_LIST, null) ?: return null
        return try {
            val jsonArray = JSONArray(raw)
            val list = mutableListOf<StudentManagementInfo>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(jsonToStudent(obj))
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveStudentProfile(profile: StudentProfile) {
        try {
            val json = profileToJson(profile).toString()
            prefs.edit().putString(PREFIX_STUDENT_PROFILE + profile.userId, json).apply()
        } catch (_: Exception) {
        }
    }

    fun getStudentProfile(userId: String): StudentProfile? {
        val raw = prefs.getString(PREFIX_STUDENT_PROFILE + userId, null) ?: return null
        return try {
            jsonToProfile(JSONObject(raw))
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // TEACHER ACCOUNTS PERSISTENCE
    // =========================================================================

    fun saveTeachers(teachers: List<User>) {
        try {
            val jsonArray = JSONArray()
            for (teacher in teachers) {
                jsonArray.put(userToJson(teacher))
            }
            prefs.edit().putString(KEY_TEACHERS_LIST, jsonArray.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun getTeachers(): List<User>? {
        val raw = prefs.getString(KEY_TEACHERS_LIST, null) ?: return null
        return try {
            val jsonArray = JSONArray(raw)
            val list = mutableListOf<User>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(jsonToUser(obj))
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // ACADEMIC CLASSES PERSISTENCE
    // =========================================================================

    fun saveClasses(classes: List<String>) {
        try {
            val sorted = AcademicClasses.sortClasses(classes)
            val jsonArray = JSONArray()
            for (cls in sorted) {
                jsonArray.put(cls)
            }
            prefs.edit().putString(KEY_ACADEMIC_CLASSES, jsonArray.toString()).commit()
        } catch (_: Exception) {
        }
    }

    fun getClasses(): List<String>? {
        val raw = prefs.getString(KEY_ACADEMIC_CLASSES, null) ?: return null
        return try {
            val jsonArray = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until jsonArray.length()) {
                list.add(jsonArray.getString(i))
            }
            val sorted = AcademicClasses.sortClasses(list)
            if (sorted.isNotEmpty()) sorted else null
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // STAFF CREDENTIALS PERSISTENCE (Salted PBKDF2-HMAC-SHA256)
    // =========================================================================

    private fun migrateLegacyStaffCredentialsIfNeeded() {
        val legacyAdminPw = prefs.getString(KEY_ADMIN_PASSWORD, null)
        val legacyAdminPin = prefs.getString(KEY_ADMIN_PIN, null)
        val legacyTeacherPw = prefs.getString(KEY_TEACHER_PASSWORD, null)
        val legacyTeacherPin = prefs.getString(KEY_TEACHER_PIN, null)
        if (legacyAdminPw == null && legacyAdminPin == null && legacyTeacherPw == null && legacyTeacherPin == null) {
            return
        }
        val editor = prefs.edit()
        if (!legacyAdminPw.isNullOrBlank() && prefs.getString(KEY_ADMIN_PASSWORD_HASH, null).isNullOrBlank()) {
            editor.putString(KEY_ADMIN_PASSWORD_HASH, SecurityUtils.hashSecret(legacyAdminPw.trim()))
        }
        if (!legacyAdminPin.isNullOrBlank() && prefs.getString(KEY_ADMIN_PIN_HASH, null).isNullOrBlank()) {
            editor.putString(KEY_ADMIN_PIN_HASH, SecurityUtils.hashSecret(legacyAdminPin.trim()))
        }
        if (!legacyTeacherPw.isNullOrBlank() && prefs.getString(KEY_TEACHER_PASSWORD_HASH, null).isNullOrBlank()) {
            editor.putString(KEY_TEACHER_PASSWORD_HASH, SecurityUtils.hashSecret(legacyTeacherPw.trim()))
        }
        if (!legacyTeacherPin.isNullOrBlank() && prefs.getString(KEY_TEACHER_PIN_HASH, null).isNullOrBlank()) {
            editor.putString(KEY_TEACHER_PIN_HASH, SecurityUtils.hashSecret(legacyTeacherPin.trim()))
        }
        editor.remove(KEY_ADMIN_PASSWORD)
            .remove(KEY_ADMIN_PIN)
            .remove(KEY_TEACHER_PASSWORD)
            .remove(KEY_TEACHER_PIN)
            .apply()
    }

    fun saveAdminCredentials(password: String, pin: String) {
        migrateLegacyStaffCredentialsIfNeeded()
        val editor = prefs.edit()
            .remove(KEY_ADMIN_PASSWORD)
            .remove(KEY_ADMIN_PIN)
        if (password.isNotBlank()) {
            editor.putString(KEY_ADMIN_PASSWORD_HASH, SecurityUtils.hashSecret(password.trim()))
        }
        if (pin.isNotBlank()) {
            editor.putString(KEY_ADMIN_PIN_HASH, SecurityUtils.hashSecret(pin.trim()))
        }
        editor.putLong(KEY_ADMIN_CREDENTIALS_UPDATED_AT, System.currentTimeMillis())
        editor.apply()
    }

    fun saveAdminCredentialsHashed(
        name: String? = null,
        email: String? = null,
        passwordHash: String? = null,
        pinHash: String? = null,
        updatedAtMillis: Long = System.currentTimeMillis(),
        markPendingSync: Boolean = false
    ) {
        migrateLegacyStaffCredentialsIfNeeded()
        val editor = prefs.edit()
            .remove(KEY_ADMIN_PASSWORD)
            .remove(KEY_ADMIN_PIN)
        if (!name.isNullOrBlank()) {
            editor.putString(KEY_ADMIN_NAME, name.trim())
        }
        if (!email.isNullOrBlank()) {
            editor.putString(KEY_ADMIN_EMAIL, email.trim())
        }
        if (!passwordHash.isNullOrBlank() && SecurityUtils.isHashedSecret(passwordHash)) {
            editor.putString(KEY_ADMIN_PASSWORD_HASH, passwordHash.trim())
        }
        if (!pinHash.isNullOrBlank() && SecurityUtils.isHashedSecret(pinHash)) {
            editor.putString(KEY_ADMIN_PIN_HASH, pinHash.trim())
        }
        editor.putLong(KEY_ADMIN_CREDENTIALS_UPDATED_AT, updatedAtMillis)
        editor.putBoolean(KEY_PENDING_ADMIN_CREDENTIALS_SYNC, markPendingSync)
        editor.apply()
    }

    fun getAdminName(): String? = prefs.getString(KEY_ADMIN_NAME, null)?.trim()?.takeIf { it.isNotBlank() }

    fun getAdminEmail(): String? = prefs.getString(KEY_ADMIN_EMAIL, null)?.trim()?.takeIf { it.isNotBlank() }

    fun getAdminPasswordHash(): String? {
        migrateLegacyStaffCredentialsIfNeeded()
        return prefs.getString(KEY_ADMIN_PASSWORD_HASH, null)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun getAdminPinHash(): String? {
        migrateLegacyStaffCredentialsIfNeeded()
        return prefs.getString(KEY_ADMIN_PIN_HASH, null)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun getAdminCredentialsUpdatedAt(): Long = prefs.getLong(KEY_ADMIN_CREDENTIALS_UPDATED_AT, 0L)

    fun isPendingAdminCredentialsSync(): Boolean = prefs.getBoolean(KEY_PENDING_ADMIN_CREDENTIALS_SYNC, false)

    fun setPendingAdminCredentialsSync(pending: Boolean) {
        prefs.edit().putBoolean(KEY_PENDING_ADMIN_CREDENTIALS_SYNC, pending).apply()
    }

    fun hasCustomAdminCredentials(): Boolean {
        migrateLegacyStaffCredentialsIfNeeded()
        return !prefs.getString(KEY_ADMIN_PASSWORD_HASH, null).isNullOrBlank() ||
            !prefs.getString(KEY_ADMIN_PIN_HASH, null).isNullOrBlank()
    }

    fun verifyAdminPassword(candidate: String): Boolean {
        migrateLegacyStaffCredentialsIfNeeded()
        val storedHash = prefs.getString(KEY_ADMIN_PASSWORD_HASH, null) ?: return false
        return SecurityUtils.verifySecret(candidate, storedHash)
    }

    fun verifyAdminPin(candidate: String): Boolean {
        migrateLegacyStaffCredentialsIfNeeded()
        val storedHash = prefs.getString(KEY_ADMIN_PIN_HASH, null) ?: return false
        return SecurityUtils.verifySecret(candidate, storedHash)
    }

    fun getAdminPassword(): String? = null

    fun getAdminPin(): String? = null

    fun saveTeacherCredentials(password: String, pin: String) {
        migrateLegacyStaffCredentialsIfNeeded()
        val editor = prefs.edit()
            .remove(KEY_TEACHER_PASSWORD)
            .remove(KEY_TEACHER_PIN)
        if (password.isNotBlank()) {
            editor.putString(KEY_TEACHER_PASSWORD_HASH, SecurityUtils.hashSecret(password.trim()))
        }
        if (pin.isNotBlank()) {
            editor.putString(KEY_TEACHER_PIN_HASH, SecurityUtils.hashSecret(pin.trim()))
        }
        editor.apply()
    }

    fun getTeacherPassword(): String? = null

    fun getTeacherPin(): String? = null

    // =========================================================================
    // TEACHER UPLOADED EXAMS PERSISTENCE
    // =========================================================================

    fun saveExams(exams: List<Exam>) {
        try {
            val array = JSONArray()
            for (exam in exams) {
                array.put(examToJson(exam))
            }
            val ok = prefs.edit().putString(KEY_EXAMS_LIST, array.toString()).commit()
            if (!ok) android.util.Log.e("AppPreferences", "saveExams commit returned false (count=${exams.size})")
        } catch (e: Exception) {
            android.util.Log.e("AppPreferences", "saveExams failed", e)
        }
    }

    fun getExams(): List<Exam>? {
        val raw = prefs.getString(KEY_EXAMS_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<Exam>()
            for (i in 0 until array.length()) {
                try {
                    list.add(jsonToExam(array.getJSONObject(i)))
                } catch (e: Exception) {
                    android.util.Log.e("AppPreferences", "Skipping corrupt exam entry at index $i", e)
                }
            }
            list
        } catch (e: Exception) {
            android.util.Log.e("AppPreferences", "getExams failed", e)
            null
        }
    }

    fun clearExams() {
        prefs.edit().remove(KEY_EXAMS_LIST).commit()
        clearCloudTableSignature("exams")
    }

    fun hasPurgedLegacyLocalExams(): Boolean =
        prefs.getBoolean(KEY_PURGED_LOCAL_EXAMS_V1, false)

    fun markLegacyLocalExamsPurged() {
        prefs.edit().putBoolean(KEY_PURGED_LOCAL_EXAMS_V1, true).commit()
    }

    fun saveExamSubmissions(submissions: List<ExamSubmission>) {
        try {
            val array = JSONArray()
            for (sub in submissions) {
                array.put(submissionToJson(sub))
            }
            val payload = array.toString()
            val isolatedOk = examSubmissionsPrefs.edit().putString(KEY_EXAM_SUBMISSIONS, payload).commit()
            if (!isolatedOk) {
                android.util.Log.e("AppPreferences", "saveExamSubmissions isolated commit returned false (count=${submissions.size})")
            }
            val legacyOk = prefs.edit().putString(KEY_EXAM_SUBMISSIONS, payload).commit()
            if (!legacyOk) {
                android.util.Log.e("AppPreferences", "saveExamSubmissions legacy commit returned false (count=${submissions.size})")
            }
        } catch (e: Exception) {
            android.util.Log.e("AppPreferences", "saveExamSubmissions failed", e)
        }
    }

    fun getExamSubmissions(): List<ExamSubmission>? {
        fun parseRaw(raw: String): List<ExamSubmission>? {
            return try {
                val array = JSONArray(raw)
                val list = mutableListOf<ExamSubmission>()
                for (i in 0 until array.length()) {
                    try {
                        val parsed = jsonToSubmission(array.getJSONObject(i))
                        if (parsed.id.isNotBlank() && parsed.examId.isNotBlank()) {
                            list.add(parsed)
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("AppPreferences", "Skipping corrupt exam submission entry at index $i", e)
                    }
                }
                list
            } catch (e: Exception) {
                android.util.Log.e("AppPreferences", "getExamSubmissions parse failed", e)
                null
            }
        }

        val isolatedRaw = if (examSubmissionsPrefs.contains(KEY_EXAM_SUBMISSIONS)) {
            examSubmissionsPrefs.getString(KEY_EXAM_SUBMISSIONS, null)
        } else {
            null
        }
        if (isolatedRaw != null) {
            val parsedIsolated = parseRaw(isolatedRaw)
            if (parsedIsolated != null) return parsedIsolated
        }

        val legacyRaw = prefs.getString(KEY_EXAM_SUBMISSIONS, null) ?: return null
        return parseRaw(legacyRaw)
    }

    // =========================================================================
    // ASSIGNMENTS PERSISTENCE
    // =========================================================================

    fun saveAssignments(assignments: List<Assignment>) {
        try {
            val array = JSONArray()
            for (asg in assignments) {
                val obj = JSONObject()
                obj.put("id", asg.id)
                obj.put("title", asg.title)
                obj.put("teacherName", asg.teacherName)
                obj.put("batch", asg.batch)
                obj.put("dueDate", asg.dueDate)
                obj.put("instructions", asg.instructions)
                obj.put("topicType", asg.topicType)
                obj.put("maxPoints", asg.maxPoints)
                obj.put("submissionsCount", asg.submissionsCount)
                obj.put("totalAssigned", asg.totalAssigned)
                array.put(obj)
            }
            prefs.edit().putString(KEY_ASSIGNMENTS_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getAssignments(): List<Assignment>? {
        val raw = prefs.getString(KEY_ASSIGNMENTS_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<Assignment>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    Assignment(
                        id = obj.optString("id", "asg_${System.currentTimeMillis()}"),
                        title = obj.optString("title", ""),
                        teacherName = obj.optString("teacherName", "Faculty"),
                        batch = obj.optString("batch", AcademicClasses.DEFAULT_CLASS),
                        dueDate = obj.optString("dueDate", "In 3 Days"),
                        instructions = obj.optString("instructions", ""),
                        topicType = obj.optString("topicType", "Speaking"),
                        maxPoints = obj.optInt("maxPoints", 100),
                        submissionsCount = obj.optInt("submissionsCount", 0),
                        totalAssigned = obj.optInt("totalAssigned", 25)
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // GAME CHALLENGES PERSISTENCE
    // =========================================================================

    fun saveMissingLettersChallenges(challenges: List<MissingLettersChallenge>) {
        try {
            val array = JSONArray()
            for (c in challenges) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("fullWord", c.fullWord)
                obj.put("hint", c.hint)
                val idxArr = JSONArray()
                c.missingIndices.forEach { idxArr.put(it) }
                obj.put("missingIndices", idxArr)
                obj.put("category", c.category)
                obj.put("createdBy", c.createdBy)
                obj.put("xpReward", c.xpReward)
                obj.put("coinReward", c.coinReward)
                array.put(obj)
            }
            prefs.edit().putString(KEY_MISSING_LETTERS_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getMissingLettersChallenges(): List<MissingLettersChallenge>? {
        val raw = prefs.getString(KEY_MISSING_LETTERS_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<MissingLettersChallenge>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val idxArr = obj.optJSONArray("missingIndices")
                val indices = mutableListOf<Int>()
                if (idxArr != null) {
                    for (j in 0 until idxArr.length()) indices.add(idxArr.getInt(j))
                }
                list.add(
                    MissingLettersChallenge(
                        id = obj.optString("id", ""),
                        fullWord = obj.optString("fullWord", ""),
                        hint = obj.optString("hint", ""),
                        missingIndices = indices,
                        category = obj.optString("category", "General"),
                        createdBy = obj.optString("createdBy", "System"),
                        xpReward = obj.optInt("xpReward", 40).coerceIn(0, 50000),
                        coinReward = obj.optInt("coinReward", 15).coerceIn(0, 50000)
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveWordMatchChallenges(challenges: List<WordMatchChallenge>) {
        try {
            val array = JSONArray()
            for (c in challenges) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("word", c.word)
                obj.put("definition", c.definition)
                obj.put("category", c.category)
                obj.put("createdBy", c.createdBy)
                obj.put("activityType", c.activityType)
                obj.put("pictureEmoji", c.pictureEmoji)
                obj.put("synonym", c.synonym)
                obj.put("antonym", c.antonym)
                val distArr = JSONArray()
                c.distractors.forEach { distArr.put(it) }
                obj.put("distractors", distArr)
                obj.put("scrambleHint", c.scrambleHint)
                array.put(obj)
            }
            prefs.edit().putString(KEY_WORD_MATCH_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getWordMatchChallenges(): List<WordMatchChallenge>? {
        val raw = prefs.getString(KEY_WORD_MATCH_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<WordMatchChallenge>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val distList = mutableListOf<String>()
                val distArr = obj.optJSONArray("distractors")
                if (distArr != null) {
                    for (j in 0 until distArr.length()) {
                        val d = distArr.optString(j, "").trim()
                        if (d.isNotEmpty()) distList.add(d)
                    }
                }
                list.add(
                    WordMatchChallenge(
                        id = obj.optString("id", ""),
                        word = obj.optString("word", ""),
                        definition = obj.optString("definition", ""),
                        category = obj.optString("category", "General"),
                        createdBy = obj.optString("createdBy", "System"),
                        activityType = obj.optString("activityType", VocabularyActivityType.MEANING_MATCHING.name)
                            .ifBlank { VocabularyActivityType.MEANING_MATCHING.name },
                        pictureEmoji = obj.optString("pictureEmoji", "✨").ifBlank { "✨" },
                        synonym = obj.optString("synonym", ""),
                        antonym = obj.optString("antonym", ""),
                        distractors = distList,
                        scrambleHint = obj.optString("scrambleHint", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveVocabularyModeConfigs(configs: List<VocabularyModeConfig>) {
        try {
            val array = JSONArray()
            for (cfg in configs) {
                val obj = JSONObject()
                obj.put("activityType", cfg.activityType.name)
                obj.put("title", cfg.title)
                obj.put("subtitle", cfg.subtitle)
                obj.put("xpReward", cfg.xpReward)
                obj.put("questionsPerRound", cfg.questionsPerRound)
                obj.put("isEnabled", cfg.isEnabled)
                array.put(obj)
            }
            prefs.edit().putString(KEY_VOCABULARY_MODE_CONFIGS, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getVocabularyModeConfigs(): List<VocabularyModeConfig>? {
        val raw = prefs.getString(KEY_VOCABULARY_MODE_CONFIGS, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<VocabularyModeConfig>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val type = VocabularyActivityType.fromName(obj.optString("activityType", ""))
                list.add(
                    VocabularyModeConfig(
                        activityType = type,
                        title = obj.optString("title", type.title).ifBlank { type.title },
                        subtitle = obj.optString("subtitle", type.subtitle).ifBlank { type.subtitle },
                        xpReward = obj.optInt("xpReward", 50).coerceIn(10, 500),
                        questionsPerRound = obj.optInt("questionsPerRound", 10).coerceIn(1, 30),
                        isEnabled = obj.optBoolean("isEnabled", true)
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveVocabularyChallengeProgress(progress: VocabularyChallengeProgress) {
        try {
            val obj = JSONObject()
            val modesArr = JSONArray()
            progress.completedModes.forEach { modesArr.put(it) }
            obj.put("completedModes", modesArr)
            obj.put("totalRoundsPlayed", progress.totalRoundsPlayed)
            obj.put("totalXpEarned", progress.totalXpEarned)
            obj.put("bestAccuracyPercent", progress.bestAccuracyPercent)
            prefs.edit().putString(KEY_VOCABULARY_CHALLENGE_PROGRESS, obj.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getVocabularyChallengeProgress(): VocabularyChallengeProgress? {
        val raw = prefs.getString(KEY_VOCABULARY_CHALLENGE_PROGRESS, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val modesArr = obj.optJSONArray("completedModes")
            val modes = mutableSetOf<String>()
            if (modesArr != null) {
                for (i in 0 until modesArr.length()) {
                    val m = modesArr.optString(i, "").trim()
                    if (m.isNotEmpty()) modes.add(m)
                }
            }
            VocabularyChallengeProgress(
                completedModes = modes,
                totalRoundsPlayed = obj.optInt("totalRoundsPlayed", 0),
                totalXpEarned = obj.optInt("totalXpEarned", 0),
                bestAccuracyPercent = obj.optInt("bestAccuracyPercent", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveSentenceBuilderPacks(packs: List<SentenceBuilderPack>) {
        try {
            val array = JSONArray()
            for (p in packs) {
                val obj = JSONObject()
                obj.put("id", p.id)
                obj.put("title", p.title)
                obj.put("description", p.description)
                obj.put("difficulty", p.difficulty)
                obj.put("xpReward", p.xpReward)
                obj.put("createdBy", p.createdBy)
                array.put(obj)
            }
            prefs.edit().putString(KEY_SENTENCE_BUILDER_PACKS, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getSentenceBuilderPacks(): List<SentenceBuilderPack>? {
        val raw = prefs.getString(KEY_SENTENCE_BUILDER_PACKS, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<SentenceBuilderPack>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    SentenceBuilderPack(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", "Challenge"),
                        description = obj.optString("description", "Build grammatically correct sentences."),
                        difficulty = obj.optString("difficulty", "Easy"),
                        xpReward = obj.optInt("xpReward", 40),
                        createdBy = obj.optString("createdBy", "System")
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveSentenceBuilderChallenges(challenges: List<SentenceBuilderChallenge>) {
        try {
            val array = JSONArray()
            for (c in challenges) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("targetSentence", c.targetSentence)
                obj.put("hint", c.hint)
                obj.put("assameseTranslation", c.assameseTranslation)
                obj.put("createdBy", c.createdBy)
                obj.put("packId", c.packId)
                array.put(obj)
            }
            prefs.edit().putString(KEY_SENTENCE_BUILDER_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getSentenceBuilderChallenges(): List<SentenceBuilderChallenge>? {
        val raw = prefs.getString(KEY_SENTENCE_BUILDER_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<SentenceBuilderChallenge>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val storedPackId = obj.optString("packId", "").ifBlank { "sb_pack_easy" }
                list.add(
                    SentenceBuilderChallenge(
                        id = obj.optString("id", ""),
                        targetSentence = obj.optString("targetSentence", ""),
                        hint = obj.optString("hint", "Form a grammatically correct sentence"),
                        assameseTranslation = obj.optString("assameseTranslation", ""),
                        createdBy = obj.optString("createdBy", "System"),
                        packId = storedPackId
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveListenChooseChallenges(challenges: List<ListenChooseChallenge>) {
        try {
            val array = JSONArray()
            for (c in challenges) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("audioScript", c.audioScript)
                obj.put("question", c.question)
                val optArr = JSONArray()
                c.options.forEach { optArr.put(it) }
                obj.put("options", optArr)
                obj.put("correctIndex", c.correctIndex)
                obj.put("createdBy", c.createdBy)
                obj.put("xpReward", c.xpReward)
                obj.put("coinReward", c.coinReward)
                array.put(obj)
            }
            prefs.edit().putString(KEY_LISTEN_CHOOSE_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getListenChooseChallenges(): List<ListenChooseChallenge>? {
        val raw = prefs.getString(KEY_LISTEN_CHOOSE_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<ListenChooseChallenge>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val optArr = obj.optJSONArray("options")
                val options = mutableListOf<String>()
                if (optArr != null) {
                    for (j in 0 until optArr.length()) options.add(optArr.getString(j))
                }
                list.add(
                    ListenChooseChallenge(
                        id = obj.optString("id", ""),
                        audioScript = obj.optString("audioScript", ""),
                        question = obj.optString("question", ""),
                        options = options,
                        correctIndex = obj.optInt("correctIndex", 0),
                        createdBy = obj.optString("createdBy", "System"),
                        xpReward = obj.optInt("xpReward", 40).coerceIn(0, 50000),
                        coinReward = obj.optInt("coinReward", 15).coerceIn(0, 50000)
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun savePronunciationBattleChallenges(challenges: List<PronunciationBattleChallenge>) {
        try {
            val array = JSONArray()
            for (c in challenges) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("challengeSentence", c.challengeSentence)
                obj.put("targetPhonemeFocus", c.targetPhonemeFocus)
                obj.put("difficulty", c.difficulty)
                obj.put("passingScore", c.passingScore)
                obj.put("createdBy", c.createdBy)
                obj.put("xpReward", c.xpReward)
                obj.put("coinReward", c.coinReward)
                array.put(obj)
            }
            prefs.edit().putString(KEY_PRONUNCIATION_BATTLE_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getPronunciationBattleChallenges(): List<PronunciationBattleChallenge>? {
        val raw = prefs.getString(KEY_PRONUNCIATION_BATTLE_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<PronunciationBattleChallenge>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    PronunciationBattleChallenge(
                        id = obj.optString("id", ""),
                        challengeSentence = obj.optString("challengeSentence", ""),
                        targetPhonemeFocus = obj.optString("targetPhonemeFocus", ""),
                        difficulty = obj.optString("difficulty", "Medium"),
                        passingScore = obj.optInt("passingScore", 80),
                        createdBy = obj.optString("createdBy", "System"),
                        xpReward = obj.optInt("xpReward", 60).coerceIn(0, 50000),
                        coinReward = obj.optInt("coinReward", 20).coerceIn(0, 50000)
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveFastVocabularyPacks(packs: List<FastVocabularyPack>) {
        try {
            val array = JSONArray()
            for (p in packs) {
                val obj = JSONObject()
                obj.put("id", p.id)
                obj.put("title", p.title)
                obj.put("description", p.description)
                obj.put("themeStyle", p.themeStyle)
                obj.put("durationSeconds", p.durationSeconds)
                obj.put("xpReward", p.xpReward)
                obj.put("createdBy", p.createdBy)
                array.put(obj)
            }
            prefs.edit().putString(KEY_FAST_VOCABULARY_PACKS, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getFastVocabularyPacks(): List<FastVocabularyPack>? {
        val raw = prefs.getString(KEY_FAST_VOCABULARY_PACKS, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<FastVocabularyPack>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    FastVocabularyPack(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", "Easy"),
                        description = obj.optString("description", "Think fast & pick the right meaning!"),
                        themeStyle = obj.optString("themeStyle", "Easy"),
                        durationSeconds = obj.optInt("durationSeconds", 60),
                        xpReward = obj.optInt("xpReward", 40),
                        createdBy = obj.optString("createdBy", "System")
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveFastVocabularyProgress(progress: FastVocabularyProgress) {
        try {
            val obj = JSONObject()
            val playedArr = JSONArray()
            progress.playedPackIds.forEach { playedArr.put(it) }
            obj.put("playedPackIds", playedArr)
            obj.put("totalXpEarned", progress.totalXpEarned)
            obj.put("bestScorePercent", progress.bestScorePercent)
            prefs.edit().putString(KEY_FAST_VOCABULARY_PROGRESS, obj.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getFastVocabularyProgress(): FastVocabularyProgress? {
        val raw = prefs.getString(KEY_FAST_VOCABULARY_PROGRESS, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val playedArr = obj.optJSONArray("playedPackIds")
            val playedIds = mutableSetOf<String>()
            if (playedArr != null) {
                for (i in 0 until playedArr.length()) {
                    val id = playedArr.optString(i, "")
                    if (id.isNotBlank()) playedIds.add(id)
                }
            }
            FastVocabularyProgress(
                playedPackIds = playedIds,
                totalXpEarned = obj.optInt("totalXpEarned", 0),
                bestScorePercent = obj.optInt("bestScorePercent", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveFastVocabularyChallenges(challenges: List<FastVocabularyChallenge>) {
        try {
            val array = JSONArray()
            for (c in challenges) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("word", c.word)
                obj.put("prompt", c.prompt)
                val optArr = JSONArray()
                c.options.forEach { optArr.put(it) }
                obj.put("options", optArr)
                obj.put("correctIndex", c.correctIndex)
                obj.put("createdBy", c.createdBy)
                obj.put("packId", c.packId)
                array.put(obj)
            }
            prefs.edit().putString(KEY_FAST_VOCABULARY_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getFastVocabularyChallenges(): List<FastVocabularyChallenge>? {
        val raw = prefs.getString(KEY_FAST_VOCABULARY_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<FastVocabularyChallenge>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val optArr = obj.optJSONArray("options")
                val options = mutableListOf<String>()
                if (optArr != null) {
                    for (j in 0 until optArr.length()) options.add(optArr.getString(j))
                }
                val storedPackId = obj.optString("packId", "").ifBlank { "fv_pack_easy" }
                list.add(
                    FastVocabularyChallenge(
                        id = obj.optString("id", ""),
                        word = obj.optString("word", ""),
                        prompt = obj.optString("prompt", ""),
                        options = options,
                        correctIndex = obj.optInt("correctIndex", 0),
                        createdBy = obj.optString("createdBy", "System"),
                        packId = storedPackId
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveGrammarChallengePacks(packs: List<GrammarChallengePack>) {
        try {
            val array = JSONArray()
            for (p in packs) {
                val obj = JSONObject()
                obj.put("id", p.id)
                obj.put("title", p.title)
                obj.put("description", p.description)
                obj.put("themeStyle", p.themeStyle)
                obj.put("xpReward", p.xpReward)
                obj.put("createdBy", p.createdBy)
                array.put(obj)
            }
            prefs.edit().putString(KEY_GRAMMAR_CHALLENGE_PACKS, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getGrammarChallengePacks(): List<GrammarChallengePack>? {
        val raw = prefs.getString(KEY_GRAMMAR_CHALLENGE_PACKS, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<GrammarChallengePack>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    GrammarChallengePack(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", "Grammar Challenge"),
                        description = obj.optString("description", "Test your grammar skills with fun quizzes!"),
                        themeStyle = obj.optString("themeStyle", "Tenses"),
                        xpReward = obj.optInt("xpReward", 40),
                        createdBy = obj.optString("createdBy", "System")
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveGrammarChallenges(challenges: List<GrammarChallengeQuestion>) {
        try {
            val array = JSONArray()
            for (c in challenges) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("question", c.question)
                val optArr = JSONArray()
                c.options.forEach { optArr.put(it) }
                obj.put("options", optArr)
                obj.put("correctIndex", c.correctIndex)
                obj.put("explanation", c.explanation)
                obj.put("category", c.category)
                obj.put("createdBy", c.createdBy)
                obj.put("packId", c.packId)
                array.put(obj)
            }
            prefs.edit().putString(KEY_GRAMMAR_CHALLENGE_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getGrammarChallenges(): List<GrammarChallengeQuestion>? {
        val raw = prefs.getString(KEY_GRAMMAR_CHALLENGE_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<GrammarChallengeQuestion>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val optArr = obj.optJSONArray("options")
                val options = mutableListOf<String>()
                if (optArr != null) {
                    for (j in 0 until optArr.length()) options.add(optArr.getString(j))
                }
                val cat = obj.optString("category", "Tenses")
                val storedPackId = obj.optString("packId", "")
                val resolvedPackId = storedPackId.ifBlank {
                    when {
                        cat.contains("narration", ignoreCase = true) || cat.contains("speech", ignoreCase = true) -> "gc_pack_narration"
                        cat.contains("determiner", ignoreCase = true) || cat.contains("article", ignoreCase = true) -> "gc_pack_determiners"
                        cat.contains("preposition", ignoreCase = true) -> "gc_pack_prepositions"
                        else -> "gc_pack_tenses"
                    }
                }
                list.add(
                    GrammarChallengeQuestion(
                        id = obj.optString("id", ""),
                        question = obj.optString("question", ""),
                        options = options,
                        correctIndex = obj.optInt("correctIndex", 0),
                        explanation = obj.optString("explanation", ""),
                        category = cat,
                        createdBy = obj.optString("createdBy", "System"),
                        packId = resolvedPackId
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun savePictureVocabChallenges(challenges: List<PictureVocabChallenge>) {
        try {
            val array = JSONArray()
            for (c in challenges) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("emoji", c.emoji)
                obj.put("word", c.word)
                obj.put("phonetic", c.phonetic)
                obj.put("clue", c.clue)
                val optArr = JSONArray()
                c.options.forEach { optArr.put(it) }
                obj.put("options", optArr)
                obj.put("createdBy", c.createdBy)
                obj.put("xpReward", c.xpReward.coerceIn(0, 5000))
                obj.put("coinReward", c.coinReward.coerceIn(0, 5000))
                array.put(obj)
            }
            prefs.edit().putString(KEY_PICTURE_VOCAB_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getPictureVocabChallenges(): List<PictureVocabChallenge>? {
        val raw = prefs.getString(KEY_PICTURE_VOCAB_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<PictureVocabChallenge>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val optArr = obj.optJSONArray("options")
                val options = mutableListOf<String>()
                if (optArr != null) {
                    for (j in 0 until optArr.length()) options.add(optArr.getString(j))
                }
                list.add(
                    PictureVocabChallenge(
                        id = obj.optString("id", ""),
                        emoji = obj.optString("emoji", "🖼️"),
                        word = obj.optString("word", ""),
                        phonetic = obj.optString("phonetic", ""),
                        clue = obj.optString("clue", ""),
                        options = options,
                        createdBy = obj.optString("createdBy", "System"),
                        xpReward = obj.optInt("xpReward", 40).coerceIn(0, 5000),
                        coinReward = obj.optInt("coinReward", 15).coerceIn(0, 5000)
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // JSON SERIALIZERS / DESERIALIZERS
    // =========================================================================

    private fun userToJson(u: User): JSONObject {
        val obj = JSONObject()
        obj.put("id", u.id)
        obj.put("name", u.name)
        obj.put("email", u.email)
        obj.put("role", u.role.name)
        obj.put("avatarEmoji", u.avatarEmoji)
        obj.put("batch", u.batch)
        obj.put("isActive", u.isActive)
        obj.put("joinedDate", u.joinedDate)
        obj.put("securityPin", u.securityPin)
        return obj
    }

    private fun jsonToUser(obj: JSONObject): User {
        val roleStr = obj.optString("role", Role.STUDENT.name)
        val role = try { Role.valueOf(roleStr) } catch (_: Exception) { Role.STUDENT }
        return User(
            id = obj.optString("id", ""),
            name = obj.optString("name", ""),
            email = obj.optString("email", ""),
            role = role,
            avatarEmoji = obj.optString("avatarEmoji", "🦉"),
            batch = obj.optString("batch", AcademicClasses.DEFAULT_CLASS),
            isActive = obj.optBoolean("isActive", true),
            joinedDate = obj.optString("joinedDate", "Nov 2026"),
            securityPin = obj.optString("securityPin", "")
        )
    }

    private fun studentToJson(s: StudentManagementInfo): JSONObject {
        val obj = JSONObject()
        obj.put("id", s.id)
        obj.put("name", s.name)
        obj.put("email", s.email)
        obj.put("avatarEmoji", s.avatarEmoji)
        obj.put("batch", s.batch)
        obj.put("level", s.level.name)
        obj.put("isActive", s.isActive)
        obj.put("speakingScore", s.speakingScore)
        obj.put("pronunciationScore", s.pronunciationScore)
        obj.put("fluencyScore", s.fluencyScore)
        obj.put("grammarScore", s.grammarScore)
        obj.put("vocabularyScore", s.vocabularyScore)
        obj.put("listeningScore", s.listeningScore)
        obj.put("streakDays", s.streakDays)
        obj.put("xpPoints", s.xpPoints)
        obj.put("joinedDate", s.joinedDate)
        obj.put("teacherNotes", s.teacherNotes)
        obj.put("securityPin", s.securityPin)
        return obj
    }

    private fun jsonToStudent(obj: JSONObject): StudentManagementInfo {
        val levelStr = obj.optString("level", LearningLevel.BEGINNER.name)
        val level = try { LearningLevel.valueOf(levelStr) } catch (_: Exception) { LearningLevel.BEGINNER }
        return StudentManagementInfo(
            id = obj.optString("id", ""),
            name = obj.optString("name", ""),
            email = obj.optString("email", ""),
            avatarEmoji = obj.optString("avatarEmoji", "🎓"),
            batch = obj.optString("batch", AcademicClasses.DEFAULT_CLASS),
            level = level,
            isActive = obj.optBoolean("isActive", true),
            speakingScore = obj.optInt("speakingScore", 75),
            pronunciationScore = obj.optInt("pronunciationScore", 75),
            fluencyScore = obj.optInt("fluencyScore", 75),
            grammarScore = obj.optInt("grammarScore", 75),
            vocabularyScore = obj.optInt("vocabularyScore", 75),
            listeningScore = obj.optInt("listeningScore", 75),
            streakDays = obj.optInt("streakDays", 1),
            xpPoints = obj.optInt("xpPoints", 100),
            joinedDate = obj.optString("joinedDate", "Nov 2026"),
            teacherNotes = obj.optString("teacherNotes", ""),
            securityPin = obj.optString("securityPin", "1234")
        )
    }

    private fun profileToJson(p: StudentProfile): JSONObject {
        val obj = JSONObject()
        obj.put("userId", p.userId)
        obj.put("currentLevel", p.currentLevel.name)
        obj.put("streakDays", p.streakDays)
        obj.put("xpPoints", p.xpPoints)
        obj.put("coins", p.coins)
        obj.put("league", p.league)
        obj.put("overallScore", p.overallScore)
        obj.put("speakingScore", p.speakingScore)
        obj.put("pronunciationScore", p.pronunciationScore)
        obj.put("fluencyScore", p.fluencyScore)
        obj.put("grammarScore", p.grammarScore)
        obj.put("vocabularyScore", p.vocabularyScore)
        obj.put("listeningScore", p.listeningScore)
        obj.put("readingScore", p.readingScore)
        obj.put("completedStagesCount", p.completedStagesCount)
        obj.put("speakingPracticeMinutes", p.speakingPracticeMinutes)
        obj.put("lastPracticeDate", p.lastPracticeDate)
        return obj
    }

    private fun jsonToProfile(obj: JSONObject): StudentProfile {
        val levelStr = obj.optString("currentLevel", LearningLevel.BEGINNER.name)
        val level = try { LearningLevel.valueOf(levelStr) } catch (_: Exception) { LearningLevel.BEGINNER }
        return StudentProfile(
            userId = obj.optString("userId", ""),
            currentLevel = level,
            streakDays = obj.optInt("streakDays", 1),
            xpPoints = obj.optInt("xpPoints", 100),
            coins = obj.optInt("coins", 50),
            league = obj.optString("league", "Bronze League"),
            overallScore = obj.optInt("overallScore", 75),
            speakingScore = obj.optInt("speakingScore", 75),
            pronunciationScore = obj.optInt("pronunciationScore", 75),
            fluencyScore = obj.optInt("fluencyScore", 75),
            grammarScore = obj.optInt("grammarScore", 75),
            vocabularyScore = obj.optInt("vocabularyScore", 75),
            listeningScore = obj.optInt("listeningScore", 75),
            readingScore = obj.optInt("readingScore", 75),
            completedStagesCount = obj.optInt("completedStagesCount", 0),
            speakingPracticeMinutes = obj.optInt("speakingPracticeMinutes", 0),
            lastPracticeDate = obj.optString("lastPracticeDate", "")
        )
    }

    private fun examToJson(exam: Exam): JSONObject {
        val obj = JSONObject()
        obj.put("id", exam.id)
        obj.put("title", exam.title)
        obj.put("description", exam.description)
        obj.put("teacherName", exam.teacherName)
        obj.put("targetClass", exam.targetClass)
        obj.put("subjectCategory", exam.subjectCategory)
        obj.put("durationMinutes", exam.durationMinutes)
        obj.put("totalMarks", exam.totalMarks)
        obj.put("passingPercentage", exam.passingPercentage)
        obj.put("createdAt", exam.createdAt)
        obj.put("dueDate", exam.dueDate)
        obj.put("isPublished", exam.isPublished)
        obj.put("availableFromMillis", exam.availableFromMillis)
        obj.put("availableUntilMillis", exam.availableUntilMillis)
        obj.put("autoDeclareResults", exam.autoDeclareResults)
        obj.put("resultsDeclared", exam.resultsDeclared)
        obj.put("resultsDeclaredAtMillis", exam.resultsDeclaredAtMillis)

        val qArr = JSONArray()
        for (q in exam.questions) {
            val qObj = JSONObject()
            qObj.put("id", q.id)
            qObj.put("question", q.question)
            val optArr = JSONArray()
            q.options.forEach { optArr.put(it) }
            qObj.put("options", optArr)
            qObj.put("correctOptionIndex", q.correctOptionIndex)
            qObj.put("marks", q.marks)
            qObj.put("explanation", q.explanation)
            qObj.put("questionType", q.questionType.name)
            qObj.put("expectedAnswer", q.expectedAnswer)
            qArr.put(qObj)
        }
        obj.put("questions", qArr)
        return obj
    }

    private fun jsonToExam(obj: JSONObject): Exam {
        val qArr = obj.optJSONArray("questions")
        val questions = mutableListOf<ExamQuestion>()
        if (qArr != null) {
            for (i in 0 until qArr.length()) {
                val qObj = qArr.getJSONObject(i)
                val optArr = qObj.optJSONArray("options")
                val options = mutableListOf<String>()
                if (optArr != null) {
                    for (j in 0 until optArr.length()) options.add(optArr.getString(j))
                }
                val typeStr = qObj.optString("questionType", "MCQ").uppercase()
                val parsedType = if (typeStr == ExamQuestionType.LONG_ANSWER.name) {
                    ExamQuestionType.LONG_ANSWER
                } else {
                    ExamQuestionType.MCQ
                }
                questions.add(
                    ExamQuestion(
                        id = qObj.optString("id", "q_$i"),
                        question = qObj.optString("question", ""),
                        options = options,
                        correctOptionIndex = qObj.optInt("correctOptionIndex", 0),
                        marks = qObj.optInt("marks", 5),
                        explanation = qObj.optString("explanation", ""),
                        questionType = parsedType,
                        expectedAnswer = qObj.optString("expectedAnswer", "")
                    )
                )
            }
        }
        return Exam(
            id = obj.optString("id", "exm_${System.currentTimeMillis()}"),
            title = obj.optString("title", "Exam"),
            description = obj.optString("description", ""),
            teacherName = obj.optString("teacherName", "Faculty"),
            targetClass = obj.optString("targetClass", AcademicClasses.DEFAULT_CLASS),
            subjectCategory = obj.optString("subjectCategory", "English Grammar"),
            durationMinutes = obj.optInt("durationMinutes", 15),
            totalMarks = obj.optInt("totalMarks", 50),
            passingPercentage = obj.optInt("passingPercentage", 60),
            questions = questions,
            createdAt = obj.optString("createdAt", "Nov 2026"),
            dueDate = obj.optString("dueDate", "Upcoming"),
            isPublished = obj.optBoolean("isPublished", true),
            availableFromMillis = obj.optLong("availableFromMillis", 0L),
            availableUntilMillis = obj.optLong("availableUntilMillis", 0L),
            autoDeclareResults = obj.optBoolean("autoDeclareResults", true),
            resultsDeclared = obj.optBoolean(
                "resultsDeclared",
                obj.optBoolean("autoDeclareResults", true)
            ),
            resultsDeclaredAtMillis = obj.optLong("resultsDeclaredAtMillis", 0L)
        )
    }

    private fun submissionToJson(sub: ExamSubmission): JSONObject {
        val obj = JSONObject()
        obj.put("id", sub.id)
        obj.put("examId", sub.examId)
        obj.put("examTitle", sub.examTitle)
        obj.put("studentId", sub.studentId)
        obj.put("studentName", sub.studentName)
        obj.put("studentClass", sub.studentClass)
        obj.put("studentAvatar", sub.studentAvatar)
        obj.put("scoreObtained", sub.scoreObtained)
        obj.put("totalMarks", sub.totalMarks)
        obj.put("percentage", sub.percentage)
        obj.put("isPassed", sub.isPassed)
        obj.put("grade", sub.grade)
        obj.put("performanceTitle", sub.performanceTitle)
        obj.put("timeTakenSeconds", sub.timeTakenSeconds)
        obj.put("completedAt", sub.completedAt)
        obj.put("certificateId", sub.certificateId)

        val answersObj = JSONObject()
        sub.selectedAnswers.forEach { (k, v) -> answersObj.put(k, v) }
        obj.put("selectedAnswers", answersObj)

        val writtenObj = JSONObject()
        sub.writtenAnswers.forEach { (k, v) -> writtenObj.put(k, v) }
        obj.put("writtenAnswers", writtenObj)

        val longScoresObj = JSONObject()
        sub.longAnswerScores.forEach { (k, v) -> longScoresObj.put(k, v) }
        obj.put("longAnswerScores", longScoresObj)

        obj.put("gradingStatus", sub.gradingStatus)
        obj.put("teacherFeedback", sub.teacherFeedback)
        return obj
    }

    private fun jsonToSubmission(obj: JSONObject): ExamSubmission {
        val answersObj = obj.optJSONObject("selectedAnswers") ?: obj.optJSONObject("selected_answers")
        val selectedAnswers = mutableMapOf<String, Int>()
        if (answersObj != null) {
            val keys = answersObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                selectedAnswers[k] = answersObj.optInt(k, 0)
            }
        }
        val writtenObj = obj.optJSONObject("writtenAnswers") ?: obj.optJSONObject("written_answers")
        val writtenAnswers = mutableMapOf<String, String>()
        if (writtenObj != null) {
            val keys = writtenObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                writtenAnswers[k] = writtenObj.optString(k, "")
            }
        }
        val longScoresObj = obj.optJSONObject("longAnswerScores") ?: obj.optJSONObject("long_answer_scores")
        val longAnswerScores = mutableMapOf<String, Int>()
        if (longScoresObj != null) {
            val keys = longScoresObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                longAnswerScores[k] = longScoresObj.optInt(k, 0)
            }
        }
        fun cleanStr(key: String, fallbackKey: String? = null, default: String = ""): String {
            for (candidate in listOfNotNull(key, fallbackKey)) {
                if (obj.has(candidate) && !obj.isNull(candidate)) {
                    val raw = obj.optString(candidate, "").trim()
                    if (raw.isNotEmpty() && !raw.equals("null", ignoreCase = true)) {
                        return raw
                    }
                }
            }
            return default
        }
        fun optIntFallback(key: String, fallbackKey: String, default: Int): Int {
            return when {
                obj.has(key) && !obj.isNull(key) -> obj.optInt(key, default)
                obj.has(fallbackKey) && !obj.isNull(fallbackKey) -> obj.optInt(fallbackKey, default)
                else -> default
            }
        }
        val percentage = optIntFallback("percentage", "percentage", 0)
        val isPassed = when {
            obj.has("isPassed") && !obj.isNull("isPassed") -> obj.optBoolean("isPassed", false)
            obj.has("is_passed") && !obj.isNull("is_passed") -> obj.optBoolean("is_passed", false)
            else -> false
        }
        return ExamSubmission(
            id = cleanStr("id"),
            examId = cleanStr("examId", "exam_id"),
            examTitle = cleanStr("examTitle", "exam_title"),
            studentId = cleanStr("studentId", "student_id"),
            studentName = cleanStr("studentName", "student_name"),
            studentClass = cleanStr("studentClass", "student_class"),
            studentAvatar = cleanStr("studentAvatar", "student_avatar", "🎓"),
            selectedAnswers = selectedAnswers,
            writtenAnswers = writtenAnswers,
            longAnswerScores = longAnswerScores,
            gradingStatus = cleanStr("gradingStatus", "grading_status", "AUTO_GRADED"),
            teacherFeedback = cleanStr("teacherFeedback", "teacher_feedback"),
            scoreObtained = optIntFallback("scoreObtained", "score_obtained", 0),
            totalMarks = optIntFallback("totalMarks", "total_marks", 100),
            percentage = percentage,
            isPassed = isPassed,
            grade = ExamSubmission.normalizeGrade(cleanStr("grade", default = "C"), percentage, isPassed),
            performanceTitle = cleanStr("performanceTitle", "performance_title", "Satisfactory"),
            timeTakenSeconds = optIntFallback("timeTakenSeconds", "time_taken_seconds", 0),
            completedAt = cleanStr("completedAt", "completed_at", "Today"),
            certificateId = cleanStr("certificateId", "certificate_id", "SPK-EXM-2026-0000")
        )
    }

    // =========================================================================
    // ENGLISH & ASSAMESE VOCABULARY WORDS PERSISTENCE
    // =========================================================================

    fun saveVocabularyWords(words: List<VocabularyWord>) {
        try {
            val array = JSONArray()
            for (w in words) {
                val obj = JSONObject()
                obj.put("id", w.id)
                obj.put("word", w.word)
                obj.put("phonetic", w.phonetic)
                obj.put("partOfSpeech", w.partOfSpeech)
                obj.put("meaning", w.meaning)
                obj.put("exampleSentence", w.exampleSentence)
                obj.put("category", w.category)
                obj.put("isFavorite", w.isFavorite)
                obj.put("isMastered", w.isMastered)
                obj.put("assameseMeaning", w.assameseMeaning)
                obj.put("assameseTransliteration", w.assameseTransliteration)
                obj.put("syllables", w.syllables)
                obj.put("coachingTip", w.coachingTip)
                obj.put("addedByTeacher", w.addedByTeacher)
                val synArray = JSONArray()
                w.synonyms.forEach { synArray.put(it) }
                obj.put("synonyms", synArray)
                array.put(obj)
            }
            prefs.edit().putString(KEY_VOCABULARY_WORDS_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getVocabularyWords(): List<VocabularyWord>? {
        val raw = prefs.getString(KEY_VOCABULARY_WORDS_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<VocabularyWord>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val synList = mutableListOf<String>()
                val synArray = obj.optJSONArray("synonyms")
                if (synArray != null) {
                    for (j in 0 until synArray.length()) {
                        synList.add(synArray.getString(j))
                    }
                }
                list.add(
                    VocabularyWord(
                        id = obj.optString("id", "vocab_${System.currentTimeMillis()}_$i"),
                        word = obj.optString("word", ""),
                        phonetic = obj.optString("phonetic", ""),
                        partOfSpeech = obj.optString("partOfSpeech", "noun"),
                        meaning = obj.optString("meaning", ""),
                        exampleSentence = obj.optString("exampleSentence", ""),
                        category = obj.optString("category", "General"),
                        synonyms = synList,
                        isFavorite = obj.optBoolean("isFavorite", false),
                        isMastered = obj.optBoolean("isMastered", false),
                        assameseMeaning = obj.optString("assameseMeaning", ""),
                        assameseTransliteration = obj.optString("assameseTransliteration", ""),
                        syllables = obj.optString("syllables", ""),
                        coachingTip = obj.optString("coachingTip", ""),
                        addedByTeacher = obj.optString("addedByTeacher", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // PRONUNCIATION DRILLS PERSISTENCE
    // =========================================================================
    fun savePronunciationDrills(drills: List<PronunciationDrill>) {
        try {
            val array = JSONArray()
            for (d in drills) {
                val obj = JSONObject().apply {
                    put("id", d.id)
                    put("wordOrSentence", d.wordOrSentence)
                    put("ipaPhonetic", d.ipaPhonetic)
                    put("audioFocus", d.audioFocus)
                    put("difficulty", d.difficulty)
                    put("tips", d.tips)
                }
                array.put(obj)
            }
            prefs.edit().putString(KEY_PRONUNCIATION_DRILLS_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getPronunciationDrills(): List<PronunciationDrill>? {
        val raw = prefs.getString(KEY_PRONUNCIATION_DRILLS_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<PronunciationDrill>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    PronunciationDrill(
                        id = obj.optString("id", "drill_${System.currentTimeMillis()}_$i"),
                        wordOrSentence = obj.optString("wordOrSentence", ""),
                        ipaPhonetic = obj.optString("ipaPhonetic", ""),
                        audioFocus = obj.optString("audioFocus", "Clarity"),
                        difficulty = obj.optString("difficulty", "Medium"),
                        tips = obj.optString("tips", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // AI SPEAKING PROMPTS PERSISTENCE
    // =========================================================================
    fun saveSpeakingPrompts(prompts: List<SpeakingPrompt>) {
        try {
            val array = JSONArray()
            for (p in prompts) {
                val obj = JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("category", p.category)
                    put("question", p.question)
                    put("followUpTip", p.followUpTip)
                    val kwArr = JSONArray()
                    p.recommendedKeywords.forEach { kwArr.put(it) }
                    put("keywords", kwArr)
                    put("minSeconds", p.minSpeakingSeconds)
                    put("emoji", p.emoji)
                    put("difficultyLevel", p.difficultyLevel)
                    put("createdBy", p.createdBy)
                    put("milestoneTurns", p.milestoneTurns)
                    put("weekNumber", p.weekNumber.coerceAtLeast(1))
                }
                array.put(obj)
            }
            prefs.edit().putString(KEY_SPEAKING_PROMPTS_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getSpeakingPrompts(): List<SpeakingPrompt>? {
        val raw = prefs.getString(KEY_SPEAKING_PROMPTS_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<SpeakingPrompt>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val kwList = mutableListOf<String>()
                val kwArr = obj.optJSONArray("keywords")
                if (kwArr != null) {
                    for (j in 0 until kwArr.length()) {
                        kwList.add(kwArr.getString(j))
                    }
                }
                list.add(
                    SpeakingPrompt(
                        id = obj.optString("id", "prompt_${System.currentTimeMillis()}_$i"),
                        title = obj.optString("title", ""),
                        category = obj.optString("category", "General"),
                        question = obj.optString("question", ""),
                        followUpTip = obj.optString("followUpTip", ""),
                        recommendedKeywords = kwList,
                        minSpeakingSeconds = obj.optInt("minSeconds", 20),
                        emoji = obj.optString("emoji", "💬"),
                        difficultyLevel = obj.optString("difficultyLevel", "Intermediate"),
                        createdBy = obj.optString("createdBy", "Faculty"),
                        milestoneTurns = obj.optInt("milestoneTurns", 0),
                        weekNumber = obj.optInt("weekNumber", 1).coerceAtLeast(1)
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    fun saveSpeakingWeeks(weeks: List<SpeakingWeek>) {
        try {
            val array = JSONArray()
            for (w in weeks.sortedBy { it.weekNumber }) {
                val obj = JSONObject().apply {
                    put("weekNumber", w.weekNumber.coerceAtLeast(1))
                    put("title", w.title)
                    put("subtitle", w.subtitle)
                    put("sectionLabel", w.sectionLabel)
                    put("createdBy", w.createdBy)
                }
                array.put(obj)
            }
            prefs.edit().putString(KEY_SPEAKING_WEEKS_LIST, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getSpeakingWeeks(): List<SpeakingWeek>? {
        val raw = prefs.getString(KEY_SPEAKING_WEEKS_LIST, null) ?: return null
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<SpeakingWeek>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val num = obj.optInt("weekNumber", 1).coerceAtLeast(1)
                list.add(
                    SpeakingWeek(
                        weekNumber = num,
                        title = obj.optString("title", "Week $num").ifBlank { "Week $num" },
                        subtitle = obj.optString("subtitle", "Tap any topic to speak with Nova AI Coach"),
                        sectionLabel = obj.optString("sectionLabel", "SECTION $num").ifBlank { "SECTION $num" },
                        createdBy = obj.optString("createdBy", "Faculty")
                    )
                )
            }
            list.sortedBy { it.weekNumber }
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // ENGLISH ADVENTURE PROGRESS & WORLDS PERSISTENCE
    // =========================================================================

    fun saveAdventureProgress(progress: AdventureProgress) {
        try {
            val obj = JSONObject().apply {
                put("studentId", progress.studentId)
                put("totalStars", progress.totalStars)
                put("totalCoins", progress.totalCoins)
                put("totalXp", progress.totalXp)

                val compLevelsArr = JSONArray()
                progress.completedLevelIds.forEach { compLevelsArr.put(it) }
                put("completedLevelIds", compLevelsArr)

                val compMissionsArr = JSONArray()
                progress.completedMissionIds.forEach { compMissionsArr.put(it) }
                put("completedMissionIds", compMissionsArr)

                val unlockedWorldsArr = JSONArray()
                progress.unlockedWorldIds.forEach { unlockedWorldsArr.put(it) }
                put("unlockedWorldIds", unlockedWorldsArr)

                val starsObj = JSONObject()
                progress.levelStars.forEach { (k, v) -> starsObj.put(k, v) }
                put("levelStars", starsObj)

                val badgesArr = JSONArray()
                progress.badges.forEach { badgesArr.put(it) }
                put("badges", badgesArr)

                val claimedChestsArr = JSONArray()
                progress.claimedChestWorldIds.forEach { claimedChestsArr.put(it) }
                put("claimedChestWorldIds", claimedChestsArr)
            }
            prefs.edit().putString(KEY_ADVENTURE_PROGRESS, obj.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getAdventureProgress(): AdventureProgress? {
        val raw = prefs.getString(KEY_ADVENTURE_PROGRESS, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val compLevels = mutableSetOf<String>()
            val compLevelsArr = obj.optJSONArray("completedLevelIds")
            if (compLevelsArr != null) {
                for (i in 0 until compLevelsArr.length()) {
                    compLevels.add(compLevelsArr.getString(i))
                }
            }

            val compMissions = mutableSetOf<String>()
            val compMissionsArr = obj.optJSONArray("completedMissionIds")
            if (compMissionsArr != null) {
                for (i in 0 until compMissionsArr.length()) {
                    compMissions.add(compMissionsArr.getString(i))
                }
            }

            val unlockedWorlds = mutableSetOf<String>()
            val unlockedWorldsArr = obj.optJSONArray("unlockedWorldIds")
            if (unlockedWorldsArr != null) {
                for (i in 0 until unlockedWorldsArr.length()) {
                    unlockedWorlds.add(unlockedWorldsArr.getString(i))
                }
            }

            val starsMap = mutableMapOf<String, Int>()
            val starsObj = obj.optJSONObject("levelStars")
            if (starsObj != null) {
                val keys = starsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    starsMap[key] = starsObj.optInt(key, 0)
                }
            }

            val badgesList = mutableListOf<String>()
            val badgesArr = obj.optJSONArray("badges")
            if (badgesArr != null) {
                for (i in 0 until badgesArr.length()) {
                    badgesList.add(badgesArr.getString(i))
                }
            }

            val claimedChests = mutableSetOf<String>()
            val claimedChestsArr = obj.optJSONArray("claimedChestWorldIds")
            if (claimedChestsArr != null) {
                for (i in 0 until claimedChestsArr.length()) {
                    claimedChests.add(claimedChestsArr.getString(i))
                }
            }

            AdventureProgress(
                studentId = obj.optString("studentId", "std_001"),
                completedLevelIds = compLevels,
                completedMissionIds = compMissions,
                unlockedWorldIds = if (unlockedWorlds.isNotEmpty()) unlockedWorlds else setOf("world_vocab"),
                levelStars = starsMap,
                totalStars = obj.optInt("totalStars", 0),
                totalCoins = obj.optInt("totalCoins", 0),
                totalXp = obj.optInt("totalXp", 0),
                badges = badgesList,
                claimedChestWorldIds = claimedChests
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveAdventureWorlds(worlds: List<AdventureWorld>) {
        try {
            val worldsArr = JSONArray()
            worlds.forEach { world ->
                val wObj = JSONObject().apply {
                    put("id", world.id)
                    put("name", world.name)
                    put("order", world.order)
                    put("description", world.description)
                    put("tagline", world.tagline)
                    put("emoji", world.emoji)
                    put("themeColorHex", world.themeColorHex)
                    put("gradientStartHex", world.gradientStartHex)
                    put("gradientEndHex", world.gradientEndHex)
                    put("requiredTotalStars", world.requiredTotalStars)
                    put("isUnlocked", world.isUnlocked)

                    val levelsArr = JSONArray()
                    world.levels.forEach { lvl ->
                        val lObj = JSONObject().apply {
                            put("id", lvl.id)
                            put("worldId", lvl.worldId)
                            put("levelNumber", lvl.levelNumber)
                            put("title", lvl.title)
                            put("description", lvl.description)
                            put("iconEmoji", lvl.iconEmoji)
                            put("xpReward", lvl.xpReward)
                            put("coinsReward", lvl.coinsReward)
                            put("requiredStars", lvl.requiredStars)
                            put("isUnlocked", lvl.isUnlocked)
                            put("isCompleted", lvl.isCompleted)
                            put("starsEarned", lvl.starsEarned)

                            val missionsArr = JSONArray()
                            lvl.missions.forEach { m ->
                                val mObj = JSONObject().apply {
                                    put("id", m.id)
                                    put("levelId", m.levelId)
                                    put("worldId", m.worldId)
                                    put("title", m.title)
                                    put("description", m.description)
                                    put("type", m.type.name)
                                    put("missionTypeId", m.missionTypeId)
                                    put("customTypeName", m.customTypeName)
                                    put("customTypeEmoji", m.customTypeEmoji)
                                    put("targetSentence", m.targetSentence)
                                    put("correctAnswer", m.correctAnswer)
                                    put("clue", m.clue)
                                    put("xp", m.xp)
                                    put("coins", m.coins)
                                    put("audioPrompt", m.audioPrompt)
                                    put("explanation", m.explanation)

                                    val optsArr = JSONArray()
                                    m.options.forEach { optsArr.put(it) }
                                    put("options", optsArr)

                                    val scrArr = JSONArray()
                                    m.scrambledWords.forEach { scrArr.put(it) }
                                    put("scrambledWords", scrArr)
                                }
                                missionsArr.put(mObj)
                            }
                            put("missions", missionsArr)
                        }
                        levelsArr.put(lObj)
                    }
                    put("levels", levelsArr)
                }
                worldsArr.put(wObj)
            }
            prefs.edit().putString(KEY_ADVENTURE_WORLDS, worldsArr.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getAdventureWorlds(): List<AdventureWorld>? {
        val raw = prefs.getString(KEY_ADVENTURE_WORLDS, null) ?: return null
        return try {
            val worldsArr = JSONArray(raw)
            val worlds = mutableListOf<AdventureWorld>()
            for (i in 0 until worldsArr.length()) {
                val wObj = worldsArr.getJSONObject(i)
                val levelsArr = wObj.optJSONArray("levels")
                val levels = mutableListOf<AdventureLevel>()
                if (levelsArr != null) {
                    for (j in 0 until levelsArr.length()) {
                        val lObj = levelsArr.getJSONObject(j)
                        val missionsArr = lObj.optJSONArray("missions")
                        val missions = mutableListOf<AdventureMission>()
                        if (missionsArr != null) {
                            for (k in 0 until missionsArr.length()) {
                                val mObj = missionsArr.getJSONObject(k)
                                val opts = mutableListOf<String>()
                                val optsArr = mObj.optJSONArray("options")
                                if (optsArr != null) {
                                    for (o in 0 until optsArr.length()) {
                                        opts.add(optsArr.getString(o))
                                    }
                                }
                                val scr = mutableListOf<String>()
                                val scrArr = mObj.optJSONArray("scrambledWords")
                                if (scrArr != null) {
                                    for (s in 0 until scrArr.length()) {
                                        scr.add(scrArr.getString(s))
                                    }
                                }
                                val typeName = mObj.optString("type", AdventureMissionType.QUIZ.name)
                                val type = try { AdventureMissionType.valueOf(typeName) } catch (_: Exception) { AdventureMissionType.QUIZ }

                                missions.add(
                                    AdventureMissionHelper.normalizeMission(
                                        AdventureMission(
                                            id = mObj.optString("id", ""),
                                            levelId = mObj.optString("levelId", ""),
                                            worldId = mObj.optString("worldId", ""),
                                            title = mObj.optString("title", ""),
                                            description = mObj.optString("description", ""),
                                            type = type,
                                            targetSentence = mObj.optString("targetSentence", ""),
                                            options = opts,
                                            correctAnswer = mObj.optString("correctAnswer", ""),
                                            clue = mObj.optString("clue", ""),
                                            xp = mObj.optInt("xp", 20),
                                            coins = mObj.optInt("coins", 10),
                                            scrambledWords = scr,
                                            audioPrompt = mObj.optString("audioPrompt", ""),
                                            explanation = mObj.optString("explanation", ""),
                                            missionTypeId = mObj.optString("missionTypeId", type.name).ifBlank { type.name },
                                            customTypeName = mObj.optString("customTypeName", ""),
                                            customTypeEmoji = mObj.optString("customTypeEmoji", "")
                                        )
                                    )
                                )
                            }
                        }

                        levels.add(
                            AdventureLevel(
                                id = lObj.optString("id", ""),
                                worldId = lObj.optString("worldId", ""),
                                levelNumber = lObj.optInt("levelNumber", j + 1),
                                title = lObj.optString("title", ""),
                                description = lObj.optString("description", ""),
                                iconEmoji = lObj.optString("iconEmoji", "⭐"),
                                missions = missions,
                                xpReward = lObj.optInt("xpReward", 60),
                                coinsReward = lObj.optInt("coinsReward", 25),
                                requiredStars = lObj.optInt("requiredStars", 0),
                                isUnlocked = lObj.optBoolean("isUnlocked", j == 0),
                                isCompleted = lObj.optBoolean("isCompleted", false),
                                starsEarned = lObj.optInt("starsEarned", 0)
                            )
                        )
                    }
                }

                worlds.add(
                    AdventureWorld(
                        id = wObj.optString("id", ""),
                        name = wObj.optString("name", ""),
                        order = wObj.optInt("order", i + 1),
                        description = wObj.optString("description", ""),
                        tagline = wObj.optString("tagline", ""),
                        emoji = wObj.optString("emoji", "🗺️"),
                        themeColorHex = wObj.optLong("themeColorHex", 0xFF10B981),
                        gradientStartHex = wObj.optLong("gradientStartHex", 0xFF059669),
                        gradientEndHex = wObj.optLong("gradientEndHex", 0xFF06B6D4),
                        requiredTotalStars = wObj.optInt("requiredTotalStars", 0),
                        isUnlocked = wObj.optBoolean("isUnlocked", i == 0),
                        levels = levels
                    )
                )
            }
            if (worlds.isNotEmpty()) worlds else null
        } catch (_: Exception) {
            null
        }
    }

    fun saveAdventureMissionTypes(types: List<AdventureMissionTypeConfig>) {
        try {
            val arr = JSONArray()
            types.forEach { t ->
                val obj = JSONObject().apply {
                    put("id", t.id)
                    put("displayName", t.displayName)
                    put("emoji", t.emoji)
                    put("baseType", t.baseType.name)
                    put("isDefault", t.isDefault)
                }
                arr.put(obj)
            }
            prefs.edit().putString(KEY_ADVENTURE_MISSION_TYPES, arr.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getAdventureMissionTypes(): List<AdventureMissionTypeConfig>? {
        val raw = prefs.getString(KEY_ADVENTURE_MISSION_TYPES, null) ?: return null
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<AdventureMissionTypeConfig>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val name = obj.optString("displayName", "").trim()
                if (id.isBlank() || name.isBlank()) continue
                val baseTypeName = obj.optString("baseType", AdventureMissionType.QUIZ.name)
                val baseType = try {
                    AdventureMissionType.valueOf(baseTypeName)
                } catch (_: Exception) {
                    AdventureMissionType.QUIZ
                }
                result.add(
                    AdventureMissionTypeConfig(
                        id = id,
                        displayName = name,
                        emoji = obj.optString("emoji", baseType.emoji).ifBlank { baseType.emoji },
                        baseType = baseType,
                        isDefault = obj.optBoolean("isDefault", false)
                    )
                )
            }
            if (result.isNotEmpty()) result else null
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // GEMINI AI SPEECH EVALUATION PREFERENCES
    // =========================================================================

    fun saveGeminiApiKey(key: String) {
        prefs.edit().putString(KEY_GEMINI_API_KEY, key.trim()).apply()
    }

    fun getCustomGeminiApiKey(): String? {
        return prefs.getString(KEY_GEMINI_API_KEY, null)?.takeIf { it.isNotBlank() }
    }

    fun clearCustomGeminiApiKey() {
        prefs.edit().remove(KEY_GEMINI_API_KEY).apply()
    }

    fun isAiVoiceReplyEnabled(): Boolean {
        return prefs.getBoolean(KEY_AI_VOICE_REPLY_ENABLED, true)
    }

    fun setAiVoiceReplyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AI_VOICE_REPLY_ENABLED, enabled).apply()
    }

    fun getSelectedAiModel(): String {
        val stored = prefs.getString(KEY_AI_MODEL_NAME, "gemini-2.5-flash") ?: "gemini-2.5-flash"
        return if (stored.startsWith("gemini-1.")) {
            "gemini-2.5-flash"
        } else {
            stored
        }
    }

    fun setSelectedAiModel(model: String) {
        prefs.edit().putString(KEY_AI_MODEL_NAME, model.trim()).apply()
    }

    fun getAiProviderType(): String {
        return prefs.getString(KEY_AI_PROVIDER_TYPE, "GEMINI") ?: "GEMINI"
    }

    fun setAiProviderType(type: String) {
        prefs.edit().putString(KEY_AI_PROVIDER_TYPE, type).apply()
    }

    fun getCustomEndpointUrl(): String {
        return prefs.getString(KEY_AI_CUSTOM_ENDPOINT, "") ?: ""
    }

    fun setCustomEndpointUrl(url: String) {
        prefs.edit().putString(KEY_AI_CUSTOM_ENDPOINT, url.trim()).apply()
    }

    fun getCustomModelName(): String {
        return prefs.getString(KEY_AI_CUSTOM_MODEL, "gpt-4o-mini") ?: "gpt-4o-mini"
    }

    fun setCustomModelName(model: String) {
        prefs.edit().putString(KEY_AI_CUSTOM_MODEL, model.trim()).apply()
    }

    // =========================================================================
    // NOVA AI CHAT MULTI-TURN SESSION PERSISTENCE (Per Student & Topic)
    // =========================================================================

    fun saveNovaSession(studentId: String, topicId: String, messages: List<NovaChatMessage>) {
        try {
            val key = "nova_session_${studentId.trim()}_${topicId.trim()}"
            val arr = JSONArray()
            messages.forEach { msg ->
                val obj = JSONObject().apply {
                    put("id", msg.id)
                    put("isNova", msg.isNova)
                    put("text", msg.text)
                    put("audioPrompt", msg.audioPrompt)
                    put("isQuestion", msg.isQuestion)
                    put("questionNumber", msg.questionNumber)
                    put("hint", msg.hint ?: "")
                    put("attachmentLabel", msg.attachmentLabel ?: "")
                    put("timestamp", msg.timestamp)
                    val examplesArr = JSONArray()
                    msg.exampleAnswers.forEach { examplesArr.put(it) }
                    put("exampleAnswers", examplesArr)
                    if (msg.evaluation != null) {
                        val evalObj = JSONObject().apply {
                            put("spokenText", msg.evaluation.spokenText)
                            put("overallScore", msg.evaluation.overallScore)
                            put("pronunciationScore", msg.evaluation.pronunciationScore)
                            put("fluencyScore", msg.evaluation.fluencyScore)
                            put("grammarScore", msg.evaluation.grammarScore)
                            put("vocabularyScore", msg.evaluation.vocabularyScore)
                            put("feedback", msg.evaluation.feedback)
                            put("suggestedImprovement", msg.evaluation.suggestedImprovement)
                            put("isAiEvaluated", msg.evaluation.isAiEvaluated)
                            put("aiModelUsed", msg.evaluation.aiModelUsed)
                            put("aiCoachResponse", msg.evaluation.aiCoachResponse ?: "")
                            put("cefrLevel", msg.evaluation.cefrLevel)
                            put("followUpQuestion", msg.evaluation.followUpQuestion ?: "")
                            put("correctedSentence", msg.evaluation.correctedSentence ?: "")
                            put("naturalExpression", msg.evaluation.naturalExpression ?: "")
                            put("isSessionSummary", msg.evaluation.isSessionSummary)
                            put("hasGrammarMistake", msg.evaluation.hasGrammarMistake)
                            put("grammarExplanation", msg.evaluation.grammarExplanation ?: "")
                            val suggArr = JSONArray()
                            msg.evaluation.improvementSuggestions.forEach { suggArr.put(it) }
                            put("improvementSuggestions", suggArr)
                        }
                        put("evaluation", evalObj)
                    }
                }
                arr.put(obj)
            }
            prefs.edit().putString(key, arr.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getNovaSession(studentId: String, topicId: String): List<NovaChatMessage>? {
        return try {
            val key = "nova_session_${studentId.trim()}_${topicId.trim()}"
            val raw = prefs.getString(key, null) ?: return null
            val arr = JSONArray(raw)
            val list = mutableListOf<NovaChatMessage>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", java.util.UUID.randomUUID().toString())
                val isNova = obj.optBoolean("isNova", true)
                val text = obj.optString("text", "")
                val audioPrompt = obj.optString("audioPrompt", text)
                val isQuestion = obj.optBoolean("isQuestion", false)
                val questionNumber = obj.optInt("questionNumber", 1)
                val hint = obj.optString("hint", "").ifBlank { null }
                val attachmentLabel = obj.optString("attachmentLabel", "").ifBlank { null }
                val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                val examples = mutableListOf<String>()
                val examplesArr = obj.optJSONArray("exampleAnswers")
                if (examplesArr != null) {
                    for (j in 0 until examplesArr.length()) {
                        examples.add(examplesArr.optString(j))
                    }
                }
                val evalObj = obj.optJSONObject("evaluation")
                val evaluation = if (evalObj != null) {
                    val suggestions = mutableListOf<String>()
                    val suggArr = evalObj.optJSONArray("improvementSuggestions")
                    if (suggArr != null) {
                        for (k in 0 until suggArr.length()) {
                            val s = suggArr.optString(k)
                            if (s.isNotBlank()) suggestions.add(s)
                        }
                    }
                    val savedCorrected = evalObj.optString("correctedSentence", "").ifBlank { null }
                    val savedHasMistake = evalObj.optBoolean("hasGrammarMistake", savedCorrected != null)
                    val savedExplanation = evalObj.optString("grammarExplanation", "").ifBlank { null }
                    SpeakingEvaluation(
                        spokenText = evalObj.optString("spokenText", text),
                        overallScore = evalObj.optInt("overallScore", 80),
                        pronunciationScore = evalObj.optInt("pronunciationScore", 80),
                        fluencyScore = evalObj.optInt("fluencyScore", 80),
                        grammarScore = evalObj.optInt("grammarScore", 80),
                        vocabularyScore = evalObj.optInt("vocabularyScore", 80),
                        feedback = evalObj.optString("feedback", ""),
                        suggestedImprovement = evalObj.optString("suggestedImprovement", ""),
                        isAiEvaluated = evalObj.optBoolean("isAiEvaluated", true),
                        aiModelUsed = evalObj.optString("aiModelUsed", ""),
                        aiCoachResponse = evalObj.optString("aiCoachResponse", ""),
                        cefrLevel = evalObj.optString("cefrLevel", "B1"),
                        followUpQuestion = evalObj.optString("followUpQuestion", "").ifBlank { null },
                        correctedSentence = savedCorrected,
                        naturalExpression = evalObj.optString("naturalExpression", "").ifBlank { null },
                        isSessionSummary = evalObj.optBoolean("isSessionSummary", false),
                        improvementSuggestions = suggestions,
                        hasGrammarMistake = savedHasMistake,
                        grammarExplanation = savedExplanation
                    )
                } else null

                list.add(
                    NovaChatMessage(
                        id = id,
                        isNova = isNova,
                        text = text,
                        audioPrompt = audioPrompt,
                        isQuestion = isQuestion,
                        questionNumber = questionNumber,
                        evaluation = evaluation,
                        hint = hint,
                        exampleAnswers = examples,
                        attachmentLabel = attachmentLabel,
                        timestamp = timestamp
                    )
                )
            }
            if (list.isNotEmpty()) list else null
        } catch (_: Exception) {
            null
        }
    }

    fun clearNovaSession(studentId: String, topicId: String) {
        val key = "nova_session_${studentId.trim()}_${topicId.trim()}"
        prefs.edit().remove(key).apply()
    }

    fun clearNovaSessionsForTopic(topicId: String) {
        val suffix = "_${topicId.trim()}"
        val matchingKeys = prefs.all.keys.filter { it.startsWith("nova_session_") && it.endsWith(suffix) }
        if (matchingKeys.isNotEmpty()) {
            val editor = prefs.edit()
            matchingKeys.forEach { editor.remove(it) }
            editor.apply()
        }
    }

    fun clearNovaSessionsForStudent(studentId: String, studentEmail: String = "") {
        val prefixes = buildSet {
            val cleanId = studentId.trim()
            if (cleanId.isNotEmpty()) {
                add("nova_session_${cleanId}_")
                add("nova_gemini_history_index_$cleanId")
                add("nova_gemini_active_id_$cleanId")
            }
            val cleanEmail = studentEmail.trim().lowercase()
            if (cleanEmail.isNotEmpty()) {
                add("nova_session_${cleanEmail}_")
                add("nova_gemini_history_index_$cleanEmail")
                add("nova_gemini_active_id_$cleanEmail")
            }
            if (cleanId == "std_001") {
                add("nova_session_default_student_")
                add("nova_gemini_history_index_default_student")
                add("nova_gemini_active_id_default_student")
            }
        }
        val matchingKeys = prefs.all.keys.filter { key ->
            prefixes.any { prefix -> key.startsWith(prefix) }
        }
        if (matchingKeys.isNotEmpty()) {
            val editor = prefs.edit()
            matchingKeys.forEach { editor.remove(it) }
            editor.apply()
        }
    }

    fun saveNovaGeminiHistoryIndex(studentId: String, sessions: List<NovaGeminiChatSession>) {
        try {
            val key = "nova_gemini_history_index_${studentId.trim()}"
            val arr = JSONArray()
            sessions.take(40).forEach { s ->
                val obj = JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("mode", s.mode)
                    put("previewText", s.previewText)
                    put("messageCount", s.messageCount)
                    put("updatedAt", s.updatedAt)
                }
                arr.put(obj)
            }
            prefs.edit().putString(key, arr.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getNovaGeminiHistoryIndex(studentId: String): List<NovaGeminiChatSession> {
        return try {
            val key = "nova_gemini_history_index_${studentId.trim()}"
            val raw = prefs.getString(key, null) ?: return emptyList()
            val arr = JSONArray(raw)
            val list = mutableListOf<NovaGeminiChatSession>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                if (id.isNotBlank()) {
                    list.add(
                        NovaGeminiChatSession(
                            id = id,
                            title = obj.optString("title", "Nova AI Chat"),
                            mode = obj.optString("mode", "General AI"),
                            previewText = obj.optString("previewText", ""),
                            messageCount = obj.optInt("messageCount", 0),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            list.sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getActiveNovaGeminiSessionId(studentId: String): String? {
        return prefs.getString("nova_gemini_active_id_${studentId.trim()}", null)?.takeIf { it.isNotBlank() }
    }

    fun setActiveNovaGeminiSessionId(studentId: String, sessionId: String) {
        prefs.edit().putString("nova_gemini_active_id_${studentId.trim()}", sessionId).apply()
    }

    fun deleteNovaGeminiChatSession(studentId: String, sessionId: String) {
        clearNovaSession(studentId, "nova_gemini_chat_$sessionId")
        val remaining = getNovaGeminiHistoryIndex(studentId).filterNot { it.id == sessionId }
        saveNovaGeminiHistoryIndex(studentId, remaining)
    }

    fun clearAllNovaGeminiHistory(studentId: String) {
        val existing = getNovaGeminiHistoryIndex(studentId)
        existing.forEach { session ->
            clearNovaSession(studentId, "nova_gemini_chat_${session.id}")
        }
        clearNovaSession(studentId, "nova_gemini_assistant_v1")
        prefs.edit()
            .remove("nova_gemini_history_index_${studentId.trim()}")
            .remove("nova_gemini_active_id_${studentId.trim()}")
            .apply()
    }

    fun getNovaGeminiLanguage(): String {
        return prefs.getString("nova_gemini_response_language", "Auto")?.takeIf { it.isNotBlank() } ?: "Auto"
    }

    fun setNovaGeminiLanguage(language: String) {
        prefs.edit().putString("nova_gemini_response_language", language.trim().ifBlank { "Auto" }).apply()
    }

    fun getNovaMilestoneTarget(): Int {
        return prefs.getInt(KEY_NOVA_MILESTONE_TARGET, 5)
    }

    fun setNovaMilestoneTarget(target: Int) {
        prefs.edit().putInt(KEY_NOVA_MILESTONE_TARGET, target.coerceIn(1, 30)).apply()
    }

    fun saveSupabaseConfig(url: String, anonKey: String) {
        prefs.edit()
            .putString(KEY_SUPABASE_URL, url.trim())
            .putString(KEY_SUPABASE_ANON_KEY, anonKey.trim())
            .apply()
    }

    fun getSupabaseUrl(): String? {
        return prefs.getString(KEY_SUPABASE_URL, null)?.takeIf { it.isNotBlank() }
    }

    fun getSupabaseAnonKey(): String? {
        return prefs.getString(KEY_SUPABASE_ANON_KEY, null)?.takeIf { it.isNotBlank() }
    }

    fun isDailyStreakBonusClaimedToday(studentId: String, todayDate: String): Boolean {
        val cleanId = studentId.trim().ifBlank { "default_student" }
        return prefs.getString("key_daily_streak_claimed_$cleanId", null) == todayDate
    }

    fun markDailyStreakBonusClaimedToday(studentId: String, todayDate: String) {
        val cleanId = studentId.trim().ifBlank { "default_student" }
        prefs.edit().putString("key_daily_streak_claimed_$cleanId", todayDate).apply()
    }

    fun clearDailyStreakBonusClaimed(studentId: String, studentEmail: String = "") {
        val editor = prefs.edit()
        val cleanId = studentId.trim().ifBlank { "default_student" }
        editor.remove("key_daily_streak_claimed_$cleanId")
        val cleanEmail = studentEmail.trim().lowercase()
        if (cleanEmail.isNotEmpty()) {
            editor.remove("key_daily_streak_claimed_$cleanEmail")
        }
        if (cleanId == "std_001") {
            editor.remove("key_daily_streak_claimed_default_student")
        }
        editor.apply()
    }

    fun addSuppressedDefaultSubmissionIds(ids: Set<String>) {
        if (ids.isEmpty()) return
        val existing = getSuppressedDefaultSubmissionIds().toMutableSet()
        existing.addAll(ids)
        val arr = JSONArray()
        existing.forEach { arr.put(it) }
        prefs.edit().putString(KEY_SUPPRESSED_DEFAULT_SUBMISSIONS, arr.toString()).commit()
    }

    fun getSuppressedDefaultSubmissionIds(): Set<String> {
        val raw = prefs.getString(KEY_SUPPRESSED_DEFAULT_SUBMISSIONS, null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            val result = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i, "").trim()
                if (id.isNotEmpty()) result.add(id)
            }
            result
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun markStudentPendingPanelReset(studentId: String, email: String = "") {
        val tokens = getPendingResetTokens().toMutableSet()
        val cleanId = studentId.trim()
        if (cleanId.isNotEmpty()) tokens.add(cleanId)
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isNotEmpty()) tokens.add(cleanEmail)
        savePendingResetTokens(tokens)
    }

    fun consumeStudentPendingPanelReset(studentId: String, email: String = ""): Boolean {
        val tokens = getPendingResetTokens().toMutableSet()
        if (tokens.isEmpty()) return false
        val cleanId = studentId.trim()
        val cleanEmail = email.trim().lowercase()
        val matched = (cleanId.isNotEmpty() && tokens.remove(cleanId)) or
            (cleanEmail.isNotEmpty() && tokens.remove(cleanEmail))
        if (matched) {
            savePendingResetTokens(tokens)
        }
        return matched
    }

    private fun getPendingResetTokens(): Set<String> {
        val raw = prefs.getString(KEY_PENDING_RESET_STUDENTS, null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            val result = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val token = arr.optString(i, "").trim()
                if (token.isNotEmpty()) result.add(token)
            }
            result
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun savePendingResetTokens(tokens: Set<String>) {
        val arr = JSONArray()
        tokens.forEach { arr.put(it) }
        prefs.edit().putString(KEY_PENDING_RESET_STUDENTS, arr.toString()).apply()
    }

    fun getNovaVoicePersona(): String {
        return prefs.getString(KEY_NOVA_VOICE_PERSONA, "ANANYA") ?: "ANANYA"
    }

    fun setNovaVoicePersona(personaId: String) {
        prefs.edit().putString(KEY_NOVA_VOICE_PERSONA, personaId).apply()
    }

    fun getStudentVoicePersona(studentId: String): String {
        val cleanId = studentId.trim()
        if (cleanId.isBlank()) return "ANANYA"
        return prefs.getString("$KEY_STUDENT_VOICE_PERSONA_PREFIX$cleanId", "ANANYA") ?: "ANANYA"
    }

    fun setStudentVoicePersona(studentId: String, personaId: String) {
        val cleanId = studentId.trim()
        if (cleanId.isNotBlank()) {
            prefs.edit().putString("$KEY_STUDENT_VOICE_PERSONA_PREFIX$cleanId", personaId).apply()
        }
    }

    fun getStudentAvatarId(studentId: String): String? {
        val cleanId = studentId.trim()
        if (cleanId.isBlank()) return null
        return prefs.getString("$KEY_STUDENT_AVATAR_PREFIX$cleanId", null)?.takeIf { it.isNotBlank() }
    }

    fun setStudentAvatarId(studentId: String, avatarId: String) {
        val cleanId = studentId.trim()
        val cleanAvatar = avatarId.trim()
        if (cleanId.isNotBlank() && cleanAvatar.isNotBlank()) {
            prefs.edit().putString("$KEY_STUDENT_AVATAR_PREFIX$cleanId", cleanAvatar).apply()
        }
    }

    fun getUnlockedStudentAvatars(studentId: String): Set<String> {
        val cleanId = studentId.trim()
        if (cleanId.isBlank()) return emptySet()
        return prefs.getStringSet("$KEY_STUDENT_UNLOCKED_AVATARS_PREFIX$cleanId", emptySet())
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()
    }

    fun addUnlockedStudentAvatar(studentId: String, avatarId: String) {
        val cleanId = studentId.trim()
        val cleanAvatar = avatarId.trim()
        if (cleanId.isBlank() || cleanAvatar.isBlank()) return
        val updated = getUnlockedStudentAvatars(cleanId).toMutableSet()
        if (updated.add(cleanAvatar)) {
            prefs.edit().putStringSet("$KEY_STUDENT_UNLOCKED_AVATARS_PREFIX$cleanId", updated).apply()
        }
    }

    fun getAllStudentAvatarIds(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(KEY_STUDENT_AVATAR_PREFIX)) {
                val studentId = key.removePrefix(KEY_STUDENT_AVATAR_PREFIX).trim()
                val avatarId = (value as? String)?.trim().orEmpty()
                if (studentId.isNotBlank() && avatarId.isNotBlank()) {
                    result[studentId] = avatarId
                }
            }
        }
        return result
    }

    fun isCloudHumanVoiceEnabled(): Boolean {
        return prefs.getBoolean(KEY_CLOUD_HUMAN_VOICE, true)
    }

    fun setCloudHumanVoiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CLOUD_HUMAN_VOICE, enabled).apply()
    }

    fun getNovaVoiceSpeedPreset(): String {
        return prefs.getString(KEY_NOVA_VOICE_SPEED, "NATURAL") ?: "NATURAL"
    }

    fun setNovaVoiceSpeedPreset(speedId: String) {
        prefs.edit().putString(KEY_NOVA_VOICE_SPEED, speedId).apply()
    }

    // =========================================================================
    // PENDING CLOUD GAME SYNC QUEUE (Retry queue if offline / transient DB error)
    // =========================================================================

    fun enqueuePendingGameChallengeSyncs(challenges: List<SupabaseGameChallenge>) {
        if (challenges.isEmpty()) return
        try {
            val existingById = LinkedHashMap<String, SupabaseGameChallenge>()
            getPendingGameChallengeSyncs().forEach { existingById[it.id] = it }
            challenges.forEach { ch ->
                if (ch.id.isNotBlank()) {
                    existingById[ch.id] = ch
                }
            }
            savePendingGameChallengeSyncsList(existingById.values.toList())
        } catch (_: Exception) {}
    }

    fun removePendingGameChallengeSyncIds(ids: Set<String>) {
        if (ids.isEmpty()) return
        try {
            val remaining = getPendingGameChallengeSyncs().filterNot { it.id in ids }
            savePendingGameChallengeSyncsList(remaining)
        } catch (_: Exception) {}
    }

    fun getPendingGameChallengeSyncs(): List<SupabaseGameChallenge> {
        val raw = prefs.getString(KEY_PENDING_GAME_CHALLENGE_SYNCS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<SupabaseGameChallenge>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                if (id.isNotBlank()) {
                    val optArr = obj.optJSONArray("options")
                    val opts = mutableListOf<String>()
                    if (optArr != null) {
                        for (j in 0 until optArr.length()) {
                            opts.add(optArr.optString(j, ""))
                        }
                    }
                    list.add(
                        SupabaseGameChallenge(
                            id = id,
                            type = obj.optString("type", ""),
                            titleOrWord = obj.optString("titleOrWord", ""),
                            hintOrMeaning = obj.optString("hintOrMeaning", ""),
                            category = obj.optString("category", "General"),
                            options = opts,
                            correctIndex = obj.optInt("correctIndex", 0),
                            extraData = obj.optString("extraData", ""),
                            createdBy = obj.optString("createdBy", "Faculty")
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun savePendingGameChallengeSyncsList(list: List<SupabaseGameChallenge>) {
        val arr = JSONArray()
        list.forEach { ch ->
            val obj = JSONObject().apply {
                put("id", ch.id)
                put("type", ch.type)
                put("titleOrWord", ch.titleOrWord)
                put("hintOrMeaning", ch.hintOrMeaning)
                put("category", ch.category)
                val optArr = JSONArray()
                ch.options.forEach { optArr.put(it) }
                put("options", optArr)
                put("correctIndex", ch.correctIndex)
                put("extraData", ch.extraData)
                put("createdBy", ch.createdBy)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_PENDING_GAME_CHALLENGE_SYNCS, arr.toString()).apply()
    }

    // =========================================================================
    // PENDING CLOUD VOCABULARY SYNC QUEUE (Retry queue for Assamese word uploads)
    // =========================================================================

    fun enqueuePendingVocabularySyncs(words: List<VocabularyWord>) {
        if (words.isEmpty()) return
        try {
            val existingById = LinkedHashMap<String, VocabularyWord>()
            getPendingVocabularySyncs().forEach { existingById[it.id] = it }
            words.forEach { w ->
                if (w.id.isNotBlank() && w.word.isNotBlank()) {
                    existingById[w.id] = w
                }
            }
            savePendingVocabularySyncsList(existingById.values.toList())
        } catch (_: Exception) {}
    }

    fun removePendingVocabularySyncIds(ids: Set<String>) {
        if (ids.isEmpty()) return
        try {
            val remaining = getPendingVocabularySyncs().filterNot { it.id in ids }
            savePendingVocabularySyncsList(remaining)
        } catch (_: Exception) {}
    }

    fun getPendingVocabularySyncs(): List<VocabularyWord> {
        val raw = prefs.getString(KEY_PENDING_VOCAB_SYNCS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<VocabularyWord>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val word = obj.optString("word", "").trim()
                if (id.isNotBlank() && word.isNotBlank()) {
                    list.add(
                        VocabularyWord(
                            id = id,
                            word = word,
                            phonetic = obj.optString("phonetic", ""),
                            partOfSpeech = obj.optString("partOfSpeech", "noun"),
                            meaning = obj.optString("meaning", ""),
                            exampleSentence = obj.optString("exampleSentence", ""),
                            category = obj.optString("category", "General"),
                            isFavorite = obj.optBoolean("isFavorite", false),
                            isMastered = obj.optBoolean("isMastered", false),
                            assameseMeaning = obj.optString("assameseMeaning", ""),
                            assameseTransliteration = obj.optString("assameseTransliteration", ""),
                            syllables = obj.optString("syllables", ""),
                            coachingTip = obj.optString("coachingTip", ""),
                            addedByTeacher = obj.optString("addedByTeacher", "Faculty Instructor")
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun savePendingVocabularySyncsList(words: List<VocabularyWord>) {
        val array = JSONArray()
        words.forEach { w ->
            val obj = JSONObject().apply {
                put("id", w.id)
                put("word", w.word)
                put("phonetic", w.phonetic)
                put("partOfSpeech", w.partOfSpeech)
                put("meaning", w.meaning)
                put("exampleSentence", w.exampleSentence)
                put("category", w.category)
                put("isFavorite", w.isFavorite)
                put("isMastered", w.isMastered)
                put("assameseMeaning", w.assameseMeaning)
                put("assameseTransliteration", w.assameseTransliteration)
                put("syllables", w.syllables)
                put("coachingTip", w.coachingTip)
                put("addedByTeacher", w.addedByTeacher)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_PENDING_VOCAB_SYNCS, array.toString()).apply()
    }

    // =========================================================================
    // CLOUD-SYNCED DELETION TOMBSTONES & OFFLINE RETRY QUEUE
    // =========================================================================

    fun getDeletedEntityTombstones(): Set<String> {
        return prefs.getStringSet(KEY_DELETED_ENTITY_TOMBSTONES, emptySet())
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()
    }

    fun addDeletedEntityTombstones(keys: Collection<String>) {
        val clean = keys.map { it.trim() }.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        val updated = getDeletedEntityTombstones().toMutableSet()
        updated.addAll(clean)
        prefs.edit().putStringSet(KEY_DELETED_ENTITY_TOMBSTONES, updated).apply()
    }

    fun removeDeletedEntityTombstones(keys: Collection<String>) {
        val clean = keys.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (clean.isEmpty()) return
        val updated = getDeletedEntityTombstones().toMutableSet()
        if (updated.removeAll(clean)) {
            prefs.edit().putStringSet(KEY_DELETED_ENTITY_TOMBSTONES, updated).apply()
        }
    }

    fun getPendingDeletedTombstones(): Set<String> {
        return prefs.getStringSet(KEY_PENDING_DELETED_TOMBSTONES, emptySet())
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()
    }

    fun enqueuePendingDeletedTombstones(keys: Collection<String>) {
        val clean = keys.map { it.trim() }.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        val updated = getPendingDeletedTombstones().toMutableSet()
        updated.addAll(clean)
        prefs.edit().putStringSet(KEY_PENDING_DELETED_TOMBSTONES, updated).apply()
    }

    fun removePendingDeletedTombstones(keys: Collection<String>) {
        val clean = keys.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (clean.isEmpty()) return
        val updated = getPendingDeletedTombstones().toMutableSet()
        if (updated.removeAll(clean)) {
            prefs.edit().putStringSet(KEY_PENDING_DELETED_TOMBSTONES, updated).apply()
        }
    }

    // =========================================================================
    // PENDING STUDENT & TEACHER ACCOUNT SYNC QUEUES
    // =========================================================================

    fun enqueuePendingStudentSync(item: PendingStudentSync) {
        if (item.id.isBlank() || item.email.isBlank()) return
        try {
            val map = LinkedHashMap<String, PendingStudentSync>()
            getPendingStudentSyncs().forEach { map[it.id] = it }
            map[item.id] = item
            savePendingStudentSyncsList(map.values.toList())
        } catch (_: Exception) {}
    }

    fun removePendingStudentSyncId(id: String) {
        if (id.isBlank()) return
        try {
            savePendingStudentSyncsList(getPendingStudentSyncs().filterNot { it.id == id })
        } catch (_: Exception) {}
    }

    fun getPendingStudentSyncs(): List<PendingStudentSync> {
        val raw = prefs.getString(KEY_PENDING_STUDENT_SYNCS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<PendingStudentSync>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val email = obj.optString("email", "").trim()
                if (id.isNotBlank() && email.isNotBlank()) {
                    list.add(
                        PendingStudentSync(
                            id = id,
                            name = obj.optString("name", "Student"),
                            email = email,
                            batch = obj.optString("batch", AcademicClasses.DEFAULT_CLASS),
                            securityPin = obj.optString("securityPin", "1234"),
                            isActive = obj.optBoolean("isActive", true),
                            xpPoints = obj.optInt("xpPoints", 100),
                            coins = obj.optInt("coins", 50),
                            isUpdate = obj.optBoolean("isUpdate", false),
                            resetProgress = obj.optBoolean("resetProgress", false)
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun savePendingStudentSyncsList(items: List<PendingStudentSync>) {
        val arr = JSONArray()
        items.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("email", s.email)
                    put("batch", s.batch)
                    put("securityPin", s.securityPin)
                    put("isActive", s.isActive)
                    put("xpPoints", s.xpPoints)
                    put("coins", s.coins)
                    put("isUpdate", s.isUpdate)
                    put("resetProgress", s.resetProgress)
                }
            )
        }
        prefs.edit().putString(KEY_PENDING_STUDENT_SYNCS, arr.toString()).apply()
    }

    fun enqueuePendingTeacherSync(item: PendingTeacherSync) {
        if (item.id.isBlank() || item.email.isBlank()) return
        try {
            val map = LinkedHashMap<String, PendingTeacherSync>()
            getPendingTeacherSyncs().forEach { map[it.id] = it }
            map[item.id] = item
            savePendingTeacherSyncsList(map.values.toList())
        } catch (_: Exception) {}
    }

    fun removePendingTeacherSyncId(id: String) {
        if (id.isBlank()) return
        try {
            savePendingTeacherSyncsList(getPendingTeacherSyncs().filterNot { it.id == id })
        } catch (_: Exception) {}
    }

    fun getPendingTeacherSyncs(): List<PendingTeacherSync> {
        val raw = prefs.getString(KEY_PENDING_TEACHER_SYNCS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<PendingTeacherSync>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val email = obj.optString("email", "").trim()
                if (id.isNotBlank() && email.isNotBlank()) {
                    list.add(
                        PendingTeacherSync(
                            id = id,
                            name = obj.optString("name", "Faculty Instructor"),
                            email = email,
                            department = obj.optString("department", "Spoken English Dept"),
                            securityPin = obj.optString("securityPin", "7321"),
                            isActive = obj.optBoolean("isActive", true)
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun savePendingTeacherSyncsList(items: List<PendingTeacherSync>) {
        val arr = JSONArray()
        items.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("email", t.email)
                    put("department", t.department)
                    put("securityPin", t.securityPin)
                    put("isActive", t.isActive)
                }
            )
        }
        prefs.edit().putString(KEY_PENDING_TEACHER_SYNCS, arr.toString()).apply()
    }

    // =========================================================================
    // PENDING ADMIN CONTENT SYNC ID QUEUES (Assignments, Exams, Prompts, Drills)
    // =========================================================================

    fun enqueuePendingAssignmentSyncId(id: String) = enqueuePendingId(KEY_PENDING_ASSIGNMENT_SYNCS, id)
    fun removePendingAssignmentSyncId(id: String) = removePendingId(KEY_PENDING_ASSIGNMENT_SYNCS, id)
    fun getPendingAssignmentSyncIds(): Set<String> = getPendingIds(KEY_PENDING_ASSIGNMENT_SYNCS)

    fun enqueuePendingExamSyncId(id: String) = enqueuePendingId(KEY_PENDING_EXAM_SYNCS, id)
    fun removePendingExamSyncId(id: String) = removePendingId(KEY_PENDING_EXAM_SYNCS, id)
    fun getPendingExamSyncIds(): Set<String> = getPendingIds(KEY_PENDING_EXAM_SYNCS)

    fun enqueuePendingExamSubmissionSyncId(id: String) = enqueuePendingId(KEY_PENDING_EXAM_SUBMISSION_SYNCS, id)
    fun removePendingExamSubmissionSyncId(id: String) = removePendingId(KEY_PENDING_EXAM_SUBMISSION_SYNCS, id)
    fun getPendingExamSubmissionSyncIds(): Set<String> = getPendingIds(KEY_PENDING_EXAM_SUBMISSION_SYNCS)

    fun enqueuePendingSpeakingPromptSyncId(id: String) = enqueuePendingId(KEY_PENDING_SPEAKING_PROMPT_SYNCS, id)
    fun removePendingSpeakingPromptSyncId(id: String) = removePendingId(KEY_PENDING_SPEAKING_PROMPT_SYNCS, id)
    fun getPendingSpeakingPromptSyncIds(): Set<String> = getPendingIds(KEY_PENDING_SPEAKING_PROMPT_SYNCS)

    fun enqueuePendingDrillSyncId(id: String) = enqueuePendingId(KEY_PENDING_DRILL_SYNCS, id)
    fun removePendingDrillSyncId(id: String) = removePendingId(KEY_PENDING_DRILL_SYNCS, id)
    fun getPendingDrillSyncIds(): Set<String> = getPendingIds(KEY_PENDING_DRILL_SYNCS)

    fun enqueuePendingClassSync(className: String) = enqueuePendingId(KEY_PENDING_CLASS_SYNCS, className)
    fun removePendingClassSync(className: String) {
        val clean = className.trim()
        if (clean.isBlank()) return
        val updated = getPendingIds(KEY_PENDING_CLASS_SYNCS)
            .filterNot { it.equals(clean, ignoreCase = true) }
            .toSet()
        prefs.edit().putStringSet(KEY_PENDING_CLASS_SYNCS, updated).commit()
    }
    fun getPendingClassSyncs(): Set<String> = getPendingIds(KEY_PENDING_CLASS_SYNCS)

    private fun enqueuePendingId(key: String, id: String) {
        val clean = id.trim()
        if (clean.isBlank()) return
        val updated = getPendingIds(key).toMutableSet()
        updated.add(clean)
        prefs.edit().putStringSet(key, updated).commit()
    }

    private fun removePendingId(key: String, id: String) {
        val clean = id.trim()
        if (clean.isBlank()) return
        val updated = getPendingIds(key).toMutableSet()
        if (updated.remove(clean)) {
            prefs.edit().putStringSet(key, updated).commit()
        }
    }

    private fun getPendingIds(key: String): Set<String> {
        return prefs.getStringSet(key, emptySet())
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()
    }

    // -------------------------------------------------------------------------
    // Lightweight Cloud Sync Signature Cache (cuts Supabase REST egress >90%)
    // -------------------------------------------------------------------------

    fun getCloudTableSignature(tableKey: String): String? {
        return prefs.getString("cloud_sig_$tableKey", null)?.takeIf { it.isNotBlank() }
    }

    fun setCloudTableSignature(tableKey: String, signature: String) {
        prefs.edit().putString("cloud_sig_$tableKey", signature).apply()
    }

    fun clearCloudTableSignature(tableKey: String) {
        prefs.edit()
            .remove("cloud_sig_$tableKey")
            .remove("cloud_ts_$tableKey")
            .apply()
    }

    fun getCloudTableLastFetchMillis(tableKey: String): Long {
        return prefs.getLong("cloud_ts_$tableKey", 0L)
    }

    fun setCloudTableLastFetchMillis(tableKey: String, millis: Long) {
        prefs.edit().putLong("cloud_ts_$tableKey", millis).apply()
    }

    // -------------------------------------------------------------------------
    // Student Login Timestamp & Remote Force-Logout Tracking
    // -------------------------------------------------------------------------

    fun getStudentLoginMillis(studentId: String): Long {
        val clean = studentId.trim()
        if (clean.isBlank()) return 0L
        return prefs.getLong("$KEY_STUDENT_LOGIN_MILLIS_PREFIX$clean", 0L)
    }

    fun recordStudentLoginMillis(studentId: String, millis: Long = System.currentTimeMillis()) {
        val clean = studentId.trim()
        if (clean.isBlank()) return
        prefs.edit().putLong("$KEY_STUDENT_LOGIN_MILLIS_PREFIX$clean", millis).apply()
    }

    // -------------------------------------------------------------------------
    // Pending Class Transition Recap Snapshot (shown once after class change)
    // -------------------------------------------------------------------------

    fun savePendingClassRecap(recap: ClassTransitionRecap) {
        val cleanId = recap.studentId.trim()
        if (cleanId.isBlank()) return
        try {
            val json = JSONObject().apply {
                put("studentId", cleanId)
                put("studentName", recap.studentName)
                put("previousClass", recap.previousClass)
                put("newClass", recap.newClass)
                put("xpPoints", recap.xpPoints)
                put("coins", recap.coins)
                put("streakDays", recap.streakDays)
                put("speakingScore", recap.speakingScore)
                put("pronunciationScore", recap.pronunciationScore)
                put("fluencyScore", recap.fluencyScore)
                put("grammarScore", recap.grammarScore)
                put("vocabularyScore", recap.vocabularyScore)
                put("examsCompleted", recap.examsCompleted)
                put("averageExamPercent", recap.averageExamPercent)
                put("vocabMastered", recap.vocabMastered)
                put("timestampMillis", recap.timestampMillis)
            }
            val jsonStr = json.toString()
            prefs.edit()
                .putString("$KEY_PENDING_CLASS_RECAP_PREFIX$cleanId", jsonStr)
                .putString("$KEY_LAST_CLASS_RECAP_PREFIX$cleanId", jsonStr)
                .apply()
        } catch (_: Exception) {}
    }

    fun getPendingClassRecap(studentId: String): ClassTransitionRecap? {
        return readClassRecapByKey(KEY_PENDING_CLASS_RECAP_PREFIX, studentId)
    }

    fun getLastClassRecap(studentId: String): ClassTransitionRecap? {
        return readClassRecapByKey(KEY_LAST_CLASS_RECAP_PREFIX, studentId)
            ?: readClassRecapByKey(KEY_PENDING_CLASS_RECAP_PREFIX, studentId)
    }

    private fun readClassRecapByKey(prefix: String, studentId: String): ClassTransitionRecap? {
        val cleanId = studentId.trim()
        if (cleanId.isBlank()) return null
        val raw = prefs.getString("$prefix$cleanId", null) ?: return null
        return try {
            val obj = JSONObject(raw)
            ClassTransitionRecap(
                studentId = obj.optString("studentId", cleanId),
                studentName = obj.optString("studentName", "Student"),
                previousClass = obj.optString("previousClass", ""),
                newClass = obj.optString("newClass", ""),
                xpPoints = obj.optInt("xpPoints", 0),
                coins = obj.optInt("coins", 0),
                streakDays = obj.optInt("streakDays", 0),
                speakingScore = obj.optInt("speakingScore", 0),
                pronunciationScore = obj.optInt("pronunciationScore", 0),
                fluencyScore = obj.optInt("fluencyScore", 0),
                grammarScore = obj.optInt("grammarScore", 0),
                vocabularyScore = obj.optInt("vocabularyScore", 0),
                examsCompleted = obj.optInt("examsCompleted", 0),
                averageExamPercent = obj.optInt("averageExamPercent", 0),
                vocabMastered = obj.optInt("vocabMastered", 0),
                timestampMillis = obj.optLong("timestampMillis", 0L)
            ).takeIf { it.previousClass.isNotBlank() && it.newClass.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun saveMaintenanceModeConfig(config: MaintenanceModeConfig) {
        try {
            val json = JSONObject().apply {
                put("enabled", config.enabled)
                put("message", config.message)
                put("subMessage", config.subMessage)
                put("estimatedTime", config.estimatedTime)
                put("updatedBy", config.updatedBy)
                put("updatedAtMillis", config.updatedAtMillis)
            }
            prefs.edit().putString(KEY_MAINTENANCE_MODE_CONFIG, json.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getMaintenanceModeConfig(): MaintenanceModeConfig {
        val raw = prefs.getString(KEY_MAINTENANCE_MODE_CONFIG, null) ?: return MaintenanceModeConfig()
        return try {
            val obj = JSONObject(raw)
            MaintenanceModeConfig(
                enabled = obj.optBoolean("enabled", false),
                message = obj.optString(
                    "message",
                    "Our app is currently under maintenance to bring you a better experience."
                ).ifBlank { "Our app is currently under maintenance to bring you a better experience." },
                subMessage = obj.optString("subMessage", "Please check back later.")
                    .ifBlank { "Please check back later." },
                estimatedTime = obj.optString("estimatedTime", "Soon").ifBlank { "Soon" },
                updatedBy = obj.optString("updatedBy", ""),
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
            )
        } catch (_: Exception) {
            MaintenanceModeConfig()
        }
    }

    fun clearPendingClassRecap(studentId: String) {
        val cleanId = studentId.trim()
        if (cleanId.isBlank()) return
        prefs.edit().remove("$KEY_PENDING_CLASS_RECAP_PREFIX$cleanId").apply()
    }

    data class GameRoundDeckState(
        val queue: List<String> = emptyList(),
        val seenInCycle: Set<String> = emptySet(),
        val lastRound: List<String> = emptyList()
    )

    private fun gameRoundDeckPrefKey(studentId: String, gameKey: String): String {
        val cleanStudent = studentId.trim().lowercase().ifBlank { "default" }
        val cleanGame = gameKey.trim().lowercase().replace(Regex("[^a-z0-9_\\-]"), "_")
        return "${KEY_GAME_ROUND_DECK_PREFIX}${cleanStudent}__${cleanGame}"
    }

    fun getGameRoundDeck(studentId: String, gameKey: String): GameRoundDeckState {
        val raw = prefs.getString(gameRoundDeckPrefKey(studentId, gameKey), null)
            ?: return GameRoundDeckState()
        return try {
            val obj = JSONObject(raw)
            fun readArray(name: String): List<String> {
                val arr = obj.optJSONArray(name) ?: return emptyList()
                val out = ArrayList<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotBlank()) out.add(v)
                }
                return out
            }
            GameRoundDeckState(
                queue = readArray("queue"),
                seenInCycle = readArray("seen").toSet(),
                lastRound = readArray("last")
            )
        } catch (_: Exception) {
            GameRoundDeckState()
        }
    }

    fun saveGameRoundDeck(studentId: String, gameKey: String, state: GameRoundDeckState) {
        try {
            val obj = JSONObject().apply {
                put("queue", JSONArray(state.queue))
                put("seen", JSONArray(state.seenInCycle.toList()))
                put("last", JSONArray(state.lastRound))
            }
            prefs.edit().putString(gameRoundDeckPrefKey(studentId, gameKey), obj.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun pendingStudentXpKey(studentId: String): String {
        return "key_pending_student_xp_${studentId.trim().lowercase()}"
    }

    fun setPendingStudentXpPush(studentId: String, xpPoints: Int?) {
        val cleanId = studentId.trim()
        if (cleanId.isBlank()) return
        val key = pendingStudentXpKey(cleanId)
        val editor = prefs.edit()
        if (xpPoints == null) {
            editor.remove(key)
        } else {
            editor.putInt(key, xpPoints.coerceAtLeast(0))
        }
        editor.apply()
    }

    fun getPendingStudentXpPush(studentId: String): Int? {
        val cleanId = studentId.trim()
        if (cleanId.isBlank()) return null
        val key = pendingStudentXpKey(cleanId)
        return if (prefs.contains(key)) prefs.getInt(key, 0).coerceAtLeast(0) else null
    }

    // --- Engagement Suite Persistence (0 Extra Cloud Egress) ---

    private fun dailyMissionKey(studentId: String): String =
        "key_daily_missions_${studentId.trim().lowercase().ifBlank { "default" }}"

    fun getDailyMissionState(studentId: String, todayDate: String): com.example.data.model.DailyMissionState {
        val raw = prefs.getString(dailyMissionKey(studentId), null)
            ?: return com.example.data.model.DailyMissionState(date = todayDate)
        return try {
            val obj = JSONObject(raw)
            val savedDate = obj.optString("date", "")
            if (savedDate != todayDate) {
                com.example.data.model.DailyMissionState(date = todayDate)
            } else {
                val claimedArr = obj.optJSONArray("claimed") ?: JSONArray()
                val claimed = mutableSetOf<String>()
                for (i in 0 until claimedArr.length()) {
                    val v = claimedArr.optString(i, "").trim()
                    if (v.isNotBlank()) claimed.add(v)
                }
                com.example.data.model.DailyMissionState(
                    date = todayDate,
                    battleWins = obj.optInt("battleWins", 0).coerceAtLeast(0),
                    gameRounds = obj.optInt("gameRounds", 0).coerceAtLeast(0),
                    speakingTurns = obj.optInt("speakingTurns", 0).coerceAtLeast(0),
                    claimedMissionIds = claimed,
                    chestClaimed = obj.optBoolean("chestClaimed", false)
                )
            }
        } catch (_: Exception) {
            com.example.data.model.DailyMissionState(date = todayDate)
        }
    }

    fun saveDailyMissionState(studentId: String, state: com.example.data.model.DailyMissionState) {
        try {
            val obj = JSONObject().apply {
                put("date", state.date)
                put("battleWins", state.battleWins.coerceAtLeast(0))
                put("gameRounds", state.gameRounds.coerceAtLeast(0))
                put("speakingTurns", state.speakingTurns.coerceAtLeast(0))
                put("claimed", JSONArray(state.claimedMissionIds.toList()))
                put("chestClaimed", state.chestClaimed)
            }
            prefs.edit().putString(dailyMissionKey(studentId), obj.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun streakFreezeKey(studentId: String): String =
        "key_streak_freezes_${studentId.trim().lowercase().ifBlank { "default" }}"

    fun getStreakFreezes(studentId: String): Int =
        prefs.getInt(streakFreezeKey(studentId), 0).coerceAtLeast(0)

    fun setStreakFreezes(studentId: String, count: Int) {
        prefs.edit().putInt(streakFreezeKey(studentId), count.coerceAtLeast(0)).apply()
    }

    private fun wordOfDayClaimKey(studentId: String): String =
        "key_word_of_day_claimed_${studentId.trim().lowercase().ifBlank { "default" }}"

    fun isWordOfDayClaimedToday(studentId: String, todayDate: String): Boolean =
        prefs.getString(wordOfDayClaimKey(studentId), "") == todayDate

    fun markWordOfDayClaimedToday(studentId: String, todayDate: String) {
        prefs.edit().putString(wordOfDayClaimKey(studentId), todayDate).apply()
    }

    private fun latestKudosKey(studentId: String): String =
        "key_latest_kudos_${studentId.trim().lowercase().ifBlank { "default" }}"

    private fun dismissedKudosKey(studentId: String): String =
        "key_dismissed_kudos_${studentId.trim().lowercase().ifBlank { "default" }}"

    fun getLatestKudos(studentId: String): com.example.data.model.TeacherKudos? {
        val raw = prefs.getString(latestKudosKey(studentId), null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val id = obj.optString("id", "").trim()
            val sticker = obj.optString("sticker", "").trim()
            if (id.isBlank() || sticker.isBlank()) null
            else com.example.data.model.TeacherKudos(
                id = id,
                studentId = obj.optString("studentId", studentId),
                studentName = obj.optString("studentName", ""),
                studentEmail = obj.optString("studentEmail", ""),
                sticker = sticker,
                emoji = obj.optString("emoji", "🌟"),
                message = obj.optString("message", ""),
                senderName = obj.optString("senderName", "Teacher"),
                createdAtMillis = obj.optLong("createdAtMillis", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveLatestKudos(studentId: String, kudos: com.example.data.model.TeacherKudos) {
        try {
            val obj = JSONObject().apply {
                put("id", kudos.id)
                put("studentId", kudos.studentId)
                put("studentName", kudos.studentName)
                put("studentEmail", kudos.studentEmail)
                put("sticker", kudos.sticker)
                put("emoji", kudos.emoji)
                put("message", kudos.message)
                put("senderName", kudos.senderName)
                put("createdAtMillis", kudos.createdAtMillis)
            }
            prefs.edit().putString(latestKudosKey(studentId), obj.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getDismissedKudosId(studentId: String): String =
        prefs.getString(dismissedKudosKey(studentId), "") ?: ""

    fun dismissKudos(studentId: String, kudosId: String) {
        prefs.edit().putString(dismissedKudosKey(studentId), kudosId.trim()).apply()
    }

    fun getTotalKudosReceived(studentId: String): Int {
        val key = "key_total_kudos_${studentId.trim().lowercase().ifBlank { "default" }}"
        return prefs.getInt(key, 0).coerceAtLeast(0)
    }

    fun recordKudosCountIfNew(studentId: String, kudosId: String) {
        val lastCountedKey = "key_last_counted_kudos_${studentId.trim().lowercase().ifBlank { "default" }}"
        val lastId = prefs.getString(lastCountedKey, "") ?: ""
        if (kudosId.isNotBlank() && kudosId != lastId) {
            val countKey = "key_total_kudos_${studentId.trim().lowercase().ifBlank { "default" }}"
            val next = prefs.getInt(countKey, 0) + 1
            prefs.edit()
                .putString(lastCountedKey, kudosId)
                .putInt(countKey, next)
                .apply()
        }
    }
}
