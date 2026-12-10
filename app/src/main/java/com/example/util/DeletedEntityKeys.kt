package com.example.util

import java.util.Locale

/**
 * Canonical tombstone key builder for cloud-synced permanent deletions.
 * Every deleted entity (both custom database rows and built-in default items)
 * is recorded with a deterministic key so reinstalls and cloud syncs never
 * resurrect deleted data.
 */
object DeletedEntityKeys {
    const val PREFIX_STUDENT = "STUDENT:"
    const val PREFIX_STUDENT_EMAIL = "STUDENT_EMAIL:"
    const val PREFIX_TEACHER = "TEACHER:"
    const val PREFIX_TEACHER_EMAIL = "TEACHER_EMAIL:"
    const val PREFIX_CHALLENGE = "CHALLENGE:"
    const val PREFIX_EXAM = "EXAM:"
    const val PREFIX_VOCAB = "VOCAB:"
    const val PREFIX_PROMPT = "PROMPT:"
    const val PREFIX_WEEK = "WEEK:"
    const val PREFIX_DRILL = "DRILL:"
    const val PREFIX_CLASS = "CLASS:"
    const val PREFIX_ML_CATEGORY = "ML_CAT:"
    const val PREFIX_ROLEPLAY = "ROLEPLAY:"
    const val PREFIX_ASSIGNMENT = "ASSIGNMENT:"

    fun student(id: String): String = "$PREFIX_STUDENT${id.trim()}"
    fun studentEmail(email: String): String = "$PREFIX_STUDENT_EMAIL${email.trim().lowercase(Locale.US)}"
    fun teacher(id: String): String = "$PREFIX_TEACHER${id.trim()}"
    fun teacherEmail(email: String): String = "$PREFIX_TEACHER_EMAIL${email.trim().lowercase(Locale.US)}"
    fun challenge(id: String): String = "$PREFIX_CHALLENGE${id.trim()}"
    fun exam(id: String): String = "$PREFIX_EXAM${id.trim()}"
    fun vocabulary(id: String): String = "$PREFIX_VOCAB${id.trim()}"
    fun speakingPrompt(id: String): String = "$PREFIX_PROMPT${id.trim()}"
    fun speakingWeek(weekNumber: Int): String = "$PREFIX_WEEK${weekNumber.coerceAtLeast(1)}"
    fun pronunciationDrill(id: String): String = "$PREFIX_DRILL${id.trim()}"
    fun academicClass(name: String): String = "$PREFIX_CLASS${name.trim().lowercase(Locale.US)}"
    fun missingLettersCategory(category: String): String = "$PREFIX_ML_CATEGORY${category.trim().lowercase(Locale.US)}"
    fun roleplay(id: String): String = "$PREFIX_ROLEPLAY${id.trim()}"
    fun assignment(id: String): String = "$PREFIX_ASSIGNMENT${id.trim()}"
}
