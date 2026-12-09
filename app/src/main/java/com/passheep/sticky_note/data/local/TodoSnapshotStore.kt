package com.passheep.sticky_note.data.local

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.passheep.sticky_note.core.model.ConflictState
import com.passheep.sticky_note.core.model.RepeatType
import com.passheep.sticky_note.core.model.SyncAction
import com.passheep.sticky_note.core.model.SyncState
import com.passheep.sticky_note.core.model.Todo
import com.passheep.sticky_note.core.model.TodoStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 待办离线快照：最后一次拉取成功的整份列表落盘，冷启动或断网时先拿它把界面填上。
 *
 * 只读用途。写入路径是 AtomicFile（先写 .bak 再改名），写到一半断电也不会把旧快照弄坏。
 * 当初另开文件而不是进 Room：todos 表是同步队列语义（remoteId 唯一约束、pendingAction 字段），
 * 混进去会搅乱约束。那条队列 2026-12-08 已整条删掉，快照继续走文件，理由不变——这应用没有本地库。
 */
@Singleton
class TodoSnapshotStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    data class Snapshot(
        val savedAt: Long,
        val todos: List<Todo>,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val file: AtomicFile by lazy {
        AtomicFile(File(context.filesDir, FILE_NAME))
    }

    suspend fun save(todos: List<Todo>) = withContext(Dispatchers.IO) {
        runCatching {
            val payload = SnapshotDto(
                savedAt = System.currentTimeMillis(),
                todos = todos.map { it.toDto() },
            )
            val bytes = json.encodeToString(SnapshotDto.serializer(), payload).encodeToByteArray()
            val out = file.startWrite()
            try {
                out.write(bytes)
                file.finishWrite(out)
            } catch (error: Throwable) {
                file.failWrite(out)
                throw error
            }
            Log.d(TAG, "save ok count=${todos.size} bytes=${bytes.size}")
        }.onFailure { error ->
            Log.w(TAG, "save failed", error)
        }
    }

    suspend fun load(): Snapshot? = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.baseFile.exists()) return@runCatching null
            val bytes = file.readFully()
            val dto = json.decodeFromString(SnapshotDto.serializer(), bytes.decodeToString())
            Snapshot(
                savedAt = dto.savedAt,
                todos = dto.todos.mapNotNull { it.toTodo() },
            )
        }.onFailure { error ->
            Log.w(TAG, "load failed", error)
        }.getOrNull()
    }

    private companion object {
        const val TAG = "StickyNoteSnapshot"
        const val FILE_NAME = "todos_snapshot.json"
    }
}

@Serializable
private data class SnapshotDto(
    val savedAt: Long = 0L,
    val todos: List<TodoDto> = emptyList(),
)

@Serializable
private data class TodoDto(
    val localId: String,
    val remoteId: Long? = null,
    val title: String = "",
    val description: String = "",
    val dueDate: String? = null,
    val dueTime: String? = null,
    val repeatType: String = "NONE",
    val repeatWeekday: Int? = null,
    val repeatMonth: Int? = null,
    val repeatDay: Int? = null,
    val priority: Int = 0,
    val status: String = "TODO",
    val completed: Boolean = false,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val syncState: String = "SYNCED",
    val pendingAction: String? = null,
    val conflictState: String = "NONE",
    val localUpdatedAt: Long = 0L,
    val remoteUpdatedAt: Long? = null,
    val createdAt: Long = 0L,
    val remoteCreateDate: String? = null,
    val isDeletedLocally: Boolean = false,
    val isDeletedRemotely: Boolean = false,
    val lastSyncError: String? = null,
)

private fun Todo.toDto(): TodoDto = TodoDto(
    localId = localId,
    remoteId = remoteId,
    title = title,
    description = description,
    dueDate = dueDate?.toString(),
    dueTime = dueTime?.toString(),
    repeatType = repeatType.name,
    repeatWeekday = repeatWeekday,
    repeatMonth = repeatMonth,
    repeatDay = repeatDay,
    priority = priority,
    status = status.name,
    completed = completed,
    deviceId = deviceId,
    deviceName = deviceName,
    syncState = syncState.name,
    pendingAction = pendingAction?.name,
    conflictState = conflictState.name,
    localUpdatedAt = localUpdatedAt,
    remoteUpdatedAt = remoteUpdatedAt,
    createdAt = createdAt,
    remoteCreateDate = remoteCreateDate,
    isDeletedLocally = isDeletedLocally,
    isDeletedRemotely = isDeletedRemotely,
    lastSyncError = lastSyncError,
)

/** 单个字段坏了就丢掉这一条，别让整个快照读不出来 */
private fun TodoDto.toTodo(): Todo? = runCatching {
    Todo(
        localId = localId,
        remoteId = remoteId,
        title = title,
        description = description,
        dueDate = dueDate?.let(LocalDate::parse),
        dueTime = dueTime?.let(LocalTime::parse),
        repeatType = RepeatType.entries.firstOrNull { it.name == repeatType } ?: RepeatType.NONE,
        repeatWeekday = repeatWeekday,
        repeatMonth = repeatMonth,
        repeatDay = repeatDay,
        priority = priority,
        status = TodoStatus.entries.firstOrNull { it.name == status } ?: TodoStatus.TODO,
        completed = completed,
        deviceId = deviceId,
        deviceName = deviceName,
        syncState = SyncState.entries.firstOrNull { it.name == syncState } ?: SyncState.SYNCED,
        pendingAction = pendingAction?.let { raw -> SyncAction.entries.firstOrNull { it.name == raw } },
        conflictState = ConflictState.entries.firstOrNull { it.name == conflictState } ?: ConflictState.NONE,
        localUpdatedAt = localUpdatedAt,
        remoteUpdatedAt = remoteUpdatedAt,
        createdAt = createdAt,
        remoteCreateDate = remoteCreateDate,
        isDeletedLocally = isDeletedLocally,
        isDeletedRemotely = isDeletedRemotely,
        lastSyncError = lastSyncError,
    )
}.getOrNull()
