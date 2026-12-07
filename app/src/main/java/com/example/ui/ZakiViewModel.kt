package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.calls.CallMonitorSnapshot
import com.example.calls.CallMonitorState
import com.example.data.CustomShortcutEntity
import com.example.data.FirestoreCommandLog
import com.example.data.FirestoreCustomShortcut
import com.example.data.ZakiDatabase
import com.example.data.ZakiFirestoreRepository
import com.example.data.ZakiPreferencesRepository
import com.example.data.ZakiSettings
import com.example.local.AppLauncherManager
import com.example.local.ArabicNormalizer
import com.example.local.InstalledAppInfo
import com.example.voice.ListeningMode
import com.example.voice.NetworkStatusHelper
import com.example.voice.VoiceUiSnapshot
import com.example.voice.ZakiSpeechCoordinator
import com.example.voice.ZakiVoiceBus
import com.example.voice.ZakiVoiceService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "ZakiViewModel"

sealed interface CloudStreamState<out T> {
    data object Loading : CloudStreamState<Nothing>
    data class Success<T>(val data: T) : CloudStreamState<T>
    data class Error(val message: String) : CloudStreamState<Nothing>
}

data class PermissionStatusItem(
    val id: String,
    val title: String,
    val description: String,
    val permissions: List<String>,
    val isGranted: Boolean
)

data class ZakiMainUiState(
    val currentUserId: String = "",
    val userDisplayName: String = "",
    val userEmail: String = "",
    val voice: VoiceUiSnapshot = VoiceUiSnapshot(),
    val settings: ZakiSettings = ZakiSettings(),
    val callSnapshot: CallMonitorSnapshot = CallMonitorSnapshot(),
    val isOnline: Boolean = false,
    val logs: List<FirestoreCommandLog> = emptyList(),
    val shortcuts: List<FirestoreCustomShortcut> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val permissionItems: List<PermissionStatusItem> = emptyList(),
    val cloudErrorMessage: String? = null
)

