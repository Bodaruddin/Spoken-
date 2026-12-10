package com.example.util

import com.example.data.model.AdventureWorld
import com.example.data.model.AnnouncementItem
import com.example.data.model.Assignment
import com.example.data.model.Exam
import com.example.data.model.ExamSubmission
import com.example.data.model.StudentManagementInfo
import com.example.data.model.StudentSubmission
import com.example.data.model.User
import java.util.Locale
import kotlin.math.roundToInt

data class DashboardAlertItem(
    val title: String,
    val badge: String,
    val isWarning: Boolean = true
)

data class DashboardActivityItem(
    val title: String,
    val timestamp: String,
    val icon: String
)

data class DashboardMetricsInput(
    val students: List<StudentManagementInfo>,
    val teachers: List<User> = emptyList(),
    val submissions: List<StudentSubmission> = emptyList(),
    val exams: List<Exam> = emptyList(),
    val examSubmissions: List<ExamSubmission> = emptyList(),
    val assignments: List<Assignment> = emptyList(),
    val announcements: List<AnnouncementItem> = emptyList(),
    val wordMatchChallengesCount: Int = 0,
    val missingLettersChallengesCount: Int = 0,
    val sentenceBuilderChallengesCount: Int = 0,
    val listenChooseChallengesCount: Int = 0,
    val pronunciationBattleChallengesCount: Int = 0,
    val fastVocabularyChallengesCount: Int = 0,
    val grammarChallengesCount: Int = 0,
    val pictureVocabChallengesCount: Int = 0,
    val adventureWorlds: List<AdventureWorld> = emptyList(),
    val pronunciationDrillsCount: Int = 0,
    val speakingPromptsCount: Int = 0,
    val vocabularyWordsCount: Int = 0,
    val scopeFilter: String = SCOPE_ALL_CLASSES
) {
    companion object {
        const val SCOPE_ALL_CLASSES = "All Classes"
        const val SCOPE_ACTIVE_ONLY = "Active Only"
    }
}

data class DashboardMetricsSnapshot(
    val scopeLabel: String,
    val totalStudents: Int,
    val activeStudents: Int,
    val inactiveStudents: Int,
    val activeRatePercent: Int,
    val activeStreakStudents: Int,
    val distinctClassesCount: Int,
    val needsHelpStudentsCount: Int,
    val topFluencyStudentsCount: Int,
    val scoredStudentsCount: Int,
    val totalTeachers: Int,
    val activeTeachers: Int,
    val inactiveTeachers: Int,
    val totalExams: Int,
    val pendingWrittenExamsCount: Int,
    val totalAssignments: Int,
    val totalVoiceSubmissions: Int,
    val pendingVoiceSubmissions: Int,
    val gradedVoiceSubmissions: Int,
    val avgSpeakingScore: Double,
    val avgFluencyScore: Double,
    val avgPronunciationScore: Double,
    val avgGrammarScore: Double,
    val avgSpeakingScoreFormatted: String,
    val avgFluencyScoreFormatted: String,
    val totalArcadeChallenges: Int,
    val activeGameModesCount: Int,
    val totalAdventureMissions: Int,
    val totalPracticeDrills: Int,
    val activePracticeCategoriesCount: Int,
    val totalPronunciationDrills: Int,
    val totalSpeakingPrompts: Int,
    val totalVoicePracticeMinutes: Int,
    val voicePracticeFormatted: String,
    val cohortAlerts: List<DashboardAlertItem>,
    val recentActivities: List<DashboardActivityItem>
)

object DashboardMetricsCalculator {

