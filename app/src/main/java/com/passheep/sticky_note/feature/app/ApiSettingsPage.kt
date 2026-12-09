@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.passheep.sticky_note.voice.VoiceLogStore
import kotlinx.coroutines.delay

@Composable
internal fun ApiSettingsPage(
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
