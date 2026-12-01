package com.fitshape.data

import android.content.Context
import com.fitshape.model.AppData
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File

/** 单文件 JSON 持久化，够用、可备份、可调试 */
class Store(context: Context) {

    private val file = File(context.filesDir, "fitshape_state.json")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun load(): AppData {
        if (!file.exists()) return AppData()
        return runCatching {
            json.decodeFromString<AppData>(file.readText())
        }.getOrElse { AppData() }
    }

    fun save(data: AppData) {
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(AppData.serializer(), data))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    fun reset() {
        runCatching { file.delete() }
    }

    fun exportPath(): String = file.absolutePath
}
