package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.model.ExamQuestion
import com.example.data.model.ExamQuestionType

data class ExamImportResult(
    val questions: List<ExamQuestion>,
    val mcqCount: Int,
    val longCount: Int,
    val skippedRows: Int,
    val fileName: String = ""
)

/**
 * Parses Excel (.xlsx) or CSV/TSV exam sheets into [ExamQuestion] items.
 * Supports both MCQ and Long Answer questions with flexible header names.
 */
object ExcelExamSheetParser {

    fun parseFromUri(
        context: Context,
        uri: Uri,
        fileName: String? = null
    ): ExamImportResult {
        val resolvedName = fileName?.trim().orEmpty().ifBlank {
            uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "exam_sheet.xlsx" } ?: "exam_sheet.xlsx"
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            SecurityUtils.readStreamBounded(stream, ExcelWordSheetParser.MAX_UPLOAD_BYTES)
        } ?: return ExamImportResult(emptyList(), 0, 0, 0, resolvedName)

        val isZipMagic = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())

        val table = if (resolvedName.endsWith(".xlsx", ignoreCase = true) || isZipMagic) {
            ExcelWordSheetParser.extractRawTableFromXlsxStream(bytes.inputStream())
        } else {
            parseRawTextToTable(bytes.toString(Charsets.UTF_8))
        }
        return mapTableToExamQuestions(table, resolvedName)
    }

    fun parseFromText(
        rawText: String,
        fileName: String = "pasted_sheet.csv"
    ): ExamImportResult {
        return mapTableToExamQuestions(parseRawTextToTable(rawText), fileName)
    }

    private fun parseRawTextToTable(rawText: String): List<List<String>> {
        val cleaned = rawText.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        for (line in cleaned.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val cells = ExcelWordSheetParser.splitDelimitedLine(trimmed)
                .map { it.removePrefix("\uFEFF").trim() }
            if (cells.any { it.isNotBlank() }) {
                rows.add(cells)
            }
        }
        return rows
    }

    private fun isHeaderRow(row: List<String>): Boolean {
        if (row.isEmpty()) return false
        val joined = row.joinToString(" ").lowercase()
        val first = row.first().trim().lowercase()
        return first in setOf("question", "prompt", "question text", "question_text", "type", "question type", "sl", "no", "#") ||
            (joined.contains("question") && (joined.contains("option") || joined.contains("answer") || joined.contains("correct") || joined.contains("marks")))
    }

    private fun mapTableToExamQuestions(
        table: List<List<String>>,
        fileName: String
    ): ExamImportResult {
        if (table.isEmpty()) {
            return ExamImportResult(emptyList(), 0, 0, 0, fileName)
        }

        val firstRow = table.first()
        val hasHeader = isHeaderRow(firstRow)

        var typeCol = -1
        var questionCol = 0
        var optACol = 1
        var optBCol = 2
        var optCCol = 3
        var optDCol = 4
        var correctCol = 5
        var marksCol = 6
        var explanationCol = 7
        var expectedCol = -1

        val dataRows = if (hasHeader) {
            var foundQuestion = -1
            var foundType = -1
            var foundA = -1
            var foundB = -1
            var foundC = -1
            var foundD = -1
            var foundCorrect = -1
            var foundMarks = -1
            var foundExplanation = -1
            var foundExpected = -1

            firstRow.forEachIndexed { idx, rawHeader ->
                val h = rawHeader.trim().lowercase().replace("_", " ").replace(Regex("\\s+"), " ")
                when {
                    h in setOf("type", "question type", "format", "q type", "qtype") -> foundType = idx
                    h in setOf("question", "prompt", "question text", "q", "question prompt") ||
                        (h.contains("question") && !h.contains("type")) -> if (foundQuestion < 0) foundQuestion = idx
                    h in setOf("option a", "opt a", "a", "option 1", "option1", "choice a") -> foundA = idx
                    h in setOf("option b", "opt b", "b", "option 2", "option2", "choice b") -> foundB = idx
                    h in setOf("option c", "opt c", "c", "option 3", "option3", "choice c") -> foundC = idx
                    h in setOf("option d", "opt d", "d", "option 4", "option4", "choice d") -> foundD = idx
                    h in setOf("expected answer", "model answer", "reference answer", "sample answer", "written answer") ||
                        h.contains("expected") || h.contains("model answer") -> foundExpected = idx
                    h in setOf("correct", "correct option", "correct answer", "ans", "answer", "key", "right answer") ||
                        h.contains("correct") -> if (foundCorrect < 0) foundCorrect = idx
                    h in setOf("marks", "mark", "points", "point", "score", "weight") -> foundMarks = idx
                    h in setOf("explanation", "rationale", "note", "tip", "hint", "grading note") ||
                        h.contains("explain") || h.contains("rationale") -> foundExplanation = idx
                }
            }

            if (foundQuestion >= 0) questionCol = foundQuestion
            else if (firstRow.first().trim().lowercase() in setOf("sl", "no", "#") && firstRow.size > 1) {
                questionCol = 1
                optACol = 2; optBCol = 3; optCCol = 4; optDCol = 5; correctCol = 6; marksCol = 7; explanationCol = 8
            }
            typeCol = foundType
            optACol = if (foundA >= 0) foundA else if (foundQuestion >= 0) -1 else optACol
            optBCol = if (foundB >= 0) foundB else if (foundQuestion >= 0) -1 else optBCol
            optCCol = if (foundC >= 0) foundC else if (foundQuestion >= 0) -1 else optCCol
            optDCol = if (foundD >= 0) foundD else if (foundQuestion >= 0) -1 else optDCol
            correctCol = if (foundCorrect >= 0) foundCorrect else if (foundQuestion >= 0) -1 else correctCol
            marksCol = if (foundMarks >= 0) foundMarks else if (foundQuestion >= 0) -1 else marksCol
            explanationCol = if (foundExplanation >= 0) foundExplanation else if (foundQuestion >= 0) -1 else explanationCol
            expectedCol = foundExpected

            table.drop(1)
        } else {
            table
        }

        val timestamp = System.currentTimeMillis()
        val parsed = mutableListOf<ExamQuestion>()
        var skipped = 0
        var mcqCount = 0
        var longCount = 0

        dataRows.forEachIndexed { idx, row ->
            val qText = if (questionCol >= 0) row.getOrNull(questionCol)?.trim().orEmpty() else ""
            if (qText.isBlank()) {
                skipped++
                return@forEachIndexed
            }

            val rawType = if (typeCol >= 0) row.getOrNull(typeCol)?.trim().orEmpty().uppercase() else ""
            val rawA = if (optACol >= 0) row.getOrNull(optACol)?.trim().orEmpty() else ""
            val rawB = if (optBCol >= 0) row.getOrNull(optBCol)?.trim().orEmpty() else ""
            val rawC = if (optCCol >= 0) row.getOrNull(optCCol)?.trim().orEmpty() else ""
            val rawD = if (optDCol >= 0) row.getOrNull(optDCol)?.trim().orEmpty() else ""
            val rawCorrect = if (correctCol >= 0) row.getOrNull(correctCol)?.trim().orEmpty() else ""
            val rawMarks = if (marksCol >= 0) row.getOrNull(marksCol)?.trim().orEmpty() else ""
            val rawExplanation = if (explanationCol >= 0) row.getOrNull(explanationCol)?.trim().orEmpty() else ""
            val rawExpected = if (expectedCol >= 0) row.getOrNull(expectedCol)?.trim().orEmpty() else ""

            val explicitLong = rawType.contains("LONG") || rawType.contains("WRITTEN") || rawType.contains("ESSAY") || rawType.contains("DESC")
            val explicitMcq = rawType.contains("MCQ") || rawType.contains("OBJ") || rawType.contains("CHOICE")
            val hasOptions = rawA.isNotBlank() || rawB.isNotBlank()
            val isLong = explicitLong || (!explicitMcq && !hasOptions)

            val parsedMarks = rawMarks.substringBefore(".").filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 999)
                ?: if (isLong) 10 else 5

            val id = "q_imp_${timestamp}_$idx"
            if (isLong) {
                longCount++
                parsed.add(
                    ExamQuestion(
                        id = id,
                        question = qText,
                        options = emptyList(),
                        correctOptionIndex = 0,
                        marks = parsedMarks,
                        explanation = rawExplanation,
                        questionType = ExamQuestionType.LONG_ANSWER,
                        expectedAnswer = rawExpected
                    )
                )
            } else {
                if (rawA.isBlank() || rawB.isBlank()) {
                    skipped++
                    return@forEachIndexed
                }
                val options = listOf(
                    rawA,
                    rawB,
                    rawC.ifBlank { "None of the above" },
                    rawD.ifBlank { "All of the above" }
                )
                val correctIdx = resolveCorrectOptionIndex(rawCorrect, options)
                mcqCount++
                parsed.add(
                    ExamQuestion(
                        id = id,
                        question = qText,
                        options = options,
                        correctOptionIndex = correctIdx,
                        marks = parsedMarks,
                        explanation = rawExplanation,
                        questionType = ExamQuestionType.MCQ,
                        expectedAnswer = ""
                    )
                )
            }
        }

        return ExamImportResult(
            questions = parsed,
            mcqCount = mcqCount,
            longCount = longCount,
            skippedRows = skipped,
            fileName = fileName
        )
    }

    private fun resolveCorrectOptionIndex(rawCorrect: String, options: List<String>): Int {
        val clean = rawCorrect.trim()
        if (clean.isEmpty()) return 0
        val upper = clean.uppercase()
        when (upper) {
            "A", "OPTION A", "OPT A", "1", "OPTION 1", "CHOICE A", "ANS A" -> return 0
            "B", "OPTION B", "OPT B", "2", "OPTION 2", "CHOICE B", "ANS B" -> return 1
            "C", "OPTION C", "OPT C", "3", "OPTION 3", "CHOICE C", "ANS C" -> return 2
            "D", "OPTION D", "OPT D", "4", "OPTION 4", "CHOICE D", "ANS D" -> return 3
            "0" -> return 0
        }
        val optionMatch = Regex("^(?:OPTION|OPT|CHOICE|ANS|ANSWER)?\\s*([A-D1-4])$").find(upper)
        if (optionMatch != null) {
            return when (optionMatch.groupValues[1]) {
                "A", "1" -> 0
                "B", "2" -> 1
                "C", "3" -> 2
                "D", "4" -> 3
                else -> 0
            }
        }
        val textMatch = options.indexOfFirst { it.trim().equals(clean, ignoreCase = true) }
        return if (textMatch in 0..3) textMatch else 0
    }

    fun getSampleExamCsv(): String {
        return """
Type,Question,Option A,Option B,Option C,Option D,Correct,Marks,Explanation,Expected Answer
MCQ,She ___ to school every morning.,go,goes,going,gone,B,2,Third-person singular takes 'goes'.,
MCQ,Select the synonym of 'PRAGMATIC'.,Idealistic,Practical,Careless,Hesitant,B,3,Pragmatic means practical and realistic.,
MCQ,Identify the silent letter in 'SUBTLE'.,s,b,t,l,B,2,The letter 'b' is silent in subtle.,
MCQ,Choose the correct preposition: 'She is interested ___ music.',on,in,with,at,B,2,'Interested' takes the preposition 'in'.,
LONG,Write 3 sentences about your favorite hobby and why you enjoy it.,,,,,10,Check grammar and clarity.,I enjoy reading storybooks every evening because it improves my vocabulary and imagination.
        """.trimIndent()
    }
}
