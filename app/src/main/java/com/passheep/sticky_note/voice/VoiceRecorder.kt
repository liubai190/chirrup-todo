package com.passheep.sticky_note.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.ByteArrayOutputStream
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 录音器：16kHz / 单声道 / 16bit PCM，产出 DeepSeek ASR 能直接吃的 WAV。
 *
 * 为什么是 16k：ASR 文档里 8000/16000/22050/... 都支持，16k 是语音识别的标准采样率，
 * 人声频段（<8kHz）刚好全覆盖，文件又只比 8k 大一倍、比 44.1k 小一大截。
 *
 * 音频全程在内存里攒（60 秒约 1.9MB），停止时才加 WAV 头一次性给出，
 * 避免录音中途写文件失败把整个流程卡死。
 */
class VoiceRecorder {

    data class Clip(
        val wav: ByteArray,
        val durationMs: Long,
        val peak: Float,
    )

    private val _amplitude = MutableStateFlow(0f)

    /** 0f~1f 的实时音量，给波形动画用 */
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private var record: AudioRecord? = null
    private var worker: Thread? = null

    @Volatile
    private var running = false

    private var pcm = ByteArrayOutputStream(SAMPLE_RATE * 2 * 20)
    private var peak = 0f

    val isRecording: Boolean get() = running

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return false
        val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (minBuffer <= 0) return false
        val bufferSize = maxOf(minBuffer, SAMPLE_RATE / 5 * 2)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize,
            )
        } catch (_: Exception) {
            return false
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }
        synchronized(this) {
            pcm = ByteArrayOutputStream(SAMPLE_RATE * 2 * 20)
            peak = 0f
        }
        record = recorder
        running = true
        _amplitude.value = 0f
        runCatching { recorder.startRecording() }

        worker = Thread({
            val buffer = ShortArray(1600)
            while (running) {
                val read = try {
                    recorder.read(buffer, 0, buffer.size)
                } catch (_: Exception) {
                    -1
                }
                if (read <= 0) continue
                val bytes = ByteArray(read * 2)
                var sumSquares = 0.0
                var blockPeak = 0
                for (i in 0 until read) {
                    val sample = buffer[i].toInt()
                    bytes[i * 2] = (sample and 0xFF).toByte()
                    bytes[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
                    sumSquares += sample.toDouble() * sample
                    val abs = if (sample < 0) -sample else sample
                    if (abs > blockPeak) blockPeak = abs
                }
                synchronized(this) {
                    if (running) pcm.write(bytes, 0, bytes.size)
                }
                val rms = sqrt(sumSquares / read).toFloat()
                // 减去底噪、再开方压一下动态范围，让小声说话也能看出起伏
                val normalized = sqrt(((rms - NOISE_FLOOR) / 5000f).coerceIn(0f, 1f))
                val smoothed = _amplitude.value * 0.45f + normalized * 0.55f
                _amplitude.value = smoothed.coerceIn(0f, 1f)
                val blockNormalized = (blockPeak / 32768f).coerceIn(0f, 1f)
                if (blockNormalized > peak) peak = blockNormalized
            }
        }, "voice-recorder").apply {
            priority = Thread.NORM_PRIORITY + 1
            start()
        }
        return true
    }

    fun stop(): Clip? {
        if (!running) return null
        running = false
        runCatching { worker?.join(600) }
        worker = null
        val recorder = record
        record = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        _amplitude.value = 0f

        val data = synchronized(this) {
            val copy = pcm.toByteArray()
            pcm.reset()
            when {
                copy.size % 2 == 0 -> copy
                else -> copy.copyOf(copy.size - 1)
            }
        }
        if (data.isEmpty()) return null
        val durationMs = data.size.toLong() * 1000L / (SAMPLE_RATE.toLong() * 2L)
        return Clip(
            wav = wrapWav(data),
            durationMs = durationMs,
            peak = peak,
        )
    }

    fun cancel() {
        running = false
        runCatching { worker?.join(300) }
        worker = null
        val recorder = record
        record = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        synchronized(this) { pcm.reset() }
        _amplitude.value = 0f
    }

    private fun wrapWav(pcmData: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(pcmData.size + 44)
        val byteRate = SAMPLE_RATE * 2
        fun le32(value: Int) {
            out.write(value and 0xFF)
            out.write((value shr 8) and 0xFF)
            out.write((value shr 16) and 0xFF)
            out.write((value shr 24) and 0xFF)
        }

        fun le16(value: Int) {
            out.write(value and 0xFF)
            out.write((value shr 8) and 0xFF)
        }

        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        le32(36 + pcmData.size)
        out.write("WAVE".toByteArray(Charsets.US_ASCII))
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        le32(16)
        le16(1) // PCM
        le16(1) // mono
        le32(SAMPLE_RATE)
        le32(byteRate)
        le16(2) // block align
        le16(16) // bits per sample
        out.write("data".toByteArray(Charsets.US_ASCII))
        le32(pcmData.size)
        out.write(pcmData)
        return out.toByteArray()
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        const val NOISE_FLOOR = 250f
    }
}
