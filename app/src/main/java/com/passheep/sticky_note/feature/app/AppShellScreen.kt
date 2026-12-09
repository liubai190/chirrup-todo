@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.passheep.sticky_note.core.model.Todo
import com.passheep.sticky_note.core.settings.ThemeMode
import com.passheep.sticky_note.core.settings.TodoTextSize
import com.passheep.sticky_note.voice.VoiceLogStore
import com.passheep.sticky_note.voice.VoiceUiState
import kotlinx.coroutines.flow.StateFlow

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
