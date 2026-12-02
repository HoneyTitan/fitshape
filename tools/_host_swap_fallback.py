# -*- coding: utf-8 -*-
"""多源清单改为「同一路径换 CDN 域名」，避免写死旧路径或单点不可用。"""

import io

p = r"app\src\main\java\com\fitshape\data\Updater.kt"
s = io.open(p, encoding="utf-8").read()

start = s.find("    private val manifestUrls: List<String> = buildList {")
end = s.find("    fun isConfigured(): Boolean")
assert start > 0 and end > start

new = '''    private val manifestUrls: List<String> = buildList {
        val primary = primaryManifestUrl
        if (primary.isNotBlank()) {
            add(primary)
            // 同一条路径换 jsDelivr 的不同 CDN 域名：某个节点被墙/故障时仍能取到同一份清单
            for (host in listOf("fastly.jsdelivr.net", "gcore.jsdelivr.net", "testingcf.jsdelivr.net")) {
                add(primary.replace("cdn.jsdelivr.net", host))
            }
        }
        // 最后兜底：仓库里的「最新清单」。可能滞后一版，但保证旧版本用户至少能查到某个可升级版本
        add("https://fastly.jsdelivr.net/gh/HoneyTitan/fitshape@main/tools/updateserve/manifest.json")
        add("https://raw.githubusercontent.com/HoneyTitan/fitshape/main/tools/updateserve/manifest.json")
    }.filter { UpdateManifest.isUrlAcceptable(it) }.distinct()

'''
s = s[:start] + new + s[end:]
io.open(p, "w", encoding="utf-8").write(s)
print("manifestUrls rewritten")
