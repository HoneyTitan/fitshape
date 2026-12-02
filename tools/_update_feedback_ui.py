# -*- coding: utf-8 -*-
"""给「检查更新」补上可见反馈：检查中显示进度、检查完显示时间与结果。"""

import io

# ---------- 1) ViewModel：记录最后一次检查的时间 ----------
p = r"app\src\main\java\com\fitshape\data\AppViewModel.kt"
s = io.open(p, encoding="utf-8").read()

s = s.replace(
    "    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)",
    "    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)\n\n"
    "    /** 最近一次检查完成的时刻（毫秒）；用于界面上显示「刚刚检查」，让用户知道按钮真的生效了 */\n"
    "    var lastUpdateCheckAt by mutableStateOf(0L)",
    1,
)

old = '''        viewModelScope.launch {
            updateState = UpdateState.Checking
            updateState = updater().check()
        }
    }

    fun checkUpdateNow() {
        if (!updater().isConfigured()) return
        viewModelScope.launch {
            updateState = UpdateState.Checking
            updateState = updater().check()
        }
    }'''
new = '''        viewModelScope.launch {
            updateState = UpdateState.Checking
            updateState = updater().check()
            lastUpdateCheckAt = System.currentTimeMillis()
        }
    }

    fun checkUpdateNow() {
        if (!updater().isConfigured()) return
        viewModelScope.launch {
            updateState = UpdateState.Checking
            updateState = updater().check()
            lastUpdateCheckAt = System.currentTimeMillis()
        }
    }'''
assert old in s
s = s.replace(old, new, 1)
io.open(p, "w", encoding="utf-8").write(s)
print("ViewModel patched")

# ---------- 2) UI：新增「正在检查中」分支 + 检查时间 ----------
p2 = r"app\src\main\java\com\fitshape\ui\ProfileScreen.kt"
u = io.open(p2, encoding="utf-8").read()

anchor = "                            else -> {\n                                Row(verticalAlignment = Alignment.CenterVertically) {"
checking = '''                            is com.fitshape.data.UpdateState.Checking -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.accent,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("正在检查更新…", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "当前 ${vm.appVersionName()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
'''
assert anchor in u
u = u.replace(anchor, checking + anchor, 1)

# 说明行加「检查时间」
old_sub = '''                                        Text(
                                            "当前 ${vm.appVersionName()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )'''
new_sub = '''                                        Text(
                                            buildString {
                                                append("当前 ${vm.appVersionName()}")
                                                val at = vm.lastUpdateCheckAt
                                                if (at > 0) {
                                                    val min = ((System.currentTimeMillis() - at) / 60000).coerceAtLeast(0)
                                                    append(" · ")
                                                    append(if (min <= 0) "刚刚检查过" else "上次检查 ${min} 分钟前")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )'''
assert old_sub in u
u = u.replace(old_sub, new_sub, 1)
io.open(p2, "w", encoding="utf-8").write(u)
print("ProfileScreen patched")
