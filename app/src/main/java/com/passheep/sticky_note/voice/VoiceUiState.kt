package com.passheep.sticky_note.voice

/** 语音输入的四态：闲置 / 正在听 / 识别中 / 待确认 */
sealed interface VoiceUiState {
    data object Idle : VoiceUiState

    data object Recording : VoiceUiState

    data object Transcribing : VoiceUiState

    data class Preview(
        /** ASR 识别原文，原样给用户看，用来对账 */
        val rawText: String,
        /** 整理后的标题，可编辑 */
        val title: String,
    ) : VoiceUiState
}
