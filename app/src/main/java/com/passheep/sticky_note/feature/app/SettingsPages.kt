@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.passheep.sticky_note.core.settings.ThemeMode
import com.passheep.sticky_note.core.settings.TodoTextSize
import com.passheep.sticky_note.widget.requestPinStickyNoteWidget

@Composable
internal fun SettingsPage(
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
internal fun StyleSettingsPage(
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
