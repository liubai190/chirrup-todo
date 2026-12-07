@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.passheep.sticky_note.core.model.Device
import com.passheep.sticky_note.core.model.RepeatType
import com.passheep.sticky_note.core.model.Todo
import com.passheep.sticky_note.core.settings.ThemeMode
import com.passheep.sticky_note.core.settings.TodoTextSize
import com.passheep.sticky_note.voice.VoiceLogStore
import com.passheep.sticky_note.voice.VoiceUiState
import com.passheep.sticky_note.widget.requestPinStickyNoteWidget
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow

private val TodoPendingColor = Color(0xFF000000)
private val TodoCompletedColor = Color(0xFF047857)
private val TimeOptions = buildList {
    for (hour in 0..23) {
        add(String.format("%02d:00", hour))
        add(String.format("%02d:30", hour))
    }
}
private val LastSyncFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val BeijingZoneId: ZoneId = ZoneId.of("Asia/Shanghai")

private val PanelBackground: Color
    @Composable get() = if (isPanelDarkTheme()) Color(0xFF121A28) else Color.White

private val PanelTextPrimary: Color
    @Composable get() = MaterialTheme.colorScheme.onSurface

private val PanelTextSecondary: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

private val PanelBorder: Color
    @Composable get() = if (isPanelDarkTheme()) MaterialTheme.colorScheme.outline.copy(alpha = 0.42f) else Color(0xFFE5E7EB)

private val PanelBorderStrong: Color
    @Composable get() = if (isPanelDarkTheme()) MaterialTheme.colorScheme.outline.copy(alpha = 0.62f) else Color(0xFFD1D5DB)

/** 语音波形：浅色主题下用深灰，深色主题下反过来 */
private val VoiceWaveColor: Color
    @Composable get() = if (isPanelDarkTheme()) Color(0xFFE4E4E7) else Color(0xFF52525B)

/** 密钥测试通过：浅色底用深绿，深色底用亮绿，两边都看得清 */
private val DeepseekOkGreen: Color
    @Composable get() = if (isPanelDarkTheme()) Color(0xFF6EE7A8) else Color(0xFF1B7F4B)

/** 待办行分隔虚线：直接中性灰，比边框色明显 */
private val TodoDividerColor: Color
    @Composable get() = if (isPanelDarkTheme()) MaterialTheme.colorScheme.outline.copy(alpha = 0.85f) else Color(0xFF9E9E9E)

@Composable
fun StickyNoteAppShell(
    navController: NavHostController,
    currentRoute: String,
    uiState: AppUiState,
    onPageEntered: (String) -> Unit,
    onFilterChange: (TodoFilter) -> Unit,
    settingsPageRequest: Int,
    onOpenQuickEditor: () -> Unit,
    onOpenTodo: (Todo) -> Unit,
    onDismissEditor: () -> Unit,
    onUpdateEditor: ((TodoEditDraft) -> TodoEditDraft) -> Unit,
    onSaveEditor: () -> Unit,
    onToggleTodo: (Todo) -> Unit,
    onDeleteTodo: (Todo) -> Unit,
    onSetPlatformEnabled: (Boolean) -> Unit,
    onCommitPlatformUrl: (String) -> Unit,
    onCommitApiKey: (String) -> Unit,
    onSetSyncIntervalSeconds: (Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetWidgetThemeMode: (ThemeMode) -> Unit,
    onSetWidgetTransparency: (Float) -> Unit,
    onSetWidgetColorfulTextEnabled: (Boolean) -> Unit,
    onSetTodoTextSize: (TodoTextSize) -> Unit,
    onSetAutoFocusCreateTitle: (Boolean) -> Unit,
    onTestPlatformConnection: (String, String) -> Unit,
    onRefreshDevices: () -> Unit,
    onSelectDevice: (String) -> Unit,
    voiceState: VoiceUiState,
    voiceAmplitude: StateFlow<Float>,
    voiceLogSummary: VoiceLogStore.Summary,
    onVoicePress: () -> Unit,
    onVoiceRelease: () -> Unit,
    onVoiceDismiss: () -> Unit,
    onVoiceSave: (String) -> Unit,
    onSetDeepseekApiKey: (String) -> Unit,
    onSetVoiceFastMode: (Boolean) -> Unit,
    onSetVoiceLogEnabled: (Boolean) -> Unit,
    onExportVoiceLog: () -> Unit,
    onTestDeepseekKey: (String) -> Unit,
    onClearDeepseekTest: () -> Unit,
) {
    LaunchedEffect(currentRoute) {
        onPageEntered(currentRoute)
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            // 待办页不再有顶部栏（原 ☰ / 标题 / 设备名均已移除），其它页保留返回栏
            if (currentRoute != AppRoute.TODOS.route) {
                TopAppBar(
                    title = {
                        Text(
                            text = AppRoute.entries.firstOrNull { it.route == currentRoute }?.title ?: "极雀待办",
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        AppBackdrop(
            modifier = Modifier.padding(innerPadding),
            showDecor = currentRoute != AppRoute.TODOS.route,
        ) {
            NavHost(
                navController = navController,
                startDestination = AppRoute.TODOS.route,
            ) {
                composable(AppRoute.TODOS.route) {
                    TodosPage(
                        uiState = uiState,
                        todoTextSize = uiState.todoTextSize,
                        voiceState = voiceState,
                        voiceAmplitude = voiceAmplitude,
                        onFilterChange = onFilterChange,
                        settingsPageRequest = settingsPageRequest,
                        onSettingsPageEntered = { onPageEntered(AppRoute.SETTINGS.route) },
                        onOpenDeviceSwitch = { navController.navigatePush(AppRoute.DEVICE_SWITCH.route) },
                        onOpenApiSettings = { navController.navigatePush(AppRoute.API_SETTINGS.route) },
                        onOpenStyleSettings = { navController.navigatePush(AppRoute.STYLE_SETTINGS.route) },
                        onOpenAbout = { navController.navigatePush(AppRoute.ABOUT.route) },
                        onOpenQuickEditor = onOpenQuickEditor,
                        onOpenTodo = onOpenTodo,
                        onDismissEditor = onDismissEditor,
                        onUpdateEditor = onUpdateEditor,
                        onSaveEditor = onSaveEditor,
                        onToggleTodo = onToggleTodo,
                        onDeleteTodo = onDeleteTodo,
                        onVoicePress = onVoicePress,
                        onVoiceRelease = onVoiceRelease,
                        onVoiceDismiss = onVoiceDismiss,
                        onVoiceSave = onVoiceSave,
                    )
                }
                composable(AppRoute.API_SETTINGS.route) {
                    ApiSettingsPage(
                        uiState = uiState,
                        onSetPlatformEnabled = onSetPlatformEnabled,
                        onCommitPlatformUrl = onCommitPlatformUrl,
                        onCommitApiKey = onCommitApiKey,
                        onSetSyncIntervalSeconds = onSetSyncIntervalSeconds,
                        onTestPlatformConnection = onTestPlatformConnection,
                        voiceLogSummary = voiceLogSummary,
                        onSetDeepseekApiKey = onSetDeepseekApiKey,
                        onSetVoiceFastMode = onSetVoiceFastMode,
                        onSetVoiceLogEnabled = onSetVoiceLogEnabled,
                        onExportVoiceLog = onExportVoiceLog,
                        onTestDeepseekKey = onTestDeepseekKey,
                        onClearDeepseekTest = onClearDeepseekTest,
                    )
                }
                composable(AppRoute.STYLE_SETTINGS.route) {
                    StyleSettingsPage(
                        uiState = uiState,
                        onSetTodoTextSize = onSetTodoTextSize,
                        onSetAutoFocusCreateTitle = onSetAutoFocusCreateTitle,
                        onSetThemeMode = onSetThemeMode,
                        onSetWidgetThemeMode = onSetWidgetThemeMode,
                        onSetWidgetTransparency = onSetWidgetTransparency,
                        onSetWidgetColorfulTextEnabled = onSetWidgetColorfulTextEnabled,
                    )
                }
                composable(AppRoute.DEVICE_SWITCH.route) {
                    DeviceSwitchPage(
                        uiState = uiState,
                        onRefreshDevices = onRefreshDevices,
                        onSelectDevice = onSelectDevice,
                    )
                }
                composable(AppRoute.ABOUT.route) {
                    AboutPage()
                }
            }
        }
    }
}

@Composable
private fun AppBackdrop(
    modifier: Modifier = Modifier,
    showDecor: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val backgroundModifier = if (showDecor) {
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f),
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            )
    } else {
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    }
    Box(
        modifier = backgroundModifier,
    ) {
        if (showDecor) {
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .align(Alignment.TopEnd)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                                Color.Transparent,
                            ),
                        ),
                        shape = CircleShape,
                    ),
            )
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .align(Alignment.BottomStart)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                Color.Transparent,
                            ),
                        ),
                        shape = CircleShape,
                    ),
            )
        }
        content()
    }
}

