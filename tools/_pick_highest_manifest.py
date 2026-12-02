# -*- coding: utf-8 -*-
"""多源检查时取版本号最高的那份清单，避免旧镜像缓存导致误判「已是最新」。"""

import io

p = r"app\src\main\java\com\fitshape\data\Updater.kt"
s = io.open(p, encoding="utf-8").read()

old = '''        var raw: String? = null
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

new = '''        // 逐个源尝试，取「版本号最高」的那份：
        // 不同镜像可能新旧不一致，取最高才不会因为某个镜像的旧缓存而误判成已是最新。
        var best: UpdateManifest? = null
        var lastError: String? = null
        for (url in manifestUrls) {
            val text = runCatching { httpGetText(url) }.getOrNull()
            val parsed = text?.let { UpdateManifest.parse(it) }
            if (parsed == null) {
                if (lastError == null) lastError = "无法连接更新服务器"
                continue
            }
            val cur = best
            if (cur == null || parsed.versionCode > cur.versionCode) best = parsed
        }
        val manifest = best
            ?: return@withContext UpdateState.Failed("检查更新失败：${lastError ?: "无法连接更新服务器"}（已尝试多个地址）")'''

assert old in s, "anchor missing"
s = s.replace(old, new, 1)
io.open(p, "w", encoding="utf-8").write(s)
print("updater patched: pick highest versionCode")
