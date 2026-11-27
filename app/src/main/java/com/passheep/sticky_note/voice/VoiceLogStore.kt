package com.passheep.sticky_note.voice

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 测试版语料仓：把每次语音输入的录音 + 识别原文 + 最终标题记在本机，
 * 攒一段时间导出一个 zip。产品要贴合真实口述习惯，只能靠真实语料反推。
 *
 * 全部写本机私有目录，不联网、不上传。
 */
class VoiceLogStore(private val context: Context) {

    private val dir: File get() = File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }
    private val logFile: File get() = File(dir, LOG_FILE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val stampFormat = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    @Serializable
    data class Entry(
        val at: String,
        val durationMs: Long,
        val asrText: String,
        val title: String,
        val fastMode: Boolean,
        val audio: String? = null,
        val latencyMs: Long = 0,
        val error: String? = null,
    )

    data class Summary(val entries: Int, val audios: Int, val bytes: Long)

    fun nowStamp(): String = LocalDateTime.now().format(stampFormat)

    /** 保存音频，返回文件名；超上限时顺手删掉最老的几个  */
    fun saveAudio(wav: ByteArray, stamp: String): String? = runCatching {
        val name = "rec-$stamp.wav"
        File(dir, name).writeBytes(wav)
        trimOldAudios()
        name
    }.getOrNull()

    fun append(entry: Entry) {
        runCatching {
            logFile.appendText(json.encodeToString(Entry.serializer(), entry) + "\n")
        }
    }

    fun summary(): Summary {
        val audios = dir.listFiles { file -> file.extension.equals("wav", true) }.orEmpty()
        val entries = runCatching { logFile.readLines().count { it.isNotBlank() } }.getOrDefault(0)
        return Summary(
            entries = entries,
            audios = audios.size,
            bytes = audios.sumOf { it.length() },
        )
    }

    /**
     * 打包成 zip 写到手机 Download/StickyNoteVoice/，返回人话描述。
     * 走 MediaStore，Android 10 之后不需要存储权限。
     */
    fun exportZip(): String {
        val files = buildList {
            if (logFile.exists()) add(logFile)
            addAll(dir.listFiles { file -> file.extension.equals("wav", true) }.orEmpty())
        }
        if (files.isEmpty()) return "还没有采集到语音语料"

        val name = "voice-${nowStamp()}.zip"
        return runCatching {
            val bytes = buildZip(files)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                writeViaMediaStore(name, bytes)
                "已导出到 手机存储/Download/StickyNoteVoice/$name"
            } else {
                @Suppress("DEPRECATION")
                val publicDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    DIR_NAME,
                )
                publicDir.mkdirs()
                File(publicDir, name).writeBytes(bytes)
                "已导出到 手机存储/Download/$DIR_NAME/$name"
            }
        }.getOrElse { error ->
            "导出失败：${error.message ?: "未知错误"}"
        }
    }

    fun clearAll(): Int = runCatching {
        val count = summary().entries
        dir.listFiles()?.forEach { it.delete() }
        count
    }.getOrDefault(0)

    private fun buildZip(files: List<File>): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            zip.putNextEntry(ZipEntry("README.txt"))
            zip.write(
                """
                极趣待办 语音语料包
                --------------------
                voice_log.jsonl  每行一条 JSON：
                  at         发生时间
                  durationMs 录音时长
                  asrText    ASR 识别原文（未整理）
                  title      最终入库的待办标题
                  fastMode   是否走极速版直接入库
                  audio      对应音频文件名，空表示当时没开语料收集
                  latencyMs  从停止录音到入库的耗时
                  error      失败原因，成功则为空
                rec-*.wav        16kHz 单声道 16bit PCM，可直接喂给 ASR 复现
                """.trimIndent().toByteArray(),
            )
            zip.closeEntry()
            files.forEach { file ->
                zip.putNextEntry(ZipEntry(file.name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return buffer.toByteArray()
    }

    private fun writeViaMediaStore(name: String, bytes: ByteArray) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(
                MediaStore.Downloads.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/" + DIR_NAME,
            )
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri: Uri? = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        requireNotNull(uri) { "系统拒绝了写入请求" }
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IllegalStateException("无法打开导出文件")
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }

    /** 音频只保留最近的若干条，避免长期使用把手机撑满；jsonl 很小，不清 */
    private fun trimOldAudios() {
        val audios = dir.listFiles { file -> file.extension.equals("wav", true) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        audios.drop(MAX_AUDIOS).forEach { it.delete() }
    }

    companion object {
        private const val DIR_NAME = "voice_logs"
        private const val LOG_FILE = "voice_log.jsonl"
        private const val MAX_AUDIOS = 300
    }
}
