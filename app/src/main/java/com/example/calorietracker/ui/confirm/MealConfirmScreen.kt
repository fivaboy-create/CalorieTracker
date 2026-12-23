package com.example.calorietracker.ui.confirm

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.calorietracker.domain.calculator.MealAdjustmentCalculator
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.ui.capture.CaptureViewModel
import com.example.calorietracker.ui.components.*
import com.example.calorietracker.ui.home.Thumbnail
import com.example.calorietracker.ui.recipe.RecipeLibrary
import com.example.calorietracker.ui.theme.*

@Composable
fun MealConfirmScreen(
    vm: CaptureViewModel,
    d: MealDraft,
    busy: Boolean,
    error: String?,
    update: (MealDraft) -> Unit,
    back: () -> Unit,
    save: () -> Unit,
) {
    val a = remember(d) { MealAdjustmentCalculator.adjust(d) }
    val total = a.total
    var edit by rememberSaveable { mutableStateOf<Int?>(if (d.items.isEmpty()) -1 else null) }
    var library by rememberSaveable { mutableStateOf(false) }
    var rememberMeal by rememberSaveable { mutableStateOf(false) }
    if (library || rememberMeal)
        RecipeLibrary(
            vm,
            hint = d.userHint,
            seed = if (rememberMeal) Recipe.fromMeal(d) else null,
            dismiss = {
                library = false
                rememberMeal = false
            },
        ) { food ->
            library = false
            update(d.withFoods(d.items + food))
        }
    var grams by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Heading(if (d.id == 0L) "确认餐食" else "编辑记录")
            Spacer(Modifier.weight(1f))
            Caption(d.date.toString())
            TextButton(back, enabled = !busy) { Text("取消") }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Panel {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Thumbnail(d.image, 68)
                    Column {
                        Caption(d.scene.label + if (d.label) "  ·  已读取营养表" else "")
                        Text(
                            "约 ${energy(total.kcal)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 27.sp,
                            color = Pine,
                        )
                        Caption("参考区间  ${energy(a.low,false)}–${energy(a.high)}")
                    }
                }
                Text(
                    "蛋白质 ${total.protein.short()}g    碳水 ${total.carbs.short()}g    脂肪 ${total.fat.short()}g",
                    fontSize = 14.sp,
                )
                Field("餐食名称", d.summary) { update(d.copy(summary = it.take(80))) }
                d.hintConflict?.let { Note("识别时发现说明与照片可能不符 · $it") }
                if (d.image != null || d.userHint.isNotBlank()) {
                    OutlinedTextField(
                        d.userHint,
                        { update(d.copy(userHint = it.take(FoodHint.LIMIT))) },
                        Modifier.fillMaxWidth(),
                        label = { Text("补充说明") },
                        maxLines = 4,
                        enabled = !busy,
                    )
                    Caption("修改说明只更新记录，不会重新识别或改变热量。")
                }
                d.reference?.takeUnless { it == "无" }?.let { Caption("估重参考 · $it") }
                d.note?.let { Caption(it) }
                if (d.label) Caption("请对照包装核对每份或每 100 克的热量、营养素和实际食用量。")
                if (d.clamped || d.items.any { it.confidence < .6 })
                    Note("当前估算把握度较低，建议轻点下方份量或克重微调。")
            }
            Panel {
                Choices(MealType.entries, d.type, { it.label }) { update(d.copy(type = it)) }
                Caption("份量  ·  手动指定克重的食材除外")
                Choices(
                    PortionSize.entries,
                    d.portion,
                    { it.label + " " + it.scale.shortPrecise() + "×" },
                ) {
                    update(d.copy(portion = it))
                }
                Caption(if (d.scene == SceneType.COOKED_DISH) "烹调油量" else "油量修正（可选）")
                Choices(OilLevel.entries, d.oil, { it.label }) { update(d.copy(oil = it)) }
                Caption("实吃比例")
                Choices(listOf(.25, .5, .75, 1.0), d.eaten, { "${(it*100).toInt()}%" }) {
                    update(d.copy(eaten = it))
                }
            }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading("食物明细")
                    Spacer(Modifier.weight(1f))
                    TextButton({ edit = -1 }) { Text("＋ 添加食物") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton({ library = true }, enabled = !busy) { Text("我的食物") }
                    if (d.items.isNotEmpty())
                        TextButton({ rememberMeal = true }, enabled = !busy) { Text("记住这份配方") }
                }
                if (d.items.isEmpty()) Caption("请至少添加一项食物。")
                d.items.forEachIndexed { i, item ->
                    val v = a.values[i]
                    HorizontalDivider(color = Paper)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { edit = i }) {
                            Text(item.name, fontWeight = FontWeight.Bold)
                            Caption("${item.method}  ·  ${energy(v.kcal)}")
                        }
                        TextButton({ grams = i }) { Text("${v.grams.short()} g  ✎") }
                        TextButton({
                            update(d.withFoods(d.items.filterIndexed { j, _ -> j != i }))
                        }) {
                            Text("移除", color = Coral)
                        }
                    }
                    Caption(
                        "蛋白质 ${v.protein.short()} g    碳水 ${v.carbs.short()} g    脂肪 ${v.fat.short()} g"
                    )
                }
                Caption("显示实吃量。点克重调整整份重量，点名称编辑基础营养。")
            }
            Caption(disclaimer)
            Spacer(Modifier.height(6.dp))
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            error?.let { Note(it) }
            Primary(
                if (busy) "保存中…" else "保存记录   ·   ${energy(total.kcal)}",
                !busy && d.items.isNotEmpty(),
                save,
            )
        }
    }
    edit?.let { index ->
        FoodEditor(d.items.getOrNull(index), { edit = null }) { food ->
            val next =
                if (index < 0) d.items + food
                else d.items.mapIndexed { i, f -> if (i == index) food else f }
            update(d.withFoods(next))
            edit = null
        }
    }
    grams?.let { i ->
        val f = d.items[i]
        var text by rememberSaveable {
            mutableStateOf((f.manual ?: f.base.grams * d.portion.scale).short())
        }
        fun apply(value: Double?) {
            update(
                d.copy(
                    items =
                        d.items.mapIndexed { j, item ->
                            if (i == j) item.copy(manual = value) else item
                        }
                )
            )
            grams = null
        }
        AlertDialog(
            { grams = null },
            title = { Text(f.name) },
            text = {
                Column {
                    Field("整份重量 g", text, number = true) { text = it }
                    Caption("输入实吃前的重量，营养值将等比换算。")
                }
            },
            confirmButton = {
                TextButton({ apply(text.toDoubleOrNull()) }, enabled = text.amount(3000.0) > 0) {
                    Text("确认")
                }
            },
            dismissButton = { TextButton({ apply(null) }) { Text("按份量计算") } },
        )
    }
}

