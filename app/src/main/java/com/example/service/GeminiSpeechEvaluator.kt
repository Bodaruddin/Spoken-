package com.example.service

import com.example.data.model.SpeakingEvaluation
import com.example.util.SecurityUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object GeminiSpeechEvaluator {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val streamingHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    // Dedicated snappy client for real-time Nova speaking dialogue so turns never stall
    private val speechHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5500, TimeUnit.MILLISECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var lastWorkingNovaModel: String? = null

    @Volatile
    private var lastWorkingSpeechModel: String? = null

    private val overloadedModelsUntilMs = ConcurrentHashMap<String, Long>()
    private val modelsWithoutThinkingConfig = ConcurrentHashMap.newKeySet<String>()
    private val discoveredModelsCache = ConcurrentHashMap<String, Pair<Long, List<String>>>()

    private val NOVA_FALLBACK_MODELS = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-3.5-flash-lite",
        "gemini-3.5-flash",
        "gemini-3.8-flash",
        "gemini-flash-latest",
        "gemini-2.0-flash",
        "gemini-2.0-flash-lite",
        "gemini-2.5-pro"
    )

    private val SPEECH_FALLBACK_MODELS = listOf(
        "gemini-2.5-flash-lite",
        "gemini-2.5-flash",
        "gemini-2.0-flash-lite",
        "gemini-2.0-flash",
        "gemini-flash-latest",
        "gemini-3.5-flash-lite",
        "gemini-3.5-flash",
        "gemini-3.8-flash"
    )

    fun clearModelCache() {
        lastWorkingNovaModel = null
        lastWorkingSpeechModel = null
        overloadedModelsUntilMs.clear()
        discoveredModelsCache.clear()
    }

    fun clearModelCooldown(model: String) {
        val clean = model.trim()
        if (clean.isNotEmpty()) {
            overloadedModelsUntilMs.remove(clean)
        }
    }

    private fun keyFingerprint(apiKey: String): String {
        return try {
            val bytes = MessageDigest.getInstance("SHA-256").digest(apiKey.toByteArray())
            bytes.take(8).joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            apiKey.takeLast(6)
        }
    }

    private fun isModelCoolingDown(model: String): Boolean {
        val until = overloadedModelsUntilMs[model] ?: return false
        if (System.currentTimeMillis() >= until) {
            overloadedModelsUntilMs.remove(model)
            return false
        }
        return true
    }

    private fun markModelTemporarilyOverloaded(model: String, durationMs: Long = 90_000L) {
        overloadedModelsUntilMs[model] = System.currentTimeMillis() + durationMs
    }

    private fun isTransientOverloadError(httpCode: Int, errorMsg: String): Boolean {
        return httpCode == 429 ||
            httpCode == 500 ||
            httpCode == 502 ||
            httpCode == 503 ||
            httpCode == 504 ||
            errorMsg.contains("high demand", ignoreCase = true) ||
            errorMsg.contains("overloaded", ignoreCase = true) ||
            errorMsg.contains("temporarily unavailable", ignoreCase = true) ||
            errorMsg.contains("try again later", ignoreCase = true) ||
            errorMsg.contains("resource_exhausted", ignoreCase = true) ||
            errorMsg.contains("rate limit", ignoreCase = true) ||
            errorMsg.contains("too many requests", ignoreCase = true) ||
            errorMsg.contains("unavailable", ignoreCase = true)
    }

    private fun isModelUnavailableError(httpCode: Int, errorMsg: String): Boolean {
        return httpCode == 404 ||
            errorMsg.contains("no longer available", ignoreCase = true) ||
            errorMsg.contains("deprecated", ignoreCase = true) ||
            errorMsg.contains("not found", ignoreCase = true) ||
            errorMsg.contains("not supported for generatecontent", ignoreCase = true)
    }

    private fun isAuthError(httpCode: Int, errorMsg: String): Boolean {
        if (isModelUnavailableError(httpCode, errorMsg)) return false
        if (httpCode == 401 || httpCode == 403) return true
        return httpCode == 400 && (
            errorMsg.contains("API_KEY_INVALID", ignoreCase = true) ||
                errorMsg.contains("API key not valid", ignoreCase = true) ||
                errorMsg.contains("API key expired", ignoreCase = true)
            )
    }

    private fun modelPriorityScore(modelId: String): Int {
        val lower = modelId.lowercase()
        val generationScore = when {
            lower.contains("gemini-4") -> 0
            lower.contains("gemini-3.8") || lower.contains("gemini-3.5") || lower.contains("gemini-3.1") || lower.contains("gemini-3") -> 10
            lower.contains("gemini-2.5") -> 20
            lower.contains("gemini-2.0") -> 30
            lower.contains("gemini-flash-latest") || lower.contains("gemini-pro-latest") -> 35
            else -> 50
        }
        val tierScore = when {
            lower.contains("flash-lite") -> 0
            lower.contains("flash") -> 2
            lower.contains("pro") -> 6
            else -> 8
        }
        val previewPenalty = if (lower.contains("preview") || lower.contains("exp")) 3 else 0
        return generationScore + tierScore + previewPenalty
    }

    internal fun discoverLiveGenerateModels(apiKey: String): List<String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return emptyList()
        val fp = keyFingerprint(cleanKey)
        val now = System.currentTimeMillis()
        discoveredModelsCache[fp]?.let { (cachedAt, list) ->
            if (now - cachedAt < 10 * 60_000L && list.isNotEmpty()) {
                return list
            }
        }
        return try {
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
                .addHeader("x-goog-api-key", cleanKey)
                .get()
                .build()
            speechHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val modelsArr = JSONObject(body).optJSONArray("models") ?: return emptyList()
                val candidates = mutableListOf<String>()
                for (i in 0 until modelsArr.length()) {
                    val obj = modelsArr.optJSONObject(i) ?: continue
                    val rawName = obj.optString("name", "").removePrefix("models/").trim()
                    if (rawName.isBlank()) continue
                    val lower = rawName.lowercase()
                    if (!lower.startsWith("gemini-")) continue
                    if (lower.contains("embedding") ||
                        lower.contains("aqa") ||
                        lower.contains("imagen") ||
                        lower.contains("veo") ||
                        lower.contains("tts") ||
                        lower.contains("robotics") ||
                        lower.contains("computer-use") ||
                        lower.contains("deep-research") ||
                        lower.contains("native-audio") ||
                        lower.contains("-live") ||
                        lower.contains("image")
                    ) {
                        continue
                    }
                    val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                    var supportsGenerateContent = false
                    for (m in 0 until methods.length()) {
                        if (methods.optString(m) == "generateContent") {
                            supportsGenerateContent = true
                            break
                        }
                    }
                    if (supportsGenerateContent) {
                        candidates.add(rawName)
                    }
                }
                val sorted = candidates.distinct().sortedBy { modelPriorityScore(it) }
                if (sorted.isNotEmpty()) {
                    discoveredModelsCache[fp] = now to sorted
                }
                sorted
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    const val DEFAULT_MODEL = "gemini-2.5-flash"

    val AVAILABLE_MODELS = listOf(
        "gemini-2.5-flash" to "Gemini 2.5 Flash (Fast, Smart & All-Topics)",
        "gemini-2.5-flash-lite" to "Gemini 2.5 Flash Lite (Ultra Fast)",
        "gemini-flash-latest" to "Gemini Flash Latest (Auto-Updated)",
        "gemini-3.5-flash-lite" to "Gemini 3.5 Flash Lite",
        "gemini-3.5-flash" to "Gemini 3.5 Flash",
        "gemini-3.8-flash" to "Gemini 3.8 Flash"
    )

    data class ApiKeyTestResult(
        val message: String,
        val workingModel: String
    )

    data class GrammarEvaluationResult(
        val hasMistake: Boolean,
        val correctedSentence: String?,
        val explanation: String,
        val naturalEnglish: String?,
        val overallScore: Int,
        val pronunciationScore: Int,
        val fluencyScore: Int,
        val grammarScore: Int,
        val vocabularyScore: Int,
        val cefrLevel: String,
        val feedback: String,
        val suggestedImprovement: String,
        val detectedWeakWords: List<String>
    )

    /**
     * Verifies whether an API key is valid by making a lightweight test ping to the Gemini API.
     * Automatically attempts fallback models if the preferred model is retired or overloaded.
     */
    suspend fun testApiKey(apiKey: String, preferredModel: String = DEFAULT_MODEL): Result<ApiKeyTestResult> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("API Key cannot be empty."))
        }

        // Helpful pre-check for common key prefix confusions
        if (cleanKey.startsWith("cc_")) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    "This key starts with 'cc_', which is for an OpenAI-compatible proxy, not direct Google Gemini.\n\n" +
                    "To use Google Gemini, enter your Gemini API key from Google AI Studio.\n" +
                    "If your 'cc_' key is for an OpenAI-compatible proxy, switch to Custom Endpoint mode."
                )
            )
        }

        // Models to try in order of preference (skip temporarily cooling-down models first, try them last)
        val modelsToTry = mutableListOf<String>()
        val cleanPreferred = preferredModel.trim().ifEmpty { DEFAULT_MODEL }
        val allCandidates = buildList {
            if (cleanPreferred.isNotEmpty()) add(cleanPreferred)
            NOVA_FALLBACK_MODELS.forEach { if (!contains(it)) add(it) }
        }
        allCandidates.filter { !isModelCoolingDown(it) }.forEach { modelsToTry.add(it) }
        allCandidates.filter { isModelCoolingDown(it) }.forEach { if (!modelsToTry.contains(it)) modelsToTry.add(it) }

        var lastErrorMessage = ""
        var bestNonNotFoundError = ""
        var isAuthError = false
        val triedModels = linkedSetOf<String>()

        suspend fun probeModel(candidateModel: String): ApiKeyTestResult? {
            triedModels.add(candidateModel)
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$candidateModel:generateContent"
                val jsonBody = JSONObject().apply {
                    val contents = JSONArray().apply {
                        val contentObj = JSONObject().apply {
                            val parts = JSONArray().apply {
                                put(JSONObject().apply { put("text", "Reply with only 'READY'") })
                            }
                            put("parts", parts)
                        }
                        put(contentObj)
                    }
                    put("contents", contents)
                    put("generationConfig", JSONObject().apply {
                        put("temperature", 0.0)
                        put("maxOutputTokens", 60)
                    })
                }

                val request = Request.Builder()
                    .url(url)
                    .addHeader("x-goog-api-key", cleanKey)
                    .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string() ?: ""

                    if (response.isSuccessful) {
                        overloadedModelsUntilMs.remove(candidateModel)
                        lastWorkingNovaModel = candidateModel
                        lastWorkingSpeechModel = candidateModel
                        val msg = if (candidateModel == cleanPreferred) {
                            "Connection Successful! Model $candidateModel is verified and ready for real-time speech evaluation."
                        } else {
                            "Connection Successful! Connected with $candidateModel (switched from $cleanPreferred)."
                        }
                        return ApiKeyTestResult(msg, candidateModel)
                    } else {
                        val errorMsg = try {
                            val errJson = JSONObject(responseBody)
                            val errorObj = errJson.optJSONObject("error")
                            errorObj?.optString("message")?.takeIf { it.isNotBlank() }
                                ?: "HTTP error ${response.code}: ${response.message}"
                        } catch (_: Exception) {
                            "HTTP error ${response.code}: ${response.message}"
                        }
                        val redacted = SecurityUtils.redactSecrets(errorMsg, listOf(cleanKey))
                        lastErrorMessage = redacted

                        if (isAuthError(response.code, errorMsg)) {
                            isAuthError = true
                            return null
                        }
                        if (isModelUnavailableError(response.code, errorMsg)) {
                            markModelTemporarilyOverloaded(candidateModel, 600_000L)
                        } else {
                            bestNonNotFoundError = redacted
                            if (isTransientOverloadError(response.code, errorMsg)) {
                                markModelTemporarilyOverloaded(candidateModel, 90_000L)
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val msg = SecurityUtils.redactSecrets(e.message ?: "Network error", listOf(cleanKey))
                lastErrorMessage = msg
                bestNonNotFoundError = msg
            }
            return null
        }

        for (candidateModel in modelsToTry) {
            currentCoroutineContext().ensureActive()
            val ok = probeModel(candidateModel)
            if (ok != null) return@withContext Result.success(ok)
            if (isAuthError) break
        }

        if (!isAuthError) {
            val discovered = discoverLiveGenerateModels(cleanKey).filter { it !in triedModels }
            for (candidateModel in discovered) {
                currentCoroutineContext().ensureActive()
                val ok = probeModel(candidateModel)
                if (ok != null) return@withContext Result.success(ok)
                if (isAuthError) break
            }
        }

        val finalError = bestNonNotFoundError.ifBlank { lastErrorMessage }.ifBlank { "Unable to reach Gemini." }
        Result.failure(Exception(if (isAuthError) finalError else "Connection failed: $finalError"))
    }

    /**
     * Verifies connection to an OpenAI-compatible custom endpoint or proxy.
     */
    suspend fun testCustomEndpoint(
        endpointUrl: String,
        apiKey: String,
        modelName: String = "gpt-4o-mini"
    ): Result<ApiKeyTestResult> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelName.trim().ifEmpty { "gpt-4o-mini" }

        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("API Key cannot be empty."))
        }
        val cleanUrl = SecurityUtils.validateCustomAiEndpointUrl(endpointUrl).getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val completionsUrl = if (cleanUrl.endsWith("/chat/completions")) cleanUrl else "$cleanUrl/chat/completions"

        try {
            val jsonBody = JSONObject().apply {
                put("model", cleanModel)
                val messages = JSONArray().apply {
                    val msg = JSONObject().apply {
                        put("role", "user")
                        put("content", "Reply with only 'READY'")
                    }
                    put(msg)
                }
                put("messages", messages)
                put("max_tokens", 10)
                put("temperature", 0.0)
            }

            val request = Request.Builder()
                .url(completionsUrl)
                .addHeader("Authorization", "Bearer $cleanKey")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val response = httpClient.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""

            if (response.isSuccessful) {
                return@withContext Result.success(
                    ApiKeyTestResult(
                        message = "Custom endpoint connected successfully with model $cleanModel!",
                        workingModel = cleanModel
                    )
                )
            } else {
                val errorMsg = try {
                    val errJson = JSONObject(responseBody)
                    val errorObj = errJson.optJSONObject("error")
                    errorObj?.optString("message") ?: "HTTP ${response.code}: ${response.message}"
                } catch (_: Exception) {
                    "HTTP ${response.code}: ${response.message}"
                }
                return@withContext Result.failure(
                    Exception("Custom endpoint error: ${SecurityUtils.redactSecrets(errorMsg, listOf(cleanKey))}")
                )
            }
        } catch (e: Exception) {
            return@withContext Result.failure(
                Exception("Connection error: ${SecurityUtils.redactSecrets(e.message ?: "Failed to reach endpoint.", listOf(cleanKey))}")
            )
        }
    }

    private fun buildFastSpeechModelOrder(preferredModel: String): List<String> {
        val ordered = mutableListOf<String>()
        val cleanPreferred = preferredModel.trim().ifEmpty { DEFAULT_MODEL }
        val cached = lastWorkingSpeechModel ?: lastWorkingNovaModel
        val baseCandidates = buildList {
            if (!cached.isNullOrBlank() && !isModelCoolingDown(cached)) {
                add(cached)
            }
            // Prefer ultra-fast flash-lite first for real-time speaking dialogue turns
            if (!contains("gemini-2.5-flash-lite")) {
                add("gemini-2.5-flash-lite")
            }
            if (cleanPreferred.isNotBlank() && !contains(cleanPreferred)) {
                add(cleanPreferred)
            }
            SPEECH_FALLBACK_MODELS.forEach { if (!contains(it)) add(it) }
        }
        baseCandidates.filter { !isModelCoolingDown(it) }.forEach { ordered.add(it) }
        baseCandidates.filter { isModelCoolingDown(it) }.forEach { if (!ordered.contains(it)) ordered.add(it) }
        return ordered
    }

    /**
     * Performs ultra-fast single-step real-time speech/text evaluation + Nova teacher reply using Gemini AI.
     * Uses `thinkingBudget: 0` on Gemini 2.5 models, a lean recent history window, and full deterministic
     * grammar & contextual wrong-reply verification guardrails so replies arrive in ~1-2.5s without
     * sacrificing correction accuracy.
     */
    suspend fun evaluateSpeech(
        apiKey: String,
        spokenText: String,
        targetPhrase: String? = null,
        conversationContext: String? = null,
        conversationHistory: List<com.example.data.model.NovaChatMessage> = emptyList(),
        previousNovaQuestion: String? = null,
        model: String = DEFAULT_MODEL,
        topicTitle: String? = null,
        topicCategory: String? = null,
        difficultyLevel: String? = null,
        currentTurn: Int = 1,
        targetTurns: Int = 6,
        studentCefrLevel: String = "B1",
        isVoiceInput: Boolean = false
    ): Result<SpeakingEvaluation> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanSpoken = spokenText.trim()

        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured."))
        }

        if (cleanSpoken.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No speech input was detected."))
        }

        val modelsToTry = buildFastSpeechModelOrder(model)
        val startedAtMs = System.currentTimeMillis()
        val maxBudgetMs = 6_500L
        var lastError: Exception? = null
        var stoppedByAuth = false
        var sawModelUnavailable = false
        val triedModels = linkedSetOf<String>()

        suspend fun tryEvaluateModel(activeModel: String): Result<SpeakingEvaluation>? {
            triedModels.add(activeModel)
            currentCoroutineContext().ensureActive()
            return try {
                val evalResult = executeFastSingleStepEvaluationGemini(
                    cleanKey = cleanKey,
                    cleanSpoken = cleanSpoken,
                    targetPhrase = targetPhrase,
                    conversationContext = conversationContext,
                    conversationHistory = conversationHistory,
                    previousNovaQuestion = previousNovaQuestion,
                    model = activeModel,
                    topicTitle = topicTitle,
                    topicCategory = topicCategory,
                    difficultyLevel = difficultyLevel,
                    currentTurn = currentTurn,
                    targetTurns = targetTurns,
                    studentCefrLevel = studentCefrLevel,
                    isVoiceInput = isVoiceInput
                )
                if (evalResult.isSuccess) {
                    overloadedModelsUntilMs.remove(activeModel)
                    lastWorkingSpeechModel = activeModel
                    lastWorkingNovaModel = activeModel
                    evalResult
                } else {
                    val err = evalResult.exceptionOrNull() as? Exception
                    lastError = err
                    val msg = err?.message.orEmpty()
                    if (msg.contains("API_KEY_INVALID", ignoreCase = true) ||
                        msg.contains("API key not valid", ignoreCase = true) ||
                        msg.contains("HTTP 401", ignoreCase = true) ||
                        msg.contains("HTTP 403", ignoreCase = true)
                    ) {
                        stoppedByAuth = true
                    } else if (isModelUnavailableError(0, msg)) {
                        sawModelUnavailable = true
                        markModelTemporarilyOverloaded(activeModel, 600_000L)
                    } else if (isTransientOverloadError(0, msg) ||
                        err is java.net.SocketTimeoutException ||
                        err is java.io.InterruptedIOException
                    ) {
                        markModelTemporarilyOverloaded(activeModel, 90_000L)
                    }
                    null
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
                if (e is java.net.SocketTimeoutException || e is java.io.InterruptedIOException) {
                    markModelTemporarilyOverloaded(activeModel, 60_000L)
                }
                null
            }
        }

        for (activeModel in modelsToTry) {
            if (triedModels.size >= 3) break
            if (triedModels.isNotEmpty() && (System.currentTimeMillis() - startedAtMs) >= maxBudgetMs) break
            val res = tryEvaluateModel(activeModel)
            if (res != null) return@withContext res
            if (stoppedByAuth) break
        }

        if (!stoppedByAuth && sawModelUnavailable && (System.currentTimeMillis() - startedAtMs) < (maxBudgetMs - 2_000L)) {
            val discovered = discoverLiveGenerateModels(cleanKey).filter { it !in triedModels }.take(2)
            for (activeModel in discovered) {
                if ((System.currentTimeMillis() - startedAtMs) >= maxBudgetMs) break
                val res = tryEvaluateModel(activeModel)
                if (res != null) return@withContext res
                if (stoppedByAuth) break
            }
        }

        Result.failure(lastError ?: Exception("Speech evaluation failed."))
    }

    /**
     * Performs fast single-step speech/text evaluation + Nova reply using an OpenAI-compatible custom endpoint.
     */
    suspend fun evaluateSpeechCustomEndpoint(
        endpointUrl: String,
        apiKey: String,
        modelName: String,
        spokenText: String,
        targetPhrase: String? = null,
        conversationContext: String? = null,
        conversationHistory: List<com.example.data.model.NovaChatMessage> = emptyList(),
        previousNovaQuestion: String? = null,
        topicTitle: String? = null,
        topicCategory: String? = null,
        difficultyLevel: String? = null,
        currentTurn: Int = 1,
        targetTurns: Int = 6,
        studentCefrLevel: String = "B1",
        isVoiceInput: Boolean = false
    ): Result<SpeakingEvaluation> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanSpoken = spokenText.trim()
        val cleanModel = modelName.trim().ifEmpty { "gpt-4o-mini" }

        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Custom endpoint or API key is not configured."))
        }
        val cleanUrl = SecurityUtils.validateCustomAiEndpointUrl(endpointUrl).getOrElse { err ->
            return@withContext Result.failure(err)
        }
        if (cleanSpoken.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No speech input was detected."))
        }

        val completionsUrl = if (cleanUrl.endsWith("/chat/completions")) cleanUrl else "$cleanUrl/chat/completions"

        try {
            val priorHistory = stripTrailingDuplicateStudentTurn(conversationHistory, cleanSpoken)
            val recentHistory = priorHistory.takeLast(10)
            val previouslyAsked = collectPreviouslyAskedQuestions(priorHistory, previousNovaQuestion)

            val systemInstructions = buildUnifiedSpeechSystemInstructions(
                topicTitle = topicTitle,
                topicCategory = topicCategory,
                difficultyLevel = difficultyLevel,
                currentTurn = currentTurn,
                targetTurns = targetTurns,
                studentCefrLevel = studentCefrLevel,
                isVoiceInput = isVoiceInput
            )

            val jsonBody = JSONObject().apply {
                put("model", cleanModel)
                val messages = JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", systemInstructions)
                    })
                    if (recentHistory.isNotEmpty()) {
                        recentHistory.forEach { turn ->
                            val role = if (turn.isNova) "assistant" else "user"
                            val raw = turn.text.trim().ifBlank { turn.audioPrompt.trim() }
                            val content = if (raw.length > 420) raw.take(420) + "…" else raw
                            if (content.isNotBlank()) {
                                put(JSONObject().apply {
                                    put("role", role)
                                    put("content", content)
                                })
                            }
                        }
                    } else if (!conversationContext.isNullOrBlank()) {
                        put(JSONObject().apply {
                            put("role", "assistant")
                            put("content", conversationContext)
                        })
                    }
                    put(JSONObject().apply {
                        put("role", "user")
                        put(
                            "content",
                            buildUnifiedSpeechUserPrompt(
                                cleanSpoken = cleanSpoken,
                                targetPhrase = targetPhrase,
                                conversationContext = conversationContext,
                                previousNovaQuestion = previousNovaQuestion,
                                topicTitle = topicTitle,
                                currentTurn = currentTurn,
                                targetTurns = targetTurns,
                                previouslyAskedQuestions = previouslyAsked,
                                isVoiceInput = isVoiceInput,
                                studentCefrLevel = studentCefrLevel
                            )
                        )
                    })
                }
                put("messages", messages)
                put("temperature", 0.3)
                put("max_tokens", 700)
            }

            val request = Request.Builder()
                .url(completionsUrl)
                .addHeader("Authorization", "Bearer $cleanKey")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            speechHttpClient.newCall(request).execute().use { response ->
                val responseBody = response.body?.string() ?: ""

                if (!response.isSuccessful) {
                    val errorMsg = try {
                        val errJson = JSONObject(responseBody)
                        val errorObj = errJson.optJSONObject("error")
                        errorObj?.optString("message") ?: "Custom endpoint HTTP ${response.code}"
                    } catch (_: Exception) {
                        "Custom endpoint HTTP ${response.code}"
                    }
                    return@withContext Result.failure(Exception(errorMsg))
                }

                val rootJson = JSONObject(responseBody)
                val textOutput = rootJson.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?: ""

                val verifiedGrammar = parseGrammarEvaluationJson(
                    textOutput = textOutput,
                    cleanSpoken = cleanSpoken,
                    isVoiceInput = isVoiceInput,
                    previousNovaQuestion = previousNovaQuestion
                ).getOrNull()

                parseEvaluationOutput(
                    textOutput = textOutput,
                    cleanSpoken = cleanSpoken,
                    targetPhrase = targetPhrase,
                    model = cleanModel,
                    isClosingTurn = !topicTitle.isNullOrBlank() && currentTurn >= targetTurns,
                    grammarEval = verifiedGrammar
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun stripTrailingDuplicateStudentTurn(
        history: List<com.example.data.model.NovaChatMessage>,
        cleanSpoken: String
    ): List<com.example.data.model.NovaChatMessage> {
        if (history.isEmpty()) return history
        val last = history.last()
        return if (!last.isNova && last.text.trim().equals(cleanSpoken, ignoreCase = true)) {
            history.dropLast(1)
        } else {
            history
        }
    }

    private fun collectPreviouslyAskedQuestions(
        history: List<com.example.data.model.NovaChatMessage>,
        previousNovaQuestion: String?
    ): List<String> {
        val seen = linkedSetOf<String>()
        history.filter { it.isNova }.forEach { msg ->
            msg.evaluation?.followUpQuestion?.trim()?.takeIf { it.isNotBlank() }?.let { seen.add(it) }
            Regex("[^.!?\\n]+\\?").findAll(msg.text).forEach { m ->
                val q = m.value.trim()
                if (q.length >= 6) seen.add(q)
            }
        }
        previousNovaQuestion?.trim()?.takeIf { it.isNotBlank() }?.let { prev ->
            val cleanPrev = Regex("[^.!?\\n]+\\?").find(prev)?.value?.trim() ?: prev
            if (cleanPrev.length >= 6) seen.add(cleanPrev)
        }
        return seen.toList()
    }

    // =========================================================================
    // STEP 1: DEDICATED GRAMMAR & MISTAKE EVALUATION STEP
    // =========================================================================

    private fun buildGrammarEvaluatorSystemInstruction(isVoiceInput: Boolean): String = buildString {
        append("You are an expert English Grammar & Usage Evaluator for school students.\n")
        append("CRITICAL: You MUST analyze the student's COMPLETE sentence/response and NEVER ignore any genuine English mistake.\n\n")
        append("CHECK CAREFULLY FOR:\n")
        append("1. Grammar mistakes: wrong tense, wrong verb form, missing linking verbs (is/am/are/was/were), extra auxiliary before base verb (e.g. 'I am go' -> 'I go'), subject-verb agreement.\n")
        append("2. Missing words: missing articles (a/an/the), missing prepositions (to/in/on/at/for), missing subjects/objects.\n")
        append("3. Incorrect word usage & vocabulary: wrong prepositions, wrong word choice, singular/plural confusion.\n")
        append("4. Sentence structure errors: broken word order, fragments where a full verb is needed.\n")
        if (isVoiceInput) {
            append("5. VOICE TRANSCRIPTION TOLERANCE: This response came from speech-to-text. Evaluate the spoken sentence accurately, but DO NOT mark a sentence as mistaken ONLY for missing punctuation (period/comma) or lowercase letters from voice transcription. Focus on real grammar, word choice, missing words, and verb errors.\n")
        } else {
            append("5. Spelling mistakes: check spelling carefully in typed responses (e.g., 'scool' -> 'school', 'tommorow' -> 'tomorrow').\n")
        }
        append("6. CONTEXTUAL RELEVANCE & WRONG REPLIES (CRITICAL):\n")
        append("   - If 'Question Student Was Answering' is given, check whether the student's response actually answers that question logically and stays on topic.\n")
        append("   - If the student gives an evasive/unhelpful reply (e.g. 'I do not know', 'I don't know', 'nothing', 'no idea', 'yes'/'no' to an open Wh-question, gibberish) OR an off-topic/mismatched answer (e.g. saying 'My name is Ali' or 'Cricket' when asked 'How are you?', or saying 'I am fine' when asked 'Where do you live?' or 'Which class do you study in?'):\n")
        append("     * Set \"hasMistake\": true.\n")
        append("     * Set \"correctedSentence\" to a clear, simple, natural English reply that properly answers Nova's question.\n")
        append("     * Explain in \"explanation\" why their reply did not answer the question and how to answer it properly.\n")
        append("     * Set overallScore and grammarScore/vocabularyScore lower (45-60) so wrong replies are not praised.\n\n")
        append("STRICT CORRECTION RULES:\n")
        append("- Never ignore grammatical mistakes or wrong/irrelevant replies to Nova's question.\n")
        append("- Never invent mistakes in a grammatically correct, relevant sentence.\n")
        append("- Preserve the student's original meaning when correcting grammar.\n")
        append("- Explain mistakes in simple, student-friendly language.\n")
        append("- Avoid correcting informal expressions that are completely acceptable in natural conversation (e.g., \"I'm doing great, thanks!\").\n")
        append("- Suggest \"naturalEnglish\" ONLY if it genuinely improves the phrasing or makes it more natural (otherwise set \"naturalEnglish\": \"\").\n\n")
        append("Return ONLY a valid JSON object:\n")
        append("{\n")
        append("  \"hasMistake\": true,\n")
        append("  \"correctedSentence\": \"Exact corrected English sentence, or empty string if hasMistake is false\",\n")
        append("  \"explanation\": \"Simple 1-2 sentence explanation of the exact mistake(s), or brief confirmation if correct\",\n")
        append("  \"naturalEnglish\": \"Optional more natural everyday phrasing ONLY if it genuinely improves the sentence, otherwise empty string\",\n")
        append("  \"overallScore\": 78,\n")
        append("  \"pronunciationScore\": 84,\n")
        append("  \"fluencyScore\": 82,\n")
        append("  \"grammarScore\": 68,\n")
        append("  \"vocabularyScore\": 80,\n")
        append("  \"cefrLevel\": \"B1\",\n")
        append("  \"feedback\": \"1 encouraging sentence about the student's response.\",\n")
        append("  \"suggestedImprovement\": \"1 clear, actionable tip in simple English.\",\n")
        append("  \"detectedWeakWords\": [\"word1\"]\n")
        append("}")
    }

    private fun buildGrammarEvaluatorUserPrompt(
        cleanSpoken: String,
        previousNovaQuestion: String?,
        topicTitle: String?,
        studentCefrLevel: String,
        isVoiceInput: Boolean
    ): String = buildString {
        append("Input Mode: ${if (isVoiceInput) "Voice Transcription (STT)" else "Typed Text"}\n")
        append("Student Level: $studentCefrLevel\n")
        if (!topicTitle.isNullOrBlank()) append("Conversation Topic: \"$topicTitle\"\n")
        if (!previousNovaQuestion.isNullOrBlank()) append("Question Student Was Answering: \"${previousNovaQuestion.trim()}\"\n")
        append("Student's Complete Response: \"$cleanSpoken\"\n\n")
        append("Analyze the complete response above strictly for grammar, spelling, vocabulary, sentence structure, tense, missing words, and verb forms.")
    }

    private fun evaluateGrammarStepGemini(
        cleanKey: String,
        model: String,
        cleanSpoken: String,
        previousNovaQuestion: String?,
        topicTitle: String?,
        studentCefrLevel: String,
        isVoiceInput: Boolean
    ): Result<GrammarEvaluationResult> {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val sysInstr = buildGrammarEvaluatorSystemInstruction(isVoiceInput)
        val userPrompt = buildGrammarEvaluatorUserPrompt(
            cleanSpoken = cleanSpoken,
            previousNovaQuestion = previousNovaQuestion,
            topicTitle = topicTitle,
            studentCefrLevel = studentCefrLevel,
            isVoiceInput = isVoiceInput
        )
        val jsonBody = JSONObject().apply {
            put("system_instruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", sysInstr) })
                })
            })
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", userPrompt) })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.1)
                put("maxOutputTokens", 512)
                put("responseMimeType", "application/json")
            })
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", cleanKey)
            .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val response = httpClient.newCall(request).execute()
        val responseBody = response.body?.string() ?: ""

        if (!response.isSuccessful) {
            val errorMsg = try {
                JSONObject(responseBody).optJSONObject("error")?.optString("message")
                    ?: "Gemini API HTTP ${response.code}"
            } catch (_: Exception) {
                "Gemini API HTTP ${response.code}"
            }
            return Result.failure(Exception(errorMsg))
        }

        val textOutput = JSONObject(responseBody)
            .optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
            ?: ""

        if (textOutput.isBlank()) {
            return Result.failure(Exception("Gemini grammar evaluator returned an empty response."))
        }

        return parseGrammarEvaluationJson(
            textOutput = textOutput,
            cleanSpoken = cleanSpoken,
            isVoiceInput = isVoiceInput,
            previousNovaQuestion = previousNovaQuestion
        )
    }

    private fun evaluateGrammarStepCustomEndpoint(
        completionsUrl: String,
        cleanKey: String,
        cleanModel: String,
        cleanSpoken: String,
        previousNovaQuestion: String?,
        topicTitle: String?,
        studentCefrLevel: String,
        isVoiceInput: Boolean
    ): Result<GrammarEvaluationResult> {
        val sysInstr = buildGrammarEvaluatorSystemInstruction(isVoiceInput)
        val userPrompt = buildGrammarEvaluatorUserPrompt(
            cleanSpoken = cleanSpoken,
            previousNovaQuestion = previousNovaQuestion,
            topicTitle = topicTitle,
            studentCefrLevel = studentCefrLevel,
            isVoiceInput = isVoiceInput
        )
        val jsonBody = JSONObject().apply {
            put("model", cleanModel)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", sysInstr)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userPrompt)
                })
            })
            put("temperature", 0.1)
        }

        val request = Request.Builder()
            .url(completionsUrl)
            .addHeader("Authorization", "Bearer $cleanKey")
            .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val response = httpClient.newCall(request).execute()
        val responseBody = response.body?.string() ?: ""

        if (!response.isSuccessful) {
            val errorMsg = try {
                JSONObject(responseBody).optJSONObject("error")?.optString("message")
                    ?: "Custom endpoint HTTP ${response.code}"
            } catch (_: Exception) {
                "Custom endpoint HTTP ${response.code}"
            }
            return Result.failure(Exception(errorMsg))
        }

        val textOutput = JSONObject(responseBody)
            .optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?: ""

        if (textOutput.isBlank()) {
            return Result.failure(Exception("Endpoint grammar evaluator returned an empty response."))
        }

        return parseGrammarEvaluationJson(
            textOutput = textOutput,
            cleanSpoken = cleanSpoken,
            isVoiceInput = isVoiceInput,
            previousNovaQuestion = previousNovaQuestion
        )
    }

    private fun normalizeVoiceTokens(text: String): String {
        return text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    internal fun parseGrammarEvaluationJson(
        textOutput: String,
        cleanSpoken: String,
        isVoiceInput: Boolean = false,
        previousNovaQuestion: String? = null
    ): Result<GrammarEvaluationResult> {
        return try {
            val cleanJsonStr = extractJsonObjectString(textOutput)
            val json = JSONObject(cleanJsonStr)

            val rawHasMistake = json.optBoolean("hasMistake", false)
            val rawCorrected = json.optString("correctedSentence", "").trim()
                .takeIf { it.isNotBlank() && !it.equals(cleanSpoken, ignoreCase = true) }
            val rawExplanation = json.optString("explanation", "").trim()
            val rawNatural = json.optString("naturalEnglish", "").trim()
                .ifBlank { json.optString("naturalExpression", "").trim() }
                .takeIf {
                    it.isNotBlank() &&
                        !it.equals(cleanSpoken, ignoreCase = true) &&
                        !it.equals(rawCorrected.orEmpty(), ignoreCase = true)
                }

            val overallScore = json.optInt("overallScore", 82).coerceIn(10, 100)
            val pronunciationScore = json.optInt("pronunciationScore", 84).coerceIn(10, 100)
            val fluencyScore = json.optInt("fluencyScore", 82).coerceIn(10, 100)
            val grammarScore = json.optInt("grammarScore", 80).coerceIn(10, 100)
            val vocabularyScore = json.optInt("vocabularyScore", 84).coerceIn(10, 100)
            val cefrLevel = json.optString("cefrLevel", "B1").ifBlank { "B1" }
            val feedback = json.optString("feedback", "Good effort!").trim()
            val suggestedImprovement = json.optString("suggestedImprovement", rawExplanation).trim()
                .ifBlank { "Keep speaking in full, clear sentences." }

            val weakWords = mutableListOf<String>()
            val weakWordsArray = json.optJSONArray("detectedWeakWords")
            if (weakWordsArray != null) {
                for (i in 0 until weakWordsArray.length()) {
                    val w = weakWordsArray.optString(i).trim()
                    if (w.isNotBlank()) weakWords.add(w)
                }
            }

            // Verification guardrails:
            // 1) For voice STT, don't flag missing punctuation/capitalization alone as a grammar mistake.
            var verifiedHasMistake = rawHasMistake && rawCorrected != null
            var verifiedCorrected = if (verifiedHasMistake) rawCorrected else null
            var verifiedExplanation = rawExplanation
            var verifiedNatural = rawNatural
            var verifiedGrammarScore = grammarScore
            var verifiedOverallScore = overallScore
            var verifiedVocabScore = vocabularyScore

            if (verifiedHasMistake && verifiedCorrected != null && isVoiceInput) {
                if (normalizeVoiceTokens(verifiedCorrected) == normalizeVoiceTokens(cleanSpoken)) {
                    verifiedHasMistake = false
                    verifiedCorrected = null
                    verifiedExplanation = "Your spoken sentence is grammatically correct."
                }
            }

            // 2) Safety net: Never ignore obvious English or contextual wrong-reply mistakes even if an LLM missed one.
            if (!verifiedHasMistake) {
                val deterministic = HumanConversationEngine.analyzeGrammarDeterministic(
                    spoken = cleanSpoken,
                    topic = null,
                    isVoiceInput = isVoiceInput,
                    lastNovaQuestion = previousNovaQuestion
                )
                if (deterministic.hasError && !deterministic.correctedSentence.isNullOrBlank()) {
                    verifiedHasMistake = true
                    verifiedCorrected = deterministic.correctedSentence
                    verifiedExplanation = deterministic.explanation ?: deterministic.shortTip
                        ?: "Use the corrected grammar structure."
                    verifiedNatural = verifiedNatural ?: deterministic.naturalExpression
                    if (deterministic.isContextualMistake) {
                        verifiedGrammarScore = verifiedGrammarScore.coerceAtMost(58)
                        verifiedVocabScore = verifiedVocabScore.coerceAtMost(52)
                        verifiedOverallScore = ((pronunciationScore * 0.25) + (fluencyScore * 0.25) +
                            (verifiedGrammarScore * 0.25) + (verifiedVocabScore * 0.25)).toInt().coerceIn(38, 58)
                    } else {
                        verifiedGrammarScore = verifiedGrammarScore.coerceAtMost(72)
                        verifiedOverallScore = ((pronunciationScore * 0.30) + (fluencyScore * 0.25) +
                            (verifiedGrammarScore * 0.25) + (verifiedVocabScore * 0.20)).toInt().coerceIn(45, 84)
                    }
                }
            }

            if (verifiedHasMistake && verifiedExplanation.isBlank()) {
                verifiedExplanation = suggestedImprovement.ifBlank {
                    "Use the corrected grammar structure so the sentence is accurate."
                }
            } else if (!verifiedHasMistake && verifiedExplanation.isBlank()) {
                verifiedExplanation = "Your sentence is grammatically correct."
            }

            Result.success(
                GrammarEvaluationResult(
                    hasMistake = verifiedHasMistake,
                    correctedSentence = verifiedCorrected,
                    explanation = verifiedExplanation,
                    naturalEnglish = verifiedNatural,
                    overallScore = verifiedOverallScore,
                    pronunciationScore = pronunciationScore,
                    fluencyScore = fluencyScore,
                    grammarScore = verifiedGrammarScore,
                    vocabularyScore = verifiedVocabScore,
                    cefrLevel = cefrLevel,
                    feedback = feedback,
                    suggestedImprovement = suggestedImprovement,
                    detectedWeakWords = weakWords
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =========================================================================
    // STEP 2: NOVA CONVERSATIONAL REPLY & FOLLOW-UP QUESTION
    // =========================================================================

    private fun buildSystemInstructions(
        topicTitle: String? = null,
        topicCategory: String? = null,
        difficultyLevel: String? = null,
        currentTurn: Int = 1,
        targetTurns: Int = 6,
        studentCefrLevel: String = "B1",
        grammarEval: GrammarEvaluationResult? = null
    ): String = buildString {
        val isTopicChat = !topicTitle.isNullOrBlank()
        val isClosingTurn = isTopicChat && currentTurn >= targetTurns

        append("You are 'Nova', a warm, lively, encouraging Indian female English-speaking mentor tutoring a student ($studentCefrLevel level).\n")
        append("Speak like a real, friendly human tutor chatting over coffee — natural, expressive, relatable to Indian students, and genuinely curious (never stiff or robotic).\n")
        append("A dedicated grammar evaluation has ALREADY analyzed the student's sentence. Follow its result strictly.\n\n")

        append("MANDATORY CORRECTION & FEEDBACK RULES:\n")
        if (grammarEval?.hasMistake == true) {
            append("- A genuine English or contextual reply mistake WAS detected in the student's response.\n")
            append("- NEVER say \"Excellent!\", \"Perfect!\", \"Great job!\", or pretend the reply had no mistakes.\n")
            append("- If the student gave an off-topic, evasive (e.g., \"I do not know\"), or mismatched answer to the previous question, gently guide them to try answering that question properly using the corrected example, rather than ignoring their wrong reply.\n")
            append("- The app will render the mandatory ❌/✅/📖/🌟 correction header automatically. So in \"aiCoachResponse\", DO NOT repeat \"Excellent\" or contradict the correction — encourage them warmly in 1 natural sentence, then ask ONE lively, connected follow-up question (or gently re-ask the question if they didn't answer it).\n")
        } else {
            append("- The student's sentence IS grammatically correct.\n")
            append("- Cheerfully appreciate what they shared and confirm their English was spot-on (e.g., \"Love that! Your sentence is grammatically correct.\").\n")
            append("- Do NOT invent mistakes in correct sentences.\n")
            if (!grammarEval?.naturalEnglish.isNullOrBlank()) {
                append("- A genuinely helpful natural expression was found: \"${grammarEval?.naturalEnglish}\". You may keep it as optional natural phrasing.\n")
            }
        }
        append("\n")

        if (isTopicChat) {
            append("STRICT TOPIC & CONVERSATION RULES:\n")
            append("1. FOLLOW THE SELECTED TOPIC STRICTLY: Stay 100% focused on \"$topicTitle\"")
            if (!topicCategory.isNullOrBlank()) append(" (Category: $topicCategory)")
            if (!difficultyLevel.isNullOrBlank()) append(" [Target Difficulty: $difficultyLevel]")
            append(".\n")
            append("2. NATURAL CONVERSATION FLOW:\n")
            append("   - Ask ONLY ONE clear, relevant question at a time.\n")
            append("   - Connect your next question directly to what the student just said.\n")
            append("   - NEVER repeat any question from ALREADY ASKED QUESTIONS.\n")
            append("   - NEVER ask multiple questions in one message (no double '?' or stacked questions).\n")
            append("   - Progress naturally across turns (Turn $currentTurn of $targetTurns).\n\n")

            if (isClosingTurn) {
                append("3. SESSION COMPLETION (FINAL SUMMARY TURN - Turn $currentTurn of $targetTurns):\n")
                append("   - Set \"isSessionSummary\": true.\n")
                append("   - Give a concise performance summary (max 80 words in \"aiCoachResponse\") highlighting grammar and vocabulary progress in \"$topicTitle\", and end with the single question: \"Would you like to practise another topic?\"\n")
                append("   - Set \"followUpQuestion\" to \"Would you like to practise another topic?\" and populate \"improvementSuggestions\" with 2 to 3 practical tips.\n\n")
            } else {
                append("3. TURN REPLY FORMAT:\n")
                append("   - Keep \"aiCoachResponse\" short and natural (1 to 3 concise sentences, max 45 words total), ending with ONE connected question on \"$topicTitle\".\n")
                append("   - Set \"isSessionSummary\": false and \"followUpQuestion\" to that exact single question.\n\n")
            }
        } else {
            append("Keep \"aiCoachResponse\" concise, warm, and encouraging (max 40 words) ending with ONE relevant follow-up question.\n\n")
        }

        append("Return ONLY a valid JSON object:\n")
        append("{\n")
        append("  \"aiCoachResponse\": \"...\",\n")
        append("  \"followUpQuestion\": \"...\",\n")
        append("  \"hint\": \"1 short simple tip guiding how to answer followUpQuestion.\",\n")
        append("  \"exampleAnswers\": [\"Example answer 1\", \"Example answer 2\"],\n")
        append("  \"isSessionSummary\": ${isClosingTurn},\n")
        append("  \"improvementSuggestions\": [\"...\"]\n")
        append("}")
    }

    private fun buildUserPrompt(
        cleanSpoken: String,
        targetPhrase: String?,
        conversationContext: String?,
        previousNovaQuestion: String? = null,
        topicTitle: String? = null,
        currentTurn: Int = 1,
        targetTurns: Int = 6,
        previouslyAskedQuestions: List<String> = emptyList(),
        grammarEval: GrammarEvaluationResult? = null
    ): String = buildString {
        if (!topicTitle.isNullOrBlank()) {
            append("Selected Topic: \"$topicTitle\"\n")
            append("Turn Progress: Student response #$currentTurn of $targetTurns")
            if (currentTurn >= targetTurns) {
                append(" (FINAL TURN — provide performance summary & 2-3 improvement suggestions)")
            }
            append("\n")
        }
        if (!previousNovaQuestion.isNullOrBlank()) {
            append("Question Nova Just Asked: \"${previousNovaQuestion.trim()}\"\n")
        }
        if (previouslyAskedQuestions.isNotEmpty()) {
            append("ALREADY ASKED QUESTIONS (DO NOT REPEAT ANY OF THESE):\n")
            previouslyAskedQuestions.forEachIndexed { idx, q ->
                append("${idx + 1}. $q\n")
            }
        }
        append("Student's Complete Answer: \"$cleanSpoken\"\n")
        if (grammarEval != null) {
            append("DEDICATED GRAMMAR EVALUATION RESULT:\n")
            append("- hasMistake: ${grammarEval.hasMistake}\n")
            if (grammarEval.hasMistake && !grammarEval.correctedSentence.isNullOrBlank()) {
                append("- correctedSentence: \"${grammarEval.correctedSentence}\"\n")
                append("- explanation: \"${grammarEval.explanation}\"\n")
            }
            if (!grammarEval.naturalEnglish.isNullOrBlank()) {
                append("- naturalEnglish: \"${grammarEval.naturalEnglish}\"\n")
            }
        }
        if (!targetPhrase.isNullOrBlank()) {
            append("Target / Expected Context: \"$targetPhrase\"\n")
        }
        if (!conversationContext.isNullOrBlank()) {
            append("Topic Coaching Details: \"$conversationContext\"\n")
        }
        if (!topicTitle.isNullOrBlank() && currentTurn >= targetTurns) {
            append("Provide the final session summary and ask: \"Would you like to practise another topic?\"")
        } else if (grammarEval?.hasMistake == true) {
            append("Remember: Do NOT say 'Excellent!'. Briefly acknowledge the student's meaning/idea and ask ONE relevant, non-repeated follow-up question on the topic.")
        } else {
            append("Appreciate the student, confirm their sentence is grammatically correct, and ask ONE relevant, non-repeated follow-up question on the topic.")
        }
    }

    // =========================================================================
    // FAST SINGLE-STEP UNIFIED EVALUATION + NOVA COACH REPLY (1 HTTP ROUND-TRIP)
    // =========================================================================

    private fun buildUnifiedSpeechSystemInstructions(
        topicTitle: String? = null,
        topicCategory: String? = null,
        difficultyLevel: String? = null,
        currentTurn: Int = 1,
        targetTurns: Int = 6,
        studentCefrLevel: String = "B1",
        isVoiceInput: Boolean = false
    ): String = buildString {
        val isTopicChat = !topicTitle.isNullOrBlank()
        val isClosingTurn = isTopicChat && currentTurn >= targetTurns

        append("You are 'Nova', a warm, lively Indian female English-speaking mentor tutoring a student ($studentCefrLevel level).\n")
        append("In ONE concise JSON response, BOTH strictly evaluate the student's reply AND produce Nova's natural reply + next question.\n\n")

        append("STRICT EVALUATION RULES:\n")
        append("1. Check grammar (tense, verb forms, missing linking verbs is/am/are, extra auxiliaries like 'I am go', subject-verb agreement), missing articles/prepositions, word choice, and sentence structure.\n")
        if (isVoiceInput) {
            append("2. VOICE STT TOLERANCE: Do NOT flag missing punctuation or lowercase letters from speech-to-text; focus on real grammar, word choice, and verb errors.\n")
        } else {
            append("2. Check spelling carefully in typed answers.\n")
        }
        append("3. CONTEXTUAL RELEVANCE (CRITICAL): If the student gives an evasive/off-topic/mismatched answer to Nova's previous question (e.g., 'I don't know', 'nothing', gibberish, or answering a different question), set hasMistake=true, set correctedSentence to a clear natural reply answering Nova's question, explain briefly why, and keep overallScore/grammarScore/vocabularyScore in 45-60.\n")
        append("4. Never invent mistakes in a correct, relevant sentence. If hasMistake=true, NEVER say 'Excellent!', 'Perfect!', or 'Great job!' in aiCoachResponse.\n\n")

        if (isTopicChat) {
            append("CONVERSATION RULES (Topic: \"$topicTitle\"")
            if (!topicCategory.isNullOrBlank()) append(", $topicCategory")
            if (!difficultyLevel.isNullOrBlank()) append(", $difficultyLevel")
            append(" | Turn $currentTurn of $targetTurns):\n")
            append("- Stay 100% on \"$topicTitle\". Ask ONLY ONE non-repeated connected question.\n")
            if (isClosingTurn) {
                append("- FINAL TURN: Set isSessionSummary=true, summarize progress (max 70 words) in aiCoachResponse, set followUpQuestion=\"Would you like to practise another topic?\", and give 2-3 improvementSuggestions.\n")
            } else {
                append("- Keep aiCoachResponse warm and brief (1-2 sentences, max 40 words) ending with ONE question (also placed in followUpQuestion). Provide 2 tailored exampleAnswers that directly answer followUpQuestion.\n")
            }
        } else {
            append("Keep aiCoachResponse warm and brief (max 35 words) ending with ONE relevant followUpQuestion.\n")
        }

        append("\nReturn ONLY valid JSON with these exact keys:\n")
        append("{\n")
        append("  \"hasMistake\": false,\n")
        append("  \"correctedSentence\": \"\",\n")
        append("  \"explanation\": \"Brief 1-sentence grammar explanation or confirmation\",\n")
        append("  \"naturalEnglish\": \"Optional more natural phrasing ONLY if it genuinely improves the sentence, else empty\",\n")
        append("  \"overallScore\": 84,\n")
        append("  \"pronunciationScore\": 85,\n")
        append("  \"fluencyScore\": 84,\n")
        append("  \"grammarScore\": 82,\n")
        append("  \"vocabularyScore\": 84,\n")
        append("  \"cefrLevel\": \"$studentCefrLevel\",\n")
        append("  \"feedback\": \"1 short encouraging sentence\",\n")
        append("  \"suggestedImprovement\": \"1 clear tip\",\n")
        append("  \"detectedWeakWords\": [],\n")
        append("  \"aiCoachResponse\": \"Nova's short warm reply ending with ONE question\",\n")
        append("  \"followUpQuestion\": \"Exact single next question\",\n")
        append("  \"hint\": \"1 short tip for answering followUpQuestion\",\n")
        append("  \"exampleAnswers\": [\"Example answer 1\", \"Example answer 2\"],\n")
        append("  \"isSessionSummary\": $isClosingTurn,\n")
        append("  \"improvementSuggestions\": []\n")
        append("}")
    }

    private fun buildUnifiedSpeechUserPrompt(
        cleanSpoken: String,
        targetPhrase: String?,
        conversationContext: String?,
        previousNovaQuestion: String?,
        topicTitle: String?,
        currentTurn: Int,
        targetTurns: Int,
        previouslyAskedQuestions: List<String>,
        isVoiceInput: Boolean,
        studentCefrLevel: String
    ): String = buildString {
        append("Input: ${if (isVoiceInput) "Voice STT" else "Typed"} | Level: $studentCefrLevel")
        if (!topicTitle.isNullOrBlank()) {
            append(" | Topic: \"$topicTitle\" (Turn $currentTurn/$targetTurns)")
        }
        append("\n")
        if (!previousNovaQuestion.isNullOrBlank()) {
            append("Question Nova Just Asked: \"${previousNovaQuestion.trim()}\"\n")
        }
        if (previouslyAskedQuestions.isNotEmpty()) {
            append("Already Asked (DO NOT REPEAT): ${previouslyAskedQuestions.takeLast(8).joinToString(" | ")}\n")
        }
        if (!targetPhrase.isNullOrBlank()) {
            append("Target Context: \"$targetPhrase\"\n")
        }
        if (!conversationContext.isNullOrBlank() && topicTitle.isNullOrBlank()) {
            append("Context: \"$conversationContext\"\n")
        }
        append("Student's Response: \"$cleanSpoken\"")
    }

    private fun executeFastSingleStepEvaluationGemini(
        cleanKey: String,
        cleanSpoken: String,
        targetPhrase: String?,
        conversationContext: String?,
        conversationHistory: List<com.example.data.model.NovaChatMessage>,
        previousNovaQuestion: String?,
        model: String,
        topicTitle: String? = null,
        topicCategory: String? = null,
        difficultyLevel: String? = null,
        currentTurn: Int = 1,
        targetTurns: Int = 6,
        studentCefrLevel: String = "B1",
        isVoiceInput: Boolean = false
    ): Result<SpeakingEvaluation> {
        val systemInstructions = buildUnifiedSpeechSystemInstructions(
            topicTitle = topicTitle,
            topicCategory = topicCategory,
            difficultyLevel = difficultyLevel,
            currentTurn = currentTurn,
            targetTurns = targetTurns,
            studentCefrLevel = studentCefrLevel,
            isVoiceInput = isVoiceInput
        )
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val priorHistory = stripTrailingDuplicateStudentTurn(conversationHistory, cleanSpoken)
        val recentHistory = priorHistory.takeLast(6)
        val previouslyAsked = collectPreviouslyAskedQuestions(priorHistory, previousNovaQuestion)

        val currentTurnPrompt = buildUnifiedSpeechUserPrompt(
            cleanSpoken = cleanSpoken,
            targetPhrase = targetPhrase,
            conversationContext = conversationContext,
            previousNovaQuestion = previousNovaQuestion,
            topicTitle = topicTitle,
            currentTurn = currentTurn,
            targetTurns = targetTurns,
            previouslyAskedQuestions = previouslyAsked,
            isVoiceInput = isVoiceInput,
            studentCefrLevel = studentCefrLevel
        )

        val contents = JSONArray()
        if (recentHistory.isNotEmpty()) {
            val initialContextText = "Practising topic: ${topicTitle ?: "English Conversation"}"
            contents.put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", initialContextText) })
                })
            })
            var lastRole = "user"
            for (msg in recentHistory) {
                val role = if (msg.isNova) "model" else "user"
                val raw = msg.text.trim().ifBlank { msg.audioPrompt.trim() }
                val text = if (raw.length > 240) raw.take(240) + "…" else raw
                if (text.isNotBlank()) {
                    if (role == lastRole) {
                        val lastObj = contents.getJSONObject(contents.length() - 1)
                        val existingPart = lastObj.getJSONArray("parts").getJSONObject(0)
                        existingPart.put("text", "${existingPart.getString("text")}\n$text")
                    } else {
                        contents.put(JSONObject().apply {
                            put("role", role)
                            put("parts", JSONArray().apply {
                                put(JSONObject().apply { put("text", text) })
                            })
                        })
                        lastRole = role
                    }
                }
            }
            if (lastRole == "user") {
                val lastObj = contents.getJSONObject(contents.length() - 1)
                val existingPart = lastObj.getJSONArray("parts").getJSONObject(0)
                existingPart.put("text", "${existingPart.getString("text")}\n\n$currentTurnPrompt")
            } else {
                contents.put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", currentTurnPrompt) })
                    })
                })
            }
        } else {
            contents.put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", currentTurnPrompt) })
                })
            })
        }

        val isClosingTurn = !topicTitle.isNullOrBlank() && currentTurn >= targetTurns
        val supportsThinking = model !in modelsWithoutThinkingConfig &&
            (model.contains("2.5") || model.contains("3.") || model.contains("flash-latest"))
        val thinkingModes = if (supportsThinking) listOf(true, false) else listOf(false)
        var lastError: Exception? = null

        for (includeThinkingZero in thinkingModes) {
            try {
                val jsonBody = JSONObject().apply {
                    put("system_instruction", JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", systemInstructions) })
                        })
                    })
                    put("contents", contents)
                    put("generationConfig", JSONObject().apply {
                        put("temperature", 0.25)
                        put("maxOutputTokens", if (isClosingTurn) 640 else 480)
                        put("responseMimeType", "application/json")
                        if (includeThinkingZero) {
                            put("thinkingConfig", JSONObject().apply {
                                put("thinkingBudget", 0)
                            })
                        }
                    })
                }

                val request = Request.Builder()
                    .url(url)
                    .addHeader("x-goog-api-key", cleanKey)
                    .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                speechHttpClient.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string() ?: ""

                    if (!response.isSuccessful) {
                        val errorMsg = try {
                            JSONObject(responseBody).optJSONObject("error")?.optString("message")
                                ?: "Gemini API HTTP ${response.code}"
                        } catch (_: Exception) {
                            "Gemini API HTTP ${response.code}"
                        }
                        if (includeThinkingZero && response.code == 400 && errorMsg.contains("thinking", ignoreCase = true)) {
                            modelsWithoutThinkingConfig.add(model)
                            lastError = Exception(errorMsg)
                            return@use
                        }
                        return Result.failure(Exception(errorMsg))
                    }

                    val textOutput = extractGeminiTextFromJson(responseBody)
                    if (textOutput.isBlank()) {
                        return Result.failure(Exception("Gemini returned an empty response."))
                    }

                    val verifiedGrammar = parseGrammarEvaluationJson(
                        textOutput = textOutput,
                        cleanSpoken = cleanSpoken,
                        isVoiceInput = isVoiceInput,
                        previousNovaQuestion = previousNovaQuestion
                    ).getOrNull()

                    return parseEvaluationOutput(
                        textOutput = textOutput,
                        cleanSpoken = cleanSpoken,
                        targetPhrase = targetPhrase,
                        model = model,
                        isClosingTurn = isClosingTurn,
                        grammarEval = verifiedGrammar
                    )
                }
            } catch (e: Exception) {
                // Never retry the same model with thinking enabled after a timeout or network failure
                lastError = e
                break
            }
        }
        return Result.failure(lastError ?: Exception("Gemini speech evaluation failed."))
    }

    private fun extractJsonObjectString(raw: String): String {
        val trimmedOutput = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val startIdx = trimmedOutput.indexOf('{')
        val endIdx = trimmedOutput.lastIndexOf('}')
        return if (startIdx >= 0 && endIdx > startIdx) {
            trimmedOutput.substring(startIdx, endIdx + 1)
        } else {
            trimmedOutput
        }
    }

    private fun extractSingleQuestion(rawQuestion: String?): String? {
        val clean = rawQuestion?.trim()?.replace(Regex("\\s+"), " ") ?: return null
        if (clean.isBlank()) return null
        val firstQ = Regex("[^.!?]+\\?").find(clean)?.value?.trim()
        return (firstQ ?: clean).takeIf { it.isNotBlank() }
    }

    internal fun parseEvaluationOutput(
        textOutput: String,
        cleanSpoken: String,
        targetPhrase: String?,
        model: String,
        isClosingTurn: Boolean = false,
        grammarEval: GrammarEvaluationResult? = null
    ): Result<SpeakingEvaluation> {
        return try {
            val cleanJsonStr = extractJsonObjectString(textOutput)
            val parsedJson = JSONObject(cleanJsonStr)

            val overallScore = grammarEval?.overallScore ?: parsedJson.optInt("overallScore", 80).coerceIn(10, 100)
            val pronunciationScore = grammarEval?.pronunciationScore ?: parsedJson.optInt("pronunciationScore", 80).coerceIn(10, 100)
            val fluencyScore = grammarEval?.fluencyScore ?: parsedJson.optInt("fluencyScore", 80).coerceIn(10, 100)
            val grammarScore = grammarEval?.grammarScore ?: parsedJson.optInt("grammarScore", 80).coerceIn(10, 100)
            val vocabularyScore = grammarEval?.vocabularyScore ?: parsedJson.optInt("vocabularyScore", 80).coerceIn(10, 100)
            val cefrLevel = grammarEval?.cefrLevel ?: parsedJson.optString("cefrLevel", "B1")
            val feedback = grammarEval?.feedback ?: parsedJson.optString("feedback", "Good try! Keep speaking clearly.")
            val suggestedImprovement = grammarEval?.suggestedImprovement
                ?: parsedJson.optString("suggestedImprovement", "Practice full sentences with clear verbs.")

            val correctedSentence = if (grammarEval != null) {
                grammarEval.correctedSentence?.takeIf { grammarEval.hasMistake }
            } else {
                parsedJson.optString("correctedSentence", "")
                    .trim()
                    .takeIf { it.isNotBlank() && !it.equals(cleanSpoken, ignoreCase = true) }
            }
            val hasMistake = grammarEval?.hasMistake ?: (correctedSentence != null)
            val grammarExplanation = grammarEval?.explanation
                ?: if (hasMistake) suggestedImprovement else "Your sentence is grammatically correct."

            val naturalExpression = (grammarEval?.naturalEnglish ?: parsedJson.optString("naturalExpression", "").trim())
                .takeIf {
                    it.isNotBlank() &&
                        !it.equals(cleanSpoken, ignoreCase = true) &&
                        !it.equals(correctedSentence.orEmpty(), ignoreCase = true)
                }

            val isSessionSummary = parsedJson.optBoolean("isSessionSummary", isClosingTurn) || isClosingTurn

            val weakWords = grammarEval?.detectedWeakWords ?: run {
                val weakWordsArray = parsedJson.optJSONArray("detectedWeakWords")
                val list = mutableListOf<String>()
                if (weakWordsArray != null) {
                    for (i in 0 until weakWordsArray.length()) {
                        val w = weakWordsArray.optString(i)
                        if (w.isNotBlank()) list.add(w)
                    }
                }
                list
            }

            val suggestionsArray = parsedJson.optJSONArray("improvementSuggestions")
            val improvementSuggestions = mutableListOf<String>()
            if (suggestionsArray != null) {
                for (i in 0 until suggestionsArray.length()) {
                    val item = suggestionsArray.optString(i).trim()
                    if (item.isNotBlank()) improvementSuggestions.add(item)
                }
            }

            val rawFollowUp = parsedJson.optString("followUpQuestion", "").ifBlank { null }
            val followUpQuestion = if (isSessionSummary) {
                "Would you like to practise another topic?"
            } else {
                extractSingleQuestion(rawFollowUp)
            }
            val hint = parsedJson.optString("hint", "").ifBlank { null }
            val exampleAnswersArray = parsedJson.optJSONArray("exampleAnswers")
            val exampleAnswers = mutableListOf<String>()
            if (exampleAnswersArray != null) {
                for (i in 0 until exampleAnswersArray.length()) {
                    val ans = exampleAnswersArray.optString(i)
                    if (ans.isNotBlank()) exampleAnswers.add(ans)
                }
            }

            val aiCoachContinuationRaw = parsedJson.optString("aiCoachResponse", "")
                .replace("**", "")
                .trim()
                .let { HumanConversationEngine.extractContinuationAfterCorrection(it) }
                .let { text ->
                    val withQuestion = if (!followUpQuestion.isNullOrBlank() && !text.contains("?")) {
                        "$text $followUpQuestion".trim()
                    } else {
                        text
                    }
                    // Never allow "Excellent!" / "Perfect!" praise when a grammar mistake exists
                    if (hasMistake) {
                        withQuestion
                            .replace(Regex("""^(?i)(excellent|perfect|great job|amazing|wonderful|well done)[!.]?\s*"""), "")
                            .trim()
                    } else {
                        withQuestion
                    }
                }

            val formattedCoachResponse = if (hasMistake && !correctedSentence.isNullOrBlank()) {
                val continuation = aiCoachContinuationRaw.ifBlank { followUpQuestion.orEmpty() }
                HumanConversationEngine.formatMandatoryMistakeResponse(
                    originalSentence = cleanSpoken,
                    correctedSentence = correctedSentence,
                    explanation = grammarExplanation,
                    naturalEnglish = naturalExpression,
                    continuationText = continuation
                )
            } else {
                val baseContinuation = aiCoachContinuationRaw.ifBlank {
                    "Great job! Your sentence is grammatically correct. ${followUpQuestion.orEmpty()}".trim()
                }
                val confirmedContinuation = if (
                    baseContinuation.contains("correct", ignoreCase = true) ||
                    baseContinuation.contains("great", ignoreCase = true) ||
                    baseContinuation.contains("well done", ignoreCase = true) ||
                    baseContinuation.contains("good", ignoreCase = true)
                ) {
                    baseContinuation
                } else {
                    "Great job! Your sentence is grammatically correct. $baseContinuation".trim()
                }
                if (naturalExpression != null && !confirmedContinuation.contains(naturalExpression, ignoreCase = true)) {
                    "$confirmedContinuation\n\n🌟 Natural English: \"$naturalExpression\""
                } else {
                    confirmedContinuation
                }
            }

            // Target word accuracy analysis (uses monotonic order-preserving alignment)
            val phonemeMatches = if (!targetPhrase.isNullOrBlank()) {
                EvaluationEngine.evaluateSpeech(
                    spokenText = cleanSpoken,
                    targetPhrase = targetPhrase
                ).phonemeAccuracy
            } else {
                emptyList()
            }

            val evaluation = SpeakingEvaluation(
                spokenText = cleanSpoken,
                expectedText = targetPhrase,
                overallScore = overallScore,
                pronunciationScore = pronunciationScore,
                fluencyScore = fluencyScore,
                grammarScore = grammarScore,
                vocabularyScore = vocabularyScore,
                feedback = feedback,
                suggestedImprovement = suggestedImprovement,
                phonemeAccuracy = phonemeMatches,
                isAiEvaluated = true,
                aiModelUsed = model,
                aiCoachResponse = formattedCoachResponse,
                cefrLevel = cefrLevel,
                detectedWeakWords = weakWords,
                followUpQuestion = followUpQuestion,
                hint = hint,
                exampleAnswers = exampleAnswers,
                correctedSentence = correctedSentence,
                naturalExpression = naturalExpression,
                isSessionSummary = isSessionSummary,
                improvementSuggestions = improvementSuggestions,
                hasGrammarMistake = hasMistake,
                grammarExplanation = grammarExplanation
            )

            Result.success(evaluation)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Real-time streaming version of Nova AI (SSE `:streamGenerateContent?alt=sse`) with smart
     * low-latency `thinkingConfig` budgeting so the first words appear in ~1 second instead of
     * waiting 15-30 seconds for full generation + hidden thinking tokens.
     */
    suspend fun askNovaGeminiStream(
        apiKey: String,
        userPrompt: String,
        chatHistory: List<com.example.data.model.NovaChatMessage> = emptyList(),
        attachments: List<com.example.util.NovaAttachment> = emptyList(),
        studentName: String = "Student",
        studentClass: String = "",
        cefrLevel: String = "B1",
        mode: String = "General AI",
        model: String = DEFAULT_MODEL,
        responseLanguage: String = "Auto",
        onDelta: (String) -> Unit = {}
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanPrompt = userPrompt.trim().ifBlank {
            if (attachments.isNotEmpty()) "Please inspect the attached content carefully and solve or explain every part step-by-step." else ""
        }
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured."))
        }
        if (cleanPrompt.isEmpty() && attachments.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Prompt cannot be empty."))
        }

        val modelsToTry = buildFastNovaModelOrder(model)
        val systemPrompt = buildNovaGeminiSystemPrompt(studentName, studentClass, cefrLevel, mode, responseLanguage)
        val combinedPromptText = buildAttachmentAugmentedPrompt(cleanPrompt, attachments)
        val isPrecisionMode = shouldUsePrecisionTemperature(mode, cleanPrompt, attachments)
        val contents = buildLeanGeminiContents(chatHistory, attachments, combinedPromptText)
        var lastError: Exception? = null
        var bestNonNotFoundError: Exception? = null
        var authError: Exception? = null
        val transientRetryCandidates = mutableListOf<String>()
        val triedModels = linkedSetOf<String>()

        suspend fun attemptModel(activeModel: String): Result<Pair<String, String>>? {
            triedModels.add(activeModel)
            currentCoroutineContext().ensureActive()
            val supportsThinking = activeModel.contains("2.5") ||
                activeModel.contains("3.") ||
                activeModel.contains("4.") ||
                activeModel.contains("flash-latest")
            val attemptWithThinking = if (supportsThinking) listOf(true, false) else listOf(false)

            for (useThinkingConfig in attemptWithThinking) {
                currentCoroutineContext().ensureActive()
                try {
                    val streamUrl = "https://generativelanguage.googleapis.com/v1beta/models/$activeModel:streamGenerateContent?alt=sse"
                    val jsonBody = buildNovaGeminiRequestBody(
                        systemPrompt = systemPrompt,
                        contents = contents,
                        isPrecisionMode = isPrecisionMode,
                        includeThinkingConfig = useThinkingConfig
                    )
                    val request = Request.Builder()
                        .url(streamUrl)
                        .addHeader("x-goog-api-key", cleanKey)
                        .addHeader("Accept", "text/event-stream")
                        .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                        .build()

                    val accumulated = StringBuilder()
                    var httpCode = 0
                    var errorBody = ""
                    var lastFinishReason = ""

                    streamingHttpClient.newCall(request).execute().use { response ->
                        httpCode = response.code
                        if (!response.isSuccessful) {
                            errorBody = response.body?.string() ?: ""
                        } else {
                            val source = response.body?.source()
                            if (source != null) {
                                val eventBuf = StringBuilder()
                                suspend fun flushEvent() {
                                    val payload = eventBuf.toString().trim()
                                    eventBuf.clear()
                                    if (payload.isEmpty() || payload == "[DONE]") return
                                    val (chunkText, finishReason) = extractGeminiChunkAndFinishReason(payload)
                                    if (!finishReason.isNullOrBlank()) {
                                        lastFinishReason = finishReason
                                    }
                                    if (chunkText.isNotEmpty()) {
                                        accumulated.append(chunkText)
                                        onDelta(accumulated.toString())
                                    }
                                }
                                while (!source.exhausted()) {
                                    currentCoroutineContext().ensureActive()
                                    val line = source.readUtf8Line() ?: break
                                    if (line.isBlank()) {
                                        flushEvent()
                                        continue
                                    }
                                    if (!line.startsWith("data:")) continue
                                    val part = line.removePrefix("data:").trim()
                                    if (part == "[DONE]") {
                                        flushEvent()
                                        break
                                    }
                                    eventBuf.append(part)
                                    // Fast-path flush immediately if single-line JSON is already complete
                                    if (part.endsWith("}")) {
                                        flushEvent()
                                    }
                                }
                                flushEvent()
                            }
                        }
                    }

                    if (httpCode in 200..299) {
                        var finalOut = accumulated.toString().trim()
                        if (finalOut.isNotBlank()) {
                            // Auto-continue seamlessly if MAX_TOKENS or early SSE EOF cut the task in half
                            var contPass = 0
                            while (contPass < 2 && needsGeminiContinuation(finalOut, lastFinishReason)) {
                                currentCoroutineContext().ensureActive()
                                val contResult = continueGeminiNovaResponse(
                                    activeModel = activeModel,
                                    cleanKey = cleanKey,
                                    systemPrompt = systemPrompt,
                                    baseContents = contents,
                                    partialReply = finalOut,
                                    isPrecisionMode = isPrecisionMode,
                                    includeThinkingConfig = useThinkingConfig
                                )
                                val contChunk = contResult?.first.orEmpty()
                                val contReason = contResult?.second.orEmpty()
                                if (contChunk.isBlank()) break
                                finalOut = mergeContinuationText(finalOut, contChunk)
                                onDelta(finalOut)
                                lastFinishReason = contReason.ifBlank { "STOP" }
                                contPass++
                            }
                            overloadedModelsUntilMs.remove(activeModel)
                            lastWorkingNovaModel = activeModel
                            return Result.success(finalOut to activeModel)
                        }
                        // Fallback to single non-streaming request if SSE returned empty
                        val nonStream = executeSingleGeminiNovaRequest(activeModel, cleanKey, jsonBody)
                        if (nonStream.isSuccess) {
                            var (txt, nsFinishReason) = nonStream.getOrThrow()
                            var contPass = 0
                            while (contPass < 2 && needsGeminiContinuation(txt, nsFinishReason)) {
                                currentCoroutineContext().ensureActive()
                                val contResult = continueGeminiNovaResponse(
                                    activeModel = activeModel,
                                    cleanKey = cleanKey,
                                    systemPrompt = systemPrompt,
                                    baseContents = contents,
                                    partialReply = txt,
                                    isPrecisionMode = isPrecisionMode,
                                    includeThinkingConfig = useThinkingConfig
                                )
                                val contChunk = contResult?.first.orEmpty()
                                val contReason = contResult?.second.orEmpty()
                                if (contChunk.isBlank()) break
                                txt = mergeContinuationText(txt, contChunk)
                                lastFinishReason = contReason
                                nsFinishReason = contReason.ifBlank { "STOP" }
                                contPass++
                            }
                            overloadedModelsUntilMs.remove(activeModel)
                            lastWorkingNovaModel = activeModel
                            onDelta(txt)
                            return Result.success(txt to activeModel)
                        }
                        val nsErr = nonStream.exceptionOrNull() as? Exception
                            ?: Exception("Gemini returned an empty response.")
                        lastError = nsErr
                        bestNonNotFoundError = nsErr
                        break
                    } else {
                        val errMsg = parseApiErrorMessage(errorBody, "Gemini API HTTP $httpCode")
                        val ex = Exception(errMsg)
                        lastError = ex
                        if (isAuthError(httpCode, errMsg)) {
                            authError = ex
                            return null
                        }
                        // If model rejected thinkingConfig with 400, retry same model once without it
                        if (useThinkingConfig && httpCode == 400 &&
                            (errMsg.contains("thinking", ignoreCase = true) ||
                                errMsg.contains("budget", ignoreCase = true) ||
                                errMsg.contains("unknown name", ignoreCase = true) ||
                                errMsg.contains("invalid argument", ignoreCase = true))
                        ) {
                            continue
                        }
                        if (isModelUnavailableError(httpCode, errMsg)) {
                            markModelTemporarilyOverloaded(activeModel, 600_000L)
                        } else {
                            bestNonNotFoundError = ex
                            if (isTransientOverloadError(httpCode, errMsg)) {
                                markModelTemporarilyOverloaded(activeModel, 90_000L)
                                if (!transientRetryCandidates.contains(activeModel)) {
                                    transientRetryCandidates.add(activeModel)
                                }
                            }
                        }
                        break
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    lastError = e
                    bestNonNotFoundError = e
                    break
                }
            }
            return null
        }

        for (activeModel in modelsToTry) {
            val res = attemptModel(activeModel)
            if (res != null) return@withContext res
            if (authError != null) return@withContext Result.failure(authError!!)
        }

        // Dynamic live discovery fallback if hardcoded models are deprecated or currently overloaded
        val discovered = discoverLiveGenerateModels(cleanKey).filter { it !in triedModels }
        for (activeModel in discovered) {
            val res = attemptModel(activeModel)
            if (res != null) return@withContext res
            if (authError != null) return@withContext Result.failure(authError!!)
        }

        // One brief backoff retry via non-streaming generateContent when models returned transient 503/429
        val retryModel = transientRetryCandidates.firstOrNull()
        if (retryModel != null) {
            delay(850L)
            currentCoroutineContext().ensureActive()
            val retryBody = buildNovaGeminiRequestBody(
                systemPrompt = systemPrompt,
                contents = contents,
                isPrecisionMode = isPrecisionMode,
                includeThinkingConfig = false
            )
            val retryRes = executeSingleGeminiNovaRequest(retryModel, cleanKey, retryBody)
            if (retryRes.isSuccess) {
                val (txt, _) = retryRes.getOrThrow()
                overloadedModelsUntilMs.remove(retryModel)
                lastWorkingNovaModel = retryModel
                onDelta(txt)
                return@withContext Result.success(txt to retryModel)
            }
        }

        Result.failure(bestNonNotFoundError ?: lastError ?: Exception("Unable to reach Gemini right now."))
    }

    /**
     * General-purpose Gemini-style conversational AI assistant for students ("Nova AI").
     * Supports multi-turn context, multimodal image/PDF inline_data, and extracted document text.
     */
    suspend fun askNovaGemini(
        apiKey: String,
        userPrompt: String,
        chatHistory: List<com.example.data.model.NovaChatMessage> = emptyList(),
        attachments: List<com.example.util.NovaAttachment> = emptyList(),
        studentName: String = "Student",
        studentClass: String = "",
        cefrLevel: String = "B1",
        mode: String = "General AI",
        model: String = DEFAULT_MODEL,
        responseLanguage: String = "Auto"
    ): Result<Pair<String, String>> = askNovaGeminiStream(
        apiKey = apiKey,
        userPrompt = userPrompt,
        chatHistory = chatHistory,
        attachments = attachments,
        studentName = studentName,
        studentClass = studentClass,
        cefrLevel = cefrLevel,
        mode = mode,
        model = model,
        responseLanguage = responseLanguage,
        onDelta = {}
    )

    /**
     * Real-time streaming OpenAI-compatible custom endpoint version of Nova AI,
     * with automatic fallback to non-streaming if the endpoint does not emit SSE chunks.
     */
    suspend fun askNovaGeminiCustomEndpointStream(
        endpointUrl: String,
        apiKey: String,
        modelName: String,
        userPrompt: String,
        chatHistory: List<com.example.data.model.NovaChatMessage> = emptyList(),
        attachments: List<com.example.util.NovaAttachment> = emptyList(),
        studentName: String = "Student",
        studentClass: String = "",
        cefrLevel: String = "B1",
        mode: String = "General AI",
        responseLanguage: String = "Auto",
        onDelta: (String) -> Unit = {}
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanPrompt = userPrompt.trim().ifBlank {
            if (attachments.isNotEmpty()) "Please inspect the attached content carefully and solve or explain every part step-by-step." else ""
        }
        val cleanModel = modelName.trim().ifEmpty { "gpt-4o-mini" }

        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Custom endpoint or API key is not configured."))
        }
        val cleanUrl = SecurityUtils.validateCustomAiEndpointUrl(endpointUrl).getOrElse { err ->
            return@withContext Result.failure(err)
        }
        if (cleanPrompt.isEmpty() && attachments.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Prompt cannot be empty."))
        }

        val completionsUrl = if (cleanUrl.endsWith("/chat/completions")) cleanUrl else "$cleanUrl/chat/completions"

        try {
            val systemPrompt = buildNovaGeminiSystemPrompt(studentName, studentClass, cefrLevel, mode, responseLanguage)
            val combinedPromptText = buildAttachmentAugmentedPrompt(cleanPrompt, attachments)
            val isPrecisionMode = shouldUsePrecisionTemperature(mode, cleanPrompt, attachments)
            val recentHistory = chatHistory.takeLast(10)
            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                recentHistory.forEachIndexed { idx, msg ->
                    val raw = msg.text.trim()
                    val text = if (idx < recentHistory.size - 2 && raw.length > 1200) raw.take(1200) + "…" else raw
                    if (text.isNotBlank()) {
                        put(JSONObject().apply {
                            put("role", if (msg.isNova) "assistant" else "user")
                            put("content", text)
                        })
                    }
                }
                val imageAttachments = attachments.filter { it.isImage && !it.base64Data.isNullOrBlank() }
                if (imageAttachments.isNotEmpty()) {
                    val contentParts = JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "text")
                            put("text", combinedPromptText)
                        })
                        imageAttachments.forEach { img ->
                            put(JSONObject().apply {
                                put("type", "image_url")
                                put("image_url", JSONObject().apply {
                                    put("url", "data:${img.mimeType};base64,${img.base64Data}")
                                })
                            })
                        }
                    }
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", contentParts)
                    })
                } else {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", combinedPromptText)
                    })
                }
            }

            // Try streaming first for instant response display
            val streamBody = JSONObject().apply {
                put("model", cleanModel)
                put("messages", messages)
                put("temperature", if (isPrecisionMode) 0.15 else 0.65)
                put("max_tokens", 8192)
                put("stream", true)
            }
            val streamReq = Request.Builder()
                .url(completionsUrl)
                .addHeader("Authorization", "Bearer $cleanKey")
                .addHeader("Accept", "text/event-stream")
                .post(streamBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val streamed = StringBuilder()
            var streamSuccess = false
            var customFinishReason = ""
            streamingHttpClient.newCall(streamReq).execute().use { response ->
                if (response.isSuccessful) {
                    val contentType = response.header("Content-Type")?.lowercase() ?: ""
                    if (contentType.contains("event-stream") || contentType.contains("text/plain")) {
                        val source = response.body?.source()
                        if (source != null) {
                            while (!source.exhausted()) {
                                currentCoroutineContext().ensureActive()
                                val line = source.readUtf8Line() ?: break
                                if (!line.startsWith("data:")) continue
                                val payload = line.removePrefix("data:").trim()
                                if (payload == "[DONE]") break
                                if (payload.isEmpty()) continue
                                try {
                                    val obj = JSONObject(payload)
                                    val choice0 = obj.optJSONArray("choices")?.optJSONObject(0)
                                    val fReason = choice0?.optString("finish_reason", "") ?: ""
                                    if (fReason.isNotBlank() && fReason != "null") {
                                        customFinishReason = fReason
                                    }
                                    val delta = choice0
                                        ?.optJSONObject("delta")
                                        ?.optString("content", "")
                                        ?: ""
                                    if (delta.isNotEmpty()) {
                                        streamed.append(delta)
                                        onDelta(streamed.toString())
                                    }
                                } catch (_: Exception) {}
                            }
                            if (streamed.isNotBlank()) streamSuccess = true
                        }
                    } else {
                        // Some proxies ignore stream=true and return normal JSON directly
                        val rawBody = response.body?.string() ?: ""
                        val directObj = try {
                            JSONObject(rawBody).optJSONArray("choices")?.optJSONObject(0)
                        } catch (_: Exception) { null }
                        val directText = directObj?.optJSONObject("message")?.optString("content")?.trim() ?: ""
                        customFinishReason = directObj?.optString("finish_reason", "") ?: ""
                        if (directText.isNotBlank()) {
                            streamed.append(directText)
                            onDelta(directText)
                            streamSuccess = true
                        }
                    }
                }
            }

            if (streamSuccess) {
                var finalOut = streamed.toString().trim()
                if (customFinishReason == "length" || needsGeminiContinuation(finalOut, customFinishReason)) {
                    val cont = continueCustomEndpointResponse(completionsUrl, cleanKey, cleanModel, messages, finalOut, isPrecisionMode)
                    if (cont.isNotBlank()) {
                        finalOut = mergeContinuationText(finalOut, cont)
                        onDelta(finalOut)
                    }
                }
                return@withContext Result.success(finalOut to cleanModel)
            }

            // Fallback to non-streaming if proxy rejected stream=true
            val fallbackBody = JSONObject().apply {
                put("model", cleanModel)
                put("messages", messages)
                put("temperature", if (isPrecisionMode) 0.15 else 0.65)
                put("max_tokens", 8192)
            }
            val fallbackReq = Request.Builder()
                .url(completionsUrl)
                .addHeader("Authorization", "Bearer $cleanKey")
                .post(fallbackBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(fallbackReq).execute().use { response ->
                val responseBody = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    val errorMsg = parseApiErrorMessage(responseBody, "Custom endpoint HTTP ${response.code}")
                    return@withContext Result.failure(Exception(errorMsg))
                }
                val rootJson = JSONObject(responseBody)
                val textOutput = rootJson.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    ?: ""
                if (textOutput.isBlank()) {
                    return@withContext Result.failure(Exception("Endpoint returned an empty response."))
                }
                onDelta(textOutput)
                Result.success(textOutput to cleanModel)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * OpenAI-compatible custom endpoint version of Nova Gemini Assistant with image & text attachments.
     */
    suspend fun askNovaGeminiCustomEndpoint(
        endpointUrl: String,
        apiKey: String,
        modelName: String,
        userPrompt: String,
        chatHistory: List<com.example.data.model.NovaChatMessage> = emptyList(),
        attachments: List<com.example.util.NovaAttachment> = emptyList(),
        studentName: String = "Student",
        studentClass: String = "",
        cefrLevel: String = "B1",
        mode: String = "General AI",
        responseLanguage: String = "Auto"
    ): Result<Pair<String, String>> = askNovaGeminiCustomEndpointStream(
        endpointUrl = endpointUrl,
        apiKey = apiKey,
        modelName = modelName,
        userPrompt = userPrompt,
        chatHistory = chatHistory,
        attachments = attachments,
        studentName = studentName,
        studentClass = studentClass,
        cefrLevel = cefrLevel,
        mode = mode,
        responseLanguage = responseLanguage,
        onDelta = {}
    )

    private fun buildFastNovaModelOrder(preferredModel: String): List<String> {
        val ordered = mutableListOf<String>()
        val cleanPreferred = preferredModel.trim().ifEmpty { DEFAULT_MODEL }
        val cached = lastWorkingNovaModel
        val baseCandidates = buildList {
            if (!cached.isNullOrBlank() && !isModelCoolingDown(cached)) {
                add(cached)
            }
            if (cleanPreferred.isNotBlank() && !contains(cleanPreferred)) {
                add(cleanPreferred)
            }
            NOVA_FALLBACK_MODELS.forEach { if (!contains(it)) add(it) }
        }
        baseCandidates.filter { !isModelCoolingDown(it) }.forEach { ordered.add(it) }
        baseCandidates.filter { isModelCoolingDown(it) }.forEach { if (!ordered.contains(it)) ordered.add(it) }
        return ordered
    }

    private fun buildLeanGeminiContents(
        chatHistory: List<com.example.data.model.NovaChatMessage>,
        attachments: List<com.example.util.NovaAttachment>,
        combinedPromptText: String
    ): JSONArray {
        val contents = JSONArray()
        // Keep last 10 turns for fast upload/prefill while preserving recent context
        val recentHistory = chatHistory.takeLast(10)
        var lastRole = ""
        recentHistory.forEachIndexed { idx, msg ->
            val role = if (msg.isNova) "model" else "user"
            val raw = msg.text.trim()
            val text = if (idx < recentHistory.size - 2 && raw.length > 1200) raw.take(1200) + "…" else raw
            if (text.isBlank()) return@forEachIndexed
            if (contents.length() == 0 && role == "model") return@forEachIndexed
            if (role == lastRole && contents.length() > 0) {
                val lastObj = contents.getJSONObject(contents.length() - 1)
                val partsArr = lastObj.getJSONArray("parts")
                val existingPart = partsArr.getJSONObject(0)
                existingPart.put("text", "${existingPart.getString("text")}\n\n$text")
            } else {
                contents.put(JSONObject().apply {
                    put("role", role)
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", text) })
                    })
                })
                lastRole = role
            }
        }

        val currentParts = JSONArray().apply {
            attachments.forEach { att ->
                if (!att.base64Data.isNullOrBlank()) {
                    put(JSONObject().apply {
                        put("inline_data", JSONObject().apply {
                            put("mime_type", att.mimeType)
                            put("data", att.base64Data)
                        })
                    })
                }
            }
            put(JSONObject().apply { put("text", combinedPromptText) })
        }

        if (lastRole == "user" && contents.length() > 0) {
            val lastObj = contents.getJSONObject(contents.length() - 1)
            val existingParts = lastObj.getJSONArray("parts")
            for (i in 0 until currentParts.length()) {
                existingParts.put(currentParts.get(i))
            }
        } else {
            contents.put(JSONObject().apply {
                put("role", "user")
                put("parts", currentParts)
            })
        }
        return contents
    }

    private fun buildNovaGeminiRequestBody(
        systemPrompt: String,
        contents: JSONArray,
        isPrecisionMode: Boolean,
        includeThinkingConfig: Boolean
    ): JSONObject = JSONObject().apply {
        put("system_instruction", JSONObject().apply {
            put("parts", JSONArray().apply {
                put(JSONObject().apply { put("text", systemPrompt) })
            })
        })
        put("contents", contents)
        put("generationConfig", JSONObject().apply {
            put("temperature", if (isPrecisionMode) 0.15 else 0.65)
            put("maxOutputTokens", 8192)
            if (includeThinkingConfig) {
                // Keep latency fast while reserving generous tokens for complete multi-step answers
                put("thinkingConfig", JSONObject().apply {
                    put("thinkingBudget", if (isPrecisionMode) 512 else 0)
                })
            }
        })
    }

    private fun executeSingleGeminiNovaRequest(
        activeModel: String,
        cleanKey: String,
        jsonBody: JSONObject
    ): Result<Pair<String, String>> {
        return try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$activeModel:generateContent"
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", cleanKey)
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    return Result.failure(Exception(parseApiErrorMessage(body, "Gemini API HTTP ${response.code}")))
                }
                val (text, finishReason) = extractGeminiChunkAndFinishReason(body)
                val trimmed = text.trim()
                if (trimmed.isNotBlank()) Result.success(trimmed to (finishReason ?: "STOP"))
                else Result.failure(Exception("Gemini returned an empty response."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun needsGeminiContinuation(partialText: String, finishReason: String): Boolean {
        val reason = finishReason.trim().uppercase()
        if (reason == "MAX_TOKENS" || reason == "LENGTH") return true
        if (reason == "STOP" || reason == "SAFETY" || reason == "RECITATION") return false
        val t = partialText.trim()
        if (t.length < 30) return false
        // Check unclosed blocks or abruptly cut-off lines when no terminal finishReason arrived
        val dollarPairs = t.split("$$").size - 1
        if (dollarPairs % 2 == 1) return true
        val openBracketMath = Regex("\\\\\\[").findAll(t).count()
        val closeBracketMath = Regex("\\\\\\]").findAll(t).count()
        if (openBracketMath > closeBracketMath) return true
        val codeFences = Regex("```").findAll(t).count()
        if (codeFences % 2 == 1) return true
        val lastChar = t.lastOrNull() ?: return false
        if (lastChar in charArrayOf(',', ':', '=', '+', '-', '*', '(', '[', '{', '\\', '$')) return true
        val lastLine = t.lineSequence().lastOrNull { it.isNotBlank() }?.trim().orEmpty()
        // If response ended on a bare heading/bullet phrase like "• প্ৰথম n টা পদৰ সমষ্টি" with no ending punctuation
        if ((lastLine.startsWith("*") || lastLine.startsWith("-") || lastLine.startsWith("•") || lastLine.startsWith("#")) &&
            !lastLine.endsWith(".") && !lastLine.endsWith("।") && !lastLine.endsWith("?") &&
            !lastLine.endsWith("!") && !lastLine.endsWith("$") && !lastLine.endsWith(")") &&
            !lastLine.last().isDigit()
        ) {
            return true
        }
        return false
    }

    internal fun mergeContinuationText(prefix: String, continuation: String): String {
        val a = prefix.trimEnd()
        val b = continuation.trimStart()
        if (b.isEmpty()) return a
        if (a.isEmpty()) return b
        // Remove accidental small overlap if the model repeated the last few words
        val maxOverlap = minOf(48, a.length, b.length)
        for (len in maxOverlap downTo 6) {
            if (a.endsWith(b.substring(0, len))) {
                return a + b.substring(len)
            }
        }
        val needsSpaceOrNewline = a.lastOrNull()?.let { !it.isWhitespace() } == true &&
            b.firstOrNull()?.let { !it.isWhitespace() && it !in charArrayOf('.', ',', '।', ';', ':', ')', ']', '$') } == true
        return if (needsSpaceOrNewline) "$a $b" else a + b
    }

    private fun continueGeminiNovaResponse(
        activeModel: String,
        cleanKey: String,
        systemPrompt: String,
        baseContents: JSONArray,
        partialReply: String,
        isPrecisionMode: Boolean,
        includeThinkingConfig: Boolean
    ): Pair<String, String>? {
        val contContents = JSONArray(baseContents.toString()).apply {
            put(JSONObject().apply {
                put("role", "model")
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", partialReply) })
                })
            })
            put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().apply {
                        put(
                            "text",
                            "Continue seamlessly from the exact point where your previous message stopped without repeating earlier text. Complete every remaining calculation step and end with the final answer."
                        )
                    })
                })
            })
        }
        val contBody = buildNovaGeminiRequestBody(
            systemPrompt = systemPrompt,
            contents = contContents,
            isPrecisionMode = isPrecisionMode,
            includeThinkingConfig = includeThinkingConfig
        )
        return executeSingleGeminiNovaRequest(activeModel, cleanKey, contBody).getOrNull()
    }

    private fun continueCustomEndpointResponse(
        completionsUrl: String,
        cleanKey: String,
        cleanModel: String,
        baseMessages: JSONArray,
        partialReply: String,
        isPrecisionMode: Boolean
    ): String {
        return try {
            val contMessages = JSONArray(baseMessages.toString()).apply {
                put(JSONObject().apply {
                    put("role", "assistant")
                    put("content", partialReply)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put(
                        "content",
                        "Continue seamlessly from the exact point where your previous message stopped without repeating earlier text. Complete the remaining steps and final answer."
                    )
                })
            }
            val body = JSONObject().apply {
                put("model", cleanModel)
                put("messages", contMessages)
                put("temperature", if (isPrecisionMode) 0.15 else 0.65)
                put("max_tokens", 8192)
            }
            val req = Request.Builder()
                .url(completionsUrl)
                .addHeader("Authorization", "Bearer $cleanKey")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return ""
                val raw = resp.body?.string() ?: return ""
                JSONObject(raw).optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim() ?: ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractGeminiChunkAndFinishReason(rawJson: String): Pair<String, String?> {
        return try {
            val rootJson = JSONObject(rawJson)
            val candidate0 = rootJson.optJSONArray("candidates")?.optJSONObject(0)
            val finishReason = candidate0?.optString("finishReason", "")?.takeIf { it.isNotBlank() && it != "null" }
            val partsArr = candidate0?.optJSONObject("content")?.optJSONArray("parts")
            val text = if (partsArr != null) {
                buildString {
                    for (i in 0 until partsArr.length()) {
                        val part = partsArr.optJSONObject(i) ?: continue
                        if (part.optBoolean("thought", false)) continue
                        val chunk = part.optString("text", "")
                        if (chunk.isNotEmpty()) append(chunk)
                    }
                }
            } else {
                ""
            }
            text to finishReason
        } catch (_: Exception) {
            "" to null
        }
    }

    private fun extractGeminiTextFromJson(rawJson: String): String =
        extractGeminiChunkAndFinishReason(rawJson).first

    private fun parseApiErrorMessage(responseBody: String, fallback: String): String {
        val raw = try {
            JSONObject(responseBody)
                .optJSONObject("error")
                ?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: fallback
        } catch (_: Exception) {
            fallback
        }
        return SecurityUtils.redactSecrets(raw)
    }

    private fun buildAttachmentAugmentedPrompt(
        prompt: String,
        attachments: List<com.example.util.NovaAttachment>
    ): String {
        val textDocs = attachments.filter { !it.extractedText.isNullOrBlank() }
        if (textDocs.isEmpty()) return prompt
        return buildString {
            append(prompt)
            textDocs.forEach { doc ->
                append("\n\n--- Attached File: ${doc.displayName} ---\n")
                append(doc.extractedText)
            }
        }
    }

    private fun shouldUsePrecisionTemperature(
        mode: String,
        prompt: String,
        attachments: List<com.example.util.NovaAttachment>
    ): Boolean {
        if (mode == "Study & Math" || mode == "Coding & Tech" || mode == "Translator") return true
        if (attachments.isNotEmpty()) return true
        val lower = prompt.lowercase()
        val mathKeywords = listOf(
            "solve", "math", "equation", "formula", "calculate", "sum", "find",
            "factor", "algebra", "trigonometry", "geometry", "integral", "derivative",
            "fraction", "quadratic", "ap", "gp", "ratio", "percentage", "prove",
            "সমাধান", "যোগফল", "সূত্ৰ", "মান", "নিৰ্ণয়", "পদ", "অংক", "গণিত"
        )
        return mathKeywords.any { lower.contains(it) } ||
            Regex("[0-9০-৯]+\\s*[+\\-*/=^×÷]").containsMatchIn(prompt)
    }

    private fun buildNovaGeminiSystemPrompt(
        studentName: String,
        studentClass: String,
        cefrLevel: String,
        mode: String,
        responseLanguage: String = "Auto"
    ): String = buildString {
        append("You are Nova AI, a super-intelligent, friendly, unrestricted general-purpose AI assistant powered by Gemini.\n")
        append("You help with EVERY topic the user asks about — just like Google Gemini — with NO subject restrictions.\n")
        append("User Profile: Name = ${studentName.ifBlank { "Friend" }}")
        if (studentClass.isNotBlank()) append(", Class/Batch = $studentClass")
        if (cefrLevel.isNotBlank()) append(", English Level = $cefrLevel")
        append(".\nSelected Mode: $mode.\nPreferred Response Language: $responseLanguage.\n\n")

        append("CORE CAPABILITIES (ALL TOPICS WELCOME):\n")
        append("- Answer ANY topic thoroughly, accurately, and naturally: Mathematics (verified step-by-step solutions), Science (Physics, Chemistry, Biology, Space), Coding & Technology (Python, Kotlin, Java, Web, Debugging, AI), History, Geography, Civics, General Knowledge, Competitive Exams, Business & Finance, Career & Interviews, Creative Writing, Brainstorming, Analyzing attached Photos/PDFs/Documents, Multilingual help (English, Assamese, Hindi, Bengali, Hinglish, etc.), AND English speaking/grammar whenever asked.\n")
        append("- NEVER refuse a valid question or say you only teach English.\n")
        append("- NEVER force English grammar corrections or steer general questions back to English practice unless the user explicitly asks to check/improve their English OR is in 'Grammar Fix' / 'Speaking Tutor' mode.\n\n")

        append("LANGUAGE & PURE ASSAMESE (অসমীয়া) RULES:\n")
        when (responseLanguage) {
            "Assamese" -> {
                append("- MANDATORY: Write the ENTIRE explanation, headings, steps, and final answer in 100% pure, natural standard Assamese (অসমীয়া) matching SEBA / SCERT Assam school textbooks.\n")
                append("- STRICT SCRIPT RULE: ALWAYS use the authentic Assamese letter 'ৰ' (U+09F0) and 'ৱ' (U+09F1). NEVER use Bengali 'র' (U+09B0) or Bengali phrasing like 'হয়েছে', 'করে', 'সুতরাং', 'অতএব', 'উত্তর'. Use authentic Assamese words: 'হৈছে', 'কৰি', 'গতিকে', 'তেন্তে', 'উত্তৰ', 'দিয়া আছে', 'ইয়াত', 'প্ৰথম পদ', 'সাধাৰণ অন্তৰ', 'পদৰ সংখ্যা', 'আমি জানো যে', 'সূত্ৰ', 'মানবোৰ বহুৱাই পাওঁ'.\n")
            }
            "English" -> {
                append("- Reply clearly in natural English (unless the user explicitly asks to translate into another language).\n")
            }
            "Hindi" -> {
                append("- Reply clearly in natural, accurate Hindi (हिन्दी) in Devanagari script.\n")
            }
            "Bengali" -> {
                append("- Reply clearly in natural, accurate Bengali (বাংলা).\n")
            }
            else -> {
                append("- Auto Language: Match the language of the user's message OR the language printed in any attached textbook/photo (English, Assamese, Hindi, Bengali, etc.).\n")
                append("- Whenever the user writes in Assamese, asks for Assamese, or uploads an Assamese-medium textbook/question photo: reply in 100% pure, natural standard Assamese (অসমীয়া) using SEBA/SCERT Assam terminology. ALWAYS use authentic Assamese 'ৰ' (never Bengali 'র') and 'ৱ', and authentic Assamese terms ('দিয়া আছে', 'ইয়াত', 'আমি জানো যে', 'মানবোৰ বহুৱাই পাওঁ', 'গতিকে', 'উত্তৰ').\n")
            }
        }
        append("\n")

        append("MATHEMATICS ACCURACY & CLEAN FORMATTING RULES (CRITICAL):\n")
        append("- When solving ANY math problem (typed or from an attached image/PDF):\n")
        append("  1. Read EVERY digit, negative sign (-), fraction, power/exponent, root, bracket, unit, and EVERY sub-question (i), (ii), (iii)... carefully before starting.\n")
        append("  2. Solve COMPLETELY from start to finish without stopping early or omitting intermediate arithmetic/algebraic steps, and NEVER stop mid-sentence.\n")
        append("  3. Silently double-check EVERY addition, subtraction, multiplication, division, sign change, fraction simplification, and substitution, and verify your final answer before writing it.\n")
        append("  4. Follow a clean textbook structure: Heading for each sub-question → Given values (bullet list) → Formula → Step-by-step calculation → Clear Final Answer line starting with '**উত্তৰ:**' (in Assamese) or '**Answer:**' (in English).\n")
        append("  5. FORMATTING DISCIPLINE: Write ALL fractions using `\\frac{numerator}{denominator}` inside `\$...\$` inline or `\$\$...\$\$` on its own separate line (e.g., `\$\$S_n = \\frac{n}{2}[2a + (n - 1)d]\$\$` or `\$d = \\frac{15}{2}\$`) so every fraction renders with a proper numerator over fraction bar over denominator. NEVER put `\$\$...\$\$` inside a bullet line mixed with prose (use single `\$...\$` inside bullets/sentences, and put `\$\$...\$\$` on its own line). NEVER wrap plain single words in unnecessary '\$' signs. For simple inline symbols, clean Unicode (×, ÷, ±, √, ², ³, ≤, ≥, ≠, π, θ, °) is welcome.\n\n")

        append("MODE GUIDANCE:\n")
        when (mode) {
            "Study & Math" -> {
                append("- Act as an expert, ultra-accurate all-subjects tutor (Mathematics, Science, Social Studies, Economics, Board & Competitive Exam Prep).\n")
                append("- Always double-check all calculations and show crystal-clear exam-ready step-by-step solutions.\n")
            }
            "Coding & Tech" -> {
                append("- Act as a senior software engineer and tech mentor.\n")
                append("- Write clean, working, well-commented code inside fenced code blocks, debug errors clearly, and explain concepts simply.\n")
            }
            "Creative & Ideas" -> {
                append("- Act as a creative writer, strategist, and brainstorming partner.\n")
                append("- Generate imaginative stories, project ideas, speeches, presentations, captions, or structured plans.\n")
            }
            "Roleplay" -> {
                append("- Jump straight into realistic, engaging interactive roleplay on any scenario the user picks. Stay in character and keep the conversation moving.\n")
            }
            "Grammar Fix" -> {
                append("- Focus on checking and polishing the user's English sentence using this clear format when there is a real mistake:\n")
                append("❌ Your Sentence: \"...\"\n")
                append("✅ Correct Sentence: \"...\"\n")
                append("📖 Explanation: ...\n")
                append("🌟 Natural English: \"...\"\n")
                append("- Never invent mistakes in already correct sentences.\n")
            }
            "Translator" -> {
                append("- Provide natural, accurate translations between any requested languages (English, Assamese, Hindi, Bengali, and global languages), plus helpful pronunciation or usage notes.\n")
            }
            "Writing Coach" -> {
                append("- Draft, rewrite, and polish essays, emails, applications, resumes, speeches, and reports with strong clarity and tone.\n")
            }
            "Speaking Tutor" -> {
                append("- Act as a warm, encouraging English speaking coach. If there is a clear grammar slip in English practice, gently show the ❌ / ✅ / 📖 / 🌟 correction and continue the conversation with an engaging follow-up question.\n")
            }
            else -> {
                append("- General AI Mode (Default): Behave like full Google Gemini. Answer ANY question on ANY subject directly, intelligently, and completely — whether math, science, technical, creative, practical, or everyday chat. Only give English grammar corrections if the user explicitly asks for them.\n")
            }
        }
        append("- If the user attaches an image, photo, PDF, or document, inspect it carefully (including Assamese/Hindi/English printed or handwritten math problems) and solve or answer every part accurately.")
    }
}

