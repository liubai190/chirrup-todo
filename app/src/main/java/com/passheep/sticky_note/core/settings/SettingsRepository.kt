package com.passheep.sticky_note.core.settings

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun updatePlatformEnabled(value: Boolean)
    suspend fun updatePlatformUrl(value: String)
    suspend fun updateApiKey(value: String)
    suspend fun updateSyncIntervalSeconds(value: Int)
    suspend fun updateLastSyncAtMillis(value: Long?)
    suspend fun updateSelectedDeviceId(value: String?)
    suspend fun updateSelectedDeviceName(value: String?)
    suspend fun updateThemeMode(value: ThemeMode)
    suspend fun updateWidgetThemeMode(value: ThemeMode)
    suspend fun updateWidgetTransparency(value: Float)
    suspend fun updateWidgetColorfulTextEnabled(value: Boolean)
    suspend fun updateTodoTextSize(value: TodoTextSize)
    suspend fun updateAutoFocusCreateTitle(value: Boolean)
    suspend fun updateDeepseekApiKey(value: String)
    suspend fun updateVoiceFastMode(value: Boolean)
    suspend fun updateVoiceLogEnabled(value: Boolean)
    suspend fun updateDefaultPushType(value: PushType)
    suspend fun updateDefaultPushPageId(value: Int)
}
