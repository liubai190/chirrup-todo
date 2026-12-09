@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.passheep.sticky_note.voice.VoiceUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// ===================== 语音输入 =====================

/**
 * 悬浮层：右下角一个白色圆钮（照设备机身那颗实体键），
 * 录音时左下角原来喇叭孔那排位置跳实时波形。
 * 整层只是画东西，没有 pointerInput，所以点击/长按照旧穿透到下面的列表。
 */
@Composable
internal fun VoiceDock(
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
internal fun VoicePreviewSheet(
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