private fun NavHostController.navigatePush(route: String) {
    // 应用内逐级跳转：保留返回栈，返回时回到上一页（待办 → 设置 → 切换设备/关于）
    navigate(route) {
        launchSingleTop = true
    }
}

private fun Long.toLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

private fun Int.toPriorityLabel(): String = when (this) {
    2 -> "紧急"
    1 -> "重要"
    else -> "普通"
}

private fun RepeatType?.toRepeatTypeLabel(): String = when (this) {
    null -> "不设置"
    RepeatType.NONE -> "不重复"
    RepeatType.DAILY -> "每天"
    RepeatType.WEEKLY -> "每周"
    RepeatType.MONTHLY -> "每月"
    RepeatType.YEARLY -> "每年"
}

private fun LocalDate.toTodoDueDateLabel(): String {
    val today = LocalDate.now(BeijingZoneId)
    return when (this) {
        today -> "今天"
        today.plusDays(1) -> "明天"
        else -> toString()
    }
}

private fun Todo.dueDateTimeLabel(): String = buildString {
    if (dueDate != null) {
        append(dueDate.toTodoDueDateLabel())
        if (dueTime != null) {
            append(" ")
            append(dueTime)
        }
    } else if (dueTime != null) {
        append(dueTime)
    }
}

private fun Todo.repeatSummaryLabel(): String? = when (repeatType) {
    RepeatType.DAILY -> "每天"
    RepeatType.WEEKLY -> "每周${(repeatWeekday ?: dueDate?.dayOfWeek?.value?.rem(7) ?: 0).toWeekdayLabel()}"
    RepeatType.MONTHLY -> repeatDay?.let { "每月${it}号" } ?: "每月"
    RepeatType.YEARLY -> when {
        repeatMonth != null && repeatDay != null -> "每年${repeatMonth}月${repeatDay}日"
        repeatMonth != null -> "每年${repeatMonth}月"
        repeatDay != null -> "每年${repeatDay}日"
        else -> "每年"
    }

    else -> null
}

private fun Todo.metaSummaryLabel(): String = buildList {
    repeatSummaryLabel()?.let(::add)
    dueDateTimeLabel().takeIf { it.isNotBlank() }?.let(::add)
}.joinToString(" · ")

private fun Int.toPriorityColor(): Color = when (this) {
    2 -> Color(0xFFDC2626)
    1 -> Color(0xFFD97706)
    else -> Color(0xFF475569)
}

private fun LocalDate.toBeijingEpochMillis(): Long =
    atStartOfDay(BeijingZoneId).toInstant().toEpochMilli()

private fun Long.toBeijingLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(BeijingZoneId).toLocalDate()

private fun LocalDate.toDatePickerUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toDatePickerLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun LocalDate?.quickDateLabel(): String {
    val today = LocalDate.now(BeijingZoneId)
    return when (this) {
        null -> "不设置"
        today -> "今天"
        today.plusDays(1) -> "明天"
        else -> toString()
    }
}

private fun Long?.toLastSyncLabel(): String {
    if (this == null) return "暂未同步"
    return Instant.ofEpochMilli(this)
        .atZone(BeijingZoneId)
        .toLocalDateTime()
        .format(LastSyncFormatter)
}

/** 底部离线提示上的时刻：只到分钟，省掉年份 */
private val OfflineStampFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

private fun Long?.toOfflineStampLabel(): String {
    if (this == null) return "从未同步"
    return Instant.ofEpochMilli(this)
        .atZone(BeijingZoneId)
        .toLocalDateTime()
        .format(OfflineStampFormatter)
}

/**
 * 离线提示：占语音波形那一格（左下、贴底）。
 * 离线时录不了音，波形本来就不会出现，两者不会打架。
 */
