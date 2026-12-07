package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.ai.AiStreamEvent
import com.example.ai.GeminiAssistantRepository
import com.example.calls.CallControlManager
import com.example.calls.CallMonitorState
import com.example.data.CommandLogEntity
import com.example.data.ZakiDatabase
import com.example.data.ZakiFirestoreRepository
import com.example.data.ZakiPreferencesRepository
import com.example.data.ZakiSettings
import com.example.local.AppLauncherManager
import com.example.local.ArabicNormalizer
import com.example.local.DeviceControlManager
import com.example.local.LocalCommandEngine
import com.example.local.LocalCommandResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

/**
 * Coordinates Android SpeechRecognizer, Arabic TextToSpeech, offline LocalCommandEngine,
 * and online GeminiAssistantRepository on the Main looper.
 */
class ZakiSpeechCoordinator(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val database = ZakiDatabase.getInstance(context)
    private val dao = database.zakiDao()
    private val prefsRepo = ZakiPreferencesRepository(context)
    private val networkHelper = NetworkStatusHelper(context)

    private val appLauncher = AppLauncherManager(context)
    private val callControl = CallControlManager(context)
    private val deviceControl = DeviceControlManager(context)
    private val localEngine = LocalCommandEngine(appLauncher, callControl, deviceControl)
    private val geminiRepo = GeminiAssistantRepository()
    private val firestoreRepo = ZakiFirestoreRepository(context)

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var continuousMode = false
    private var singleShotMode = false
    private var isSpeaking = false
    private var activeJob: Job? = null
    private var ringCollectorJob: Job? = null
    private var currentSettings = ZakiSettings()

    init {
        initTts()
        scope.launch {
            prefsRepo.settingsFlow.collect { settings ->
                currentSettings = settings
            }
        }
        ringCollectorJob = scope.launch {
            CallMonitorState.incomingRingAnnouncements.collect { announcement ->
                if (currentSettings.autoAnnounceCaller && ttsReady) {
                    speakOut(announcement, resumeListeningAfter = continuousMode)
                }
            }
        }
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val arabicSa = Locale("ar", "SA")
                    val res = tts?.setLanguage(arabicSa)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        val arabicGeneric = Locale("ar")
                        tts?.setLanguage(arabicGeneric)
                    }
                    tts?.setSpeechRate(1.02f)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post {
                                isSpeaking = true
                                ZakiVoiceBus.update { it.copy(listeningMode = ListeningMode.SPEAKING) }
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post {
                                isSpeaking = false
                                if (continuousMode) {
                                    scheduleNextListen(delayMs = 350L)
                                } else {
                                    ZakiVoiceBus.update { it.copy(listeningMode = ListeningMode.IDLE) }
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post {
                                isSpeaking = false
                                if (continuousMode) {
                                    scheduleNextListen(delayMs = 450L)
                                } else {
                                    ZakiVoiceBus.update { it.copy(listeningMode = ListeningMode.IDLE) }
                                }
                            }
                        }
                    })
                    ttsReady = true
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "TTS initialization failed", e)
        }
    }

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startContinuousWakeListening() {
        if (!hasRecordPermission()) {
            ZakiVoiceBus.update {
                it.copy(
                    pendingPermissions = listOf(Manifest.permission.RECORD_AUDIO),
                    lastErrorMessage = "يرجى منح إذن الميكروفون لتشغيل الاستماع التلقائي «يا ذكي»."
                )
            }
            return
        }
        continuousMode = true
        singleShotMode = false
        ZakiVoiceBus.update {
            it.copy(
                isServiceRunning = true,
                listeningMode = ListeningMode.WAKE_STANDBY,
                lastErrorMessage = null
            )
        }
        mainHandler.post { startListeningInternal() }
    }

    fun stopContinuousListening() {
        continuousMode = false
        singleShotMode = false
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            destroyRecognizer()
            ZakiVoiceBus.update {
                it.copy(
                    isServiceRunning = false,
                    listeningMode = ListeningMode.IDLE,
                    awaitingFollowUpCommand = false,
                    partialTranscript = "",
                    rmsLevel = 0f
                )
            }
        }
    }

    fun startSingleCommandListen() {
        if (!hasRecordPermission()) {
            ZakiVoiceBus.update {
                it.copy(
                    pendingPermissions = listOf(Manifest.permission.RECORD_AUDIO),
                    lastErrorMessage = "يرجى منح إذن الميكروفون للتحدث مع ذكي."
                )
            }
            return
        }
        singleShotMode = true
        ZakiVoiceBus.update {
            it.copy(
                listeningMode = ListeningMode.ACTIVE_LISTENING,
                partialTranscript = "",
                lastErrorMessage = null
            )
        }
        mainHandler.post {
            destroyRecognizer()
            startListeningInternal()
        }
    }

    fun stopSingleListen() {
        singleShotMode = false
        if (!continuousMode) {
            mainHandler.post {
                destroyRecognizer()
                ZakiVoiceBus.update {
                    it.copy(
                        listeningMode = ListeningMode.IDLE,
                        partialTranscript = "",
                        rmsLevel = 0f
                    )
                }
            }
        }
    }

    private fun scheduleNextListen(delayMs: Long = 350L) {
        if (!continuousMode || isSpeaking) return
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (continuousMode && !isSpeaking) {
                startListeningInternal()
            }
        }, delayMs)
    }

    private fun startListeningInternal() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            ZakiVoiceBus.update {
                it.copy(
                    listeningMode = ListeningMode.IDLE,
                    lastErrorMessage = "خدمة التعرف على الصوت غير متوفرة على هذا الجهاز."
                )
            }
            return
        }
        if (isSpeaking) return

        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createListener())
                }
            }

            val isOnline = networkHelper.checkCurrentOnline()
            val preferOffline = !isOnline || currentSettings.offlineOnlyMode

            val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }

            val targetMode = when {
                singleShotMode || ZakiVoiceBus.state.value.awaitingFollowUpCommand ->
                    ListeningMode.ACTIVE_LISTENING
                continuousMode -> ListeningMode.WAKE_STANDBY
                else -> ListeningMode.ACTIVE_LISTENING
            }
            ZakiVoiceBus.update { it.copy(listeningMode = targetMode, partialTranscript = "") }
            speechRecognizer?.startListening(recognizerIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed starting speech recognizer", e)
            destroyRecognizer()
            if (continuousMode) scheduleNextListen(1200L)
        }
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            ZakiVoiceBus.update { it.copy(rmsLevel = normalized) }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            ZakiVoiceBus.update { it.copy(rmsLevel = 0f) }
        }

        override fun onError(error: Int) {
            ZakiVoiceBus.update { it.copy(rmsLevel = 0f, partialTranscript = "") }
            val wasSingle = singleShotMode
            singleShotMode = false

            if (continuousMode) {
                val backoff = when (error) {
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_CLIENT -> 800L
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 250L
                    else -> 1200L
                }
                if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                    destroyRecognizer()
                }
                scheduleNextListen(backoff)
            } else if (wasSingle) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "لم أسمع صوتاً واضحاً، حاول التحدث مرة أخرى."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يرجى منح إذن الميكروفون."
                    else -> null
                }
                ZakiVoiceBus.update {
                    it.copy(listeningMode = ListeningMode.IDLE, lastErrorMessage = msg)
                }
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val bestText = matches.firstOrNull()?.trim().orEmpty()
            val wasSingleShot = singleShotMode
            singleShotMode = false

            ZakiVoiceBus.update { it.copy(rmsLevel = 0f, partialTranscript = "") }

            if (bestText.isBlank()) {
                if (continuousMode) scheduleNextListen(250L)
                else ZakiVoiceBus.update { it.copy(listeningMode = ListeningMode.IDLE) }
                return
            }

            handleRecognizedUtterance(
                spokenText = bestText,
                requireWakeWord = continuousMode && !wasSingleShot && !ZakiVoiceBus.state.value.awaitingFollowUpCommand
            )
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (partial.isNotBlank()) {
                ZakiVoiceBus.update { it.copy(partialTranscript = partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    fun submitTextCommand(text: String) {
        if (text.isBlank()) return
        handleRecognizedUtterance(spokenText = text.trim(), requireWakeWord = false)
    }

    private fun handleRecognizedUtterance(spokenText: String, requireWakeWord: Boolean) {
        val wakeParsed = ArabicNormalizer.extractWakeAndCommand(spokenText, currentSettings.wakeWord)

        if (requireWakeWord && !wakeParsed.wakeDetected) {
            // Ignored background speech without "يا ذكي"
            if (continuousMode) scheduleNextListen(200L)
            return
        }

        ZakiVoiceBus.update {
            it.copy(
                lastHeardText = spokenText,
                awaitingFollowUpCommand = false,
                listeningMode = ListeningMode.PROCESSING,
                lastErrorMessage = null
            )
        }

        activeJob?.cancel()
        activeJob = scope.launch {
            val shortcuts = dao.getAllShortcutsOnce()
            val result = localEngine.processCommand(
                rawUtterance = spokenText,
                customWakeWord = currentSettings.wakeWord,
                customShortcuts = shortcuts
            )

            when (result) {
                LocalCommandResult.WakeOnly -> {
                    playWakeChime()
                    ZakiVoiceBus.update {
                        it.copy(
                            awaitingFollowUpCommand = true,
                            lastStatusReply = "نعم، أنا أستمع إليك…"
                        )
                    }
                    speakOut("نعم، تفضل", resumeListeningAfter = true)
                    if (!continuousMode) {
                        // Automatically open active single-shot listen right after chime/TTS
                        delay(700L)
                        if (!isSpeaking) startSingleCommandListen()
                    }
                }

                is LocalCommandResult.HandledOffline -> {
                    ZakiVoiceBus.update {
                        it.copy(
                            lastStatusReply = result.reply,
                            streamingAiReply = "",
                            listeningMode = if (continuousMode) ListeningMode.WAKE_STANDBY else ListeningMode.IDLE
                        )
                    }
                    dao.insertLog(
                        CommandLogEntity(
                            userQuery = spokenText,
                            assistantReply = result.reply,
                            isOfflineLocal = true,
                            actionCategory = result.category
                        )
                    )
                    firestoreRepo.addCommandLogIfSignedIn(
                        userQuery = spokenText,
                        assistantReply = result.reply,
                        offlineLocal = true,
                        actionCategory = result.category
                    )
                    if (currentSettings.speakResponses) {
                        speakOut(result.reply, resumeListeningAfter = continuousMode)
                    } else if (continuousMode) {
                        scheduleNextListen(350L)
                    }
                }

                is LocalCommandResult.NeedsPermission -> {
                    ZakiVoiceBus.update {
                        it.copy(
                            lastStatusReply = result.reply,
                            pendingPermissions = result.permissions,
                            listeningMode = if (continuousMode) ListeningMode.WAKE_STANDBY else ListeningMode.IDLE
                        )
                    }
                    if (currentSettings.speakResponses) {
                        speakOut(result.reply, resumeListeningAfter = continuousMode)
                    } else if (continuousMode) {
                        scheduleNextListen(350L)
                    }
                }

                is LocalCommandResult.RequiresOnlineAi -> {
                    handleOnlineAiQuery(spokenText, result.cleanedPrompt)
                }
            }
        }
    }

    private suspend fun handleOnlineAiQuery(originalText: String, cleanedPrompt: String) {
        val settings = prefsRepo.settingsFlow.first()
        val isOnline = networkHelper.checkCurrentOnline()

        if (settings.offlineOnlyMode || !isOnline) {
            val offlineMsg = if (settings.offlineOnlyMode) {
                "الوضع المحلي فقط مفعّل حالياً. يمكنني فتح التطبيقات والرد على المكالمات ومعرفة المتصل والتحكم بالهاتف بدون إنترنت."
            } else {
                "لا يوجد اتصال بالإنترنت للبحث بالذكاء الاصطناعي الآن، لكن جميع أوامر التحكم المحلي بالهاتف تعمل بدون نت."
            }
            ZakiVoiceBus.update {
                it.copy(
                    lastStatusReply = offlineMsg,
                    streamingAiReply = "",
                    listeningMode = if (continuousMode) ListeningMode.WAKE_STANDBY else ListeningMode.IDLE
                )
            }
            dao.insertLog(
                CommandLogEntity(
                    userQuery = originalText,
                    assistantReply = offlineMsg,
                    isOfflineLocal = true,
                    actionCategory = "محلي"
                )
            )
            firestoreRepo.addCommandLogIfSignedIn(
                userQuery = originalText,
                assistantReply = offlineMsg,
                offlineLocal = true,
                actionCategory = "محلي"
            )
            if (settings.speakResponses) {
                speakOut(offlineMsg, resumeListeningAfter = continuousMode)
            } else if (continuousMode) {
                scheduleNextListen(350L)
            }
            return
        }

        try {
            var finalReply = ""
            geminiRepo.askStream(cleanedPrompt).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> {
                        ZakiVoiceBus.update {
                            it.copy(
                                streamingAiReply = event.accumulatedText,
                                lastStatusReply = event.accumulatedText
                            )
                        }
                    }

                    is AiStreamEvent.Completed -> {
                        finalReply = event.fullText
                    }
                }
            }

            if (finalReply.isBlank()) {
                val emptyErr = "لم أتمكن من الحصول على إجابة واضحة، حاول صياغة السؤال مرة أخرى."
                ZakiVoiceBus.update {
                    it.copy(
                        lastErrorMessage = emptyErr,
                        streamingAiReply = "",
                        listeningMode = if (continuousMode) ListeningMode.WAKE_STANDBY else ListeningMode.IDLE
                    )
                }
                if (continuousMode) scheduleNextListen(350L)
                return
            }

            ZakiVoiceBus.update {
                it.copy(
                    lastStatusReply = finalReply,
                    streamingAiReply = "",
                    listeningMode = if (continuousMode) ListeningMode.WAKE_STANDBY else ListeningMode.IDLE
                )
            }
            dao.insertLog(
                CommandLogEntity(
                    userQuery = originalText,
                    assistantReply = finalReply,
                    isOfflineLocal = false,
                    actionCategory = "ذكاء اصطناعي"
                )
            )
            firestoreRepo.addCommandLogIfSignedIn(
                userQuery = originalText,
                assistantReply = finalReply,
                offlineLocal = false,
                actionCategory = "ذكاء اصطناعي"
            )
            if (settings.speakResponses) {
                speakOut(finalReply, resumeListeningAfter = continuousMode)
            } else if (continuousMode) {
                scheduleNextListen(350L)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini request timed out", e)
            val errMsg = "انتهت مهلة الاتصال بمساعد الذكاء الاصطناعي. حاول مجدداً."
            ZakiVoiceBus.update {
                it.copy(
                    lastErrorMessage = errMsg,
                    streamingAiReply = "",
                    listeningMode = if (continuousMode) ListeningMode.WAKE_STANDBY else ListeningMode.IDLE
                )
            }
            if (continuousMode) scheduleNextListen(500L)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini request failed", e)
            val errMsg = e.localizedMessage ?: "تعذر الاتصال بخدمة الذكاء الاصطناعي."
            ZakiVoiceBus.update {
                it.copy(
                    lastErrorMessage = errMsg,
                    streamingAiReply = "",
                    listeningMode = if (continuousMode) ListeningMode.WAKE_STANDBY else ListeningMode.IDLE
                )
            }
            if (continuousMode) scheduleNextListen(500L)
        }
    }

    fun speakOut(text: String, resumeListeningAfter: Boolean = continuousMode) {
        if (!ttsReady || text.isBlank()) {
            if (resumeListeningAfter) scheduleNextListen(300L)
            return
        }
        mainHandler.post {
            try {
                isSpeaking = true
                destroyRecognizer()
                val utteranceId = UUID.randomUUID().toString()
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            } catch (e: Exception) {
                Log.w(TAG, "TTS speak failed", e)
                isSpeaking = false
                if (resumeListeningAfter) scheduleNextListen(300L)
            }
        }
    }

    private fun playWakeChime() {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 160)
            mainHandler.postDelayed({ tg.release() }, 260L)
        } catch (_: Exception) {
        }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    fun release() {
        stopContinuousListening()
        ringCollectorJob?.cancel()
        networkHelper.unregister()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        scope.cancel()
    }

    companion object {
        private const val TAG = "ZakiSpeechCoordinator"

        @Volatile
        private var INSTANCE: ZakiSpeechCoordinator? = null

        fun getRuntime(context: Context): ZakiSpeechCoordinator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ZakiSpeechCoordinator(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }
}
