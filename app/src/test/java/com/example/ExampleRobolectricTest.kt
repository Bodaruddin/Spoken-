package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.model.Exam
import com.example.data.model.ExamQuestion
import com.example.data.model.NovaChatMessage
import com.example.data.model.Role
import com.example.data.model.SpeakingPrompt
import com.example.data.model.VocabularyActivityType
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.ui.MainViewModel
import com.example.ui.SpeakingSubTab
import com.example.ui.StudentTab
import com.example.ui.screens.student.StudentHomeScreen
import com.example.ui.screens.student.VocabularyChallengeGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `verify application name resource`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Speakly", appName)
  }

  @Test
  fun `renamed introduction topic invalidates stale time words session`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = AppPreferences(app)
    val vm = MainViewModel(app)
    val studentId = vm.currentUser.value.id.ifBlank { "default_student" }

    // Seed stale cached Time Words session under topic_time_words
    prefs.saveNovaSession(
      studentId,
      "topic_time_words",
      listOf(
        NovaChatMessage(
          id = "stale_1",
          isNova = true,
          text = "Hi! I'm Nova 😊\nLet's practice “Time Words (In, On, At)”.\n\n🕒 When do you usually go to school?",
          audioPrompt = "When do you usually go to school?",
          isQuestion = true,
          questionNumber = 1
        )
      )
    )

    val introTopic = SpeakingPrompt(
      id = "topic_time_words",
      title = "Introduction",
      category = "Greetings",
      question = "Hello! How are you?",
      followUpTip = "Greet politely and share how you feel.",
      recommendedKeywords = listOf("hello", "doing great", "thank you"),
      emoji = "🕒"
    )

    vm.selectConversationTopic(introTopic)
    val messages = vm.novaChatMessages.value
    assertEquals(1, messages.size)
    val bubbleText = messages.first().text
    assertTrue(bubbleText.contains("Introduction"))
    assertTrue(bubbleText.contains("Hello! How are you?"))
    assertFalse(bubbleText.contains("Time Words"))
    assertFalse(bubbleText.contains("When do you usually go to school?"))
    assertEquals("Hello! How are you?", vm.activeCoachQuestion.value)
  }

  @Test
  fun `exam time window accurately detects before start, open, and expired auto-hide states`() {
    val baseTime = 1_750_000_000_000L
    val scheduledExam = Exam(
      id = "exam_timed_1",
      title = "Timed Grammar Quiz",
      description = "Windowed test",
      teacherName = "Prof. Eleanor",
      availableFromMillis = baseTime + 60_000L,
      availableUntilMillis = baseTime + 300_000L
    )

    // Before start time
    assertTrue(scheduledExam.isBeforeStartAt(baseTime))
    assertFalse(scheduledExam.isExpiredAt(baseTime))
    assertFalse(scheduledExam.isOpenForStudentAt(baseTime))

    // During open window
    val insideWindow = baseTime + 120_000L
    assertFalse(scheduledExam.isBeforeStartAt(insideWindow))
    assertFalse(scheduledExam.isExpiredAt(insideWindow))
    assertTrue(scheduledExam.isOpenForStudentAt(insideWindow))

    // After end time -> automatically hidden from student panel
    val afterWindow = baseTime + 301_000L
    assertFalse(scheduledExam.isBeforeStartAt(afterWindow))
    assertTrue(scheduledExam.isExpiredAt(afterWindow))
    assertFalse(scheduledExam.isOpenForStudentAt(afterWindow))

    // Always open exam (0L bounds)
    val alwaysOpenExam = Exam(
      id = "exam_open_1",
      title = "Always Open Quiz",
      description = "No deadline",
      teacherName = "Prof. Eleanor"
    )
    assertFalse(alwaysOpenExam.hasTimeWindow)
    assertTrue(alwaysOpenExam.isOpenForStudentAt(afterWindow))
    assertFalse(alwaysOpenExam.isExpiredAt(afterWindow))
  }

  @Test
  fun `teacher updateExam updates exam fields, questions, and schedule window in place`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = AppPreferences(app)
    val vm = MainViewModel(app)

    val initialQ = ExamQuestion(
      id = "q_init_1",
      question = "She ___ to school daily.",
      options = listOf("go", "goes", "going", "gone"),
      correctOptionIndex = 1,
      marks = 10
    )

    val created = vm.createExam(
      title = "Initial Grammar Quiz",
      description = "Draft description",
      targetClass = "Class 8",
      subjectCategory = "English Grammar",
      durationMinutes = 15,
      passingPercentage = 60,
      questions = listOf(initialQ),
      availableFromMillis = 0L,
      availableUntilMillis = 0L
    )

    val startMillis = 1_800_000_000_000L
    val endMillis = startMillis + 1_800_000L
    val updatedQuestions = listOf(
      initialQ.copy(question = "He ___ to school every morning.", marks = 15),
      ExamQuestion(
        id = "q_added_2",
        question = "They ___ football yesterday.",
        options = listOf("play", "plays", "played", "playing"),
        correctOptionIndex = 2,
        marks = 15
      )
    )

    val updated = vm.updateExam(
      examId = created.id,
      title = "Updated Grammar Midterm",
      description = "Timed exam for Class 9",
      targetClass = "Class 9",
      subjectCategory = "English Grammar",
      durationMinutes = 30,
      passingPercentage = 70,
      questions = updatedQuestions,
      availableFromMillis = startMillis,
      availableUntilMillis = endMillis,
      dueDate = "Scheduled Window"
    )

    assertNotNull(updated)
    assertEquals(created.id, updated!!.id)
    assertEquals("Updated Grammar Midterm", updated.title)
    assertEquals("Class 9", updated.targetClass)
    assertEquals(30, updated.durationMinutes)
    assertEquals(70, updated.passingPercentage)
    assertEquals(30, updated.totalMarks)
    assertEquals(2, updated.questions.size)
    assertEquals(startMillis, updated.availableFromMillis)
    assertEquals(endMillis, updated.availableUntilMillis)

    val inState = vm.exams.value.firstOrNull { it.id == created.id }
    assertNotNull(inState)
    assertEquals("Updated Grammar Midterm", inState!!.title)
    assertEquals(endMillis, inState.availableUntilMillis)

    val persisted = prefs.getExams()?.firstOrNull { it.id == created.id }
    assertNotNull(persisted)
    assertEquals(startMillis, persisted!!.availableFromMillis)
    assertEquals(endMillis, persisted.availableUntilMillis)
  }

  @Test
  fun `unifiedLogin automatically detects Student, Faculty, and Admin roles from credentials`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = MainViewModel(app)

    // Student credentials -> automatically detected as STUDENT
    val studentRes = vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    assertTrue(studentRes is MainViewModel.UnifiedLoginResult.Success)
    assertEquals(Role.STUDENT, (studentRes as MainViewModel.UnifiedLoginResult.Success).role)

    // Logout and re-login as Student -> must still detect STUDENT, not ADMIN
    vm.logout()
    val reloginStudent = vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    assertTrue(reloginStudent is MainViewModel.UnifiedLoginResult.Success)
    assertEquals(Role.STUDENT, (reloginStudent as MainViewModel.UnifiedLoginResult.Success).role)

    // Faculty credentials -> automatically detected as TEACHER
    vm.logout()
    val teacherRes = vm.unifiedLogin("e.vance@linguaquest.edu", "7321")
    assertTrue(teacherRes is MainViewModel.UnifiedLoginResult.Success)
    assertEquals(Role.TEACHER, (teacherRes as MainViewModel.UnifiedLoginResult.Success).role)

    // Admin credentials -> automatically detected as ADMIN
    vm.logout()
    val adminRes = vm.unifiedLogin("admin@linguaquest.edu", "1234")
    assertTrue(adminRes is MainViewModel.UnifiedLoginResult.Success)
    assertEquals(Role.ADMIN, (adminRes as MainViewModel.UnifiedLoginResult.Success).role)
  }

  @Test
  fun `grammar challenge packs and scoped questions persist across preferences`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = AppPreferences(app)
    val vm = MainViewModel(app)

    val newPack = vm.addGrammarChallengePack(
      title = "Conditionals Challenge",
      description = "Master Zero, First, and Second Conditionals.",
      themeStyle = "Tenses",
      xpReward = 55,
      createdBy = "Prof. Eleanor Vance"
    )
    vm.addGrammarChallenge(
      question = "If it rains tomorrow, we ___ at home.",
      options = listOf("stay", "will stay", "stayed", "staying"),
      correctIndex = 1,
      explanation = "First conditional uses 'will + base verb' in the result clause.",
      category = newPack.themeStyle,
      createdBy = "Prof. Eleanor Vance",
      packId = newPack.id
    )
    vm.addGrammarChallenge(
      question = "If I ___ rich, I would travel the world.",
      options = listOf("am", "was", "were", "will be"),
      correctIndex = 2,
      explanation = "Second conditional uses 'were' for hypothetical states.",
      category = newPack.themeStyle,
      createdBy = "Prof. Eleanor Vance",
      packId = newPack.id
    )

    val savedPacks = prefs.getGrammarChallengePacks()
    assertNotNull(savedPacks)
    assertTrue(savedPacks!!.any { it.id == newPack.id && it.title == "Conditionals Challenge" && it.xpReward == 55 })

    val savedQuestions = prefs.getGrammarChallenges()
    assertNotNull(savedQuestions)
    val packQuestions = savedQuestions!!.filter { it.packId == newPack.id }
    assertEquals(2, packQuestions.size)
  }

  @Test
  fun `fast vocabulary packs, multi-question items, and progress persist across preferences`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = AppPreferences(app)
    val vm = MainViewModel(app)

    val newPack = vm.addFastVocabularyPack(
      title = "Business English",
      description = "Essential workplace & interview vocabulary.",
      themeStyle = "Medium",
      durationSeconds = 90,
      xpReward = 75,
      createdBy = "Prof. Eleanor Vance"
    )
    vm.addFastVocabularyChallenge(
      word = "Consensus",
      prompt = "What does 'Consensus' mean?",
      options = listOf("General agreement", "Formal complaint", "Strict rule", "Sudden delay"),
      correctIndex = 0,
      createdBy = "Prof. Eleanor Vance",
      packId = newPack.id
    )
    vm.addFastVocabularyChallenge(
      word = "Delegate",
      prompt = "To 'Delegate' a task means to:",
      options = listOf("Ignore it completely", "Entrust it to someone else", "Delete the file", "Refuse to participate"),
      correctIndex = 1,
      createdBy = "Prof. Eleanor Vance",
      packId = newPack.id
    )
    vm.recordFastVocabularyResult(
      packId = newPack.id,
      correctCount = 2,
      totalCount = 2,
      xpAwarded = 75
    )

    val savedPacks = prefs.getFastVocabularyPacks()
    assertNotNull(savedPacks)
    assertTrue(savedPacks!!.any { it.id == newPack.id && it.title == "Business English" && it.durationSeconds == 90 && it.xpReward == 75 })

    val savedQuestions = prefs.getFastVocabularyChallenges()
    assertNotNull(savedQuestions)
    val packQuestions = savedQuestions!!.filter { it.packId == newPack.id }
    assertEquals(2, packQuestions.size)

    val savedProgress = prefs.getFastVocabularyProgress()
    assertNotNull(savedProgress)
    assertTrue(newPack.id in savedProgress!!.playedPackIds)
    assertEquals(75, savedProgress.totalXpEarned)
    assertEquals(100, savedProgress.bestScorePercent)
  }

  @Test
  fun `tapping ai speaking opens challenge topic selection roadmap before nova chat`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = MainViewModel(app)
    vm.selectSpeakingSubTab(SpeakingSubTab.AI_PARTNER)
    vm.selectStudentTab(StudentTab.HOME)

    composeTestRule.setContent {
      StudentHomeScreen(viewModel = vm)
    }

    composeTestRule.onNodeWithTag("student_home_screen")
      .performScrollToNode(hasTestTag("home_ai_speaking_card"))
    composeTestRule.onNodeWithTag("home_ai_speaking_card").performClick()

    assertEquals(StudentTab.PRACTICE, vm.currentStudentTab.value)
    assertEquals(SpeakingSubTab.TOPICS_ROADMAP, vm.speakingSubTab.value)

    // Selecting a topic from the challenge roadmap launches Nova AI Chat for that topic
    val chosenTopic = vm.speakingPrompts.value.first()
    vm.startTopicConversation(chosenTopic)
    assertEquals(SpeakingSubTab.AI_PARTNER, vm.speakingSubTab.value)
    assertEquals(chosenTopic.id, vm.activeConversationTopic.value?.id)

    // Re-entering Practice tab via bottom nav or footer returns to the challenge selection page
    vm.selectStudentTab(StudentTab.HOME)
    vm.selectStudentTab(StudentTab.PRACTICE)
    assertEquals(SpeakingSubTab.TOPICS_ROADMAP, vm.speakingSubTab.value)
  }

  @Test
  fun `vocabulary challenge 5-activity items, mode configs, and progress persist across preferences`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = AppPreferences(app)
    val vm = MainViewModel(app)

    val createdPic = vm.addWordMatchChallenge(
      word = "Rainbow",
      definition = "Colorful arc in the sky after rain",
      category = "Nature",
      createdBy = "Prof. Eleanor Vance",
      activityType = VocabularyActivityType.PICTURE_MATCHING.name,
      pictureEmoji = "🌈",
      distractors = listOf("Volcano", "Anchor", "Glacier")
    )
    val createdScramble = vm.addWordMatchChallenge(
      word = "Horizon",
      definition = "Line where the earth meets the sky",
      category = "Nature",
      createdBy = "Prof. Eleanor Vance",
      activityType = VocabularyActivityType.WORD_SCRAMBLE.name,
      pictureEmoji = "🌅",
      scrambleHint = "Where sky and land seem to touch"
    )

    val picMode = vm.vocabularyModeConfigs.value.first { it.activityType == VocabularyActivityType.PICTURE_MATCHING }
    val oppMode = vm.vocabularyModeConfigs.value.first { it.activityType == VocabularyActivityType.OPPOSITE_WORDS }
    vm.updateVocabularyModeConfig(picMode.copy(title = "Picture Blitz", questionsPerRound = 6, xpReward = 70))
    vm.updateVocabularyModeConfig(oppMode.copy(isEnabled = false))

    vm.recordVocabularyChallengeResult(
      activityType = VocabularyActivityType.SYNONYMS,
      correctCount = 4,
      totalCount = 5,
      xpAwarded = 45
    )

    val savedItems = prefs.getWordMatchChallenges()
    assertNotNull(savedItems)
    assertTrue(savedItems!!.any { it.id == createdPic.id && it.pictureEmoji == "🌈" && it.activityType == "PICTURE_MATCHING" })
    assertTrue(savedItems.any { it.id == createdScramble.id && it.scrambleHint == "Where sky and land seem to touch" && it.activityType == "WORD_SCRAMBLE" })

    val savedConfigs = prefs.getVocabularyModeConfigs()
    assertNotNull(savedConfigs)
    val persistedPic = savedConfigs!!.first { it.activityType == VocabularyActivityType.PICTURE_MATCHING }
    val persistedOpp = savedConfigs.first { it.activityType == VocabularyActivityType.OPPOSITE_WORDS }
    assertEquals("Picture Blitz", persistedPic.title)
    assertEquals(6, persistedPic.questionsPerRound)
    assertEquals(70, persistedPic.xpReward)
    assertFalse(persistedOpp.isEnabled)

    val savedProgress = prefs.getVocabularyChallengeProgress()
    assertNotNull(savedProgress)
    assertTrue(VocabularyActivityType.SYNONYMS.name in savedProgress!!.completedModes)
    assertEquals(45, savedProgress.totalXpEarned)
    assertEquals(80, savedProgress.bestAccuracyPercent)
  }

  @Test
  fun `vocabulary challenge UI renders 5 modes, plays picture matching, and respects teacher toggle`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = MainViewModel(app)

    composeTestRule.setContent {
      VocabularyChallengeGame(
        viewModel = vm,
        onClose = {}
      )
    }

    composeTestRule.onNodeWithTag("vocab_challenge_progress_card").assertDoesNotExist()
    composeTestRule.onNodeWithText("🏆 My Vocabulary Progress").assertDoesNotExist()

    composeTestRule.onNodeWithTag("vocab_challenge_modes_list")
      .performScrollToNode(hasTestTag("vocab_mode_card_picture_matching"))
    composeTestRule.onNodeWithTag("vocab_mode_card_picture_matching").assertIsDisplayed()

    composeTestRule.onNodeWithTag("vocab_challenge_modes_list")
      .performScrollToNode(hasTestTag("vocab_mode_card_synonyms"))
    composeTestRule.onNodeWithTag("vocab_mode_card_synonyms").assertIsDisplayed()

    // Teacher disables Synonyms mode -> immediately removed from Student Portal selection list
    val synMode = vm.vocabularyModeConfigs.value.first { it.activityType == VocabularyActivityType.SYNONYMS }
    vm.updateVocabularyModeConfig(synMode.copy(isEnabled = false))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("vocab_mode_card_synonyms").assertDoesNotExist()

    // Launch Picture Matching activity
    composeTestRule.onNodeWithTag("vocab_challenge_modes_list")
      .performScrollToNode(hasTestTag("vocab_play_btn_picture_matching"))
    composeTestRule.onNodeWithTag("vocab_play_btn_picture_matching").performClick()

    composeTestRule.onNodeWithTag("vocab_question_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("vocab_option_0").performScrollTo().assertIsDisplayed()

    // Back button returns to modes list
    composeTestRule.onNodeWithTag("vocab_play_back_btn").performClick()
    composeTestRule.onNodeWithTag("vocab_challenge_modes_list").assertIsDisplayed()
  }

  @Test
  fun `remote merge decodes vocabulary 5-activity metadata and mode config`() {
    val repository = com.example.data.repository.LinguaQuestRepository(null)
    val extraJson = org.json.JSONObject().apply {
      put("activityType", "OPPOSITE_WORDS")
      put("pictureEmoji", "⚖️")
      put("synonym", "")
      put("antonym", "Fragile")
      put("scrambleHint", "")
    }.toString()
    val modeExtraJson = org.json.JSONObject().apply {
      put("questionsPerRound", 8)
      put("isEnabled", true)
    }.toString()

    repository.mergeRemoteGameChallenges(
      listOf(
        com.example.data.model.SupabaseGameChallenge(
          id = "wm_remote_1",
          type = "WORD_MATCH",
          titleOrWord = "Durable",
          hintOrMeaning = "Able to withstand wear and damage",
          category = "Materials",
          options = listOf("Strong", "Heavy", "Bright"),
          extraData = extraJson,
          createdBy = "Remote Teacher"
        ),
        com.example.data.model.SupabaseGameChallenge(
          id = "vm_mode_OPPOSITE_WORDS",
          type = "VOCAB_MODE_CONFIG",
          titleOrWord = "Antonym Arena",
          hintOrMeaning = "Master opposite pairs",
          category = "OPPOSITE_WORDS",
          correctIndex = 90,
          extraData = modeExtraJson,
          createdBy = "Remote Teacher"
        )
      )
    )

    val mergedItem = repository.wordMatchChallenges.value.firstOrNull { it.id == "wm_remote_1" }
    assertNotNull(mergedItem)
    assertEquals("OPPOSITE_WORDS", mergedItem?.activityType)
    assertEquals("Fragile", mergedItem?.antonym)
    assertEquals(listOf("Strong", "Heavy", "Bright"), mergedItem?.distractors)

    val mergedMode = repository.vocabularyModeConfigs.value.first {
      it.activityType == VocabularyActivityType.OPPOSITE_WORDS
    }
    assertEquals("Antonym Arena", mergedMode.title)
    assertEquals(8, mergedMode.questionsPerRound)
    assertEquals(90, mergedMode.xpReward)
    assertTrue(mergedMode.isEnabled)
  }

  @Test
  fun `nova two-step gemini parser and chat bubble display original corrected and explanation`() {
    val voiceCorrectJson = """
      {
        "hasMistake": true,
        "correctedSentence": "I go to school every day.",
        "explanation": "Capitalize I and add a period.",
        "naturalEnglish": "",
        "grammarScore": 90
      }
    """.trimIndent()
    val parsedVoiceCorrect = com.example.service.GeminiSpeechEvaluator.parseGrammarEvaluationJson(
      textOutput = voiceCorrectJson,
      cleanSpoken = "i go to school every day",
      isVoiceInput = true
    ).getOrThrow()
    assertFalse(parsedVoiceCorrect.hasMistake)
    assertEquals(null, parsedVoiceCorrect.correctedSentence)

    val llmMissedErrorJson = """
      {
        "hasMistake": false,
        "correctedSentence": "",
        "explanation": "",
        "naturalEnglish": "",
        "overallScore": 92,
        "grammarScore": 95,
        "feedback": "Excellent!"
      }
    """.trimIndent()
    val caughtBySafetyNet = com.example.service.GeminiSpeechEvaluator.parseGrammarEvaluationJson(
      textOutput = llmMissedErrorJson,
      cleanSpoken = "I am go to school every day.",
      isVoiceInput = false
    ).getOrThrow()
    assertTrue(caughtBySafetyNet.hasMistake)
    assertEquals("I go to school every day.", caughtBySafetyNet.correctedSentence)
    assertTrue(caughtBySafetyNet.grammarScore <= 72)

    val step2Json = """
      {
        "aiCoachResponse": "Excellent! That sounds like a nice routine. What time do your classes start?",
        "followUpQuestion": "What time do your classes start?",
        "hint": "Say what time your first class begins.",
        "exampleAnswers": ["My classes start at 9 AM."],
        "isSessionSummary": false,
        "improvementSuggestions": []
      }
    """.trimIndent()
    val finalCloudEval = com.example.service.GeminiSpeechEvaluator.parseEvaluationOutput(
      textOutput = step2Json,
      cleanSpoken = "I am go to school every day.",
      targetPhrase = null,
      model = "gemini-3.5-flash-lite",
      isClosingTurn = false,
      grammarEval = caughtBySafetyNet
    ).getOrThrow()

    assertTrue(finalCloudEval.hasGrammarMistake)
    assertEquals("I go to school every day.", finalCloudEval.correctedSentence)
    val cloudReply = finalCloudEval.aiCoachResponse.orEmpty()
    assertTrue(cloudReply.contains("❌ Your Sentence: \"I am go to school every day.\""))
    assertTrue(cloudReply.contains("✅ Correct Sentence: \"I go to school every day.\""))
    assertTrue(cloudReply.contains("📖 Explanation:"))
    assertFalse(cloudReply.contains("Excellent!"))
    assertTrue(cloudReply.endsWith("What time do your classes start?"))

    val novaMsg = NovaChatMessage(
      id = "nova_test_correction",
      isNova = true,
      text = cloudReply,
      audioPrompt = com.example.service.HumanConversationEngine.buildSpokenAudioPrompt(cloudReply, finalCloudEval),
      evaluation = finalCloudEval,
      isQuestion = true
    )

    composeTestRule.setContent {
      com.example.ui.screens.student.NovaChatBubble(
        message = novaMsg,
        isPlayingAudio = false,
        onPlayAudio = {}
      )
    }

    composeTestRule.onNodeWithTag("nova_grammar_correction_card").assertIsDisplayed()
  }

  @Test
  fun `student nova ai page removes api connection option and restricts api config to teacher and admin`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = MainViewModel(app)

    // Admin viewing as Student (Role.STUDENT) -> API connection option must not appear and cannot be opened/edited
    vm.unifiedLogin("admin@linguaquest.edu", "1234")
    vm.switchRole(Role.STUDENT)
    assertEquals(Role.STUDENT, vm.currentUser.value.role)

    composeTestRule.setContent {
      com.example.ui.screens.student.NovaGeminiAssistantScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nova_gemini_assistant_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nova_gemini_status_pill").assertDoesNotExist()
    composeTestRule.onNodeWithText("Setup Gemini", substring = true, ignoreCase = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Gemini Live", substring = true, ignoreCase = true).assertDoesNotExist()

    val initialModel = vm.activeAiModel.value
    val initialKey = vm.geminiApiKey.value
    val initialProvider = vm.aiProviderType.value
    val initialEndpoint = vm.customEndpointUrl.value
    val initialCustomModel = vm.customModelName.value

    vm.openAiKeyDialog()
    assertFalse(vm.showAiKeyDialog.value)
    vm.saveCustomGeminiApiKey("blocked-student-key")
    vm.setAiModel("blocked-model")
    vm.setAiProviderType("CUSTOM_OPENAI")
    vm.setCustomEndpointUrl("https://blocked.example.com/v1")
    vm.setCustomModelName("blocked-custom-model")

    assertEquals(initialKey, vm.geminiApiKey.value)
    assertEquals(initialModel, vm.activeAiModel.value)
    assertEquals(initialProvider, vm.aiProviderType.value)
    assertEquals(initialEndpoint, vm.customEndpointUrl.value)
    assertEquals(initialCustomModel, vm.customModelName.value)

    // Teacher role -> allowed to open and manage API connection
    vm.switchRole(Role.TEACHER)
    vm.openAiKeyDialog()
    assertTrue(vm.showAiKeyDialog.value)
    vm.closeAiKeyDialog()
    assertFalse(vm.showAiKeyDialog.value)

    // Admin role -> allowed to open and manage API connection
    vm.switchRole(Role.ADMIN)
    vm.openAiKeyDialog()
    assertTrue(vm.showAiKeyDialog.value)
    vm.closeAiKeyDialog()
    assertFalse(vm.showAiKeyDialog.value)
  }

  @Test
  fun `nova ai does not automatically speak on fresh install startup or background session load`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    // Ensure fresh-install state (logged out, no saved Nova sessions)
    AppPreferences(app).clearSession()
    val vm = MainViewModel(app)

    // Initialization on fresh install must NEVER trigger TTS automatically
    assertEquals(0, vm.ttsManager.speakAttemptCount)

    // Background topic reload while logged out or on Home must NEVER trigger TTS
    val brandNewTopic = SpeakingPrompt(
      id = "fresh_install_topic_check",
      title = "Daily Routine",
      category = "Conversation",
      question = "What time do you wake up?",
      followUpTip = "Answer in one full sentence.",
      recommendedKeywords = listOf("wake up", "morning"),
      emoji = "☀️"
    )
    vm.loadNovaSession(brandNewTopic)
    assertEquals(0, vm.ttsManager.speakAttemptCount)

    // Background sync reload (autoSpeak = false) even when logged in on Home must NEVER trigger TTS
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    val anotherTopic = brandNewTopic.copy(id = "fresh_install_topic_check_2", title = "Hobbies")
    vm.loadNovaSession(anotherTopic, autoSpeak = false)
    assertEquals(0, vm.ttsManager.speakAttemptCount)

    // Explicit student topic start inside Practice speaks the greeting once
    val interactiveTopic = brandNewTopic.copy(id = "fresh_install_topic_check_3", title = "Weekend Plans")
    vm.startTopicConversation(interactiveTopic)
    assertEquals(1, vm.ttsManager.speakAttemptCount)
  }

  @Test
  fun `supabase testConnection normalizes urls, filters doh ips, and never returns status code 0`() {
    val service = com.example.data.remote.SupabaseService()

    assertEquals(
      "https://bdodzycvbbwmzstbgllg.supabase.co",
      service.normalizeSupabaseUrl("  bdodzycvbbwmzstbgllg.supabase.co/rest/v1/  ")
    )
    assertEquals(
      "https://bdodzycvbbwmzstbgllg.supabase.co",
      service.normalizeSupabaseUrl("https://bdodzycvbbwmzstbgllg.supabase.co/")
    )

    val dohJson = """
      {
        "Status": 0,
        "Answer": [
          {"name": "bdodzycvbbwmzstbgllg.supabase.co", "type": 1, "data": "127.0.0.1"},
          {"name": "bdodzycvbbwmzstbgllg.supabase.co", "type": 1, "data": "0.0.0.0"},
          {"name": "bdodzycvbbwmzstbgllg.supabase.co", "type": 1, "data": "104.18.38.10"},
          {"name": "bdodzycvbbwmzstbgllg.supabase.co", "type": 1, "data": "172.64.149.246"}
        ]
      }
    """.trimIndent()
    val parsedIps = service.parseDohIps(dohJson, "bdodzycvbbwmzstbgllg.supabase.co").map { it.hostAddress }
    assertEquals(listOf("104.18.38.10", "172.64.149.246"), parsedIps)

    // Unreachable local port -> must report real exception message, NEVER "status code 0"
    val closedSocket = java.net.ServerSocket(0)
    val closedPort = closedSocket.localPort
    closedSocket.close()

    val failedState = kotlinx.coroutines.runBlocking {
      service.testConnection("http://127.0.0.1:$closedPort", "test-key")
    }
    assertTrue(failedState is com.example.data.remote.SupabaseConnectionState.Error)
    val errorMsg = (failedState as com.example.data.remote.SupabaseConnectionState.Error).message
    assertFalse("Should not surface opaque status code 0, got: $errorMsg", errorMsg.contains("status code 0"))
    assertTrue("Should explain network error, got: $errorMsg", errorMsg.contains("Unable to reach Supabase server"))

    // Local mock HTTP 200 endpoint -> Connected
    val server = java.net.ServerSocket(0)
    val port = server.localPort
    val serverThread = Thread {
      try {
        server.accept().use { clientSocket ->
          val reader = clientSocket.getInputStream().bufferedReader()
          while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
          }
          val out = clientSocket.getOutputStream()
          val body = """{"version":"v2.197.0"}"""
          val response = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
          out.write(response.toByteArray(Charsets.UTF_8))
          out.flush()
        }
      } catch (_: Exception) {}
    }
    serverThread.start()

    val connectedState = kotlinx.coroutines.runBlocking {
      service.testConnection("http://127.0.0.1:$port", "test-key")
    }
    server.close()
    serverThread.join(1000)

    assertTrue("Expected Connected state, got: $connectedState", connectedState is com.example.data.remote.SupabaseConnectionState.Connected)
    assertEquals("http://127.0.0.1:$port", service.supabaseUrl)
  }

  @Test
  fun `student profile claim daily practice streak bonus increments streak, awards 30 xp, and marks claimed today`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    AppPreferences(app).saveSupabaseConfig("http://127.0.0.1:1", "offline-test-key")
    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")

    // Ensure at least 1 daily mission is completed (speakingPracticeMinutes > 0)
    val initialProfile = vm.studentProfile.value
    if (initialProfile.speakingPracticeMinutes <= 0) {
      vm.repository.setStudentProfile(initialProfile.copy(speakingPracticeMinutes = 15))
    }
    val beforeProfile = vm.studentProfile.value
    val beforeStreak = beforeProfile.streakDays
    val beforeXp = beforeProfile.xpPoints
    val beforeCoins = beforeProfile.coins

    composeTestRule.setContent {
      com.example.ui.screens.student.StudentProfileScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("student_profile_screen")
      .performScrollToNode(hasTestTag("claim_daily_streak_bonus_button"))
    composeTestRule.onNodeWithTag("claim_daily_streak_bonus_button")
      .assertIsDisplayed()
      .assertIsEnabled()
    composeTestRule.onNodeWithText("Claim Daily Practice Streak Bonus (+30 XP)", substring = true)
      .assertIsDisplayed()

    // Tap the button -> increments streak (+1), adds +30 XP and +10 Coins, sets CelebrationDialog, disables button
    composeTestRule.onNodeWithTag("claim_daily_streak_bonus_button").performClick()
    composeTestRule.waitForIdle()

    val afterProfile = vm.studentProfile.value
    assertEquals(beforeStreak + 1, afterProfile.streakDays)
    assertEquals(beforeXp + 30, afterProfile.xpPoints)
    assertEquals(beforeCoins + 10, afterProfile.coins)
    assertEquals(30 to 10, vm.celebrationReward.value)
    assertTrue(vm.dailyStreakBonusClaimedToday.value)

    composeTestRule.onNodeWithTag("claim_daily_streak_bonus_button").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Daily Streak Bonus Claimed Today (+30 XP)", substring = true)
      .assertIsDisplayed()

    // Attempting a second claim on the same day must be blocked without duplicate XP or streak
    assertFalse(vm.incrementDailyPracticeStreak())
    assertEquals(beforeStreak + 1, vm.studentProfile.value.streakDays)
    assertEquals(beforeXp + 30, vm.studentProfile.value.xpPoints)
  }

  @Test
  fun `official certificate dialog removes switcher and only shows own student record`() {
    val ownSubmission = com.example.data.model.ExamSubmission(
      id = "sub_alex_own",
      examId = "exm_10",
      examTitle = "Class 10 English Grammar Test",
      studentId = "std_001",
      studentName = "Alex Morgan",
      studentClass = "Class 10",
      studentAvatar = "🦉",
      scoreObtained = 45,
      totalMarks = 50,
      percentage = 90,
      isPassed = true,
      grade = "O",
      completedAt = "Today, 10:15 AM",
      timeTakenSeconds = 320,
      certificateId = "SPK-EXM-2026-7841"
    )
    val otherStudent1 = ownSubmission.copy(
      id = "sub_fariha_other",
      studentId = "std_002",
      studentName = "Fariha Yesmin",
      studentClass = "VIII",
      scoreObtained = 88,
      totalMarks = 100,
      percentage = 88,
      certificateId = "SPK-EXM-2026-9001"
    )
    val otherStudent2 = ownSubmission.copy(
      id = "sub_sofia_other",
      studentId = "std_003",
      studentName = "Sofia Rahman",
      studentClass = "Class 9",
      scoreObtained = 42,
      totalMarks = 50,
      percentage = 84,
      certificateId = "SPK-EXM-2026-9002"
    )

    composeTestRule.setContent {
      com.example.ui.components.SpeaklyCertificatePreviewDialog(
        initialSubmission = ownSubmission,
        allSubmissions = listOf(otherStudent1, ownSubmission, otherStudent2),
        onDismiss = {},
        onDownloadPdf = {}
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Official Certificate").assertIsDisplayed()
    composeTestRule.onNodeWithText("Alex Morgan").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("SWITCH CERTIFICATE", substring = true, ignoreCase = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Fariha Yesmin", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Sofia Rahman", substring = true).assertDoesNotExist()
  }

  @Test
  fun `exam briefing dialog shows Not Now and Begin Exam buttons cleanly and begins exam`() {
    val sampleExam = com.example.data.model.Exam(
      id = "exm_briefing_test",
      title = "English",
      description = "Complete all multiple choice questions within the allotted time.",
      teacherName = "Prof. Vance",
      subjectCategory = "English Grammar",
      durationMinutes = 10,
      totalMarks = 25,
      passingPercentage = 60,
      questions = listOf(
        com.example.data.model.ExamQuestion(
          id = "q1",
          question = "She ___ to school every day.",
          options = listOf("go", "goes", "going", "gone"),
          correctOptionIndex = 1,
          marks = 5
        )
      )
    )

    composeTestRule.setContent {
      com.example.ui.screens.student.LiveExamModal(
        exam = sampleExam,
        onDismiss = {},
        onSubmit = { _, _, _ -> }
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Examination Instructions").assertIsDisplayed()
    composeTestRule.onNodeWithTag("exam_briefing_cancel_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Not Now").assertIsDisplayed()
    composeTestRule.onNodeWithTag("exam_briefing_begin_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Begin Exam 🚀").assertIsDisplayed()

    composeTestRule.onNodeWithTag("exam_briefing_begin_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Question 1 of 1").assertIsDisplayed()
  }

  @Test
  fun `student exams show all new exams first then completed exams with accurate pending count`() {
    val now = 1_700_000_000_000L
    val completedExam = com.example.data.model.Exam(
      id = "exm_done_1",
      title = "Already Given Grammar Exam",
      description = "Completed test",
      teacherName = "Prof. Vance",
      targetClass = "Class 10"
    )
    val newOpenExam = com.example.data.model.Exam(
      id = "exm_new_open",
      title = "Brand New Vocabulary Exam",
      description = "Open now",
      teacherName = "Prof. Vance",
      targetClass = "Class 10"
    )
    val allClassPendingExam = com.example.data.model.Exam(
      id = "exm_all_classes",
      title = "Phonetics For All Classes",
      description = "Open to all classes",
      teacherName = "Dr. Reed",
      targetClass = "All Classes"
    )
    val otherClassExam = com.example.data.model.Exam(
      id = "exm_other_class",
      title = "Class 8 Grammar Exam",
      description = "For Class 8 only",
      teacherName = "Prof. Vance",
      targetClass = "Class 8"
    )
    val expiredPendingExam = com.example.data.model.Exam(
      id = "exm_expired",
      title = "Expired Class 10 Quiz",
      description = "Already ended",
      teacherName = "Prof. Vance",
      targetClass = "Class 10",
      availableUntilMillis = now - 60_000L
    )

    val allExams = listOf(completedExam, otherClassExam, newOpenExam, allClassPendingExam, expiredPendingExam)
    val eligible = allExams.filter {
      it.isPublished && com.example.ui.screens.student.isExamForStudentClass(it, studentClass = "Class 10")
    }
    val submissionsMap = mapOf(
      completedExam.id to com.example.data.model.ExamSubmission(
        id = "sub_done_1",
        examId = completedExam.id,
        examTitle = completedExam.title,
        studentId = "stu_alex_1",
        studentName = "Alex Morgan",
        studentClass = "Class 10",
        studentAvatar = "🦉",
        scoreObtained = 45,
        totalMarks = 50,
        percentage = 90,
        isPassed = true,
        grade = "O",
        completedAt = "Today",
        timeTakenSeconds = 200,
        certificateId = "SPK-EXM-2026-0001"
      )
    )

    val allTabResult = com.example.ui.screens.student.filterAndSortStudentExams(
      eligibleExams = eligible,
      studentSubmissionsMap = submissionsMap,
      selectedStatusFilter = "All",
      selectedCategoryFilter = "All Categories",
      searchQuery = "",
      currentTimeMillis = now
    )
    val pendingTabResult = com.example.ui.screens.student.filterAndSortStudentExams(
      eligibleExams = eligible,
      studentSubmissionsMap = submissionsMap,
      selectedStatusFilter = "Pending",
      selectedCategoryFilter = "All Categories",
      searchQuery = "",
      currentTimeMillis = now
    )
    val pendingCount = eligible.count { !submissionsMap.containsKey(it.id) && !it.isExpiredAt(now) }

    // All new/pending exams come first, followed by already-given exam; other-class and expired pending excluded
    assertEquals(listOf("exm_new_open", "exm_all_classes", "exm_done_1"), allTabResult.map { it.id })
    // Pending count matches the exact Pending tab list
    assertEquals(2, pendingCount)
    assertEquals(listOf("exm_new_open", "exm_all_classes"), pendingTabResult.map { it.id })
  }

  @Test
  fun `student profile class badge is read-only and students cannot change class`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    AppPreferences(app).saveSupabaseConfig("http://127.0.0.1:1", "offline-test-key")
    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")

    composeTestRule.setContent {
      com.example.ui.screens.student.StudentProfileScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("student_profile_class_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("🏫 Class 10").assertIsDisplayed()
    composeTestRule.onNodeWithText("▾", substring = true).assertDoesNotExist()

    // Clicking the badge must NOT open a class selection dialog
    composeTestRule.onNodeWithTag("student_profile_class_badge").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Select Academic Class / Batch").assertDoesNotExist()

    // Attempting updateStudent while logged in as Student must be rejected
    val alexRecord = vm.adminStudents.value.first { it.id == "std_001" }
    assertFalse(vm.updateStudent(alexRecord.copy(batch = "Class 9")))
    assertEquals("Class 10", vm.currentUser.value.studentClass)
    assertEquals("Class 10", vm.adminStudents.value.first { it.id == "std_001" }.batch)
  }

  @Test
  fun `teacher changing active student class resets everything in student panel and persists across reload`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val prefs = AppPreferences(app)
    prefs.saveSupabaseConfig("http://127.0.0.1:1", "offline-test-key")
    val vm = MainViewModel(app)

    // Log in as student Alex Morgan and populate active panel progress across all modules
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    val beforeProfile = vm.studentProfile.value
    vm.repository.setStudentProfile(beforeProfile.copy(speakingPracticeMinutes = 20, xpPoints = 2400, coins = 350, streakDays = 9))
    assertTrue(vm.incrementDailyPracticeStreak())
    assertTrue(vm.dailyStreakBonusClaimedToday.value)

    val targetWord = vm.vocabularyWords.value.first { !it.isFavorite }
    val firstWordId = targetWord.id
    vm.toggleWordFavorite(firstWordId)
    assertTrue(vm.vocabularyWords.value.first { it.id == firstWordId }.isFavorite)

    vm.recordVocabularyChallengeResult(VocabularyActivityType.SYNONYMS, 5, 5, 60)
    assertTrue(vm.vocabularyChallengeProgress.value.completedModes.isNotEmpty())

    val firstPackId = vm.fastVocabularyPacks.value.first().id
    vm.recordFastVocabularyResult(firstPackId, 4, 5, 50)
    assertTrue(vm.fastVocabularyProgress.value.playedPackIds.isNotEmpty())

    val firstWorld = vm.adventureWorlds.value.first()
    val firstLevel = firstWorld.levels.first()
    val firstMission = firstLevel.missions.first()
    vm.completeAdventureMission(firstWorld.id, firstLevel.id, firstMission.id, 95)
    assertTrue(vm.adventureProgress.value.totalStars > 0)

    val firstTopic = vm.speakingPrompts.value.first()
    prefs.saveNovaSession(
      "std_001",
      firstTopic.id,
      listOf(
        NovaChatMessage(
          id = "msg_student_1",
          isNova = false,
          text = "Old class 10 practice response"
        )
      )
    )

    // Switch to Teacher, add a custom exam (curriculum should NOT be wiped on student class change), and move Alex to Class 9
    vm.unifiedLogin("e.vance@linguaquest.edu", "7321")
    val customExam = vm.createExam(
      title = "Class 9 Entry Assessment",
      description = "Placement check",
      targetClass = "Class 9",
      subjectCategory = "Grammar",
      durationMinutes = 15,
      questions = listOf(
        ExamQuestion(
          id = "q_c9_1",
          question = "They ___ ready.",
          options = listOf("is", "are", "was", "be"),
          correctOptionIndex = 1,
          marks = 5
        )
      )
    )

    val alexBefore = vm.adminStudents.value.first { it.id == "std_001" }
    assertTrue(vm.updateStudent(alexBefore.copy(batch = "Class 9")))

    // Teacher student directory entry updated and zeroed
    val alexAfter = vm.adminStudents.value.first { it.id == "std_001" }
    assertEquals("Class 9", alexAfter.batch)
    assertEquals(0, alexAfter.xpPoints)
    assertEquals(0, alexAfter.streakDays)
    assertEquals(0, alexAfter.speakingScore)
    assertEquals(com.example.data.model.LearningLevel.BEGINNER, alexAfter.level)

    // Active student panel states are completely reset
    val resetProfile = vm.studentProfile.value
    assertEquals(0, resetProfile.xpPoints)
    assertEquals(0, resetProfile.coins)
    assertEquals(0, resetProfile.streakDays)
    assertEquals(0, resetProfile.completedStagesCount)
    assertEquals(0, resetProfile.speakingScore)
    assertEquals(0, resetProfile.listeningScore)
    assertEquals(com.example.data.model.LearningLevel.BEGINNER, resetProfile.currentLevel)

    assertEquals(0, vm.adventureProgress.value.totalStars)
    assertEquals(0, vm.adventureProgress.value.totalXp)
    assertEquals(0, vm.adventureProgress.value.totalCoins)
    assertTrue(vm.adventureProgress.value.completedLevelIds.isEmpty())
    assertTrue(vm.adventureProgress.value.claimedChestWorldIds.isEmpty())
    assertTrue(vm.vocabularyChallengeProgress.value.completedModes.isEmpty())
    assertEquals(0, vm.vocabularyChallengeProgress.value.totalRoundsPlayed)
    assertTrue(vm.fastVocabularyProgress.value.playedPackIds.isEmpty())
    assertEquals(0, vm.fastVocabularyProgress.value.totalXpEarned)
    assertTrue(vm.vocabularyWords.value.none { it.isFavorite || it.isMastered })
    assertFalse(vm.dailyStreakBonusClaimedToday.value)
    assertTrue(vm.examSubmissions.value.none { it.studentId == "std_001" || it.studentId == "stu_alex_1" })

    // Curriculum exam remains intact
    assertTrue(vm.exams.value.any { it.id == customExam.id })

    // Recreate ViewModel (simulates app restart) and log back in as Alex -> reset must persist cleanly
    val reloadedVm = MainViewModel(app)
    reloadedVm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    assertEquals("Class 9", reloadedVm.currentUser.value.studentClass)
    assertEquals(0, reloadedVm.studentProfile.value.xpPoints)
    assertEquals(0, reloadedVm.studentProfile.value.coins)
    assertEquals(0, reloadedVm.studentProfile.value.streakDays)
    assertTrue(reloadedVm.examSubmissions.value.none { it.studentId == "std_001" || it.studentId == "stu_alex_1" })
    assertTrue(reloadedVm.exams.value.any { it.id == customExam.id })
    val novaMsgs = reloadedVm.novaChatMessages.value
    assertTrue(novaMsgs.none { it.text == "Old class 10 practice response" })
  }

  @Test
  fun `admin changing another student class queues pending reset applied on student login`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    AppPreferences(app).saveSupabaseConfig("http://127.0.0.1:1", "offline-test-key")
    val vm = MainViewModel(app)

    // Log in as Admin and change Elena's (std_002) class from Class 10 to Class 8
    vm.unifiedLogin("admin@linguaquest.edu", "1234")
    val elenaBefore = vm.adminStudents.value.first { it.id == "std_002" }
    assertTrue(vm.updateStudent(elenaBefore.copy(batch = "Class 8")))

    val elenaAfter = vm.adminStudents.value.first { it.id == "std_002" }
    assertEquals("Class 8", elenaAfter.batch)
    assertEquals(0, elenaAfter.xpPoints)
    assertEquals(0, elenaAfter.streakDays)

    // Log in as Elena -> pending reset clears adventure/games/profile state for Elena cleanly
    vm.unifiedLogin("elena.r@linguaquest.edu", "1234")
    assertEquals("Class 8", vm.currentUser.value.studentClass)
    assertEquals(0, vm.studentProfile.value.xpPoints)
    assertEquals(0, vm.studentProfile.value.coins)
    assertEquals(0, vm.studentProfile.value.streakDays)
    assertEquals(0, vm.adventureProgress.value.totalStars)
    assertTrue(vm.vocabularyChallengeProgress.value.completedModes.isEmpty())
    assertTrue(vm.fastVocabularyProgress.value.playedPackIds.isEmpty())
    assertFalse(vm.dailyStreakBonusClaimedToday.value)
  }

  @Test
  fun `student detail dialog displays reset warning banner when teacher changes class`() {
    val sampleStudent = com.example.data.model.StudentManagementInfo(
      id = "std_001",
      name = "Alex Morgan",
      email = "alex.morgan@linguaquest.edu",
      batch = "Class 10",
      level = com.example.data.model.LearningLevel.INTERMEDIATE
    )
    composeTestRule.setContent {
      com.example.ui.screens.teacher.StudentDetailDialog(
        student = sampleStudent,
        classes = listOf("Class 8", "Class 9", "Class 10"),
        onDismiss = {},
        onSave = {}
      )
    }
    composeTestRule.waitForIdle()

    // Warning hidden initially when class hasn't changed
    composeTestRule.onNodeWithTag("class_change_reset_warning").assertDoesNotExist()

    // Scroll to the class selector inside the dialog and select Class 9 -> reset warning banner appears
    composeTestRule.onNodeWithTag("student_detail_dialog_list")
      .performScrollToNode(hasTestTag("edit_student_class_field"))
    composeTestRule.onNodeWithTag("edit_student_class_field").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Class 9").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("student_detail_dialog_list")
      .performScrollToNode(hasTestTag("class_change_reset_warning"))
    composeTestRule.onNodeWithTag("class_change_reset_warning").assertIsDisplayed()
  }

  @Test
  fun `remote student class change resets active student panel after prior sync`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val prefs = AppPreferences(app)
    prefs.saveSupabaseConfig("http://127.0.0.1:1", "offline-test-key")
    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")

    // First remote sync matches Class 10
    val alexRemoteClass10 = vm.adminStudents.value.first { it.id == "std_001" }
    val firstSyncResets = vm.repository.mergeRemoteStudents(listOf(alexRemoteClass10))
    assertTrue(firstSyncResets.isEmpty())

    // Second remote sync shows teacher moved Alex to Class 8 on Supabase
    val secondSyncResets = vm.repository.mergeRemoteStudents(
      listOf(alexRemoteClass10.copy(batch = "Class 8", xpPoints = 0, streakDays = 0, speakingScore = 0))
    )
    assertEquals(1, secondSyncResets.size)
    assertEquals("Class 8", vm.currentUser.value.studentClass)
    assertEquals(0, vm.studentProfile.value.xpPoints)
    assertEquals(0, vm.adventureProgress.value.totalStars)
    assertTrue(vm.vocabularyChallengeProgress.value.completedModes.isEmpty())
    assertTrue(vm.examSubmissions.value.none { it.studentId == "std_001" || it.studentId == "stu_alex_1" })
  }

  @Test
  fun `tts manager formats expressive indian prosody chunks and voice studio switches personas`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val vm = MainViewModel(app)

    // 1. Clean speech replaces coaching emojis & stiff abbreviations naturally
    val raw = "❌ Your Sentence: \"I am go.\" ✅ Correct Sentence: \"I go.\" 📖 Explanation: Use e.g. simple present 🌟 Natural English: \"I go daily!\""
    val clean = vm.ttsManager.cleanTextForSpeech(raw)
    assertFalse(clean.contains("❌"))
    assertFalse(clean.contains("✅"))
    assertTrue(clean.contains("You said:"))
    assertTrue(clean.contains("Try saying:"))
    assertTrue(clean.contains("Here is why:"))
    assertTrue(clean.contains("Even more naturally:"))
    assertTrue(clean.contains("for example"))

    // 2. Prosody chunking breaks expressive sentences and preserves question intonation markers
    val chunks = vm.ttsManager.splitIntoProsodyChunks("Hi there! How is your day going? Let's practice English together.")
    assertEquals(3, chunks.size)
    assertTrue(chunks[0].endsWith("!"))
    assertTrue(chunks[1].endsWith("?"))
    assertTrue(chunks[2].endsWith("."))

    // 3. Persona selection persists via AppPreferences and updates active label
    assertEquals(com.example.service.NovaVoicePersona.ANANYA, vm.novaVoicePersona.value)
    vm.setNovaVoicePersona(com.example.service.NovaVoicePersona.MEERA)
    assertEquals(com.example.service.NovaVoicePersona.MEERA, vm.novaVoicePersona.value)
    assertTrue(vm.activeVoiceLabel.value.contains("Meera"))
    assertEquals(com.example.service.NovaVoicePersona.MEERA.id, AppPreferences(app).getNovaVoicePersona())

    // 4. Voice Studio opens from NovaGeminiAssistantScreen and switches persona on tap
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    composeTestRule.setContent {
      com.example.ui.screens.student.NovaGeminiAssistantScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nova_mode_roleplay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nova_voice_selector_btn").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nova_voice_studio_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("voice_persona_priya").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.service.NovaVoicePersona.PRIYA, vm.novaVoicePersona.value)

    composeTestRule.onNodeWithTag("voice_persona_clara").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.service.NovaVoicePersona.CLARA, vm.novaVoicePersona.value)
    assertTrue(vm.activeVoiceLabel.value.contains("Clara"))

    composeTestRule.onNodeWithTag("voice_speed_relaxed").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.service.VoiceSpeedPreset.RELAXED, vm.voiceSpeedPreset.value)
    assertEquals("RELAXED", AppPreferences(app).getNovaVoiceSpeedPreset())

    composeTestRule.onNodeWithTag("close_voice_studio_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nova_voice_studio_dialog").assertDoesNotExist()
  }

  @Test
  fun `phonetics page exposes indian female voice studio and speaks drills and coaching tips`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    vm.selectSpeakingSubTab(SpeakingSubTab.PRONUNCIATION_COACH)

    composeTestRule.setContent {
      com.example.ui.screens.student.SpeakingHubScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    // 0. Removed sub-tab pill bar (Topics Path / AI Coach / Daily Challenge) is no longer displayed
    composeTestRule.onNodeWithTag("speaking_tab_topics_path").assertDoesNotExist()
    composeTestRule.onNodeWithTag("speaking_tab_ai_coach").assertDoesNotExist()
    composeTestRule.onNodeWithTag("speaking_tab_daily_challenge").assertDoesNotExist()

    // 1. Phonetics hero card shows Indian Female Voice selector and opens Voice Studio
    composeTestRule.onNodeWithTag("phonetics_voice_selector_btn").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nova_voice_studio_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("voice_persona_emma").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.service.NovaVoicePersona.EMMA, vm.novaVoicePersona.value)
    composeTestRule.onNodeWithTag("voice_persona_meera").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.service.NovaVoicePersona.MEERA, vm.novaVoicePersona.value)
    composeTestRule.onNodeWithTag("close_voice_studio_btn").performClick()
    composeTestRule.waitForIdle()

    // 2. Slow (0.7x), Normal, and Coaching Tip audio buttons all trigger TtsManager
    val beforeCount = vm.ttsManager.speakAttemptCount
    composeTestRule.onNodeWithTag("active_drill_slow_btn").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("active_drill_normal_btn").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("active_drill_tip_speak_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(beforeCount + 3, vm.ttsManager.speakAttemptCount)
  }

  @Test
  fun `adventure treasure chest stays locked until all island tasks are completed`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")

    composeTestRule.setContent {
      com.example.ui.screens.student.EnglishAdventureScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    // 1. Tapping Vocabulary Island chest while tasks are incomplete shows locked dialog without Claim button
    composeTestRule.onNodeWithTag("adventure_island_list").performScrollToKey("realm_chest_world_vocab")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("adventure_chest_card_world_vocab").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("adventure_chest_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("adventure_chest_locked_ok_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("adventure_claim_loot_btn").assertDoesNotExist()

    composeTestRule.onNodeWithTag("adventure_chest_locked_ok_btn").performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.adventureProgress.value.claimedChestWorldIds.isEmpty())

    // 2. Complete all levels in world_vocab
    val vocabWorld = vm.adventureWorlds.value.first { it.id == "world_vocab" }
    vocabWorld.levels.forEach { lvl ->
      lvl.missions.forEach { mission ->
        vm.repository.completeAdventureMission(vocabWorld.id, lvl.id, mission.id, 95)
      }
    }
    composeTestRule.waitForIdle()

    // 3. Re-opening chest now shows Claim Loot button and claiming awards XP + Coins
    composeTestRule.onNodeWithTag("adventure_island_list").performScrollToKey("realm_chest_world_vocab")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("adventure_chest_card_world_vocab").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("adventure_claim_loot_btn").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.adventureProgress.value.claimedChestWorldIds.contains("world_vocab"))
  }

  @Test
  fun `teacher creates long written exam and student types answer inside answer box`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("speakly_local_db", Context.MODE_PRIVATE).edit().clear().commit()
    val vm = MainViewModel(app)
    vm.unifiedLogin("eleanor.vance@linguaquest.edu", "1234")

    var testExamForStudent by mutableStateOf<com.example.data.model.Exam?>(null)
    var submittedWritten: Map<String, String> = emptyMap()
    composeTestRule.setContent {
      val currentExam = testExamForStudent
      if (currentExam == null) {
        com.example.ui.screens.teacher.TeacherExamsManagementScreen(viewModel = vm)
      } else {
        com.example.ui.screens.student.LiveExamModal(
          exam = currentExam,
          onDismiss = {},
          onSubmit = { _, writtenAnswers, _ ->
            submittedWritten = writtenAnswers
          }
        )
      }
    }
    composeTestRule.waitForIdle()

    // 1. Teacher opens Create Exam dialog and adds a Long Answer (written) question
    composeTestRule.onNodeWithTag("teacher_create_exam_btn").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("exam_dialog_title_input").performScrollTo().performTextInput("Written Essay Exam")
    composeTestRule.onNodeWithTag("question_type_long_chip").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("exam_question_prompt_input")
      .performScrollTo()
      .performTextInput("Describe your favorite festival in 4-5 English sentences.")
    composeTestRule.onNodeWithTag("exam_long_expected_answer_input")
      .performScrollTo()
      .performTextInput("Name the festival, how you celebrate it, and why you enjoy it.")
    composeTestRule.onNodeWithTag("add_exam_question_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("exam_dialog_save_btn").performClick()
    composeTestRule.waitForIdle()

    val createdExam = vm.exams.value.firstOrNull { it.title == "Written Essay Exam" }
    assertNotNull(createdExam)
    assertEquals(1, createdExam!!.longQuestionCount)
    assertEquals(
      com.example.data.model.ExamQuestionType.LONG_ANSWER,
      createdExam.questions.first().questionType
    )

    // Verify AppPreferences persisted LONG_ANSWER exam question cleanly
    val prefs = AppPreferences(app)
    val persistedExam = prefs.getExams()?.firstOrNull { it.id == createdExam.id }
    assertNotNull(persistedExam)
    assertEquals(
      com.example.data.model.ExamQuestionType.LONG_ANSWER,
      persistedExam!!.questions.first().questionType
    )

    // 2. Verify LiveExamModal renders the Answer Box for the student to write inside
    testExamForStudent = createdExam
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("exam_briefing_begin_button").performClick()
    composeTestRule.waitForIdle()

    val longQId = createdExam.questions.first().id
    val studentEssay = "My favorite festival is Bihu. We celebrate with traditional songs, pitha sweets, and family gatherings."
    composeTestRule.onNodeWithTag("exam_long_answer_input_$longQId")
      .performScrollTo()
      .assertIsDisplayed()
      .performTextInput(studentEssay)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Submit Exam").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("exam_confirm_submit_btn").performClick()
    composeTestRule.waitForIdle()

    assertEquals(studentEssay, submittedWritten[longQId])
  }

  @Test
  fun `tts manager splits long replies into compact first bite and queues speech before init`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val ttsManager = com.example.service.TtsManager(app)

    // 1. Long multi-sentence coaching text splits into a short first chunk (<= 85 chars) for rapid onset
    val longFeedback =
      "Great effort Alex! Try saying: I usually go to school by bus at eight o'clock every morning. What subject do you enjoy studying most at school?"
    val cloudChunks = ttsManager.splitIntoCloudChunks(longFeedback)
    assertTrue(cloudChunks.size >= 2)
    assertTrue(cloudChunks.first().length <= 85)

    // Long single first sentence also splits cleanly at comma boundary so first chunk is short
    val longOpeningSentence =
      "You spoke very clearly during this practice round, and your pronunciation of tricky words was awesome! Would you like to continue?"
    val splitOpening = ttsManager.splitIntoCloudChunks(longOpeningSentence)
    assertTrue(splitOpening.size >= 2)
    assertTrue(splitOpening.first().length <= 85)

    // 2. Calling speak() before TextToSpeech.OnInit completes queues utterance instead of dropping it, and stop() clears it
    ttsManager.speak("Welcome to Speakly!", slowSpeed = false)
    assertTrue(ttsManager.hasPendingSpeechForTesting())
    ttsManager.stop()
    assertFalse(ttsManager.hasPendingSpeechForTesting())
    ttsManager.shutdown()
  }

  @Test
  fun `conversation topics roadmap omits removed mode switcher pill bar`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    vm.selectStudentTab(StudentTab.PRACTICE)
    vm.selectSpeakingSubTab(SpeakingSubTab.TOPICS_ROADMAP)

    composeTestRule.setContent {
      com.example.ui.screens.student.ConversationTopicsRoadmapScreen(
        viewModel = vm,
        onTopicSelected = {},
        onOpenCoachDirectly = {}
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Week 1").assertIsDisplayed()
    composeTestRule.onNodeWithText("Topics Path").assertDoesNotExist()
    composeTestRule.onNodeWithText("English Adventure").assertDoesNotExist()
    composeTestRule.onNodeWithText("Phonetics").assertDoesNotExist()
    composeTestRule.onNodeWithText("Daily Challenge").assertDoesNotExist()
  }

  @Test
  fun `fast vocabulary challenge displays my progress card above hero banner and pack grid`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    vm.launchGame(com.example.ui.ActiveGameType.FAST_VOCABULARY)

    composeTestRule.setContent {
      com.example.ui.screens.student.GamesHubScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    val progressBounds = composeTestRule.onNodeWithTag("fv_my_progress_card")
      .assertIsDisplayed()
      .fetchSemanticsNode()
      .boundsInRoot
    val heroBounds = composeTestRule.onNodeWithTag("fv_hero_banner")
      .assertIsDisplayed()
      .fetchSemanticsNode()
      .boundsInRoot
    val gridBounds = composeTestRule.onNodeWithTag("fv_challenge_packs_grid")
      .fetchSemanticsNode()
      .boundsInRoot

    assertTrue(progressBounds.bottom <= heroBounds.top + 1f)
    assertTrue(progressBounds.bottom <= gridBounds.top + 1f)
  }

  @Test
  fun `missing letters redesigned cosmic screen keeps elephant slots on single row and renders header and actions`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    vm.launchGame(com.example.ui.ActiveGameType.MISSING_LETTERS)

    composeTestRule.setContent {
      com.example.ui.screens.student.GamesHubScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("missing_letters_header_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("abc").assertIsDisplayed()
    composeTestRule.onNodeWithText("Missing Letters").assertIsDisplayed()
    composeTestRule.onNodeWithTag("missing_letters_category_row").assertIsDisplayed()
    composeTestRule.onNodeWithTag("missing_letters_challenge_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Complete Spelling:").assertIsDisplayed()
    composeTestRule.onNodeWithText("Clue & Meaning:").assertIsDisplayed()
    composeTestRule.onNodeWithTag("missing_letters_clear_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("missing_letters_verify_btn").assertIsDisplayed()

    // First default challenge (ELEPHANT, 8 chars) should fit on a single horizontal row
    val firstSlotBounds = composeTestRule.onNodeWithTag("missing_letter_slot_0")
      .fetchSemanticsNode()
      .boundsInRoot
    val lastSlotBounds = composeTestRule.onNodeWithTag("missing_letter_slot_7")
      .fetchSemanticsNode()
      .boundsInRoot
    assertTrue(kotlin.math.abs(firstSlotBounds.top - lastSlotBounds.top) < 2f)
  }

  @Test
  fun `listen and choose redesigned cosmic screen renders waveform player, options, clear and verify answer`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    vm.launchGame(com.example.ui.ActiveGameType.LISTEN_CHOOSE)

    composeTestRule.setContent {
      com.example.ui.screens.student.GamesHubScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("listen_choose_header_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Listen & Choose").assertIsDisplayed()
    composeTestRule.onNodeWithTag("listen_choose_main_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Listening Comprehension Drill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("listen_choose_play_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("listen_choose_speed_btn").assertIsDisplayed()
    composeTestRule.onNodeWithText("0.75x").assertIsDisplayed()
    composeTestRule.onNodeWithTag("listen_choose_clear_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("listen_choose_verify_btn").assertIsDisplayed()

    val firstChallenge = vm.listenChooseChallenges.value.first()
    val correctOptTag = "listen_choose_option_${firstChallenge.correctIndex}"
    composeTestRule.onNodeWithTag(correctOptTag).performScrollTo().performClick()
    composeTestRule.onNodeWithTag("listen_choose_verify_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("listen_choose_next_btn").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `pronunciation battle displays evaluation result and awards XP and coins even when AI key is configured`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val prefs = AppPreferences(app)
    prefs.saveGeminiApiKey("test_dummy_key_for_online_badge")

    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    val initialXp = vm.studentProfile.value.xpPoints
    val initialCoins = vm.studentProfile.value.coins

    vm.selectStudentTab(com.example.ui.StudentTab.GAMES)
    vm.launchGame(com.example.ui.ActiveGameType.PRONUNCIATION_BATTLE)

    composeTestRule.setContent {
      com.example.ui.screens.student.GamesHubScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    val targetSentence = vm.activePronunciationBattleTarget.value
    assertNotNull(targetSentence)
    org.junit.Assert.assertNotEquals("Specifically", targetSentence)

    // Simulate student speaking the active battle sentence
    vm.evaluateInputSpeech(targetSentence!!.lowercase(), isVoiceInput = true)
    composeTestRule.mainClock.advanceTimeBy(250)
    composeTestRule.waitForIdle()

    // Evaluation card and reward banner must be shown with +60 XP & +20 Coins awarded
    composeTestRule.onNodeWithTag("pb_evaluation_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Battle Won!", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("+60 XP • +20 Coins Earned!", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("pb_reward_counter").performScrollTo().assertIsDisplayed()
    assertEquals(initialXp + 60, vm.studentProfile.value.xpPoints)
    assertEquals(initialCoins + 20, vm.studentProfile.value.coins)
    assertEquals(60 to 20, vm.celebrationReward.value)
  }

  @Test
  fun `speaking practice pronunciation drill displays score card and rewards immediately`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val prefs = AppPreferences(app)
    prefs.saveGeminiApiKey("test_dummy_key_for_online_badge")

    val vm = MainViewModel(app)
    vm.unifiedLogin("alex.morgan@linguaquest.edu", "1234")
    val initialXp = vm.studentProfile.value.xpPoints
    val initialCoins = vm.studentProfile.value.coins

    vm.selectSpeakingSubTab(SpeakingSubTab.PRONUNCIATION_COACH)

    composeTestRule.setContent {
      com.example.ui.screens.student.SpeakingHubScreen(viewModel = vm)
    }
    composeTestRule.waitForIdle()

    vm.evaluateInputSpeech("specifically", isVoiceInput = true)
    composeTestRule.mainClock.advanceTimeBy(250)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("active_drill_evaluation_card").performScrollTo().assertIsDisplayed()
    assertTrue((vm.lastEvaluation.value?.overallScore ?: 0) >= 85)
    assertTrue(vm.studentProfile.value.xpPoints > initialXp)
    assertEquals(initialCoins + 10, vm.studentProfile.value.coins)
  }

  @Test
  fun `live exam and exam review enforce FLAG_SECURE screenshot blocking and clear it on exit`() {
    val sampleExam = com.example.data.model.Exam(
      id = "exm_secure_test",
      title = "English Grammar Test",
      description = "Grammar assessment",
      teacherName = "Prof. Vance",
      targetClass = "Class 10",
      durationMinutes = 20,
      totalMarks = 10,
      passingPercentage = 60,
      questions = listOf(
        com.example.data.model.ExamQuestion(
          id = "q_secure_1",
          question = "Choose the correct sentence in Present Perfect Continuous Tense:",
          options = listOf(
            "She is reading a novel since morning.",
            "She has been reading a novel for three hours.",
            "She had been reading the novel yesterday.",
            "She will be reading a novel."
          ),
          correctOptionIndex = 1,
          marks = 10
        )
      )
    )

    val showExam = androidx.compose.runtime.mutableStateOf(true)
    val showReview = androidx.compose.runtime.mutableStateOf(false)
    var hostWindow: android.view.Window? = null
    val dummySub = com.example.data.model.ExamSubmission(
      id = "sub_sec_1",
      examId = sampleExam.id,
      examTitle = sampleExam.title,
      studentId = "stu_1",
      studentName = "Alex Morgan",
      studentClass = "Class 10",
      scoreObtained = 10,
      totalMarks = 10,
      percentage = 100,
      grade = "A+",
      isPassed = true,
      selectedAnswers = mapOf("q_secure_1" to 1),
      timeTakenSeconds = 45,
      certificateId = "CERT-SEC-1"
    )

    composeTestRule.setContent {
      val ctx = androidx.compose.ui.platform.LocalContext.current
      if (hostWindow == null) {
        hostWindow = (ctx as? android.app.Activity)?.window
      }
      if (showExam.value) {
        com.example.ui.screens.student.LiveExamModal(
          exam = sampleExam,
          onDismiss = { showExam.value = false },
          onSubmit = { _, _, _ -> showExam.value = false }
        )
      }
      if (showReview.value) {
        com.example.ui.screens.student.ExamReviewDialog(
          exam = sampleExam,
          submission = dummySub,
          onDismiss = { showReview.value = false },
          onViewCertificate = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    val window = hostWindow!!
    // 1. Pre-exam briefing already enforces FLAG_SECURE
    assertTrue((window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0)

    // 2. Begin exam and verify active exam screen shows No Capture badge and maintains FLAG_SECURE
    composeTestRule.onNodeWithTag("exam_briefing_begin_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("exam_screenshot_protected_badge").assertIsDisplayed()
    assertTrue((window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0)

    // 3. Dismiss exam -> FLAG_SECURE must be cleared
    showExam.value = false
    composeTestRule.waitForIdle()
    assertEquals(0, window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE)

    // 4. Open exam review -> FLAG_SECURE enforced again, then cleared on dismiss
    showReview.value = true
    composeTestRule.waitForIdle()
    assertTrue((window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0)

    showReview.value = false
    composeTestRule.waitForIdle()
    assertEquals(0, window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE)
  }

  @Test
  fun `nova rich math renderer displays assamese bullets and stacked fractions without stray dollar signs`() {
    val sampleReply = """
      **প্ৰশ্নটোৰ সমাধান:**

      **দিয়া আছে:**
      • চতুৰ্থ পদ, ${'$'}${'$'}a_4 = 15${'$'}${'$'}
      • প্ৰথম ${'$'}n${'$'} টা পদৰ সমষ্টি, ${'$'}S_n = \frac{n}{2}[2a + (n-1)d]${'$'}

      ${'$'}${'$'}d = \frac{15}{2} - \frac{5}{2} = 5${'$'}${'$'}

      **উত্তৰ:** ${'$'}d = 15/2${'$'} আৰু ${'$'}a = \frac{3}{2}${'$'}।
    """.trimIndent()

    composeTestRule.setContent {
      com.example.ui.components.NovaRichMessageContent(rawText = sampleReply)
    }
    composeTestRule.waitForIdle()

    // Ensure raw dollar signs are stripped inside bullets and stacked math nodes render properly
    composeTestRule.onNodeWithText("$", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("a₄ = 15", substring = true).assertIsDisplayed()
    val fifteenNodes = composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("15", substring = true)).fetchSemanticsNodes()
    assertTrue("Expected stacked/inline 15 nodes to render, found ${fifteenNodes.size}", fifteenNodes.size >= 3)
    val denomNodes = composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("2")).fetchSemanticsNodes()
    assertTrue("Expected stacked denominator '2' nodes to render, found ${denomNodes.size}", denomNodes.size >= 2)
    composeTestRule.onNodeWithText("উত্তৰ:", substring = true).assertIsDisplayed()
  }

  @Test
  fun `bulkImportParsedGames queues failed syncs locally and flushes batch to supabase on recovery`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val prefs = AppPreferences(app)

    // Configure unreachable port initially so DB upload fails and queues items cleanly
    val closedSocket = java.net.ServerSocket(0)
    val deadPort = closedSocket.localPort
    closedSocket.close()
    prefs.saveSupabaseConfig("http://127.0.0.1:$deadPort", "test-key")

    val vm = MainViewModel(app)
    val targetWorldId = vm.adventureWorlds.value.first().id
    val targetGrammarPackId = vm.grammarChallengePacks.value.first().id
    val targetFastPackId = vm.fastVocabularyPacks.value.first().id

    val importedCount = vm.bulkImportParsedGames(
      rows = listOf(
        com.example.util.ParsedGameImportRow.WordMatchRow(
          word = "Resilient",
          definition = "Able to recover quickly from difficulties",
          activityType = VocabularyActivityType.MEANING_MATCHING
        ),
        com.example.util.ParsedGameImportRow.GrammarChallengeRow(
          question = "She ___ studying for two hours.",
          options = listOf("has been", "is", "was", "were"),
          correctIndex = 0,
          explanation = "Present perfect continuous",
          category = "Tenses"
        ),
        com.example.util.ParsedGameImportRow.EnglishAdventureRow(
          title = "Harbor Arrival",
          description = "Practice greeting travelers clearly",
          targetSentence = "Welcome to the harbor, how can I help you today?",
          emoji = "⚓",
          xp = 80
        )
      ),
      authorName = "Prof. Vance",
      grammarPackId = targetGrammarPackId,
      fastVocabPackId = targetFastPackId,
      adventureWorldId = targetWorldId
    )
    assertEquals(3, importedCount)

    // Queued items must already be persisted in SharedPreferences (World + Level + 3 Missions + WordMatch + Grammar = 7 records)
    val queuedBeforeRecovery = prefs.getPendingGameChallengeSyncs()
    assertEquals(7, queuedBeforeRecovery.size)
    assertTrue(queuedBeforeRecovery.any { it.type == "WORD_MATCH" && it.titleOrWord == "Resilient" })
    assertTrue(queuedBeforeRecovery.any { it.type == "GRAMMAR_CHALLENGE" })
    assertTrue(queuedBeforeRecovery.any { it.type == "ADVENTURE_LEVEL" && it.titleOrWord == "Harbor Arrival" })
    assertTrue(queuedBeforeRecovery.any { it.type == "ADVENTURE_MISSION" && it.extraData.contains("Welcome to the harbor") })

    // Now start a live mock Supabase server that accepts batch uploads
    val uploadedPayloads = java.util.Collections.synchronizedList(mutableListOf<String>())
    val liveServer = java.net.ServerSocket(0)
    val livePort = liveServer.localPort
    val keepRunning = java.util.concurrent.atomic.AtomicBoolean(true)
    val serverThread = Thread {
      while (keepRunning.get()) {
        try {
          liveServer.accept().use { client ->
            val rawIn = client.getInputStream()
            val headerBuf = java.io.ByteArrayOutputStream()
            while (true) {
              val b = rawIn.read()
              if (b == -1) break
              headerBuf.write(b)
              if (headerBuf.toString("UTF-8").endsWith("\r\n\r\n")) break
            }
            val lines = headerBuf.toString("UTF-8").split("\r\n")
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
            val requestLine = lines.firstOrNull().orEmpty()
            if (requestLine.startsWith("POST ") && bodyStr.isNotEmpty()) {
              uploadedPayloads.add(bodyStr)
            }
            val respStatus = if (requestLine.startsWith("POST ")) "201 Created" else "200 OK"
            val respBody = if (requestLine.startsWith("GET ")) "[]" else ""
            val respBytes = respBody.toByteArray(Charsets.UTF_8)
            val header = "HTTP/1.1 $respStatus\r\nContent-Type: application/json\r\nContent-Length: ${respBytes.size}\r\nConnection: close\r\n\r\n"
            client.getOutputStream().write(header.toByteArray(Charsets.UTF_8))
            client.getOutputStream().write(respBytes)
            client.getOutputStream().flush()
          }
        } catch (_: Exception) {
          if (!keepRunning.get()) break
        }
      }
    }
    serverThread.start()

    vm.supabaseService.supabaseUrl = "http://127.0.0.1:$livePort"
    vm.supabaseService.supabaseAnonKey = "test-anon-key"
    val flushResult = kotlinx.coroutines.runBlocking {
      vm.flushPendingGameChallengeSyncs()
    }

    keepRunning.set(false)
    liveServer.close()
    serverThread.join(1000)

    assertTrue("Expected flush to succeed, error=${flushResult.errorSummary}", flushResult.allSucceeded)
    assertEquals(7, flushResult.savedCount)
    assertTrue("Pending sync queue should be empty after flush", prefs.getPendingGameChallengeSyncs().isEmpty())
    assertTrue(uploadedPayloads.any { it.contains("Harbor Arrival") && it.contains("Resilient") })

    // Reconstruct state in a fresh student repository from the queued payloads to verify full cross-device parity
    val studentRepo = com.example.data.repository.LinguaQuestRepository(null)
    studentRepo.mergeRemoteGameChallenges(queuedBeforeRecovery)
    assertTrue(studentRepo.wordMatchChallenges.value.any { it.word == "Resilient" })
    assertTrue(studentRepo.grammarChallenges.value.any { it.question == "She ___ studying for two hours." })
    val syncedWorld = studentRepo.adventureWorlds.value.first { it.id == targetWorldId }
    val syncedLevel = syncedWorld.levels.firstOrNull { it.title == "Harbor Arrival" }
    assertNotNull(syncedLevel)
    assertEquals(3, syncedLevel?.missions?.size)
  }

  @Test
  fun `submitted exam persists across restart and survives stale student tombstone and remote sync`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("linguaquest_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val prefs = AppPreferences(app)

    val now = System.currentTimeMillis()
    val liveExam = com.example.data.model.Exam(
      id = "exm_english_app_99",
      title = "English App",
      description = "Complete all multiple choice questions within the allotted time.",
      teacherName = "Dean Arthur Pendelton",
      targetClass = "All Classes",
      subjectCategory = "English Grammar",
      durationMinutes = 15,
      totalMarks = 25,
      passingPercentage = 60,
      questions = listOf(
        com.example.data.model.ExamQuestion(
          id = "q1",
          question = "Choose the correct verb form: She ___ to school.",
          options = listOf("go", "goes", "going", "gone"),
          correctOptionIndex = 1,
          marks = 25
        )
      ),
      isPublished = true,
      availableFromMillis = now - 60_000L,
      availableUntilMillis = now + 15 * 60_000L
    )

    // 1. Seed live exam and submit as std_001 (Alex Morgan)
    val repo = com.example.data.repository.LinguaQuestRepository(prefs)
    prefs.saveExams(listOf(liveExam) + repo.exams.value.filterNot { it.id == liveExam.id })
    repo.mergeRemoteExams(listOf(liveExam))

    val submission = repo.submitExam(
      examId = liveExam.id,
      studentId = "std_001",
      studentName = "Alex Morgan",
      studentClass = "Class 10",
      studentAvatar = "🎓",
      selectedAnswers = mapOf("q1" to 1),
      timeTakenSeconds = 95,
      fallbackExam = liveExam
    )
    assertEquals(liveExam.id, submission.examId)
    assertEquals(25, submission.scoreObtained)
    assertTrue(submission.isPassed)
    prefs.enqueuePendingExamSubmissionSyncId(submission.id)

    // 2. Simulate full app restart with a fresh repository reading only SharedPreferences
    val restartedRepo = com.example.data.repository.LinguaQuestRepository(prefs)
    val protectedSubIds = prefs.getPendingExamSubmissionSyncIds()
    val protectedStdIds = setOf("std_001", "stu_alex_1")

    // 3. Apply a stale remote tombstone for STUDENT:std_001 and merge remote exam + submission snapshots
    restartedRepo.applyDeletedTombstones(
      remoteKeys = setOf(com.example.util.DeletedEntityKeys.student("std_001")),
      protectedSubmissionIds = protectedSubIds,
      protectedStudentIds = protectedStdIds
    )
    restartedRepo.mergeRemoteExams(listOf(liveExam.copy(title = "English App ")))
    restartedRepo.mergeRemoteExamSubmissions(
      remoteSubmissions = listOf(
        submission.copy(id = "sub_remote_older", examId = " ${liveExam.id} ", scoreObtained = 10)
      ),
      protectedSubmissionIds = protectedSubIds,
      protectedStudentIds = protectedStdIds
    )

    // 4. Verify the submission survived, matches the student, and removes the exam from pending list
    val surviving = restartedRepo.examSubmissions.value.firstOrNull { it.examId.trim() == liveExam.id }
    assertNotNull("Expected submitted exam to survive restart and stale student tombstone", surviving)
    assertEquals(submission.id, surviving?.id)
    assertTrue(
      com.example.ui.screens.student.isSubmissionForStudent(
        submission = surviving!!,
        studentId = "std_001",
        studentName = "Alex Morgan"
      )
    )
    val pendingExams = com.example.ui.screens.student.getPendingStudentExams(
      exams = restartedRepo.exams.value,
      examSubmissions = restartedRepo.examSubmissions.value,
      studentId = "std_001",
      studentName = "Alex Morgan",
      studentClass = "Class 10",
      currentTimeMillis = now
    )
    assertTrue(
      "Submitted exam should not appear as pending/live after restart",
      pendingExams.none { it.id == liveExam.id }
    )

    // 5. Verify submitting with fallbackExam when examId is not yet in _exams.value preserves fallbackExam.id
    val missingExam = liveExam.copy(id = "exm_missing_local_42", title = "Fallback Exam Test")
    val fallbackSub = restartedRepo.submitExam(
      examId = missingExam.id,
      studentId = "std_001",
      studentName = "Alex Morgan",
      studentClass = "Class 10",
      studentAvatar = "🎓",
      selectedAnswers = mapOf("q1" to 1),
      timeTakenSeconds = 40,
      fallbackExam = missingExam
    )
    assertEquals("exm_missing_local_42", fallbackSub.examId)
    assertEquals("Fallback Exam Test", fallbackSub.examTitle)
    assertEquals(25, fallbackSub.scoreObtained)
    assertTrue(fallbackSub.isPassed)
  }

  @Test
  fun `submitted exam survives non-reset remote class mismatch legacy store wipe and graded downgrade`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("speakly_local_db", Context.MODE_PRIVATE).edit().clear().commit()
    app.getSharedPreferences("speakly_exam_submissions_db", Context.MODE_PRIVATE).edit().clear().commit()
    val prefs = AppPreferences(app)

    val now = System.currentTimeMillis()
    val liveExam = com.example.data.model.Exam(
      id = "exm_English_App_101",
      title = "English App",
      description = "Complete all multiple choice questions within the allotted time.",
      teacherName = "Dean Arthur Pendelton",
      targetClass = "All Classes",
      subjectCategory = "English Grammar",
      durationMinutes = 15,
      totalMarks = 25,
      passingPercentage = 60,
      questions = listOf(
        com.example.data.model.ExamQuestion(
          id = "q1",
          question = "She ___ to school every day.",
          options = listOf("go", "goes", "going", "gone"),
          correctOptionIndex = 1,
          marks = 25
        )
      ),
      isPublished = true,
      availableFromMillis = now - 60_000L,
      availableUntilMillis = now + 15 * 60_000L
    )

    val repo = com.example.data.repository.LinguaQuestRepository(prefs)
    repo.mergeRemoteExams(listOf(liveExam))

    val submission = repo.submitExam(
      examId = liveExam.id,
      studentId = "std_001",
      studentName = "Alex Morgan",
      studentClass = "Class 10",
      studentAvatar = "🎓",
      selectedAnswers = mapOf("q1" to 1),
      timeTakenSeconds = 80,
      fallbackExam = liveExam
    )
    // Persist a locally GRADED version of the submission
    val gradedSubmission = submission.copy(gradingStatus = "GRADED", teacherFeedback = "Great job!")
    prefs.saveExamSubmissions(listOf(gradedSubmission) + repo.examSubmissions.value.filterNot { it.id == submission.id })

    // Corrupt/wipe ONLY the legacy speakly_local_db submission key to verify isolated store recovery
    app.getSharedPreferences("speakly_local_db", Context.MODE_PRIVATE)
      .edit()
      .putString("key_exam_submissions", "{broken_json")
      .commit()

    // Simulate full app restart
    val restartedRepo = com.example.data.repository.LinguaQuestRepository(prefs)
    val alex = restartedRepo.adminStudents.value.first { it.id == "std_001" }

    // 1. Merge non-reset remote student records with differing/whitespace class labels and "All Classes"
    val resetsFromClassMismatch = restartedRepo.mergeRemoteStudents(
      listOf(
        alex.copy(batch = "  Class 9 ", xpPoints = 1450, streakDays = 5, speakingScore = 82),
        alex.copy(batch = "All Classes", xpPoints = 1450, streakDays = 5, speakingScore = 82)
      )
    )
    assertTrue("Non-reset remote class mismatch must not trigger destructive reset", resetsFromClassMismatch.isEmpty())

    // 2. Merge remote exam with altered casing/whitespace in ID
    restartedRepo.mergeRemoteExams(listOf(liveExam.copy(id = "  exm_english_app_101  ")))

    // 3. Attempt to downgrade locally GRADED submission with a stale PENDING_REVIEW remote copy
    restartedRepo.mergeRemoteExamSubmissions(
      remoteSubmissions = listOf(gradedSubmission.copy(gradingStatus = "PENDING_REVIEW", teacherFeedback = ""))
    )

    // 4. Verify recovered submission survived, stayed GRADED, and keeps exam out of pending/live list
    val recovered = restartedRepo.examSubmissions.value.firstOrNull { it.id == submission.id }
    assertNotNull("Expected submission to recover from speakly_exam_submissions_db", recovered)
    assertEquals("GRADED", recovered?.gradingStatus)
    assertEquals("Great job!", recovered?.teacherFeedback)

    val pendingExams = com.example.ui.screens.student.getPendingStudentExams(
      exams = restartedRepo.exams.value,
      examSubmissions = restartedRepo.examSubmissions.value,
      studentId = "std_001",
      studentName = "Alex Morgan",
      studentClass = "Class 10",
      currentTimeMillis = now
    )
    assertTrue(
      "Submitted exam must remain excluded from pending/live exams after restart and case mismatch",
      pendingExams.none { it.id.trim().equals(liveExam.id, ignoreCase = true) }
    )
  }
}
