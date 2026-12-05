package com.passheep.sticky_note

import android.os.Bundle
import android.util.Log
import android.os.Build
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.passheep.sticky_note.feature.app.AppRoute
import com.passheep.sticky_note.feature.app.MainEvent
import com.passheep.sticky_note.feature.app.StickyNoteAppShell
import com.passheep.sticky_note.core.settings.ThemeMode
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val activityViewModel: MainViewModel by viewModels()
    private var intentVersion by mutableIntStateOf(0)
    // 设置已并入主页面第三页，外部要「打开设置」时改成把翻页器拨过去
    private var settingsPageRequest by mutableIntStateOf(0)

    /*
     * 外部进来要看什么，一律先落成状态再消费。
     * 之前是直接在 Compose 里读 activity.intent，只要界面已经开着（小组件点一下、浏览器里
     * 选中文字转过来），onNewIntent 换了 intent 也不会重新走那段逻辑，表现就是"点了没反应"。
     */
    private var pendingTodoId by mutableStateOf<String?>(null)
    private var pendingSettings by mutableStateOf(false)
    private var pendingQuickEditor by mutableStateOf(false)
    private var pendingQuickEditorTitle by mutableStateOf<String?>(null)

    companion object {
        const val EXTRA_OPEN_TODO_ID = "open_todo_id"
        const val EXTRA_OPEN_SETTINGS = "open_settings"
        const val EXTRA_OPEN_QUICK_EDITOR = "open_quick_editor"
        // 「选中文字 → 添加到极雀待办」转过来时，把选中的文字塞进新建弹窗
        const val EXTRA_OPEN_QUICK_EDITOR_TITLE = "open_quick_editor_title"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyHighestRefreshRatePreference()
        enableEdgeToEdge()
        consumeIntentExtras(intent, firstLaunch = true)

        setContent {
            val currentIntentVersion = intentVersion
            val viewModel = activityViewModel
            val uiState = viewModel.uiState.collectAsStateWithLifecycle().value
            val voiceState = viewModel.voiceState.collectAsStateWithLifecycle().value
            val voiceLogSummary = viewModel.voiceLogSummary.collectAsStateWithLifecycle().value
            val navController = rememberNavController()
            val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
                ?: AppRoute.TODOS.route
            val useDarkSystemBars = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkSystemBars) {
                        SystemBarStyle.dark(Color.Transparent.toArgb())
                    } else {
                        SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
                    },
                    navigationBarStyle = if (useDarkSystemBars) {
                        SystemBarStyle.dark(Color.Transparent.toArgb())
                    } else {
                        SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
                    },
                )
            }

            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    when (event) {
                        is MainEvent.Toast -> {
                            Toast.makeText(this@MainActivity, event.message, Toast.LENGTH_SHORT).show()
                        }

                        is MainEvent.Navigate -> {
                            if (event.route == AppRoute.SETTINGS.route) {
                                navController.navigateTopLevel(AppRoute.TODOS.route)
                                settingsPageRequest++
                            } else {
                                navController.navigateTopLevel(event.route)
                            }
                        }
                    }
                }
            }

            LaunchedEffect(currentIntentVersion, pendingSettings) {
                if (pendingSettings) {
                    navController.navigateTopLevel(AppRoute.TODOS.route)
                    settingsPageRequest++
                    pendingSettings = false
                }
            }

            LaunchedEffect(currentIntentVersion, pendingQuickEditor) {
                if (pendingQuickEditor) {
                    val prefillTitle = pendingQuickEditorTitle
                    navController.navigateTopLevel(AppRoute.TODOS.route)
                    viewModel.openQuickEditor(prefillTitle)
                    pendingQuickEditor = false
                    pendingQuickEditorTitle = null
                }
            }

            LaunchedEffect(currentIntentVersion, pendingTodoId) {
                pendingTodoId?.let {
                    navController.navigateTopLevel(AppRoute.TODOS.route)
                    viewModel.openTodoByLocalId(it)
                    pendingTodoId = null
                }
            }

            StickyNoteTheme(themeMode = uiState.themeMode) {
                StickyNoteAppShell(
                    navController = navController,
                    currentRoute = currentRoute,
                    uiState = uiState,
                    onPageEntered = viewModel::onPageEntered,
                    onFilterChange = viewModel::updateFilter,
                    settingsPageRequest = settingsPageRequest,
                    onOpenQuickEditor = viewModel::openQuickEditor,
                    onOpenTodo = viewModel::openTodoEditor,
                    onDismissEditor = viewModel::dismissTodoEditor,
                    onUpdateEditor = viewModel::updateTodoEditor,
                    onSaveEditor = viewModel::saveTodoEditor,
                    onToggleTodo = viewModel::toggleTodo,
                    onDeleteTodo = viewModel::deleteTodo,
                    onSetPlatformEnabled = viewModel::setPlatformEnabled,
                    onCommitPlatformUrl = viewModel::commitPlatformUrl,
                    onCommitApiKey = viewModel::commitApiKey,
                    onSetSyncIntervalSeconds = viewModel::setSyncIntervalSeconds,
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetWidgetThemeMode = viewModel::setWidgetThemeMode,
                    onSetWidgetTransparency = viewModel::setWidgetTransparency,
                    onSetWidgetColorfulTextEnabled = viewModel::setWidgetColorfulTextEnabled,
                    onSetTodoTextSize = viewModel::setTodoTextSize,
                    onSetAutoFocusCreateTitle = viewModel::setAutoFocusCreateTitle,
                    onTestPlatformConnection = viewModel::testPlatformConnection,
                    onRefreshDevices = viewModel::refreshDevicesManually,
                    onSelectDevice = viewModel::selectDevice,
                    voiceState = voiceState,
                    voiceAmplitude = viewModel.voiceAmplitude,
                    voiceLogSummary = voiceLogSummary,
                    onVoicePress = viewModel::onVoicePress,
                    onVoiceRelease = viewModel::onVoiceRelease,
                    onVoiceDismiss = viewModel::dismissVoicePreview,
                    onVoiceSave = viewModel::saveVoiceTitle,
                    onSetDeepseekApiKey = viewModel::setDeepseekApiKey,
                    onSetVoiceFastMode = viewModel::setVoiceFastMode,
                    onSetVoiceLogEnabled = viewModel::setVoiceLogEnabled,
                    onExportVoiceLog = viewModel::exportVoiceLog,
                    onTestDeepseekKey = viewModel::checkDeepseekKey,
                    onClearDeepseekTest = viewModel::clearDeepseekTest,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyHighestRefreshRatePreference()
        activityViewModel.onPageEntered(AppRoute.TODOS.route)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntentExtras(intent, firstLaunch = false)
        intentVersion++
    }

    /**
     * 把 intent 里的「要看什么」搬进状态位，搬完就把 extra 抹掉，免得重配（旋转、换主题）时又弹一遍。
     * firstLaunch=false 说明界面已经在跑，只是被叫到前台。
     */
    private fun consumeIntentExtras(source: android.content.Intent?, firstLaunch: Boolean) {
        if (source == null) return

        val todoId = source.getStringExtra(EXTRA_OPEN_TODO_ID)
        if (todoId != null) {
            pendingTodoId = todoId
            source.removeExtra(EXTRA_OPEN_TODO_ID)
        }
        if (source.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)) {
            pendingSettings = true
            source.removeExtra(EXTRA_OPEN_SETTINGS)
        }
        if (source.getBooleanExtra(EXTRA_OPEN_QUICK_EDITOR, false)) {
            pendingQuickEditorTitle = source.getStringExtra(EXTRA_OPEN_QUICK_EDITOR_TITLE)
            pendingQuickEditor = true
            source.removeExtra(EXTRA_OPEN_QUICK_EDITOR)
            source.removeExtra(EXTRA_OPEN_QUICK_EDITOR_TITLE)
        }

        if (!firstLaunch && (pendingTodoId != null || pendingSettings || pendingQuickEditor)) {
            Log.d(
                "StickyNoteMain",
                "consumeIntent todo=$pendingTodoId settings=$pendingSettings quickEditor=$pendingQuickEditor",
            )
        }
    }

    private fun applyHighestRefreshRatePreference() {
        val displayRef = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        } ?: return
        val bestMode = displayRef.supportedModes.maxByOrNull { it.refreshRate } ?: return
        if (bestMode.refreshRate <= 0f) return
        val params = window.attributes
        val shouldUpdateRate = params.preferredRefreshRate < bestMode.refreshRate - 0.5f
        val shouldUpdateMode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            params.preferredDisplayModeId != bestMode.modeId
        if (!shouldUpdateRate && !shouldUpdateMode) return
        params.preferredRefreshRate = bestMode.refreshRate
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            params.preferredDisplayModeId = bestMode.modeId
        }
        window.attributes = params
    }
}

private fun androidx.navigation.NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        launchSingleTop = true
        restoreState = true
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
    }
}
