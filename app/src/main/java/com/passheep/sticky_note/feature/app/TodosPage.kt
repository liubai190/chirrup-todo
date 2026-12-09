@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.passheep.sticky_note.core.model.Todo
import com.passheep.sticky_note.core.settings.TodoTextSize
import com.passheep.sticky_note.voice.VoiceUiState
import java.time.LocalDate
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 离线提示：占语音波形那一格（左下、贴底）。
 * 离线时录不了音，波形本来就不会出现，两者不会打架。
 */
@Composable
private fun OfflineBadge(
    lastSyncAtMillis: Long?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 42.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(PanelBackground)
            .border(1.dp, PanelBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(PanelTextSecondary),
        )
        Text(
            text = "离线 · 上次同步 ${lastSyncAtMillis.toOfflineStampLabel()}",
            modifier = Modifier.padding(start = 8.dp),
            color = PanelTextSecondary,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/**
 * 下拉新建的手势接管：列表已经在顶部之后继续往下拽，累计距离超过阈值就触发一次新建。
 * 只累计手指拖动（UserInput）产生的距离，松手后清零，避免惯性滑动误触发。
 */
private class PullToCreateConnection(
    private val thresholdPx: Float,
    private val enabled: () -> Boolean = { true },
    private val onTrigger: () -> Unit,
) : NestedScrollConnection {
    private var pulled = 0f
    private var fired = false

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (!enabled()) {
            pulled = 0f
            return Offset.Zero
        }
        if (available.y > 0f) {
            if (!fired) {
                pulled += available.y
                if (pulled >= thresholdPx) {
                    fired = true
                    onTrigger()
                }
            }
        } else if (available.y < 0f) {
            pulled = 0f
        }
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        pulled = 0f
        fired = false
        return Velocity.Zero
    }
}

@Composable
internal fun TodosPage(
    uiState: AppUiState,
    todoTextSize: TodoTextSize,
    voiceState: VoiceUiState,
    voiceAmplitude: StateFlow<Float>,
    onFilterChange: (TodoFilter) -> Unit,
    settingsPageRequest: Int,
    onSettingsPageEntered: () -> Unit,
    onOpenDeviceSwitch: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onOpenStyleSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenQuickEditor: () -> Unit,
    onOpenTodo: (Todo) -> Unit,
    onDismissEditor: () -> Unit,
    onUpdateEditor: ((TodoEditDraft) -> TodoEditDraft) -> Unit,
    onSaveEditor: () -> Unit,
    onToggleTodo: (Todo) -> Unit,
    onDeleteTodo: (Todo) -> Unit,
    onVoicePress: () -> Unit,
    onVoiceRelease: () -> Unit,
    onVoiceDismiss: () -> Unit,
    onVoiceSave: (String) -> Unit,
) {
    var showEditDatePicker by rememberSaveable { mutableStateOf(false) }
    // 离线只读：点开的详情放在本地 state，不进编辑草稿，避免误以为能改
    var readOnlyTodo by remember { mutableStateOf<Todo?>(null) }
    val scope = rememberCoroutineScope()

    // 三页从左到右：所有项（全部）→ 待办项（未完成）→ 设置中心。
    // 设置在最后一页，左滑可进、右滑可回；页面本身不再有标题栏，靠翻页退回去。
    // 停在「未完成」（第 1 页），左边是全部，右边是设置。
    val filterPages = remember { listOf(TodoFilter.ALL, TodoFilter.ACTIVE) }
    val settingsPageIndex = filterPages.size
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { filterPages.size + 1 })

    LaunchedEffect(pagerState.currentPage) {
        filterPages.getOrNull(pagerState.currentPage)?.let(onFilterChange)
    }
    // 翻到设置页才刷新一次语音日志摘要（原来靠进入 settings 路由触发）
    val settingsEntered by rememberUpdatedState(onSettingsPageEntered)
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage == settingsPageIndex) settingsEntered()
    }
    // 外部（小组件、托盘菜单）要打开设置：把翻页器拨到最后一页
    LaunchedEffect(settingsPageRequest) {
        if (settingsPageRequest > 0) pagerState.animateScrollToPage(settingsPageIndex)
    }

    // 设置页没有标题栏了，实体返回键先退回待办，别一下把 App 关了
    BackHandler(enabled = pagerState.settledPage == settingsPageIndex) {
        scope.launch { pagerState.animateScrollToPage(settingsPageIndex - 1) }
    }

    // 下拉新建：列表已经在顶部还继续往下拽，累计超过 60dp 就打开新建。
    // Material3 自带的下拉刷新阈值写死在 80dp，这里自己接管手势，方便单独调距离。
    val pullThresholdPx = with(LocalDensity.current) { 60.dp.toPx() }
    val openEditor by rememberUpdatedState(onOpenQuickEditor)
    // 离线只读时下拉不新建：remember 里的 lambda 读的是这个实时值，不能直接捕 uiState
    val offlineNow by rememberUpdatedState(uiState.isOffline)
    val pullToCreate = remember(pullThresholdPx) {
        // 设置页不该被下拉新建抢手势；离线也不该新建
        PullToCreateConnection(
            thresholdPx = pullThresholdPx,
            enabled = { pagerState.currentPage != settingsPageIndex && !offlineNow },
            onTrigger = { openEditor() },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .nestedScroll(pullToCreate),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            if (page == settingsPageIndex) {
                SettingsPage(
                    uiState = uiState,
                    onOpenDeviceSwitch = onOpenDeviceSwitch,
                    onOpenApiSettings = onOpenApiSettings,
                    onOpenStyleSettings = onOpenStyleSettings,
                    onOpenAbout = onOpenAbout,
                )
                return@HorizontalPager
            }
            val filter = filterPages[page]
            val pageTodos = remember(uiState.todos, filter) {
                when (filter) {
                    // 全部页：未完成置顶，组内保持原有顺序（sortedBy 是稳定排序）
                    TodoFilter.ALL -> uiState.todos.sortedBy { it.completed }
                    else -> uiState.todos.filter { !it.completed }
                }
            }
            val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                state = rememberLazyListState(),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    // 只给系统手势条留位置，不再为长按或悬浮按钮预留空白
                    bottom = bottomInset + 20.dp,
                ),
            ) {
                if (pageTodos.isEmpty()) {
                    val ready = uiState.isCloudReady
                    val offline = uiState.isOffline
                    item {
                        WhiteInfoCard(
                            title = when {
                                offline -> "离线，且这台设备没有本地快照"
                                !ready -> "请先完成平台配置"
                                filter == TodoFilter.ALL -> "还没有待办"
                                else -> "没有未完成的待办"
                            },
                            body = when {
                                offline -> "之前没在这个设备上成功同步过，联网后会自动拉取一次。"
                                ready -> "下拉页面即可新建一条待办，左滑进入设置中心。"
                                else -> "左滑进入设置中心，填写平台地址和 API 密钥后再选择设备。"
                            },
                        )
                    }
                } else {
                    itemsIndexed(
                        items = pageTodos,
                        key = { _, todo -> todo.localId },
                        contentType = { _, _ -> "todo" },
                    ) { index, todo ->
                        // 整块列表：首行顶部圆角、末行底部圆角；每一行（含最后一行）下面都画一条虚线
                        val isFirst = index == 0
                        val isLast = index == pageTodos.lastIndex
                        CloudTodoCard(
                            todo = todo,
                            textSize = todoTextSize,
                            shape = RoundedCornerShape(
                                topStart = if (isFirst) 20.dp else 0.dp,
                                topEnd = if (isFirst) 20.dp else 0.dp,
                                bottomStart = if (isLast) 20.dp else 0.dp,
                                bottomEnd = if (isLast) 20.dp else 0.dp,
                            ),
                            isLastRow = isLast,
                            readOnly = uiState.isOffline,
                            onOpen = { onOpenTodo(todo) },
                            onOpenReadOnly = { readOnlyTodo = todo },
                            onToggle = { onToggleTodo(todo) },
                        )
                    }
                }
            }
        }

        // 语音悬浮只在待办页出现，设置页不挂麦克风
        if (pagerState.currentPage != settingsPageIndex) {
            VoiceDock(
                state = voiceState,
                amplitude = voiceAmplitude,
                enabled = !uiState.isOffline,
                onPress = onVoicePress,
                onRelease = onVoiceRelease,
            )
            // 离线提示占的就是语音波形那一格：离线时录不了音，两者不会同时出现
            if (uiState.isOffline) {
                OfflineBadge(
                    lastSyncAtMillis = uiState.lastSyncAtMillis,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
        }
    }

    (voiceState as? VoiceUiState.Preview)?.let { preview ->
        VoicePreviewSheet(
            preview = preview,
            onDismiss = onVoiceDismiss,
            onSave = onVoiceSave,
        )
    }

    readOnlyTodo?.let { todo ->
        TodoReadOnlySheet(
            todo = todo,
            onDismiss = { readOnlyTodo = null },
        )
    }

    uiState.editDraft?.let { editor ->
        EditTodoSheet(
            draft = editor,
            onDismiss = onDismissEditor,
            onUpdate = onUpdateEditor,
            onSave = onSaveEditor,
            onDelete = {
                if (editor.remoteId == null) {
                    onDismissEditor()
                } else {
                    uiState.todos.firstOrNull { it.localId == editor.localId }?.let(onDeleteTodo)
                }
            },
            onShowDatePicker = { showEditDatePicker = true },
            autoFocusTitle = uiState.autoFocusCreateTitle,
        )
    }

    if (showEditDatePicker && uiState.editDraft != null) {
        val editDatePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.editDraft.dueDate
                ?.toDatePickerUtcMillis()
                ?: LocalDate.now(BeijingZoneId).toDatePickerUtcMillis(),
        )
        DatePickerDialog(
            onDismissRequest = { showEditDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateEditor { current ->
                            current.copy(dueDate = editDatePickerState.selectedDateMillis?.toDatePickerLocalDate())
                        }
                        showEditDatePicker = false
                    },
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                Row {
                    if (uiState.editDraft.dueDate != null) {
                        TextButton(
                            onClick = {
                                onUpdateEditor { current -> current.copy(dueDate = null) }
                                showEditDatePicker = false
                            },
                        ) {
                            Text("清空")
                        }
                    }
                    TextButton(onClick = { showEditDatePicker = false }) {
                        Text("取消")
                    }
                }
            },
        ) {
            DatePicker(state = editDatePickerState)
        }
    }
}

