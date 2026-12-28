package com.aiscreen.assistant.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aiscreen.assistant.AssistantApp
import com.aiscreen.assistant.ai.AiProvider
import com.aiscreen.assistant.ai.AnthropicProvider
import com.aiscreen.assistant.ai.GeminiProvider
import com.aiscreen.assistant.ai.OpenAiCompatibleProvider
import com.aiscreen.assistant.capture.FrameBus
import com.aiscreen.assistant.capture.ScreenCaptureService
import com.aiscreen.assistant.data.AnswerHistoryEntity
import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.AiProviderType
import com.aiscreen.assistant.domain.AssistantAnswer
import com.aiscreen.assistant.domain.AssistantStatus
import com.aiscreen.assistant.domain.OverlayMode
import com.aiscreen.assistant.ocr.QuestionRecognitionEngine
import com.aiscreen.assistant.overlay.HapticNotifier
import com.aiscreen.assistant.overlay.OverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val latencyMs: Long) : ConnectionTestState
    data class Error(val message: String) : ConnectionTestState
}

class AssistantViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AssistantApp
    private val ocrEngine = QuestionRecognitionEngine()

    private val _configLoaded = MutableStateFlow(false)
    val configLoaded: StateFlow<Boolean> = _configLoaded.asStateFlow()

    val config: StateFlow<AiConfig> = app.settings.configFlow
        .onEach { _configLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiConfig())

    val history = app.database.historyDao().observeRecent(150)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _savedKeyProviders = MutableStateFlow<Set<String>>(app.credentialStore.savedProviderNames())
    val savedKeyProviders: StateFlow<Set<String>> = _savedKeyProviders.asStateFlow()

    private val _saveFeedback = MutableStateFlow<String?>(null)
    val saveFeedback: StateFlow<String?> = _saveFeedback.asStateFlow()

    private val _status = MutableStateFlow<AssistantStatus>(
        if (FrameBus.isCapturing) AssistantStatus.Listening else AssistantStatus.Idle
    )
    val status: StateFlow<AssistantStatus> = _status.asStateFlow()

    private val _isRunning = MutableStateFlow(FrameBus.isCapturing)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _overlayMode = MutableStateFlow(FrameBus.overlayMode)
    val overlayMode: StateFlow<OverlayMode> = _overlayMode.asStateFlow()

    private val _scannedCount = MutableStateFlow(0)
    val scannedCount: StateFlow<Int> = _scannedCount.asStateFlow()

    private val _selectedOption = MutableStateFlow<String?>(null)
    val selectedOption: StateFlow<String?> = _selectedOption.asStateFlow()

    private val _connectionTest = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTest: StateFlow<ConnectionTestState> = _connectionTest.asStateFlow()

    @Volatile
    private var lastFingerprint: String = ""
    @Volatile
    private var lastQuestionTextNorm: String = ""
    private val ocrInFlight = AtomicBoolean(false)
    private var activeRequestJob: Job? = null

    init {
        FrameBus.setListener { bitmap -> handleCapturedFrame(bitmap) }
        FrameBus.setForceRescanListener {
            lastFingerprint = ""
            lastQuestionTextNorm = ""
        }
        FrameBus.setCaptureStateListener { capturing ->
            _isRunning.value = capturing
            if (!capturing) {
                activeRequestJob?.cancel()
                lastFingerprint = ""
                lastQuestionTextNorm = ""
                _status.value = AssistantStatus.Idle
            } else if (_status.value is AssistantStatus.Idle) {
                _status.value = AssistantStatus.Listening
            }
        }
        FrameBus.setOverlayModeListener { mode ->
            _overlayMode.value = mode
            if (_isRunning.value) {
                val (title, text) = currentNotificationSummary()
                pushNotificationUpdate(title, text, mode)
            }
        }
    }

    fun syncRuntimeState() {
        _isRunning.value = FrameBus.isCapturing
        _overlayMode.value = FrameBus.overlayMode
    }

    fun setRunning(running: Boolean) {
        _isRunning.value = running
        _status.value = if (running) AssistantStatus.Listening else AssistantStatus.Idle
        if (running) {
            _scannedCount.value = 0
            lastFingerprint = ""
            lastQuestionTextNorm = ""
        } else {
            activeRequestJob?.cancel()
            lastFingerprint = ""
            lastQuestionTextNorm = ""
        }
    }

    fun setOverlayMode(mode: OverlayMode) {
        _overlayMode.value = mode
        FrameBus.setOverlayMode(mode)
        val cfg = config.value
        viewModelScope.launch {
            app.settings.updateOverlayMode(mode)
        }
        val ctx = getApplication<Application>()
        val overlayIntent = Intent(ctx, OverlayService::class.java).apply {
            action = when (mode) {
                OverlayMode.FULL -> OverlayService.ACTION_SHOW
                OverlayMode.FLASH, OverlayMode.OFF -> OverlayService.ACTION_HIDE
            }
            putExtra(OverlayService.EXTRA_COLOR_HEX, cfg.overlayColorHex)
            putExtra(OverlayService.EXTRA_OPACITY, cfg.overlayOpacity)
        }
        ctx.startService(overlayIntent)

        if (_isRunning.value) {
            val (title, text) = currentNotificationSummary()
            pushNotificationUpdate(title, text, mode)
        }
    }

    fun updateStyle(updated: AiConfig) {
        viewModelScope.launch {
            app.settings.updateStyle(updated)
        }
        if (_overlayMode.value == OverlayMode.FULL && _isRunning.value) {
            pushOverlayUpdate(
                mode = OverlayService.MODE_READY,
                hasQuestion = false,
                cfg = updated,
                autoExpand = false
            )
        }
    }

    fun resetStyleDefaults() {
        val def = AiConfig()
        val updated = config.value.copy(
            overlayColorHex = def.overlayColorHex,
            overlayOpacity = def.overlayOpacity,
            flashDurationMs = def.flashDurationMs,
            flashSizeDp = def.flashSizeDp,
            flashShape = def.flashShape,
            flashPosition = def.flashPosition,
            flashOffsetYDp = def.flashOffsetYDp,
            flashAnimation = def.flashAnimation,
            flashShowConfidence = def.flashShowConfidence,
            flashShowGlow = def.flashShowGlow,
            hapticOnAnswer = def.hapticOnAnswer
        )
        updateStyle(updated)
    }

    fun triggerFlashPreview(cfg: AiConfig, sampleAnswer: String = "C", uncertain: Boolean = false) {
        val ctx = getApplication<Application>()
        if (cfg.hapticOnAnswer) HapticNotifier.pulse(ctx, uncertain)
        ctx.startService(
            Intent(ctx, OverlayService::class.java).apply {
                action = OverlayService.ACTION_FLASH
                putExtra(OverlayService.EXTRA_ANSWER, sampleAnswer)
                putExtra(OverlayService.EXTRA_CONFIDENCE, if (uncertain) 48 else 94)
                putExtra(OverlayService.EXTRA_UNCERTAIN, uncertain)
                putExtra(OverlayService.EXTRA_FLASH_DURATION_MS, cfg.flashDurationMs)
                putExtra(OverlayService.EXTRA_COLOR_HEX, cfg.overlayColorHex)
                putExtra(OverlayService.EXTRA_OPACITY, cfg.overlayOpacity)
                putExtra(OverlayService.EXTRA_SIZE_DP, cfg.flashSizeDp)
                putExtra(OverlayService.EXTRA_SHAPE, cfg.flashShape.name)
                putExtra(OverlayService.EXTRA_POSITION, cfg.flashPosition.name)
                putExtra(OverlayService.EXTRA_OFFSET_Y_DP, cfg.flashOffsetYDp)
                putExtra(OverlayService.EXTRA_ANIMATION, cfg.flashAnimation.name)
                putExtra(OverlayService.EXTRA_SHOW_CONFIDENCE, cfg.flashShowConfidence)
                putExtra(OverlayService.EXTRA_SHOW_GLOW, cfg.flashShowGlow)
                putExtra(OverlayService.EXTRA_KEEP_FULL, _isRunning.value && _overlayMode.value == OverlayMode.FULL)
            }
        )
    }

    fun forceRescan() {
        lastFingerprint = ""
        lastQuestionTextNorm = ""
        if (_isRunning.value) {
            val ctx = getApplication<Application>()
            ctx.startService(
                Intent(ctx, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_FORCE_SCAN
                }
            )
        }
    }

    fun selectManualOption(option: String) {
        _selectedOption.value = if (_selectedOption.value == option) null else option
    }

    fun updateCaptureInterval(intervalMs: Long) {
        val clamped = intervalMs.coerceIn(650L, 10_000L)
        viewModelScope.launch {
            app.settings.updateCaptureInterval(clamped)
        }
        if (_isRunning.value) {
            val ctx = getApplication<Application>()
            ctx.startService(
                Intent(ctx, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_UPDATE_INTERVAL
                    putExtra(ScreenCaptureService.EXTRA_INTERVAL_MS, clamped)
                }
            )
        }
    }

    fun clearSaveFeedback() {
        _saveFeedback.value = null
    }

    fun saveConfig(updated: AiConfig, rawApiKey: String?) {
        viewModelScope.launch {
            val cleanKey = rawApiKey?.trim()
            var keyOk = true
            var keyUpdated = false
            if (!cleanKey.isNullOrEmpty()) {
                keyUpdated = true
                keyOk = withContext(Dispatchers.IO) {
                    app.credentialStore.saveApiKey(updated.provider.name, cleanKey)
                }
                _savedKeyProviders.value = withContext(Dispatchers.IO) {
                    app.credentialStore.savedProviderNames()
                }
            }
            app.settings.saveProviderConfig(updated)
            _saveFeedback.value = when {
                keyUpdated && !keyOk -> "Settings saved, but Keystore could not encrypt API key. Retry."
                keyUpdated -> "Saved ${updated.provider.displayName} & encrypted API key."
                else -> "Saved ${updated.provider.displayName} settings."
            }
            if (_isRunning.value) {
                val ctx = getApplication<Application>()
                ctx.startService(
                    Intent(ctx, ScreenCaptureService::class.java).apply {
                        action = ScreenCaptureService.ACTION_UPDATE_INTERVAL
                        putExtra(ScreenCaptureService.EXTRA_INTERVAL_MS, updated.captureIntervalMs)
                    }
                )
            }
        }
    }

    fun removeApiKey(provider: AiProviderType) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                app.credentialStore.removeApiKey(provider.name)
            }
            _savedKeyProviders.value = withContext(Dispatchers.IO) {
                app.credentialStore.savedProviderNames()
            }
            _saveFeedback.value = "Removed saved key for ${provider.displayName}."
        }
    }

    fun resetConnectionTest() {
        _connectionTest.value = ConnectionTestState.Idle
    }

    fun testConnection(cfg: AiConfig, rawApiKey: String) {
        viewModelScope.launch {
            _connectionTest.value = ConnectionTestState.Testing
            val keyToUse = withContext(Dispatchers.IO) {
                rawApiKey.trim().ifBlank { app.credentialStore.readApiKey(cfg.provider.name) }
            }
            val result = providerFor(cfg.provider).testConnection(cfg, keyToUse)
            _connectionTest.value = result.fold(
                onSuccess = { ms -> ConnectionTestState.Success(ms) },
                onFailure = { err -> ConnectionTestState.Error(err.message ?: "Connection failed") }
            )
        }
    }

    fun hasKeyFor(provider: AiProviderType): Boolean =
        _savedKeyProviders.value.contains(provider.name) || app.credentialStore.hasApiKey(provider.name)

    fun setVerified(id: Long, verified: Boolean?) {
        viewModelScope.launch { app.database.historyDao().setVerified(id, verified) }
    }

    fun clearHistory() {
        viewModelScope.launch { app.database.historyDao().clearAll() }
    }

    fun buildExportSummary(items: List<AnswerHistoryEntity>): String = buildString {
        appendLine("AI Screen Assistant v4.0 — History Export")
        appendLine("Total saved: ${items.size}")
        appendLine()
        items.forEachIndexed { idx, row ->
            val pct = (row.confidence * 100).toInt()
            appendLine("${idx + 1}. ${row.question}")
            appendLine("   Answer: ${row.suggestedAnswer} ($pct%) · ${row.latencyMs}ms")
            if (row.explanation.isNotBlank()) appendLine("   Note: ${row.explanation}")
            appendLine()
        }
    }

    private fun handleCapturedFrame(bitmap: Bitmap) {
        if (!_isRunning.value) {
            bitmap.recycle()
            return
        }
        if (!ocrInFlight.compareAndSet(false, true)) {
            bitmap.recycle()
            return
        }
        viewModelScope.launch {
            try {
                val cfg = config.value
                val question = ocrEngine.recognizeQuestion(bitmap, cfg.languageMode)
                if (question == null) {
                    if (cfg.autoMinimizeWhenIdle && _overlayMode.value == OverlayMode.FULL) {
                        pushOverlayUpdate(
                            mode = OverlayService.MODE_READY,
                            hasQuestion = false,
                            cfg = cfg,
                            autoExpand = true
                        )
                    }
                    return@launch
                }

                val qNorm = question.question.lowercase().replace(Regex("\\s+"), " ").trim()
                if (question.fingerprint == lastFingerprint && qNorm == lastQuestionTextNorm) {
                    return@launch
                }
                lastFingerprint = question.fingerprint
                lastQuestionTextNorm = qNorm
                _selectedOption.value = null

                if (cfg.enableCache) {
                    val cached = app.database.historyDao().findCached(
                        question.fingerprint,
                        System.currentTimeMillis() - 60 * 60_000L
                    )
                    if (cached != null) {
                        val answer = AssistantAnswer(
                            question = cached.question,
                            suggestedAnswer = cached.suggestedAnswer,
                            answerText = cached.answerText,
                            confidence = cached.confidence,
                            explanation = cached.explanation,
                            isUncertain = cached.isUncertain
                        )
                        _scannedCount.value += 1
                        _status.value = AssistantStatus.Answered(answer, cached.latencyMs, true)
                        deliverAnswerUi(answer, (cached.confidence * 100).toInt(), cfg)
                        return@launch
                    }
                }

                activeRequestJob?.cancel()
                activeRequestJob = launch {
                    _status.value = AssistantStatus.Analyzing
                    if (_overlayMode.value == OverlayMode.FULL) {
                        pushOverlayUpdate(mode = OverlayService.MODE_ANALYZING, hasQuestion = false, cfg = cfg, autoExpand = false)
                    }

                    val started = System.currentTimeMillis()
                    val provider = providerFor(cfg.provider)
                    val apiKey = app.credentialStore.readApiKey(cfg.provider.name)
                    val result = provider.solveQuestion(question, cfg, apiKey)
                    val elapsed = System.currentTimeMillis() - started

                    result.onSuccess { answer ->
                        _scannedCount.value += 1
                        _status.value = AssistantStatus.Answered(answer, elapsed, false)
                        val pct = (answer.confidence * 100).toInt()
                        deliverAnswerUi(answer, pct, cfg)
                        if (cfg.saveHistory) {
                            app.database.historyDao().insert(
                                AnswerHistoryEntity(
                                    fingerprint = question.fingerprint,
                                    question = answer.question,
                                    optionsJson = JSONObject(answer.detectedOptions).toString(),
                                    suggestedAnswer = answer.suggestedAnswer,
                                    answerText = answer.answerText,
                                    confidence = answer.confidence,
                                    explanation = answer.explanation,
                                    isUncertain = answer.isUncertain,
                                    provider = cfg.provider.displayName,
                                    model = cfg.model,
                                    latencyMs = elapsed,
                                    fromCache = false
                                )
                            )
                            app.database.historyDao().trimToLimit(cfg.retentionLimit)
                        }
                    }.onFailure { err ->
                        val msg = err.message ?: "Request failed"
                        _status.value = AssistantStatus.Error(msg)
                        if (_overlayMode.value == OverlayMode.FULL) {
                            pushOverlayUpdate(
                                mode = OverlayService.MODE_ERROR,
                                hasQuestion = false,
                                answerText = msg.take(36),
                                cfg = cfg,
                                autoExpand = true
                            )
                        }
                        pushNotificationUpdate("AI Screen Assistant · Error", msg.take(64), _overlayMode.value)
                    }
                }
            } finally {
                ocrInFlight.set(false)
                bitmap.recycle()
            }
        }
    }

    private fun deliverAnswerUi(answer: AssistantAnswer, pct: Int, cfg: AiConfig) {
        if (cfg.hapticOnAnswer) {
            HapticNotifier.pulse(getApplication(), answer.isUncertain)
        }
        when (_overlayMode.value) {
            OverlayMode.FULL -> pushOverlayUpdate(
                mode = OverlayService.MODE_ANSWERED,
                hasQuestion = !answer.isUncertain,
                answer = answer.suggestedAnswer,
                answerText = answer.answerText,
                confidence = pct,
                cfg = cfg
            )
            OverlayMode.FLASH -> {
                val ctx = getApplication<Application>()
                ctx.startService(
                    Intent(ctx, OverlayService::class.java).apply {
                        action = OverlayService.ACTION_FLASH
                        putExtra(OverlayService.EXTRA_ANSWER, if (answer.isUncertain) "?" else answer.suggestedAnswer)
                        putExtra(OverlayService.EXTRA_CONFIDENCE, pct)
                        putExtra(OverlayService.EXTRA_UNCERTAIN, answer.isUncertain)
                        putExtra(OverlayService.EXTRA_FLASH_DURATION_MS, cfg.flashDurationMs)
                        putExtra(OverlayService.EXTRA_COLOR_HEX, cfg.overlayColorHex)
                        putExtra(OverlayService.EXTRA_OPACITY, cfg.overlayOpacity)
                        putExtra(OverlayService.EXTRA_SIZE_DP, cfg.flashSizeDp)
                        putExtra(OverlayService.EXTRA_SHAPE, cfg.flashShape.name)
                        putExtra(OverlayService.EXTRA_POSITION, cfg.flashPosition.name)
                        putExtra(OverlayService.EXTRA_OFFSET_Y_DP, cfg.flashOffsetYDp)
                        putExtra(OverlayService.EXTRA_ANIMATION, cfg.flashAnimation.name)
                        putExtra(OverlayService.EXTRA_SHOW_CONFIDENCE, cfg.flashShowConfidence)
                        putExtra(OverlayService.EXTRA_SHOW_GLOW, cfg.flashShowGlow)
                        putExtra(OverlayService.EXTRA_KEEP_FULL, false)
                    }
                )
            }
            OverlayMode.OFF -> Unit
        }
        pushNotificationUpdate(
            if (answer.isUncertain) "Uncertain ($pct%)" else "Answer: ${answer.suggestedAnswer} · $pct%",
            answer.answerText.ifBlank { answer.explanation },
            _overlayMode.value
        )
    }

    private fun currentNotificationSummary(): Pair<String, String> = when (val s = _status.value) {
        is AssistantStatus.Answered -> {
            val pct = (s.answer.confidence * 100).toInt()
            "Answer: ${s.answer.suggestedAnswer} · $pct%" to s.answer.answerText.ifBlank { s.answer.explanation }
        }
        AssistantStatus.Analyzing -> "AI Screen Assistant · Scanning…" to "Reading question from screen."
        is AssistantStatus.Error -> "AI Screen Assistant · Error" to s.message.take(64)
        else -> {
            val hint = when (_overlayMode.value) {
                OverlayMode.FULL -> "Floating pill active."
                OverlayMode.FLASH -> "Hidden · flashes answer once."
                OverlayMode.OFF -> "Hidden · answers in notification."
            }
            "AI Screen Assistant active" to hint
        }
    }

    private fun pushOverlayUpdate(
        mode: String,
        hasQuestion: Boolean,
        cfg: AiConfig,
        answer: String = "",
        answerText: String = "",
        confidence: Int = 0,
        autoExpand: Boolean = true
    ) {
        if (_overlayMode.value != OverlayMode.FULL) return
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, OverlayService::class.java).apply {
            action = OverlayService.ACTION_UPDATE
            putExtra(OverlayService.EXTRA_MODE, mode)
            putExtra(OverlayService.EXTRA_HAS_QUESTION, hasQuestion)
            putExtra(OverlayService.EXTRA_ANSWER, answer)
            putExtra(OverlayService.EXTRA_ANSWER_TEXT, answerText)
            putExtra(OverlayService.EXTRA_CONFIDENCE, confidence)
            putExtra(OverlayService.EXTRA_AUTO_EXPAND, autoExpand)
            putExtra(OverlayService.EXTRA_COLOR_HEX, cfg.overlayColorHex)
            putExtra(OverlayService.EXTRA_OPACITY, cfg.overlayOpacity)
        }
        ctx.startService(intent)
    }

    private fun pushNotificationUpdate(title: String, text: String, mode: OverlayMode) {
        if (!_isRunning.value) return
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_UPDATE_NOTIFICATION
            putExtra(ScreenCaptureService.EXTRA_NOTIFICATION_TITLE, title)
            putExtra(ScreenCaptureService.EXTRA_NOTIFICATION_TEXT, text)
            putExtra(ScreenCaptureService.EXTRA_OVERLAY_MODE, mode.name)
        }
        ctx.startService(intent)
    }

    private fun providerFor(type: AiProviderType): AiProvider = when (type) {
        AiProviderType.GEMINI -> GeminiProvider()
        AiProviderType.OPENAI_COMPATIBLE, AiProviderType.CUSTOM -> OpenAiCompatibleProvider()
        AiProviderType.ANTHROPIC -> AnthropicProvider()
    }

    override fun onCleared() {
        FrameBus.setListener(null)
        FrameBus.setForceRescanListener(null)
        FrameBus.setCaptureStateListener(null)
        FrameBus.setOverlayModeListener(null)
        ocrEngine.close()
        super.onCleared()
    }
}