class ZakiViewModel(
    private val appContext: Context,
    private val firestoreRepo: ZakiFirestoreRepository,
    private val currentUserId: String,
    private val userDisplayName: String?,
    private val userEmail: String?
) : ViewModel() {

    private val prefsRepo = ZakiPreferencesRepository(appContext)
    private val dao = ZakiDatabase.getInstance(appContext).zakiDao()
    private val appLauncher = AppLauncherManager(appContext)
    private val networkHelper = NetworkStatusHelper(appContext)
    private val speechRuntime by lazy { ZakiSpeechCoordinator.getRuntime(appContext) }

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _permissionItems = MutableStateFlow<List<PermissionStatusItem>>(emptyList())
    private val _mutationError = MutableStateFlow<String?>(null)

    private val logsState: StateFlow<CloudStreamState<List<FirestoreCommandLog>>> =
        firestoreRepo.observeCommandLogs(currentUserId)
            .map<List<FirestoreCommandLog>, CloudStreamState<List<FirestoreCommandLog>>> {
                CloudStreamState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing command logs", rootError)
                emit(CloudStreamState.Error(rootError.localizedMessage ?: "تعذر تحميل سجل الأوامر السحابي."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CloudStreamState.Loading
            )

    private val shortcutsState: StateFlow<CloudStreamState<List<FirestoreCustomShortcut>>> =
        firestoreRepo.observeShortcuts(currentUserId)
            .map<List<FirestoreCustomShortcut>, CloudStreamState<List<FirestoreCustomShortcut>>> { list ->
                CloudStreamState.Success(list)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing shortcuts", rootError)
                emit(CloudStreamState.Error(rootError.localizedMessage ?: "تعذر تحميل الاختصارات السحابية."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CloudStreamState.Loading
            )

    private val baseFlow = combine(
        ZakiVoiceBus.state,
        prefsRepo.settingsFlow,
        CallMonitorState.snapshot,
        networkHelper.isOnline,
        logsState
    ) { voice, settings, callSnap, online, logs ->
        BaseTuple(voice, settings, callSnap, online, logs)
    }

    val uiState: StateFlow<ZakiMainUiState> = combine(
        baseFlow,
        shortcutsState,
        _installedApps,
        _permissionItems,
        _mutationError
    ) { base, shortcuts, apps, perms, mutationErr ->
        val streamError = (base.logs as? CloudStreamState.Error)?.message
            ?: (shortcuts as? CloudStreamState.Error)?.message
        ZakiMainUiState(
            currentUserId = currentUserId,
            userDisplayName = userDisplayName?.takeIf { it.isNotBlank() } ?: "مستخدم ذكي",
            userEmail = userEmail.orEmpty(),
            voice = base.voice,
            settings = base.settings,
            callSnapshot = base.callSnap,
            isOnline = base.online,
            logs = (base.logs as? CloudStreamState.Success)?.data.orEmpty(),
            shortcuts = (shortcuts as? CloudStreamState.Success)?.data.orEmpty(),
            installedApps = apps,
            permissionItems = perms,
            cloudErrorMessage = mutationErr ?: streamError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ZakiMainUiState(
            currentUserId = currentUserId,
            userDisplayName = userDisplayName?.takeIf { it.isNotBlank() } ?: "مستخدم ذكي",
            userEmail = userEmail.orEmpty()
        )
    )

    init {
        refreshPermissions()
        loadInstalledApps()
        initializeCloudSync()
    }

    private fun initializeCloudSync() {
        viewModelScope.launch {
            val initialSettings = prefsRepo.settingsFlow.first()
            firestoreRepo.ensureUserSettings(
                userId = currentUserId,
                displayName = userDisplayName,
                fallbackSettings = initialSettings
            ).onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "تعذر تهيئة إعدادات السحابة."
            }
        }

        // Sync remote settings changes into local DataStore for background voice service
        viewModelScope.launch {
            firestoreRepo.observeUserSettings(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing user settings", firestoreError ?: error)
                }
                .collect { remote ->
                    if (remote != null) {
                        prefsRepo.setWakeWord(remote.wakeWord)
                        prefsRepo.setAutoAnnounceCaller(remote.autoAnnounceCaller)
                        prefsRepo.setSpeakResponses(remote.speakResponses)
                        prefsRepo.setOfflineOnlyMode(remote.offlineOnlyMode)
                    }
                }
        }

        // Mirror cloud shortcuts to local Room cache for offline voice commands
        viewModelScope.launch {
            shortcutsState.collect { state ->
                if (state is CloudStreamState.Success) {
                    withContext(Dispatchers.IO) {
                        dao.replaceAllShortcuts(
                            state.data.map { sc ->
                                CustomShortcutEntity(
                                    triggerPhrase = sc.triggerPhrase,
                                    normalizedTrigger = sc.normalizedTrigger,
                                    targetPackage = sc.targetPackage,
                                    targetAppName = sc.targetAppName
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    fun refreshPermissions() {
        fun granted(vararg perms: String): Boolean = perms.all { perm ->
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
        }

        val items = buildList {
            add(
                PermissionStatusItem(
                    id = "mic",
                    title = "الميكروفون (التحكم الصوتي)",
                    description = "مطلوب للاستماع إلى كلمة «يا ذكي» والأوامر الصوتية محلياً",
                    permissions = listOf(Manifest.permission.RECORD_AUDIO),
                    isGranted = granted(Manifest.permission.RECORD_AUDIO)
                )
            )
            add(
                PermissionStatusItem(
                    id = "phone_state",
                    title = "معرفة المتصل وحالة المكالمة",
                    description = "مطلوب لأمر «من المتصل» ونطق اسم المتصل عند الرنين",
                    permissions = listOf(
                        Manifest.permission.READ_PHONE_STATE,
                        Manifest.permission.READ_CALL_LOG
                    ),
                    isGranted = granted(
                        Manifest.permission.READ_PHONE_STATE,
                        Manifest.permission.READ_CALL_LOG
                    )
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(
                    PermissionStatusItem(
                        id = "answer_calls",
                        title = "الرد على المكالمات وإنهاؤها",
                        description = "مطلوب لأمر «رد على المكالمة» أو «ارفض المكالمة» بدون لمس",
                        permissions = listOf(Manifest.permission.ANSWER_PHONE_CALLS),
                        isGranted = granted(Manifest.permission.ANSWER_PHONE_CALLS)
                    )
                )
            }
            add(
                PermissionStatusItem(
                    id = "contacts_call",
                    title = "جهات الاتصال والاتصال المباشر",
                    description = "مطلوب لذكر اسم المتصل من الأسماء وأمر «اتصل بـ ...» بدون نت",
                    permissions = listOf(
                        Manifest.permission.READ_CONTACTS,
                        Manifest.permission.CALL_PHONE
                    ),
                    isGranted = granted(
                        Manifest.permission.READ_CONTACTS,
                        Manifest.permission.CALL_PHONE
                    )
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    PermissionStatusItem(
                        id = "notifications",
                        title = "إشعار خدمة الاستماع المستمر",
                        description = "مطلوب لإبقاء «يا ذكي» نشطاً في الخلفية بدون لمس",
                        permissions = listOf(Manifest.permission.POST_NOTIFICATIONS),
                        isGranted = granted(Manifest.permission.POST_NOTIFICATIONS)
                    )
                )
            }
        }
        _permissionItems.value = items
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                appLauncher.listInstalledLauncherApps()
            }
            _installedApps.value = apps
        }
    }

    fun toggleOrbListen() {
        val currentMode = ZakiVoiceBus.state.value.listeningMode
        if (currentMode == ListeningMode.ACTIVE_LISTENING) {
            speechRuntime.stopSingleListen()
        } else {
            speechRuntime.startSingleCommandListen()
        }
    }

    fun toggleHandsFreeService(enable: Boolean) {
        viewModelScope.launch {
            if (enable) {
                if (!speechRuntime.hasRecordPermission()) {
                    ZakiVoiceBus.update {
                        it.copy(
                            pendingPermissions = listOf(Manifest.permission.RECORD_AUDIO),
                            lastErrorMessage = "امنح إذن الميكروفون أولاً لتشغيل وضع «يا ذكي» بدون لمس."
                        )
                    }
                    return@launch
                }
                prefsRepo.setHandsFreeServiceEnabled(true)
                ZakiVoiceService.start(appContext)
            } else {
                prefsRepo.setHandsFreeServiceEnabled(false)
                ZakiVoiceService.stop(appContext)
            }
        }
    }

    fun submitCommand(text: String) {
        speechRuntime.submitTextCommand(text)
    }

    fun answerCallQuick() {
        submitCommand("رد على المكالمة")
    }

    fun rejectCallQuick() {
        submitCommand("ارفض المكالمة")
    }

    fun addCustomShortcut(triggerPhrase: String, app: InstalledAppInfo) {
        val cleaned = triggerPhrase.trim()
        if (cleaned.isBlank()) return
        val normalized = ArabicNormalizer.normalize(cleaned).ifBlank { cleaned }
        viewModelScope.launch {
            firestoreRepo.addShortcut(
                userId = currentUserId,
                triggerPhrase = cleaned,
                normalizedTrigger = normalized,
                targetPackage = app.packageName,
                targetAppName = app.label
            ).onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "تعذر حفظ الاختصار في السحابة."
            }
        }
    }

    fun deleteCustomShortcut(shortcut: FirestoreCustomShortcut) {
        if (shortcut.id.isBlank()) return
        viewModelScope.launch {
            firestoreRepo.deleteShortcut(currentUserId, shortcut.id)
                .onFailure { err ->
                    _mutationError.value = err.localizedMessage ?: "تعذر حذف الاختصار."
                }
        }
    }

    fun clearCommandLogs() {
        viewModelScope.launch {
            dao.clearLogs()
            firestoreRepo.clearCommandLogs(currentUserId)
                .onFailure { err ->
                    _mutationError.value = err.localizedMessage ?: "تعذر مسح السجل السحابي."
                }
        }
    }

    fun updateWakeWord(newWord: String) {
        val cleaned = newWord.trim().ifBlank { "يا ذكي" }.take(40)
        viewModelScope.launch {
            prefsRepo.setWakeWord(cleaned)
            val current = prefsRepo.settingsFlow.first()
            firestoreRepo.saveUserSettings(
                userId = currentUserId,
                settings = current.copy(wakeWord = cleaned),
                displayName = userDisplayName
            ).onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "تعذر مزامنة كلمة التنبيه."
            }
        }
    }

    fun setAutoAnnounceCaller(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoAnnounceCaller(enabled)
            val current = prefsRepo.settingsFlow.first()
            firestoreRepo.saveUserSettings(
                userId = currentUserId,
                settings = current.copy(autoAnnounceCaller = enabled),
                displayName = userDisplayName
            ).onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "تعذر مزامنة الإعدادات."
            }
        }
    }

    fun setSpeakResponses(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSpeakResponses(enabled)
            val current = prefsRepo.settingsFlow.first()
            firestoreRepo.saveUserSettings(
                userId = currentUserId,
                settings = current.copy(speakResponses = enabled),
                displayName = userDisplayName
            ).onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "تعذر مزامنة الإعدادات."
            }
        }
    }

    fun setOfflineOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setOfflineOnlyMode(enabled)
            val current = prefsRepo.settingsFlow.first()
            firestoreRepo.saveUserSettings(
                userId = currentUserId,
                settings = current.copy(offlineOnlyMode = enabled),
                displayName = userDisplayName
            ).onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "تعذر مزامنة الإعدادات."
            }
        }
    }

    fun clearPendingPermissions() {
        ZakiVoiceBus.clearPendingPermissions()
    }

    fun dismissError() {
        ZakiVoiceBus.clearError()
        _mutationError.value = null
    }

    fun getAllMissingPermissions(): List<String> {
        return _permissionItems.value
            .filterNot { it.isGranted }
            .flatMap { it.permissions }
            .distinct()
    }

    override fun onCleared() {
        networkHelper.unregister()
        super.onCleared()
    }

    private data class BaseTuple(
        val voice: VoiceUiSnapshot,
        val settings: ZakiSettings,
        val callSnap: CallMonitorSnapshot,
        val online: Boolean,
        val logs: CloudStreamState<List<FirestoreCommandLog>>
    )
}
