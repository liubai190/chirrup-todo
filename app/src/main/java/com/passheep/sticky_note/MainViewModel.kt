package com.passheep.sticky_note

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passheep.sticky_note.core.model.RepeatType
import com.passheep.sticky_note.core.model.Todo
import com.passheep.sticky_note.core.model.TodoDraftInput
import com.passheep.sticky_note.core.settings.AppSettings
import com.passheep.sticky_note.core.settings.DEFAULT_PLATFORM_URL
import com.passheep.sticky_note.core.settings.SettingsRepository
import com.passheep.sticky_note.core.settings.ThemeMode
import com.passheep.sticky_note.core.settings.TodoTextSize
import com.passheep.sticky_note.data.cloud.CloudTodoStore
import com.passheep.sticky_note.data.network.NetworkMonitor
import com.passheep.sticky_note.data.remote.DeepSeekClient
import com.passheep.sticky_note.data.sync.SyncScheduler
import com.passheep.sticky_note.feature.app.AppRoute
import com.passheep.sticky_note.feature.app.AppUiState
import com.passheep.sticky_note.feature.app.MainEvent
import com.passheep.sticky_note.feature.app.TodoEditDraft
import com.passheep.sticky_note.feature.app.TodoFilter
import com.passheep.sticky_note.voice.VoiceLogStore
import com.passheep.sticky_note.voice.VoiceRecorder
import com.passheep.sticky_note.voice.VoiceUiState
import com.passheep.sticky_note.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@HiltViewModel
class MainViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val cloudTodoStore: CloudTodoStore,
    private val syncScheduler: SyncScheduler,
    private val widgetUpdater: WidgetUpdater,
    private val deepSeekClient: DeepSeekClient,
    private val networkMonitor: NetworkMonitor,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val todoFilter = MutableStateFlow(TodoFilter.ALL)
    private val editDraft = MutableStateFlow<TodoEditDraft?>(null)
    private val refreshingTodos = MutableStateFlow(false)
    private val refreshingDevices = MutableStateFlow(false)
    private val testingConnection = MutableStateFlow(false)

    /**
     * 最近一次拉取是否失败。断网和「服务器挂了」都算，因为两种情况下都写不进去，
     * 都该切只读。网络通了但服务器 500 的时候，光看 ConnectivityManager 是看不出来的。
     */
    private val cloudUnreachable = MutableStateFlow(false)

    /**
     * 连续失败次数。网络本身是通的、只是这一下发请求失败了，先不当离线处理——
     * 偶发抖动一次就把界面切成点不动的只读，比漏判更烦人。连挂两次才认。
     */
    private var consecutiveFailures = 0

    // ---- 语音输入 ----
    private val voiceRecorder = VoiceRecorder()
    private val voiceLogStore = VoiceLogStore(appContext)
    private val _voiceState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()
    val voiceAmplitude: StateFlow<Float> = voiceRecorder.amplitude
    private val _voiceLogSummary = MutableStateFlow(VoiceLogStore.Summary(0, 0, 0))
    val voiceLogSummary: StateFlow<VoiceLogStore.Summary> = _voiceLogSummary.asStateFlow()
    private var voiceTimerJob: Job? = null
    private var voiceStamp: String? = null
    /** 手指还按在圆钮上（含「已按下、录音还没真正开起来」的这段） */
    private var voicePressActive = false
    /** 手指比录音启动先松开，等启动完成立刻收尾 */
    private var voiceReleasePending = false

    /** 密钥连通性测试：测试中 / 上一次的结论都放这儿，设置页直接读 */
    private data class DeepseekTestState(
        val testing: Boolean = false,
        val message: String? = null,
        val ok: Boolean = false,
    )

    private val deepseekTest = MutableStateFlow(DeepseekTestState())

    private val mutableEvents = MutableSharedFlow<MainEvent>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events = mutableEvents.asSharedFlow()

    private val baseState: Flow<PartialUiState> = combine(
        settingsRepository.settings,
        cloudTodoStore.todos,
        cloudTodoStore.devices,
        todoFilter,
        refreshingTodos,
    ) { settings, todos, devices, filter, isRefreshingTodos ->
        PartialUiState(
            settings = settings,
            todos = todos,
            devices = devices,
            filter = filter,
            isRefreshingTodos = isRefreshingTodos,
        )
    }

    private val combinedState: Flow<AppUiState> = baseState
        .combine(refreshingDevices) { partial, isRefreshingDevices ->
            partial to isRefreshingDevices
        }
        .combine(testingConnection) { (partial, isRefreshingDevices), isTesting ->
            Triple(partial, isRefreshingDevices, isTesting)
        }
        .combine(editDraft) { (partial, isRefreshingDevices, isTesting), editor ->
            Triple(partial, isRefreshingDevices, isTesting) to editor
        }
        .combine(deepseekTest) { (packed, editor), test ->
            val (partial, isRefreshingDevices, isTesting) = packed
            AppUiState(
                themeMode = partial.settings.themeMode,
                widgetThemeMode = partial.settings.widgetThemeMode,
                platformEnabled = partial.settings.platformEnabled,
                platformUrl = partial.settings.platformUrl,
                apiKey = partial.settings.apiKey,
                syncIntervalSeconds = partial.settings.syncIntervalSeconds,
                lastSyncAtMillis = partial.settings.lastSyncAtMillis,
                selectedDeviceId = partial.settings.selectedDeviceId,
                selectedDeviceName = partial.settings.selectedDeviceName,
                widgetTransparency = partial.settings.widgetTransparency,
                widgetColorfulTextEnabled = partial.settings.widgetColorfulTextEnabled,
                todoTextSize = partial.settings.todoTextSize,
                autoFocusCreateTitle = partial.settings.autoFocusCreateTitle,
                deepseekApiKey = partial.settings.deepseekApiKey,
                deepseekTesting = test.testing,
                deepseekTestMessage = test.message,
                deepseekTestOk = test.ok,
                voiceFastMode = partial.settings.voiceFastMode,
                voiceLogEnabled = partial.settings.voiceLogEnabled,
                todos = partial.todos,
                devices = partial.devices,
                todoFilter = partial.filter,
                isRefreshingTodos = partial.isRefreshingTodos,
                isRefreshingDevices = isRefreshingDevices,
                isTestingConnection = isTesting,
                editDraft = editor,
            )
        }

    /** 只读模式：平台已配置，但网断了，或最近一次拉取失败 */
    private val offlineState: Flow<Boolean> = combine(
        settingsRepository.settings,
        networkMonitor.isOnline,
        cloudUnreachable,
    ) { settings, online, unreachable ->
        // 没配平台不算离线，那是「未配置」，界面上另有引导文案
        settings.platformEnabled &&
            settings.platformUrl.isNotBlank() &&
            settings.apiKey.isNotBlank() &&
            (!online || unreachable)
    }

    val uiState: StateFlow<AppUiState> = combinedState
        .combine(offlineState) { state, offline -> state.copy(isOffline = offline) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppUiState(),
        )

    /** 断网期间不空刷：等网真回来了才补一次拉取，别在离线时反复打请求 */
    private var networkWasOffline = false

    init {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                if (!online) {
                    networkWasOffline = true
                    return@collect
                }
                if (!networkWasOffline) return@collect
                networkWasOffline = false
                if (settingsRepository.settings.first().hasCloudConfig()) {
                    refreshTodosInternal(
                        reason = "network_restored",
                        showConfigToast = false,
                        showFailureToast = false,
                    )
                }
            }
        }
    }

    fun onPageEntered(route: String) {
        Log.d(TAG, "onPageEntered route=$route")
        when (route) {
            AppRoute.TODOS.route -> refreshTodos(
                reason = "enter_todos",
                showConfigToast = false,
                showFailureToast = true,
            )

            AppRoute.SETTINGS.route -> refreshVoiceLogSummary()

            AppRoute.DEVICE_SWITCH.route -> {
                viewModelScope.launch {
                    if (settingsRepository.settings.first().hasCloudConfig()) {
                        refreshDevicesInternal(
                            reason = "enter_device_switch",
                            showConfigToast = true,
                            showFailureToast = true,
                        )
                    } else {
                        emitToast("请先在设置中心完成平台配置")
                    }
                }
            }
        }
    }

    fun updateFilter(filter: TodoFilter) {
        todoFilter.value = filter
    }

    /**
     * 打开新建弹窗。initialTitle 用于「选中文字 → 添加到极雀待办」那条链路，
     * 过来时标题已经填好，用户只需挑日期或直接点保存。
     */
    fun openQuickEditor(initialTitle: String? = null) {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            editDraft.value = newTodoDraft(
                deviceName = settings.selectedDeviceName ?: settings.selectedDeviceId.orEmpty(),
            ).copy(title = initialTitle?.trim().orEmpty()).normalized()
            Log.d(TAG, "openQuickEditor prefill=${!initialTitle.isNullOrBlank()}")
        }
    }

    fun openTodoEditor(todo: Todo) {
        editDraft.value = todo.toEditorDraft()
        Log.d(TAG, "openTodoEditor localId=${todo.localId} remoteId=${todo.remoteId}")
    }

    fun openTodoByLocalId(localId: String) {
        viewModelScope.launch {
            val existing = cloudTodoStore.todos.value.firstOrNull { it.localId == localId }
            if (existing != null) {
                openTodoEditor(existing)
                return@launch
            }
            refreshTodosInternal(
                reason = "open_todo",
                showConfigToast = false,
                showFailureToast = false,
            )
            cloudTodoStore.todos.value.firstOrNull { it.localId == localId }?.let(::openTodoEditor)
        }
    }

    fun dismissTodoEditor() {
        editDraft.value = null
    }

    fun updateTodoEditor(transform: (TodoEditDraft) -> TodoEditDraft) {
        editDraft.update { current -> current?.let(transform)?.normalized() }
    }

    fun saveTodoEditor() {
        val draft = editDraft.value ?: return
        val input = runCatching { draft.toTodoDraftInput() }.getOrElse { error ->
            emitToast(error.message ?: "待办内容格式不正确")
            return
        }
        viewModelScope.launch {
            val isCreateMode = draft.isCreateMode || draft.remoteId == null
            Log.d(TAG, "saveTodoEditor create=$isCreateMode remoteId=${draft.remoteId}")
            runCatching {
                if (isCreateMode) {
                    cloudTodoStore.createTodo(input)
                } else {
                    cloudTodoStore.updateTodo(requireNotNull(draft.remoteId), input)
                }
            }.onSuccess {
                editDraft.value = null
                emitToast(if (isCreateMode) "已创建待办" else "已保存修改")
            }.onFailure { error ->
                Log.e(TAG, "saveTodoEditor failed remoteId=${draft.remoteId}", error)
                emitToast(error.toUserMessage(if (isCreateMode) "创建失败，请检查网络或密钥" else "保存失败，请检查网络或密钥"))
            }
        }
    }

    fun toggleTodo(todo: Todo) {
        val remoteId = todo.remoteId ?: return
        viewModelScope.launch {
            Log.d(TAG, "toggleTodo remoteId=$remoteId")
            runCatching { cloudTodoStore.toggleCompleted(remoteId) }
                .onFailure { error ->
                    Log.e(TAG, "toggleTodo failed remoteId=$remoteId", error)
                    emitToast(error.toUserMessage("状态切换失败"))
                }
        }
    }

    fun deleteTodo(todo: Todo) {
        val remoteId = todo.remoteId ?: return
        viewModelScope.launch {
            Log.d(TAG, "deleteTodo remoteId=$remoteId")
            runCatching { cloudTodoStore.deleteTodo(remoteId) }
                .onSuccess {
                    if (editDraft.value?.remoteId == remoteId) {
                        editDraft.value = null
                    }
                    emitToast("已删除待办")
                }
                .onFailure { error ->
                    Log.e(TAG, "deleteTodo failed remoteId=$remoteId", error)
                    emitToast(error.toUserMessage("删除失败"))
                }
        }
    }

    fun refreshDevicesManually() {
        refreshDevices(reason = "manual_refresh_devices", showConfigToast = true, showFailureToast = true)
    }

    fun setPlatformEnabled(value: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePlatformEnabled(value)
            if (value) {
                syncScheduler.scheduleRecurringSync(settingsRepository.settings.first().syncIntervalSeconds)
            } else {
                syncScheduler.cancelRecurringSync()
                cloudTodoStore.clearCloudState()
            }
            widgetUpdater.refreshAllAsync()
        }
    }

    fun commitPlatformUrl(value: String) {
        val normalized = value.normalizePlatformUrlOrDefault()
        if (normalized.toHttpUrlOrNull() == null) {
            emitToast("平台地址格式不正确，请输入完整的 http 或 https 地址")
            return
        }
        viewModelScope.launch {
            settingsRepository.updatePlatformUrl(normalized)
            widgetUpdater.refreshAll()
        }
    }

    fun commitApiKey(value: String) {
        viewModelScope.launch {
            settingsRepository.updateApiKey(value.trim())
            widgetUpdater.refreshAll()
        }
    }

    fun setSyncIntervalSeconds(value: Int) {
        val safeValue = value.coerceIn(60, 600)
        viewModelScope.launch {
            settingsRepository.updateSyncIntervalSeconds(safeValue)
            if (settingsRepository.settings.first().platformEnabled) {
                syncScheduler.scheduleRecurringSync(safeValue)
            }
        }
    }

    fun setThemeMode(value: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.updateThemeMode(value)
        }
    }

    fun setTodoTextSize(value: TodoTextSize) {
        viewModelScope.launch {
            settingsRepository.updateTodoTextSize(value)
        }
    }

    fun setAutoFocusCreateTitle(value: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateAutoFocusCreateTitle(value)
        }
    }

    fun setDeepseekApiKey(value: String) {
        viewModelScope.launch {
            settingsRepository.updateDeepseekApiKey(value.trim())
        }
    }

    /**
     * 点「测试连接」：先把框里现在这串存下来，再拿它去打余额接口。
     * 顺手把「测试通过」这一事实写进状态 —— 用户不用录一段话才知道密钥对不对。
     */
    fun checkDeepseekKey(rawKey: String) {
        val key = rawKey.trim()
        if (key.isBlank()) {
            deepseekTest.value = DeepseekTestState(message = "先把密钥填上", ok = false)
            return
        }
        if (deepseekTest.value.testing) return
        viewModelScope.launch {
            deepseekTest.value = DeepseekTestState(testing = true)
            runCatching {
                settingsRepository.updateDeepseekApiKey(key)
                deepSeekClient.checkKey(key)
            }.onSuccess { status ->
                Log.d(TAG, "checkDeepseekKey ok=${status.ok} msg=${status.message}")
                deepseekTest.value = DeepseekTestState(message = status.message, ok = status.ok)
            }.onFailure { error ->
                Log.e(TAG, "checkDeepseekKey failed", error)
                deepseekTest.value = DeepseekTestState(
                    message = error.message ?: "测试失败",
                    ok = false,
                )
            }
        }
    }

    /** 改了密钥就把上次的测试结论清掉，免得「连接正常」挂在旧密钥上骗人 */
    fun clearDeepseekTest() {
        if (deepseekTest.value != DeepseekTestState()) {
            deepseekTest.value = DeepseekTestState()
        }
    }

    fun setVoiceFastMode(value: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateVoiceFastMode(value)
        }
    }

    fun setVoiceLogEnabled(value: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateVoiceLogEnabled(value)
        }
    }

    fun refreshVoiceLogSummary() {
        viewModelScope.launch {
            _voiceLogSummary.value = withContext(Dispatchers.IO) { voiceLogStore.summary() }
        }
    }

    /** 导出语料 zip 到手机 Download 目录，方便拿回来做效果比对 */
    fun exportVoiceLog() {
        viewModelScope.launch {
            val message = withContext(Dispatchers.IO) { voiceLogStore.exportZip() }
            emitToast(message)
            refreshVoiceLogSummary()
        }
    }

    /**
     * 按住说话：按下去开始，松手停。
     *
     * 坑在启动是异步的（要读设置、开麦克风，几十毫秒）。手快的话松手会比启动先到，
     * 那时 state 还是 Idle，直接调 stop 会被 return 掉，录音就永远停不下来。
     * 所以用 voiceReleasePending 记住「人已经松手了」，等启动完成立刻补一刀。
     */
    fun onVoicePress() {
        if (voicePressActive) return
        if (_voiceState.value !is VoiceUiState.Idle) return
        voicePressActive = true
        voiceReleasePending = false
        viewModelScope.launch {
            val started = startVoiceRecordingNow()
            voicePressActive = false
            if (started && voiceReleasePending) {
                voiceReleasePending = false
                stopVoiceAndTranscribe()
            }
        }
    }

    fun onVoiceRelease() {
        when {
            _voiceState.value is VoiceUiState.Recording -> stopVoiceAndTranscribe()
            voicePressActive -> voiceReleasePending = true
            else -> Unit
        }
    }

    /** @return 是否真的开始录了。没开始就别指望 stop 能收到东西 */
    private suspend fun startVoiceRecordingNow(): Boolean {
        val settings = settingsRepository.settings.first()
        if (settings.deepseekApiKey.isBlank()) {
            emitToast("先在设置里填写 DeepSeek 密钥")
            return false
        }
        if (!settings.hasCloudConfig()) {
            emitToast("先完成平台配置，语音只负责输入，入库还得靠平台")
            return false
        }
        if (!voiceRecorder.start()) {
            emitToast("麦克风打不开，可能被别的应用占用了")
            return false
        }
        voiceStamp = voiceLogStore.nowStamp()
        _voiceState.value = VoiceUiState.Recording
        voiceTimerJob?.cancel()
        voiceTimerJob = viewModelScope.launch {
            delay(MAX_VOICE_MS)
            if (_voiceState.value is VoiceUiState.Recording) {
                emitToast("已经 60 秒，先按这段识别")
                stopVoiceAndTranscribe()
            }
        }
        return true
    }

    fun stopVoiceAndTranscribe() {
        if (_voiceState.value !is VoiceUiState.Recording) return
        voiceTimerJob?.cancel()
        val clip = voiceRecorder.stop()
        if (clip == null || clip.durationMs < 300L) {
            _voiceState.value = VoiceUiState.Idle
            emitToast("没录到声音")
            return
        }
        _voiceState.value = VoiceUiState.Transcribing
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val settings = settingsRepository.settings.first()
            val stamp = voiceStamp ?: voiceLogStore.nowStamp()
            val audioName = if (settings.voiceLogEnabled) {
                withContext(Dispatchers.IO) { voiceLogStore.saveAudio(clip.wav, stamp) }
            } else {
                null
            }
            var raw = ""
            runCatching {
                raw = deepSeekClient.transcribe(settings.deepseekApiKey, clip.wav)
                deepSeekClient.polish(settings.deepseekApiKey, raw).title
            }.onSuccess { title ->
                Log.d(TAG, "voice ok dur=${clip.durationMs} raw=$raw title=$title")
                if (settings.voiceLogEnabled) {
                    voiceLogStore.append(
                        VoiceLogStore.Entry(
                            at = LocalDateTime.now().toString(),
                            durationMs = clip.durationMs,
                            asrText = raw,
                            title = title,
                            fastMode = settings.voiceFastMode,
                            audio = audioName,
                            latencyMs = System.currentTimeMillis() - startedAt,
                        ),
                    )
                    refreshVoiceLogSummary()
                }
                if (settings.voiceFastMode) {
                    _voiceState.value = VoiceUiState.Idle
                    createVoiceTodo(title)
                } else {
                    _voiceState.value = VoiceUiState.Preview(rawText = raw, title = title)
                }
            }.onFailure { error ->
                Log.e(TAG, "voice failed", error)
                if (settings.voiceLogEnabled) {
                    voiceLogStore.append(
                        VoiceLogStore.Entry(
                            at = LocalDateTime.now().toString(),
                            durationMs = clip.durationMs,
                            asrText = raw,
                            title = "",
                            fastMode = settings.voiceFastMode,
                            audio = audioName,
                            latencyMs = System.currentTimeMillis() - startedAt,
                            error = error.message ?: "unknown",
                        ),
                    )
                    refreshVoiceLogSummary()
                }
                _voiceState.value = VoiceUiState.Idle
                emitToast(error.message ?: "语音识别失败")
            }
        }
    }

    fun cancelVoiceRecording() {
        voiceTimerJob?.cancel()
        voiceRecorder.cancel()
        _voiceState.value = VoiceUiState.Idle
    }

    fun dismissVoicePreview() {
        _voiceState.value = VoiceUiState.Idle
    }

    fun saveVoiceTitle(title: String) {
        val preview = _voiceState.value as? VoiceUiState.Preview ?: return
        val finalTitle = title.trim().ifBlank { preview.title.trim() }
        if (finalTitle.isBlank()) {
            emitToast("标题不能为空")
            return
        }
        _voiceState.value = VoiceUiState.Idle
        createVoiceTodo(finalTitle)
    }

    private fun createVoiceTodo(title: String) {
        viewModelScope.launch {
            runCatching {
                cloudTodoStore.createTodo(
                    TodoDraftInput(
                        title = title,
                        description = "",
                        dueDate = null,
                        dueTime = null,
                        repeatType = RepeatType.NONE,
                        repeatWeekday = null,
                        repeatMonth = null,
                        repeatDay = null,
                        priority = 0,
                        deviceId = null,
                    ),
                )
            }.onSuccess {
                emitToast("已添加：$title")
                widgetUpdater.refreshAllAsync()
            }.onFailure { error ->
                Log.e(TAG, "createVoiceTodo failed", error)
                emitToast(error.toUserMessage("创建失败，检查网络或平台密钥"))
            }
        }
    }

    override fun onCleared() {
        voiceRecorder.cancel()
        super.onCleared()
    }

    fun setWidgetThemeMode(value: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.updateWidgetThemeMode(value)
            widgetUpdater.refreshAll()
        }
    }

    fun setWidgetTransparency(value: Float) {
        viewModelScope.launch {
            settingsRepository.updateWidgetTransparency(value.coerceIn(0f, 0.9f))
            widgetUpdater.refreshAll()
        }
    }

    fun setWidgetColorfulTextEnabled(value: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateWidgetColorfulTextEnabled(value)
            widgetUpdater.refreshAll()
        }
    }

    fun testPlatformConnection(platformUrl: String, apiKey: String) {
        val normalizedUrl = platformUrl.normalizePlatformUrlOrDefault()
        if (normalizedUrl.toHttpUrlOrNull() == null) {
            emitToast("平台地址格式不正确，请输入完整的 http 或 https 地址")
            return
        }
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            if (!settings.platformEnabled) {
                emitToast("请先开启接入平台")
                return@launch
            }
            testingConnection.value = true
            runCatching {
                settingsRepository.updatePlatformUrl(normalizedUrl)
                settingsRepository.updateApiKey(apiKey.trim())
                cloudTodoStore.refreshDevices(reason = "test_connection", clearOnFailure = true)
            }.onSuccess { devices ->
                persistSelectedDeviceAlias(
                    selectedDeviceId = settingsRepository.settings.first().selectedDeviceId,
                    devices = devices,
                )
                emitToast("连接成功，正在切换到设备页面")
                emitNavigate(AppRoute.DEVICE_SWITCH.route)
            }.onFailure { error ->
                Log.e(TAG, "testPlatformConnection failed", error)
                emitToast("同步失败，请检查密钥是否正确")
            }
            testingConnection.value = false
        }
    }

    fun selectDevice(deviceId: String) {
        viewModelScope.launch {
            runCatching {
                val selectedDeviceName = cloudTodoStore.devices.value
                    .firstOrNull { it.deviceId == deviceId }
                    ?.alias
                    ?: deviceId
                settingsRepository.updateSelectedDeviceId(deviceId)
                settingsRepository.updateSelectedDeviceName(selectedDeviceName)
                refreshDevicesInternal(
                    reason = "select_device",
                    showConfigToast = false,
                    showFailureToast = false,
                )
                refreshTodosInternal(
                    reason = "select_device",
                    showConfigToast = false,
                    showFailureToast = true,
                )
            }.onSuccess {
                emitNavigate(AppRoute.TODOS.route)
                emitToast("已切换设备")
                widgetUpdater.refreshAllAsync()
            }.onFailure { error ->
                Log.e(TAG, "selectDevice failed deviceId=$deviceId", error)
                emitToast(error.toUserMessage("切换设备失败"))
            }
        }
    }

    private fun refreshTodos(
        reason: String,
        showConfigToast: Boolean,
        showFailureToast: Boolean,
    ) {
        viewModelScope.launch {
            refreshTodosInternal(reason, showConfigToast, showFailureToast)
        }
    }

    private fun refreshDevices(
        reason: String,
        showConfigToast: Boolean,
        showFailureToast: Boolean,
    ) {
        viewModelScope.launch {
            refreshDevicesInternal(reason, showConfigToast, showFailureToast)
        }
    }

    private suspend fun refreshTodosInternal(
        reason: String,
        showConfigToast: Boolean,
        showFailureToast: Boolean,
    ) {
        val settings = settingsRepository.settings.first()
        if (!settings.hasCloudConfig()) {
            cloudTodoStore.clearCloudState()
            if (showConfigToast) {
                emitToast("请先在设置中心填写平台地址和 API 密钥")
            }
            return
        }
        refreshingTodos.value = true
        // 失败不清理已有列表：界面要留着上次的快照，切成只读给用户看，
        // 而不是把列表刷成空白再弹一句"同步失败"。
        runCatching { cloudTodoStore.refreshTodos(reason = reason, clearOnFailure = false) }
            .onSuccess {
                consecutiveFailures = 0
                cloudUnreachable.value = false
            }
            .onFailure { error ->
                Log.e(TAG, "refreshTodosInternal failed reason=$reason", error)
                consecutiveFailures++
                // 断网是确凿的，立刻切；网通但请求失败，给一次机会，连挂两次才认
                if (!networkMonitor.isOnline.value || consecutiveFailures >= 2) {
                    cloudUnreachable.value = true
                }
                if (showFailureToast) {
                    emitToast(error.toUserMessage("同步失败，已转为离线只读"))
                }
            }
        refreshingTodos.value = false
    }

    private suspend fun refreshDevicesInternal(
        reason: String,
        showConfigToast: Boolean,
        showFailureToast: Boolean,
    ) {
        val settings = settingsRepository.settings.first()
        if (!settings.hasCloudConfig()) {
            cloudTodoStore.clearCloudState()
            if (showConfigToast) {
                emitToast("请先在设置中心填写平台地址和 API 密钥")
            }
            return
        }
        refreshingDevices.value = true
        runCatching { cloudTodoStore.refreshDevices(reason = reason, clearOnFailure = false) }
            .onSuccess { devices ->
                persistSelectedDeviceAlias(settings.selectedDeviceId, devices)
            }
            .onFailure { error ->
                Log.e(TAG, "refreshDevicesInternal failed reason=$reason", error)
                if (showFailureToast) {
                    emitToast(error.toUserMessage("获取设备失败，请检查网络或密钥"))
                }
            }
        refreshingDevices.value = false
    }

    private suspend fun persistSelectedDeviceAlias(
        selectedDeviceId: String?,
        devices: List<com.passheep.sticky_note.core.model.Device>,
    ) {
        if (selectedDeviceId.isNullOrBlank()) {
            return
        }
        devices.firstOrNull { it.deviceId == selectedDeviceId }?.alias?.let { alias ->
            settingsRepository.updateSelectedDeviceName(alias)
        }
    }

    private fun emitToast(message: String) {
        mutableEvents.tryEmit(MainEvent.Toast(message))
    }

    private fun emitNavigate(route: String) {
        mutableEvents.tryEmit(MainEvent.Navigate(route))
    }

    private companion object {
        const val TAG = "StickyNoteVM"

        /** 单段录音上限：ASR 支持 120 秒，但待办一句话用不到那么长 */
        const val MAX_VOICE_MS = 60_000L
    }
}

