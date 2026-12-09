@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val TodoPendingColor = Color(0xFF000000)

internal val TodoCompletedColor = Color(0xFF047857)

internal val PanelBackground: Color
    @Composable get() = if (isPanelDarkTheme()) Color(0xFF121A28) else Color.White

internal val PanelTextPrimary: Color
    @Composable get() = MaterialTheme.colorScheme.onSurface

internal val PanelTextSecondary: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

internal val PanelBorder: Color
    @Composable get() = if (isPanelDarkTheme()) MaterialTheme.colorScheme.outline.copy(alpha = 0.42f) else Color(0xFFE5E7EB)

internal val PanelBorderStrong: Color
    @Composable get() = if (isPanelDarkTheme()) MaterialTheme.colorScheme.outline.copy(alpha = 0.62f) else Color(0xFFD1D5DB)

/** 语音波形：浅色主题下用深灰，深色主题下反过来 */
internal val VoiceWaveColor: Color
    @Composable get() = if (isPanelDarkTheme()) Color(0xFFE4E4E7) else Color(0xFF52525B)

/** 密钥测试通过：浅色底用深绿，深色底用亮绿，两边都看得清 */
internal val DeepseekOkGreen: Color
    @Composable get() = if (isPanelDarkTheme()) Color(0xFF6EE7A8) else Color(0xFF1B7F4B)

/** 待办行分隔虚线：直接中性灰，比边框色明显 */
internal val TodoDividerColor: Color
    @Composable get() = if (isPanelDarkTheme()) MaterialTheme.colorScheme.outline.copy(alpha = 0.85f) else Color(0xFF9E9E9E)

@Composable
private fun isPanelDarkTheme(): Boolean = MaterialTheme.colorScheme.background.red < 0.5f

@Composable
private fun panelTextPrimaryColor(): Color = PanelTextPrimary

@Composable
internal fun panelTextSecondaryColor(): Color = PanelTextSecondary

@Composable
internal fun WhiteSection(content: @Composable ColumnScope.() -> Unit) {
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
internal fun WhiteInfoCard(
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
internal fun WhiteCard(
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
internal fun SheetTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 12.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = PanelTextPrimary,
    )
}

@Composable
internal fun whiteOutlinedFieldColors() = OutlinedTextFieldDefaults.colors(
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