internal fun Double.shortPrecise() =
    java.math.BigDecimal.valueOf(this)
        .setScale(3, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()

private fun String.amount(max: Double = 500.0) =
    if (isEmpty()) 0.0 else toDoubleOrNull()?.takeIf { it in 0.0..max } ?: -1.0

@Composable
internal fun FoodEditor(
    food: Food?,
    cancel: () -> Unit,
    ingredient: Boolean = false,
    done: (Food) -> Unit,
) {
    var per100 by rememberSaveable { mutableStateOf(false) }
    val maxKcal = if (ingredient && !per100) 50000.0 else 5000.0
    val maxMacro = if (ingredient && !per100) 3000.0 else 500.0
    var name by rememberSaveable { mutableStateOf(food?.name.orEmpty()) }
    var weight by rememberSaveable { mutableStateOf(food?.base?.grams?.shortPrecise() ?: "100") }
    var kcal by rememberSaveable { mutableStateOf(food?.base?.kcal?.shortPrecise().orEmpty()) }
    var protein by rememberSaveable {
        mutableStateOf(food?.base?.protein?.shortPrecise().orEmpty())
    }
    var carbs by rememberSaveable { mutableStateOf(food?.base?.carbs?.shortPrecise().orEmpty()) }
    var fat by rememberSaveable { mutableStateOf(food?.base?.fat?.shortPrecise().orEmpty()) }
    var method by rememberSaveable { mutableStateOf(food?.method.orEmpty()) }
    val valid =
        name.isNotBlank() &&
            weight.amount(3000.0) >= 1 &&
            kcal.isNotBlank() &&
            kcal.amount(maxKcal) >= 0 &&
            minOf(protein.amount(maxMacro), carbs.amount(maxMacro), fat.amount(maxMacro)) >= 0
    AlertDialog(
        cancel,
        title = { Heading(if (ingredient) "配方原料" else if (food == null) "添加食物" else "编辑基础营养") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Field("食物名称", name) { name = it.take(48) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("重量 g", weight, Modifier.weight(1f), true, weight.amount(3000.0) < 1) {
                        weight = it
                        if (
                            ingredient &&
                                food != null &&
                                food.base.grams > 0 &&
                                it.amount(3000.0) >= 1
                        ) {
                            val scaled = food.base.atWeight(it.amount(3000.0))
                            kcal = scaled.kcal.shortPrecise()
                            protein = scaled.protein.shortPrecise()
                            carbs = scaled.carbs.shortPrecise()
                            fat = scaled.fat.shortPrecise()
                        }
                    }
                    Field("热量 kcal", kcal, Modifier.weight(1f), true, kcal.amount(maxKcal) < 0) {
                        kcal = it
                    }
                }
                if (ingredient && food != null) Caption("改重量会按原配方等比换算，请先填重量再修正营养。")
                if (ingredient && food == null)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(per100, { per100 = it })
                        Text("按每 100 克填写营养")
                    }
                Caption(
                    if (per100) "重量填实际用量，热量和三项营养素填每 100 克的数值。" else "填写上述重量对应的总热量。下方营养素可选，单位为克。"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Field("蛋白质", protein, Modifier.weight(1f), true, protein.amount(maxMacro) < 0) {
                        protein = it
                    }
                    Field("碳水", carbs, Modifier.weight(1f), true, carbs.amount(maxMacro) < 0) {
                        carbs = it
                    }
                    Field("脂肪", fat, Modifier.weight(1f), true, fat.amount(maxMacro) < 0) {
                        fat = it
                    }
                }
                Field("烹饪方式（可选）", method) { method = it.take(24) }
                if (
                    weight.amount(3000.0) < 1 ||
                        kcal.amount(maxKcal) < 0 ||
                        minOf(
                            protein.amount(maxMacro),
                            carbs.amount(maxMacro),
                            fat.amount(maxMacro),
                        ) < 0
                )
                    Note(
                        "重量需至少 1 g 且不超过 3000 g，热量上限 ${maxKcal.toInt()} kcal，单项营养素上限 ${maxMacro.toInt()} g。"
                    )
            }
        },
        confirmButton = {
            TextButton(
                {
                    val base =
                        Nutrients(
                                if (per100) 100.0 else weight.amount(3000.0),
                                kcal.amount(maxKcal),
                                protein.amount(maxMacro),
                                carbs.amount(maxMacro),
                                fat.amount(maxMacro),
                            )
                            .let { if (per100) it.atWeight(weight.amount(3000.0)) else it }
                    done(
                        (food ?: Food(name, base)).editBase(
                            name.trim(),
                            base,
                            method.ifBlank { "未知" },
                        )
                    )
                },
                enabled = valid,
            ) {
                Text("确定")
            }
        },
        dismissButton = { TextButton(cancel) { Text("取消") } },
    )
}