private data class PartialUiState(
    val settings: AppSettings,
    val todos: List<Todo>,
    val devices: List<com.passheep.sticky_note.core.model.Device>,
    val filter: TodoFilter,
    val isRefreshingTodos: Boolean,
)

private fun AppSettings.hasCloudConfig(): Boolean =
    platformEnabled && platformUrl.normalizePlatformUrlOrDefault().isNotBlank() && apiKey.isNotBlank()


/**
 * 新建待办的空白草稿：不带任何默认截止日期。
 */
private fun newTodoDraft(deviceName: String): TodoEditDraft = TodoEditDraft(
    dueDate = null,
    deviceName = deviceName,
    createdAtLabel = "创建后生成",
    isCreateMode = true,
)

private fun String.normalizePlatformUrl(): String = trim().trimEnd('/')

private fun String.normalizePlatformUrlOrDefault(): String =
    normalizePlatformUrl().ifBlank { DEFAULT_PLATFORM_URL }

/**
 * 异常 → 可读文案。
 *
 * 序列化/JSON 解析失败一律给默认中文提示：这类异常的 message 是一长串英文
 * （"Unexpected JSON token at offset ... JSON input: ..."），直接弹给用户等于乱码，
 * 而且这种失败往往发生在服务端已经写入之后，提示"失败"本来就会误导。
 * 具体原因仍然由调用处 Log.e 落到 logcat。
 */
