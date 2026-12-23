package com.example.calorietracker.ui.home

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import com.example.calorietracker.R
import com.example.calorietracker.domain.calculator.CalorieCalculator
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.ui.components.*
import com.example.calorietracker.ui.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    profile: Profile,
    date: LocalDate,
    meals: List<Meal>,
    select: (LocalDate) -> Unit,
    add: (MealType?, Boolean) -> Unit,
    edit: (MealDraft) -> Unit,
    remove: (Long) -> Unit,
    openRecipes: () -> Unit,
    history: Boolean = false,
    chart: @Composable () -> Unit = {},
) {
    val target = CalorieCalculator.calculate(profile)
    val totals = meals.fold(Nutrients()) { t, m -> t + m.actual.total }
    val kcal = meals.sumOf { it.actual.total.kcal.roundToInt() }
    var deleting by remember { mutableStateOf<MealDraft?>(null) }
    val today = LocalDate.now()
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(bottom = 76.dp),
            state = listState,
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (history) "历史记录" else "一餐记",
                        fontWeight = FontWeight.Bold,
                        fontSize = 25.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton({ select(date.minusDays(1)) }) { Text("‹", fontSize = 24.sp) }
                    Text(
                        if (date == today) "今天"
                        else date.format(DateTimeFormatter.ofPattern("M 月 d 日")),
                        Modifier.clickable { select(today) },
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton({ select(date.plusDays(1)) }, enabled = date < today) {
                        Text("›", fontSize = 24.sp)
                    }
                }
            }
            if (history) item { chart() }
            item {
                Panel {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        val left = target.kcal - kcal
                        val tint = if (left < 0) Coral else Pine
                        Box(
                            Modifier.weight(1f).aspectRatio(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                                val w = 12.dp.toPx()
                                drawCircle(Mint, style = Stroke(w))
                                if (kcal > 0)
                                    drawArc(
                                        tint,
                                        -90f,
                                        360f * (kcal.toFloat() / target.kcal).coerceAtMost(1f),
                                        false,
                                        style = Stroke(w, cap = StrokeCap.Round),
                                    )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    if (left < 0) "已超出" else "剩余热量",
                                    fontSize = 13.sp,
                                    color = tint,
                                )
                                Text(
                                    energy(kotlin.math.abs(left), false),
                                    color = tint,
                                    fontSize = 27.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Caption(if (LocalKj.current) "kJ" else "kcal")
                            }
                        }
                        Column(
                            Modifier.weight(.93f),
                            verticalArrangement = Arrangement.spacedBy(13.dp),
                        ) {
                            Macro("蛋白质", totals.protein, target.protein, Color(0xFF2A9969))
                            Macro("碳水", totals.carbs, target.carbs, Color(0xFFEEA336))
                            Macro("脂肪", totals.fat, target.fat, Color(0xFF8877C5))
                        }
                    }
                    HorizontalDivider(color = Paper)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Caption("目标  ${energy(target.kcal)}")
                        Caption("已摄入  ${energy(kcal)}")
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Heading(
                            if (date == today) "今日餐食"
                            else "${date.year} 年 ${date.monthValue} 月 ${date.dayOfMonth} 日"
                        )
                    }
                    TextButton(openRecipes) { Text("我的食物") }
                }
            }
            MealType.entries.forEach { type ->
                val group = meals.filter { it.draft.type == type }
                item(key = type.name) {
                    var open by rememberSaveable(date.toString()) { mutableStateOf(true) }
                    Column(
                        Modifier.fillMaxWidth()
                            .background(Color.White, RoundedCornerShape(20.dp))
                            .padding(horizontal = 14.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                Modifier.weight(1f)
                                    .clickable { open = !open }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MealIcon(type)
                                Text(type.label, fontWeight = FontWeight.Bold)
                                if (group.isNotEmpty()) Caption(if (open) "▴" else "▾")
                                Spacer(Modifier.weight(1f))
                                Caption(
                                    if (group.isEmpty()) "未记录"
                                    else energy(group.sumOf { it.actual.total.kcal.roundToInt() })
                                )
                            }
                            IconButton({ add(type, false) }) {
                                Icon(Icons.Default.Add, "添加${type.label}", tint = Pine)
                            }
                        }
                        if (open)
                            group.forEach { m ->
                                val d = m.draft
                                HorizontalDivider(color = Paper)
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable { edit(d) }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Thumbnail(d.image, 44)
                                    Column(Modifier.weight(1f)) {
                                        Text(d.summary, maxLines = 2)
                                        if (d.eaten < 1) Caption("实吃 ${(d.eaten*100).toInt()}%")
                                    }
                                    Text(
                                        energy(m.actual.total.kcal),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    IconButton({ deleting = d }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            "删除记录",
                                            tint = Muted,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }
                    }
                }
            }
        }
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            color = Pine,
            contentColor = Color.White,
            shape = RoundedCornerShape(50),
            shadowElevation = 6.dp,
        ) {
            Row(
                Modifier.widthIn(max = 264.dp).height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val half = Modifier.weight(1f).fillMaxHeight()
                Row(
                    half.clickable(role = androidx.compose.ui.semantics.Role.Button) {
                        add(null, false)
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(painterResource(R.drawable.camera), null)
                    Text(" 拍照", fontWeight = FontWeight.Bold)
                }
                VerticalDivider(Modifier.height(22.dp), color = Lime)
                Box(
                    half.clickable(role = androidx.compose.ui.semantics.Role.Button) {
                        add(null, true)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("手动补记", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    deleting?.let { d ->
        ConfirmDelete("删除这条记录？", "将同时删除「${d.summary}」和它的本地照片。", { deleting = null }) {
            remove(d.id)
            deleting = null
        }
    }
}

@Composable
private fun Macro(name: String, value: Double, goal: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), fontSize = 13.sp)
        Text("${value.roundToInt()}/${goal}g", fontSize = 12.sp, color = Muted)
    }
    LinearProgressIndicator(
        progress = { (value / goal.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
        color = color,
        trackColor = Paper,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
fun Thumbnail(image: String?, size: Int) {
    val modifier = Modifier.size(size.dp).clip(RoundedCornerShape(12.dp))
    if (image == null) Image(painterResource(R.drawable.bowl), null, modifier)
    else
        AsyncImage(
            image,
            "餐食照片",
            modifier,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
}

@Composable
private fun MealIcon(type: MealType) {
    val colors = listOf(Color(0xFFFFEECA), Mint, Color(0xFFECE7FA), Color(0xFFFFE5DA))
    val tint = listOf(Color(0xFFB56D00), Pine, Color(0xFF7762A4), Coral)[type.ordinal]
    val icon =
        listOf(R.drawable.sun, R.drawable.bento, R.drawable.moon, R.drawable.apple)[type.ordinal]
    Box(
        Modifier.size(36.dp).background(colors[type.ordinal], RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(21.dp))
    }
}
