@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.passheep.sticky_note.core.model.Device

@Composable
internal fun DeviceSwitchPage(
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
