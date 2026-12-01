package com.fitshape.core

import com.fitshape.model.BodyLog

/**
 * 身体数据趋势。
 *
 * 为什么不直接 `logs.last()`：日志列表的顺序取决于写入历史与导入素材，
 * 日期并不保证单调。按列表顺序取「最新」会拿到旧体重（真实素材已复现）。
 */
object BodyTrend {

    private fun latest(logs: List<BodyLog>, pick: (BodyLog) -> Double?): Double? =
        logs.withIndex()
            .filter { pick(it.value) != null }
            // 先按日期，再按写入顺序（同一天后来的记录覆盖先前的）
            .maxWithOrNull(compareBy({ it.value.date }, { it.index }))
            ?.value
            ?.let(pick)

    fun latestWeight(logs: List<BodyLog>): Double? = latest(logs) { it.weightKg }

    fun latestBodyFat(logs: List<BodyLog>): Double? = latest(logs) { it.bodyFatPct }
}
