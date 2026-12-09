@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.passheep.sticky_note.feature.app

import com.passheep.sticky_note.core.model.RepeatType
import com.passheep.sticky_note.core.model.Todo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal val TimeOptions = buildList {
    for (hour in 0..23) {
        add(String.format("%02d:00", hour))
        add(String.format("%02d:30", hour))
    }
}

private val LastSyncFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

internal val BeijingZoneId: ZoneId = ZoneId.of("Asia/Shanghai")

private fun Long.toLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

internal fun Int.toPriorityLabel(): String = when (this) {
    2 -> "紧急"
    1 -> "重要"
    else -> "普通"
}

internal fun RepeatType?.toRepeatTypeLabel(): String = when (this) {
    null -> "不设置"
    RepeatType.NONE -> "不重复"
    RepeatType.DAILY -> "每天"
    RepeatType.WEEKLY -> "每周"
    RepeatType.MONTHLY -> "每月"
    RepeatType.YEARLY -> "每年"
}

private fun LocalDate.toTodoDueDateLabel(): String {
    val today = LocalDate.now(BeijingZoneId)
    return when (this) {
        today -> "今天"
        today.plusDays(1) -> "明天"
        else -> toString()
    }
}

internal fun Todo.dueDateTimeLabel(): String = buildString {
    if (dueDate != null) {
        append(dueDate.toTodoDueDateLabel())
        if (dueTime != null) {
            append(" ")
            append(dueTime)
        }
    } else if (dueTime != null) {
        append(dueTime)
    }
}

internal fun Todo.repeatSummaryLabel(): String? = when (repeatType) {
    RepeatType.DAILY -> "每天"
    RepeatType.WEEKLY -> "每周${(repeatWeekday ?: dueDate?.dayOfWeek?.value?.rem(7) ?: 0).toWeekdayLabel()}"
    RepeatType.MONTHLY -> repeatDay?.let { "每月${it}号" } ?: "每月"
    RepeatType.YEARLY -> when {
        repeatMonth != null && repeatDay != null -> "每年${repeatMonth}月${repeatDay}日"
        repeatMonth != null -> "每年${repeatMonth}月"
        repeatDay != null -> "每年${repeatDay}日"
        else -> "每年"
    }

    else -> null
}

private fun Todo.metaSummaryLabel(): String = buildList {
    repeatSummaryLabel()?.let(::add)
    dueDateTimeLabel().takeIf { it.isNotBlank() }?.let(::add)
}.joinToString(" · ")

private fun LocalDate.toBeijingEpochMillis(): Long =
    atStartOfDay(BeijingZoneId).toInstant().toEpochMilli()

private fun Long.toBeijingLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(BeijingZoneId).toLocalDate()

internal fun LocalDate.toDatePickerUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun Long.toDatePickerLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun LocalDate?.quickDateLabel(): String {
    val today = LocalDate.now(BeijingZoneId)
    return when (this) {
        null -> "不设置"
        today -> "今天"
        today.plusDays(1) -> "明天"
        else -> toString()
    }
}

internal fun Long?.toLastSyncLabel(): String {
    if (this == null) return "暂未同步"
    return Instant.ofEpochMilli(this)
        .atZone(BeijingZoneId)
        .toLocalDateTime()
        .format(LastSyncFormatter)
}

/** 底部离线提示上的时刻：只到分钟，省掉年份 */
private val OfflineStampFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

internal fun Long?.toOfflineStampLabel(): String {
    if (this == null) return "从未同步"
    return Instant.ofEpochMilli(this)
        .atZone(BeijingZoneId)
        .toLocalDateTime()
        .format(OfflineStampFormatter)
}

internal fun Int.toWeekdayLabel(): String = when (this) {
    0 -> "周日"
    1 -> "周一"
    2 -> "周二"
    3 -> "周三"
    4 -> "周四"
    5 -> "周五"
    else -> "周六"
}
