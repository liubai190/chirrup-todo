package com.passheep.sticky_note.feature.app

import com.passheep.sticky_note.core.model.ConflictState
import com.passheep.sticky_note.core.model.RepeatType
import com.passheep.sticky_note.core.model.SyncState
import com.passheep.sticky_note.core.model.Todo
import com.passheep.sticky_note.core.model.TodoStatus
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * TodoFormat 的第一批测试。
 *
 * 这些函数原来埋在 2991 行的 AppShellScreen.kt 里，改错了没有任何东西会报警
 * （最典型的是把「北京时区」改成 UTC，界面只是时间差 8 小时，没人看得出来）。
 */
class TodoFormatTest {

    private fun todo(
        dueDate: LocalDate? = null,
        dueTime: LocalTime? = null,
        repeatType: RepeatType = RepeatType.NONE,
        repeatWeekday: Int? = null,
        repeatMonth: Int? = null,
        repeatDay: Int? = null,
        priority: Int = 0,
    ) = Todo(
        localId = "local-1",
        remoteId = null,
        title = "测试",
        description = "",
        dueDate = dueDate,
        dueTime = dueTime,
        repeatType = repeatType,
        repeatWeekday = repeatWeekday,
        repeatMonth = repeatMonth,
        repeatDay = repeatDay,
        priority = priority,
        status = TodoStatus.TODO,
        completed = false,
        deviceId = null,
        deviceName = null,
        syncState = SyncState.PENDING,
        pendingAction = null,
        conflictState = ConflictState.NONE,
        localUpdatedAt = 0L,
        remoteUpdatedAt = null,
        createdAt = 0L,
        remoteCreateDate = null,
        isDeletedLocally = false,
        isDeletedRemotely = false,
        lastSyncError = null,
    )

    // ---------- 枚举 → 文案 ----------

    @Test
    fun `优先级三档`() {
        assertEquals("紧急", 2.toPriorityLabel())
        assertEquals("重要", 1.toPriorityLabel())
        assertEquals("普通", 0.toPriorityLabel())
        // 越界一律落到普通，不抛异常
        assertEquals("普通", 3.toPriorityLabel())
        assertEquals("普通", (-1).toPriorityLabel())
    }

    @Test
    fun `重复类型六种文案`() {
        assertEquals("不设置", (null as RepeatType?).toRepeatTypeLabel())
        assertEquals("不重复", RepeatType.NONE.toRepeatTypeLabel())
        assertEquals("每天", RepeatType.DAILY.toRepeatTypeLabel())
        assertEquals("每周", RepeatType.WEEKLY.toRepeatTypeLabel())
        assertEquals("每月", RepeatType.MONTHLY.toRepeatTypeLabel())
        assertEquals("每年", RepeatType.YEARLY.toRepeatTypeLabel())
    }

    @Test
    fun `星期文案按 DayOfWeek mod 7`() {
        // 0 = 周日，1..6 = 周一到周六；7 也落周六（else 分支）
        assertEquals("周日", 0.toWeekdayLabel())
        assertEquals("周一", 1.toWeekdayLabel())
        assertEquals("周二", 2.toWeekdayLabel())
        assertEquals("周三", 3.toWeekdayLabel())
        assertEquals("周四", 4.toWeekdayLabel())
        assertEquals("周五", 5.toWeekdayLabel())
        assertEquals("周六", 6.toWeekdayLabel())
        assertEquals("周六", 7.toWeekdayLabel())
    }

    @Test
    fun `时间选项是四十八个半点`() {
        assertEquals(48, TimeOptions.size)
        assertEquals("00:00", TimeOptions.first())
        assertEquals("00:30", TimeOptions[1])
        assertEquals("23:00", TimeOptions[46])
        assertEquals("23:30", TimeOptions.last())
    }

    // ---------- 日期口径 ----------

