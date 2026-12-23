package com.example.calorietracker.ui.recipe

import android.database.sqlite.SQLiteConstraintException
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.ui.capture.CaptureViewModel
import com.example.calorietracker.ui.components.*
import com.example.calorietracker.ui.confirm.FoodEditor
import com.example.calorietracker.ui.confirm.shortPrecise
import com.example.calorietracker.ui.theme.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Composable
fun RecipeLibrary(
    vm: CaptureViewModel,
    hint: String = "",
    seed: Recipe? = null,
    dismiss: () -> Unit,
    use: (Food) -> Unit,
) {
    val recipes by vm.recipes.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var editing by rememberSaveable { mutableStateOf(seed?.let { Json.encodeToString(it) }) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var removing by rememberSaveable { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun write(operation: suspend () -> Unit, done: () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                operation()
                done()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SQLiteConstraintException) {
                error = "已有同名配方，请换一个名称。"
            } catch (e: Exception) {
                error = "未能更新配方，请重试。"
            } finally {
                busy = false
            }
        }
    }
    fun back() {
        if (busy) return
        error = null
        if (editing == null || seed != null) dismiss() else editing = null
    }
    val initial = remember(editing) { editing?.let { Json.decodeFromString<Recipe>(it) } }
    Dialog(
        onDismissRequest = ::back,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = Paper) {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading(
                        when (initial?.id) {
                            null -> "我的食物"
                            0L -> "新建配方"
                            else -> "编辑配方"
                        }
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(::back, enabled = !busy) {
                        Text(if (initial == null) "关闭" else "取消")
                    }
                }
                error?.let { Note(it) }
                if (initial != null) {
                    RecipeEditor(initial, busy) { recipe ->
                        if (
                            recipes.any {
                                it.id != recipe.id && it.name.equals(recipe.name.trim(), true)
                            }
                        )
                            error = "已有同名配方，请换一个名称。"
                        else
                            write({ vm.saveRecipe(recipe) }) {
                                if (seed != null) dismiss() else editing = null
                            }
                    }
                } else {
                    val ordered =
                        remember(recipes, hint) { recipes.sortedByDescending { it.matches(hint) } }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                    ) {
                        item {
                            Primary("＋ 新建配方", !busy) {
                                error = null
                                editing = Json.encodeToString(Recipe())
                            }
                        }
                        item { Caption("配方只保存在本机。选择食物并填写重量，按配方换算热量和营养素。") }
                        if (recipes.isEmpty())
                            item {
                                Panel {
                                    Heading("试试自制酸奶")
                                    Text("按包装填写牛奶、菌种等原料的用量和营养，再填做好的酸奶总重量。下次只需输入吃了多少克。")
                                }
                            }
                        items(ordered, key = { it.id }) { recipe ->
                            val match = recipe.matches(hint)
                            Panel(if (match) Mint else androidx.compose.ui.graphics.Color.White) {
                                if (match) Caption("与补充说明匹配")
                                Text(recipe.name, fontWeight = FontWeight.Bold)
                                NutritionLine(recipe.per100)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Button({ selected = recipe.id }, enabled = !busy) {
                                        Text("使用配方")
                                    }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(
                                        {
                                            error = null
                                            editing = Json.encodeToString(recipe)
                                        },
                                        enabled = !busy,
                                    ) {
                                        Text("编辑")
                                    }
                                    TextButton({ removing = recipe.id }, enabled = !busy) {
                                        Text("删除", color = Coral)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        recipes
            .find { it.id == removing }
            ?.let { r ->
                ConfirmDelete("删除「${r.name}」？", "已保存的餐食记录会保留。", { removing = null }) {
                    removing = null
                    write({ vm.deleteRecipe(r.id) }) {}
                }
            }
        recipes
            .find { it.id == selected }
            ?.let { r -> ServingDialog(r, hint, { selected = null }, use) }
    }
}

@Composable
private fun NutritionLine(n: Nutrients) {
    Text("${n.grams.short()} g   ·   ${energy(n.kcal)}", color = Pine, fontWeight = FontWeight.Bold)
    Caption("蛋白质 ${n.protein.short()} g    碳水 ${n.carbs.short()} g    脂肪 ${n.fat.short()} g")
}

@Composable
private fun ServingDialog(recipe: Recipe, hint: String, cancel: () -> Unit, use: (Food) -> Unit) {
    var weight by
        rememberSaveable(recipe.id) {
            mutableStateOf(
                FoodHint.grams(hint)?.takeIf { recipe.matches(hint) }?.shortPrecise().orEmpty()
            )
        }
    val g = weight.toDoubleOrNull()?.takeIf { it in 1.0..3000.0 }
    AlertDialog(
        cancel,
        title = { Heading(recipe.name) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (hint.isNotBlank()) Caption("补充说明 · $hint")
                Field("本次重量 g", weight, number = true, error = weight.isNotEmpty() && g == null) {
                    weight = it
                }
                Caption("请确认重量（1–3000 g）。如果填的是实吃量，确认页实吃比例请选 100%。")
                if (g != null) NutritionLine(recipe.per100.atWeight(g))
            }
        },
        confirmButton = {
            TextButton({ g?.let { use(recipe.serving(it)) } }, enabled = g != null) { Text("加入餐食") }
        },
        dismissButton = { TextButton(cancel) { Text("取消") } },
    )
}

@Composable
private fun ColumnScope.RecipeEditor(initial: Recipe, busy: Boolean, save: (Recipe) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var yieldText by rememberSaveable {
        mutableStateOf(initial.yieldGrams.takeIf { it > 0 }?.shortPrecise().orEmpty())
    }
    var raw by rememberSaveable { mutableStateOf(Json.encodeToString(initial.ingredients)) }
    val foods = remember(raw) { Json.decodeFromString<List<Food>>(raw) }
    var edit by rememberSaveable { mutableStateOf<Int?>(null) }
    val recipe = Recipe(initial.id, name.trim(), yieldText.toDoubleOrNull() ?: 0.0, foods)
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Panel {
            Field("配方名称", name) { name = it.take(48) }
            Field(
                "整批成品净重 g",
                yieldText,
                number = true,
                error = yieldText.isNotEmpty() && recipe.yieldGrams !in 1.0..99999.0,
            ) {
                yieldText = it
            }
            Caption("填写做好后的总重量，扣除容器。按全部原料的营养合计换算，若过滤或倒掉部分原料，请修正用量。")
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading("整批原料")
                Spacer(Modifier.weight(1f))
                TextButton({ edit = -1 }) { Text("＋ 添加原料") }
            }
            if (foods.isEmpty()) Caption("请添加原料，填入实际用量和对应的营养值。")
            foods.forEachIndexed { i, f ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { edit = i }) {
                        Text(f.name)
                        Caption("${f.base.grams.short()} g · ${energy(f.base.kcal)}")
                    }
                    TextButton({ edit = i }) { Text("修改") }
                    TextButton({
                        raw = Json.encodeToString(foods.filterIndexed { j, _ -> j != i })
                    }) {
                        Text("移除", color = Coral)
                    }
                }
            }
        }
        if (recipe.yieldGrams in 1.0..99999.0 && foods.isNotEmpty())
            Panel(Mint) {
                Heading("每 100 克成品")
                NutritionLine(recipe.per100)
            }
        Spacer(Modifier.height(4.dp))
    }
    Box(Modifier.padding(vertical = 10.dp)) {
        Primary(if (busy) "保存中…" else "保存配方", recipe.valid && !busy) { save(recipe) }
    }
    edit?.let { i ->
        FoodEditor(foods.getOrNull(i), { edit = null }, ingredient = true) { food ->
            raw =
                Json.encodeToString(
                    if (i < 0) foods + food
                    else foods.mapIndexed { j, f -> if (i == j) food else f }
                )
            edit = null
        }
    }
}
