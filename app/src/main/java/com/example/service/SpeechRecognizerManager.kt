package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

sealed class SpeechState {
    object Idle : SpeechState()
    object Listening : SpeechState()
    object Processing : SpeechState()
    data class Success(
        val spokenText: String,
        val alternatives: List<String> = listOf(spokenText)
    ) : SpeechState()
    data class Error(val message: String) : SpeechState()
}

class SpeechRecognizerManager(private val context: Context) {
    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastPartialText: String = ""
    private var listeningSessionToken: Long = 0L
    private var needsReinit: Boolean = false
    private var usingOnDeviceRecognizer: Boolean = false
    private var hasRetriedOfflineForSession: Boolean = false
    private var pendingStopTimeoutRunnable: Runnable? = null
    private var pendingStartRunnable: Runnable? = null

    private val _speechState = MutableStateFlow<SpeechState>(SpeechState.Idle)
    val speechState: StateFlow<SpeechState> = _speechState.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _rmsVolume = MutableStateFlow(0f)
    val rmsVolume: StateFlow<Float> = _rmsVolume.asStateFlow()

    init {
        mainHandler.post { initRecognizer(preferOnDevice = false) }
    }

    private fun cancelStopTimeout() {
        pendingStopTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingStopTimeoutRunnable = null
    }

    private fun cancelPendingStart() {
        pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingStartRunnable = null
    }

    private fun isNetworkWeakOrOffline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return true
            val caps = cm.getNetworkCapabilities(network) ?: return true
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            if (!hasInternet || !isValidated) return true
            val downKbps = caps.linkDownstreamBandwidthKbps
            val upKbps = caps.linkUpstreamBandwidthKbps
            (downKbps in 1..150) || (upKbps in 1..80)
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveBestRecognitionComponent(): ComponentName? {
        return try {
            val services = context.packageManager.queryIntentServices(
                Intent(RecognitionService.SERVICE_INTERFACE),
                0
            )
            if (services.isEmpty()) return null
            val preferred = services.firstOrNull { info ->
                val pkg = info.serviceInfo?.packageName.orEmpty().lowercase(Locale.ROOT)
                pkg.contains("google.android.tts") || pkg.contains("googlequicksearchbox")
            } ?: services.firstOrNull { info ->
                info.serviceInfo?.packageName.orEmpty().lowercase(Locale.ROOT).contains("google")
            } ?: services.first()
            val svc = preferred.serviceInfo ?: return null
            ComponentName(svc.packageName, svc.name)
        } catch (_: Exception) {
            null
        }
    }

