package com.passheep.sticky_note.feature.app

import com.passheep.sticky_note.core.model.Device
import com.passheep.sticky_note.core.model.RepeatType
import com.passheep.sticky_note.core.model.Todo
import com.passheep.sticky_note.core.settings.DEFAULT_PLATFORM_URL
import com.passheep.sticky_note.core.settings.ThemeMode
import com.passheep.sticky_note.core.settings.TodoTextSize
import java.time.LocalDate

enum class AppRoute(
    val route: String,
    val title: String,
) {
    TODOS("todos", "待办清单"),
    // SETTINGS 不再是 NavHost 目的地：设置页已并入主页翻页器的第三页（0.0.54）。
    // 留着这个枚举是因为外部入口（小组件、托盘、MainViewModel 的路由映射）还在用它：
    // 跳转统一改成「回 TODOS + 把翻页器拨到第三页」，onPageEntered(SETTINGS) 仍会触发语音日志刷新。
    SETTINGS("settings", "设置中心"),
    API_SETTINGS("api_settings", "API 设置"),
    STYLE_SETTINGS("style_settings", "样式与字号"),
    ABOUT("about", "关于软件"),
    DEVICE_SWITCH("device_switch", "切换设备"),
}

enum class TodoFilter {
    ALL,
    ACTIVE,
    COMPLETED,
}

data class TodoEditDraft(
    val localId: String? = null,
    val remoteId: Long? = null,
    val title: String = "",
    val description: String = "",
    val dueDate: LocalDate? = null,
    val dueTimeText: String = "",
    val priority: Int = 0,
    val repeatType: RepeatType? = RepeatType.NONE,
    val repeatWeekday: Int? = null,
    val repeatMonth: Int? = null,
    val repeatDay: Int? = null,
    val deviceName: String = "",
    val createdAtLabel: String = "",
    val isCreateMode: Boolean = false,
)

data class AppUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val widgetThemeMode: ThemeMode = ThemeMode.SYSTEM,
    val platformEnabled: Boolean = false,
    val platformUrl: String = DEFAULT_PLATFORM_URL,
    val apiKey: String = "",
    val syncIntervalSeconds: Int = 300,
    val lastSyncAtMillis: Long? = null,
    val selectedDeviceId: String? = null,
    val selectedDeviceName: String? = null,
    val widgetTransparency: Float = 0.18f,
    val widgetColorfulTextEnabled: Boolean = true,
    val todoTextSize: TodoTextSize = TodoTextSize.AUTO,
    // 下面几项真实默认值在 AppSettings / DataStoreSettingsRepository 里，
    // 这里只是占位（MainViewModel 每次都从 settings 投影过来），占位值必须跟真实默认值写成一样，
    // 否则后来的人照这里抄，就把两端口径又岔开了。
    val autoFocusCreateTitle: Boolean = true,
    val deepseekApiKey: String = "",
    val deepseekTesting: Boolean = false,
    val deepseekTestMessage: String? = null,
    val deepseekTestOk: Boolean = false,
    val voiceFastMode: Boolean = true,
    val voiceLogEnabled: Boolean = true,
    val todos: List<Todo> = emptyList(),
    val devices: List<Device> = emptyList(),
    val todoFilter: TodoFilter = TodoFilter.ALL,
    val isRefreshingTodos: Boolean = false,
    val isRefreshingDevices: Boolean = false,
    val isTestingConnection: Boolean = false,
    val editDraft: TodoEditDraft? = null,
    /** 离线只读：列表来自上次成功同步的快照，能看不能改 */
    val isOffline: Boolean = false,
) {
    val filteredTodos: List<Todo>
        get() = when (todoFilter) {
            TodoFilter.ALL -> todos
            TodoFilter.ACTIVE -> todos.filter { !it.completed }
            TodoFilter.COMPLETED -> todos.filter { it.completed }
        }

    val selectedDeviceLabel: String?
        get() = devices.firstOrNull { it.deviceId == selectedDeviceId }?.alias
            ?: selectedDeviceName
            ?: selectedDeviceId

    val isCloudReady: Boolean
        get() = platformEnabled && platformUrl.isNotBlank() && apiKey.isNotBlank()

    val showSettingsBadge: Boolean
        get() = apiKey.isBlank()
}

sealed interface MainEvent {
    data class Toast(val message: String) : MainEvent
    data class Navigate(val route: String) : MainEvent
}