@Composable
private fun OfflineBadge(
    lastSyncAtMillis: Long?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 42.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(PanelBackground)
            .border(1.dp, PanelBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(PanelTextSecondary),
        )
        Text(
            text = "离线 · 上次同步 ${lastSyncAtMillis.toOfflineStampLabel()}",
            modifier = Modifier.padding(start = 8.dp),
            color = PanelTextSecondary,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/**
 * 下拉新建的手势接管：列表已经在顶部之后继续往下拽，累计距离超过阈值就触发一次新建。
 * 只累计手指拖动（UserInput）产生的距离，松手后清零，避免惯性滑动误触发。
 */
private class PullToCreateConnection(
    private val thresholdPx: Float,
    private val enabled: () -> Boolean = { true },
    private val onTrigger: () -> Unit,
) : NestedScrollConnection {
    private var pulled = 0f
    private var fired = false

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (!enabled()) {
            pulled = 0f
            return Offset.Zero
        }
        if (available.y > 0f) {
            if (!fired) {
                pulled += available.y
                if (pulled >= thresholdPx) {
                    fired = true
                    onTrigger()
                }
            }
        } else if (available.y < 0f) {
            pulled = 0f
        }
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        pulled = 0f
        fired = false
        return Velocity.Zero
    }
}

@Composable
private fun TodosPage(
    uiState: AppUiState,
    todoTextSize: TodoTextSize,
    voiceState: VoiceUiState,
    voiceAmplitude: StateFlow<Float>,
    onFilterChange: (TodoFilter) -> Unit,
    settingsPageRequest: Int,
    onSettingsPageEntered: () -> Unit,
    onOpenDeviceSwitch: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onOpenStyleSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenQuickEditor: () -> Unit,
    onOpenTodo: (Todo) -> Unit,
    onDismissEditor: () -> Unit,
    onUpdateEditor: ((TodoEditDraft) -> TodoEditDraft) -> Unit,
    onSaveEditor: () -> Unit,
    onToggleTodo: (Todo) -> Unit,
    onDeleteTodo: (Todo) -> Unit,
    onVoicePress: () -> Unit,
    onVoiceRelease: () -> Unit,
    onVoiceDismiss: () -> Unit,
    onVoiceSave: (String) -> Unit,
) {
    var showEditDatePicker by rememberSaveable { mutableStateOf(false) }
    // 离线只读：点开的详情放在本地 state，不进编辑草稿，避免误以为能改
    var readOnlyTodo by remember { mutableStateOf<Todo?>(null) }
    val scope = rememberCoroutineScope()

    // 三页从左到右：所有项（全部）→ 待办项（未完成）→ 设置中心。
    // 设置在最后一页，左滑可进、右滑可回；页面本身不再有标题栏，靠翻页退回去。
    // 停在「未完成」（第 1 页），左边是全部，右边是设置。
    val filterPages = remember { listOf(TodoFilter.ALL, TodoFilter.ACTIVE) }
    val settingsPageIndex = filterPages.size
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { filterPages.size + 1 })

    LaunchedEffect(pagerState.currentPage) {
        filterPages.getOrNull(pagerState.currentPage)?.let(onFilterChange)
    }
    // 翻到设置页才刷新一次语音日志摘要（原来靠进入 settings 路由触发）
    val settingsEntered by rememberUpdatedState(onSettingsPageEntered)
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage == settingsPageIndex) settingsEntered()
    }
    // 外部（小组件、托盘菜单）要打开设置：把翻页器拨到最后一页
    LaunchedEffect(settingsPageRequest) {
        if (settingsPageRequest > 0) pagerState.animateScrollToPage(settingsPageIndex)
    }

    // 设置页没有标题栏了，实体返回键先退回待办，别一下把 App 关了
    BackHandler(enabled = pagerState.settledPage == settingsPageIndex) {
        scope.launch { pagerState.animateScrollToPage(settingsPageIndex - 1) }
    }

    // 下拉新建：列表已经在顶部还继续往下拽，累计超过 60dp 就打开新建。
    // Material3 自带的下拉刷新阈值写死在 80dp，这里自己接管手势，方便单独调距离。
    val pullThresholdPx = with(LocalDensity.current) { 60.dp.toPx() }
    val openEditor by rememberUpdatedState(onOpenQuickEditor)
    // 离线只读时下拉不新建：remember 里的 lambda 读的是这个实时值，不能直接捕 uiState
    val offlineNow by rememberUpdatedState(uiState.isOffline)
    val pullToCreate = remember(pullThresholdPx) {
        // 设置页不该被下拉新建抢手势；离线也不该新建
        PullToCreateConnection(
            thresholdPx = pullThresholdPx,
            enabled = { pagerState.currentPage != settingsPageIndex && !offlineNow },
            onTrigger = { openEditor() },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .nestedScroll(pullToCreate),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            if (page == settingsPageIndex) {
                SettingsPage(
                    uiState = uiState,
                    onOpenDeviceSwitch = onOpenDeviceSwitch,
                    onOpenApiSettings = onOpenApiSettings,
                    onOpenStyleSettings = onOpenStyleSettings,
                    onOpenAbout = onOpenAbout,
                )
                return@HorizontalPager
            }
            val filter = filterPages[page]
            val pageTodos = remember(uiState.todos, filter) {
                when (filter) {
                    // 全部页：未完成置顶，组内保持原有顺序（sortedBy 是稳定排序）
                    TodoFilter.ALL -> uiState.todos.sortedBy { it.completed }
                    else -> uiState.todos.filter { !it.completed }
                }
            }
            val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                state = rememberLazyListState(),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    // 只给系统手势条留位置，不再为长按或悬浮按钮预留空白
                    bottom = bottomInset + 20.dp,
                ),
            ) {
                if (pageTodos.isEmpty()) {
                    val ready = uiState.isCloudReady
                    val offline = uiState.isOffline
                    item {
                        WhiteInfoCard(
                            title = when {
                                offline -> "离线，且这台设备没有本地快照"
                                !ready -> "请先完成平台配置"
                                filter == TodoFilter.ALL -> "还没有待办"
                                else -> "没有未完成的待办"
                            },
                            body = when {
                                offline -> "之前没在这个设备上成功同步过，联网后会自动拉取一次。"
                                ready -> "下拉页面即可新建一条待办，左滑进入设置中心。"
                                else -> "左滑进入设置中心，填写平台地址和 API 密钥后再选择设备。"
                            },
                        )
                    }
                } else {
                    itemsIndexed(
                        items = pageTodos,
                        key = { _, todo -> todo.localId },
                        contentType = { _, _ -> "todo" },
                    ) { index, todo ->
                        // 整块列表：首行顶部圆角、末行底部圆角；每一行（含最后一行）下面都画一条虚线
                        val isFirst = index == 0
                        val isLast = index == pageTodos.lastIndex
                        CloudTodoCard(
                            todo = todo,
                            textSize = todoTextSize,
                            shape = RoundedCornerShape(
                                topStart = if (isFirst) 20.dp else 0.dp,
                                topEnd = if (isFirst) 20.dp else 0.dp,
                                bottomStart = if (isLast) 20.dp else 0.dp,
                                bottomEnd = if (isLast) 20.dp else 0.dp,
                            ),
                            isLastRow = isLast,
                            readOnly = uiState.isOffline,
                            onOpen = { onOpenTodo(todo) },
                            onOpenReadOnly = { readOnlyTodo = todo },
                            onToggle = { onToggleTodo(todo) },
                        )
                    }
                }
            }
        }

        // 语音悬浮只在待办页出现，设置页不挂麦克风
        if (pagerState.currentPage != settingsPageIndex) {
            VoiceDock(
                state = voiceState,
                amplitude = voiceAmplitude,
                enabled = !uiState.isOffline,
                onPress = onVoicePress,
                onRelease = onVoiceRelease,
            )
            // 离线提示占的就是语音波形那一格：离线时录不了音，两者不会同时出现
            if (uiState.isOffline) {
                OfflineBadge(
                    lastSyncAtMillis = uiState.lastSyncAtMillis,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
        }
    }

    (voiceState as? VoiceUiState.Preview)?.let { preview ->
        VoicePreviewSheet(
            preview = preview,
            onDismiss = onVoiceDismiss,
            onSave = onVoiceSave,
        )
    }

    readOnlyTodo?.let { todo ->
        TodoReadOnlySheet(
            todo = todo,
            onDismiss = { readOnlyTodo = null },
        )
    }

    uiState.editDraft?.let { editor ->
        EditTodoSheet(
            draft = editor,
            onDismiss = onDismissEditor,
            onUpdate = onUpdateEditor,
            onSave = onSaveEditor,
            onDelete = {
                if (editor.remoteId == null) {
                    onDismissEditor()
                } else {
                    uiState.todos.firstOrNull { it.localId == editor.localId }?.let(onDeleteTodo)
                }
            },
            onShowDatePicker = { showEditDatePicker = true },
            autoFocusTitle = uiState.autoFocusCreateTitle,
        )
    }

    if (showEditDatePicker && uiState.editDraft != null) {
        val editDatePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.editDraft.dueDate
                ?.toDatePickerUtcMillis()
                ?: LocalDate.now(BeijingZoneId).toDatePickerUtcMillis(),
        )
        DatePickerDialog(
            onDismissRequest = { showEditDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateEditor { current ->
                            current.copy(dueDate = editDatePickerState.selectedDateMillis?.toDatePickerLocalDate())
                        }
                        showEditDatePicker = false
                    },
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                Row {
                    if (uiState.editDraft.dueDate != null) {
                        TextButton(
                            onClick = {
                                onUpdateEditor { current -> current.copy(dueDate = null) }
                                showEditDatePicker = false
                            },
                        ) {
                            Text("清空")
                        }
                    }
                    TextButton(onClick = { showEditDatePicker = false }) {
                        Text("取消")
                    }
                }
            },
        ) {
            DatePicker(state = editDatePickerState)
        }
    }
}