private fun Throwable.toUserMessage(defaultMessage: String): String {
    if (this is kotlinx.serialization.SerializationException ||
        cause is kotlinx.serialization.SerializationException ||
        message?.contains("Unexpected JSON token") == true
    ) {
        return defaultMessage
    }
    return message?.takeIf { it.isNotBlank() } ?: defaultMessage
}

private fun Todo.toEditorDraft(): TodoEditDraft = TodoEditDraft(
    localId = localId,
    remoteId = remoteId,
    title = title,
    description = description,
    dueDate = dueDate,
    dueTimeText = dueTime?.toString().orEmpty(),
    priority = priority,
    repeatType = repeatType,
    repeatWeekday = repeatWeekday,
    repeatMonth = repeatMonth,
    repeatDay = repeatDay,
    deviceName = deviceName.orEmpty(),
    createdAtLabel = remoteCreateDate
        ?.takeIf { it.isNotBlank() }
        ?: Instant.ofEpochMilli(createdAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDateTime()
            .toString()
            .replace('T', ' '),
    isCreateMode = false,
).normalized()

private fun TodoEditDraft.toTodoDraftInput(): TodoDraftInput {
    require(title.trim().isNotBlank()) { "请输入待办标题" }
    when (repeatType) {
        RepeatType.WEEKLY -> require(repeatWeekday != null) { "每周重复需要选择周几" }
        RepeatType.MONTHLY -> require(repeatDay in 1..31) { "每月重复需要选择 1-31 号" }
        RepeatType.YEARLY -> {
            require(repeatMonth in 1..12) { "每年重复需要选择 1-12 月" }
            require(repeatDay in 1..31) { "每年重复需要选择 1-31 号" }
        }

        else -> Unit
    }
    return TodoDraftInput(
        title = title.trim(),
        description = description.trim(),
        dueDate = dueDate,
        dueTime = dueTimeText.trim().takeIf { it.isNotEmpty() }?.parseTime("时间格式请使用 HH:mm"),
        repeatType = repeatType,
        repeatWeekday = if (repeatType == RepeatType.WEEKLY) repeatWeekday else null,
        repeatMonth = if (repeatType == RepeatType.YEARLY) repeatMonth else null,
        repeatDay = if (repeatType == RepeatType.MONTHLY || repeatType == RepeatType.YEARLY) repeatDay else null,
        priority = priority.coerceIn(0, 2),
        deviceId = null,
    )
}

private fun TodoEditDraft.normalized(): TodoEditDraft {
    val sourceDate = dueDate ?: LocalDate.now()
    return when (repeatType) {
        RepeatType.WEEKLY -> copy(
            repeatWeekday = repeatWeekday ?: sourceDate.toWeekdayValue(),
            repeatMonth = null,
            repeatDay = null,
        )

        RepeatType.MONTHLY -> copy(
            repeatWeekday = null,
            repeatMonth = null,
            repeatDay = repeatDay ?: sourceDate.dayOfMonth,
        )

        RepeatType.YEARLY -> copy(
            repeatWeekday = null,
            repeatMonth = repeatMonth ?: sourceDate.monthValue,
            repeatDay = repeatDay ?: sourceDate.dayOfMonth,
        )

        RepeatType.DAILY, RepeatType.NONE -> copy(
            repeatWeekday = null,
            repeatMonth = null,
            repeatDay = null,
        )

        null -> copy(
            repeatWeekday = null,
            repeatMonth = null,
            repeatDay = null,
        )
    }
}

private fun LocalDate.toWeekdayValue(): Int = dayOfWeek.value % 7

private fun String.parseTime(errorMessage: String): LocalTime = try {
    LocalTime.parse(this)
} catch (_: DateTimeParseException) {
    error(errorMessage)
}


