package com.fitshape.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitshape.core.EnergyTarget
import com.fitshape.data.AppViewModel
import com.fitshape.data.Intake
import com.fitshape.model.Food
import com.fitshape.model.MealType
import com.fitshape.ui.theme.LocalFsPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val data = vm.data
    val palette = LocalFsPalette.current
    val target = vm.target()
    val intake = vm.intake(vm.todayIso())
    val burned = vm.burnedOn(vm.todayIso()).toDouble()
    val budget = target?.budgetWithBurn(burned) ?: 0.0
    var sheetForMeal by remember { mutableStateOf<MealType?>(null) }
    var showCustom by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // 忌口提醒：待确认的食物（名称 + 命中词），命中时不立即写入
    var pendingFood by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var pendingHit by remember { mutableStateOf("") }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Caps(dayLabel(vm.today()))
            Text("今日饮食", style = MaterialTheme.typography.headlineLarge)
        }
        item {
            FsCard {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Caps("已摄入")
                            Text(
                                fmt0(intake.kcal),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "预算 ${fmt0(budget)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                if (budget - intake.kcal >= 0) "还剩 ${fmt0(budget - intake.kcal)} kcal" else "超出 ${fmt0(intake.kcal - budget)} kcal",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (budget - intake.kcal >= 0) palette.accent else palette.danger,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        NutrientChip("蛋白", intake.protein, target?.proteinG, palette.protein)
                        NutrientChip("碳水", intake.carb, target?.carbG, palette.carb)
                        NutrientChip("脂肪", intake.fat, target?.fatG, palette.fat)
                    }
                }
            }
        }

        MealType.entries.forEach { meal ->
            val entries = vm.mealsOn(vm.todayIso()).filter { it.meal == meal }
            item {
                FsCard(padding = PaddingValues(16.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(meal.label, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${fmt0(entries.sumOf { it.kcal })} kcal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.weight(1f))
                            // 用文字+图标的按钮，避免用户找不到食物库入口
                            Surface(
                                modifier = Modifier.heightIn(min = 48.dp).clickable { sheetForMeal = meal },
                                shape = RoundedCornerShape(12.dp),
                                color = palette.accent.copy(alpha = 0.12f),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Add, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("从食物库添加", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                                }
                            }
                        }
                        if (entries.isEmpty()) {
                            Text(
                                "还没有记录",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            entries.forEach { e ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(e.name, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            if (e.grams > 0) "${fmt0(e.grams)} g · 蛋白 ${fmt0(e.protein)} g" else "蛋白 ${fmt0(e.protein)} g",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        "${fmt0(e.kcal)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Surface(
                                        modifier = Modifier.size(28.dp).clickable { vm.deleteMeal(e.id) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close, "删除",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("添加自定义食物") { showCustom = true }
                GhostButton("清空今天") { vm.clearTodayMeals() }
            }
        }

        // 我的菜谱：一次输入、长期复用
        val menu = vm.savedMeals()
        if (menu.isNotEmpty()) {
            item {
                FsCard {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("我的菜谱", style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    "${menu.size} 项 · 点一下就加进这一餐",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        menu.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(m.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${m.kcal.roundToInt()} kcal · 蛋白 ${m.protein.roundToInt()} g" +
                                            (if (m.usedCount > 0) " · 用过 ${m.usedCount} 次" else ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    "加到午餐",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LocalFsPalette.current.accent,
                                    modifier = Modifier.clickNoRipple {
                                        vm.addSavedMealToMeal(m.id, MealType.LUNCH)
                                    },
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "删",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.clickNoRipple { vm.deleteSavedMeal(m.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "热量为数据库参考值，外卖与餐馆菜品油量差异可能达 ±30%。记录的目的是看趋势，不必精确到个位数。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }

    if (sheetForMeal != null) {
        ModalBottomSheet(
            onDismissRequest = { sheetForMeal = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            FoodPicker(
                vm = vm,
                meal = sheetForMeal!!,
                onPick = { food, grams ->
                    val meal = sheetForMeal!!
                    sheetForMeal = null
                    val hit = vm.checkTaboo(food.name).firstOrNull()
                    if (hit != null && !vm.wasRemindedToday(hit)) {
                        pendingHit = hit
                        pendingFood = food.name to { vm.addMeal(food, grams, meal) }
                    } else {
                        vm.addMeal(food, grams, meal)
                    }
                },
                onClose = { sheetForMeal = null },
            )
        }
    }

    if (showCustom) {
        CustomFoodDialog(
            onDismiss = { showCustom = false },
            onAdd = { name, kcal, p, c, f, meal, save ->
                showCustom = false
                if (save) vm.saveToMenu(name, 0.0, kcal, p, c, f)
                val hit = vm.checkTaboo(name).firstOrNull()
                if (hit != null && !vm.wasRemindedToday(hit)) {
                    pendingHit = hit
                    pendingFood = name to { vm.addCustomMeal(name, kcal, p, c, f, meal) }
                } else {
                    vm.addCustomMeal(name, kcal, p, c, f, meal)
                }
            },
        )
    }

    // 忌口提醒：命中疾病/自定义忌口时明确提醒，但同一天同词只提醒一次，不骚扰
    if (pendingFood != null) {
        val condition = vm.healthProfile().conditions.firstOrNull { c ->
            com.fitshape.core.DietaryGuard.recommendationsFor(c).avoid.any { pendingHit.contains(it) || it.contains(pendingHit) }
        } ?: ""
        AlertDialog(
            onDismissRequest = { pendingFood = null },
            title = { Text("忌口提醒") },
            text = {
                Text(
                    com.fitshape.core.DietaryGuard.reminderText(pendingHit, condition) +
                        "\n\n这是善意提醒，不代表你不能吃；如有需要可咨询医生。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.markTabooReminded(pendingHit)
                    pendingFood?.second?.invoke()
                    pendingFood = null
                }) { Text("仍然记录") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingFood = null }) { Text("取消") }
                    TextButton(onClick = { pendingFood = null }) { Text("换一样") }
                }
            },
        )
    }
}

@Composable
private fun NutrientChip(label: String, value: Double, goal: Double?, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${fmt0(value)}" + (goal?.let { " / ${fmt0(it)}" } ?: ""),
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodPicker(
    vm: AppViewModel,
    meal: MealType,
    onPick: (Food, Double) -> Unit,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("全部") }
    var pending by remember { mutableStateOf<Food?>(null) }
    val categories = remember(vm.foods) { listOf("全部") + vm.foods.map { it.category }.distinct() }
    val filtered = remember(query, category, vm.foods) {
        vm.foods.filter { f ->
            (category == "全部" || f.category == category) &&
                (query.isBlank() || f.name.contains(query, true) || f.id.contains(query, true))
        }
    }

    Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("添加到${meal.label}", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            GhostButton("关闭") { onClose() }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索食物，如 鸡胸 / 米饭") },
            leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { c ->
                Pill(c, category == c) { category = c }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (filtered.isEmpty()) {
            Text(
                "没有找到，试试用「自定义食物」直接填热量。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            LazyColumn(Modifier.fillMaxWidth()) {
                items(filtered) { f ->
                    Row(
                        Modifier.fillMaxWidth().clickable { pending = f }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "${fmt0(f.kcal)} kcal / 100${f.unit} · 蛋白 ${fmt0(f.protein)} · ${f.servingLabel}≈${fmt0(f.servingGrams)}${f.unit}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            // 钠对高血压/肾病用户是安全信息：高钠食物明确标出
                            if (f.sodiumMg >= 400.0) {
                                Text(
                                    "高钠 ${fmt0(f.sodiumMg)} mg/100${f.unit} · 高血压/肾病留意",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalFsPalette.current.danger,
                                )
                            }
                        }
                        Text(
                            "${fmt0(f.kcal * f.servingGrams / 100)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalFsPalette.current.accent,
                        )
                    }
                }
            }
        }
    }

    pending?.let { food ->
        QuantityDialog(food = food, onDismiss = { pending = null }) { grams ->
            onPick(food, grams)
            pending = null
        }
    }
}

@Composable
private fun QuantityDialog(food: Food, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var grams by remember(food.id) { mutableStateOf(fmt0(food.servingGrams)) }
    val g = grams.toDoubleOrNull()?.coerceIn(1.0, 2000.0) ?: food.servingGrams
    val ratio = g / 100.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(food.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = grams,
                    onValueChange = { s -> grams = s.filter { it.isDigit() || it == '.' } },
                    label = { Text("重量（${food.unit}）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(food.servingGrams, 50.0, 100.0, 200.0).distinct().take(4).forEach { preset ->
                        Pill("${fmt0(preset)}", g == preset) { grams = fmt0(preset) }
                    }
                }
                Text(
                    "${fmt0(food.kcal * ratio)} kcal · 蛋白 ${fmt0(food.protein * ratio)} · 碳水 ${fmt0(food.carb * ratio)} · 脂肪 ${fmt0(food.fat * ratio)} g"
                        + if (food.sodiumMg >= 400.0) " · 钠 ${fmt0(food.sodiumMg * ratio)} mg（偏高）" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (food.sodiumMg >= 400.0) LocalFsPalette.current.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    food.servingLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(g) }) { Text("添加") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun CustomFoodDialog(
    onDismiss: () -> Unit,
    onAdd: (String, Double, Double, Double, Double, MealType, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    var f by remember { mutableStateOf("") }
    var meal by remember { mutableStateOf(MealType.LUNCH) }
    var saveToMenu by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义食物") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("名称") }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                )
                NumberField("热量", kcal, "kcal", Modifier.fillMaxWidth()) { kcal = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("蛋白", p, "g", Modifier.weight(1f)) { p = it }
                    NumberField("碳水", c, "g", Modifier.weight(1f)) { c = it }
                    NumberField("脂肪", f, "g", Modifier.weight(1f)) { f = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealType.entries.forEach { m -> Pill(m.label, meal == m) { meal = m } }
                }
                Row(
                    Modifier.fillMaxWidth().clickNoRipple { saveToMenu = !saveToMenu },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = saveToMenu, onCheckedChange = { saveToMenu = it })
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "保存到我的菜谱（以后不用重新输）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val k = kcal.toDoubleOrNull() ?: 0.0
                if (name.isBlank() || k <= 0) return@TextButton
                onAdd(
                    name, k,
                    p.toDoubleOrNull() ?: 0.0, c.toDoubleOrNull() ?: 0.0, f.toDoubleOrNull() ?: 0.0,
                    meal, saveToMenu,
                )
            }) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