    private fun createBestSpeechRecognizer(preferOnDevice: Boolean): SpeechRecognizer? {
        usingOnDeviceRecognizer = false
        if (preferOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                    usingOnDeviceRecognizer = true
                    return SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                }
            } catch (_: Exception) {
                usingOnDeviceRecognizer = false
            }
        }

        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            try {
                return SpeechRecognizer.createSpeechRecognizer(context)
            } catch (_: Exception) { }
        }

        val fallbackComponent = resolveBestRecognitionComponent()
        if (fallbackComponent != null) {
            try {
                return SpeechRecognizer.createSpeechRecognizer(context, fallbackComponent)
            } catch (_: Exception) { }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                    usingOnDeviceRecognizer = true
                    return SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                }
            } catch (_: Exception) {
                usingOnDeviceRecognizer = false
            }
        }

        return try {
            SpeechRecognizer.createSpeechRecognizer(context)
        } catch (_: Exception) {
            null
        }
    }

    private fun buildRecognitionIntent(preferOffline: Boolean): Intent {
        val deviceLocale = Locale.getDefault()
        val recognitionLangTag = when {
            deviceLocale.language.equals("en", ignoreCase = true) -> deviceLocale.toLanguageTag()
            deviceLocale.country.equals("IN", ignoreCase = true) -> "en-IN"
            else -> Locale.US.toLanguageTag()
        }
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, recognitionLangTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, recognitionLangTag)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            if (preferOffline) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
    }

    private fun initRecognizer(preferOnDevice: Boolean) {
        try {
            cancelStopTimeout()
            if (speechRecognizer != null) {
                try {
                    speechRecognizer?.destroy()
                } catch (_: Exception) {}
                speechRecognizer = null
            }
            lastPartialText = ""
            _partialText.value = ""

            speechRecognizer = createBestSpeechRecognizer(preferOnDevice)

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    cancelStopTimeout()
                    lastPartialText = ""
                    _partialText.value = ""
                    _speechState.value = SpeechState.Listening
                }

                override fun onBeginningOfSpeech() {
                    _speechState.value = SpeechState.Listening
                }

                override fun onRmsChanged(rmsdB: Float) {
                    _rmsVolume.value = (rmsdB + 2f).coerceIn(0f, 10f)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _rmsVolume.value = 0f
                    if (_speechState.value is SpeechState.Listening) {
                        _speechState.value = SpeechState.Processing
                    }
                }

                override fun onError(error: Int) {
                    cancelStopTimeout()
                    needsReinit = true
                    _rmsVolume.value = 0f
                    val fallbackPartial = lastPartialText.trim()
                    lastPartialText = ""
                    _partialText.value = ""

                    val canSalvagePartial = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_NETWORK ||
                        error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_SERVER ||
                        error == SpeechRecognizer.ERROR_AUDIO
                    if (canSalvagePartial && fallbackPartial.isNotBlank()) {
                        _speechState.value = SpeechState.Success(fallbackPartial)
                        return
                    }

                    val isNetworkOrServerError = error == SpeechRecognizer.ERROR_NETWORK ||
                        error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_SERVER
                    if (isNetworkOrServerError && !hasRetriedOfflineForSession) {
                        hasRetriedOfflineForSession = true
                        val retryToken = listeningSessionToken
                        cancelPendingStart()
                        initRecognizer(preferOnDevice = true)
                        needsReinit = false
                        val retryRunnable = Runnable {
                            if (retryToken != listeningSessionToken) return@Runnable
                            val rec = speechRecognizer
                            if (rec == null) {
                                _speechState.value = SpeechState.Error("Speech recognizer unavailable on this device.")
                                return@Runnable
                            }
                            try {
                                _speechState.value = SpeechState.Listening
                                rec.startListening(buildRecognitionIntent(preferOffline = true))
                            } catch (_: Exception) {
                                needsReinit = true
                                _speechState.value = SpeechState.Error("Network issue. Please try speaking again.")
                            }
                        }
                        pendingStartRunnable = retryRunnable
                        mainHandler.postDelayed(retryRunnable, 150L)
                        return
                    }

                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Please check microphone."
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Please speak clearly and try again."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Weak network detected. Please try again."
                        SpeechRecognizer.ERROR_SERVER -> "Voice service busy. Please tap the mic and try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input heard. Tap the mic to try again."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Microphone was busy — resetting now. Tap to speak again."
                        SpeechRecognizer.ERROR_CLIENT -> "Speech capture reset. Please tap the mic and speak again."
                        else -> "Speech capture error ($error). Please tap the mic and try again."
                    }
                    _speechState.value = SpeechState.Error(message)
                }

                override fun onResults(results: Bundle?) {
                    cancelStopTimeout()
                    _rmsVolume.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val cleanedMatches = matches
                        ?.mapNotNull { it?.trim()?.takeIf { s -> s.isNotBlank() } }
                        ?.distinct()
                        .orEmpty()
                    val fallbackPartial = lastPartialText.trim()
                    val alternatives = buildList {
                        addAll(cleanedMatches)
                        if (fallbackPartial.isNotBlank() && none { it.equals(fallbackPartial, ignoreCase = true) }) {
                            add(fallbackPartial)
                        }
                    }
                    val text = alternatives.firstOrNull().orEmpty()
                    lastPartialText = ""
                    _partialText.value = ""
                    if (text.isNotBlank()) {
                        _speechState.value = SpeechState.Success(text, alternatives)
                    } else {
                        _speechState.value = SpeechState.Error("No words detected. Please try speaking again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull { !it.isNullOrBlank() }?.trim() ?: ""
                    if (text.isNotBlank()) {
                        val isTruncatedFlicker = lastPartialText.isNotBlank() &&
                            text.length < lastPartialText.length &&
                            lastPartialText.startsWith(text, ignoreCase = true)
                        if (!isTruncatedFlicker) {
                            lastPartialText = text
                            _partialText.value = text
                        }
                        if (_speechState.value is SpeechState.Listening) {
                            _rmsVolume.value = 5f
                        }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        } catch (_: Exception) {
            speechRecognizer = null
        }
    }

    fun startListening() {
        mainHandler.post {
            cancelStopTimeout()
            cancelPendingStart()
            listeningSessionToken++
            val currentToken = listeningSessionToken
            hasRetriedOfflineForSession = false
            lastPartialText = ""
            _partialText.value = ""
            _rmsVolume.value = 0f

            val preferOffline = isNetworkWeakOrOffline()
            var didReinit = false
            if (speechRecognizer == null || needsReinit || (preferOffline && !usingOnDeviceRecognizer)) {
                initRecognizer(preferOnDevice = preferOffline)
                needsReinit = false
                didReinit = true
            }

            if (speechRecognizer == null) {
                _speechState.value = SpeechState.Error("Speech recognizer unavailable on this device.")
                return@post
            }

            val startBlock = Runnable {
                if (currentToken != listeningSessionToken) return@Runnable
                val rec = speechRecognizer
                if (rec == null) {
                    _speechState.value = SpeechState.Error("Speech recognizer unavailable on this device.")
                    return@Runnable
                }
                val intent = buildRecognitionIntent(preferOffline = preferOffline || usingOnDeviceRecognizer)
                try {
                    _speechState.value = SpeechState.Listening
                    rec.startListening(intent)
                } catch (e: Exception) {
                    needsReinit = true
                    _speechState.value = SpeechState.Error("Failed to start recording: ${e.localizedMessage ?: "Mic error"}")
                }
            }

            _speechState.value = SpeechState.Listening
            if (didReinit) {
                pendingStartRunnable = startBlock
                mainHandler.postDelayed(startBlock, 120L)
            } else {
                startBlock.run()
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            cancelPendingStart()
            val currentToken = listeningSessionToken
            if (_speechState.value is SpeechState.Listening) {
                _speechState.value = SpeechState.Processing
            }
            _rmsVolume.value = 0f
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
                val fallback = lastPartialText.trim()
                lastPartialText = ""
                _partialText.value = ""
                if (fallback.isNotBlank()) {
                    _speechState.value = SpeechState.Success(fallback)
                } else {
                    _speechState.value = SpeechState.Idle
                }
                return@post
            }

            cancelStopTimeout()
            val timeoutRunnable = Runnable {
                if (currentToken == listeningSessionToken && _speechState.value is SpeechState.Processing) {
                    val fallback = lastPartialText.trim()
                    lastPartialText = ""
                    _partialText.value = ""
                    needsReinit = true
                    if (fallback.isNotBlank()) {
                        _speechState.value = SpeechState.Success(fallback)
                    } else {
                        _speechState.value = SpeechState.Error("No speech detected. Please speak clearly and try again.")
                    }
                }
            }
            pendingStopTimeoutRunnable = timeoutRunnable
            mainHandler.postDelayed(timeoutRunnable, 4000L)
        }
    }

    fun cancel() {
        mainHandler.post {
            cancelStopTimeout()
            cancelPendingStart()
            listeningSessionToken++
            lastPartialText = ""
            _partialText.value = ""
            _rmsVolume.value = 0f
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {}
            _speechState.value = SpeechState.Idle
        }
    }

    // Quick practice simulated answer injector
    fun simulateSpokenText(sample: String) {
        cancelStopTimeout()
        cancelPendingStart()
        listeningSessionToken++
        lastPartialText = ""
        _partialText.value = ""
        _rmsVolume.value = 0f
        _speechState.value = SpeechState.Processing
        mainHandler.postDelayed({
            _speechState.value = SpeechState.Success(sample)
        }, 250)
    }

    fun reset() {
        cancelStopTimeout()
        cancelPendingStart()
        listeningSessionToken++
        lastPartialText = ""
        _partialText.value = ""
        _speechState.value = SpeechState.Idle
        _rmsVolume.value = 0f
    }

    fun destroy() {
        mainHandler.post {
            cancelStopTimeout()
            cancelPendingStart()
            listeningSessionToken++
            try {
                speechRecognizer?.destroy()
            } catch (_: Exception) {}
            speechRecognizer = null
        }
    }
}
