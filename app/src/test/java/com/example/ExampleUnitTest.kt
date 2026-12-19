package com.example

import com.example.data.model.Role
import com.example.data.repository.LinguaQuestRepository
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testAdminSwitchToTeacherAndBackWithoutPin() {
        val repository = LinguaQuestRepository(null)
        // Set user to Admin
        repository.switchRole(Role.ADMIN)
        assertEquals(Role.ADMIN, repository.currentUser.value.role)
        assertTrue(repository.isAdminSession.value)

        // Admin switches to Teacher
        repository.switchRole(Role.TEACHER)
        assertEquals(Role.TEACHER, repository.currentUser.value.role)
        // Admin session must remain active!
        assertTrue(repository.isAdminSession.value)

        // Can switch back to Admin without PIN
        repository.switchRole(Role.ADMIN)
        assertEquals(Role.ADMIN, repository.currentUser.value.role)
        assertTrue(repository.isAdminSession.value)
    }

    @Test
    fun testAdminSwitchToStudentAndBackWithoutPin() {
        val repository = LinguaQuestRepository(null)
        // Set user to Admin
        repository.switchRole(Role.ADMIN)
        assertEquals(Role.ADMIN, repository.currentUser.value.role)
        assertTrue(repository.isAdminSession.value)

        // Admin switches to Student
        repository.switchRole(Role.STUDENT)
        assertEquals(Role.STUDENT, repository.currentUser.value.role)
        // Admin session must remain active!
        assertTrue(repository.isAdminSession.value)

        // Can switch back to Admin directly!
        repository.switchRole(Role.ADMIN)
        assertEquals(Role.ADMIN, repository.currentUser.value.role)
        assertTrue(repository.isAdminSession.value)
    }

    @Test
    fun testMcqExamCreationAndGradingWithCertificate() {
        val repository = LinguaQuestRepository(null)
        val initialExams = repository.exams.value
        assertTrue(initialExams.isNotEmpty())

        val testQuestions = listOf(
            com.example.data.model.ExamQuestion("q1", "What is the capital of UK?", listOf("Paris", "London", "Berlin", "Rome"), 1, 10),
            com.example.data.model.ExamQuestion("q2", "Identify the noun:", listOf("Run", "Happiness", "Quickly", "Very"), 1, 10)
        )

        val createdExam = repository.createExam(
            title = "Unit Test English Assessment",
            description = "Quick assessment",
            teacherName = "Prof. Test",
            targetClass = "Class 10",
            subjectCategory = "English Grammar",
            durationMinutes = 10,
            passingPercentage = 60,
            questions = testQuestions
        )

        assertEquals("Unit Test English Assessment", createdExam.title)
        assertEquals(20, createdExam.totalMarks)
        assertEquals(12, createdExam.passingMarks)

        // Submit exam with 1 correct out of 2 (10/20 = 50% -> Fail if pass is 60%)
        val subFail = repository.submitExam(
            examId = createdExam.id,
            studentId = "stu_1",
            studentName = "Test Student",
            studentClass = "Class 10",
            studentAvatar = "🎓",
            selectedAnswers = mapOf("q1" to 1, "q2" to 0), // q1 correct (1), q2 wrong (0 instead of 1)
            timeTakenSeconds = 120
        )
        assertEquals(10, subFail.scoreObtained)
        assertEquals(50, subFail.percentage)
        assertFalse(subFail.isPassed)

        // Submit exam with 2 correct out of 2 (20/20 = 100% -> Grade O Passed)
        val subPass = repository.submitExam(
            examId = createdExam.id,
            studentId = "stu_1",
            studentName = "Test Student",
            studentClass = "Class 10",
            studentAvatar = "🎓",
            selectedAnswers = mapOf("q1" to 1, "q2" to 1),
            timeTakenSeconds = 150
        )
        assertEquals(20, subPass.scoreObtained)
        assertEquals(100, subPass.percentage)
        assertTrue(subPass.isPassed)
        assertTrue(subPass.certificateId.startsWith("SPK-2026-"))
    }

    @Test
    fun testFarihaYesminCertificateFromScreenshotDetails() {
        val repository = LinguaQuestRepository(null)
        val submissions = repository.examSubmissions.value
        val farihaCert = submissions.firstOrNull { it.studentName == "Fariha Yesmin" }

        assertNotNull(farihaCert)
        farihaCert?.let { cert ->
            assertEquals("Fariha Yesmin", cert.studentName)
            assertEquals("English Grammar Test", cert.examTitle)
            assertEquals("VIII", cert.studentClass)
            assertEquals(100, cert.totalMarks)
            assertEquals(88, cert.scoreObtained)
            assertEquals(88, cert.percentage)
            assertEquals("A", cert.grade)
            assertEquals("Excellent Performance", cert.performanceTitle)
            assertEquals("27 Nov 2026", cert.completedAt)
            assertEquals("SPK-2026-000368", cert.certificateId)
            assertTrue(cert.isPassed)
        }
    }

    @Test
    fun testMissingLettersAndSentenceBuilderRemoteMergeAndPersistence() {
        val repository = LinguaQuestRepository(null)

        // Test remote merge of custom Missing Letters
        val remoteML = listOf(
            com.example.data.model.SupabaseGameChallenge(
                id = "ml_test_101",
                type = "MISSING_LETTERS",
                titleOrWord = "ELEPHANT",
                hintOrMeaning = "A large mammal with tusks",
                category = "Wildlife",
                extraData = "1,3,5",
                createdBy = "Teacher Test"
            )
        )
        repository.mergeRemoteGameChallenges(remoteML)
        val mlList = repository.missingLettersChallenges.value
        val mergedMl = mlList.find { it.id == "ml_test_101" }
        assertNotNull(mergedMl)
        assertEquals("ELEPHANT", mergedMl?.fullWord)
        assertEquals("Wildlife", mergedMl?.category)
        assertEquals(listOf(1, 3, 5), mergedMl?.missingIndices)
        // Verify custom category was registered
        assertTrue(repository.missingLettersCustomCategories.value.contains("Wildlife"))

        // Test update of Missing Letters
        val updatedMl = mergedMl!!.copy(hint = "Updated hint for elephant")
        repository.updateMissingLettersChallenge(updatedMl)
        val refreshedMl = repository.missingLettersChallenges.value.find { it.id == "ml_test_101" }
        assertEquals("Updated hint for elephant", refreshedMl?.hint)

        // Test remote merge of Sentence Builder
        val remoteSB = listOf(
            com.example.data.model.SupabaseGameChallenge(
                id = "sb_test_202",
                type = "SENTENCE_BUILDER",
                titleOrWord = "She sings beautifully in the choir.",
                hintOrMeaning = "Subject + Verb + Adverbial",
                category = "Syntax",
                extraData = "তাই গীতগায়",
                createdBy = "Teacher Test"
            )
        )
        repository.mergeRemoteGameChallenges(remoteSB)
        val sbList = repository.sentenceBuilderChallenges.value
        val mergedSb = sbList.find { it.id == "sb_test_202" }
        assertNotNull(mergedSb)
        assertEquals("She sings beautifully in the choir.", mergedSb?.targetSentence)
        assertEquals("Subject + Verb + Adverbial", mergedSb?.hint)
        assertEquals("তাই গীতগায়", mergedSb?.assameseTranslation)

        // Test update of Sentence Builder
        val updatedSb = mergedSb!!.copy(targetSentence = "She sings wonderfully in the choir.")
        repository.updateSentenceBuilderChallenge(updatedSb)
        val refreshedSb = repository.sentenceBuilderChallenges.value.find { it.id == "sb_test_202" }
        assertEquals("She sings wonderfully in the choir.", refreshedSb?.targetSentence)
    }

    @Test
    fun testExamsAndSubmissionsRemoteMerge() {
        val repository = LinguaQuestRepository(null)

        val remoteExam = listOf(
            com.example.data.model.Exam(
                id = "exam_cloud_303",
                title = "Midterm Vocabulary Test",
                description = "Comprehensive vocab evaluation",
                teacherName = "Prof. Smith",
                targetClass = "Class 9",
                subjectCategory = "Vocabulary",
                durationMinutes = 20,
                totalMarks = 50,
                passingPercentage = 60,
                questions = listOf(
                    com.example.data.model.ExamQuestion("eq1", "Synonym of Benevolent?", listOf("Kind", "Cruel", "Fast", "Weak"), 0, 10)
                ),
                createdAt = "Nov 2026",
                dueDate = "Next Week",
                isPublished = true
            )
        )
        repository.mergeRemoteExams(remoteExam)
        val exams = repository.exams.value
        val merged = exams.find { it.id == "exam_cloud_303" }
        assertNotNull(merged)
        assertEquals("Midterm Vocabulary Test", merged?.title)

        val remoteSubmissions = listOf(
            com.example.data.model.ExamSubmission(
                id = "sub_cloud_404",
                examId = "exam_cloud_303",
                examTitle = "Midterm Vocabulary Test",
                studentId = "stu_99",
                studentName = "Rahul Barman",
                studentClass = "Class 9",
                studentAvatar = "👦",
                scoreObtained = 45,
                totalMarks = 50,
                percentage = 90,
                grade = "O",
                performanceTitle = "Outstanding",
                timeTakenSeconds = 750,
                completedAt = "Nov 2026",
                certificateId = "SPK-2026-000999",
                isPassed = true
            )
        )
        repository.mergeRemoteExamSubmissions(remoteSubmissions)
        val submissions = repository.examSubmissions.value
        val mergedSub = submissions.find { it.id == "sub_cloud_404" }
        assertNotNull(mergedSub)
        assertEquals("Rahul Barman", mergedSub?.studentName)
        assertEquals(90, mergedSub?.percentage)
        assertTrue(mergedSub?.isPassed == true)
    }

    @Test
    fun testAssameseTranslatorGreetingsAndNoShortSubstringCollision() {
        val introGreeting = com.example.util.AssameseTranslator.translate(
            "Hi! I'm Nova 😊\nLet's practice “Introduction”.\n\n🕒 Hello! How are you?"
        )
        assertEquals("নমস্কাৰ! আপুনি কেনে আছে?", introGreeting.assameseText)

        // Ensure "hi" inside "this" does not trigger the "hi" -> "নমস্কাৰ!" curated entry
        val thisSentence = com.example.util.AssameseTranslator.translate("What do you think about this?")
        assertNotEquals("নমস্কাৰ!", thisSentence.assameseText)
        assertTrue(thisSentence.assameseText.contains("ভবা") || thisSentence.assameseText.contains("এই"))

        // Multi-sentence Nova reply extracts and translates the follow-up question cleanly
        val followUp = com.example.util.AssameseTranslator.translate(
            "Great job! That was spoken with natural clarity. What is another detail you would like to share?"
        )
        assertEquals("এই বিষয়ে আপুনি আন কিবা কথা ক'ব বিচাৰিবনে?", followUp.assameseText)
    }

    @Test
    fun testSpeakingPromptMilestoneTurnsCreationAndClamping() {
        val repository = LinguaQuestRepository(null)
        val initialSize = repository.speakingPrompts.value.size

        // Custom milestone prompt
        val customPrompt = repository.addSpeakingPrompt(
            title = "Custom Debate",
            category = "Debate",
            question = "What is your opinion on remote learning?",
            followUpTip = "Give two reasons.",
            recommendedKeywords = listOf("online", "flexible"),
            minSpeakingSeconds = 30,
            emoji = "🎤",
            difficultyLevel = "Intermediate",
            milestoneTurns = 12
        )
        val prompts = repository.speakingPrompts.value
        assertEquals(initialSize + 1, prompts.size)
        val created = prompts.firstOrNull { it.title == "Custom Debate" }
        assertNotNull(created)
        assertEquals(12, created?.milestoneTurns)

        // Update milestone target down (teacher decreasing milestone for topic)
        repository.updateSpeakingPrompt(customPrompt.copy(milestoneTurns = 4))
        assertEquals(4, repository.speakingPrompts.value.firstOrNull { it.title == "Custom Debate" }?.milestoneTurns)

        // Clamped upper bound (max 30)
        repository.addSpeakingPrompt(
            title = "Extended Marathon",
            category = "Fluency",
            question = "Tell me about your childhood.",
            followUpTip = "Use past tense.",
            recommendedKeywords = listOf("school", "friends"),
            minSpeakingSeconds = 45,
            emoji = "🌟",
            difficultyLevel = "Advanced",
            milestoneTurns = 99
        )
        val clamped = repository.speakingPrompts.value.firstOrNull { it.title == "Extended Marathon" }
        assertEquals(30, clamped?.milestoneTurns)
    }

    @Test
    fun testExampleAnswerGeneratorMatchesQuestionAndTopic() {
        val introTopic = com.example.data.model.SpeakingPrompt(
            id = "topic_intro",
            title = "Introduction",
            category = "Greetings",
            question = "Hello! How are you?",
            followUpTip = "Greet politely and share how you feel.",
            recommendedKeywords = listOf("hello", "doing great", "thank you")
        )
        val introExamples = com.example.util.ExampleAnswerGenerator.generateForQuestion(
            "Hi! I'm Nova 😊\nLet's practice “Introduction”.\n\n🕒 Hello! How are you?",
            introTopic
        )
        assertEquals(2, introExamples.size)
        assertFalse(com.example.util.ExampleAnswerGenerator.isLegacyGenericExampleSet(introExamples))
        assertTrue(introExamples.any { it.contains("doing great", ignoreCase = true) || it.contains("doing really well", ignoreCase = true) })

        // Verify legacy generic placeholders are caught for cached sessions
        val legacy = listOf(
            "I usually start my day at 7:30 in the morning on weekdays.",
            "Speaking about this, my schedule starts early and stays busy."
        )
        assertTrue(com.example.util.ExampleAnswerGenerator.isLegacyGenericExampleSet(legacy))

        // Custom topic uses its own title and keywords
        val customTopic = com.example.data.model.SpeakingPrompt(
            id = "topic_cricket",
            title = "School Sports",
            category = "Sports",
            question = "Which outdoor game do you enjoy playing at school?",
            followUpTip = "Talk about teamwork.",
            recommendedKeywords = listOf("teamwork", "discipline", "fitness")
        )
        val customExamples = com.example.util.ExampleAnswerGenerator.generateForQuestion(
            customTopic.question,
            customTopic
        )
        assertEquals(2, customExamples.size)
        assertTrue(customExamples.any { it.contains("School Sports") && it.contains("teamwork") })

        // Follow-up question on Introduction topic must NOT return greeting examples
        val turn4Question = "Who is your favorite historical person to read about?"
        val curatedTurn4 = com.example.util.ExampleAnswerGenerator.matchCuratedExamples(
            turn4Question,
            introTopic
        )
        assertNotNull(curatedTurn4)
        assertFalse(com.example.util.ExampleAnswerGenerator.isGreetingExampleSet(curatedTurn4!!))
        assertTrue(curatedTurn4.any { it.contains("Kalam", ignoreCase = true) || it.contains("Gandhi", ignoreCase = true) })

        val dynamicBookExamples = com.example.util.ExampleAnswerGenerator.generateForQuestion(
            "What is your favorite book to read on weekends?",
            introTopic
        )
        assertEquals(2, dynamicBookExamples.size)
        assertFalse(com.example.util.ExampleAnswerGenerator.isGreetingExampleSet(dynamicBookExamples))
        assertTrue(dynamicBookExamples.any { it.contains("book", ignoreCase = true) })
    }

    @Test
    fun testSentenceBuilderBulkExcelAndCsvImport() {
        // 1. Sample template & quoted CSV parsing
        val sampleCsv = com.example.util.ExcelWordSheetParser.getSampleSentenceBuilderCsv()
        val parsedSample = com.example.util.ExcelWordSheetParser.parseSentenceBuildersFromText(sampleCsv)
        assertEquals(10, parsedSample.size)
        assertEquals("She speaks English fluently every day.", parsedSample.first().targetSentence)
        assertEquals("Present Simple • Daily Habit", parsedSample.first().hint)
        assertTrue(parsedSample.first().assameseTranslation.isNotBlank())

        // 2. Quoted comma sentence + missing hint falls back to defaultHint
        val customCsv = """
            Target Sentence,Grammar Hint,Assamese Translation
            "Yes, I practice speaking every morning.",Daily Routine,হয় মই প্ৰতিদিনে ৰাতিপুৱা কথা কোৱা অভ্যাস কৰোঁ।
            "Honestly, fluency takes patience.",,
        """.trimIndent()
        val parsedCustom = com.example.util.ExcelWordSheetParser.parseSentenceBuildersFromText(
            rawText = customCsv,
            defaultHint = "Spoken Practice"
        )
        assertEquals(2, parsedCustom.size)
        assertEquals("Yes, I practice speaking every morning.", parsedCustom[0].targetSentence)
        assertEquals("Daily Routine", parsedCustom[0].hint)
        assertEquals("Honestly, fluency takes patience.", parsedCustom[1].targetSentence)
        assertEquals("Spoken Practice", parsedCustom[1].hint)
        assertEquals("", parsedCustom[1].assameseTranslation)

        // 3. Real .xlsx ZIP stream with sparse columns (row 2 omits column B hint -> keeps column C Assamese aligned!)
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("xl/sharedStrings.xml"))
            val sharedXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="5" uniqueCount="5">
                  <si><t>Target Sentence</t></si>
                  <si><t>Grammar Hint</t></si>
                  <si><t>Assamese Translation</t></si>
                  <si><t>They arrived early today.</t></si>
                  <si><t>তেওঁলোক আজি সোনকালে আহি পালে।</t></si>
                </sst>
            """.trimIndent()
            zip.write(sharedXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(java.util.zip.ZipEntry("xl/worksheets/sheet1.xml"))
            val sheetXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <sheetData>
                    <row r="1">
                      <c r="A1" t="s"><v>0</v></c>
                      <c r="B1" t="s"><v>1</v></c>
                      <c r="C1" t="s"><v>2</v></c>
                    </row>
                    <row r="2">
                      <c r="A2" t="s"><v>3</v></c>
                      <c r="C2" t="s"><v>4</v></c>
                    </row>
                  </sheetData>
                </worksheet>
            """.trimIndent()
            zip.write(sheetXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        val xlsxRows = com.example.util.ExcelWordSheetParser.parseSentenceBuildersFromXlsxStream(
            inputStream = baos.toByteArray().inputStream(),
            defaultHint = "Past Simple"
        )
        assertEquals(1, xlsxRows.size)
        assertEquals("They arrived early today.", xlsxRows[0].targetSentence)
        assertEquals("Past Simple", xlsxRows[0].hint)
        assertEquals("তেওঁলোক আজি সোনকালে আহি পালে।", xlsxRows[0].assameseTranslation)

        // 4. Repository bulk import persists all rows
        val repository = LinguaQuestRepository(null)
        val initialCount = repository.sentenceBuilderChallenges.value.size
        val imported = repository.bulkImportSentenceBuilders(
            rows = xlsxRows.map { Triple(it.targetSentence, it.hint, it.assameseTranslation) } +
                parsedCustom.map { Triple(it.targetSentence, it.hint, it.assameseTranslation) },
            createdBy = "Prof. Eleanor Vance"
        )
        assertEquals(3, imported)
        assertEquals(initialCount + 3, repository.sentenceBuilderChallenges.value.size)
        assertTrue(repository.sentenceBuilderChallenges.value.any { it.targetSentence == "They arrived early today." && it.createdBy == "Prof. Eleanor Vance" })
    }

    @Test
    fun testSentenceBuilderPacksCrudMultiSentenceAndRemoteSync() {
        val repository = LinguaQuestRepository(null)

        // 1. Default Easy / Medium / Hard challenge packs each contain starter sentences
        val packs = repository.sentenceBuilderPacks.value
        assertTrue(packs.any { it.id == "sb_pack_easy" && it.title == "Easy Challenge" })
        assertTrue(packs.any { it.id == "sb_pack_medium" && it.title == "Medium Challenge" })
        assertTrue(packs.any { it.id == "sb_pack_hard" && it.title == "Hard Challenge" })
        assertTrue(repository.sentenceBuilderChallenges.value.any { it.packId == "sb_pack_easy" })
        assertTrue(repository.sentenceBuilderChallenges.value.any { it.packId == "sb_pack_medium" })
        assertTrue(repository.sentenceBuilderChallenges.value.any { it.packId == "sb_pack_hard" })

        // 2. Teacher creates a custom challenge pack and edits it
        val createdPack = repository.addSentenceBuilderPack(
            title = "Daily Verbs Pack",
            description = "Practice everyday verb phrases",
            difficulty = "Medium",
            xpReward = 75,
            createdBy = "Prof. Eleanor Vance"
        )
        assertTrue(repository.sentenceBuilderPacks.value.any { it.id == createdPack.id && it.title == "Daily Verbs Pack" })

        repository.updateSentenceBuilderPack(createdPack.copy(title = "Daily Verbs Mastery", xpReward = 80))
        val updatedPack = repository.sentenceBuilderPacks.value.first { it.id == createdPack.id }
        assertEquals("Daily Verbs Mastery", updatedPack.title)
        assertEquals(80, updatedPack.xpReward)

        // 3. Teacher adds many sentences inside that single challenge pack (single + bulk)
        val s1 = repository.addSentenceBuilderChallenge("She opens the window every morning", "Present Simple", "", "Prof. Eleanor Vance", packId = createdPack.id)
        val bulkCount = repository.bulkImportSentenceBuilders(
            rows = listOf(
                Triple("They practice reading together after school", "Daily routine", ""),
                Triple("We always listen carefully in class", "Adverbs of frequency", "")
            ),
            createdBy = "Prof. Eleanor Vance",
            packId = createdPack.id
        )
        assertEquals(2, bulkCount)
        val sentencesInPack = repository.sentenceBuilderChallenges.value.filter { it.packId == createdPack.id }
        assertEquals(3, sentencesInPack.size)
        assertTrue(sentencesInPack.any { it.id == s1.id })

        // 4. Remote merge syncs both SENTENCE_BUILDER_PACK and scoped SENTENCE_BUILDER items
        repository.mergeRemoteGameChallenges(
            listOf(
                com.example.data.model.SupabaseGameChallenge(
                    id = "sb_pack_remote_1",
                    type = "SENTENCE_BUILDER_PACK",
                    titleOrWord = "Travel Phrases",
                    hintOrMeaning = "Build airport and hotel sentences",
                    category = "Hard",
                    correctIndex = 120,
                    createdBy = "Remote Teacher"
                ),
                com.example.data.model.SupabaseGameChallenge(
                    id = "sb_remote_s_1",
                    type = "SENTENCE_BUILDER",
                    titleOrWord = "Please show me your boarding pass.",
                    hintOrMeaning = "Polite request",
                    category = "sb_pack_remote_1",
                    extraData = "অনুগ্ৰহ কৰি আপোনাৰ বৰ্ডিং পাছ দেখুৱাওক।",
                    createdBy = "Remote Teacher"
                )
            )
        )
        assertTrue(repository.sentenceBuilderPacks.value.any { it.id == "sb_pack_remote_1" && it.xpReward == 120 })
        assertTrue(repository.sentenceBuilderChallenges.value.any { it.id == "sb_remote_s_1" && it.packId == "sb_pack_remote_1" })

        // 5. Deleting a challenge pack removes the pack and cascades to its sentences
        val removedIds = repository.deleteSentenceBuilderPack(createdPack.id)
        assertEquals(3, removedIds.size)
        assertFalse(repository.sentenceBuilderPacks.value.any { it.id == createdPack.id })
        assertTrue(repository.sentenceBuilderChallenges.value.none { it.packId == createdPack.id })
    }

    @Test
    fun testHumanConversationEngineTailorsFollowUpsToStudentAnswers() {
        val introTopic = com.example.data.model.SpeakingPrompt(
            id = "topic_intro",
            title = "Introduction",
            category = "Greetings",
            question = "Hello! How are you?",
            followUpTip = "Greet warmly and share how you feel.",
            recommendedKeywords = listOf("hello", "doing great", "thank you")
        )

        // 1. Human greeting preserves topic & question naturally
        val (greetingDisplay, greetingAudio) = com.example.service.HumanConversationEngine.buildHumanGreeting(
            topic = introTopic,
            studentName = "Arjun Das"
        )
        assertTrue(greetingDisplay.contains("Hey Arjun!"))
        assertTrue(greetingDisplay.contains("Introduction"))
        assertTrue(greetingDisplay.contains("Hello! How are you?"))
        assertTrue(greetingAudio.contains("Hey Arjun!"))

        // 2. Student answers mood AND asks Nova back ("I am fine, how about you?")
        val base1 = com.example.service.EvaluationEngine.evaluateSpeech("I am fine, how about you?")
        assertEquals("B2", base1.cefrLevel)
        val turn1Eval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "I am fine, how about you?",
            topic = introTopic,
            previousMessages = emptyList(),
            lastNovaQuestion = "Hello! How are you?",
            baseEval = base1
        )
        val reply1 = turn1Eval.aiCoachResponse.orEmpty()
        assertFalse(reply1.contains("What is another detail you would like to share", ignoreCase = true))
        assertTrue(reply1.contains("thanks so much for asking", ignoreCase = true) || reply1.contains("doing great", ignoreCase = true))
        assertFalse(turn1Eval.followUpQuestion.isNullOrBlank())

        // 3. Student shares name ("My name is Rahat") -> Nova greets Rahat by name
        val base2 = com.example.service.EvaluationEngine.evaluateSpeech("My name is Rahat")
        val turn2Eval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "My name is Rahat",
            topic = introTopic,
            previousMessages = listOf(
                com.example.data.model.NovaChatMessage(
                    isNova = true,
                    text = reply1,
                    evaluation = turn1Eval
                )
            ),
            lastNovaQuestion = turn1Eval.followUpQuestion.orEmpty(),
            baseEval = base2
        )
        assertTrue(turn2Eval.aiCoachResponse.orEmpty().contains("Rahat"))
        assertTrue(turn2Eval.followUpQuestion.orEmpty().contains("Rahat"))

        // 4. Student shares hobby ("I love playing cricket with my friends") -> cricket-specific follow-up
        val base3 = com.example.service.EvaluationEngine.evaluateSpeech("I love playing cricket with my friends")
        val turn3Eval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "I love playing cricket with my friends",
            topic = introTopic,
            previousMessages = emptyList(),
            lastNovaQuestion = "So tell me, what do you usually enjoy doing in your free time?",
            baseEval = base3
        )
        assertTrue(turn3Eval.aiCoachResponse.orEmpty().contains("cricket", ignoreCase = true))
        assertTrue(turn3Eval.followUpQuestion.orEmpty().contains("cricket", ignoreCase = true))

        // 5. Anti-repetition: repeating a cricket input does NOT repeat turn3Eval.followUpQuestion
        val turn3RepeatEval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "Yes I play cricket every Sunday too",
            topic = introTopic,
            previousMessages = listOf(
                com.example.data.model.NovaChatMessage(
                    isNova = true,
                    text = turn3Eval.aiCoachResponse.orEmpty(),
                    evaluation = turn3Eval
                )
            ),
            lastNovaQuestion = turn3Eval.followUpQuestion.orEmpty(),
            baseEval = base3
        )
        assertNotEquals(turn3Eval.followUpQuestion, turn3RepeatEval.followUpQuestion)
    }

    @Test
    fun testGrammarChallengePacksCrudMultiQuestionAndRemoteSync() {
        val repository = LinguaQuestRepository(null)

        // 1. Default 4 challenge packs matching screenshot each have 10 starter questions
        val packs = repository.grammarChallengePacks.value
        assertEquals(4, packs.size)
        assertTrue(packs.any { it.id == "gc_pack_tenses" && it.title == "Tenses Challenge" })
        assertTrue(packs.any { it.id == "gc_pack_narration" && it.title == "Narration Challenge" })
        assertTrue(packs.any { it.id == "gc_pack_determiners" && it.title == "Determiners Challenge" })
        assertTrue(packs.any { it.id == "gc_pack_prepositions" && it.title == "Prepositions Challenge" })

        packs.forEach { pack ->
            val packQuestions = repository.grammarChallenges.value.filter { it.packId == pack.id }
            assertEquals("Expected 20 starter questions for ${pack.title}", 20, packQuestions.size)
        }

        // 2. Teacher creates a custom Grammar Challenge pack and edits it
        val createdPack = repository.addGrammarChallengePack(
            title = "Voice Challenge",
            description = "Practice Active and Passive Voice.",
            themeStyle = "Narration",
            xpReward = 60,
            createdBy = "Prof. Eleanor Vance"
        )
        assertTrue(repository.grammarChallengePacks.value.any { it.id == createdPack.id && it.title == "Voice Challenge" })

        repository.updateGrammarChallengePack(createdPack.copy(title = "Active & Passive Voice", xpReward = 75))
        val updatedPack = repository.grammarChallengePacks.value.first { it.id == createdPack.id }
        assertEquals("Active & Passive Voice", updatedPack.title)
        assertEquals(75, updatedPack.xpReward)

        // 3. Teacher adds many questions inside that single challenge pack
        val q1 = repository.addGrammarChallenge(
            question = "The letter ___ by John yesterday.",
            options = listOf("wrote", "was written", "is writing", "writes"),
            correctIndex = 1,
            explanation = "Use past simple passive 'was + past participle'.",
            category = updatedPack.themeStyle,
            createdBy = "Prof. Eleanor Vance",
            packId = createdPack.id
        )
        val q2 = repository.addGrammarChallenge(
            question = "A new bridge ___ right now.",
            options = listOf("is built", "was built", "is being built", "builds"),
            correctIndex = 2,
            explanation = "Present continuous passive uses 'is being + past participle'.",
            category = updatedPack.themeStyle,
            createdBy = "Prof. Eleanor Vance",
            packId = createdPack.id
        )
        val questionsInPack = repository.grammarChallenges.value.filter { it.packId == createdPack.id }
        assertEquals(2, questionsInPack.size)
        assertEquals(1, questionsInPack.first { it.id == q1.id }.correctIndex)
        assertEquals(2, questionsInPack.first { it.id == q2.id }.correctIndex)

        // 4. Remote merge syncs GRAMMAR_CHALLENGE_PACK and scoped GRAMMAR_CHALLENGE items
        repository.mergeRemoteGameChallenges(
            listOf(
                com.example.data.model.SupabaseGameChallenge(
                    id = "gc_pack_remote_1",
                    type = "GRAMMAR_CHALLENGE_PACK",
                    titleOrWord = "Modals Challenge",
                    hintOrMeaning = "Practice can, could, may and might.",
                    category = "Determiners",
                    correctIndex = 50,
                    createdBy = "Remote Teacher"
                ),
                com.example.data.model.SupabaseGameChallenge(
                    id = "gc_remote_q_1",
                    type = "GRAMMAR_CHALLENGE",
                    titleOrWord = "You ___ wear a helmet while riding.",
                    hintOrMeaning = "'Must' expresses strong obligation.",
                    category = "Modals",
                    options = listOf("can", "must", "might", "could"),
                    correctIndex = 1,
                    extraData = "gc_pack_remote_1",
                    createdBy = "Remote Teacher"
                )
            )
        )
        assertTrue(repository.grammarChallengePacks.value.any { it.id == "gc_pack_remote_1" && it.xpReward == 50 })
        val mergedQuestion = repository.grammarChallenges.value.firstOrNull { it.id == "gc_remote_q_1" }
        assertNotNull(mergedQuestion)
        assertEquals("gc_pack_remote_1", mergedQuestion?.packId)
        assertEquals(1, mergedQuestion?.correctIndex)

        // 5. Deleting a challenge pack removes the pack and cascades to its questions
        val removedIds = repository.deleteGrammarChallengePack(createdPack.id)
        assertEquals(2, removedIds.size)
        assertFalse(repository.grammarChallengePacks.value.any { it.id == createdPack.id })
        assertTrue(repository.grammarChallenges.value.none { it.packId == createdPack.id })
    }

    @Test
    fun `fast vocabulary packs default counts, multi-question CRUD, progress tracking, remote sync, and cascade delete`() {
        val repository = LinguaQuestRepository()

        // 1. Default 4 challenge packs match screenshot defaults (Easy 10/60s/+40XP, Medium 15/90s/+60XP, Hard 20/120s/+80XP, Mixed 15/90s/+70XP)
        val packs = repository.fastVocabularyPacks.value
        assertEquals(4, packs.size)
        assertEquals(10, repository.fastVocabularyChallenges.value.count { it.packId == "fv_pack_easy" })
        assertEquals(15, repository.fastVocabularyChallenges.value.count { it.packId == "fv_pack_medium" })
        assertEquals(20, repository.fastVocabularyChallenges.value.count { it.packId == "fv_pack_hard" })
        assertEquals(15, repository.fastVocabularyChallenges.value.count { it.packId == "fv_pack_mixed" })

        val easyPack = packs.first { it.id == "fv_pack_easy" }
        assertEquals(60, easyPack.durationSeconds)
        assertEquals(40, easyPack.xpReward)

        // 2. Teacher adds a new challenge pack and edits its duration & XP
        val createdPack = repository.addFastVocabularyPack(
            title = "Idioms Blitz",
            description = "Common spoken English idioms.",
            themeStyle = "Mixed",
            durationSeconds = 75,
            xpReward = 90,
            createdBy = "Prof. Eleanor Vance"
        )
        assertTrue(repository.fastVocabularyPacks.value.any { it.id == createdPack.id && it.title == "Idioms Blitz" })

        repository.updateFastVocabularyPack(createdPack.copy(title = "Idioms & Phrasal Verbs", durationSeconds = 100, xpReward = 110))
        val updatedPack = repository.fastVocabularyPacks.value.first { it.id == createdPack.id }
        assertEquals("Idioms & Phrasal Verbs", updatedPack.title)
        assertEquals(100, updatedPack.durationSeconds)
        assertEquals(110, updatedPack.xpReward)

        // 3. Teacher adds many questions inside that single challenge pack
        val q1 = repository.addFastVocabularyChallenge(
            word = "Hit the books",
            prompt = "What does 'Hit the books' mean?",
            options = listOf("Study hard", "Throw textbooks", "Close the library", "Skip class"),
            correctIndex = 0,
            createdBy = "Prof. Eleanor Vance",
            packId = createdPack.id
        )
        val q2 = repository.addFastVocabularyChallenge(
            word = "Piece of cake",
            prompt = "A 'Piece of cake' task is:",
            options = listOf("Very difficult", "Very easy", "Sweet food only", "Impossible to finish"),
            correctIndex = 1,
            createdBy = "Prof. Eleanor Vance",
            packId = createdPack.id
        )
        val questionsInPack = repository.fastVocabularyChallenges.value.filter { it.packId == createdPack.id }
        assertEquals(2, questionsInPack.size)
        assertEquals(0, questionsInPack.first { it.id == q1.id }.correctIndex)
        assertEquals(1, questionsInPack.first { it.id == q2.id }.correctIndex)

        // 4. Student completing a challenge updates My Progress stats
        repository.recordFastVocabularyResult(
            packId = createdPack.id,
            correctCount = 9,
            totalCount = 10,
            xpAwarded = 95
        )
        val progress = repository.fastVocabularyProgress.value
        assertTrue(createdPack.id in progress.playedPackIds)
        assertEquals(95, progress.totalXpEarned)
        assertEquals(90, progress.bestScorePercent)

        // 5. Remote merge syncs FAST_VOCABULARY_PACK and scoped FAST_VOCABULARY questions
        repository.mergeRemoteGameChallenges(
            listOf(
                com.example.data.model.SupabaseGameChallenge(
                    id = "fv_pack_remote_1",
                    type = "FAST_VOCABULARY_PACK",
                    titleOrWord = "Exam Boost",
                    hintOrMeaning = "High-frequency academic words.",
                    category = "Hard",
                    correctIndex = 85,
                    extraData = "90",
                    createdBy = "Remote Teacher"
                ),
                com.example.data.model.SupabaseGameChallenge(
                    id = "fv_remote_q_1",
                    type = "FAST_VOCABULARY",
                    titleOrWord = "Lucid",
                    hintOrMeaning = "Choose the meaning of 'Lucid':",
                    options = listOf("Obscure", "Clear & easy to understand", "Verbose", "Rushed"),
                    correctIndex = 1,
                    extraData = "fv_pack_remote_1",
                    createdBy = "Remote Teacher"
                )
            )
        )
        val remotePack = repository.fastVocabularyPacks.value.firstOrNull { it.id == "fv_pack_remote_1" }
        assertNotNull(remotePack)
        assertEquals(90, remotePack?.durationSeconds)
        assertEquals(85, remotePack?.xpReward)

        val remoteQ = repository.fastVocabularyChallenges.value.firstOrNull { it.id == "fv_remote_q_1" }
        assertNotNull(remoteQ)
        assertEquals("fv_pack_remote_1", remoteQ?.packId)
        assertEquals(1, remoteQ?.correctIndex)

        // 6. Deleting a challenge pack removes it and cascades to its questions
        val removedIds = repository.deleteFastVocabularyPack(createdPack.id)
        assertEquals(2, removedIds.size)
        assertFalse(repository.fastVocabularyPacks.value.any { it.id == createdPack.id })
        assertTrue(repository.fastVocabularyChallenges.value.none { it.packId == createdPack.id })
    }

    @Test
    fun `vocabulary challenge defaults, 6-activity CRUD, mode config, progress, and remote sync`() {
        val repository = LinguaQuestRepository(null)

        // 1. All 6 activity modes (including Antonyms) are present and have at least 6 default items each
        val allTypes = com.example.data.model.VocabularyActivityType.values()
        assertEquals(6, allTypes.size)
        assertTrue(com.example.data.model.VocabularyActivityType.ANTONYMS in allTypes)
        val initialChallenges = repository.wordMatchChallenges.value
        allTypes.forEach { type ->
            val count = initialChallenges.count {
                com.example.data.model.VocabularyActivityType.fromName(it.activityType) == type
            }
            assertTrue("Expected at least 6 items for ${type.name}, got $count", count >= 6)
        }
        assertEquals(6, repository.vocabularyModeConfigs.value.size)
        assertTrue(repository.vocabularyModeConfigs.value.all { it.isEnabled })

        // 2. Teacher creates & updates items across all 6 activities
        val picItem = repository.addWordMatchChallenge(
            word = "Microscope",
            definition = "Instrument used to see tiny objects",
            category = "Science",
            createdBy = "Prof. Eleanor Vance",
            activityType = com.example.data.model.VocabularyActivityType.PICTURE_MATCHING.name,
            pictureEmoji = "🔬",
            distractors = listOf("Telescope", "Compass", "Anchor")
        )
        val synItem = repository.addWordMatchChallenge(
            word = "Candid",
            definition = "Truthful and straightforward",
            category = "Adjectives",
            createdBy = "Prof. Eleanor Vance",
            activityType = com.example.data.model.VocabularyActivityType.SYNONYMS.name,
            synonym = "Honest",
            distractors = listOf("Secretive", "Timid", "Unclear")
        )
        val oppItem = repository.addWordMatchChallenge(
            word = "Abundant",
            definition = "Existing in large quantities",
            category = "Adjectives",
            createdBy = "Prof. Eleanor Vance",
            activityType = com.example.data.model.VocabularyActivityType.OPPOSITE_WORDS.name,
            antonym = "Scarce",
            distractors = listOf("Plentiful", "Bright", "Calm")
        )
        val antItem = repository.addWordMatchChallenge(
            word = "Benevolent",
            definition = "Well meaning and kindly",
            category = "Character",
            createdBy = "Prof. Eleanor Vance",
            activityType = com.example.data.model.VocabularyActivityType.ANTONYMS.name,
            antonym = "Cruel",
            distractors = listOf("Kind", "Generous", "Gentle")
        )
        val scrItem = repository.addWordMatchChallenge(
            word = "Lantern",
            definition = "Portable lamp with a protective case",
            category = "Everyday",
            createdBy = "Prof. Eleanor Vance",
            activityType = com.example.data.model.VocabularyActivityType.WORD_SCRAMBLE.name,
            pictureEmoji = "🏮",
            scrambleHint = "Handheld glowing light used outdoors"
        )

        repository.updateWordMatchChallenge(synItem.copy(synonym = "Frank"))
        val updatedSyn = repository.wordMatchChallenges.value.first { it.id == synItem.id }
        assertEquals("Frank", updatedSyn.synonym)
        assertEquals(3, picItem.distractors.size)
        assertEquals("Scarce", oppItem.antonym)
        assertEquals("Cruel", antItem.antonym)
        assertEquals(com.example.data.model.VocabularyActivityType.ANTONYMS.name, antItem.activityType)
        assertEquals("Handheld glowing light used outdoors", scrItem.scrambleHint)

        // Delete item
        repository.deleteWordMatchChallenge(oppItem.id)
        assertFalse(repository.wordMatchChallenges.value.any { it.id == oppItem.id })

        // 3. Mode config management & bounds clamping
        val picMode = repository.vocabularyModeConfigs.value.first {
            it.activityType == com.example.data.model.VocabularyActivityType.PICTURE_MATCHING
        }
        repository.updateVocabularyModeConfig(
            picMode.copy(title = "Visual Explorer", xpReward = 999, questionsPerRound = 0, isEnabled = false)
        )
        val updatedPicMode = repository.vocabularyModeConfigs.value.first {
            it.activityType == com.example.data.model.VocabularyActivityType.PICTURE_MATCHING
        }
        assertEquals("Visual Explorer", updatedPicMode.title)
        assertEquals(500, updatedPicMode.xpReward)
        assertEquals(1, updatedPicMode.questionsPerRound)
        assertFalse(updatedPicMode.isEnabled)

        // Antonyms mode config toggle & XP reward update
        val antMode = repository.vocabularyModeConfigs.value.first {
            it.activityType == com.example.data.model.VocabularyActivityType.ANTONYMS
        }
        repository.updateVocabularyModeConfig(antMode.copy(xpReward = 75, questionsPerRound = 8))
        val updatedAntMode = repository.vocabularyModeConfigs.value.first {
            it.activityType == com.example.data.model.VocabularyActivityType.ANTONYMS
        }
        assertEquals(75, updatedAntMode.xpReward)
        assertEquals(8, updatedAntMode.questionsPerRound)

        // 4. Progress tracking
        repository.recordVocabularyChallengeResult(
            activityType = com.example.data.model.VocabularyActivityType.WORD_SCRAMBLE,
            correctCount = 4,
            totalCount = 5,
            xpAwarded = 55
        )
        repository.recordVocabularyChallengeResult(
            activityType = com.example.data.model.VocabularyActivityType.ANTONYMS,
            correctCount = 5,
            totalCount = 5,
            xpAwarded = 75
        )
        val progress = repository.vocabularyChallengeProgress.value
        assertTrue(com.example.data.model.VocabularyActivityType.WORD_SCRAMBLE.name in progress.completedModes)
        assertTrue(com.example.data.model.VocabularyActivityType.ANTONYMS.name in progress.completedModes)
        assertEquals(2, progress.totalRoundsPlayed)
        assertEquals(130, progress.totalXpEarned)
        assertEquals(100, progress.bestAccuracyPercent)

        // 5. Bulk CSV import recognizes Antonyms mode distinctly from Opposite Words
        val sampleCsv = com.example.util.GameExcelImportParser.getSampleCsv(
            com.example.util.BulkImportGameType.WORD_MATCH
        )
        val parsed = com.example.util.GameExcelImportParser.parseFromText(
            rawText = sampleCsv,
            gameType = com.example.util.BulkImportGameType.WORD_MATCH
        ).filterIsInstance<com.example.util.ParsedGameImportRow.WordMatchRow>()
        val parsedAntonym = parsed.firstOrNull {
            it.activityType == com.example.data.model.VocabularyActivityType.ANTONYMS
        }
        assertNotNull("Expected Antonyms row in sample CSV", parsedAntonym)
        assertEquals("Victory", parsedAntonym?.word)
        assertEquals("Defeat", parsedAntonym?.antonym)
    }

    @Test
    fun testAchievementBadgesUpdateDynamicallyWithStudentProgress() {
        val repository = LinguaQuestRepository(null)

        // New student starts with beginner stats -> XP Grandmaster & Pronunciation Ace are NOT pre-unlocked
        repository.registerStudent(
            name = "Neha Baruah",
            email = "neha@linguaquest.edu",
            batch = "Class 9",
            securityPin = "1234"
        )
        val initialBadges = repository.badges.value
        assertEquals(6, initialBadges.size)
        assertTrue(initialBadges.none { it.isUnlocked })
        assertFalse(initialBadges.first { it.id == "b6" }.isUnlocked)

        // Adding XP pushes XP Grandmaster progress up and unlocks at >= 2000 XP
        repository.addRewards(xp = 1950, coins = 100) // total XP = 2050
        val afterXp = repository.badges.value.first { it.id == "b6" }
        assertTrue(afterXp.isUnlocked)
        assertEquals(1.0f, afterXp.progress)

        // Updating CEFR scores >= 90 unlocks Pronunciation Ace & Word Wizard
        repository.runCefrDiagnostic(
            speaking = 88,
            pronunciation = 92,
            fluency = 86,
            grammar = 85,
            vocab = 88,
            listening = 85
        )
        val afterDiagnostic = repository.badges.value
        assertTrue(afterDiagnostic.first { it.id == "b5" }.isUnlocked)
        assertTrue(afterDiagnostic.first { it.id == "b3" }.isUnlocked)
    }

    @Test
    fun testNovaTeacherPedagogyCorrectionsTopicFocusAndSummary() {
        val introTopic = com.example.data.model.SpeakingPrompt(
            id = "topic_intro_teacher",
            title = "Introduction",
            category = "Greetings",
            question = "What is your name?",
            followUpTip = "Introduce yourself in a clear sentence.",
            recommendedKeywords = listOf("my name is", "years old", "class")
        )

        // 1. Grammar correction: "My name Ali." -> "My name is Ali."
        val eval1 = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "My name Ali.",
            topic = introTopic,
            previousMessages = emptyList(),
            lastNovaQuestion = "What is your name?",
            baseEval = com.example.service.EvaluationEngine.evaluateSpeech("My name Ali."),
            currentTurn = 1,
            targetTurns = 5
        )
        assertEquals("My name is Ali.", eval1.correctedSentence)
        assertTrue(eval1.aiCoachResponse.orEmpty().contains("My name is Ali."))
        assertEquals(1, eval1.followUpQuestion.orEmpty().count { it == '?' })
        assertFalse(eval1.isSessionSummary)

        // 2. Natural expression: "I study in class 9." -> "I am in Class 9."
        val eval2 = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "I study in class 9.",
            topic = introTopic,
            previousMessages = emptyList(),
            lastNovaQuestion = "Which class do you study in?",
            baseEval = com.example.service.EvaluationEngine.evaluateSpeech("I study in class 9."),
            currentTurn = 3,
            targetTurns = 5
        )
        assertNull(eval2.correctedSentence)
        assertEquals("I am in Class 9.", eval2.naturalExpression)
        assertTrue(eval2.aiCoachResponse.orEmpty().contains("I am in Class 9."))
        assertEquals(1, eval2.followUpQuestion.orEmpty().count { it == '?' })

        // 3. Strict Topic Adherence on "My School": even if student mentions cricket, guide back to school
        val schoolTopic = com.example.data.model.SpeakingPrompt(
            id = "topic_school",
            title = "My School",
            category = "School Life",
            question = "Which class do you study in at school?",
            followUpTip = "Talk about your school classes, friends, and teachers.",
            recommendedKeywords = listOf("school", "subject", "teacher", "friends")
        )
        val schoolEval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "I like playing cricket with friends.",
            topic = schoolTopic,
            previousMessages = emptyList(),
            lastNovaQuestion = "What do you enjoy during break time?",
            baseEval = com.example.service.EvaluationEngine.evaluateSpeech("I like playing cricket with friends."),
            currentTurn = 2,
            targetTurns = 5
        )
        assertTrue(schoolEval.followUpQuestion.orEmpty().contains("school", ignoreCase = true))
        assertEquals(1, schoolEval.followUpQuestion.orEmpty().count { it == '?' })

        // 4. Session Completion after 5 turns -> performance summary + 2-3 suggestions + topic prompt
        val summaryEval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "I wake up in morning at 7 am.",
            topic = com.example.data.model.SpeakingPrompt(
                id = "topic_routine",
                title = "Daily Routine",
                category = "Time Words",
                question = "What time do you wake up?",
                followUpTip = "Use 'at' for clock times and 'in the morning' for mornings.",
                recommendedKeywords = listOf("wake up", "in the morning", "at 7 AM")
            ),
            previousMessages = listOf(
                com.example.data.model.NovaChatMessage(isNova = false, text = "I wake up at 6 AM."),
                com.example.data.model.NovaChatMessage(isNova = true, text = "Great!", evaluation = eval1)
            ),
            lastNovaQuestion = "What do you do in the morning?",
            baseEval = com.example.service.EvaluationEngine.evaluateSpeech("I wake up in morning at 7 am."),
            currentTurn = 5,
            targetTurns = 5
        )
        assertTrue(summaryEval.isSessionSummary)
        assertTrue(summaryEval.improvementSuggestions.size in 2..3)
        assertEquals("Would you like to practise another topic?", summaryEval.followUpQuestion)
        assertTrue(summaryEval.aiCoachResponse.orEmpty().contains("Would you like to practise another topic?"))
    }

    @Test
    fun testNovaMandatoryCorrectionFormatAndGrammarEvaluationRules() {
        val routineTopic = com.example.data.model.SpeakingPrompt(
            id = "topic_routine_strict",
            title = "Daily Routine",
            category = "Habits",
            question = "When do you usually go to school?",
            followUpTip = "Use simple present tense for daily habits.",
            recommendedKeywords = listOf("go to school", "every day", "morning")
        )

        // 1. Classic mistake from spec: "I am go to school every day."
        val errEval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "I am go to school every day.",
            topic = routineTopic,
            previousMessages = emptyList(),
            lastNovaQuestion = "When do you usually go to school?",
            baseEval = com.example.service.EvaluationEngine.evaluateSpeech("I am go to school every day."),
            currentTurn = 1,
            targetTurns = 6,
            isVoiceInput = false
        )
        assertTrue(errEval.hasGrammarMistake)
        assertEquals("I go to school every day.", errEval.correctedSentence)
        assertNotNull(errEval.grammarExplanation)
        val reply = errEval.aiCoachResponse.orEmpty()
        assertTrue(reply.contains("❌ Your Sentence: \"I am go to school every day.\""))
        assertTrue(reply.contains("✅ Correct Sentence: \"I go to school every day.\""))
        assertTrue(reply.contains("📖 Explanation:"))
        assertTrue(reply.contains("🌟 Natural English: \"I go to school daily.\""))
        assertFalse(reply.startsWith("Excellent", ignoreCase = true))
        assertEquals(1, errEval.followUpQuestion.orEmpty().count { it == '?' })

        // Audio prompt should cleanly strip emojis for TTS
        val ttsPrompt = com.example.service.HumanConversationEngine.buildSpokenAudioPrompt(reply, errEval)
        assertFalse(ttsPrompt.contains("❌"))
        assertFalse(ttsPrompt.contains("✅"))
        assertFalse(ttsPrompt.contains("📖"))
        assertFalse(ttsPrompt.contains("🌟"))
        assertTrue(ttsPrompt.contains("I go to school every day."))

        // 2. Spelling + Past tense errors in typed response
        val spellEval = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "I go to scool every day.",
            topic = routineTopic,
            isVoiceInput = false
        )
        assertTrue(spellEval.hasError)
        assertEquals("I go to school every day.", spellEval.correctedSentence)

        val didnWentEval = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "I didn't went home yesterday.",
            topic = routineTopic,
            isVoiceInput = false
        )
        assertTrue(didnWentEval.hasError)
        assertEquals("I didn't go home yesterday.", didnWentEval.correctedSentence)

        val agreeEval = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "She don't like waking up early.",
            topic = routineTopic,
            isVoiceInput = false
        )
        assertTrue(agreeEval.hasError)
        assertEquals("She doesn't like waking up early.", agreeEval.correctedSentence)

        // 3. Correct sentence -> appreciated, confirmed grammatically correct, no invented mistakes
        val correctEval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "I go to school every day at 8 AM.",
            topic = routineTopic,
            previousMessages = emptyList(),
            lastNovaQuestion = "When do you usually go to school?",
            baseEval = com.example.service.EvaluationEngine.evaluateSpeech("I go to school every day at 8 AM."),
            currentTurn = 2,
            targetTurns = 6,
            isVoiceInput = false
        )
        assertFalse(correctEval.hasGrammarMistake)
        assertNull(correctEval.correctedSentence)
        assertTrue(correctEval.aiCoachResponse.orEmpty().contains("grammatically correct", ignoreCase = true))
        assertFalse(correctEval.aiCoachResponse.orEmpty().contains("❌ Your Sentence:"))
        assertEquals(1, correctEval.followUpQuestion.orEmpty().count { it == '?' })

        // 4. Voice STT tolerance in deterministic analyzer: lowercase / missing punctuation on correct sentence is NOT flagged,
        //    while genuine grammar error in voice STT IS flagged.
        val voiceCorrectDet = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "i go to school every day",
            topic = routineTopic,
            isVoiceInput = true
        )
        assertFalse("Unexpected grammar error: $voiceCorrectDet", voiceCorrectDet.hasError)
        assertNull(voiceCorrectDet.correctedSentence)

        val voiceErrorDet = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "i am go to school every day",
            topic = routineTopic,
            isVoiceInput = true
        )
        assertTrue(voiceErrorDet.hasError)
        assertEquals("I go to school every day.", voiceErrorDet.correctedSentence)
    }

    @Test
    fun testNovaVoicePersonaResolutionAndProperties() {
        assertEquals(com.example.service.NovaVoicePersona.ANANYA, com.example.service.NovaVoicePersona.fromId(null))
        assertEquals(com.example.service.NovaVoicePersona.ANANYA, com.example.service.NovaVoicePersona.fromId("unknown"))
        assertEquals(com.example.service.NovaVoicePersona.PRIYA, com.example.service.NovaVoicePersona.fromId("priya"))
        assertEquals(com.example.service.NovaVoicePersona.MEERA, com.example.service.NovaVoicePersona.fromId("MEERA"))
        assertEquals(com.example.service.NovaVoicePersona.CLARA, com.example.service.NovaVoicePersona.fromId("clara"))
        assertEquals(com.example.service.NovaVoicePersona.EMMA, com.example.service.NovaVoicePersona.fromId("EMMA"))
        assertEquals(com.example.service.NovaVoicePersona.SOPHIA, com.example.service.NovaVoicePersona.fromId("sophia"))
        assertEquals(com.example.service.NovaVoicePersona.GRACE, com.example.service.NovaVoicePersona.fromId("grace"))

        assertEquals("Ananya", com.example.service.NovaVoicePersona.ANANYA.displayName)
        assertEquals("Priya", com.example.service.NovaVoicePersona.PRIYA.displayName)
        assertEquals("Meera", com.example.service.NovaVoicePersona.MEERA.displayName)
        assertEquals("Clara", com.example.service.NovaVoicePersona.CLARA.displayName)
        assertEquals("Emma", com.example.service.NovaVoicePersona.EMMA.displayName)
        assertEquals("Sophia", com.example.service.NovaVoicePersona.SOPHIA.displayName)
        assertEquals("Grace", com.example.service.NovaVoicePersona.GRACE.displayName)

        assertEquals(com.example.service.NovaVoicePersona.ANANYA, com.example.service.NovaVoicePersona.DEFAULT)
        assertEquals(com.example.service.NovaVoicePersona.ANANYA, com.example.service.NovaVoicePersona.entries.first())

        assertTrue(com.example.service.NovaVoicePersona.entries.filter { it.isIndianVoice }.all {
            it.stylePrompt.contains("Indian", ignoreCase = true) && it.localeBadge == "en-IN"
        })
        assertTrue(com.example.service.NovaVoicePersona.entries.filter { !it.isIndianVoice && !it.isAssameseVoice }.all {
            it.stylePrompt.contains("English", ignoreCase = true) && it.localeBadge in listOf("en-GB", "en-US", "en-AU")
        })
        // Keep Android neural pitch within natural studio range (<= 1.05f) to avoid robotic vocoder artifacts
        assertTrue(com.example.service.NovaVoicePersona.entries.all { it.basePitch in 0.95f..1.05f })
        // Keep default persona speaking rates unhurried & natural (<= 0.90f) so AI never sounds rushed
        assertTrue(com.example.service.NovaVoicePersona.entries.all { it.baseRate in 0.80f..0.90f })
        assertEquals(com.example.service.VoiceSpeedPreset.NATURAL, com.example.service.VoiceSpeedPreset.fromId(null))
        assertEquals(com.example.service.VoiceSpeedPreset.RELAXED, com.example.service.VoiceSpeedPreset.fromId("relaxed"))
        assertTrue(com.example.service.VoiceSpeedPreset.NATURAL.cloudSpeed < 1.0f)
    }

    @Test
    fun testPcmAudioPayloadAndFemaleVoiceSignatures() {
        // 1. Raw PCM respects sample rate parameter in mimeType and enforces even 16-bit frame alignment
        val rawOddPcm = byteArrayOf(1, 2, 3, 4, 5)
        val rawParsed = com.example.service.TtsManager.extractPcmFromAudioPayload(
            rawBytes = rawOddPcm,
            mimeType = "audio/L16;codec=pcm;rate=24000"
        )
        assertEquals(24000, rawParsed.sampleRate)
        assertEquals(4, rawParsed.pcmBytes.size)

        // 2. RIFF/WAVE header is cleanly stripped and header sample rate (22050 Hz) is parsed
        val wavBytes = ByteArray(48)
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(wavBytes, 0)
        "WAVE".toByteArray(Charsets.US_ASCII).copyInto(wavBytes, 8)
        "fmt ".toByteArray(Charsets.US_ASCII).copyInto(wavBytes, 12)
        // 22050 = 0x00005622 little-endian at offset 24..27
        wavBytes[24] = 0x22.toByte()
        wavBytes[25] = 0x56.toByte()
        wavBytes[26] = 0x00
        wavBytes[27] = 0x00
        "data".toByteArray(Charsets.US_ASCII).copyInto(wavBytes, 36)
        wavBytes[44] = 10
        wavBytes[45] = 20
        wavBytes[46] = 30
        wavBytes[47] = 40

        val wavParsed = com.example.service.TtsManager.extractPcmFromAudioPayload(wavBytes, "audio/wav")
        assertEquals(22050, wavParsed.sampleRate)
        assertEquals(4, wavParsed.pcmBytes.size)
        assertEquals(10.toByte(), wavParsed.pcmBytes[0])

        // 3. Female signature matching avoids substring collisions ("samantha" vs "man", "default" vs "ef")
        assertTrue(com.example.service.TtsManager.isConfirmedFemaleSignature("en-in-x-enc-local"))
        assertTrue(com.example.service.TtsManager.isConfirmedFemaleSignature("en-in-x-ene-network"))
        assertTrue(com.example.service.TtsManager.isConfirmedFemaleSignature("en-us-samantha"))
        assertFalse(com.example.service.TtsManager.isConfirmedFemaleSignature("en-in-x-end-local"))
        assertFalse(com.example.service.TtsManager.isConfirmedFemaleSignature("default-voice"))
        assertFalse(com.example.service.TtsManager.isConfirmedFemaleSignature("en-in-rishi"))
    }

    @Test
    fun testNovaAssistantBrainEngagingRepliesRoleplayAndQuickReplies() {
        // 1. Warm greeting uses selected persona name & student first name
        val greeting = com.example.service.NovaAssistantBrain.generateSmartReply(
            prompt = "Hi Nova",
            mode = "General AI",
            studentName = "Riya Sharma",
            chatHistory = emptyList(),
            persona = com.example.service.NovaVoicePersona.PRIYA
        )
        assertTrue(greeting.contains("Riya"))
        assertFalse(greeting.contains("On-Device Tutor mode", ignoreCase = true))

        // 2. Boredom handling offers fun challenges
        val funReply = com.example.service.NovaAssistantBrain.generateSmartReply(
            prompt = "This is boring",
            mode = "General AI",
            studentName = "Aarav",
            chatHistory = emptyList(),
            persona = com.example.service.NovaVoicePersona.ANANYA
        )
        assertTrue(funReply.contains("Roleplay", ignoreCase = true))
        assertTrue(funReply.contains("Tongue Twister", ignoreCase = true))

        // 3. Multi-turn Roleplay stays in character
        val cafeStart = com.example.service.NovaAssistantBrain.generateSmartReply(
            prompt = "Let's do a café order roleplay!",
            mode = "Roleplay",
            studentName = "Riya",
            chatHistory = emptyList(),
            persona = com.example.service.NovaVoicePersona.ANANYA
        )
        assertTrue(cafeStart.contains("barista", ignoreCase = true))

        val cafeTurn2 = com.example.service.NovaAssistantBrain.generateSmartReply(
            prompt = "Hi! Can I please get one iced latte?",
            mode = "Roleplay",
            studentName = "Riya",
            chatHistory = listOf(
                com.example.data.model.NovaChatMessage(isNova = true, text = cafeStart)
            ),
            persona = com.example.service.NovaVoicePersona.ANANYA
        )
        assertTrue(cafeTurn2.contains("Coach note", ignoreCase = true))

        // 4. Upgrade My English coaching
        val upgrade = com.example.service.NovaAssistantBrain.generateSmartReply(
            prompt = "Upgrade my sentence: I am good in English and I do hard work.",
            mode = "General AI",
            studentName = "Riya",
            chatHistory = emptyList()
        )
        assertTrue(upgrade.contains("good at English", ignoreCase = true))

        // 5. Grammar fix strips command prefix cleanly
        val grammarFix = com.example.service.NovaAssistantBrain.generateSmartReply(
            prompt = "Fix this: I am go to school every day.",
            mode = "Grammar Fix",
            studentName = "Riya",
            chatHistory = emptyList()
        )
        assertTrue(grammarFix.contains("I go to school every day."))

        // 6. Context-aware quick replies adapt to conversation context
        val cafeChips = com.example.service.NovaAssistantBrain.getQuickReplies(
            mode = "Roleplay",
            lastNovaText = cafeStart,
            hasUserMessages = true
        )
        assertTrue(cafeChips.isNotEmpty())
        assertTrue(cafeChips.any { it.first.contains("coffee", ignoreCase = true) || it.first.contains("bill", ignoreCase = true) })
    }

    @Test
    fun testQuestionTranslationAndExampleAnswersMatchExactQuestion() {
        // 1. "What is your name?" must return direct name-answering examples
        val nameExamples = com.example.util.ExampleAnswerGenerator.generateForQuestion("What is your name?")
        assertEquals(2, nameExamples.size)
        assertTrue(nameExamples.any { it.contains("My name is", ignoreCase = true) || it.contains("I'm", ignoreCase = true) })

        // 2. "Hello! How are you?" must translate cleanly with real Romanized pronunciation and matching Bengali/Hindi
        val greetingTrans = com.example.util.AssameseTranslator.translate("Hello! How are you?")
        assertEquals("নমস্কাৰ! আপুনি কেনে আছে?", greetingTrans.assameseText)
        assertEquals("Nomoxkar! Aapuni kene aase?", greetingTrans.transliteration)
        assertFalse(greetingTrans.assameseText.contains("স্কুল"))

        val greetingGuidance = com.example.util.AssameseTranslator.getBengaliHindiGuidance("Hello! How are you?")
        assertTrue(greetingGuidance.contains("আপনি কেমন আছেন"))
        assertTrue(greetingGuidance.contains("आप कैसे हैं"))

        // 3. Passing customAssamese must NOT inject fake placeholder transliteration
        val schoolCustom = com.example.util.AssameseTranslator.translate(
            "When do you usually go to school?",
            "তুমি সাধাৰণতে কেতিয়া স্কুললৈ যোৱা?"
        )
        assertFalse(schoolCustom.transliteration.contains("Assamese Meaning"))
        assertTrue(schoolCustom.transliteration.contains("school-loi", ignoreCase = true))
    }

    @Test
    fun testAdventureTreasureChestLockedUntilAllTasksCompleted() {
        val repository = LinguaQuestRepository(null)
        val vocabWorld = repository.adventureWorlds.value.first { it.id == "world_vocab" }
        assertTrue(vocabWorld.levels.isNotEmpty())

        // 1. Before completing all levels in Vocabulary Island, chest claim MUST fail and award 0 XP/Coins
        val initialXp = repository.adventureProgress.value.totalXp
        val initialCoins = repository.adventureProgress.value.totalCoins
        assertFalse(repository.isAdventureWorldTasksCompleted(vocabWorld))
        assertFalse(repository.claimAdventureChest("world_vocab", 50, 25))
        assertEquals(initialXp, repository.adventureProgress.value.totalXp)
        assertEquals(initialCoins, repository.adventureProgress.value.totalCoins)
        assertFalse(repository.adventureProgress.value.claimedChestWorldIds.contains("world_vocab"))

        // 2. Completing only the first level is still NOT enough to claim chest loot
        val firstLevel = vocabWorld.levels.first()
        firstLevel.missions.forEach { m ->
            repository.completeAdventureMission(vocabWorld.id, firstLevel.id, m.id, 90)
        }
        val midWorld = repository.adventureWorlds.value.first { it.id == "world_vocab" }
        assertFalse(repository.isAdventureWorldTasksCompleted(midWorld))
        assertFalse(repository.claimAdventureChest("world_vocab", 50, 25))

        // 3. Completing ALL remaining levels unlocks the treasure chest loot (one-time claim)
        vocabWorld.levels.drop(1).forEach { lvl ->
            lvl.missions.forEach { m ->
                repository.completeAdventureMission(vocabWorld.id, lvl.id, m.id, 90)
            }
        }
        val completedWorld = repository.adventureWorlds.value.first { it.id == "world_vocab" }
        assertTrue(repository.isAdventureWorldTasksCompleted(completedWorld))

        val beforeClaimXp = repository.adventureProgress.value.totalXp
        val beforeClaimCoins = repository.adventureProgress.value.totalCoins
        assertTrue(repository.claimAdventureChest("world_vocab", 50, 25))
        assertEquals(beforeClaimXp + 50, repository.adventureProgress.value.totalXp)
        assertEquals(beforeClaimCoins + 25, repository.adventureProgress.value.totalCoins)
        assertTrue(repository.adventureProgress.value.claimedChestWorldIds.contains("world_vocab"))

        // 4. Duplicate claim fails cleanly
        assertFalse(repository.claimAdventureChest("world_vocab", 50, 25))
    }

    @Test
    fun testLongAnswerExamCreationSubmissionAndTeacherGrading() {
        val repository = LinguaQuestRepository(null)

        val mcqQ = com.example.data.model.ExamQuestion(
            id = "q_mcq_1",
            question = "Choose the correct verb: 'She ___ to school every day.'",
            options = listOf("go", "goes", "going", "gone"),
            correctOptionIndex = 1,
            marks = 5,
            questionType = com.example.data.model.ExamQuestionType.MCQ
        )
        val longQ = com.example.data.model.ExamQuestion(
            id = "q_long_1",
            question = "Write a short paragraph explaining why daily English reading improves fluency.",
            marks = 15,
            questionType = com.example.data.model.ExamQuestionType.LONG_ANSWER,
            expectedAnswer = "Daily reading builds vocabulary, grammar intuition, and sentence rhythm."
        )

        val exam = repository.createExam(
            title = "Comprehension & Essay Exam",
            description = "Answer both MCQ and written questions.",
            teacherName = "Prof. Eleanor Vance",
            targetClass = "Class 10",
            subjectCategory = "English Grammar",
            durationMinutes = 25,
            passingPercentage = 60,
            questions = listOf(mcqQ, longQ)
        )

        assertEquals(20, exam.totalMarks)
        assertEquals(1, exam.mcqCount)
        assertEquals(1, exam.longQuestionCount)
        assertTrue(exam.hasLongQuestions)
        assertEquals("1 MCQ + 1 Written", exam.questionBreakdownLabel)

        val submission = repository.submitExam(
            examId = exam.id,
            studentId = "stu_10",
            studentName = "Alex Morgan",
            studentClass = "Class 10",
            studentAvatar = "🦉",
            selectedAnswers = mapOf("q_mcq_1" to 1),
            writtenAnswers = mapOf(
                "q_long_1" to "Reading English books daily exposes learners to natural phrasing and strengthens vocabulary."
            ),
            timeTakenSeconds = 420
        )

        assertEquals("PENDING_REVIEW", submission.gradingStatus)
        assertEquals(5, submission.scoreObtained)
        assertEquals(20, submission.totalMarks)
        assertFalse(submission.isPassed)
        assertTrue(submission.writtenAnswers["q_long_1"]?.contains("vocabulary") == true)

        val graded = repository.gradeExamSubmission(
            submissionId = submission.id,
            longAnswerScores = mapOf("q_long_1" to 13),
            teacherFeedback = "Well-structured answer with clear examples!"
        )

        assertNotNull(graded)
        assertEquals("GRADED", graded!!.gradingStatus)
        assertEquals(18, graded.scoreObtained)
        assertEquals(20, graded.totalMarks)
        assertEquals(90, graded.percentage)
        assertTrue(graded.isPassed)
        assertEquals("A+", graded.grade)
        assertEquals("A+", com.example.data.model.ExamSubmission.normalizeGrade("O", 90))
        assertEquals(13, graded.longAnswerScores["q_long_1"])
        assertEquals("Well-structured answer with clear examples!", graded.teacherFeedback)
    }

    @Test
    fun testFastSpeechStartOfflineVoicePriorityAndCloudDeadline() {
        // 1. Offline local female voice outscores network-buffered female voice to avoid start-of-speech buffering lag
        val offlineScore = com.example.service.TtsManager.scoreVoiceSignature(
            descriptor = "en-in-x-enc-local female neural",
            country = "IN",
            quality = android.speech.tts.Voice.QUALITY_HIGH,
            isNetworkRequired = false,
            preferredCountry = "IN"
        )
        val networkScore = com.example.service.TtsManager.scoreVoiceSignature(
            descriptor = "en-in-x-ene-network female neural",
            country = "IN",
            quality = android.speech.tts.Voice.QUALITY_VERY_HIGH,
            isNetworkRequired = true,
            preferredCountry = "IN"
        )
        assertTrue(offlineScore > networkScore)

        // 2. Cloud TTS first-chunk onset deadline stays tight so slow networks fall back immediately without dead silence
        assertTrue(com.example.service.TtsManager.CLOUD_FIRST_CHUNK_DEADLINE_MS in 800L..1500L)
        assertTrue(com.example.service.TtsManager.CLOUD_ASSAMESE_FIRST_CHUNK_DEADLINE_MS in 1500L..2800L)
    }

    @Test
    fun testAssameseFemaleVoiceFilteringAndPronunciationNormalization() {
        // 1. Confirmed female Indic Google TTS voices pass strictly
        assertTrue(com.example.service.TtsManager.isConfirmedFemaleSignature("bn-in-x-bnf-local"))
        assertTrue(com.example.service.TtsManager.isConfirmedFemaleSignature("bn-in-x-bnx-local"))
        assertTrue(com.example.service.TtsManager.isConfirmedFemaleSignature("as-in-x-asf-local"))

        // 2. Known male Bengali/Assamese Google TTS voices are strictly blocked
        assertFalse(com.example.service.TtsManager.isConfirmedFemaleSignature("bn-in-x-bin-local"))
        assertTrue(com.example.service.TtsManager.matchesMaleSignature("bn-in-x-bin-local"))
        assertFalse(com.example.service.TtsManager.isConfirmedFemaleSignature("bn-in-x-bnm-local"))
        assertTrue(com.example.service.TtsManager.matchesMaleSignature("bn-in-x-bnm-local"))
        assertFalse(com.example.service.TtsManager.isConfirmedFemaleSignature("bn-in-x-bnd-local"))
        assertTrue(com.example.service.TtsManager.matchesMaleSignature("bn-in-x-bnd-local"))
        assertFalse(com.example.service.TtsManager.isConfirmedFemaleSignature("bn-bd-x-ban-local"))
        assertTrue(com.example.service.TtsManager.matchesMaleSignature("bn-bd-x-ban-local"))

        // 3. Offline bn-IN fallback normalization converts Assamese-only glyphs cleanly so no letters are skipped
        val normalized = com.example.service.TtsManager.prepareAssameseForBengaliFallback(
            "নমস্কাৰ! হোৱা, জীৱন আৰু বুজি ল'ম।"
        )
        assertEquals("নমস্কার! হোয়া, জীবন আরু বুজি লম।", normalized)

        // 4. All three Assamese personas use unmistakably feminine Gemini neural voices
        val assameseVoices = listOf(
            com.example.service.NovaVoicePersona.BARNALI,
            com.example.service.NovaVoicePersona.JONALI,
            com.example.service.NovaVoicePersona.NAMRATA
        )
        assertTrue(assameseVoices.all { it.geminiVoiceName in setOf("Aoede", "Leda", "Zephyr") })
    }

    @Test
    fun testPureAssameseSanitizerRemovesBengaliMixing() {
        val mixed = "আপোনাৰ দিনটো এতিয়ালৈকে কেমন গৈছে? মোৰ লগত আপোনাৰ বিষয়ে একটু বলুন এবং ভালো থাকুন!"
        val cleaned = com.example.util.AssameseTranslator.enforcePureAssamese(mixed)
        assertFalse(cleaned.contains("কেমন"))
        assertFalse(cleaned.contains("একটু"))
        assertFalse(cleaned.contains("বলুন"))
        assertFalse(cleaned.contains("ভালো"))
        assertFalse(cleaned.contains('\u09B0')) // Never Bengali Ra
        assertTrue(cleaned.contains("কেনেকুৱা"))
        assertTrue(cleaned.contains("অলপ"))
        assertTrue(cleaned.contains("কওক"))
        assertTrue(cleaned.contains("মোক আপোনাৰ বিষয়ে"))

        // Valid Assamese classifier "এখন" (e.g. "a book") must remain untouched
        assertEquals("এখন কিতাপ", com.example.util.AssameseTranslator.enforcePureAssamese("এখন কিতাপ"))
    }

    @Test
    fun testTargetPhrasePronunciationScoringForBattleAndDrills() {
        val battleTarget = "Careful climbers crossed the narrow wooden bridge"

        // 1. Voice STT returns lowercase without punctuation — should still earn high pronunciation & overall score
        val passingEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "careful climbers crossed the narrow wooden bridge",
            targetPhrase = battleTarget
        )
        assertTrue(passingEval.pronunciationScore >= 95)
        assertTrue(passingEval.overallScore >= 85)
        assertTrue(passingEval.phonemeAccuracy.all { it.second })
        assertTrue(passingEval.detectedWeakWords.isEmpty())

        // 2. Unrelated speech against a target phrase scores low and lists missed words
        val missEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "hello world today",
            targetPhrase = battleTarget
        )
        assertTrue(missEval.pronunciationScore <= 35)
        assertEquals(7, missEval.detectedWeakWords.size)

        // 3. Single-word Speaking Practice drill ("Specifically") from lowercase STT
        val singleWordEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "specifically",
            targetPhrase = "Specifically"
        )
        assertTrue(singleWordEval.pronunciationScore >= 95)
        assertTrue(singleWordEval.overallScore >= 85)
    }

    @Test
    fun testExamScreenshotGuardEmulatorDetection() {
        // Cloud streaming & local Android emulators must skip FLAG_SECURE so preview is never black
        assertTrue(
            com.example.util.ExamScreenshotGuard.isEmulatorBuild(
                fingerprint = "google/sdk_gphone64_x86_64/emu64x:15/AP31/123:userdebug/dev-keys",
                model = "sdk_gphone64_x86_64",
                manufacturer = "Google",
                brand = "google",
                device = "emu64x",
                product = "sdk_gphone64_x86_64",
                hardware = "ranchu"
            )
        )
        assertTrue(
            com.example.util.ExamScreenshotGuard.isEmulatorBuild(
                fingerprint = "aosp_cf_x86_64_phone:14/UP1A/123:userdebug/test-keys",
                model = "Cuttlefish x86_64 phone",
                manufacturer = "Google",
                brand = "Android",
                device = "vsoc_x86_64",
                product = "aosp_cf_x86_64_phone",
                hardware = "cutf_cvm"
            )
        )

        // Real physical student phones must enforce FLAG_SECURE
        assertFalse(
            com.example.util.ExamScreenshotGuard.isEmulatorBuild(
                fingerprint = "google/panther/panther:14/AP2A/123:user/release-keys",
                model = "Pixel 7",
                manufacturer = "Google",
                brand = "google",
                device = "panther",
                product = "panther",
                hardware = "panther",
                board = "panther"
            )
        )
        assertFalse(
            com.example.util.ExamScreenshotGuard.isEmulatorBuild(
                fingerprint = "samsung/dm1qxxx/dm1q:14/UP1A/123:user/release-keys",
                model = "SM-S911B",
                manufacturer = "samsung",
                brand = "samsung",
                device = "dm1q",
                product = "dm1qxxx",
                hardware = "qcom",
                board = "kalama"
            )
        )
    }

    @Test
    fun testNovaGeminiContinuationAndMerge() {
        // 1. MAX_TOKENS / length finishReason triggers continuation
        assertTrue(
            com.example.service.GeminiSpeechEvaluator.needsGeminiContinuation(
                partialText = "প্ৰথম পদ a = 3 আৰু সাধাৰণ অন্তৰ d = 4",
                finishReason = "MAX_TOKENS"
            )
        )
        assertTrue(
            com.example.service.GeminiSpeechEvaluator.needsGeminiContinuation(
                partialText = "Step 1: Substitute values into the equation",
                finishReason = "length"
            )
        )

        // 2. Cut-off Assamese bullet without terminal punctuation & no STOP finishReason triggers continuation
        assertTrue(
            com.example.service.GeminiSpeechEvaluator.needsGeminiContinuation(
                partialText = "প্ৰশ্নটোৰ সমাধান:\n• চতুৰ্থ পদ, a₄ = 15\n• প্ৰথম n টা পদৰ সমষ্টি",
                finishReason = ""
            )
        )

        // 3. Unclosed display math $$ triggers continuation
        assertTrue(
            com.example.service.GeminiSpeechEvaluator.needsGeminiContinuation(
                partialText = "এতিয়া সূত্ৰ ব্যৱহাৰ কৰি পাওঁ:\n${'$'}${'$'}S_n = \\frac{n}{2}[2a + (n-1)d]",
                finishReason = ""
            )
        )

        // 4. Explicit STOP finishReason never triggers redundant continuation
        assertFalse(
            com.example.service.GeminiSpeechEvaluator.needsGeminiContinuation(
                partialText = "**উত্তৰ:** d = -5/2 আৰু a = 15/2।",
                finishReason = "STOP"
            )
        )

        // 5. Overlap-safe merging removes duplicate seam words cleanly
        val merged = com.example.service.GeminiSpeechEvaluator.mergeContinuationText(
            prefix = "• প্ৰথম n টা পদৰ সমষ্টি",
            continuation = "পদৰ সমষ্টি, S_n = 125।"
        )
        assertEquals("• প্ৰথম n টা পদৰ সমষ্টি, S_n = 125।", merged)
    }

    @Test
    fun testNovaMathFractionTokenizationAndNoStrayDollars() {
        // 1. LaTeX \frac, \dfrac, and slash fractions produce MathVisualToken.Fraction
        val displayTokens = com.example.ui.components.NovaLatexConverter.tokenizeForVisualRow(
            "${'$'}${'$'} S_n = \\frac{n}{2}[2a + (n-1)d] = \\dfrac{15}{2} - (n-1)/2 ${'$'}${'$'}"
        )
        val fracTokens = displayTokens.filterIsInstance<com.example.ui.components.MathVisualToken.Fraction>()
        assertEquals(3, fracTokens.size)
        assertEquals("n" to "2", fracTokens[0].numerator to fracTokens[0].denominator)
        assertEquals("15" to "2", fracTokens[1].numerator to fracTokens[1].denominator)
        assertEquals("n-1" to "2", fracTokens[2].numerator to fracTokens[2].denominator)

        // 2. Inline $$a_4 = 15$$ inside bullet has zero stray '$' and builds inline fraction placeholder for \frac / slash
        val bulletResult = com.example.ui.components.buildInlineRichMath(
            "চতুৰ্থ পদ, ${'$'}${'$'}a_4 = 15${'$'}${'$'} আৰু ${'$'}d = \\frac{15}{2}${'$'} অথবা x = -5/2."
        )
        assertFalse(
            "Expected zero stray '$' characters, got: ${bulletResult.annotatedString.text}",
            bulletResult.annotatedString.text.contains("$")
        )
        assertTrue(bulletResult.annotatedString.text.contains("a₄ = 15"))
        assertEquals(2, bulletResult.inlineContent.size)

        // 3. Plain prose dates, academic years, and word pairs must NOT become fractions
        assertNull(com.example.ui.components.NovaLatexConverter.tryMatchPlainProseFractionAt("24/11/2026", 0))
        assertNull(com.example.ui.components.NovaLatexConverter.tryMatchPlainProseFractionAt("2025/26", 0))
        assertNull(com.example.ui.components.NovaLatexConverter.tryMatchPlainProseFractionAt("and/or", 0))

        // Valid sentence-ending prose fraction IS matched
        val endSentenceFrac = com.example.ui.components.NovaLatexConverter.tryMatchPlainProseFractionAt("d = 15/2.", 4)
        assertNotNull(endSentenceFrac)
        assertEquals("15", endSentenceFrac?.first)
        assertEquals("2", endSentenceFrac?.second)

        // 4. Plain copy formatter strips \[...\], $$...$$, and \frac
        val plainCopy = com.example.ui.components.NovaRichTextFormatter.formatForPlainCopy(
            "মান \\[d = \\frac{15}{2}\\] আৰু ${'$'}${'$'}a_4 = 15${'$'}${'$'}"
        )
        assertFalse(plainCopy.contains("\\["))
        assertFalse(plainCopy.contains("${'$'}${'$'}"))
        assertFalse(plainCopy.contains("\\frac"))
        assertTrue(plainCopy.contains("15/2"))
    }

    @Test
    fun testBatchGameAdditionsProduceUniqueIdsAndAdventureRemoteMergePreservesProgress() {
        val repository = LinguaQuestRepository(null)

        // Rapid batch additions across all game types must produce zero duplicate IDs
        val wmItems = repository.addWordMatchChallengesBatch(
            rows = (1..25).map { i ->
                com.example.util.ParsedGameImportRow.WordMatchRow(
                    word = "Word$i",
                    definition = "Meaning $i",
                    activityType = com.example.data.model.VocabularyActivityType.MEANING_MATCHING
                )
            },
            createdBy = "Prof. Vance"
        )
        assertEquals(25, wmItems.map { it.id }.toSet().size)

        val lcItems = repository.addListenChooseChallengesBatch(
            rows = (1..15).map { i ->
                com.example.util.ParsedGameImportRow.ListenChooseRow(
                    audioScript = "Script $i",
                    question = "Question $i",
                    options = listOf("A", "B", "C"),
                    correctIndex = 0
                )
            },
            createdBy = "Prof. Vance"
        )
        assertEquals(15, lcItems.map { it.id }.toSet().size)

        val pbItems = repository.addPronunciationBattleChallengesBatch(
            rows = (1..15).map { i ->
                com.example.util.ParsedGameImportRow.PronunciationBattleRow(
                    sentence = "Sentence $i",
                    phonemeFocus = "/θ/",
                    difficulty = "Medium",
                    passingScore = 80
                )
            },
            createdBy = "Prof. Vance"
        )
        assertEquals(15, pbItems.map { it.id }.toSet().size)

        val fvItems = repository.addFastVocabularyChallengesBatch(
            rows = (1..15).map { i ->
                com.example.util.ParsedGameImportRow.FastVocabularyRow(
                    word = "Fast$i",
                    prompt = "Prompt $i",
                    options = listOf("Yes", "No"),
                    correctIndex = 0
                )
            },
            createdBy = "Prof. Vance"
        )
        assertEquals(15, fvItems.map { it.id }.toSet().size)

        val pvItems = repository.addPictureVocabChallengesBatch(
            rows = (1..15).map { i ->
                com.example.util.ParsedGameImportRow.PictureVocabRow(
                    word = "Pic$i",
                    emoji = "🌟",
                    phonetic = "/pɪk/",
                    clue = "Clue $i",
                    options = listOf("Pic$i", "Other")
                )
            },
            createdBy = "Prof. Vance"
        )
        assertEquals(15, pvItems.map { it.id }.toSet().size)

        val gcItems = repository.addGrammarChallengesBatch(
            rows = (1..15).map { i ->
                com.example.util.ParsedGameImportRow.GrammarChallengeRow(
                    question = "Grammar $i ___",
                    options = listOf("is", "are"),
                    correctIndex = 0,
                    explanation = "Singular subject",
                    category = "Tenses"
                )
            },
            createdBy = "Prof. Vance"
        )
        assertEquals(15, gcItems.map { it.id }.toSet().size)

        val mlItems = repository.bulkImportMissingLettersReturningItems(
            rows = (1..15).map { i -> Triple("WORDS$i", "Hint $i", "BatchCat") },
            createdBy = "Prof. Vance"
        )
        assertEquals(15, mlItems.map { it.id }.toSet().size)

        val sbItems = repository.bulkImportSentenceBuildersReturningItems(
            rows = (1..15).map { i -> Triple("Sentence number $i.", "Hint $i", "") },
            createdBy = "Prof. Vance"
        )
        assertEquals(15, sbItems.map { it.id }.toSet().size)

        val targetWorldId = repository.adventureWorlds.value.first().id
        val advLevels = repository.addAdventureLevelsBatch(
            worldId = targetWorldId,
            rows = (1..10).map { i ->
                com.example.util.ParsedGameImportRow.EnglishAdventureRow(
                    title = "Stage $i",
                    description = "Desc $i",
                    targetSentence = "I speak English clearly in stage $i.",
                    emoji = "🏆",
                    xp = 60
                )
            }
        )
        assertEquals(10, advLevels.map { it.id }.toSet().size)
        assertTrue(advLevels.all { it.missions.size == 3 })

        // Deleting a level returns levelId + all its mission IDs
        val removedLevelIds = repository.deleteAdventureLevel(targetWorldId, advLevels.first().id)
        assertEquals(4, removedLevelIds.size)
        assertTrue(removedLevelIds.contains(advLevels.first().id))

        // Out-of-order Adventure remote merge (mission before level before world) + progress preservation
        val existingWorld = repository.adventureWorlds.value.first()
        val existingLevel = existingWorld.levels.first()
        repository.completeAdventureMission(existingWorld.id, existingLevel.id, existingLevel.missions.first().id, 95)

        val missionExtra = org.json.JSONObject().apply {
            put("worldId", "world_remote_custom")
            put("levelId", "lvl_remote_1")
            put("missionType", "SPEAKING_CHALLENGE")
            put("targetSentence", "Practice makes speaking natural.")
            put("correctAnswer", "Practice makes speaking natural.")
            put("xp", 50)
            put("coins", 25)
        }.toString()
        val levelExtra = org.json.JSONObject().apply {
            put("worldId", "world_remote_custom")
            put("levelNumber", 1)
            put("iconEmoji", "🏝️")
            put("coinsReward", 40)
        }.toString()
        val worldExtra = org.json.JSONObject().apply {
            put("order", 9)
            put("emoji", "🌋")
            put("isUnlocked", true)
        }.toString()

        repository.mergeRemoteGameChallenges(
            listOf(
                com.example.data.model.SupabaseGameChallenge(
                    id = "m_remote_1",
                    type = "ADVENTURE_MISSION",
                    titleOrWord = "Cloud Speaking Mission",
                    hintOrMeaning = "Speak clearly",
                    category = "world_remote_custom::lvl_remote_1",
                    correctIndex = 50,
                    extraData = missionExtra,
                    createdBy = "Remote Teacher"
                ),
                com.example.data.model.SupabaseGameChallenge(
                    id = "lvl_remote_1",
                    type = "ADVENTURE_LEVEL",
                    titleOrWord = "Volcano Trail",
                    hintOrMeaning = "Synced adventure level",
                    category = "world_remote_custom",
                    correctIndex = 80,
                    extraData = levelExtra,
                    createdBy = "Remote Teacher"
                ),
                com.example.data.model.SupabaseGameChallenge(
                    id = "world_remote_custom",
                    type = "ADVENTURE_WORLD",
                    titleOrWord = "Cloud Island",
                    hintOrMeaning = "Remote custom world",
                    category = "Explore the cloud!",
                    correctIndex = 0,
                    extraData = worldExtra,
                    createdBy = "Remote Teacher"
                ),
                // Also re-sync an existing level with 0 stars -> local earned stars must remain preserved
                com.example.data.model.SupabaseGameChallenge(
                    id = existingLevel.id,
                    type = "ADVENTURE_LEVEL",
                    titleOrWord = existingLevel.title,
                    hintOrMeaning = existingLevel.description,
                    category = existingWorld.id,
                    correctIndex = existingLevel.xpReward,
                    extraData = org.json.JSONObject().apply {
                        put("worldId", existingWorld.id)
                        put("levelNumber", existingLevel.levelNumber)
                    }.toString(),
                    createdBy = "Remote Teacher"
                )
            )
        )

        val mergedWorld = repository.adventureWorlds.value.firstOrNull { it.id == "world_remote_custom" }
        assertNotNull(mergedWorld)
        assertEquals("Cloud Island", mergedWorld?.name)
        assertEquals(1, mergedWorld?.levels?.size)
        assertEquals("Volcano Trail", mergedWorld?.levels?.first()?.title)
        assertEquals(1, mergedWorld?.levels?.first()?.missions?.size)
        assertEquals("Practice makes speaking natural.", mergedWorld?.levels?.first()?.missions?.first()?.targetSentence)

        val preservedExisting = repository.adventureWorlds.value
            .first { it.id == existingWorld.id }
            .levels.first { it.id == existingLevel.id }
        assertTrue(preservedExisting.starsEarned >= 3)

        val removedWorldIds = repository.deleteAdventureWorld("world_remote_custom")
        assertEquals(3, removedWorldIds.size)
        assertFalse(repository.adventureWorlds.value.any { it.id == "world_remote_custom" })
    }

    @Test
    fun testSupabaseServiceBatchUploadAndPaginatedFetch() {
        val service = com.example.data.remote.SupabaseService()
        val capturedPaths = java.util.Collections.synchronizedList(mutableListOf<String>())
        val capturedBodies = java.util.Collections.synchronizedList(mutableListOf<String>())

        // 1. Mock server supporting batch POST + paginated GET (> 1000 rows)
        val server = java.net.ServerSocket(0)
        val port = server.localPort
        val keepRunning = java.util.concurrent.atomic.AtomicBoolean(true)
        val serverThread = Thread {
            while (keepRunning.get()) {
                try {
                    val socket = server.accept()
                    socket.use { client ->
                        val rawIn = client.getInputStream()
                        val headerLines = mutableListOf<String>()
                        val byteBuf = java.io.ByteArrayOutputStream()
                        while (true) {
                            val b = rawIn.read()
                            if (b == -1) break
                            byteBuf.write(b)
                            val str = byteBuf.toString("UTF-8")
                            if (str.endsWith("\r\n\r\n")) break
                        }
                        val headerText = byteBuf.toString("UTF-8")
                        val lines = headerText.split("\r\n")
                        val requestLine = lines.firstOrNull().orEmpty()
                        val path = requestLine.split(" ").getOrNull(1).orEmpty()
                        capturedPaths.add(path)
                        val contentLength = lines.firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                            ?.substringAfter(":")?.trim()?.toIntOrNull() ?: 0
                        val bodyBytes = ByteArray(contentLength)
                        var readTotal = 0
                        while (readTotal < contentLength) {
                            val n = rawIn.read(bodyBytes, readTotal, contentLength - readTotal)
                            if (n <= 0) break
                            readTotal += n
                        }
                        val bodyStr = String(bodyBytes, Charsets.UTF_8)
                        if (bodyStr.isNotEmpty()) capturedBodies.add(bodyStr)

                        val respBody = when {
                            requestLine.startsWith("GET ") && path.contains("game_challenges") && path.contains("offset=0") -> {
                                val arr = org.json.JSONArray()
                                for (i in 0 until 1000) {
                                    arr.put(org.json.JSONObject().apply {
                                        put("id", "page1_$i")
                                        put("type", "WORD_MATCH")
                                        put("title_or_word", "Word$i")
                                        put("hint_or_meaning", "Def$i")
                                    })
                                }
                                arr.toString()
                            }
                            requestLine.startsWith("GET ") && path.contains("game_challenges") && path.contains("offset=1000") -> {
                                val arr = org.json.JSONArray()
                                for (i in 0 until 5) {
                                    arr.put(org.json.JSONObject().apply {
                                        put("id", "page2_$i")
                                        put("type", "WORD_MATCH")
                                        put("title_or_word", "WordPage2_$i")
                                        put("hint_or_meaning", "Def2_$i")
                                    })
                                }
                                arr.toString()
                            }
                            requestLine.startsWith("GET ") -> "[]"
                            else -> ""
                        }
                        val status = if (requestLine.startsWith("POST ")) "201 Created" else "200 OK"
                        val respBytes = respBody.toByteArray(Charsets.UTF_8)
                        val header = "HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${respBytes.size}\r\nConnection: close\r\n\r\n"
                        val out = client.getOutputStream()
                        out.write(header.toByteArray(Charsets.UTF_8))
                        out.write(respBytes)
                        out.flush()
                    }
                } catch (_: Exception) {
                    if (!keepRunning.get()) break
                }
            }
        }
        serverThread.start()

        service.supabaseUrl = "http://127.0.0.1:$port"
        service.supabaseAnonKey = "test-anon-key"

        val batchChallenges = (1..45).map { i ->
            com.example.data.model.SupabaseGameChallenge(
                id = "batch_test_$i",
                type = "WORD_MATCH",
                titleOrWord = "BatchWord$i",
                hintOrMeaning = "Meaning $i",
                category = "General",
                createdBy = "Teacher"
            )
        }
        val batchResult = kotlinx.coroutines.runBlocking {
            service.saveGameChallengesBatch(batchChallenges, chunkSize = 40)
        }
        assertTrue("Expected allSucceeded=true, got error=${batchResult.errorSummary}", batchResult.allSucceeded)
        assertEquals(45, batchResult.savedCount)
        assertTrue(batchResult.failedIds.isEmpty())
        // 45 items in chunks of 40 = 2 batch POSTs to game_challenges + 2 batch POSTs to speaking_evaluations
        assertEquals(2, capturedPaths.count { it == "/rest/v1/game_challenges" })
        assertEquals(2, capturedPaths.count { it == "/rest/v1/speaking_evaluations" })

        val fetched = kotlinx.coroutines.runBlocking {
            service.fetchGameChallenges()
        }
        assertEquals(1005, fetched.size)
        assertTrue(fetched.any { it.id == "page2_4" })

        keepRunning.set(false)
        server.close()
        serverThread.join(1000)

        // 2. Mock server returning HTTP 500 -> batch failure reports failedIds & errorSummary cleanly
        val failServer = java.net.ServerSocket(0)
        val failPort = failServer.localPort
        val keepFailRunning = java.util.concurrent.atomic.AtomicBoolean(true)
        val failThread = Thread {
            while (keepFailRunning.get()) {
                try {
                    failServer.accept().use { client ->
                        val rawIn = client.getInputStream()
                        val byteBuf = java.io.ByteArrayOutputStream()
                        while (true) {
                            val b = rawIn.read()
                            if (b == -1) break
                            byteBuf.write(b)
                            if (byteBuf.toString("UTF-8").endsWith("\r\n\r\n")) break
                        }
                        val errJson = """{"message":"RLS denied"}"""
                        val header = "HTTP/1.1 500 Internal Server Error\r\nContent-Type: application/json\r\nContent-Length: ${errJson.length}\r\nConnection: close\r\n\r\n$errJson"
                        client.getOutputStream().write(header.toByteArray(Charsets.UTF_8))
                        client.getOutputStream().flush()
                    }
                } catch (_: Exception) {
                    if (!keepFailRunning.get()) break
                }
            }
        }
        failThread.start()

        service.supabaseUrl = "http://127.0.0.1:$failPort"
        val failResult = kotlinx.coroutines.runBlocking {
            service.saveGameChallengesBatch(batchChallenges.take(2), chunkSize = 40)
        }
        keepFailRunning.set(false)
        failServer.close()
        failThread.join(1000)

        assertFalse(failResult.allSucceeded)
        assertEquals(0, failResult.savedCount)
        assertEquals(setOf("batch_test_1", "batch_test_2"), failResult.failedIds)
        assertTrue(!failResult.errorSummary.isNullOrBlank())
    }

    @Test
    fun testNovaCorrectsWrongOrOffTopicStudentReplies() {
        val introTopic = com.example.data.model.SpeakingPrompt(
            id = "topic_intro",
            title = "Introduction",
            category = "Greetings",
            question = "Hello! How are you?",
            followUpTip = "Greet warmly and share how you feel.",
            recommendedKeywords = listOf("hello", "doing great", "thank you")
        )

        // 1. Exact bug scenario: student replies "I do not know" to "Hello! How are you?"
        val baseIdk = com.example.service.EvaluationEngine.evaluateSpeech("I do not know")
        val idkEval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "I do not know",
            topic = introTopic,
            previousMessages = emptyList(),
            lastNovaQuestion = "Hello! How are you?",
            baseEval = baseIdk,
            currentTurn = 1,
            targetTurns = 6
        )
        assertTrue(idkEval.hasGrammarMistake)
        assertFalse(idkEval.correctedSentence.isNullOrBlank())
        assertTrue(idkEval.aiCoachResponse.orEmpty().contains("❌ Your Sentence: \"I do not know\""))
        assertTrue(idkEval.aiCoachResponse.orEmpty().contains("✅ Correct Sentence:"))
        assertFalse(idkEval.aiCoachResponse.orEmpty().contains("grammatically correct", ignoreCase = true))
        assertTrue(idkEval.overallScore < 60)
        assertTrue(idkEval.followUpQuestion.orEmpty().contains("how are you", ignoreCase = true))

        // 2. Student retries properly after correction -> praised and advances to next question
        val retryOkBase = com.example.service.EvaluationEngine.evaluateSpeech("I am doing great, thank you!")
        val retryOkEval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "I am doing great, thank you!",
            topic = introTopic,
            previousMessages = listOf(
                com.example.data.model.NovaChatMessage(
                    isNova = true,
                    text = idkEval.aiCoachResponse.orEmpty(),
                    evaluation = idkEval
                )
            ),
            lastNovaQuestion = idkEval.followUpQuestion.orEmpty(),
            baseEval = retryOkBase,
            currentTurn = 2,
            targetTurns = 6
        )
        assertFalse(retryOkEval.hasGrammarMistake)
        assertNull(retryOkEval.correctedSentence)
        assertTrue(retryOkEval.aiCoachResponse.orEmpty().contains("grammatically correct", ignoreCase = true))

        // 3. Student still answers wrongly on second consecutive attempt -> corrected, and conversation still progresses
        val secondWrongEval = com.example.service.HumanConversationEngine.generateReply(
            spokenText = "nothing",
            topic = introTopic,
            previousMessages = listOf(
                com.example.data.model.NovaChatMessage(
                    isNova = true,
                    text = idkEval.aiCoachResponse.orEmpty(),
                    evaluation = idkEval
                )
            ),
            lastNovaQuestion = idkEval.followUpQuestion.orEmpty(),
            baseEval = com.example.service.EvaluationEngine.evaluateSpeech("nothing"),
            currentTurn = 2,
            targetTurns = 6
        )
        assertTrue(secondWrongEval.hasGrammarMistake)
        assertFalse(secondWrongEval.followUpQuestion.orEmpty().contains("how are you feeling today", ignoreCase = true))

        // 4. Contextual mismatches on specific questions
        val nameMismatch = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "I am fine",
            topic = introTopic,
            lastNovaQuestion = "What is your name?"
        )
        assertTrue(nameMismatch.hasError)
        assertTrue(nameMismatch.isContextualMistake)
        assertTrue(nameMismatch.correctedSentence.orEmpty().contains("My name is", ignoreCase = true))

        val classMismatch = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "I like cricket",
            topic = introTopic,
            lastNovaQuestion = "Which class do you study in?"
        )
        assertTrue(classMismatch.hasError)
        assertTrue(classMismatch.isContextualMistake)
        assertTrue(classMismatch.correctedSentence.orEmpty().contains("Class", ignoreCase = true))

        val placeMismatch = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "I am 15 years old",
            topic = introTopic,
            lastNovaQuestion = "Where do you live?"
        )
        assertTrue(placeMismatch.hasError)
        assertTrue(placeMismatch.isContextualMistake)
        assertTrue(placeMismatch.correctedSentence.orEmpty().contains("live in", ignoreCase = true))

        // 5. Additional learner grammar fixes
        val iFine = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "I fine",
            topic = introTopic,
            lastNovaQuestion = "Hello! How are you?"
        )
        assertTrue(iFine.hasError)
        assertEquals("I am fine.", iFine.correctedSentence)

        val iStudent = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "I am student",
            topic = introTopic
        )
        assertTrue(iStudent.hasError)
        assertEquals("I am a student.", iStudent.correctedSentence)

        val thanksYou = com.example.service.HumanConversationEngine.analyzeGrammarDeterministic(
            spoken = "I am fine thanks you",
            topic = introTopic,
            lastNovaQuestion = "Hello! How are you?"
        )
        assertTrue(thanksYou.hasError)
        assertEquals("I am fine thank you.", thanksYou.correctedSentence)

        // 6. Gemini JSON parser safety net catches "I do not know" even if LLM returned hasMistake = false
        val missedContextualJson = """
            {
              "hasMistake": false,
              "correctedSentence": "",
              "explanation": "",
              "overallScore": 90,
              "grammarScore": 92,
              "vocabularyScore": 88
            }
        """.trimIndent()
        val parsed = com.example.service.GeminiSpeechEvaluator.parseGrammarEvaluationJson(
            textOutput = missedContextualJson,
            cleanSpoken = "I do not know",
            isVoiceInput = false,
            previousNovaQuestion = "Hello! How are you?"
        ).getOrThrow()
        assertTrue(parsed.hasMistake)
        assertFalse(parsed.correctedSentence.isNullOrBlank())
        assertTrue(parsed.overallScore < 60)
    }

    @Test
    fun testSecurityPbkdf2HashingAndConstantTimeVerification() {
        val secret = "S3cur3Admin!Pass"
        val hash1 = com.example.util.SecurityUtils.hashSecret(secret)
        val hash2 = com.example.util.SecurityUtils.hashSecret(secret)

        assertTrue(com.example.util.SecurityUtils.isHashedSecret(hash1))
        assertNotEquals(secret, hash1)
        assertNotEquals("Salted hashes must be unique per invocation", hash1, hash2)
        assertTrue(com.example.util.SecurityUtils.verifySecret(secret, hash1))
        assertTrue(com.example.util.SecurityUtils.verifySecret(secret, hash2))
        assertFalse(com.example.util.SecurityUtils.verifySecret("WrongPass", hash1))
        assertFalse(com.example.util.SecurityUtils.verifySecret("", hash1))

        assertTrue(com.example.util.SecurityUtils.constantTimeEquals("pin9842", "pin9842"))
        assertFalse(com.example.util.SecurityUtils.constantTimeEquals("pin9842", "pin9843"))
        assertFalse(com.example.util.SecurityUtils.constantTimeEquals("pin9842", null))
    }

    @Test
    fun testSecurityUrlValidationBlocksCleartextAndSsrf() {
        val ai = { url: String -> com.example.util.SecurityUtils.validateCustomAiEndpointUrl(url) }
        assertTrue(ai("http://api.openai.com/v1").isFailure)
        assertTrue(ai("https://169.254.169.254/latest/meta-data/").isFailure)
        assertTrue(ai("https://127.0.0.1:8080/v1").isFailure)
        assertTrue(ai("https://10.0.0.5/v1").isFailure)
        assertTrue(ai("https://192.168.1.10/v1").isFailure)
        assertTrue(ai("https://localhost/v1").isFailure)
        assertTrue(ai("https://metadata.google.internal/computeMetadata/v1").isFailure)
        assertTrue(ai("https://user:pass@api.openai.com/v1").isFailure)

        val validAi = ai("https://api.openai.com/v1/")
        assertTrue(validAi.isSuccess)
        assertEquals("https://api.openai.com/v1", validAi.getOrNull())

        val sb = { url: String -> com.example.util.SecurityUtils.validateSupabaseEndpointUrl(url) }
        assertTrue(sb("http://remote-project.supabase.co").isFailure)
        assertTrue(sb("https://169.254.169.254").isFailure)
        assertTrue(sb("http://169.254.169.254").isFailure)
        assertTrue(sb("https://user:secret@myproj.supabase.co").isFailure)

        val validSb = sb("https://myproj.supabase.co/rest/v1/")
        assertTrue(validSb.isSuccess)
        assertEquals("https://myproj.supabase.co", validSb.getOrNull())

        val localMockSb = sb("http://127.0.0.1:8080/")
        assertTrue(localMockSb.isSuccess)
    }

    @Test
    fun testSecurityBoundedStreamZipProtectionAndPathConfinement() {
        val smallStream = java.io.ByteArrayInputStream(ByteArray(128))
        val readOk = com.example.util.SecurityUtils.readStreamBounded(smallStream, 256)
        assertEquals(128, readOk.size)

        var streamBlocked = false
        try {
            com.example.util.SecurityUtils.readStreamBounded(java.io.ByteArrayInputStream(ByteArray(512)), 256)
        } catch (e: IllegalArgumentException) {
            streamBlocked = true
        }
        assertTrue("Oversized stream must be rejected", streamBlocked)

        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("xl/sharedStrings.xml"))
            zos.write(ByteArray(4096) { 'A'.code.toByte() })
            zos.closeEntry()
        }
        var zipBlocked = false
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(baos.toByteArray())).use { zis ->
            zis.nextEntry
            try {
                com.example.util.SecurityUtils.readZipEntryBounded(zis, 1024)
            } catch (e: IllegalArgumentException) {
                zipBlocked = true
            }
        }
        assertTrue("Oversized ZIP entry must be blocked", zipBlocked)

        val sanitized = com.example.util.SecurityUtils.sanitizeFileNameComponent("../../etc/passwd?x=1")
        assertFalse(sanitized.contains(".."))
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains("\\"))

        val baseDir = kotlin.io.path.createTempDirectory("speakly_cert_test").toFile()
        try {
            val confined = com.example.util.SecurityUtils.resolveConfinedFile(baseDir, "Speakly_${sanitized}.pdf")
            assertTrue(confined.canonicalPath.startsWith(baseDir.canonicalPath))

            var traversalBlocked = false
            try {
                com.example.util.SecurityUtils.resolveConfinedFile(baseDir, "..")
            } catch (_: IllegalArgumentException) {
                traversalBlocked = true
            }
            assertTrue(traversalBlocked)
        } finally {
            baseDir.deleteRecursively()
        }
    }

    @Test
    fun testSecuritySecretRedactionAndNoHardcodedSupabaseSecrets() {
        val rawError = "Request failed at https://generativelanguage.googleapis.com/v1beta/models?key=AIzaSyDummySecretValue1234567890 with header Bearer secretTokenValue999"
        val redacted = com.example.util.SecurityUtils.redactSecrets(
            rawError,
            listOf("secretTokenValue999")
        )
        assertFalse(redacted.contains("AIzaSyDummySecretValue"))
        assertFalse(redacted.contains("secretTokenValue999"))
        assertTrue(redacted.contains("[REDACTED"))

        val service = com.example.data.remote.SupabaseService()
        assertFalse(service.supabaseUrl.contains("bdodzycv"))
        assertFalse(service.supabaseAnonKey.contains("sb_publishable_"))
    }

    @Test
    fun testAssameseExcelParsingWithSelfClosingCellsAndBatchRepositoryAdd() {
        val sharedStringsXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                <si><t>Sl</t></si>
                <si><t>English Word</t></si>
                <si><t>Assamese Meaning</t></si>
                <si><t>Category</t></si>
                <si><t>Confidence</t></si>
                <si><t>আত্মবিশ্বাস</t></si>
                <si><t>Mindset</t></si>
                <si><t>Opportunity</t></si>
                <si><t>সুযোগ</t></si>
                <si><t>Career</t></si>
            </sst>
        """.trimIndent()

        // Includes self-closing empty cell <c r="A2" s="1"/> before valid cells
        val sheetXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                <sheetData>
                    <row r="1">
                        <c r="A1" t="s"><v>0</v></c>
                        <c r="B1" t="s"><v>1</v></c>
                        <c r="C1" t="s"><v>2</v></c>
                        <c r="D1" t="s"><v>3</v></c>
                    </row>
                    <row r="2">
                        <c r="A2" s="1"/>
                        <c r="B2" t="s"><v>4</v></c>
                        <c r="C2" t="s"><v>5</v></c>
                        <c r="D2" t="s"><v>6</v></c>
                    </row>
                    <row r="3">
                        <c r="A3" s="1"/>
                        <c r="B3" t="s"><v>7</v></c>
                        <c r="C3" t="s"><v>8</v></c>
                        <c r="D3" t="s"><v>9</v></c>
                    </row>
                </sheetData>
            </worksheet>
        """.trimIndent()

        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("xl/sharedStrings.xml"))
            zos.write(sharedStringsXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(java.util.zip.ZipEntry("xl/worksheets/sheet1.xml"))
            zos.write(sheetXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        val parsed = com.example.util.ExcelWordSheetParser.parseXlsxStream(java.io.ByteArrayInputStream(baos.toByteArray()))
        assertEquals(2, parsed.size)
        assertEquals("Confidence", parsed[0].englishWord)
        assertEquals("আত্মবিশ্বাস", parsed[0].assameseMeaning)
        assertEquals("Mindset", parsed[0].category)
        assertEquals("Opportunity", parsed[1].englishWord)
        assertEquals("সুযোগ", parsed[1].assameseMeaning)
        assertEquals("Career", parsed[1].category)

        val repo = LinguaQuestRepository(null)
        val initialSize = repo.vocabularyWords.value.size
        val batch = parsed.mapIndexed { idx, row ->
            com.example.data.model.VocabularyWord(
                id = "vocab_test_$idx",
                word = row.englishWord,
                phonetic = row.ipa,
                partOfSpeech = row.partOfSpeech,
                meaning = "English vocabulary term with Assamese translation.",
                exampleSentence = row.exampleSentence,
                category = row.category,
                assameseMeaning = row.assameseMeaning,
                assameseTransliteration = row.assameseTransliteration
            )
        }
        val saved = repo.addVocabularyWords(batch)
        assertEquals(2, saved.size)
        assertEquals(initialSize + 2, repo.vocabularyWords.value.size)

        // Updating an existing word preserves its ID without duplicating rows
        val updated = repo.addVocabularyWords(
            listOf(batch[0].copy(id = "vocab_new_id", assameseMeaning = "আত্মবিশ্বাস (updated)"))
        )
        assertEquals(1, updated.size)
        assertEquals("vocab_test_0", updated[0].id)
        assertEquals(initialSize + 2, repo.vocabularyWords.value.size)
    }

    @Test
    fun testSupabaseVocabularyBatchSaveAndFetchEndToEnd() = kotlinx.coroutines.runBlocking {
        val storedRows = java.util.concurrent.CopyOnWriteArrayList<org.json.JSONObject>()
        var batchPostCount = 0

        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        try {
            server.createContext("/rest/v1/vocabulary_words") { ex ->
                when (ex.requestMethod.uppercase()) {
                    "POST" -> {
                        batchPostCount++
                        val body = ex.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val arr = org.json.JSONArray(body)
                        for (i in 0 until arr.length()) {
                            storedRows.add(arr.getJSONObject(i))
                        }
                        val resp = "[]".toByteArray(Charsets.UTF_8)
                        ex.sendResponseHeaders(201, resp.size.toLong())
                        ex.responseBody.use { it.write(resp) }
                    }
                    "GET" -> {
                        val arr = org.json.JSONArray()
                        storedRows.forEach { arr.put(it) }
                        val resp = arr.toString().toByteArray(Charsets.UTF_8)
                        ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
                        ex.sendResponseHeaders(200, resp.size.toLong())
                        ex.responseBody.use { it.write(resp) }
                    }
                    else -> {
                        ex.sendResponseHeaders(200, -1)
                    }
                }
            }
            server.createContext("/rest/v1/speaking_evaluations") { ex ->
                val resp = "[]".toByteArray(Charsets.UTF_8)
                ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
                ex.sendResponseHeaders(if (ex.requestMethod.equals("POST", true)) 201 else 200, resp.size.toLong())
                ex.responseBody.use { it.write(resp) }
            }
            server.start()

            val service = com.example.data.remote.SupabaseService().apply {
                supabaseUrl = "http://127.0.0.1:${server.address.port}"
                supabaseAnonKey = "test-anon-key"
            }

            val words = listOf(
                com.example.data.model.VocabularyWord(
                    id = "vocab_1",
                    word = "Confidence",
                    phonetic = "/ˈkɒnfɪdəns/",
                    partOfSpeech = "noun",
                    meaning = "Self-assurance",
                    exampleSentence = "Confidence grows with daily practice.",
                    category = "Mindset",
                    assameseMeaning = "আত্মবিশ্বাস",
                    assameseTransliteration = "Aatmabixwaas"
                ),
                com.example.data.model.VocabularyWord(
                    id = "vocab_2",
                    word = "Opportunity",
                    phonetic = "/ˌɒpəˈtjuːnɪti/",
                    partOfSpeech = "noun",
                    meaning = "A favorable chance",
                    exampleSentence = "Every conversation is an opportunity.",
                    category = "Career",
                    assameseMeaning = "সুযোগ",
                    assameseTransliteration = "Xujog"
                )
            )

            val res = service.saveVocabularyWordsBatch(words)
            assertTrue(res.allSucceeded)
            assertEquals(2, res.savedCount)
            assertEquals(1, batchPostCount)

            val fetched = service.fetchVocabularyWords()
            assertEquals(2, fetched.size)
            assertTrue(fetched.any { it.word == "Confidence" && it.assameseMeaning == "আত্মবিশ্বাস" })
            assertTrue(fetched.any { it.word == "Opportunity" && it.assameseMeaning == "সুযোগ" })
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun testAdventureMissionTypesAddEditDeleteAndRemoteMerge() {
        val repository = LinguaQuestRepository(null)

        // 1. Starts with the 5 built-in mission types
        assertEquals(5, repository.adventureMissionTypes.value.size)

        // 2. Add a custom mission type
        val customType = repository.addAdventureMissionType(
            displayName = "Antonyms Duel",
            emoji = "🆚",
            baseType = com.example.data.model.AdventureMissionType.QUIZ
        )
        assertEquals(6, repository.adventureMissionTypes.value.size)
        assertEquals("Antonyms Duel", customType.displayName)
        assertEquals("🆚", customType.emoji)
        assertEquals(com.example.data.model.AdventureMissionType.QUIZ, customType.baseType)

        // 3. Create an adventure mission using the custom mission type
        val world = repository.adventureWorlds.value.first()
        val level = world.levels.first()
        val mission = repository.addAdventureMission(
            worldId = world.id,
            levelId = level.id,
            title = "Victory vs Defeat",
            description = "Choose the antonym of Victory.",
            type = customType.baseType,
            targetSentence = "",
            options = listOf("Defeat", "Triumph", "Success", "Glory"),
            correctAnswer = "Defeat",
            clue = "Opposite of winning",
            xp = 40,
            coins = 20,
            missionTypeId = customType.id,
            customTypeName = customType.displayName,
            customTypeEmoji = customType.emoji
        )
        assertNotNull(mission)
        assertEquals(customType.id, mission!!.missionTypeId)
        assertEquals("Antonyms Duel", mission.resolvedTypeDisplayName(repository.adventureMissionTypes.value))
        assertEquals("🆚", mission.resolvedTypeEmoji(repository.adventureMissionTypes.value))

        // 4. Edit the custom mission type -> updates both config and missions referencing it
        val edited = repository.updateAdventureMissionType(
            id = customType.id,
            displayName = "Antonyms Blitz",
            emoji = "⚡",
            baseType = com.example.data.model.AdventureMissionType.QUIZ
        )
        assertNotNull(edited)
        assertEquals("Antonyms Blitz", edited!!.displayName)
        assertEquals("⚡", edited.emoji)
        val refreshedMission = repository.adventureWorlds.value
            .first { it.id == world.id }
            .levels.first { it.id == level.id }
            .missions.first { it.id == mission.id }
        assertEquals("Antonyms Blitz", refreshedMission.resolvedTypeDisplayName(repository.adventureMissionTypes.value))
        assertEquals("⚡", refreshedMission.resolvedTypeEmoji(repository.adventureMissionTypes.value))

        // 5. Delete the custom mission type -> removed from selectable list, mission still resolves cleanly
        assertTrue(repository.deleteAdventureMissionType(customType.id))
        assertEquals(5, repository.adventureMissionTypes.value.size)
        assertFalse(repository.adventureMissionTypes.value.any { it.id == customType.id })
        assertEquals("Antonyms Blitz", refreshedMission.resolvedTypeDisplayName(repository.adventureMissionTypes.value))

        // 6. Cannot delete the very last remaining mission type
        val allRemaining = repository.adventureMissionTypes.value.map { it.id }
        allRemaining.dropLast(1).forEach { id ->
            assertTrue(repository.deleteAdventureMissionType(id))
        }
        assertEquals(1, repository.adventureMissionTypes.value.size)
        assertFalse(repository.deleteAdventureMissionType(repository.adventureMissionTypes.value.first().id))
        assertEquals(1, repository.adventureMissionTypes.value.size)

        // 7. Remote Supabase merge restores/merges ADVENTURE_MISSION_TYPE records
        repository.mergeRemoteGameChallenges(
            listOf(
                com.example.data.model.SupabaseGameChallenge(
                    id = "mt_remote_idiom",
                    type = "ADVENTURE_MISSION_TYPE",
                    titleOrWord = "Idiom Quest",
                    hintOrMeaning = "🧠",
                    category = com.example.data.model.AdventureMissionType.QUIZ.name,
                    extraData = org.json.JSONObject().apply {
                        put("baseType", com.example.data.model.AdventureMissionType.QUIZ.name)
                        put("emoji", "🧠")
                        put("isDefault", false)
                    }.toString()
                )
            )
        )
        val mergedRemote = repository.adventureMissionTypes.value.firstOrNull { it.id == "mt_remote_idiom" }
        assertNotNull(mergedRemote)
        assertEquals("Idiom Quest", mergedRemote?.displayName)
        assertEquals("🧠", mergedRemote?.emoji)
    }

    @Test
    fun testAdventureMissionOptionSanitizationAndAllFiveGameplayModes() {
        // 1. Corrupted multi-line options (exact bug pattern: "Weak\nB) Joyful\nC) Angry\nD) Weak")
        val corruptedOptions = listOf(
            "Sad",
            "Joyful",
            "Angry",
            "Weak\nB) Joyful\nC) Angry\nD) Weak",
            "B) Joyful\nC) Angry\nD) Weak"
        )
        val sanitized = com.example.util.AdventureMissionHelper.sanitizeOptions(corruptedOptions, "B) Joyful")
        assertEquals(listOf("Sad", "Joyful", "Angry", "Weak"), sanitized)

        // 2. Flexible correct answer resolution (prefix-stripped, case-insensitive, letter reference)
        assertTrue(com.example.util.AdventureMissionHelper.isOptionCorrect("Joyful", "joyful", sanitized))
        assertTrue(com.example.util.AdventureMissionHelper.isOptionCorrect("Joyful", "B) Joyful", sanitized))
        assertTrue(com.example.util.AdventureMissionHelper.isOptionCorrect("Joyful", "B", sanitized))
        assertFalse(com.example.util.AdventureMissionHelper.isOptionCorrect("Sad", "B) Joyful", sanitized))

        // 3. Inline pasted A/B/C/D string splits into 4 clean choices
        val pastedInline = com.example.util.AdventureMissionHelper.parseRawOptionsText(
            "A) Fast B) Slow C) Quick D) Rapid"
        )
        assertEquals(listOf("Fast", "Slow", "Quick", "Rapid"), pastedInline)

        // 4. All 5 gameplay modes normalize cleanly on create & edit in repository
        val repository = com.example.data.repository.LinguaQuestRepository()
        val world = repository.adventureWorlds.value.first()
        val level = world.levels.first()

        // 4a. QUIZ with corrupted options
        val quiz = repository.addAdventureMission(
            worldId = world.id,
            levelId = level.id,
            title = "Synonyms",
            description = "Happy",
            type = com.example.data.model.AdventureMissionType.QUIZ,
            targetSentence = "",
            options = corruptedOptions,
            correctAnswer = "B) Joyful",
            clue = "Feeling pleased",
            xp = 40,
            coins = 20
        )!!
        assertEquals(listOf("Sad", "Joyful", "Angry", "Weak"), quiz.options)
        assertEquals("Joyful", quiz.correctAnswer)

        // 4b. WORD_PUZZLE (no blank space chips, targetWord synced)
        val wordPuzzle = repository.addAdventureMission(
            worldId = world.id,
            levelId = level.id,
            title = "Spell It",
            description = "Unscramble",
            type = com.example.data.model.AdventureMissionType.WORD_PUZZLE,
            targetSentence = "",
            options = emptyList(),
            correctAnswer = "ICE CREAM",
            clue = "Cold treat",
            xp = 40,
            coins = 20
        )!!
        val wordPieces = com.example.util.AdventureMissionHelper.buildPuzzlePieces(wordPuzzle)
        assertTrue(wordPieces.none { it.isBlank() })
        assertEquals(8, wordPieces.size)
        assertTrue(com.example.util.AdventureMissionHelper.isPuzzleAnswerCorrect("ICECREAM", wordPuzzle))

        // 4c. SENTENCE_BUILDER (targetSentence and correctAnswer stay synced even if only one supplied)
        val sb = repository.addAdventureMission(
            worldId = world.id,
            levelId = level.id,
            title = "Build Sentence",
            description = "Arrange words",
            type = com.example.data.model.AdventureMissionType.SENTENCE_BUILDER,
            targetSentence = "I love learning English",
            options = emptyList(),
            correctAnswer = "",
            clue = "",
            xp = 40,
            coins = 20
        )!!
        assertEquals("I love learning English", sb.correctAnswer)
        assertEquals(4, com.example.util.AdventureMissionHelper.buildPuzzlePieces(sb).size)
        assertTrue(com.example.util.AdventureMissionHelper.isPuzzleAnswerCorrect("I love learning English", sb))

        // 4d. LISTENING_CHALLENGE updates audioPrompt on edit!
        val listening = repository.addAdventureMission(
            worldId = world.id,
            levelId = level.id,
            title = "Listen Up",
            description = "Choose what you hear",
            type = com.example.data.model.AdventureMissionType.LISTENING_CHALLENGE,
            targetSentence = "Old audio sentence",
            options = listOf("Morning", "Evening"),
            correctAnswer = "Morning",
            clue = "",
            xp = 40,
            coins = 20
        )!!
        repository.updateAdventureMission(
            worldId = world.id,
            levelId = level.id,
            missionId = listening.id,
            title = "Listen Up Updated",
            description = "Choose what you hear",
            type = com.example.data.model.AdventureMissionType.LISTENING_CHALLENGE,
            targetSentence = "Updated audio sentence",
            options = listOf("A) Morning", "B) Night"),
            correctAnswer = "B",
            clue = "",
            xp = 40,
            coins = 20
        )
        val updatedListening = repository.adventureWorlds.value
            .first { it.id == world.id }
            .levels.first { it.id == level.id }
            .missions.first { it.id == listening.id }
        assertEquals("Updated audio sentence", updatedListening.audioPrompt)
        assertEquals(listOf("Morning", "Night"), updatedListening.options)
        assertEquals("Night", updatedListening.correctAnswer)

        // 4e. SPEAKING_CHALLENGE resolves effective speaking target & audio prompt cleanly
        val speaking = repository.addAdventureMission(
            worldId = world.id,
            levelId = level.id,
            title = "Speak Out",
            description = "Say clearly",
            type = com.example.data.model.AdventureMissionType.SPEAKING_CHALLENGE,
            targetSentence = "Good morning everyone",
            options = emptyList(),
            correctAnswer = "",
            clue = "",
            xp = 40,
            coins = 20
        )!!
        assertEquals("Good morning everyone", com.example.util.AdventureMissionHelper.effectiveSpeakingTarget(speaking))
        assertEquals("Good morning everyone", com.example.util.AdventureMissionHelper.effectiveAudioPrompt(speaking))
    }

    @Test
    fun testPronunciationPhoneticSttToleranceAndNBestHypotheses() {
        val target = "Vivid violet waves washed over the quiet valley"

        // 1. Exact real-world Android STT mishearing ("vast", "quite", "belly" for "washed", "quiet", "valley")
        val sttEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "vivid violet waves vast over the quite belly",
            targetPhrase = target
        )
        assertTrue("Expected passing pronunciation score >= 90, got ${sttEval.pronunciationScore}", sttEval.pronunciationScore >= 90)
        assertTrue("All 8 words should match phonetically: ${sttEval.phonemeAccuracy}", sttEval.phonemeAccuracy.all { it.second })
        assertTrue(sttEval.detectedWeakWords.isEmpty())
        assertEquals("vivid violet waves washed over the quiet valley", sttEval.spokenText)

        // 2. N-best hypothesis fusion picks up words heard in alternative STT hypotheses
        val nBestEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "vivid violet waves washed over the",
            targetPhrase = target,
            spokenAlternatives = listOf(
                "vivid violet waves washed over the",
                "vivid violet waves washed over the quiet valley"
            )
        )
        assertTrue(nBestEval.phonemeAccuracy.all { it.second })
        assertTrue(nBestEval.pronunciationScore >= 95)

        // 3. Broad phonetic tolerance works even for non-hardcoded v/w/s/sh STT confusions
        val broadEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "varm vinds sifted softly",
            targetPhrase = "Warm winds shifted softly"
        )
        assertTrue("Broad phonetic match should credit all 4 words: ${broadEval.phonemeAccuracy}", broadEval.phonemeAccuracy.all { it.second })
        assertTrue(broadEval.pronunciationScore >= 90)

        // 4. False-positive protection: genuinely wrong words must STILL be flagged as missed
        val wrongWordsEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "vivid violet waves jumped over the loud mountain",
            targetPhrase = target
        )
        assertEquals(listOf("washed", "quiet", "valley"), wrongWordsEval.detectedWeakWords)
        assertTrue("Wrong words should not earn >= 80%: ${wrongWordsEval.pronunciationScore}", wrongWordsEval.pronunciationScore < 80)

        // 5. Completely unrelated speech must still score very low
        val unrelatedEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "hello my name is rahul",
            targetPhrase = target
        )
        assertTrue(unrelatedEval.pronunciationScore <= 35)
        assertEquals(8, unrelatedEval.detectedWeakWords.size)
    }

    @Test
    fun testDashboardMetricsCalculatorRealCountsAveragesAndFiltering() {
        // 1. Empty state must report exact 0s (no fake coerceAtLeast floors or hardcoded 84.2% / 3,240h)
        val emptySnapshot = com.example.util.DashboardMetricsCalculator.calculate(
            com.example.util.DashboardMetricsInput(
                students = emptyList(),
                teachers = emptyList(),
                submissions = emptyList()
            )
        )
        assertEquals(0, emptySnapshot.totalStudents)
        assertEquals(0, emptySnapshot.activeStudents)
        assertEquals(0, emptySnapshot.totalTeachers)
        assertEquals(0, emptySnapshot.pendingVoiceSubmissions)
        assertEquals("0%", emptySnapshot.avgSpeakingScoreFormatted)
        assertEquals("0%", emptySnapshot.avgFluencyScoreFormatted)
        assertEquals(0, emptySnapshot.totalArcadeChallenges)
        assertEquals(0, emptySnapshot.totalPracticeDrills)
        assertEquals("0m", emptySnapshot.voicePracticeFormatted)

        // 2. Populated cohort verifies exact averages, all game modes + adventure missions, and real voice duration
        val students = listOf(
            com.example.data.model.StudentManagementInfo(
                id = "s1", name = "Aarav", email = "a@s.edu", batch = "Class 10",
                isActive = true, speakingScore = 90, pronunciationScore = 92, fluencyScore = 88, grammarScore = 86,
                streakDays = 5, xpPoints = 1200
            ),
            com.example.data.model.StudentManagementInfo(
                id = "s2", name = "Priya", email = "p@s.edu", batch = "Class 10",
                isActive = true, speakingScore = 70, pronunciationScore = 72, fluencyScore = 74, grammarScore = 75,
                streakDays = 2, xpPoints = 600
            ),
            com.example.data.model.StudentManagementInfo(
                id = "s3", name = "Rohan", email = "r@s.edu", batch = "Class 9",
                isActive = false, speakingScore = 80, pronunciationScore = 82, fluencyScore = 78, grammarScore = 84,
                streakDays = 0, xpPoints = 300
            )
        )
        val teachers = listOf(
            com.example.data.model.User("t1", "Teacher One", "t1@s.edu", com.example.data.model.Role.TEACHER, isActive = true),
            com.example.data.model.User("t2", "Teacher Two", "t2@s.edu", com.example.data.model.Role.TEACHER, isActive = false)
        )
        val submissions = listOf(
            com.example.data.model.StudentSubmission(
                id = "sub1", assignmentId = "a1", studentName = "Aarav", studentAvatar = "🦉",
                audioDurationSeconds = 120, studentTranscript = "Hi", submittedDate = "Today",
                score = 92, status = "GRADED"
            ),
            com.example.data.model.StudentSubmission(
                id = "sub2", assignmentId = "a1", studentName = "Priya", studentAvatar = "🦊",
                audioDurationSeconds = 180, studentTranscript = "Hello", submittedDate = "Today",
                score = null, status = "PENDING"
            )
        )
        val world = com.example.data.model.AdventureWorld(
            id = "w1",
            name = "World 1",
            order = 1,
            description = "Desc",
            tagline = "Tag",
            emoji = "🌍",
            themeColorHex = 0xFF000000,
            gradientStartHex = 0xFF111111,
            gradientEndHex = 0xFF222222,
            levels = listOf(
                com.example.data.model.AdventureLevel(
                    id = "l1", worldId = "w1", levelNumber = 1, title = "L1", description = "D",
                    missions = listOf(
                        com.example.data.model.AdventureMission(
                            id = "m1",
                            levelId = "l1",
                            worldId = "w1",
                            title = "Speak Greeting",
                            description = "Say hello",
                            type = com.example.data.model.AdventureMissionType.SPEAKING_CHALLENGE,
                            targetSentence = "Hello"
                        ),
                        com.example.data.model.AdventureMission(
                            id = "m2",
                            levelId = "l1",
                            worldId = "w1",
                            title = "Quick Quiz",
                            description = "Pick one",
                            type = com.example.data.model.AdventureMissionType.QUIZ,
                            correctAnswer = "A"
                        )
                    )
                )
            )
        )

        val snapshot = com.example.util.DashboardMetricsCalculator.calculate(
            com.example.util.DashboardMetricsInput(
                students = students,
                teachers = teachers,
                submissions = submissions,
                wordMatchChallengesCount = 10,
                missingLettersChallengesCount = 5,
                sentenceBuilderChallengesCount = 8,
                listenChooseChallengesCount = 4,
                pronunciationBattleChallengesCount = 3,
                fastVocabularyChallengesCount = 6,
                grammarChallengesCount = 7,
                pictureVocabChallengesCount = 2,
                adventureWorlds = listOf(world),
                pronunciationDrillsCount = 9,
                speakingPromptsCount = 11
            )
        )

        assertEquals(3, snapshot.totalStudents)
        assertEquals(2, snapshot.activeStudents)
        assertEquals(1, snapshot.inactiveStudents)
        assertEquals(2, snapshot.totalTeachers)
        assertEquals(1, snapshot.activeTeachers)
        assertEquals(1, snapshot.pendingVoiceSubmissions)
        assertEquals(1, snapshot.gradedVoiceSubmissions)
        assertEquals("80.0%", snapshot.avgSpeakingScoreFormatted)
        assertEquals("80.0%", snapshot.avgFluencyScoreFormatted)
        assertEquals(47, snapshot.totalArcadeChallenges) // 10+5+8+4+3+6+7+2+2
        assertEquals(9, snapshot.activeGameModesCount)
        assertEquals(67, snapshot.totalPracticeDrills) // 47 + 9 + 11
        assertEquals(11, snapshot.activePracticeCategoriesCount)
        // Student practice mins: 120 + 60 + 30 = 210m + 5m voice audio = 215m -> 3.6h
        assertEquals(215, snapshot.totalVoicePracticeMinutes)
        assertEquals("3.6h", snapshot.voicePracticeFormatted)
        assertTrue(snapshot.cohortAlerts.any { it.title.contains("Pronunciation") && it.badge.contains("1 student") })
        assertTrue(snapshot.recentActivities.any { it.title.contains("Aarav") })

        // 3. Class scope filter recalculates student count, speaking avg, and submissions for Class 10 only
        val class10Snapshot = com.example.util.DashboardMetricsCalculator.calculate(
            com.example.util.DashboardMetricsInput(
                students = students,
                teachers = teachers,
                submissions = submissions,
                scopeFilter = "Class 10"
            )
        )
        assertEquals(2, class10Snapshot.totalStudents)
        assertEquals(2, class10Snapshot.activeStudents)
        assertEquals(100, class10Snapshot.activeRatePercent)
        assertEquals("80.0%", class10Snapshot.avgSpeakingScoreFormatted)
        assertEquals("81.0%", class10Snapshot.avgFluencyScoreFormatted)
        assertEquals(1, class10Snapshot.pendingVoiceSubmissions)
    }

    @Test
    fun testPermanentDeletionTombstonesSurviveReinstallAndRemoteSync() {
        val repo1 = LinguaQuestRepository(null)

        // Pick one built-in item from each major entity type to delete
        val deletedStudent = repo1.adminStudents.value.first()
        val deletedTeacher = repo1.adminTeachers.value.first()
        val deletedWordMatch = repo1.wordMatchChallenges.value.first()
        val deletedWorld = repo1.adventureWorlds.value.last()
        val deletedExam = repo1.exams.value.first()
        val deletedVocab = repo1.vocabularyWords.value.first()
        val deletedPrompt = repo1.speakingPrompts.value.first()
        val deletedWeek = repo1.addOrUpdateSpeakingWeek(weekNumber = 2, title = "Week 2 Temp")
        val deletedDrill = repo1.pronunciationDrills.value.first()
        val deletedClass = repo1.academicClasses.value.last()

        // Delete them locally and build the exact cloud tombstone set persisted to Supabase
        repo1.deleteStudent(deletedStudent.id)
        repo1.deleteTeacher(deletedTeacher.id)
        repo1.deleteWordMatchChallenge(deletedWordMatch.id)
        val removedWorldIds = repo1.deleteAdventureWorld(deletedWorld.id)
        repo1.deleteExam(deletedExam.id)
        repo1.deleteVocabularyWord(deletedVocab.id)
        repo1.deleteSpeakingPrompt(deletedPrompt.id)
        repo1.deleteSpeakingWeek(deletedWeek.weekNumber)
        repo1.deletePronunciationDrill(deletedDrill.id)
        repo1.deleteClass(deletedClass)

        val cloudTombstones = buildSet {
            addAll(repo1.getDeletedTombstones())
            add(com.example.util.DeletedEntityKeys.student(deletedStudent.id))
            add(com.example.util.DeletedEntityKeys.studentEmail(deletedStudent.email))
            add(com.example.util.DeletedEntityKeys.teacher(deletedTeacher.id))
            add(com.example.util.DeletedEntityKeys.teacherEmail(deletedTeacher.email))
            add(com.example.util.DeletedEntityKeys.challenge(deletedWordMatch.id))
            removedWorldIds.forEach { add(com.example.util.DeletedEntityKeys.challenge(it)) }
            add(com.example.util.DeletedEntityKeys.exam(deletedExam.id))
            add(com.example.util.DeletedEntityKeys.vocabulary(deletedVocab.id))
            add(com.example.util.DeletedEntityKeys.speakingPrompt(deletedPrompt.id))
            add(com.example.util.DeletedEntityKeys.speakingWeek(deletedWeek.weekNumber))
            add(com.example.util.DeletedEntityKeys.pronunciationDrill(deletedDrill.id))
            add(com.example.util.DeletedEntityKeys.academicClass(deletedClass))
        }

        // Simulate a completely fresh app reinstall (brand-new repository with empty preferences)
        val reinstalledRepo = LinguaQuestRepository(null)
        assertTrue(reinstalledRepo.adminStudents.value.any { it.id == deletedStudent.id })
        assertTrue(reinstalledRepo.adminTeachers.value.any { it.id == deletedTeacher.id })
        assertTrue(reinstalledRepo.wordMatchChallenges.value.any { it.id == deletedWordMatch.id })
        assertTrue(reinstalledRepo.adventureWorlds.value.any { it.id == deletedWorld.id })
        assertTrue(reinstalledRepo.exams.value.any { it.id == deletedExam.id })
        assertTrue(reinstalledRepo.vocabularyWords.value.any { it.id == deletedVocab.id })
        assertTrue(reinstalledRepo.speakingPrompts.value.any { it.id == deletedPrompt.id })
        assertTrue(reinstalledRepo.pronunciationDrills.value.any { it.id == deletedDrill.id })
        assertTrue(reinstalledRepo.academicClasses.value.contains(deletedClass))

        // Step 1: Sync fetches cloud tombstones and applies them
        reinstalledRepo.applyDeletedTombstones(cloudTombstones)

        assertFalse(reinstalledRepo.adminStudents.value.any { it.id == deletedStudent.id || it.email.equals(deletedStudent.email, true) })
        assertFalse(reinstalledRepo.adminTeachers.value.any { it.id == deletedTeacher.id || it.email.equals(deletedTeacher.email, true) })
        assertFalse(reinstalledRepo.wordMatchChallenges.value.any { it.id == deletedWordMatch.id })
        assertFalse(reinstalledRepo.adventureWorlds.value.any { it.id == deletedWorld.id })
        assertFalse(reinstalledRepo.exams.value.any { it.id == deletedExam.id })
        assertFalse(reinstalledRepo.vocabularyWords.value.any { it.id == deletedVocab.id })
        assertFalse(reinstalledRepo.speakingPrompts.value.any { it.id == deletedPrompt.id })
        assertFalse(reinstalledRepo.speakingWeeks.value.any { it.weekNumber == deletedWeek.weekNumber })
        assertFalse(reinstalledRepo.pronunciationDrills.value.any { it.id == deletedDrill.id })
        assertFalse(reinstalledRepo.academicClasses.value.contains(deletedClass))

        // Step 2: Even if stale rows still exist in Supabase tables (e.g. RLS blocked hard DELETE),
        // remote merges must NOT resurrect deleted entities while still merging valid non-deleted ones!
        val brandNewStudent = deletedStudent.copy(id = "stu_brand_new_999", name = "Fresh Student", email = "fresh999@school.edu")
        reinstalledRepo.mergeRemoteStudents(listOf(deletedStudent, brandNewStudent))
        assertFalse(reinstalledRepo.adminStudents.value.any { it.id == deletedStudent.id })
        assertTrue(reinstalledRepo.adminStudents.value.any { it.id == brandNewStudent.id })

        val brandNewTeacher = deletedTeacher.copy(id = "tch_brand_new_999", name = "Fresh Teacher", email = "freshtch@school.edu")
        reinstalledRepo.mergeRemoteTeachers(listOf(deletedTeacher, brandNewTeacher))
        assertFalse(reinstalledRepo.adminTeachers.value.any { it.id == deletedTeacher.id })
        assertTrue(reinstalledRepo.adminTeachers.value.any { it.id == brandNewTeacher.id })

        val brandNewExam = deletedExam.copy(id = "exam_brand_new_999", title = "Fresh Exam")
        reinstalledRepo.mergeRemoteExams(listOf(deletedExam, brandNewExam))
        assertFalse(reinstalledRepo.exams.value.any { it.id == deletedExam.id })
        assertTrue(reinstalledRepo.exams.value.any { it.id == brandNewExam.id })

        val brandNewVocab = deletedVocab.copy(id = "vocab_brand_new_999", word = "FreshWord999")
        reinstalledRepo.mergeRemoteVocabulary(listOf(deletedVocab, brandNewVocab))
        assertFalse(reinstalledRepo.vocabularyWords.value.any { it.id == deletedVocab.id })
        assertTrue(reinstalledRepo.vocabularyWords.value.any { it.id == brandNewVocab.id })

        // Even a remote prompt referencing deleted Week 2 must be reassigned to Week 1 instead of resurrecting Week 2
        val brandNewPrompt = deletedPrompt.copy(id = "prompt_brand_new_999", title = "Fresh Topic", weekNumber = deletedWeek.weekNumber)
        reinstalledRepo.mergeRemoteSpeakingPrompts(listOf(deletedPrompt, brandNewPrompt))
        assertFalse(reinstalledRepo.speakingPrompts.value.any { it.id == deletedPrompt.id })
        assertTrue(reinstalledRepo.speakingPrompts.value.any { it.id == brandNewPrompt.id && it.weekNumber == 1 })

        val brandNewWeek = deletedWeek.copy(weekNumber = 99, title = "Week 99")
        reinstalledRepo.mergeRemoteSpeakingWeeks(listOf(deletedWeek, brandNewWeek))
        assertFalse(reinstalledRepo.speakingWeeks.value.any { it.weekNumber == deletedWeek.weekNumber })
        assertTrue(reinstalledRepo.speakingWeeks.value.any { it.weekNumber == 99 })

        val brandNewDrill = deletedDrill.copy(id = "drill_brand_new_999", wordOrSentence = "Fresh Drill")
        reinstalledRepo.mergeRemotePronunciationDrills(listOf(deletedDrill, brandNewDrill))
        assertFalse(reinstalledRepo.pronunciationDrills.value.any { it.id == deletedDrill.id })
        assertTrue(reinstalledRepo.pronunciationDrills.value.any { it.id == brandNewDrill.id })

        reinstalledRepo.mergeRemoteGameChallenges(
            listOf(
                com.example.data.model.SupabaseGameChallenge(
                    id = deletedWordMatch.id,
                    type = "WORD_MATCH",
                    titleOrWord = deletedWordMatch.word,
                    hintOrMeaning = deletedWordMatch.synonym
                ),
                com.example.data.model.SupabaseGameChallenge(
                    id = "wm_brand_new_999",
                    type = "WORD_MATCH",
                    titleOrWord = "Bright",
                    hintOrMeaning = "Radiant"
                )
            )
        )
        assertFalse(reinstalledRepo.wordMatchChallenges.value.any { it.id == deletedWordMatch.id })
        assertTrue(reinstalledRepo.wordMatchChallenges.value.any { it.id == "wm_brand_new_999" })
    }

    @Test
    fun testPronunciationEnforcesStrictWordOrder() {
        val target = "This thick thorn throbbed on the thumb."

        // 1. Exact screenshot bug: "thorn thick this throbbed on the thumb"
        val swappedStartEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "thorn thick this throbbed on the thumb",
            targetPhrase = target
        )
        assertTrue("Wrong word order must NOT pass (>= 80%): ${swappedStartEval.pronunciationScore}", swappedStartEval.pronunciationScore < 80)
        assertTrue("Expected 'this' and 'thorn' flagged wrong: ${swappedStartEval.detectedWeakWords}",
            swappedStartEval.detectedWeakWords.containsAll(listOf("this", "thorn")))
        assertTrue("Feedback should mention word order: ${swappedStartEval.feedback}",
            swappedStartEval.feedback.contains("order", ignoreCase = true))
        assertEquals("thorn thick this throbbed on the thumb", swappedStartEval.spokenText)

        // 2. First word spoken in middle
        val firstInMiddleEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "thick thorn throbbed this on the thumb",
            targetPhrase = target
        )
        assertTrue("First word in middle must NOT pass (>= 80%): ${firstInMiddleEval.pronunciationScore}", firstInMiddleEval.pronunciationScore < 80)
        assertTrue(firstInMiddleEval.detectedWeakWords.contains("this"))
        assertTrue(firstInMiddleEval.feedback.contains("order", ignoreCase = true))

        // 3. First word spoken in middle AND middle word spoken last
        val middleLastEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "thick thorn this on the thumb throbbed",
            targetPhrase = target
        )
        assertTrue("Displaced first + middle words must NOT pass: ${middleLastEval.pronunciationScore}", middleLastEval.pronunciationScore < 80)
        assertTrue(middleLastEval.detectedWeakWords.containsAll(listOf("this", "throbbed")))

        // 4. Completely reversed sentence must score very low
        val reversedEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "thumb the on throbbed thorn thick this",
            targetPhrase = target
        )
        assertTrue("Reversed sentence must score <= 40%: ${reversedEval.pronunciationScore}", reversedEval.pronunciationScore <= 40)
        assertEquals("Reversed alignment: ${reversedEval.phonemeAccuracy}", 6, reversedEval.detectedWeakWords.size)

        // 5. Correct order still passes with full score!
        val correctOrderEval = com.example.service.EvaluationEngine.evaluateSpeech(
            spokenText = "this thick thorn throbbed on the thumb",
            targetPhrase = target
        )
        assertTrue("Exact right order must score >= 95%: ${correctOrderEval.pronunciationScore}", correctOrderEval.pronunciationScore >= 95)
        assertTrue(correctOrderEval.phonemeAccuracy.all { it.second })
        assertTrue(correctOrderEval.detectedWeakWords.isEmpty())
    }

    @Test
    fun testExamFocusGuardAutoSubmitsPartialAnswersOnMinimizeAndSplitScreen() {
        com.example.util.ExamFocusGuard.resetForTests()
        val repo = LinguaQuestRepository(null)
        val exam = repo.exams.value.first { it.questions.size >= 3 }

        // 1. Pre-exam / disarmed state must NEVER trigger auto-submit
        var preExamTriggered = false
        com.example.util.ExamFocusGuard.onUserLeaveHint()
        com.example.util.ExamFocusGuard.onAppStopped()
        com.example.util.ExamFocusGuard.onMultiWindowChanged(true)
        assertFalse(preExamTriggered)

        // 2. Armed exam ignores configuration change (screen rotation)
        var triggerCount = 0
        var capturedReason: com.example.util.ExamLeaveReason? = null
        var submittedPartial: com.example.data.model.ExamSubmission? = null

        val firstQ = exam.questions.first()
        val partialAnswers = mapOf(firstQ.id to firstQ.correctOptionIndex)

        com.example.util.ExamFocusGuard.arm(exam.id) { reason ->
            triggerCount++
            capturedReason = reason
            submittedPartial = repo.submitExam(
                examId = exam.id,
                studentId = "stu_min_test",
                studentName = "Student Minimize Test",
                studentClass = exam.targetClass,
                studentAvatar = "🦉",
                selectedAnswers = partialAnswers,
                timeTakenSeconds = 42
            )
        }

        // Screen rotation must NOT submit and must stay armed
        com.example.util.ExamFocusGuard.onUserLeaveHint(isChangingConfigurations = true)
        com.example.util.ExamFocusGuard.onAppStopped(isChangingConfigurations = true)
        assertEquals(0, triggerCount)
        assertTrue(com.example.util.ExamFocusGuard.isArmedFor(exam.id))

        // 3. Student presses Home / switches to Google -> fires immediately AND only ONCE even when onStop follows
        com.example.util.ExamFocusGuard.onUserLeaveHint(isChangingConfigurations = false)
        com.example.util.ExamFocusGuard.onAppStopped(isChangingConfigurations = false)
        assertEquals(1, triggerCount)
        assertEquals(com.example.util.ExamLeaveReason.APP_MINIMIZED, capturedReason)
        assertFalse(com.example.util.ExamFocusGuard.isArmedFor(exam.id))

        // Verify partial answers were recorded accurately (only 1 completed question gets marks!)
        assertNotNull(submittedPartial)
        assertEquals(firstQ.marks, submittedPartial!!.scoreObtained)
        assertEquals(1, submittedPartial!!.selectedAnswers.size)
        assertTrue(repo.examSubmissions.value.any { it.id == submittedPartial!!.id })

        // 4. Split-screen / floating window also triggers immediate auto-submit
        var splitScreenReason: com.example.util.ExamLeaveReason? = null
        com.example.util.ExamFocusGuard.arm("exam_split_check") { splitScreenReason = it }
        com.example.util.ExamFocusGuard.onMultiWindowChanged(false)
        assertEquals(null, splitScreenReason)
        com.example.util.ExamFocusGuard.onMultiWindowChanged(true)
        assertEquals(com.example.util.ExamLeaveReason.SPLIT_SCREEN, splitScreenReason)
        assertFalse(com.example.util.ExamFocusGuard.isArmedFor("exam_split_check"))

        com.example.util.ExamFocusGuard.resetForTests()
    }

    @Test
    fun testExamInstantAutoVsManualResultDeclaration() {
        val repo = LinguaQuestRepository(null)
        val sampleQuestions = listOf(
            com.example.data.model.ExamQuestion(
                id = "q_decl_1",
                question = "Past tense of 'go'?",
                options = listOf("goed", "went", "gone", "going"),
                correctOptionIndex = 1,
                marks = 10
            ),
            com.example.data.model.ExamQuestion(
                id = "q_decl_2",
                question = "Plural of 'child'?",
                options = listOf("childs", "children", "childes", "childrens"),
                correctOptionIndex = 1,
                marks = 10
            )
        )

        // 1. Instant Auto Exam -> results immediately visible to students after completion
        val autoExam = repo.createExam(
            title = "Instant Auto Grammar Quiz",
            description = "Results declared immediately",
            teacherName = "Admin Faculty",
            targetClass = "Class 10",
            subjectCategory = "English Grammar",
            durationMinutes = 10,
            passingPercentage = 60,
            questions = sampleQuestions,
            autoDeclareResults = true
        )
        assertTrue(autoExam.autoDeclareResults)
        assertTrue(autoExam.resultsDeclared)
        assertTrue(autoExam.areResultsVisibleToStudents)

        // 2. Manual Result Declaration Exam -> created held (hidden from students until declared)
        val manualExam = repo.createExam(
            title = "Mid-Term Manual Declaration Exam",
            description = "Teacher/Admin declares results manually",
            teacherName = "Prof. Vance",
            targetClass = "Class 10",
            subjectCategory = "English Grammar",
            durationMinutes = 15,
            passingPercentage = 60,
            questions = sampleQuestions,
            autoDeclareResults = false
        )
        assertFalse(manualExam.autoDeclareResults)
        assertFalse(manualExam.resultsDeclared)
        assertFalse(manualExam.areResultsVisibleToStudents)

        // Student completes manual exam -> submission is scored internally for teacher/admin,
        // but hidden from student Certificates filter until declared
        val manualSub = repo.submitExam(
            examId = manualExam.id,
            studentId = "stu_manual_1",
            studentName = "Riya Sharma",
            studentClass = "Class 10",
            studentAvatar = "🎓",
            selectedAnswers = mapOf("q_decl_1" to 1, "q_decl_2" to 1),
            timeTakenSeconds = 95
        )
        assertEquals(20, manualSub.scoreObtained)
        assertEquals(100, manualSub.percentage)
        assertTrue(manualSub.isPassed)

        val subsMap = mapOf(manualExam.id to manualSub)
        val hiddenCerts = com.example.ui.screens.student.filterAndSortStudentExams(
            eligibleExams = listOf(manualExam),
            studentSubmissionsMap = subsMap,
            selectedStatusFilter = "Certificates",
            selectedCategoryFilter = "All Categories",
            searchQuery = "",
            currentTimeMillis = System.currentTimeMillis()
        )
        assertTrue("Held manual exam must NOT leak into student Certificates before declaration", hiddenCerts.isEmpty())

        // 3. Admin/Teacher manually declares results -> now visible to student & Certificates
        val declaredExam = repo.setExamResultsDeclared(manualExam.id, true)
        assertNotNull(declaredExam)
        assertFalse(declaredExam!!.autoDeclareResults)
        assertTrue(declaredExam.resultsDeclared)
        assertTrue(declaredExam.areResultsVisibleToStudents)
        assertTrue(declaredExam.resultsDeclaredAtMillis > 0L)

        val revealedCerts = com.example.ui.screens.student.filterAndSortStudentExams(
            eligibleExams = listOf(declaredExam),
            studentSubmissionsMap = subsMap,
            selectedStatusFilter = "Certificates",
            selectedCategoryFilter = "All Categories",
            searchQuery = "",
            currentTimeMillis = System.currentTimeMillis()
        )
        assertEquals(1, revealedCerts.size)

        // 4. Admin/Teacher can hide/undeclare again, or switch mode to Instant Auto
        val hiddenAgain = repo.setExamResultsDeclared(manualExam.id, false)
        assertNotNull(hiddenAgain)
        assertFalse(hiddenAgain!!.areResultsVisibleToStudents)

        val switchedToAuto = repo.setExamResultDeclarationMode(manualExam.id, true)
        assertNotNull(switchedToAuto)
        assertTrue(switchedToAuto!!.autoDeclareResults)
        assertTrue(switchedToAuto.areResultsVisibleToStudents)

        // 5. Switching an auto exam to manual holds results until manually declared
        val switchedToManual = repo.setExamResultDeclarationMode(autoExam.id, false)
        assertNotNull(switchedToManual)
        assertFalse(switchedToManual!!.autoDeclareResults)
        assertFalse(switchedToManual.resultsDeclared)
        assertFalse(switchedToManual.areResultsVisibleToStudents)
    }

    @Test
    fun testPendingStudentExamsHidesHomeCardWhenAllCompleted() {
        val now = 1_765_000_000_000L
        val class6Exam = com.example.data.model.Exam(
            id = "exm_class6_1",
            title = "Grammar Test",
            description = "Class 6 grammar",
            teacherName = "Prof. Vance",
            targetClass = "Class 6",
            isPublished = true
        )
        val class10Exam = com.example.data.model.Exam(
            id = "exm_class10_1",
            title = "Class 10 Grammar",
            description = "Other class exam",
            teacherName = "Prof. Vance",
            targetClass = "Class 10",
            isPublished = true
        )
        val expiredClass6Exam = com.example.data.model.Exam(
            id = "exm_class6_expired",
            title = "Old Expired Quiz",
            description = "Ended yesterday",
            teacherName = "Prof. Vance",
            targetClass = "Class 6",
            isPublished = true,
            availableFromMillis = now - 7_200_000L,
            availableUntilMillis = now - 3_600_000L
        )
        val allExams = listOf(class6Exam, class10Exam, expiredClass6Exam)

        // Before completing Class 6 exam: only Class 6 active exam is pending (NOT Class 10, NOT expired)
        val beforeComplete = com.example.ui.screens.student.getPendingStudentExams(
            exams = allExams,
            examSubmissions = emptyList(),
            studentId = "stu_alex",
            studentName = "Alex Morgan",
            studentClass = "Class 6",
            currentTimeMillis = now
        )
        assertEquals(listOf("exm_class6_1"), beforeComplete.map { it.id })

        // After completing Class 6 exam: pending list is empty -> Home "Online MCQ Exams" card is hidden!
        val submission = com.example.data.model.ExamSubmission(
            id = "sub_1",
            examId = "exm_class6_1",
            examTitle = "Grammar Test",
            studentId = "stu_alex",
            studentName = "Alex Morgan",
            studentClass = "Class 6",
            scoreObtained = 25,
            totalMarks = 25,
            percentage = 100,
            isPassed = true,
            grade = "A+"
        )
        val afterComplete = com.example.ui.screens.student.getPendingStudentExams(
            exams = allExams,
            examSubmissions = listOf(submission),
            studentId = "stu_alex",
            studentName = "Alex Morgan",
            studentClass = "Class 6",
            currentTimeMillis = now
        )
        assertTrue("Expected no pending exams after student completes all eligible exams", afterComplete.isEmpty())

        // Even when Class 6 has ZERO exams while Class 10 has exams, Class 6 must NOT fall back to Class 10 exams
        val noClass6Exams = com.example.ui.screens.student.getPendingStudentExams(
            exams = listOf(class10Exam),
            examSubmissions = emptyList(),
            studentId = "stu_alex",
            studentName = "Alex Morgan",
            studentClass = "Class 6",
            currentTimeMillis = now
        )
        assertTrue("Class 6 student must not see Class 10 exams on Home", noClass6Exams.isEmpty())
    }

    @Test
    fun testStudentAndTeacherAccountIdsAreCollisionFreeAndEmailsNormalized() {
        val repo = com.example.data.repository.LinguaQuestRepository()
        val s1 = repo.registerStudent("Riya Das", "  Riya.Das@School.EDU  ", "Class 8", "1234")
        val s2 = repo.registerStudent("Aman Roy", "AMAN.ROY@SCHOOL.EDU", "Class 8", "5678")
        val s3 = repo.addStudent("Neha Sen", "  NEHA.SEN@School.Edu ", "Class 9")
        val t1 = repo.registerTeacher("Prof A", "  Prof.A@School.EDU ", "English", "4321")
        val t2 = repo.addTeacher("Prof B", "PROF.B@School.Edu", "Grammar", "8765")

        val studentIds = setOf(s1.id, s2.id, s3.id)
        val teacherIds = setOf(t1.id, t2.id)
        assertEquals(3, studentIds.size)
        assertEquals(2, teacherIds.size)
        assertEquals("riya.das@school.edu", s1.email)
        assertEquals("aman.roy@school.edu", s2.email)
        assertEquals("neha.sen@school.edu", s3.email)
        assertEquals("prof.a@school.edu", t1.email)
        assertEquals("prof.b@school.edu", t2.email)
        assertTrue(s1.id.startsWith("std_") && s1.id.count { it == '_' } >= 2)
        assertTrue(t1.id.startsWith("tch_") && t1.id.count { it == '_' } >= 2)
    }

    @Test
    fun testMergeRemoteStudentsPreservesLocalDetailsAndAddsNewRemote() {
        val repo = com.example.data.repository.LinguaQuestRepository()
        val localStudent = repo.addStudent("Kabir Bora", "kabir@school.edu", "Class 10", com.example.data.model.LearningLevel.ADVANCED, "Top speaker")
        val customized = localStudent.copy(
            avatarEmoji = "🦁",
            speakingScore = 92,
            pronunciationScore = 90,
            fluencyScore = 91,
            grammarScore = 88,
            vocabularyScore = 94,
            listeningScore = 89,
            xpPoints = 850,
            teacherNotes = "Prepared for debate team"
        )
        repo.updateStudent(customized)

        val remoteExistingWithDefaults = customized.copy(
            avatarEmoji = "🎓",
            level = com.example.data.model.LearningLevel.INTERMEDIATE,
            speakingScore = 75,
            xpPoints = 900,
            teacherNotes = "Synced from Supabase database"
        )
        val remoteNewStudent = com.example.data.model.StudentManagementInfo(
            id = "std_remote_new_123456",
            name = "Priya Kalita",
            email = "priya.kalita@school.edu",
            avatarEmoji = "🎓",
            batch = "Class 9",
            level = com.example.data.model.LearningLevel.INTERMEDIATE,
            isActive = true,
            speakingScore = 75,
            pronunciationScore = 75,
            fluencyScore = 75,
            grammarScore = 75,
            vocabularyScore = 75,
            listeningScore = 75,
            streakDays = 1,
            xpPoints = 100,
            joinedDate = "2026-12-18",
            teacherNotes = "Synced from Supabase database",
            securityPin = "2468"
        )

        repo.mergeRemoteStudents(listOf(remoteExistingWithDefaults, remoteNewStudent))

        val mergedLocal = repo.adminStudents.value.first { it.id == customized.id }
        assertEquals("🦁", mergedLocal.avatarEmoji)
        assertEquals(com.example.data.model.LearningLevel.ADVANCED, mergedLocal.level)
        assertEquals(92, mergedLocal.speakingScore)
        assertEquals("Prepared for debate team", mergedLocal.teacherNotes)
        assertEquals(900, mergedLocal.xpPoints)

        assertTrue(repo.adminStudents.value.any { it.email == "priya.kalita@school.edu" && it.name == "Priya Kalita" })
    }

    @Test
    fun testCrossDeviceStudentRegistrationUsesConsistentIdAndVerifiesHashedAndLegacyPins() {
        val deviceARepo = com.example.data.repository.LinguaQuestRepository()
        val deviceBRepo = com.example.data.repository.LinguaQuestRepository()

        val hashedPin = com.example.util.SecurityUtils.hashSecret("4829")
        val sharedCloudId = "std_cloud_sync_987654"
        val createdOnA = deviceARepo.registerStudent(
            name = "Aarav Baruah",
            email = "  Aarav.Baruah@School.EDU ",
            batch = "Class 10",
            securityPin = hashedPin,
            customId = sharedCloudId
        )

        assertEquals(sharedCloudId, createdOnA.id)
        assertEquals("aarav.baruah@school.edu", createdOnA.email)
        assertTrue(com.example.util.SecurityUtils.isHashedSecret(createdOnA.securityPin))

        // Simulate Device B (fresh install) merging the student fetched from Supabase
        val remoteFromCloud = deviceARepo.adminStudents.value.first { it.id == sharedCloudId }
        deviceBRepo.mergeRemoteStudents(listOf(remoteFromCloud))

        val loadedOnB = deviceBRepo.adminStudents.value.firstOrNull {
            it.email.equals("aarav.baruah@school.edu", ignoreCase = true)
        }
        assertNotNull(loadedOnB)
        assertEquals(sharedCloudId, loadedOnB!!.id)
        assertTrue(com.example.util.SecurityUtils.verifySecret("4829", loadedOnB.securityPin))
        assertFalse(com.example.util.SecurityUtils.verifySecret("9999", loadedOnB.securityPin))

        // Legacy plaintext PIN rows created by older builds must still verify
        assertTrue(com.example.util.SecurityUtils.verifySecret("1234", "1234"))
        assertFalse(com.example.util.SecurityUtils.verifySecret("1235", "1234"))
    }

    @Test
    fun testStaleEmailTombstoneDoesNotBlockNewlyCreatedOrReactivatedStudentAccount() {
        val tOldDelete = com.example.data.remote.SupabaseService.parseIsoTimestampMillis("2026-12-18T10:00:00.123456+00:00")
        val tNewAccount = com.example.data.remote.SupabaseService.parseIsoTimestampMillis("2026-12-19T04:50:00Z")
        assertTrue(tOldDelete > 0L)
        assertTrue(tNewAccount > tOldDelete)

        val oldIdKey = com.example.util.DeletedEntityKeys.student("std_old_1")
        val newIdKey = com.example.util.DeletedEntityKeys.student("std_new_2")
        val emailKey = com.example.util.DeletedEntityKeys.studentEmail("momroojali58@gmail.com")

        val staleTombstones = mapOf(
            oldIdKey to tOldDelete,
            emailKey to tOldDelete
        )

        // 1. Old deleted student ID must remain blocked
        assertTrue(
            com.example.data.remote.SupabaseService.isAccountDeletedByTombstones(
                idKey = oldIdKey,
                emailKey = emailKey,
                accountCreatedAtMillis = tOldDelete - 60_000L,
                tombstoneTimestamps = staleTombstones
            )
        )

        // 2. Newly created student ID with the same email must NOT be blocked by stale email tombstone
        assertFalse(
            com.example.data.remote.SupabaseService.isAccountDeletedByTombstones(
                idKey = newIdKey,
                emailKey = emailKey,
                accountCreatedAtMillis = tNewAccount,
                tombstoneTimestamps = staleTombstones
            )
        )

        // 3. Even if timestamps are missing (0L), a different active student ID must NOT be hidden by an email-only tombstone
        assertFalse(
            com.example.data.remote.SupabaseService.isAccountDeletedByTombstones(
                idKey = newIdKey,
                emailKey = emailKey,
                accountCreatedAtMillis = 0L,
                tombstoneTimestamps = mapOf(emailKey to 0L)
            )
        )

        // 4. Reactivated row with same ID whose created_at is newer than the tombstone must be allowed
        assertFalse(
            com.example.data.remote.SupabaseService.isAccountDeletedByTombstones(
                idKey = oldIdKey,
                emailKey = emailKey,
                accountCreatedAtMillis = tNewAccount,
                tombstoneTimestamps = staleTombstones
            )
        )
    }

    @Test
    fun testCrossDeviceStudentLookupHandlesNormalizationDuplicatesPaginationAndEmptyTable() = kotlinx.coroutines.runBlocking {
        // 1. Identifier normalization strips zero-width chars, BOM, NBSP, whitespace, and lowercases
        assertEquals(
            "momroojali58@gmail.com",
            com.example.data.remote.SupabaseService.normalizeIdentifier(" \uFEFF\u00A0MomroojAli58\u200B@Gmail.com\u200D ")
        )

        // 2. Placeholder Supabase credentials must report not configured
        val service = com.example.data.remote.SupabaseService()
        service.supabaseUrl = "https://your-project.supabase.co"
        service.supabaseAnonKey = "valid-key"
        assertFalse(service.isConfigured())
        service.supabaseUrl = "https://realproject.supabase.co"
        service.supabaseAnonKey = "your-supabase-anon-key"
        assertFalse(service.isConfigured())

        // 3. Mock PostgREST server testing trailing slash, mixed-case duplicates, pagination (>1000 rows), and empty/RLS response
        val mode = java.util.concurrent.atomic.AtomicInteger(0) // 0 = duplicates, 1 = paginated fallback, 2 = empty/RLS
        val capturedPaths = java.util.Collections.synchronizedList(mutableListOf<String>())
        val server = java.net.ServerSocket(0)
        val port = server.localPort
        val keepRunning = java.util.concurrent.atomic.AtomicBoolean(true)
        val serverThread = Thread {
            while (keepRunning.get()) {
                try {
                    val socket = server.accept()
                    socket.use { client ->
                        val rawIn = client.getInputStream()
                        val byteBuf = java.io.ByteArrayOutputStream()
                        while (true) {
                            val b = rawIn.read()
                            if (b == -1) break
                            byteBuf.write(b)
                            if (byteBuf.toString("UTF-8").endsWith("\r\n\r\n")) break
                        }
                        val requestLine = byteBuf.toString("UTF-8").split("\r\n").firstOrNull().orEmpty()
                        val path = requestLine.split(" ").getOrNull(1).orEmpty()
                        capturedPaths.add(path)

                        val respBody = when {
                            path.contains("/student_progress") -> "[]"
                            mode.get() == 0 && path.contains("email=ilike.") -> {
                                org.json.JSONArray().apply {
                                    // Blank PIN newer ghost row
                                    put(org.json.JSONObject().apply {
                                        put("id", "std_blank")
                                        put("name", "Ghost")
                                        put("email", "momroojali58@gmail.com")
                                        put("security_pin", "")
                                        put("created_at", "2026-12-19T10:00:00Z")
                                    })
                                    // Valid mixed-case row with real PIN
                                    put(org.json.JSONObject().apply {
                                        put("id", "std_valid")
                                        put("name", "Momrooj Ali")
                                        put("email", "MomroojAli58@gmail.com")
                                        put("security_pin", "123456")
                                        put("created_at", "2026-12-18T10:00:00Z")
                                    })
                                }.toString()
                            }
                            mode.get() == 1 && path.contains("offset=0") -> {
                                org.json.JSONArray().apply {
                                    for (i in 0 until 1000) {
                                        put(org.json.JSONObject().apply {
                                            put("id", "std_p1_$i")
                                            put("name", "Student $i")
                                            put("email", "student$i@school.edu")
                                            put("security_pin", "1111")
                                        })
                                    }
                                }.toString()
                            }
                            mode.get() == 1 && path.contains("offset=1000") -> {
                                org.json.JSONArray().apply {
                                    put(org.json.JSONObject().apply {
                                        put("id", "std_page2")
                                        put("name", "Momrooj Page2")
                                        put("email", " \u00A0MomroojAli58@gmail.com ")
                                        put("security_pin", "654321")
                                        put("created_at", "2026-12-19T05:00:00Z")
                                    })
                                }.toString()
                            }
                            else -> "[]"
                        }
                        val bytes = respBody.toByteArray(Charsets.UTF_8)
                        val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                        client.getOutputStream().write(headers.toByteArray(Charsets.UTF_8))
                        client.getOutputStream().write(bytes)
                        client.getOutputStream().flush()
                    }
                } catch (_: Exception) {
                    if (!keepRunning.get()) break
                }
            }
        }
        serverThread.isDaemon = true
        serverThread.start()

        try {
            service.supabaseUrl = "http://127.0.0.1:$port/"
            service.supabaseAnonKey = "test-anon-key"
            assertTrue(service.isConfigured())

            // Duplicate selection prefers valid non-blank PIN row and avoids double slash
            mode.set(0)
            val dupResult = service.fetchStudentByIdentifier("\u200BMomroojAli58@gmail.com ")
            assertTrue(dupResult is com.example.data.remote.RemoteAccountLookup.Found)
            assertEquals("std_valid", (dupResult as com.example.data.remote.RemoteAccountLookup.Found).account.id)
            assertFalse(service.lastStudentLookupSawEmptyTable)
            assertTrue(capturedPaths.none { it.startsWith("//rest/") })

            // Paginated fallback scan finds account beyond row 1000 even with NBSP/spaces
            mode.set(1)
            val pageResult = service.fetchStudentByIdentifier("momroojali58@gmail.com")
            assertTrue(pageResult is com.example.data.remote.RemoteAccountLookup.Found)
            assertEquals("std_page2", (pageResult as com.example.data.remote.RemoteAccountLookup.Found).account.id)
            assertFalse(service.lastStudentLookupSawEmptyTable)

            // Empty/RLS-blocked table sets diagnostic flag without throwing
            mode.set(2)
            val emptyResult = service.fetchStudentByIdentifier("momroojali58@gmail.com")
            assertTrue(emptyResult is com.example.data.remote.RemoteAccountLookup.NotFound)
            assertTrue(service.lastStudentLookupSawEmptyTable)
        } finally {
            keepRunning.set(false)
            try { server.close() } catch (_: Exception) {}
        }
    }
}