@Composable
private fun CloudTodoCard(
    todo: Todo,
    textSize: TodoTextSize,
    shape: RoundedCornerShape,
    isLastRow: Boolean,
    readOnly: Boolean = false,
    onOpen: () -> Unit,
    onOpenReadOnly: () -> Unit = {},
    onToggle: () -> Unit,
) {
    val titleColor = if (todo.completed) TodoCompletedColor else TodoPendingColor
    val secondaryTextColor = panelTextSecondaryColor()
    // 字号：小 / 大 / 自适应（按标题字数自动缩放，越短越大）
    val fontSize = remember(textSize, todo.title) {
        when (textSize) {
            TodoTextSize.SMALL -> 15.sp
            TodoTextSize.LARGE -> 22.sp
            TodoTextSize.AUTO -> when {
                todo.title.length <= 6 -> 24.sp
                todo.title.length <= 10 -> 20.sp
                todo.title.length <= 16 -> 17.sp
                else -> 15.sp
            }
        }
    }
    // 小方框跟着字号一起缩放
    val checkBoxSize = remember(fontSize) { (fontSize.value * 0.95f).dp.coerceIn(18.dp, 26.dp) }
    // 点击热区至少 40dp，免得方框小的时候点不中
    val checkBoxTouchSize = remember(checkBoxSize) { (checkBoxSize + 12.dp).coerceAtLeast(40.dp) }
    // 虚线两端对齐方框的左右边缘（方框在触控热区里居中），左右边距对称
    val dividerInset = remember(checkBoxTouchSize, checkBoxSize) {
        18.dp + (checkBoxTouchSize - checkBoxSize) / 2
    }
    val rowPaddingVertical = remember(fontSize) {
        when {
            fontSize.value <= 15f -> 12.dp
            fontSize.value >= 22f -> 16.dp
            else -> 14.dp
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PanelBackground)
            .clickable(onClick = if (readOnly) onOpenReadOnly else onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = rowPaddingVertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(checkBoxTouchSize)
                    // 离线只读：方框照常显示（还能看出完成状态），但点了不生效
                    .clickable(enabled = !readOnly, onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                TodoCheckBox(
                    checked = todo.completed,
                    size = checkBoxSize,
                    color = titleColor,
                )
            }
            Text(
                text = todo.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.35f,
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp),
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                textDecoration = if (todo.completed) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (todo.description.isNotBlank()) {
            Text(
                text = todo.description,
                modifier = Modifier.padding(
                    start = 18.dp + checkBoxTouchSize + 10.dp,
                    end = 18.dp,
                    bottom = rowPaddingVertical,
                ),
                color = secondaryTextColor,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // 最后一行下面也画线，所以要给它下方留出和行内一样的空白，
        // 否则线会贴着圆角底边、像飘在列表外面
        DashedHairline(
            modifier = Modifier.padding(
                start = dividerInset,
                end = dividerInset,
                bottom = if (isLastRow) rowPaddingVertical else 0.dp,
            ),
        )
    }
}

/** 方框勾选框：未完成是空心方框，已完成是实心方框 + 白勾，跟墨水屏设备一致 */
@Composable
private fun TodoCheckBox(
    checked: Boolean,
    size: Dp,
    color: Color,
) {
    Canvas(modifier = Modifier.size(size)) {
        val stroke = 1.6.dp.toPx()
        val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        if (checked) {
            drawRoundRect(color = color, cornerRadius = corner)
            val w = this.size.width
            val h = this.size.height
            val checkStroke = stroke * 1.15f
            drawLine(
                color = Color.White,
                start = Offset(w * 0.24f, h * 0.52f),
                end = Offset(w * 0.43f, h * 0.72f),
                strokeWidth = checkStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White,
                start = Offset(w * 0.43f, h * 0.72f),
                end = Offset(w * 0.78f, h * 0.28f),
                strokeWidth = checkStroke,
                cap = StrokeCap.Round,
            )
        } else {
            drawRoundRect(
                color = color,
                cornerRadius = corner,
                style = Stroke(width = stroke),
            )
        }
    }
}

/** 待办之间的虚线分隔线 */
@Composable
private fun DashedHairline(
    modifier: Modifier = Modifier,
    color: Color = TodoDividerColor,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp),
    ) {
        val dash = 5.dp.toPx()
        val gap = 4.dp.toPx()
        val w = size.width
        val y = size.height / 2f
        // 自己排虚线而不是用 dashPathEffect：先按标准间距算出段数，
        // 再把剩余长度均摊进段间隙，首尾两个虚线段正好压在线的两端，
        // 这样两头不会一边齐一边短一截，整体长度也跟留白对得上
        val count = (((w + gap) / (dash + gap)) + 0.5f).toInt().coerceAtLeast(1)
        val adjustedGap = if (count > 1) (w - count * dash) / (count - 1) else gap
        val step = dash + if (adjustedGap > 0.5.dp.toPx()) adjustedGap else gap
        var x = 0f
        repeat(count) {
            drawLine(
                color = color,
                start = Offset(x, y),
                end = Offset((x + dash).coerceAtMost(w), y),
                strokeWidth = size.height,
            )
            x += step
        }
    }
}

/**
 * 离线只读详情：字段全给看，一个都不让改。
 * 外壳跟编辑弹层一致（遮罩 + 底部滑入），内容全是文字，没有输入框也没有保存键。
 */
@Composable
private fun TodoReadOnlySheet(
    todo: Todo,
    onDismiss: () -> Unit,
) {
    val visibility = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { visibility.targetState = true }
    LaunchedEffect(visibility.currentState, visibility.isIdle) {
        if (!visibility.currentState && visibility.isIdle) onDismiss()
    }
    val closeSheet: () -> Unit = { visibility.targetState = false }
    BackHandler(enabled = true) { closeSheet() }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(140)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = closeSheet,
                    ),
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            AnimatedVisibility(
                visibleState = visibility,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    initialOffsetY = { height -> height },
                    animationSpec = spring(dampingRatio = 0.92f, stiffness = 360f),
                ),
                exit = slideOutVertically(
                    targetOffsetY = { height -> height },
                    animationSpec = spring(dampingRatio = 1f, stiffness = 520f),
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(PanelBackground)
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp, bottom = 20.dp)
                        .heightIn(max = maxHeight * 0.86f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFD1D5DB)),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "待办详情",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = PanelTextPrimary,
                        )
                        Text(
                            text = "离线只读",
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(PanelBorder.copy(alpha = 0.5f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            color = PanelTextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }

                    Text(
                        text = todo.title,
                        modifier = Modifier.padding(top = 18.dp),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (todo.completed) TodoCompletedColor else TodoPendingColor,
                        textDecoration = if (todo.completed) TextDecoration.LineThrough else TextDecoration.None,
                    )

                    if (todo.description.isNotBlank()) {
                        Text(
                            text = todo.description,
                            modifier = Modifier.padding(top = 10.dp),
                            color = PanelTextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    Column(modifier = Modifier.padding(top = 18.dp)) {
                        ReadOnlyRow("状态", if (todo.completed) "已完成" else "未完成")
                        ReadOnlyRow("截止", todo.dueDateTimeLabel().ifBlank { "不设置" })
                        ReadOnlyRow("重复", todo.repeatSummaryLabel() ?: "不重复")
                        ReadOnlyRow("优先级", todo.priority.toPriorityLabel())
                        ReadOnlyRow(
                            label = "设备",
                            value = todo.deviceName?.takeIf { it.isNotBlank() }
                                ?: todo.deviceId.orEmpty().ifBlank { "未知" },
                        )
                        ReadOnlyRow("创建", todo.createdAt.takeIf { it > 0 }?.toLastSyncLabel() ?: "未知")
                        ReadOnlyRow(
                            label = "更新",
                            value = todo.localUpdatedAt.takeIf { it > 0 }?.toLastSyncLabel() ?: "未知",
                            showDivider = false,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 22.dp)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(onClick = closeSheet),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "关闭",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadOnlyRow(
    label: String,
    value: String,
    showDivider: Boolean = true,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = Modifier.width(64.dp),
                color = PanelTextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = value,
                modifier = Modifier.weight(1f),
                color = PanelTextPrimary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PanelBorder),
            )
        }
    }
}

@Composable
private fun EditTodoSheet(
    draft: TodoEditDraft,
    onDismiss: () -> Unit,
    onUpdate: ((TodoEditDraft) -> TodoEditDraft) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onShowDatePicker: () -> Unit,
    autoFocusTitle: Boolean = false,
) {
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(false) }
    // 新建与编辑都默认只留标题：日期/时间/优先级/重复/关联信息折叠，要看再点箭头
    var detailsExpanded by rememberSaveable(draft.localId, draft.isCreateMode) {
        mutableStateOf(false)
    }
    val titleFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    // 用 TextFieldValue 才能在打开时把光标直接落到标题末尾
    var titleValue by remember(draft.localId, draft.isCreateMode) {
        mutableStateOf(TextFieldValue(draft.title, TextRange(draft.title.length)))
    }
    LaunchedEffect(draft.title) {
        if (draft.title != titleValue.text) {
            titleValue = TextFieldValue(draft.title, TextRange(draft.title.length))
        }
    }

    // 自建底部弹层，替掉 M3 的 ModalBottomSheet。
    //
    // 为什么不用它：ModalBottomSheet 跑在独立的 Dialog 窗口里，键盘一出现那个窗口就被
    // resize，弹层的位置和高度在同一帧被重算，再怎么会挑时机也躲不开那一下「顿」。
    // 这里直接画在 Activity 窗口里：位移交给 EnterTransition，键盘高度交给 ime inset
    // 逐帧推动，两者同一帧起步，视觉上是连续的一次上升。
    val visibility = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { visibility.targetState = true }
    // 退场动画播完再真正丢弃草稿，否则弹层会瞬间消失
    LaunchedEffect(visibility.currentState, visibility.isIdle) {
        if (!visibility.currentState && visibility.isIdle) onDismiss()
    }
    val closeSheet: () -> Unit = { visibility.targetState = false }
    BackHandler(enabled = true) { closeSheet() }

    // 打开就聚焦：光标落在标题末尾并拉起键盘。
    // withFrameNanos 只是把焦点请求放到首帧之后（等输入框挂载），不是延时。
    LaunchedEffect(Unit) {
        if (autoFocusTitle) {
            withFrameNanos { }
            titleFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(140)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = closeSheet,
                    ),
            )
        }

        // 底部让出键盘与导航栏的高度：键盘升起时这一层被逐帧顶高，弹层跟着走
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
            val maxSheetHeight = maxHeight * 0.96f
            AnimatedVisibility(
                visibleState = visibility,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    initialOffsetY = { height -> height },
                    animationSpec = spring(dampingRatio = 0.92f, stiffness = 360f),
                ),
                exit = slideOutVertically(
                    targetOffsetY = { height -> height },
                    animationSpec = spring(dampingRatio = 1f, stiffness = 520f),
                ),
            ) {
                // 折叠贴合内容，展开封顶 96% 屏高（内容区自己滚）
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(PanelBackground)
                        .animateContentSize(
                            animationSpec = spring(dampingRatio = 1f, stiffness = 420f),
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (detailsExpanded) {
                                    Modifier.heightIn(max = maxSheetHeight - 84.dp)
                                } else {
                                    Modifier.wrapContentHeight()
                                }
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFFD1D5DB)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (draft.isCreateMode) "新增待办" else "编辑待办",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PanelTextPrimary,
                    )
                    // 与电脑版一致：标题栏右侧只留一个箭头符号，点开才是日期、优先级等详细选项
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { detailsExpanded = !detailsExpanded },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = if (detailsExpanded) "收起选项" else "展开选项",
                            modifier = Modifier
                                .size(22.dp)
                                .scale(1f, if (detailsExpanded) -1f else 1f),
                            tint = PanelTextSecondary,
                        )
                    }
                }
                OutlinedTextField(
                    value = titleValue,
                    onValueChange = { value ->
                        titleValue = value
                        onUpdate { current -> current.copy(title = value.text) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                        .focusRequester(titleFocusRequester),
                    label = { Text("标题") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    colors = whiteOutlinedFieldColors(),
                )
                if (detailsExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CompactActionField(
                        modifier = Modifier.weight(1f),
                        label = "日期",
                        value = draft.dueDate?.toString(),
                        placeholder = "选择日期",
                        onClick = onShowDatePicker,
                    )
                    CompactMenuField(
                        modifier = Modifier.weight(1f),
                        label = "时间",
                        value = draft.dueTimeText.takeIf { it.isNotBlank() },
                        placeholder = "选择时间",
                        options = buildList {
                            add(MenuOption("", "不设置"))
                            addAll(TimeOptions.map { MenuOption(it, it) })
                        },
                        onSelect = { value ->
                            onUpdate { current -> current.copy(dueTimeText = value) }
                        },
                        menuMaxHeight = 240.dp,
                    )
                }
                SheetTitle("优先级")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.padding(top = 10.dp)) {
                    listOf(0, 1, 2).forEachIndexed { index, priority ->
                        SegmentedButton(
                            selected = draft.priority == priority,
                            onClick = { onUpdate { current -> current.copy(priority = priority) } },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                        ) {
                            Text(priority.toPriorityLabel())
                        }
                    }
                }
                SheetTitle("重复类型")
                CompactMenuField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    label = "重复类型",
                    value = (draft.repeatType ?: RepeatType.NONE).toRepeatTypeLabel(),
                    placeholder = "不重复",
                    options = listOf(
                        MenuOption(RepeatType.NONE, "不重复"),
                        MenuOption(RepeatType.DAILY, "每天"),
                        MenuOption(RepeatType.WEEKLY, "每周"),
                        MenuOption(RepeatType.MONTHLY, "每月"),
                        MenuOption(RepeatType.YEARLY, "每年"),
                    ),
                    onSelect = { value ->
                        onUpdate { current -> current.copy(repeatType = value) }
                    },
                )
                when (draft.repeatType ?: RepeatType.NONE) {
                    RepeatType.WEEKLY -> {
                        CompactMenuField(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            label = "周几",
                            value = draft.repeatWeekday?.toWeekdayLabel(),
                            placeholder = "选择周几",
                            options = (0..6).map { MenuOption(it, it.toWeekdayLabel()) },
                            onSelect = { value ->
                                onUpdate { current -> current.copy(repeatWeekday = value) }
                            },
                        )
                    }

                    RepeatType.MONTHLY -> {
                        CompactMenuField(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            label = "每月几号",
                            value = draft.repeatDay?.let { "$it 号" },
                            placeholder = "选择日期",
                            options = (1..31).map { MenuOption(it, "$it 号") },
                            onSelect = { value ->
                                onUpdate { current -> current.copy(repeatDay = value) }
                            },
                        )
                    }

                    RepeatType.YEARLY -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CompactMenuField(
                                modifier = Modifier.weight(1f),
                                label = "月份",
                                value = draft.repeatMonth?.let { "$it 月" },
                                placeholder = "选择月份",
                                options = (1..12).map { MenuOption(it, "$it 月") },
                                onSelect = { value ->
                                    onUpdate { current -> current.copy(repeatMonth = value) }
                                },
                            )
                            CompactMenuField(
                                modifier = Modifier.weight(1f),
                                label = "日期",
                                value = draft.repeatDay?.let { "$it 号" },
                                placeholder = "选择日期",
                                options = (1..31).map { MenuOption(it, "$it 号") },
                                onSelect = { value ->
                                    onUpdate { current -> current.copy(repeatDay = value) }
                                },
                            )
                        }
                    }

                    else -> Unit
                }
                SheetTitle("关联信息")
                WhiteCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 0.dp,
                    innerPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    AboutRow("关联设备", draft.deviceName.ifBlank { "未关联设备" })
                    AboutRow("创建时间", draft.createdAtLabel.ifBlank { "创建后生成" })
                }
                } // detailsExpanded
                // 折叠时留一点就够，展开时留多点免得最后一个控件贴住按钮
                Spacer(modifier = Modifier.height(if (detailsExpanded) 20.dp else 6.dp))
            }
            WhiteCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                shadowElevation = 0.dp,
                innerPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (draft.isCreateMode || draft.remoteId == null) {
                                closeSheet()
                            } else {
                                showDeleteConfirmation = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (draft.isCreateMode || draft.remoteId == null) "取消" else "删除")
                    }
                    Button(
                        onClick = onSave,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("保存")
                    }
                }
            }
                } // 外层 Column（卡片）
            } // AnimatedVisibility
        } // BoxWithConstraints
    } // Box

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("确认删除") },
            text = { Text("删除后将同步删除云端待办，确定继续吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    },
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun SettingsPage(
    uiState: AppUiState,
    onOpenDeviceSwitch: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onOpenStyleSettings: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // 不再套白卡片、不再有标题栏，四项直接落在页面背景上，字号顺势放大
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = bottomInset + 24.dp),
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsEntry(
                    icon = Icons.Rounded.Devices,
                    title = "设备切换",
                    subtitle = uiState.selectedDeviceLabel?.takeIf { it.isNotBlank() } ?: "未选择设备",
                    onClick = onOpenDeviceSwitch,
                )
                SettingsEntry(
                    icon = Icons.Rounded.Key,
                    title = "API 设置",
                    subtitle = "接入平台地址与密钥、语音识别密钥",
                    onClick = onOpenApiSettings,
                )
                SettingsEntry(
                    icon = Icons.Rounded.FormatSize,
                    title = "样式与字号",
                    subtitle = "待办字号、App 主题、桌面小组件",
                    onClick = onOpenStyleSettings,
                )
                SettingsEntry(
                    icon = Icons.Rounded.Info,
                    title = "关于软件",
                    subtitle = "版本号与作者",
                    showDivider = false,
                    onClick = onOpenAbout,
                )
            }
        }
    }
}

