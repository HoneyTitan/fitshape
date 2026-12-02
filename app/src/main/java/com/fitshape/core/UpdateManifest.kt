package com.fitshape.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.math.roundToInt

/**
 * 应用内更新清单。放在一个静态地址上，App 启动时拉取并比较 versionCode。
 *
 * 清单示例（HTTPS 托管）：
 * ```json
 * {
 *   "versionCode": 4,
 *   "versionName": "1.2",
 *   "apkUrl": "https://your.host/fitshape-1.2.apk",
 *   "sha256": "…",
 *   "sizeBytes": 21300000,
 *   "changelog": "新增打卡日历；计划自动续轮",
 *   "minSdk": 26,
 *   "mandatory": false
 * }
 * ```
 */
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String = "",
    val sizeBytes: Long = 0L,
    val changelog: String = "",
    val minSdk: Int = 26,
    val mandatory: Boolean = false,
    /** APK 备用地址（主地址不通时依次尝试，例如国内 CDN 镜像） */
    val apkMirrors: List<String> = emptyList(),
) {
    companion object {
        private val lenient = Json { ignoreUnknownKeys = true; isLenient = true }

        /** 解析清单；缺关键字段或格式错返回 null（安全兜底，不抛异常） */
        fun parse(raw: String): UpdateManifest? {
            if (raw.isBlank()) return null
            val obj = runCatching { lenient.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
            fun str(k: String) = runCatching { obj[k]?.jsonPrimitive?.content }.getOrNull()
            fun int(k: String) = runCatching { obj[k]?.jsonPrimitive?.intOrNull }.getOrNull()
            fun long(k: String) = runCatching { obj[k]?.jsonPrimitive?.longOrNull }.getOrNull()
            fun bool(k: String) = runCatching { obj[k]?.jsonPrimitive?.booleanOrNull }.getOrNull()
            fun strList(k: String): List<String> = runCatching {
                (obj[k] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    ?.filter { it.isNotBlank() } ?: emptyList()
            }.getOrNull() ?: emptyList()

            val code = int("versionCode") ?: return null
            val url = str("apkUrl")?.takeIf { it.isNotBlank() } ?: return null
            if (code <= 0) return null
            return UpdateManifest(
                versionCode = code,
                versionName = str("versionName") ?: code.toString(),
                apkUrl = url,
                sha256 = str("sha256") ?: "",
                sizeBytes = long("sizeBytes") ?: 0L,
                changelog = str("changelog") ?: "",
                minSdk = int("minSdk") ?: 26,
                mandatory = bool("mandatory") ?: false,
                apkMirrors = strList("apkMirrors"),
            )
        }

        /** 只有远端 versionCode 更高才算有更新；同版本或更低一律不更新（防降级） */
        fun isUpdateAvailable(currentCode: Int, remote: UpdateManifest): Boolean =
            remote.versionCode > currentCode

        /** 设备 API 必须满足清单要求 */
        fun isCompatible(remote: UpdateManifest, deviceSdk: Int): Boolean = deviceSdk >= remote.minSdk

        /**
         * 只接受 https；本机回环（模拟器 10.0.2.2 / localhost / 私有网段）允许 http，用于自测与内网分发。
         */
        fun isUrlAcceptable(url: String): Boolean {
            val u = url.trim()
            if (u.startsWith("https://", ignoreCase = true)) return true
            if (!u.startsWith("http://", ignoreCase = true)) return false
            val host = u.removePrefix("http://").substringBefore('/').substringBefore(':')
            return host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2" ||
                host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.16.")
        }

        fun shaMatches(expected: String, actual: String): Boolean =
            expected.isNotBlank() && expected.equals(actual, ignoreCase = true)

        fun sizeText(bytes: Long): String = when {
            bytes <= 0 -> ""
            bytes < 1024 * 1024 -> "${(bytes / 1024.0).roundToInt()} KB"
            else -> "${(bytes / 1048576.0 * 10).roundToInt() / 10.0} MB"
        }
    }
}