    fun calculate(input: DashboardMetricsInput): DashboardMetricsSnapshot {
        val cleanScope = input.scopeFilter.trim().ifBlank { DashboardMetricsInput.SCOPE_ALL_CLASSES }
        val scopedStudents = when {
            cleanScope.equals(DashboardMetricsInput.SCOPE_ALL_CLASSES, ignoreCase = true) -> input.students
            cleanScope.equals(DashboardMetricsInput.SCOPE_ACTIVE_ONLY, ignoreCase = true) -> input.students.filter { it.isActive }
            else -> input.students.filter { it.batch.trim().equals(cleanScope, ignoreCase = true) }
        }

        val scopedStudentNames = scopedStudents.map { it.name.trim().lowercase(Locale.US) }.toSet()
        val isAllScope = cleanScope.equals(DashboardMetricsInput.SCOPE_ALL_CLASSES, ignoreCase = true)

        val scopedSubmissions = if (isAllScope) {
            input.submissions
        } else {
            input.submissions.filter { it.studentName.trim().lowercase(Locale.US) in scopedStudentNames }
        }

        val scopedExamSubmissions = if (isAllScope) {
            input.examSubmissions
        } else {
            input.examSubmissions.filter { sub ->
                sub.studentName.trim().lowercase(Locale.US) in scopedStudentNames ||
                    sub.studentClass.trim().equals(cleanScope, ignoreCase = true)
            }
        }

        val totalStudents = scopedStudents.size
        val activeStudents = scopedStudents.count { it.isActive }
        val inactiveStudents = (totalStudents - activeStudents).coerceAtLeast(0)
        val activeRatePercent = if (totalStudents > 0) ((activeStudents * 100.0) / totalStudents).roundToInt() else 0
        val activeStreakStudents = scopedStudents.count { it.streakDays > 0 }
        val distinctClassesCount = scopedStudents
            .map { it.batch.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .size

        val scoredStudents = scopedStudents.filter {
            it.speakingScore > 0 || it.fluencyScore > 0 || it.pronunciationScore > 0
        }
        val scoredStudentsCount = scoredStudents.size
        val avgSpeaking = if (scoredStudents.isNotEmpty()) {
            scoredStudents.map { it.speakingScore.coerceIn(0, 100) }.average()
        } else {
            0.0
        }
        val avgFluency = if (scoredStudents.isNotEmpty()) {
            scoredStudents.map { it.fluencyScore.coerceIn(0, 100) }.average()
        } else {
            0.0
        }
        val avgPronunciation = if (scoredStudents.isNotEmpty()) {
            scoredStudents.map { it.pronunciationScore.coerceIn(0, 100) }.average()
        } else {
            0.0
        }
        val avgGrammar = if (scoredStudents.isNotEmpty()) {
            scoredStudents.map { it.grammarScore.coerceIn(0, 100) }.average()
        } else {
            0.0
        }

        val needsHelpCount = scoredStudents.count { it.speakingScore < 80 }
        val topFluencyCount = scoredStudents.count { it.fluencyScore >= 85 || it.speakingScore >= 85 }

        val totalTeachers = input.teachers.size
        val activeTeachers = input.teachers.count { it.isActive }
        val inactiveTeachers = (totalTeachers - activeTeachers).coerceAtLeast(0)

        val totalVoiceSubmissions = scopedSubmissions.size
        val pendingVoiceSubmissions = scopedSubmissions.count { it.status.equals("PENDING", ignoreCase = true) }
        val gradedVoiceSubmissions = scopedSubmissions.count { it.status.equals("GRADED", ignoreCase = true) }

        val pendingWrittenExams = scopedExamSubmissions.count {
            it.gradingStatus.equals("PENDING_REVIEW", ignoreCase = true)
        }

        val totalAdventureMissions = input.adventureWorlds.sumOf { world ->
            world.levels.sumOf { level -> level.missions.size }
        }

        val modeCounts = listOf(
            input.wordMatchChallengesCount.coerceAtLeast(0),
            input.missingLettersChallengesCount.coerceAtLeast(0),
            input.sentenceBuilderChallengesCount.coerceAtLeast(0),
            input.listenChooseChallengesCount.coerceAtLeast(0),
            input.pronunciationBattleChallengesCount.coerceAtLeast(0),
            input.fastVocabularyChallengesCount.coerceAtLeast(0),
            input.grammarChallengesCount.coerceAtLeast(0),
            input.pictureVocabChallengesCount.coerceAtLeast(0),
            totalAdventureMissions.coerceAtLeast(0)
        )
        val totalArcadeChallenges = modeCounts.sum()
        val activeGameModesCount = modeCounts.count { it > 0 }

        val cleanDrills = input.pronunciationDrillsCount.coerceAtLeast(0)
        val cleanPrompts = input.speakingPromptsCount.coerceAtLeast(0)
        val totalPracticeDrills = totalArcadeChallenges + cleanDrills + cleanPrompts
        val activePracticeCategoriesCount = activeGameModesCount +
            (if (cleanDrills > 0) 1 else 0) +
            (if (cleanPrompts > 0) 1 else 0)

        val studentPracticeMinutes = scopedStudents.sumOf { (it.xpPoints.coerceAtLeast(0)) / 10 }
        val submissionAudioMinutes = (scopedSubmissions.sumOf { it.audioDurationSeconds.coerceAtLeast(0) } + 30) / 60
        val examPracticeMinutes = (scopedExamSubmissions.sumOf { it.timeTakenSeconds.coerceAtLeast(0) } + 30) / 60
        val totalVoicePracticeMinutes = studentPracticeMinutes + submissionAudioMinutes + examPracticeMinutes

        val alerts = buildCohortAlerts(
            scopedStudents = scopedStudents,
            scoredStudents = scoredStudents,
            avgPronunciation = avgPronunciation,
            avgGrammar = avgGrammar,
            avgFluency = avgFluency,
            pendingVoiceSubmissions = pendingVoiceSubmissions,
            pendingWrittenExams = pendingWrittenExams,
            inactiveStudents = inactiveStudents
        )

        val activities = buildRecentActivities(
            scopedStudents = scopedStudents,
            scopedSubmissions = scopedSubmissions,
            scopedExamSubmissions = scopedExamSubmissions,
            announcements = input.announcements,
            totalArcadeChallenges = totalArcadeChallenges,
            activeGameModesCount = activeGameModesCount
        )

        return DashboardMetricsSnapshot(
            scopeLabel = cleanScope,
            totalStudents = totalStudents,
            activeStudents = activeStudents,
            inactiveStudents = inactiveStudents,
            activeRatePercent = activeRatePercent,
            activeStreakStudents = activeStreakStudents,
            distinctClassesCount = distinctClassesCount,
            needsHelpStudentsCount = needsHelpCount,
            topFluencyStudentsCount = topFluencyCount,
            scoredStudentsCount = scoredStudentsCount,
            totalTeachers = totalTeachers,
            activeTeachers = activeTeachers,
            inactiveTeachers = inactiveTeachers,
            totalExams = input.exams.size,
            pendingWrittenExamsCount = pendingWrittenExams,
            totalAssignments = input.assignments.size,
            totalVoiceSubmissions = totalVoiceSubmissions,
            pendingVoiceSubmissions = pendingVoiceSubmissions,
            gradedVoiceSubmissions = gradedVoiceSubmissions,
            avgSpeakingScore = avgSpeaking,
            avgFluencyScore = avgFluency,
            avgPronunciationScore = avgPronunciation,
            avgGrammarScore = avgGrammar,
            avgSpeakingScoreFormatted = formatScorePercent(avgSpeaking, scoredStudentsCount),
            avgFluencyScoreFormatted = formatScorePercent(avgFluency, scoredStudentsCount),
            totalArcadeChallenges = totalArcadeChallenges,
            activeGameModesCount = activeGameModesCount,
            totalAdventureMissions = totalAdventureMissions,
            totalPracticeDrills = totalPracticeDrills,
            activePracticeCategoriesCount = activePracticeCategoriesCount,
            totalPronunciationDrills = cleanDrills,
            totalSpeakingPrompts = cleanPrompts,
            totalVoicePracticeMinutes = totalVoicePracticeMinutes,
            voicePracticeFormatted = formatPracticeDuration(totalVoicePracticeMinutes),
            cohortAlerts = alerts,
            recentActivities = activities
        )
    }

    fun formatScorePercent(average: Double, scoredCount: Int): String {
        if (scoredCount <= 0) return "0%"
        return String.format(Locale.US, "%.1f%%", average)
    }

    fun formatPracticeDuration(totalMinutes: Int): String {
        val safeMinutes = totalMinutes.coerceAtLeast(0)
        return when {
            safeMinutes < 60 -> "${safeMinutes}m"
            safeMinutes < 600 -> String.format(Locale.US, "%.1fh", safeMinutes / 60.0)
            else -> String.format(Locale.US, "%,dh", safeMinutes / 60)
        }
    }

    private fun buildCohortAlerts(
        scopedStudents: List<StudentManagementInfo>,
        scoredStudents: List<StudentManagementInfo>,
        avgPronunciation: Double,
        avgGrammar: Double,
        avgFluency: Double,
        pendingVoiceSubmissions: Int,
        pendingWrittenExams: Int,
        inactiveStudents: Int
    ): List<DashboardAlertItem> {
        if (scopedStudents.isEmpty()) {
            return listOf(
                DashboardAlertItem(
                    title = "No enrolled students found in this cohort yet",
                    badge = "0 students",
                    isWarning = false
                )
            )
        }

        val alerts = mutableListOf<DashboardAlertItem>()

        val lowPron = scoredStudents.count { it.pronunciationScore < 80 }
        if (lowPron > 0) {
            alerts.add(
                DashboardAlertItem(
                    title = "Pronunciation below 80% (cohort avg ${avgPronunciation.roundToInt()}%)",
                    badge = "$lowPron ${if (lowPron == 1) "student needs" else "students need"} drill",
                    isWarning = true
                )
            )
        } else if (scoredStudents.isNotEmpty()) {
            alerts.add(
                DashboardAlertItem(
                    title = "Pronunciation accuracy on track across cohort",
                    badge = "Avg ${avgPronunciation.roundToInt()}%",
                    isWarning = false
                )
            )
        }

        val lowGrammar = scoredStudents.count { it.grammarScore < 80 }
        if (lowGrammar > 0) {
            alerts.add(
                DashboardAlertItem(
                    title = "Grammar accuracy below 80% (cohort avg ${avgGrammar.roundToInt()}%)",
                    badge = "$lowGrammar ${if (lowGrammar == 1) "student needs" else "students need"} review",
                    isWarning = true
                )
            )
        } else if (scoredStudents.isNotEmpty()) {
            alerts.add(
                DashboardAlertItem(
                    title = "Grammar accuracy meeting target benchmarks",
                    badge = "Avg ${avgGrammar.roundToInt()}%",
                    isWarning = false
                )
            )
        }

        val lowFluency = scoredStudents.count { it.fluencyScore < 80 }
        if (lowFluency > 0) {
            alerts.add(
                DashboardAlertItem(
                    title = "Speaking fluency below 80% (cohort avg ${avgFluency.roundToInt()}%)",
                    badge = "$lowFluency ${if (lowFluency == 1) "student needs" else "students need"} practice",
                    isWarning = true
                )
            )
        } else if (scoredStudents.isNotEmpty()) {
            alerts.add(
                DashboardAlertItem(
                    title = "Speaking fluency strong across active learners",
                    badge = "Avg ${avgFluency.roundToInt()}%",
                    isWarning = false
                )
            )
        }

        if (pendingVoiceSubmissions > 0 || pendingWrittenExams > 0) {
            val parts = buildList {
                if (pendingVoiceSubmissions > 0) add("$pendingVoiceSubmissions voice")
                if (pendingWrittenExams > 0) add("$pendingWrittenExams exam")
            }
            alerts.add(
                DashboardAlertItem(
                    title = "Student submissions awaiting faculty grading",
                    badge = "${parts.joinToString(" + ")} pending",
                    isWarning = true
                )
            )
        } else if (inactiveStudents > 0) {
            alerts.add(
                DashboardAlertItem(
                    title = "Inactive student accounts detected in cohort",
                    badge = "$inactiveStudents inactive",
                    isWarning = true
                )
            )
        }

        return alerts
    }

    private fun buildRecentActivities(
        scopedStudents: List<StudentManagementInfo>,
        scopedSubmissions: List<StudentSubmission>,
        scopedExamSubmissions: List<ExamSubmission>,
        announcements: List<AnnouncementItem>,
        totalArcadeChallenges: Int,
        activeGameModesCount: Int
    ): List<DashboardActivityItem> {
        val items = mutableListOf<DashboardActivityItem>()

        val topStudent = scopedStudents.maxByOrNull { it.xpPoints }
        if (topStudent != null) {
            items.add(
                DashboardActivityItem(
                    title = "${topStudent.name} (${topStudent.batch}) leads with ${topStudent.speakingScore}% speaking & ${topStudent.xpPoints} XP",
                    timestamp = "${topStudent.streakDays}d streak",
                    icon = "🎙️"
                )
            )
        }

        val latestVoice = scopedSubmissions.firstOrNull { it.status.equals("PENDING", ignoreCase = true) }
            ?: scopedSubmissions.firstOrNull()
        if (latestVoice != null) {
            val statusLabel = if (latestVoice.status.equals("GRADED", ignoreCase = true) && latestVoice.score != null) {
                "graded ${latestVoice.score}%"
            } else {
                "pending review"
            }
            items.add(
                DashboardActivityItem(
                    title = "${latestVoice.studentName} voice recording (${latestVoice.audioDurationSeconds}s) — $statusLabel",
                    timestamp = latestVoice.submittedDate,
                    icon = "✍️"
                )
            )
        }

        val latestExam = scopedExamSubmissions.firstOrNull()
        if (latestExam != null) {
            items.add(
                DashboardActivityItem(
                    title = "${latestExam.studentName} scored ${latestExam.percentage}% (${latestExam.displayGrade}) in ${latestExam.examTitle}",
                    timestamp = latestExam.completedAt,
                    icon = "🏆"
                )
            )
        }

        items.add(
            DashboardActivityItem(
                title = "$totalArcadeChallenges live challenges active across $activeGameModesCount game modes",
                timestamp = "Live Hub",
                icon = "🎮"
            )
        )

        if (items.size < 4) {
            announcements.firstOrNull()?.let { ann ->
                items.add(
                    DashboardActivityItem(
                        title = ann.title,
                        timestamp = ann.timestamp,
                        icon = "📢"
                    )
                )
            }
        }

        return items.take(4)
    }
}