@Composable
private fun SettingsEntry(
    icon: ImageVector,
    title: String,
    subtitle: String,
    showDivider: Boolean = true,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = PanelTextPrimary,
                )
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 4.dp),
                    color = PanelTextSecondary,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 58.dp)
                    .height(1.dp)
                    .background(PanelBorder),
            )
        }
    }
}

@Composable
private fun ApiSettingsPage(
    uiState: AppUiState,
    onSetPlatformEnabled: (Boolean) -> Unit,
    onCommitPlatformUrl: (String) -> Unit,
    onCommitApiKey: (String) -> Unit,
    onSetSyncIntervalSeconds: (Int) -> Unit,
    onTestPlatformConnection: (String, String) -> Unit,
    voiceLogSummary: VoiceLogStore.Summary,
    onSetDeepseekApiKey: (String) -> Unit,
    onSetVoiceFastMode: (Boolean) -> Unit,
    onSetVoiceLogEnabled: (Boolean) -> Unit,
    onExportVoiceLog: () -> Unit,
    onTestDeepseekKey: (String) -> Unit,
    onClearDeepseekTest: () -> Unit,
) {
    var platformUrlText by rememberSaveable(uiState.platformUrl) { mutableStateOf(uiState.platformUrl) }
    var apiKeyText by rememberSaveable(uiState.apiKey) { mutableStateOf(uiState.apiKey) }
    var deepseekKeyText by rememberSaveable(uiState.deepseekApiKey) { mutableStateOf(uiState.deepseekApiKey) }
    var urlHadFocus by remember { mutableStateOf(false) }
    var apiKeyHadFocus by remember { mutableStateOf(false) }
    var deepseekKeyHadFocus by remember { mutableStateOf(false) }

    // 这个框不能只靠失焦提交：点列表空白处并不会让输入框失焦，
    // 用户输完直接去点语音按钮，密钥就白输了。停手 800ms 自动落盘兜住。
    LaunchedEffect(deepseekKeyText) {
        val trimmed = deepseekKeyText.trim()
        if (trimmed != uiState.deepseekApiKey) {
            delay(800)
            onSetDeepseekApiKey(trimmed)
        }
    }
    // 粘贴完立刻按返回：上面那个 LaunchedEffect 会被取消，800ms 永远等不到。
    // 离开设置页时再兜一次，别让人重填第二遍。
    val latestDeepseekKey by rememberUpdatedState(deepseekKeyText)
    val latestSavedDeepseekKey by rememberUpdatedState(uiState.deepseekApiKey)
    DisposableEffect(Unit) {
        onDispose {
            val trimmed = latestDeepseekKey.trim()
            if (trimmed != latestSavedDeepseekKey) {
                onSetDeepseekApiKey(trimmed)
            }
        }
    }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val alarmManager = remember(context) { context.getSystemService(AlarmManager::class.java) }
    val exactAlarmSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val exactAlarmGranted = !exactAlarmSupported || alarmManager?.canScheduleExactAlarms() == true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            WhiteSection {
                SheetTitle("设备接口")
                Text(
                    text = "极雀待办连接的云端平台。开启后待办页面与设备页面都直接读云端接口。",
                    modifier = Modifier.padding(top = 6.dp),
                    color = PanelTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("接入平台", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "关掉后只用本机数据，不联网同步。",
                            modifier = Modifier.padding(top = 4.dp),
                            color = PanelTextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = uiState.platformEnabled,
                        onCheckedChange = onSetPlatformEnabled,
                    )
                }
                if (uiState.platformEnabled) {
                    OutlinedTextField(
                        value = platformUrlText,
                        onValueChange = { platformUrlText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .onFocusChanged { state ->
                                if (urlHadFocus && !state.isFocused) {
                                    onCommitPlatformUrl(platformUrlText)
                                }
                                urlHadFocus = state.isFocused
                            },
                        label = { Text("平台地址") },
                        placeholder = { Text("https://cloud.zectrix.com") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        colors = whiteOutlinedFieldColors(),
                    )
                    OutlinedTextField(
                        value = apiKeyText,
                        onValueChange = { apiKeyText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .onFocusChanged { state ->
                                if (apiKeyHadFocus && !state.isFocused) {
                                    onCommitApiKey(apiKeyText)
                                }
                                apiKeyHadFocus = state.isFocused
                            },
                        label = { Text("API 密钥") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = whiteOutlinedFieldColors(),
                    )
                    SheetTitle("同步周期")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.padding(top = 10.dp)) {
                        listOf(60, 120, 300, 600).forEachIndexed { index, seconds ->
                            SegmentedButton(
                                selected = uiState.syncIntervalSeconds == seconds,
                                onClick = { onSetSyncIntervalSeconds(seconds) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = 4),
                            ) {
                                Text("${seconds}s")
                            }
                        }
                    }
                    Text(
                        text = "上次同步时间：${uiState.lastSyncAtMillis.toLastSyncLabel()}",
                        modifier = Modifier.padding(top = 12.dp),
                        color = panelTextSecondaryColor(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (exactAlarmSupported) {
                        Text(
                            text = "精确闹钟权限：${if (exactAlarmGranted) "已开启" else "未开启"}",
                            modifier = Modifier.padding(top = 10.dp),
                            color = panelTextSecondaryColor(),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (!exactAlarmGranted) {
                            Text(
                                text = "未开启时系统可能将 60s 同步延后到约 70~120s（由系统调度策略决定）。",
                                modifier = Modifier.padding(top = 4.dp),
                                color = panelTextSecondaryColor(),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { context.startActivity(intent) }
                                        .onFailure {
                                            Toast.makeText(
                                                context,
                                                "当前系统暂不支持直接跳转，请手动到系统设置中开启精确闹钟权限",
                                                Toast.LENGTH_LONG,
                                            ).show()
                                        }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                            ) {
                                Text("开启精确闹钟权限")
                            }
                        }
                    }
                    Button(
                        onClick = {
                            focusManager.clearFocus(force = true)
                            onCommitPlatformUrl(platformUrlText)
                            onCommitApiKey(apiKeyText)
                            onTestPlatformConnection(platformUrlText, apiKeyText)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp),
                        enabled = !uiState.isTestingConnection,
                    ) {
                        Text(if (uiState.isTestingConnection) "正在测试连接..." else "测试设备接口")
                    }
                }
            }
        }
        item {
            WhiteSection {
                SheetTitle("语音识别")
                Text(
                    "右下角那个白圆钮，按住说一句、松手就成一条待办：先认字，再删掉套话口水话，最后入库。",
                    modifier = Modifier.padding(top = 6.dp),
                    color = PanelTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = deepseekKeyText,
                    onValueChange = {
                        deepseekKeyText = it
                        // 一改就不是刚测过的那串了，旧结论立刻作废
                        onClearDeepseekTest()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .onFocusChanged { state ->
                            if (deepseekKeyHadFocus && !state.isFocused) {
                                onSetDeepseekApiKey(deepseekKeyText)
                            }
                            deepseekKeyHadFocus = state.isFocused
                        },
                    label = { Text("DeepSeek 密钥") },
                    placeholder = { Text("sk-...") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = whiteOutlinedFieldColors(),
                )
                Text(
                    text = when {
                        uiState.deepseekApiKey.isBlank() -> "还没填。密钥只存在这台手机上，单独用于 api.deepseek.com 的语音识别与整理，和上面设备接口的密钥互不相干。"
                        else -> "已保存 · 尾号 ${uiState.deepseekApiKey.takeLast(4)}。密钥只存在这台手机上，单独用于语音识别与整理，和设备接口的密钥互不相干。"
                    },
                    modifier = Modifier.padding(top = 8.dp),
                    color = PanelTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            val trimmed = deepseekKeyText.trim()
                            // 先落盘再测：测的就是马上要用来录音的那串
                            onSetDeepseekApiKey(trimmed)
                            onTestDeepseekKey(trimmed)
                        },
                        enabled = !uiState.deepseekTesting && deepseekKeyText.isNotBlank(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        if (uiState.deepseekTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("测试中")
                        } else {
                            Text("测试连接")
                        }
                    }
                    val testMessage = uiState.deepseekTestMessage
                    if (!testMessage.isNullOrBlank() && !uiState.deepseekTesting) {
                        Text(
                            text = testMessage,
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .weight(1f),
                            color = if (uiState.deepseekTestOk) DeepseekOkGreen else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("极速版", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "说完直接进待办，不弹确认面板。说错了得自己回头改。",
                            modifier = Modifier.padding(top = 4.dp),
                            color = PanelTextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = uiState.voiceFastMode,
                        onCheckedChange = onSetVoiceFastMode,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("留存语料", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "把录音和识别结果存在本机，攒够导出来看真实口述长什么样。不联网上传。",
                            modifier = Modifier.padding(top = 4.dp),
                            color = PanelTextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = uiState.voiceLogEnabled,
                        onCheckedChange = onSetVoiceLogEnabled,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (voiceLogSummary.entries == 0) {
                            "还没采集到语料"
                        } else {
                            "已收集 ${voiceLogSummary.entries} 条 · ${String.format("%.1f", voiceLogSummary.bytes / 1024f / 1024f)} MB"
                        },
                        modifier = Modifier.weight(1f),
                        color = PanelTextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(
                        onClick = onExportVoiceLog,
                        enabled = voiceLogSummary.entries > 0,
                    ) {
                        Text("导出 zip")
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleSettingsPage(
    uiState: AppUiState,
    onSetTodoTextSize: (TodoTextSize) -> Unit,
    onSetAutoFocusCreateTitle: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetWidgetThemeMode: (ThemeMode) -> Unit,
    onSetWidgetTransparency: (Float) -> Unit,
    onSetWidgetColorfulTextEnabled: (Boolean) -> Unit,
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            WhiteSection {
                SheetTitle("待办字号")
                Text(
                    text = "自适应会按标题字数缩放：短的放大、长的自动收小。",
                    modifier = Modifier.padding(top = 6.dp),
                    color = PanelTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                FlowRow(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TodoTextSize.entries.forEach { size ->
                        FilterChip(
                            selected = uiState.todoTextSize == size,
                            onClick = { onSetTodoTextSize(size) },
                            label = {
                                Text(
                                    when (size) {
                                        TodoTextSize.SMALL -> "小"
                                        TodoTextSize.LARGE -> "大"
                                        TodoTextSize.AUTO -> "自适应"
                                    },
                                )
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "打开待办时自动弹键盘",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "新建和编辑都会把光标放到标题末尾并拉起键盘；面板默认只显示标题，其余选项折叠。",
                            modifier = Modifier.padding(top = 4.dp),
                            color = PanelTextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = uiState.autoFocusCreateTitle,
                        onCheckedChange = onSetAutoFocusCreateTitle,
                    )
                }
            }
        }
        item {
            WhiteSection {
                SheetTitle("App主题样式")
                FlowRow(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "跟随系统"
                                        ThemeMode.LIGHT -> "浅色"
                                        ThemeMode.DARK -> "深色"
                                    },
                                )
                            },
                        )
                    }
                }
                SheetTitle("小组件主题样式")
                FlowRow(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.widgetThemeMode == mode,
                            onClick = { onSetWidgetThemeMode(mode) },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "跟随系统"
                                        ThemeMode.LIGHT -> "浅色"
                                        ThemeMode.DARK -> "深色"
                                    },
                                )
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("小组件彩色文字", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "关闭后文字跟随小组件主题使用黑白色。",
                            modifier = Modifier.padding(top = 4.dp),
                            color = PanelTextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = uiState.widgetColorfulTextEnabled,
                        onCheckedChange = onSetWidgetColorfulTextEnabled,
                    )
                }
                SheetTitle("小组件透明度")
                Text(
                    text = "${(uiState.widgetTransparency * 100).toInt()}%",
                    modifier = Modifier.padding(top = 10.dp),
                    color = PanelTextSecondary,
                )
                Slider(
                    value = uiState.widgetTransparency,
                    onValueChange = onSetWidgetTransparency,
                    valueRange = 0f..0.9f,
                )
                Button(
                    onClick = {
                        val pinned = requestPinStickyNoteWidget(context)
                        Toast.makeText(
                            context,
                            if (pinned) "已请求添加小组件，请到桌面确认" else "当前桌面不支持一键添加，请手动添加小组件",
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp),
                ) {
                    Text("添加小组件至桌面")
                }
            }
        }
    }
}

@Composable
private fun DeviceSwitchPage(
    uiState: AppUiState,
    onRefreshDevices: () -> Unit,
    onSelectDevice: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            WhiteSection {
                Button(
                    onClick = onRefreshDevices,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.isRefreshingDevices,
                ) {
                    Text(if (uiState.isRefreshingDevices) "正在刷新设备..." else "刷新设备列表")
                }
            }
        }
        if (!uiState.isCloudReady) {
            item {
                WhiteInfoCard(
                    title = "还没有完成平台配置",
                    body = "请先到设置中心开启接入平台，并填写正确的平台地址和 API 密钥。",
                )
            }
        } else if (uiState.devices.isEmpty()) {
            item {
                WhiteInfoCard(
                    title = "当前没有拉到设备",
                    body = "点击上方刷新按钮，或先回到设置中心测试平台连接。",
                )
            }
        } else {
            items(uiState.devices, key = Device::deviceId) { device ->
                DeviceCardModern(
                    device = device,
                    isSelected = device.deviceId == uiState.selectedDeviceId,
                    onClick = { onSelectDevice(device.deviceId) },
                )
            }
        }
    }
}

@Composable
private fun DeviceCard(
    device: Device,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    WhiteCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(device.alias.ifBlank { device.deviceId }, fontWeight = FontWeight.SemiBold, color = PanelTextPrimary)
                Text(
                    text = buildString {
                        append(device.board.ifBlank { "未知型号" })
                        append(" 路 ")
                        append(device.deviceId)
                    },
                    modifier = Modifier.padding(top = 4.dp),
                    color = PanelTextSecondary,
                )
            }
            if (isSelected) {
                Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun DeviceCardModern(
    device: Device,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    WhiteCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(
                    text = device.alias.ifBlank { device.deviceId },
                    fontWeight = FontWeight.SemiBold,
                    color = PanelTextPrimary,
                )
                Text(
                    text = device.deviceId,
                    modifier = Modifier.padding(top = 4.dp),
                    color = PanelTextSecondary,
                )
            }
            if (isSelected) {
                Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun AboutPage() {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    // 版本号直接读安装包信息，避免和 build.gradle.kts 里的版本号写歪
    val versionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "未知"
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            WhiteSection {
                AboutRow("版本", versionName)
                AboutRow("作者", "Bai")
                AboutLinkRow(
                    label = "项目页",
                    value = "GitHub",
                    onClick = { uriHandler.openUri("https://github.com/liubai190/chirrup-todo") },
                )
            }
        }
        item {
            WhiteSection {
                AboutRow("原软件", "智能便利贴")
                AboutRow("原作者", "PASSHEEP")
                AboutLinkRow(
                    label = "原项目",
                    value = "GitHub",
                    onClick = { uriHandler.openUri("https://github.com/passheep/android_sticky_note") },
                )
            }
        }
        item {
            WhiteSection {
                Text("相关链接", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = { uriHandler.openUri("https://cloud.zectrix.com") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                ) {
                    Text("极趣云平台")
                }
                OutlinedButton(
                    onClick = { uriHandler.openUri("https://wiki.zectrix.com") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                ) {
                    Text("极趣科技-Wiki")
                }
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = PanelTextSecondary)
        Text(value, fontWeight = FontWeight.Medium, color = PanelTextPrimary)
    }
}

@Composable
private fun AboutLinkRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = PanelTextSecondary, maxLines = 1)
        Text(
            text = value,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline,
            maxLines = 1,
        )
    }
}

@Composable
private fun isPanelDarkTheme(): Boolean = MaterialTheme.colorScheme.background.red < 0.5f

@Composable
private fun panelTextPrimaryColor(): Color = PanelTextPrimary

@Composable
private fun panelTextSecondaryColor(): Color = PanelTextSecondary

@Composable
private fun WhiteSection(content: @Composable ColumnScope.() -> Unit) {
    WhiteCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 4.dp,
        innerPadding = PaddingValues(18.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
private fun WhiteInfoCard(
    title: String,
    body: String,
) {
    WhiteSection {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = PanelTextPrimary)
        Text(
            text = body,
            modifier = Modifier.padding(top = 8.dp),
            color = PanelTextSecondary,
        )
    }
}

@Composable
private fun WhiteCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape,
    shadowElevation: androidx.compose.ui.unit.Dp,
    innerPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = PanelBackground,
        contentColor = PanelTextPrimary,
        border = androidx.compose.foundation.BorderStroke(1.dp, PanelBorder),
        shadowElevation = shadowElevation,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding),
            content = content,
        )
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 12.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = PanelTextPrimary,
    )
}

@Composable
private fun CompactActionField(
    modifier: Modifier = Modifier,
    label: String,
    value: String?,
    placeholder: String,
    onClick: () -> Unit,
    onClear: (() -> Unit)? = null,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            color = PanelTextSecondary,
            style = MaterialTheme.typography.labelMedium,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onClick),
                shape = RoundedCornerShape(12.dp),
                color = PanelBackground,
                border = androidx.compose.foundation.BorderStroke(1.dp, PanelBorderStrong),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = value ?: placeholder,
                        modifier = Modifier.weight(1f),
                        color = if (value == null) PanelTextSecondary else PanelTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        Icons.Rounded.DateRange,
                        contentDescription = null,
                        tint = PanelTextSecondary,
                    )
                }
            }
            if (onClear != null) {
                TextButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                    Text("清空")
                }
            }
        }
    }
}

