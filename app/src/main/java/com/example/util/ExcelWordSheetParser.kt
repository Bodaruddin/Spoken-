package com.example.util

import android.content.Context
import android.net.Uri
import com.example.service.PhoneticsAiEngine
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

data class ParsedVocabRow(
    val englishWord: String,
    val assameseMeaning: String,
    val assameseTransliteration: String = "",
    val ipa: String = "",
    val syllables: String = "",
    val partOfSpeech: String = "noun",
    val category: String = "General",
    val exampleSentence: String = "",
    val coachingTip: String = ""
)

data class ParsedMissingLetterRow(
    val word: String,
    val hint: String,
    val category: String
)

data class ParsedSentenceBuilderRow(
    val targetSentence: String,
    val hint: String = "Assemble syntax",
    val assameseTranslation: String = ""
)

object ExcelWordSheetParser {

    internal const val MAX_UPLOAD_BYTES = 8L * 1024L * 1024L
    private const val MAX_XLSX_XML_BYTES = 6L * 1024L * 1024L
    private const val MAX_ZIP_ENTRIES = 256

    /**
     * Parses an Excel (.xlsx) or CSV/TSV input stream from an Android content Uri or file.
     */
    fun parseFromUri(context: Context, uri: Uri, fileName: String? = null): List<ParsedVocabRow> {
        val resolvedName = fileName ?: uri.lastPathSegment ?: "words.csv"
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            val bytes = SecurityUtils.readStreamBounded(stream, MAX_UPLOAD_BYTES)
            val isZipMagic = bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() &&
                bytes[1] == 0x4B.toByte() &&
                (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())
            if (resolvedName.endsWith(".xlsx", ignoreCase = true) || isZipMagic) {
                parseXlsxStream(bytes.inputStream())
            } else {
                val rawText = bytes.toString(Charsets.UTF_8)
                parseRawText(rawText)
            }
        } ?: emptyList()
    }

    /**
     * Parse raw text (CSV or TSV rows) pasted by user or loaded from clipboard.
     */
    fun parseRawText(rawText: String): List<ParsedVocabRow> {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val parsedRows = mutableListOf<List<String>>()
        for (line in lines) {
            val tokens = splitDelimitedLine(line)
            if (tokens.isNotEmpty() && tokens.any { it.isNotBlank() }) {
                parsedRows.add(tokens)
            }
        }

        return mapTableToVocabRows(parsedRows)
    }

    /**
     * Parse standard CSV/TSV stream line-by-line.
     */
    fun parseCsvStream(inputStream: InputStream): List<ParsedVocabRow> {
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
        val rawTable = mutableListOf<List<String>>()
        reader.useLines { lines ->
            lines.forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isNotBlank()) {
                    rawTable.add(splitDelimitedLine(trimmed))
                }
            }
        }
        return mapTableToVocabRows(rawTable)
    }

    /**
     * Native, zero-dependency .xlsx parser using Java's built-in ZipInputStream.
     * Reads shared strings from xl/sharedStrings.xml and cell rows from xl/worksheets/sheet1.xml.
     */
    fun parseXlsxStream(inputStream: InputStream): List<ParsedVocabRow> {
        val sharedStrings = mutableListOf<String>()
        val sheetRows = mutableListOf<List<String>>()

        try {
            val bytes = SecurityUtils.readStreamBounded(inputStream, MAX_UPLOAD_BYTES)

            // Pass 1: Extract sharedStrings.xml
            ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                var entriesSeen = 0
                while (entry != null && entriesSeen < MAX_ZIP_ENTRIES) {
                    entriesSeen++
                    if (entry.name.equals("xl/sharedStrings.xml", ignoreCase = true) ||
                        entry.name.endsWith("sharedStrings.xml", ignoreCase = true)
                    ) {
                        val xmlContent = SecurityUtils.readZipEntryBounded(zip, MAX_XLSX_XML_BYTES).toString(Charsets.UTF_8)
                        sharedStrings.addAll(extractSharedStringsFromXml(xmlContent))
                    }
                    entry = zip.nextEntry
                }
            }

            // Pass 2: Extract sheet1.xml (or first worksheet)
            ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                var entriesSeen = 0
                while (entry != null && entriesSeen < MAX_ZIP_ENTRIES) {
                    entriesSeen++
                    if (entry.name.startsWith("xl/worksheets/sheet", ignoreCase = true) &&
                        entry.name.endsWith(".xml", ignoreCase = true)
                    ) {
                        val sheetXml = SecurityUtils.readZipEntryBounded(zip, MAX_XLSX_XML_BYTES).toString(Charsets.UTF_8)
                        val rows = extractRowsFromSheetXml(sheetXml, sharedStrings)
                        if (rows.isNotEmpty()) {
                            sheetRows.addAll(rows)
                            break
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return if (sheetRows.isNotEmpty()) {
            mapTableToVocabRows(sheetRows)
        } else {
            emptyList()
        }
    }

    /**
     * Extracts strings from sharedStrings.xml: handles <si><t>value</t></si> and <si><r><t>part</t></r></si>
     */
    private fun extractSharedStringsFromXml(xml: String): List<String> {
        val list = mutableListOf<String>()
        val siRegex = "<(?:[a-zA-Z0-9_]+:)?si(?:\\s[^>]*)?>(.*?)</(?:[a-zA-Z0-9_]+:)?si>".toRegex(RegexOption.DOT_MATCHES_ALL)
        val tRegex = "<(?:[a-zA-Z0-9_]+:)?t(?:\\s[^>]*)?>(.*?)</(?:[a-zA-Z0-9_]+:)?t>".toRegex(RegexOption.DOT_MATCHES_ALL)

        siRegex.findAll(xml).forEach { match ->
            val siBody = match.groupValues[1]
            val textParts = tRegex.findAll(siBody).map { it.groupValues[1] }.toList()
            val combined = textParts.joinToString("").trim()
            list.add(unescapeXml(combined))
        }
        return list
    }

    /**
     * Extracts raw string table from an .xlsx stream (supports sparse empty cells via Excel column letters).
     */
    fun extractRawTableFromXlsxStream(inputStream: InputStream): List<List<String>> {
        val sharedStrings = mutableListOf<String>()
        val sheetRows = mutableListOf<List<String>>()

        try {
            val bytes = SecurityUtils.readStreamBounded(inputStream, MAX_UPLOAD_BYTES)

            ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                var entriesSeen = 0
                while (entry != null && entriesSeen < MAX_ZIP_ENTRIES) {
                    entriesSeen++
                    if (entry.name.equals("xl/sharedStrings.xml", ignoreCase = true) ||
                        entry.name.endsWith("sharedStrings.xml", ignoreCase = true)
                    ) {
                        val xmlContent = SecurityUtils.readZipEntryBounded(zip, MAX_XLSX_XML_BYTES).toString(Charsets.UTF_8)
                        sharedStrings.addAll(extractSharedStringsFromXml(xmlContent))
                    }
                    entry = zip.nextEntry
                }
            }

            ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                var entriesSeen = 0
                while (entry != null && entriesSeen < MAX_ZIP_ENTRIES) {
                    entriesSeen++
                    if (entry.name.startsWith("xl/worksheets/sheet", ignoreCase = true) &&
                        entry.name.endsWith(".xml", ignoreCase = true)
                    ) {
                        val sheetXml = SecurityUtils.readZipEntryBounded(zip, MAX_XLSX_XML_BYTES).toString(Charsets.UTF_8)
                        val rows = extractRowsFromSheetXml(sheetXml, sharedStrings)
                        if (rows.isNotEmpty()) {
                            sheetRows.addAll(rows)
                            break
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return sheetRows
    }

    private fun excelColumnToIndex(colLetters: String): Int {
        var idx = 0
        for (ch in colLetters.uppercase()) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            }
        }
        return (idx - 1).coerceAtLeast(0)
    }

    /**
     * Extracts matrix of cell strings from worksheet XML (<row>...<c r="A1" t="s"><v>0</v></c>...).
     */
    private fun extractRowsFromSheetXml(xml: String, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val rowRegex = "<(?:[a-zA-Z0-9_]+:)?row(?:\\s[^>]*)?>(.*?)</(?:[a-zA-Z0-9_]+:)?row>".toRegex(RegexOption.DOT_MATCHES_ALL)
        // Match either self-closing <c .../> or open/close <c ...>...</c> without crossing cell boundaries
        val cellTagRegex = """<(?:[a-zA-Z0-9_]+:)?c\b([^>]*?)(?:/>|>(.*?)</(?:[a-zA-Z0-9_]+:)?c>)""".toRegex(RegexOption.DOT_MATCHES_ALL)
        val refAttrRegex = """\br="([A-Za-z]+)[0-9]+"""".toRegex()
        val typeAttrRegex = """\bt="([a-zA-Z]+)"""".toRegex()
        val vTagRegex = """<(?:[a-zA-Z0-9_]+:)?v(?:\\s[^>]*)?>([^<]*)</(?:[a-zA-Z0-9_]+:)?v>""".toRegex(RegexOption.DOT_MATCHES_ALL)
        val isTagRegex = """<(?:[a-zA-Z0-9_]+:)?is(?:\\s[^>]*)?>(.*?)</(?:[a-zA-Z0-9_]+:)?is>""".toRegex(RegexOption.DOT_MATCHES_ALL)
        val tRegex = "<(?:[a-zA-Z0-9_]+:)?t(?:\\s[^>]*)?>(.*?)</(?:[a-zA-Z0-9_]+:)?t>".toRegex(RegexOption.DOT_MATCHES_ALL)

        rowRegex.findAll(xml).forEach { rowMatch ->
            val rowBody = rowMatch.groupValues[1]
            val parsedCells = mutableListOf<Pair<Int, String>>()
            var fallbackCol = 0

            cellTagRegex.findAll(rowBody).forEach { cMatch ->
                val attrs = cMatch.groupValues[1]
                val body = cMatch.groupValues[2]
                val colLetters = refAttrRegex.find(attrs)?.groupValues?.get(1)
                val colIdx = if (colLetters != null) excelColumnToIndex(colLetters) else fallbackCol
                fallbackCol = colIdx + 1

                if (body.isBlank()) {
                    parsedCells.add(colIdx to "")
                    return@forEach
                }
                val type = typeAttrRegex.find(attrs)?.groupValues?.get(1) ?: ""
                val value = vTagRegex.find(body)?.groupValues?.get(1) ?: ""
                val inlineBody = isTagRegex.find(body)?.groupValues?.get(1) ?: ""
                val inlineText = if (inlineBody.isNotBlank()) {
                    tRegex.findAll(inlineBody).joinToString("") { it.groupValues[1] }
                } else ""

                val textValue = when {
                    type == "s" -> {
                        val idx = value.trim().toIntOrNull() ?: -1
                        sharedStrings.getOrNull(idx) ?: ""
                    }
                    inlineText.isNotBlank() -> unescapeXml(inlineText)
                    type == "inlineStr" || type == "str" -> unescapeXml(value)
                    else -> unescapeXml(value)
                }
                parsedCells.add(colIdx to textValue.trim())
            }

            if (parsedCells.isNotEmpty()) {
                val maxColIdx = parsedCells.maxOf { it.first }
                val rowCells = MutableList(maxColIdx + 1) { "" }
                parsedCells.forEach { (colIdx, textVal) ->
                    rowCells[colIdx] = textVal
                }
                if (rowCells.any { it.isNotBlank() }) {
                    rows.add(rowCells)
                }
            }
        }
        return rows
    }

    private fun unescapeXml(input: String): String {
        return input.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
    }

    /**
     * Splits a delimited line supporting comma, tab, and semicolon with quoted string support.
     */
    internal fun splitDelimitedLine(line: String): List<String> {
        val delimiter = when {
            line.contains("\t") -> '\t'
            line.contains(";") && !line.contains(",") -> ';'
            else -> ','
        }

        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false

        for (i in line.indices) {
            val ch = line[i]
            when {
                ch == '\"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    tokens.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        tokens.add(sb.toString().trim())
        return tokens
    }

    /**
     * Maps raw table (rows & columns) into structured ParsedVocabRow objects.
     * Detects headers and automatically enriches missing phonetic/syllable/tip data.
     */
    private fun mapTableToVocabRows(table: List<List<String>>): List<ParsedVocabRow> {
        if (table.isEmpty()) return emptyList()

        val firstRow = table.first()
        val hasHeader = isHeaderRow(firstRow)

        var wordCol = 0
        var assameseCol = 1
        var transliterationCol = 2
        var ipaCol = -1
        var syllablesCol = -1
        var posCol = -1
        var catCol = -1
        var exampleCol = -1
        var tipCol = -1

        val dataRows = if (hasHeader) {
            // Map header column names
            firstRow.forEachIndexed { idx, rawHeader ->
                val h = rawHeader.lowercase().trim()
                when {
                    h.contains("tip") || h.contains("coach") -> tipCol = idx
                    h.contains("transliteration") || h.contains("roman") || h.contains("উচ্চাৰণ") || (h.contains("pronunciation") && !h.contains("tip")) -> transliterationCol = idx
                    h.contains("ipa") || h.contains("phonetic") -> ipaCol = idx
                    h.contains("syllable") -> syllablesCol = idx
                    h.contains("part of speech") || h.contains("pos") -> posCol = idx
                    h.contains("category") || h.contains("topic") -> catCol = idx
                    h.contains("example") || h.contains("sentence") -> exampleCol = idx
                    h.contains("meaning") || h.contains("অসমীয়া") || h.contains("অর্থ") || h.contains("অৰ্থ") || h.contains("definition") || (h.contains("assamese") && !h.contains("transliterat")) -> assameseCol = idx
                    h.contains("word") || h.contains("term") || h.contains("ইংৰাজী") || (h.contains("english") && !h.contains("meaning")) -> wordCol = idx
                }
            }
            table.drop(1)
        } else {
            table
        }

        val result = mutableListOf<ParsedVocabRow>()

        for (cells in dataRows) {
            val eng = cells.getOrNull(wordCol)?.trim() ?: ""
            val asm = cells.getOrNull(assameseCol)?.trim() ?: ""

            if (eng.isNotBlank() && !isHeaderRow(cells)) {
                val cleanWord = eng.replaceFirstChar { it.uppercase() }
                val analysis = PhoneticsAiEngine.analyzeWord(cleanWord)

                val trans = cells.getOrNull(transliterationCol)?.trim()
                    ?.ifBlank { analysis.assameseTransliteration } ?: analysis.assameseTransliteration

                val finalAsm = if (asm.isNotBlank()) asm else analysis.assameseMeaning

                val ipa = if (ipaCol >= 0 && ipaCol < cells.size && cells[ipaCol].isNotBlank()) {
                    cells[ipaCol].trim()
                } else analysis.ipa

                val syl = if (syllablesCol >= 0 && syllablesCol < cells.size && cells[syllablesCol].isNotBlank()) {
                    cells[syllablesCol].trim()
                } else analysis.syllables

                val pos = if (posCol >= 0 && posCol < cells.size && cells[posCol].isNotBlank()) {
                    cells[posCol].trim()
                } else "noun"

                val cat = if (catCol >= 0 && catCol < cells.size && cells[catCol].isNotBlank()) {
                    cells[catCol].trim()
                } else "General"

                val ex = if (exampleCol >= 0 && exampleCol < cells.size && cells[exampleCol].isNotBlank()) {
                    cells[exampleCol].trim()
                } else analysis.exampleSentence

                val tip = if (tipCol >= 0 && tipCol < cells.size && cells[tipCol].isNotBlank()) {
                    cells[tipCol].trim()
                } else analysis.coachingTip

                result.add(
                    ParsedVocabRow(
                        englishWord = cleanWord,
                        assameseMeaning = finalAsm.ifBlank { "অৰ্থ" },
                        assameseTransliteration = trans,
                        ipa = ipa,
                        syllables = syl,
                        partOfSpeech = pos,
                        category = cat,
                        exampleSentence = ex,
                        coachingTip = tip
                    )
                )
            }
        }

        return result
    }

    private fun isHeaderRow(row: List<String>): Boolean {
        if (row.isEmpty()) return false
        val firstCell = row.firstOrNull()?.lowercase()?.trim() ?: ""
        return firstCell == "english" || firstCell == "word" || firstCell == "english word" ||
                firstCell == "vocabulary" || firstCell == "term" || firstCell.startsWith("english ") ||
                firstCell == "sl" || firstCell == "no" || firstCell == "#" || firstCell == "id"
    }

    /**
     * Pre-formatted CSV sample for teachers to copy or test import immediately.
     */
    fun getSampleExcelTemplateCsv(): String {
        return """
English Word,Assamese Meaning,Assamese Transliteration,IPA Phonetic,Part of Speech,Category,Example Sentence,Coaching Tip
Confidence,আত্মবিশ্বাস,Aatmabixwaas,/ˈkɒnfɪdəns/,noun,Mindset,"Speaking English daily builds immense confidence.","Stress the first syllable: CON-fi-dence."
Opportunity,সুযোগ,Xujog,/ˌɒpəˈtjuːnɪti/,noun,Career,"Every conversation is a learning opportunity.","Light stress on 'OP', main stress on 'TUNE'."
Knowledge,জ্ঞান,Gyaan,/ˈnɒlɪdʒ/,noun,Education,"Practical speaking knowledge exceeds textbook rules.","The 'k' is completely silent; pronounce like 'NOL-idge'."
Experience,অভিজ্ঞতা,Obhigyata,/ɪkˈspɪəriəns/,noun,Professional,"Sharing your daily experience accelerates fluency.","Say: ik-SPEER-ee-unce."
Perseverance,অধ্যৱসায়,Odhyobosaay,/ˌpɜːsɪˈvɪərəns/,noun,Mindset,"Perseverance is the secret to mastering spoken English.","Glide through the middle: pur-suh-VEER-unce."
Curiosity,কৌতুহল,Koutuhol,/ˌkjʊəriˈɒsɪti/,noun,Learning,"Curiosity drives rapid English vocabulary growth.","Say: cure-ee-OSS-i-tee."
Achievement,কৃতকাৰ্যতা,Kritokaaryata,/əˈtʃiːvmənt/,noun,Success,"Fluency in English is a major personal achievement.","Notice the long 'ee' sound in 'chieve'."
Inspiration,অনুপ্ৰেৰণা,Onuprerona,/ˌɪnspɪˈreɪʃn/,noun,General,"Listening to inspiring speeches motivates speaking practice.","Accent the third syllable: in-spuh-RAY-shun."
Dedication,উৎসৰ্গা,Utxorga,/ˌdedɪˈkeɪʃn/,noun,Academic,"Her dedication to daily speaking practice yielded great results.","Stress 'KAY': ded-ih-KAY-shun."
Collaboration,সহযোগিতা,Xohayogita,/kəˌlæbəˈreɪʃn/,noun,Workplace,"Classroom collaboration helps students overcome shyness.","Say: kuh-lab-uh-RAY-shun."
        """.trimIndent()
    }

    /**
     * Parses raw text (CSV/TSV/pasted Excel rows) into ParsedMissingLetterRow items.
     * Expects rows in format: Word, Meaning/Hint, Category
     */
    fun parseMissingLettersFromText(rawText: String, defaultCategory: String = "General"): List<ParsedMissingLetterRow> {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<ParsedMissingLetterRow>()
        for (line in lines) {
            val tokens = splitDelimitedLine(line)
            if (tokens.isNotEmpty()) {
                val first = tokens[0].trim()
                if (first.isNotBlank() && !isHeaderRow(tokens) && !first.equals("word", ignoreCase = true) && !first.equals("full word", ignoreCase = true)) {
                    val word = first.uppercase()
                    val hint = tokens.getOrNull(1)?.trim()?.ifBlank { "English Vocabulary Word" } ?: "English Vocabulary Word"
                    val cat = tokens.getOrNull(2)?.trim()?.ifBlank { defaultCategory } ?: defaultCategory
                    result.add(ParsedMissingLetterRow(word, hint, cat))
                }
            }
        }
        return result
    }

    /**
     * Parses .xlsx or .csv from an Android content Uri into ParsedMissingLetterRow items.
     */
    fun parseMissingLettersFromUri(context: Context, uri: Uri, fileName: String? = null, defaultCategory: String = "General"): List<ParsedMissingLetterRow> {
        val resolvedName = fileName ?: uri.lastPathSegment ?: "missing_letters.csv"
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            if (resolvedName.endsWith(".xlsx", ignoreCase = true)) {
                val vocabRows = parseXlsxStream(stream)
                vocabRows.map { row ->
                    val hint = if (row.assameseMeaning.isNotBlank() && row.assameseMeaning != "অৰ্থ") {
                        if (row.exampleSentence.isNotBlank()) "${row.assameseMeaning} • ${row.exampleSentence}" else row.assameseMeaning
                    } else if (row.exampleSentence.isNotBlank()) {
                        row.exampleSentence
                    } else if (row.coachingTip.isNotBlank()) {
                        row.coachingTip
                    } else {
                        "English Vocabulary Word"
                    }
                    ParsedMissingLetterRow(
                        word = row.englishWord.uppercase(),
                        hint = hint,
                        category = row.category.ifBlank { defaultCategory }
                    )
                }
            } else {
                val rawText = SecurityUtils.readStreamBounded(stream, MAX_UPLOAD_BYTES).toString(Charsets.UTF_8)
                parseMissingLettersFromText(rawText, defaultCategory)
            }
        } ?: emptyList()
    }

    /**
     * Sample template specifically designed for Missing Letters Excel import.
     */
    fun getSampleMissingLettersCsv(): String {
        return """
Word,Meaning / Clue Hint,Category
ELEPHANT,The largest living land animal with big ears and trunk,Animals
GIRAFFE,Tallest living terrestrial animal with an extremely long neck,Animals
KANGAROO,Australian marsupial that hops on powerful hind legs,Animals
DOLPHIN,Highly intelligent aquatic marine mammal known for acrobatics,Animals
LEOPARD,Graceful solitary big cat with a spotted coat,Animals
BROCCOLI,Edible green plant in the cabbage family with flowering head,Vegetables
SPINACH,Nutritious leafy green flowering plant rich in iron,Vegetables
CUCUMBER,Crisp creeping vine plant with cylindrical green fruit,Vegetables
CABBAGE,Leafy biennial vegetable grown as dense green or purple head,Vegetables
CARROT,Sweet earthy root vegetable rich in vitamin A,Vegetables
PINEAPPLE,Tropical plant with sweet fruit and a spiky crown,Fruits
STRAWBERRY,Sweet soft red fruit with small exterior seeds,Fruits
WATERMELON,Large sweet melon with smooth green rind and red juicy flesh,Fruits
ASTRONOMY,Scientific study of the universe stars and planets,Science
CONVERSATION,An informal spoken exchange of thoughts between people,General
PRONUNCIATION,The correct way in which a word or language is spoken,General
FLUENCY,The ability to speak smoothly easily and naturally,General
        """.trimIndent()
    }

    /**
     * Parses raw CSV/TSV/pasted Excel text into Sentence Builder challenges.
     * Supports columns: Target Sentence, Grammar Hint / Category, Assamese Translation (optional).
     */
    fun parseSentenceBuildersFromText(
        rawText: String,
        defaultHint: String = "Assemble syntax"
    ): List<ParsedSentenceBuilderRow> {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val rawTable = lines.map { splitDelimitedLine(it) }.filter { it.isNotEmpty() && it.any { c -> c.isNotBlank() } }
        return mapTableToSentenceBuilderRows(rawTable, defaultHint)
    }

    /**
     * Parses Sentence Builder challenges directly from an .xlsx workbook InputStream.
     */
    fun parseSentenceBuildersFromXlsxStream(
        inputStream: InputStream,
        defaultHint: String = "Assemble syntax"
    ): List<ParsedSentenceBuilderRow> {
        val rawTable = extractRawTableFromXlsxStream(inputStream)
        return mapTableToSentenceBuilderRows(rawTable, defaultHint)
    }

    /**
     * Parses .xlsx or .csv/.tsv from an Android content Uri into ParsedSentenceBuilderRow items.
     */
    fun parseSentenceBuildersFromUri(
        context: Context,
        uri: Uri,
        fileName: String? = null,
        defaultHint: String = "Assemble syntax"
    ): List<ParsedSentenceBuilderRow> {
        val resolvedName = fileName ?: uri.lastPathSegment ?: "sentences.csv"
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            if (resolvedName.endsWith(".xlsx", ignoreCase = true)) {
                parseSentenceBuildersFromXlsxStream(stream, defaultHint)
            } else {
                val rawText = SecurityUtils.readStreamBounded(stream, MAX_UPLOAD_BYTES).toString(Charsets.UTF_8)
                parseSentenceBuildersFromText(rawText, defaultHint)
            }
        } ?: emptyList()
    }

    private fun isSentenceHeaderRow(row: List<String>): Boolean {
        if (row.isEmpty()) return false
        val first = row.firstOrNull()?.lowercase()?.trim() ?: ""
        val joined = row.joinToString(" ").lowercase()
        return first == "sentence" ||
            first == "target sentence" ||
            first == "target_sentence" ||
            first == "english sentence" ||
            first == "question" ||
            first == "drill" ||
            first == "sl" ||
            first == "no" ||
            first == "#" ||
            first == "id" ||
            (joined.contains("sentence") && (joined.contains("hint") || joined.contains("assamese") || joined.contains("translation") || joined.contains("grammar")))
    }

    private fun mapTableToSentenceBuilderRows(
        table: List<List<String>>,
        defaultHint: String
    ): List<ParsedSentenceBuilderRow> {
        if (table.isEmpty()) return emptyList()
        val firstRow = table.first()
        val hasHeader = isSentenceHeaderRow(firstRow)

        var sentenceCol = 0
        var hintCol = 1
        var assameseCol = 2

        val dataRows = if (hasHeader) {
            var foundSentenceCol = -1
            var foundHintCol = -1
            var foundAssameseCol = -1
            firstRow.forEachIndexed { idx, rawHeader ->
                val h = rawHeader.lowercase().trim()
                when {
                    h.contains("assamese") || h.contains("অসমীয়া") || h.contains("translation") || h.contains("অনুবাদ") -> foundAssameseCol = idx
                    h.contains("hint") || h.contains("clue") || h.contains("grammar") || h.contains("category") || h.contains("tip") -> foundHintCol = idx
                    h.contains("sentence") || h.contains("target") || h.contains("english") || h.contains("drill") || h.contains("question") -> foundSentenceCol = idx
                }
            }
            if (foundSentenceCol >= 0) sentenceCol = foundSentenceCol
            else if (firstRow.firstOrNull()?.lowercase()?.trim() in setOf("sl", "no", "#", "id") && firstRow.size > 1) {
                sentenceCol = 1
                hintCol = 2
                assameseCol = 3
            }
            if (foundHintCol >= 0) hintCol = foundHintCol
            if (foundAssameseCol >= 0) assameseCol = foundAssameseCol
            table.drop(1)
        } else {
            table
        }

        val cleanDefaultHint = defaultHint.trim().ifBlank { "Assemble syntax" }
        val result = mutableListOf<ParsedSentenceBuilderRow>()

        for (cells in dataRows) {
            val rawSentence = cells.getOrNull(sentenceCol)?.trim() ?: ""
            if (rawSentence.isNotBlank() && !isSentenceHeaderRow(cells)) {
                val hint = cells.getOrNull(hintCol)?.trim()?.ifBlank { cleanDefaultHint } ?: cleanDefaultHint
                val assamese = cells.getOrNull(assameseCol)?.trim() ?: ""
                result.add(
                    ParsedSentenceBuilderRow(
                        targetSentence = rawSentence,
                        hint = hint,
                        assameseTranslation = assamese
                    )
                )
            }
        }
        return result
    }

    /**
     * Pre-formatted CSV sample template for Sentence Builder Excel bulk import.
     */
    fun getSampleSentenceBuilderCsv(): String {
        return """
Target Sentence,Grammar Hint / Category,Assamese Translation
She speaks English fluently every day.,Present Simple • Daily Habit,তাই সদায় সাৱলীলভাৱে ইংৰাজী কয়।
Could you please repeat that slowly?,Polite Request • Spoken Fluency,অনুগ্ৰহ কৰি সেইটো লাহে লাহে পুনৰ ক'ব নেকি?
We are practicing English conversation together.,Present Continuous • Teamwork,আমি একেলগে ইংৰাজী কথোপকথন অভ্যাস কৰি আছোঁ।
I have already finished my homework.,Present Perfect • Time Marker,মই ইতিমধ্যে মোৰ গৃহকাৰ্য শেষ কৰিছোঁ।
They went to the library yesterday morning.,Past Simple • Time Expression,তেওঁলোক কালি পুৱা পুথিভঁৰাললৈ গৈছিল।
Practice makes a speaker confident and clear.,Proverb • Fluency Mindset,অভ্যাসে এজন বক্তাক আত্মবিশ্বাসী আৰু স্পষ্ট কৰি তোলে।
What time does the morning assembly start?,Wh-Question • Present Simple,ৰাতিপুৱাৰ সভা কেতিয়া আৰম্ভ হয়?
Always listen carefully before you answer.,Imperative • Communication Tip,উত্তৰ দিয়াৰ আগতে সদায় মন দি শুনিব।
Reading aloud improves pronunciation and rhythm.,Gerund Subject • Speaking Drill,ডাঙৰকৈ পঢ়িলে উচ্চাৰণ আৰু ছন্দ উন্নত হয়।
She will attend the seminar next Monday.,Future Simple • Scheduled Plan,তাই অহা সোমবাৰে আলোচনাচক্ৰত অংশগ্ৰহণ কৰিব।
        """.trimIndent()
    }
}
