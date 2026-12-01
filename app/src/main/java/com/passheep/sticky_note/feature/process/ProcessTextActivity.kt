package com.passheep.sticky_note.feature.process

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.passheep.sticky_note.MainActivity
import com.passheep.sticky_note.StickyNoteTheme
import com.passheep.sticky_note.core.model.RepeatType
import com.passheep.sticky_note.core.model.TodoDraftInput
import com.passheep.sticky_note.core.settings.SettingsRepository
import com.passheep.sticky_note.core.settings.ThemeMode
import com.passheep.sticky_note.data.cloud.CloudTodoStore
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 选中文字 → 「极雀待办」。
 *
 * 浏览器、微信读书、任何支持长按选字的应用里选中一段话，系统选择菜单里会多出这一项
 * （走的是 Android 的 PROCESS_TEXT 机制，跟菜单里「便签」「百度地图」那几家同一个入口）。
 *
 * 点进来先给一个轻量弹窗：默认就是"确认一下就存"，不用切到主界面再复制粘贴一遍；
 * 想挑日期、优先级再点「更多选项」，转去主界面的完整新建弹窗（文字已经带过去）。
 */
@AndroidEntryPoint
class ProcessTextActivity : ComponentActivity() {

    @Inject
    lateinit var cloudTodoStore: CloudTodoStore

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private var draftText by mutableStateOf("")
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var saving by mutableStateOf(false)
    private var errorText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val selected = intent?.readSelectedText().orEmpty()
        if (selected.isBlank()) {
            // 没有正文就没什么可加的了（个别应用会传空串）
            finish()
            return
        }
        draftText = selected
        observeThemeMode()

        setContent {
            StickyNoteTheme(themeMode = themeMode) {
                ProcessTextDialog(
                    text = draftText,
                    onTextChange = { draftText = it; errorText = null },
                    saving = saving,
                    error = errorText,
                    onSave = ::saveTodo,
                    onMoreOptions = ::openFullEditor,
                    onCancel = { finish() },
                )
            }
        }
    }

    private fun observeThemeMode() {
        lifecycleScope.launch {
            themeMode = settingsRepository.settings.first().themeMode
        }
    }

    private fun saveTodo() {
        if (saving) return
        val title = draftText.toTodoTitle()
        if (title.isBlank()) {
            errorText = "待办内容不能为空"
            return
        }
        saving = true
        errorText = null
        lifecycleScope.launch {
            runCatching {
                cloudTodoStore.createTodo(
                    TodoDraftInput(
                        title = title,
                        description = "",
                        dueDate = null,
                        dueTime = null,
                        repeatType = RepeatType.NONE,
                        repeatWeekday = null,
                        repeatMonth = null,
                        repeatDay = null,
                        priority = 0,
                        deviceId = null,
                    ),
                )
            }.onSuccess {
                Toast.makeText(this@ProcessTextActivity, "已添加到极雀待办", Toast.LENGTH_SHORT).show()
                finish()
            }.onFailure { error ->
                saving = false
                errorText = error.toProcessTextMessage()
            }
        }
    }

    /** 转去主界面的完整新建弹窗：文字先带过去，日期/优先级在那儿挑 */
    private fun openFullEditor() {
        val text = draftText.trim()
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_QUICK_EDITOR, true)
                putExtra(MainActivity.EXTRA_OPEN_QUICK_EDITOR_TITLE, text)
                // 弹窗本身挂在调用方（浏览器/读书应用）的 task 里，主界面得回到自己的 task，
                // 否则待办列表会叠在浏览器上面，返回键一路退回网页里。
                // CLEAR_TOP|SINGLE_TOP 不能少：只给 NEW_TASK 时，主界面已经在跑的话系统只是把
                // 它的 task 提到前台，onNewIntent 根本不调用，选中文字就白传了。
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
            },
        )
        finish()
    }
}

private fun Intent.readSelectedText(): String? =
    getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
        ?: getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()

/**
 * 选中一段话常常带换行和成串空格，塞进待办标题里会撑成一堆碎行，压成一行。
 */
private fun String.toTodoTitle(): String =
    trim().replace(Regex("\\s+"), " ")

/**
 * 异常 → 人话。跟 MainViewModel 里同一套处理：解析类的英文长串不往用户脸上糊。
 */
private fun Throwable.toProcessTextMessage(): String {
    val raw = message?.trim().orEmpty()
    if (raw.isEmpty() || raw.contains("Unexpected JSON token") || raw.contains("JSON")) {
        return "添加失败，请检查网络或密钥"
    }
    return raw
}

@Composable
private fun ProcessTextDialog(
    text: String,
    onTextChange: (String) -> Unit,
    saving: Boolean,
    error: String?,
    onSave: () -> Unit,
    onMoreOptions: () -> Unit,
    onCancel: () -> Unit,
) {
    // windowIsTranslucent + 自绘遮罩：点外面＝取消，点卡片不穿透
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.38f))
            .pointerInput(Unit) { detectTapGestures { onCancel() } },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
                .pointerInput(Unit) { detectTapGestures { /* 吃掉点击，别传到遮罩上 */ } },
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "添加到极雀待办",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    enabled = !saving,
                    label = { Text("待办内容") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onMoreOptions, enabled = !saving) {
                        Text("更多选项")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onCancel, enabled = !saving) {
                            Text("取消")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = onSave, enabled = !saving) {
                            if (saving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("保存中")
                            } else {
                                Text("保存")
                            }
                        }
                    }
                }
            }
        }
    }
}