private data class MenuOption<T>(
    val value: T,
    val label: String,
)

@Composable
private fun <T> CompactMenuField(
    modifier: Modifier = Modifier,
    label: String,
    value: String?,
    placeholder: String,
    options: List<MenuOption<T>>,
    onSelect: (T) -> Unit,
    onClear: (() -> Unit)? = null,
    menuMaxHeight: Dp = 280.dp,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(
            text = label,
            color = PanelTextSecondary,
            style = MaterialTheme.typography.labelMedium,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = true },
                    shape = RoundedCornerShape(12.dp),
                    color = PanelBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, PanelBorderStrong),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = value ?: placeholder,
                            modifier = Modifier.weight(1f),
                            color = if (value == null) PanelTextSecondary else PanelTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = PanelTextSecondary,
                        )
                    }
                }
                DropdownMenu(
                    modifier = Modifier.heightIn(max = menuMaxHeight),
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    options.forEach { option ->
                        DropdownMenuItem(
                            modifier = Modifier.height(44.dp),
                            text = { Text(option.label) },
                            onClick = {
                                expanded = false
                                onSelect(option.value)
                            },
                        )
                    }
                }
            }
            if (onClear != null) {
                TextButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                    Text("清空")
                }
            }
        }
    }
}

@Composable
private fun whiteOutlinedFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = PanelTextPrimary,
    unfocusedTextColor = PanelTextPrimary,
    disabledTextColor = PanelTextPrimary,
    focusedLabelColor = PanelTextSecondary,
    unfocusedLabelColor = PanelTextSecondary,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedContainerColor = PanelBackground,
    unfocusedContainerColor = PanelBackground,
    disabledContainerColor = PanelBackground,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = PanelBorderStrong,
)

