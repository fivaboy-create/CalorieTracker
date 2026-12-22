package com.example.calorietracker.ui.onboarding

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.calorietracker.R
import com.example.calorietracker.domain.calculator.CalorieCalculator
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.ui.components.*
import com.example.calorietracker.ui.theme.*

@Composable
fun OnboardingScreen(old: Profile?, save: (Profile) -> Unit) {
    var gender by rememberSaveable { mutableStateOf(old?.gender ?: Gender.MALE) }
    var age by rememberSaveable { mutableStateOf(old?.age?.toString().orEmpty()) }
    var height by rememberSaveable { mutableStateOf(old?.height?.short().orEmpty()) }
    var weight by rememberSaveable { mutableStateOf(old?.weight?.short().orEmpty()) }
    var activity by rememberSaveable { mutableStateOf(old?.activity ?: ActivityLevel.LIGHT) }
    var goal by rememberSaveable { mutableStateOf(old?.goal ?: GoalType.MAINTAIN) }
    var menu by remember { mutableStateOf(false) }
    val a = age.toIntOrNull() ?: 0
    val h = height.toDoubleOrNull() ?: 0.0
    val w = weight.toDoubleOrNull() ?: 0.0
    val valid = a in 12..100 && h in 100.0..250.0 && w in 25.0..300.0
    val profile = Profile(gender, a, h, w, activity, goal)
    Page {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("一餐记", color = Pine, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(
                    if (old == null) "设定每日目标" else "我的饮食目标",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                )
                Caption("档案只保存在这台设备上")
            }
            Image(painterResource(R.drawable.bowl), null, Modifier.size(82.dp))
        }
        Panel {
            Heading("身体数据")
            Choices(Gender.entries, gender, { it.label }) { gender = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("年龄 · 岁", age, Modifier.weight(1f), true, age.isNotEmpty() && a !in 12..100) {
                    age = it
                }
                Field(
                    "身高 cm",
                    height,
                    Modifier.weight(1f),
                    true,
                    height.isNotEmpty() && h !in 100.0..250.0,
                ) {
                    height = it
                }
                Field(
                    "体重 kg",
                    weight,
                    Modifier.weight(1f),
                    true,
                    weight.isNotEmpty() && w !in 25.0..300.0,
                ) {
                    weight = it
                }
            }
            if (!valid) Caption("12–100 岁  ·  100–250 cm  ·  25–300 kg")
            HorizontalDivider(color = Paper)
            Box {
                Row(
                    Modifier.fillMaxWidth().clickable { menu = true }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(activity.label, fontWeight = FontWeight.SemiBold)
                        Caption(activity.example)
                    }
                    Text("活动等级  ▾", color = Pine, fontSize = 14.sp)
                }
                DropdownMenu(menu, { menu = false }) {
                    ActivityLevel.entries.forEach { level ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(level.label)
                                    Caption(level.example)
                                }
                            },
                            onClick = {
                                activity = level
                                menu = false
                            },
                        )
                    }
                }
            }
            Choices(GoalType.entries, goal, { it.label }) { goal = it }
        }
        Panel(Pine) {
            Text("每日热量目标", color = Mint)
            if (valid) {
                val t = CalorieCalculator.calculate(profile)
                Text(energy(t.kcal), color = Lime, fontWeight = FontWeight.Bold, fontSize = 32.sp)
                Text(
                    "蛋白质 ${t.protein}g    碳水 ${t.carbs}g    脂肪 ${t.fat}g",
                    color = Color.White,
                    fontSize = 14.sp,
                )
                Text(
                    "基础代谢 BMR ${t.bmr} kcal  ·  TDEE ${t.tdee} kcal",
                    color = Mint,
                    fontSize = 12.sp,
                )
                if (t.limited) Note("计算值偏低，已按应用下限设为 ${t.kcal} kcal。请结合个人情况咨询专业人士。")
                if (a < 18) Note("未成年人请与监护人和专业人士确认饮食目标。")
            } else Text("填好三项数据，即可预览每日目标。", color = Color.White)
        }
        Primary(if (old == null) "开始记录" else "保存目标", valid) { save(profile) }
        Caption(disclaimer)
    }
}