    @Test
    fun `日期选择器走 UTC 口径且可往返`() {
        // 提前一天（UTC 比北京慢 8 小时，这里锁住的是「选择器坚持用 UTC」这个契约）
        val epoch = 1767198600000L // 北京 2026-01-01 00:30 = UTC 2025-12-31 16:30
        assertEquals(LocalDate.of(2025, 12, 31), epoch.toDatePickerLocalDate())

        val first = LocalDate.of(2030, 1, 15)
        assertEquals(first, first.toDatePickerUtcMillis().toDatePickerLocalDate())
        // 跨年边界
        val lastDay = LocalDate.of(2026, 12, 31)
        assertEquals(lastDay, lastDay.toDatePickerUtcMillis().toDatePickerLocalDate())
    }

    @Test
    fun `同步时间按北京时区格式化`() {
        assertEquals("暂未同步", (null as Long?).toLastSyncLabel())

        // 同一个时刻在北京是 1 月 1 日 00:30，在 UTC 却还是 12 月 31 日
        assertEquals("2026-01-01 00:30:00", 1767198600000L.toLastSyncLabel())
        assertEquals("2026-01-01 08:00:00", 1767225600000L.toLastSyncLabel())
    }

    @Test
    fun `离线时刻只到分钟`() {
        assertEquals("从未同步", (null as Long?).toOfflineStampLabel())
        assertEquals("01-01 00:30", 1767198600000L.toOfflineStampLabel())
        assertEquals("01-01 08:00", 1767225600000L.toOfflineStampLabel())
    }

    // ---------- 截止时间拼装 ----------

    @Test
    fun `截止日期与时间四种组合`() {
        assertEquals("2030-01-15 09:00",
            todo(dueDate = LocalDate.of(2030, 1, 15), dueTime = LocalTime.of(9, 0)).dueDateTimeLabel())
        assertEquals("2030-01-15",
            todo(dueDate = LocalDate.of(2030, 1, 15)).dueDateTimeLabel())
        assertEquals("09:00",
            todo(dueTime = LocalTime.of(9, 0)).dueDateTimeLabel())
        assertEquals("", todo().dueDateTimeLabel())
    }

    @Test
    fun `今天明天用中文，其余用日期`() {
        val today = LocalDate.now(ZoneId.of("Asia/Shanghai"))
        assertEquals("今天 09:00", todo(dueDate = today, dueTime = LocalTime.of(9, 0)).dueDateTimeLabel())
        assertEquals("明天", todo(dueDate = today.plusDays(1)).dueDateTimeLabel())
        // 昨天不做特殊处理，直接出日期串
        val yesterday = today.minusDays(1)
        assertEquals(yesterday.toString(), todo(dueDate = yesterday).dueDateTimeLabel())
    }

    // ---------- 重复摘要 ----------

    @Test
    fun `重复摘要各分支`() {
        assertNull(todo(repeatType = RepeatType.NONE).repeatSummaryLabel())

        assertEquals("每天", todo(repeatType = RepeatType.DAILY).repeatSummaryLabel())

        // 显式星期优先
        assertEquals("每周周一", todo(repeatType = RepeatType.WEEKLY, repeatWeekday = 1).repeatSummaryLabel())
        // 没给星期就回落到截止日的星期（周三）
        assertEquals("每周周三",
            todo(repeatType = RepeatType.WEEKLY, dueDate = LocalDate.of(2030, 1, 16)).repeatSummaryLabel())

        assertEquals("每月15号", todo(repeatType = RepeatType.MONTHLY, repeatDay = 15).repeatSummaryLabel())
        assertEquals("每月", todo(repeatType = RepeatType.MONTHLY).repeatSummaryLabel())

        assertEquals("每年3月8日",
            todo(repeatType = RepeatType.YEARLY, repeatMonth = 3, repeatDay = 8).repeatSummaryLabel())
        assertEquals("每年3月", todo(repeatType = RepeatType.YEARLY, repeatMonth = 3).repeatSummaryLabel())
        assertEquals("每年8日", todo(repeatType = RepeatType.YEARLY, repeatDay = 8).repeatSummaryLabel())
        assertEquals("每年", todo(repeatType = RepeatType.YEARLY).repeatSummaryLabel())
    }
}
