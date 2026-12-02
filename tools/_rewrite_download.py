# -*- coding: utf-8 -*-
"""重写 Updater 的 download：多源兜底（主地址 + 镜像），统一校验 sha256。"""

import io

p = r"app\src\main\java\com\fitshape\data\Updater.kt"
s = io.open(p, encoding="utf-8").read()

start = s.find("    suspend fun download(")
end = s.find("    /**\n     * 拉起系统安装器")
assert start > 0 and end > start

new_block = '''    suspend fun download(
        manifest: UpdateManifest,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): UpdateState = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        val out = File(dir, "fitshape-${manifest.versionCode}.apk")

        // 主地址 + 镜像依次尝试：国内访问 GitHub 资产经常超时，镜像（如 jsDelivr）能救回来
        val sources = (listOf(manifest.apkUrl) + manifest.apkMirrors)
            .filter { UpdateManifest.isUrlAcceptable(it) }
            .distinct()

        var lastError: String? = null
        for (src in sources) {
            out.delete()
            val ok = runCatching {
                val conn = (URL(src).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                }
                try {
                    if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: manifest.sizeBytes
                    conn.inputStream.use { input ->
                        out.outputStream().use { o ->
                            val buf = ByteArray(64 * 1024)
                            var got = 0L
                            var last = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                o.write(buf, 0, n)
                                got += n
                                if (got - last > 256 * 1024) {
                                    last = got
                                    onProgress(got, total)
                                }
                            }
                            onProgress(got, total)
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }.onFailure { lastError = it.message ?: "网络不可用" }.isSuccess

            if (!ok) continue

            if (manifest.sha256.isNotBlank()) {
                val actual = sha256Of(out)
                if (!UpdateManifest.shaMatches(manifest.sha256, actual)) {
                    out.delete()
                    lastError = "安装包校验不一致"
                    continue
                }
            }
            return@withContext UpdateState.ReadyToInstall(out, manifest)
        }

        out.delete()
        UpdateState.Failed("下载失败：${lastError ?: "网络不可用"}（已尝试备用地址）")
    }

'''
s = s[:start] + new_block + s[end:]
io.open(p, "w", encoding="utf-8").write(s)
print("download rewritten; brace balance:", s.count("{") - s.count("}"))
