package com.fitshape.data

import android.content.Context
import android.util.Log
import com.fitshape.model.Exercise
import com.fitshape.model.Food
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Serializable
private data class ExerciseBundle(val version: Int = 1, val exercises: List<Exercise> = emptyList())

@Serializable
private data class FoodBundle(val version: Int = 1, val foods: List<Food> = emptyList())

/** 动作库 / 食物库都打包在 APK 的 assets 里，完全离线可用 */
object Content {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var exercisesCache: List<Exercise>? = null

    @Volatile
    private var foodsCache: List<Food>? = null

    fun exercises(context: Context): List<Exercise> = exercisesCache ?: synchronized(this) {
        exercisesCache ?: runCatching {
            val text = context.assets.open("data/exercises.json").bufferedReader().use { it.readText() }
            json.decodeFromString<ExerciseBundle>(text).exercises
        }.onFailure { Log.e("Content", "动作库解析失败", it) }.getOrDefault(emptyList()).also { exercisesCache = it }
    }

    fun foods(context: Context): List<Food> = foodsCache ?: synchronized(this) {
        foodsCache ?: runCatching {
            val text = context.assets.open("data/foods.json").bufferedReader().use { it.readText() }
            json.decodeFromString<FoodBundle>(text).foods
        }.onFailure { Log.e("Content", "食物库解析失败", it) }.getOrDefault(emptyList()).also { foodsCache = it }
    }
}
