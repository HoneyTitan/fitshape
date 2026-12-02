package com.fitshape.data

import android.content.Context
import android.util.Log
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 人体轮廓线（只描边、不填充）。
 *
 * 几何来源：react-native-body-highlighter（MIT, © 2022 ELABBASSI Hicham），
 * 已按肌群（chest/abs/deltoids/quadriceps…）拆好，正好用来表达「肌肉感」。
 * 这里只存归一化点集，绘制时按控件尺寸缩放，因此任意分辨率都清晰。
 */
@Serializable
data class BodyOutline(
    val viewBox: List<Float> = listOf(724f, 1448f),
    val groups: List<OutlineGroup> = emptyList(),
)

@Serializable
data class OutlineGroup(
    val slug: String = "",
    /** 每条子路径是一串 x,y 交替的归一化坐标 */
    val paths: List<List<Float>> = emptyList(),
)

object BodyOutlines {

    private val json = Json { ignoreUnknownKeys = true }
    private var maleCache: BodyOutline? = null
    private var femaleCache: BodyOutline? = null

    fun male(context: Context): BodyOutline = maleCache ?: synchronized(this) {
        maleCache ?: load(context, "data/body_outline_male.json").also { maleCache = it }
    }

    fun female(context: Context): BodyOutline = femaleCache ?: synchronized(this) {
        femaleCache ?: load(context, "data/body_outline_female.json").also { femaleCache = it }
    }

    private fun load(context: Context, path: String): BodyOutline = runCatching {
        val text = context.assets.open(path).bufferedReader().use { it.readText() }
        json.decodeFromString<BodyOutline>(text)
    }.onFailure { Log.e("BodyOutlines", "轮廓解析失败: $path", it) }.getOrDefault(BodyOutline())

    /** 肌肉量越低，画的肌群分界越少：清瘦只留外轮廓 + 少量结构线 */
    fun visibleGroups(outline: BodyOutline, muscleBias: Int): List<OutlineGroup> {
        if (outline.groups.isEmpty()) return emptyList()
        val keep = when {
            muscleBias <= 1 -> setOf("head", "neck", "trapezius", "deltoids", "chest", "abs",
                "biceps", "forearm", "hands", "quadriceps", "calves")
            muscleBias <= 2 -> setOf("head", "neck", "trapezius", "deltoids", "chest", "abs",
                "obliques", "biceps", "forearm", "hands", "quadriceps", "adductors",
                "calves", "feet")
            muscleBias <= 3 -> setOf("head", "neck", "trapezius", "deltoids", "chest", "abs",
                "obliques", "biceps", "triceps", "forearm", "hands", "quadriceps", "adductors",
                "calves", "knees", "feet")
            else -> null   // 全部肌群都画
        }
        return if (keep == null) outline.groups else outline.groups.filter { it.slug in keep }
    }
}