private fun Int.toWeekdayLabel(): String = when (this) {
    0 -> "周日"
    1 -> "周一"
    2 -> "周二"
    3 -> "周三"
    4 -> "周四"
    5 -> "周五"
    else -> "周六"
}


// ===================== 语音输入 =====================

/**
 * 悬浮层：右下角一个白色圆钮（照设备机身那颗实体键），
 * 录音时左下角原来喇叭孔那排位置跳实时波形。
 * 整层只是画东西，没有 pointerInput，所以点击/长按照旧穿透到下面的列表。
 */
@Composable
private fun VoiceDock(
    state: VoiceUiState,
    amplitude: StateFlow<Float>,
    enabled: Boolean = true,
    onPress: () -> Unit,
    onRelease: () -> Unit,
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        // 授权回调是异步的，这会儿手指早松开了，不能让录音自己启动。
        // 说一声让他再按一次，比莫名其妙开始录要清楚。
        Toast.makeText(
            context,
            if (granted) "麦克风权限给了，再按住说一次" else "没有麦克风权限，语音输入用不了",
            Toast.LENGTH_SHORT,
        ).show()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, bottom = 26.dp)
            .navigationBarsPadding(),
    ) {
        if (state is VoiceUiState.Recording) {
            VoiceWaveform(
                amplitude = amplitude,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 16.dp)
                    .width(150.dp)
                    .height(44.dp),
            )
        }
        VoiceButton(
            state = state,
            enabled = enabled,
            modifier = Modifier.align(Alignment.BottomEnd),
            onPress = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    onPress()
                } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onRelease = onRelease,
            onDisabledTap = {
                Toast.makeText(context, "离线状态，语音整理用不了", Toast.LENGTH_SHORT).show()
            },
        )
    }
}

