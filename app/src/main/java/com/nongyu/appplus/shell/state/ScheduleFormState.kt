package com.nongyu.appplus.shell.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.nongyu.appplus.timetable.data.ScheduleLocalStore
import com.nongyu.appplus.timetable.logic.ScheduleDraft
import com.nongyu.appplus.timetable.logic.TimetableScheduleApi
import com.nongyu.appplus.timetable.logic.TimetableScheduleApiHolder
import com.nongyu.appplus.timetable.model.ScheduleEntry

/** 当前会话内用户创建的真实自定义日程只读快照（供设置子页读取展示，写入统一走 [TimetableScheduleApiHolder]）。 */
object CurrentSchedulesHolder {
    var schedules: List<ScheduleEntry> by mutableStateOf(emptyList())
        private set

    internal fun sync(items: List<ScheduleEntry>) {
        schedules = items.toList()
    }
}

/**
 * 「添加日程表单 + 日程明细卡」的状态。
 *
 * 从 `MainShell` 原样搬出，行为未改。
 *
 * - [adding] 非 null 即导航栏原地变形为表单卡，值 = `(day, startPeriod, week)`。
 *   工具条入口用「今天 + 第 1 节」，空白格 / 时间条入口用被点的那格。
 * - [detailId] 日程明细卡正在展示的日程 id；点日程卡打开、点卡外任意位置退出（开/关两态）。
 * - [addedSchedules] 点空白格添加的日程（#18 第 6 项）。本期内存态、不持久化。
 * - [dragDp] 表单横杠下拉累计位移（dp，正 = 向下），松手超阈值即关表单。
 */
class ScheduleFormState internal constructor(private val localStore: ScheduleLocalStore? = null) : TimetableScheduleApi {
    private val _addedSchedules = mutableStateListOf<ScheduleEntry>().apply {
        localStore?.load()?.let { addAll(it) }
    }
    val addedSchedules: List<ScheduleEntry> get() = _addedSchedules

    init {
        CurrentSchedulesHolder.sync(_addedSchedules)
    }

    var dragDp by mutableFloatStateOf(0f)
        private set

    var detailId by mutableStateOf<String?>(null)
        private set

    var adding by mutableStateOf<ScheduleDraft?>(null)
        private set

    override fun openAdd(draft: ScheduleDraft) {
        adding = draft
    }

    /** 点日程卡：只有开/关两态，点同一条即关（toggle）。 */
    override fun toggleDetail(id: String) {
        detailId = if (detailId == id) null else id
    }

    /**
     * 关闭表单、把新日程收进列表。
     *
     * ⚠️ 两个状态在**同一个方法里顺序写**是有意为之：调用方原先把它们写在同一个
     * `onSave` 回调里，导致 `AnimatedContent` 的 targetState 没有及时重算、
     * 表单保存后不关闭（实测）。
     */
    override fun save(entry: ScheduleEntry) {
        adding = null
        _addedSchedules.add(entry)
        localStore?.save(_addedSchedules)
        CurrentSchedulesHolder.sync(_addedSchedules)
    }

    /** 取消表单（点取消 / 点表单外）。 */
    internal fun cancelAdd() {
        adding = null
    }

    /** 表单横杠下拉：跟手记录位移。 */
    internal fun onAddDrag(deltaDp: Float) {
        dragDp += deltaDp
    }

    /** 表单横杠松手：超过阈值（72 * uiScale）就关表单，并清零位移。 */
    internal fun onAddDragEnd(threshold: Float) {
        if (dragDp > threshold) adding = null
        dragDp = 0f
    }

    /** 明细卡行内编辑即时落库：替换列表里同 id 那条；detailId 不变，卡片不闪。 */
    override fun updateEntry(updated: ScheduleEntry) {
        val idx = _addedSchedules.indexOfFirst { it.id == updated.id }
        if (idx >= 0) {
            _addedSchedules[idx] = updated
            localStore?.save(_addedSchedules)
            CurrentSchedulesHolder.sync(_addedSchedules)
        }
    }

    /** 批量导入/更新日程（按 id 去重，返回新增或更新条数）。 */
    override fun upsertAll(entries: List<ScheduleEntry>): Int {
        var changed = 0
        for (entry in entries) {
            val idx = _addedSchedules.indexOfFirst { it.id == entry.id }
            if (idx >= 0) {
                if (_addedSchedules[idx] != entry) {
                    _addedSchedules[idx] = entry
                    changed++
                }
            } else {
                _addedSchedules.add(entry)
                changed++
            }
        }
        if (changed > 0) {
            localStore?.save(_addedSchedules)
            CurrentSchedulesHolder.sync(_addedSchedules)
        }
        return changed
    }

    /** 按 id 删除日程（如移除已导入的考试）。 */
    override fun removeById(id: String) {
        val removed = _addedSchedules.removeAll { it.id == id }
        if (removed) {
            if (detailId == id) detailId = null
            localStore?.save(_addedSchedules)
            CurrentSchedulesHolder.sync(_addedSchedules)
        }
    }

    /** 批量按 id 删除日程（供设置页多选删除使用），返回实际删除条数。 */
    override fun removeByIds(ids: Set<String>): Int {
        if (ids.isEmpty()) return 0
        val before = _addedSchedules.size
        val removed = _addedSchedules.removeAll { it.id in ids }
        if (!removed) return 0
        if (detailId in ids) detailId = null
        localStore?.save(_addedSchedules)
        CurrentSchedulesHolder.sync(_addedSchedules)
        return before - _addedSchedules.size
    }

    /** 关闭明细卡。 */
    internal fun closeDetail() {
        detailId = null
    }
}

/** [ScheduleFormState] 的 Compose 工厂（绑定本地持久化存储）。 */
@Composable
fun rememberScheduleFormState(): ScheduleFormState {
    val context = LocalContext.current
    return remember {
        val store = ScheduleLocalStore(context)
        // 启动时先清理已结束二课活动的日程（设置开启时才生效），再加载到内存状态
        com.nongyu.appplus.secondclass.data.SecondClassScheduleCleanup.cleanupIfEnabled(context)
        ScheduleFormState(localStore = store).also { state ->
            TimetableScheduleApiHolder.bind(state)
        }
    }
}
