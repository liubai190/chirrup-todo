@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.passheep.sticky_note.core.model.RepeatType
import com.passheep.sticky_note.core.model.Todo

/**
 * 离线只读详情：字段全给看，一个都不让改。
 * 外壳跟编辑弹层一致（遮罩 + 底部滑入），内容全是文字，没有输入框也没有保存键。
 */
@Composable
internal fun TodoReadOnlySheet(
    todo: Todo,
    onDismiss: () -> Unit,
) {
    val visibility = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { visibility.targetState = true }
    LaunchedEffect(visibility.currentState, visibility.isIdle) {
        if (!visibility.currentState && visibility.isIdle) onDismiss()
    }
    val closeSheet: () -> Unit = { visibility.targetState = false }
    BackHandler(enabled = true) { closeSheet() }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(140)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = closeSheet,
                    ),
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            AnimatedVisibility(
                visibleState = visibility,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    initialOffsetY = { height -> height },
                    animationSpec = spring(dampingRatio = 0.92f, stiffness = 360f),
                ),
                exit = slideOutVertically(
                    targetOffsetY = { height -> height },
                    animationSpec = spring(dampingRatio = 1f, stiffness = 520f),
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(PanelBackground)
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp, bottom = 20.dp)
                        .heightIn(max = maxHeight * 0.86f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFD1D5DB)),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "待办详情",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = PanelTextPrimary,
                        )
                        Text(
                            text = "离线只读",
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(PanelBorder.copy(alpha = 0.5f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            color = PanelTextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }

                    Text(
                        text = todo.title,
                        modifier = Modifier.padding(top = 18.dp),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (todo.completed) TodoCompletedColor else TodoPendingColor,
                        textDecoration = if (todo.completed) TextDecoration.LineThrough else TextDecoration.None,
                    )

                    if (todo.description.isNotBlank()) {
                        Text(
                            text = todo.description,
                            modifier = Modifier.padding(top = 10.dp),
                            color = PanelTextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    Column(modifier = Modifier.padding(top = 18.dp)) {
                        ReadOnlyRow("状态", if (todo.completed) "已完成" else "未完成")
                        ReadOnlyRow("截止", todo.dueDateTimeLabel().ifBlank { "不设置" })
                        ReadOnlyRow("重复", todo.repeatSummaryLabel() ?: "不重复")
                        ReadOnlyRow("优先级", todo.priority.toPriorityLabel())
                        ReadOnlyRow(
                            label = "设备",
                            value = todo.deviceName?.takeIf { it.isNotBlank() }
                                ?: todo.deviceId.orEmpty().ifBlank { "未知" },
                        )
                        ReadOnlyRow("创建", todo.createdAt.takeIf { it > 0 }?.toLastSyncLabel() ?: "未知")
                        ReadOnlyRow(
                            label = "更新",
                            value = todo.localUpdatedAt.takeIf { it > 0 }?.toLastSyncLabel() ?: "未知",
                            showDivider = false,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 22.dp)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(onClick = closeSheet),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "关闭",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadOnlyRow(
    label: String,
    value: String,
    showDivider: Boolean = true,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = Modifier.width(64.dp),
                color = PanelTextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = value,
                modifier = Modifier.weight(1f),
                color = PanelTextPrimary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PanelBorder),
            )
        }
    }
}

@Composable
internal fun EditTodoSheet(
    draft: TodoEditDraft,
    onDismiss: () -> Unit,
    onUpdate: ((TodoEditDraft) -> TodoEditDraft) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onShowDatePicker: () -> Unit,
    autoFocusTitle: Boolean = false,
) {
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(false) }
    // 新建与编辑都默认只留标题：日期/时间/优先级/重复/关联信息折叠，要看再点箭头
    var detailsExpanded by rememberSaveable(draft.localId, draft.isCreateMode) {
        mutableStateOf(false)
    }
    val titleFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    // 用 TextFieldValue 才能在打开时把光标直接落到标题末尾
    var titleValue by remember(draft.localId, draft.isCreateMode) {
        mutableStateOf(TextFieldValue(draft.title, TextRange(draft.title.length)))
    }
    LaunchedEffect(draft.title) {
        if (draft.title != titleValue.text) {
            titleValue = TextFieldValue(draft.title, TextRange(draft.title.length))
        }
    }

    // 自建底部弹层，替掉 M3 的 ModalBottomSheet。
    //
    // 为什么不用它：ModalBottomSheet 跑在独立的 Dialog 窗口里，键盘一出现那个窗口就被
    // resize，弹层的位置和高度在同一帧被重算，再怎么会挑时机也躲不开那一下「顿」。
    // 这里直接画在 Activity 窗口里：位移交给 EnterTransition，键盘高度交给 ime inset
    // 逐帧推动，两者同一帧起步，视觉上是连续的一次上升。
    val visibility = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { visibility.targetState = true }
    // 退场动画播完再真正丢弃草稿，否则弹层会瞬间消失
    LaunchedEffect(visibility.currentState, visibility.isIdle) {
        if (!visibility.currentState && visibility.isIdle) onDismiss()
    }
    val closeSheet: () -> Unit = { visibility.targetState = false }
    BackHandler(enabled = true) { closeSheet() }

    // 打开就聚焦：光标落在标题末尾并拉起键盘。
    // withFrameNanos 只是把焦点请求放到首帧之后（等输入框挂载），不是延时。
    LaunchedEffect(Unit) {
        if (autoFocusTitle) {
            withFrameNanos { }
            titleFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(140)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = closeSheet,
                    ),
            )
        }

        // 底部让出键盘与导航栏的高度：键盘升起时这一层被逐帧顶高，弹层跟着走
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
            val maxSheetHeight = maxHeight * 0.96f
            AnimatedVisibility(
                visibleState = visibility,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    initialOffsetY = { height -> height },
                    animationSpec = spring(dampingRatio = 0.92f, stiffness = 360f),
                ),
                exit = slideOutVertically(
                    targetOffsetY = { height -> height },
                    animationSpec = spring(dampingRatio = 1f, stiffness = 520f),
                ),
            ) {
                // 折叠贴合内容，展开封顶 96% 屏高（内容区自己滚）
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(PanelBackground)
                        .animateContentSize(
                            animationSpec = spring(dampingRatio = 1f, stiffness = 420f),
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (detailsExpanded) {
                                    Modifier.heightIn(max = maxSheetHeight - 84.dp)
                                } else {
                                    Modifier.wrapContentHeight()
                                }
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFFD1D5DB)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (draft.isCreateMode) "新增待办" else "编辑待办",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PanelTextPrimary,
                    )
                    // 与电脑版一致：标题栏右侧只留一个箭头符号，点开才是日期、优先级等详细选项
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { detailsExpanded = !detailsExpanded },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = if (detailsExpanded) "收起选项" else "展开选项",
                            modifier = Modifier
                                .size(22.dp)
                                .scale(1f, if (detailsExpanded) -1f else 1f),
                            tint = PanelTextSecondary,
                        )
                    }
                }
                OutlinedTextField(
                    value = titleValue,
                    onValueChange = { value ->
                        titleValue = value
                        onUpdate { current -> current.copy(title = value.text) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                        .focusRequester(titleFocusRequester),
                    label = { Text("标题") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    colors = whiteOutlinedFieldColors(),
                )
                if (detailsExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CompactActionField(
                        modifier = Modifier.weight(1f),
                        label = "日期",
                        value = draft.dueDate?.toString(),
                        placeholder = "选择日期",
                        onClick = onShowDatePicker,
                    )
                    CompactMenuField(
                        modifier = Modifier.weight(1f),
                        label = "时间",
                        value = draft.dueTimeText.takeIf { it.isNotBlank() },
                        placeholder = "选择时间",
                        options = buildList {
                            add(MenuOption("", "不设置"))
                            addAll(TimeOptions.map { MenuOption(it, it) })
                        },
                        onSelect = { value ->
                            onUpdate { current -> current.copy(dueTimeText = value) }
                        },
                        menuMaxHeight = 240.dp,
                    )
                }
                SheetTitle("优先级")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.padding(top = 10.dp)) {
                    listOf(0, 1, 2).forEachIndexed { index, priority ->
                        SegmentedButton(
                            selected = draft.priority == priority,
                            onClick = { onUpdate { current -> current.copy(priority = priority) } },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                        ) {
                            Text(priority.toPriorityLabel())
                        }
                    }
                }
                SheetTitle("重复类型")
                CompactMenuField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    label = "重复类型",
                    value = (draft.repeatType ?: RepeatType.NONE).toRepeatTypeLabel(),
                    placeholder = "不重复",
                    options = listOf(
                        MenuOption(RepeatType.NONE, "不重复"),
                        MenuOption(RepeatType.DAILY, "每天"),
                        MenuOption(RepeatType.WEEKLY, "每周"),
                        MenuOption(RepeatType.MONTHLY, "每月"),
                        MenuOption(RepeatType.YEARLY, "每年"),
                    ),
                    onSelect = { value ->
                        onUpdate { current -> current.copy(repeatType = value) }
                    },
                )
                when (draft.repeatType ?: RepeatType.NONE) {
                    RepeatType.WEEKLY -> {
                        CompactMenuField(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            label = "周几",
                            value = draft.repeatWeekday?.toWeekdayLabel(),
                            placeholder = "选择周几",
                            options = (0..6).map { MenuOption(it, it.toWeekdayLabel()) },
                            onSelect = { value ->
                                onUpdate { current -> current.copy(repeatWeekday = value) }
                            },
                        )
                    }

                    RepeatType.MONTHLY -> {
                        CompactMenuField(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            label = "每月几号",
                            value = draft.repeatDay?.let { "$it 号" },
                            placeholder = "选择日期",
                            options = (1..31).map { MenuOption(it, "$it 号") },
                            onSelect = { value ->
                                onUpdate { current -> current.copy(repeatDay = value) }
                            },
                        )
                    }

                    RepeatType.YEARLY -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CompactMenuField(
                                modifier = Modifier.weight(1f),
                                label = "月份",
                                value = draft.repeatMonth?.let { "$it 月" },
                                placeholder = "选择月份",
                                options = (1..12).map { MenuOption(it, "$it 月") },
                                onSelect = { value ->
                                    onUpdate { current -> current.copy(repeatMonth = value) }
                                },
                            )
                            CompactMenuField(
                                modifier = Modifier.weight(1f),
                                label = "日期",
                                value = draft.repeatDay?.let { "$it 号" },
                                placeholder = "选择日期",
                                options = (1..31).map { MenuOption(it, "$it 号") },
                                onSelect = { value ->
                                    onUpdate { current -> current.copy(repeatDay = value) }
                                },
                            )
                        }
                    }

                    else -> Unit
                }
                SheetTitle("关联信息")
                WhiteCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 0.dp,
                    innerPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    AboutRow("关联设备", draft.deviceName.ifBlank { "未关联设备" })
                    AboutRow("创建时间", draft.createdAtLabel.ifBlank { "创建后生成" })
                }
                } // detailsExpanded
                // 折叠时留一点就够，展开时留多点免得最后一个控件贴住按钮
                Spacer(modifier = Modifier.height(if (detailsExpanded) 20.dp else 6.dp))
            }
            WhiteCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                shadowElevation = 0.dp,
                innerPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (draft.isCreateMode || draft.remoteId == null) {
                                closeSheet()
                            } else {
                                showDeleteConfirmation = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (draft.isCreateMode || draft.remoteId == null) "取消" else "删除")
                    }
                    Button(
                        onClick = onSave,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("保存")
                    }
                }
            }
                } // 外层 Column（卡片）
            } // AnimatedVisibility
        } // BoxWithConstraints
    } // Box

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("确认删除") },
            text = { Text("删除后将同步删除云端待办，确定继续吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    },
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("取消")
                }
            },
        )
    }
}
