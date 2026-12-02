# -*- coding: utf-8 -*-
"""更新器改为多源兜底：清单与 APK 都有备用地址（国内 raw.githubusercontent 不可用）。"""

import io

# ---------- 1) UpdateManifest: 支持 apkMirrors ----------
p = r"app\src\main\java\com\fitshape\core\UpdateManifest.kt"
s = io.open(p, encoding="utf-8").read()

s = s.replace(
    "import kotlinx.serialization.json.JsonObject",
    "import kotlinx.serialization.json.JsonArray\nimport kotlinx.serialization.json.JsonObject\nimport kotlinx.serialization.json.contentOrNull",
    1,
)
s = s.replace(
    "    val minSdk: Int = 26,\n    val mandatory: Boolean = false,\n)",
    "    val minSdk: Int = 26,\n    val mandatory: Boolean = false,\n    /** APK 备用地址（主地址不通时依次尝试，例如国内 CDN 镜像） */\n    val apkMirrors: List<String> = emptyList(),\n)",
    1,
)
s = s.replace(
    '            fun bool(k: String) = runCatching { obj[k]?.jsonPrimitive?.booleanOrNull }.getOrNull()',
    '            fun bool(k: String) = runCatching { obj[k]?.jsonPrimitive?.booleanOrNull }.getOrNull()\n'
    '            fun strList(k: String): List<String> = runCatching {\n'
    '                (obj[k] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }\n'
    '                    ?.filter { it.isNotBlank() } ?: emptyList()\n'
    '            }.getOrNull() ?: emptyList()',
    1,
)
s = s.replace(
    '                mandatory = bool("mandatory") ?: false,\n            )',
    '                mandatory = bool("mandatory") ?: false,\n                apkMirrors = strList("apkMirrors"),\n            )',
    1,
)
io.open(p, "w", encoding="utf-8").write(s)
print("UpdateManifest patched")

# ---------- 2) Updater: 清单多源 + APK 多源 ----------
p2 = r"app\src\main\java\com\fitshape\data\Updater.kt"
u = io.open(p2, encoding="utf-8").read()

old_primary = '''    private val manifestUrl: String = runCatching {
        context.getString(com.fitshape.R.string.update_manifest_url).trim()
    }.getOrDefault("")

    fun isConfigured(): Boolean = manifestUrl.isNotBlank() && UpdateManifest.isUrlAcceptable(manifestUrl)'''
new_primary = '''    private val primaryManifestUrl: String = runCatching {
        context.getString(com.fitshape.R.string.update_manifest_url).trim()
    }.getOrDefault("")

    /**
     * 清单地址按可用性依次尝试。
     *
     * 为什么需要多个：`raw.githubusercontent.com` 在中国大陆经常不可达（DNS 污染/连接超时），
     * 只用它会直接导致「检查更新失败」。jsDelivr 在国内有节点，作为首选镜像。
     */
    private val manifestUrls: List<String> = buildList {
        if (primaryManifestUrl.isNotBlank()) add(primaryManifestUrl)
        add("https://cdn.jsdelivr.net/gh/HoneyTitan/fitshape@main/tools/updateserve/manifest.json")
        add("https://fastly.jsdelivr.net/gh/HoneyTitan/fitshape@main/tools/updateserve/manifest.json")
        add("https://gcore.jsdelivr.net/gh/HoneyTitan/fitshape@main/tools/updateserve/manifest.json")
        add("https://raw.githubusercontent.com/HoneyTitan/fitshape/main/tools/updateserve/manifest.json")
    }.filter { UpdateManifest.isUrlAcceptable(it) }.distinct()

    fun isConfigured(): Boolean = manifestUrls.isNotEmpty()'''
assert old_primary in u
u = u.replace(old_primary, new_primary, 1)

old_check = '''        if (!isConfigured()) return@withContext UpdateState.NotConfigured
        val raw = runCatching { httpGetText(manifestUrl) }.getOrElse {
            return@withContext UpdateState.Failed("检查更新失败：${it.message ?: "网络不可用"}")
        }
        val manifest = UpdateManifest.parse(raw)
            ?: return@withContext UpdateState.Failed("更新信息格式不正确")'''
new_check = '''        if (!isConfigured()) return@withContext UpdateState.NotConfigured
        var raw: String? = null
        var lastError: String? = null
        for (url in manifestUrls) {
            val text = runCatching { httpGetText(url) }.getOrNull()
            if (text != null && UpdateManifest.parse(text) != null) {
                raw = text
                break
            }
            lastError = lastError ?: "无法连接更新服务器"
        }
        val body = raw ?: return@withContext UpdateState.Failed("检查更新失败：$lastError（已尝试多个地址）")
        val manifest = UpdateManifest.parse(body)
            ?: return@withContext UpdateState.Failed("更新信息格式不正确")'''
assert old_check in u
u = u.replace(old_check, new_check, 1)

# 下载：主地址失败后尝试镜像
old_dl = '''        runCatching {
            val conn = (URL(manifest.apkUrl).openConnection() as HttpURLConnection).apply {'''
new_dl = '''        val sources = (listOf(manifest.apkUrl) + manifest.apkMirrors)
            .filter { UpdateManifest.isUrlAcceptable(it) }
            .distinct()
        var lastFailure: Throwable? = null
        for (src in sources) {
            val r = runCatching { downloadFrom(src, out, manifest, onProgress) }
            if (r.isSuccess) {
                val file = r.getOrThrow()
                if (sha256Of(file).equals(manifest.sha256, ignoreCase = true) || manifest.sha256.isBlank()) {
                    return@withContext UpdateState.ReadyToInstall(file, manifest)
                }
                lastFailure = IllegalStateException("安装包校验不一致")
            } else {
                lastFailure = r.exceptionOrNull()
            }
        }
        UpdateState.Failed("下载失败：${lastFailure?.message ?: "网络不可用"}")
    }

    /** 从单个地址下载到本地文件 */
    private fun downloadFrom(
        url: String,
        out: File,
        manifest: UpdateManifest,
        onProgress: (Long, Long) -> Unit,
    ): File {
        return runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {'''
assert old_dl in u
u = u.replace(old_dl, new_dl, 1)

io.open(p2, "w", encoding="utf-8").write(u)
print("Updater patched (partial)")