@Composable
private fun VoiceButton(
    state: VoiceUiState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    onDisabledTap: () -> Unit = {},
) {
    val recording = state is VoiceUiState.Recording
    val busy = state is VoiceUiState.Transcribing
    // 正在录音时即使被禁用也照常收尾：不然手指松开了，状态会卡在录音上
    val interactive = enabled || recording
    val micTint = if (enabled) PanelTextPrimary else PanelTextSecondary
    val accent = Color(0xFFE5484D)
    val transition = rememberInfiniteTransition(label = "voice-pulse")
    val ringScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "ring-scale",
    )
    val ringAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "ring-alpha",
    )

    Box(modifier = modifier.size(78.dp), contentAlignment = Alignment.Center) {
        if (recording) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .scale(ringScale)
                    .border(2.dp, accent.copy(alpha = ringAlpha), CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(72.dp)
                .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(PanelBackground)
                .border(1.dp, if (recording) accent else PanelBorder, CircleShape)
                // 按住说话：下去就开录，松手就收。滑出去了（tryAwaitRelease 返回 false）
                // 也照收不误，否则状态会卡在录音上。
                .pointerInput(busy, enabled) {
                    if (busy) return@pointerInput
                    if (!enabled && !recording) {
                        detectTapGestures(onTap = { onDisabledTap() })
                        return@pointerInput
                    }
                    detectTapGestures(
                        onPress = {
                            onPress()
                            tryAwaitRelease()
                            onRelease()
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                busy -> CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp,
                    color = PanelTextSecondary,
                )

                recording -> Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "结束录音",
                    tint = accent,
                    modifier = Modifier.size(30.dp),
                )

                else -> Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = if (enabled) "语音新建待办" else "离线，语音不可用",
                    tint = micTint,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}

/** 实时波形：越新的音量越靠右，旧值自然往左滚掉 */
@Composable
private fun VoiceWaveform(
    amplitude: StateFlow<Float>,
    modifier: Modifier = Modifier,
) {
    val barCount = 18
    val bars = remember { mutableStateListOf<Float>().apply { repeat(barCount) { add(0f) } } }
    LaunchedEffect(Unit) {
        amplitude.collect { value ->
            bars.removeAt(0)
            bars.add(value.coerceIn(0f, 1f))
        }
    }
    val waveColor = VoiceWaveColor

    Canvas(modifier = modifier) {
        val step = size.width / barCount
        val barWidth = 3.dp.toPx()
        val mid = size.height / 2f
        bars.forEachIndexed { index, level ->
            val barHeight = (size.height * (0.10f + level * 0.90f)).coerceAtLeast(barWidth)
            val x = index * step + step / 2f
            drawLine(
                color = waveColor,
                start = Offset(x, mid - barHeight / 2f),
                end = Offset(x, mid + barHeight / 2f),
                strokeWidth = barWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** 非极速版：先给一眼"听成了什么"，原文和标题都摆出来，改完再入库 */
@Composable
private fun VoicePreviewSheet(
    preview: VoiceUiState.Preview,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var title by rememberSaveable(preview.title) { mutableStateOf(preview.title) }
    var rawExpanded by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PanelBackground,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Text(
                text = "听成这个",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (rawExpanded) preview.rawText else "原话：${preview.rawText}",
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clickable { rawExpanded = !rawExpanded },
                color = PanelTextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (rawExpanded) 8 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                label = { Text("存入的待办标题") },
                textStyle = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                colors = whiteOutlinedFieldColors(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("不要了")
                }
                Button(
                    onClick = { onSave(title) },
                    modifier = Modifier.weight(1f),
                    enabled = title.isNotBlank(),
                ) {
                    Text("存入")
                }
            }
        }
    }
}
