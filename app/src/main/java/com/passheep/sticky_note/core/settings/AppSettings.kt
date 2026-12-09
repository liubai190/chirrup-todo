package com.passheep.sticky_note.core.settings

const val DEFAULT_PLATFORM_URL = "https://cloud.zectrix.com"

data class AppSettings(
    val platformEnabled: Boolean = false,
    val platformUrl: String = DEFAULT_PLATFORM_URL,
    val apiKey: String = "",
    val syncIntervalSeconds: Int = 300,
    val lastSyncAtMillis: Long? = null,
    val selectedDeviceId: String? = null,
    val selectedDeviceName: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val widgetThemeMode: ThemeMode = ThemeMode.SYSTEM,
    val widgetTransparency: Float = 0.18f,
    val widgetColorfulTextEnabled: Boolean = true,
    val todoTextSize: TodoTextSize = TodoTextSize.AUTO,
    // 新建待办时自动把焦点放到标题并拉起键盘；默认关（对话框默认收起，不主动抢焦点）
    val autoFocusCreateTitle: Boolean = true,
    val defaultPushType: PushType = PushType.STRUCTURED_TEXT,
    val defaultPushPageId: Int = 1,
    // 语音输入：DeepSeek 密钥单独一份，和接入平台的密钥互不相干
    val deepseekApiKey: String = "",
    // 极速版：说完直接进待办，不弹确认面板
    // 默认开，与电脑端 voice_fast_mode 一致（电脑端缺字段也按开）。两端同名字段不许各有各的默认值
    val voiceFastMode: Boolean = true,
    // 测试版语料收集：把录音和转写结果留在本机，攒够了一键导出
    val voiceLogEnabled: Boolean = true,
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** 待办列表字号：小 / 大 / 自适应（按标题长度自动缩放） */
enum class TodoTextSize {
    SMALL,
    LARGE,
    AUTO,
}

enum class PushType {
    TEXT,
    STRUCTURED_TEXT,
    IMAGE,
}
