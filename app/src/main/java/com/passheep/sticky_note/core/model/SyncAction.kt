package com.passheep.sticky_note.core.model

/**
 * 一条待办身上记着的「最后一次本地动作」。
 *
 * 历史：这套枚举原本是 Room 同步队列（SyncQueueItem / SyncQueueEntity）配套的，
 * 那条队列已经整条删掉（没人往它里放东西，界面也从不读它）。这个枚举之所以留到现在，
 * 是因为 [Todo.pendingAction] 和离线快照（TodoSnapshotStore）还在用它做持久化字段，
 * 删它等于动 Todo 的落盘格式，那是另一码事，先不动。
 */
enum class SyncAction {
    CREATE,
    UPDATE,
    DELETE,
    TOGGLE_COMPLETE,
    PUSH_DEVICE_CONTENT,
    PULL_REMOTE,
}