@Composable
private fun CloudTodoCard(
    todo: Todo,
    textSize: TodoTextSize,
    shape: RoundedCornerShape,
    isLastRow: Boolean,
    readOnly: Boolean = false,
    onOpen: () -> Unit,
    onOpenReadOnly: () -> Unit = {},
    onToggle: () -> Unit,
) {
    val titleColor = if (todo.completed) TodoCompletedColor else TodoPendingColor
    val secondaryTextColor = panelTextSecondaryColor()
    // 字号：小 / 大 / 自适应（按标题字数自动缩放，越短越大）
    val fontSize = remember(textSize, todo.title) {
        when (textSize) {
            TodoTextSize.SMALL -> 15.sp
            TodoTextSize.LARGE -> 22.sp
            TodoTextSize.AUTO -> when {
                todo.title.length <= 6 -> 24.sp
                todo.title.length <= 10 -> 20.sp
                todo.title.length <= 16 -> 17.sp
                else -> 15.sp
            }
        }
    }
    // 小方框跟着字号一起缩放
    val checkBoxSize = remember(fontSize) { (fontSize.value * 0.95f).dp.coerceIn(18.dp, 26.dp) }
    // 点击热区至少 40dp，免得方框小的时候点不中
    val checkBoxTouchSize = remember(checkBoxSize) { (checkBoxSize + 12.dp).coerceAtLeast(40.dp) }
    // 虚线两端对齐方框的左右边缘（方框在触控热区里居中），左右边距对称
    val dividerInset = remember(checkBoxTouchSize, checkBoxSize) {
        18.dp + (checkBoxTouchSize - checkBoxSize) / 2
    }
    val rowPaddingVertical = remember(fontSize) {
        when {
            fontSize.value <= 15f -> 12.dp
            fontSize.value >= 22f -> 16.dp
            else -> 14.dp
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PanelBackground)
            .clickable(onClick = if (readOnly) onOpenReadOnly else onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = rowPaddingVertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(checkBoxTouchSize)
                    // 离线只读：方框照常显示（还能看出完成状态），但点了不生效
                    .clickable(enabled = !readOnly, onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                TodoCheckBox(
                    checked = todo.completed,
                    size = checkBoxSize,
                    color = titleColor,
                )
            }
            Text(
                text = todo.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.35f,
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp),
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                textDecoration = if (todo.completed) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (todo.description.isNotBlank()) {
            Text(
                text = todo.description,
                modifier = Modifier.padding(
                    start = 18.dp + checkBoxTouchSize + 10.dp,
                    end = 18.dp,
                    bottom = rowPaddingVertical,
                ),
                color = secondaryTextColor,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // 最后一行下面也画线，所以要给它下方留出和行内一样的空白，
        // 否则线会贴着圆角底边、像飘在列表外面
        DashedHairline(
            modifier = Modifier.padding(
                start = dividerInset,
                end = dividerInset,
                bottom = if (isLastRow) rowPaddingVertical else 0.dp,
            ),
        )
    }
}

/** 方框勾选框：未完成是空心方框，已完成是实心方框 + 白勾，跟墨水屏设备一致 */
@Composable
private fun TodoCheckBox(
    checked: Boolean,
    size: Dp,
    color: Color,
) {
    Canvas(modifier = Modifier.size(size)) {
        val stroke = 1.6.dp.toPx()
        val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        if (checked) {
            drawRoundRect(color = color, cornerRadius = corner)
            val w = this.size.width
            val h = this.size.height
            val checkStroke = stroke * 1.15f
            drawLine(
                color = Color.White,
                start = Offset(w * 0.24f, h * 0.52f),
                end = Offset(w * 0.43f, h * 0.72f),
                strokeWidth = checkStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White,
                start = Offset(w * 0.43f, h * 0.72f),
                end = Offset(w * 0.78f, h * 0.28f),
                strokeWidth = checkStroke,
                cap = StrokeCap.Round,
            )
        } else {
            drawRoundRect(
                color = color,
                cornerRadius = corner,
                style = Stroke(width = stroke),
            )
        }
    }
}

/** 待办之间的虚线分隔线 */
@Composable
private fun DashedHairline(
    modifier: Modifier = Modifier,
    color: Color = TodoDividerColor,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp),
    ) {
        val dash = 5.dp.toPx()
        val gap = 4.dp.toPx()
        val w = size.width
        val y = size.height / 2f
        // 自己排虚线而不是用 dashPathEffect：先按标准间距算出段数，
        // 再把剩余长度均摊进段间隙，首尾两个虚线段正好压在线的两端，
        // 这样两头不会一边齐一边短一截，整体长度也跟留白对得上
        val count = (((w + gap) / (dash + gap)) + 0.5f).toInt().coerceAtLeast(1)
        val adjustedGap = if (count > 1) (w - count * dash) / (count - 1) else gap
        val step = dash + if (adjustedGap > 0.5.dp.toPx()) adjustedGap else gap
        var x = 0f
        repeat(count) {
            drawLine(
                color = color,
                start = Offset(x, y),
                end = Offset((x + dash).coerceAtMost(w), y),
                strokeWidth = size.height,
            )
            x += step
        }
    }
}
