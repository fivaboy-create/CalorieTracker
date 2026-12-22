package com.example.calorietracker.ui.history

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.ui.components.*
import com.example.calorietracker.ui.theme.*
import java.time.LocalDate

@Composable
fun WeekChart(
    week: Map<LocalDate, Int>,
    selected: LocalDate,
    target: Int,
    select: (LocalDate) -> Unit,
) {
    val dates = week.keys.toList()
    val top = maxOf(target, week.values.maxOrNull() ?: 0, 1) * 1.14f
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Heading("近 7 日摄入")
            Caption("┄ 目标 ${energy(target)}")
        }
        if (dates.isNotEmpty()) {
            Canvas(
                Modifier.fillMaxWidth().height(112.dp).pointerInput(dates) {
                    detectTapGestures {
                        select(
                            dates[(it.x * dates.size / size.width).toInt().coerceIn(dates.indices)]
                        )
                    }
                }
            ) {
                val step = size.width / dates.size
                dates.forEachIndexed { i, date ->
                    val h = maxOf(3.dp.toPx(), size.height * week.getValue(date) / top)
                    drawRoundRect(
                        if (date == selected) Pine else Color(0xFFB4D9BE),
                        Offset(step * (i + .26f), size.height - h),
                        Size(step * .48f, h),
                        CornerRadius(6.dp.toPx()),
                    )
                }
                val y = size.height * (1 - target / top)
                drawLine(
                    Coral,
                    Offset(0f, y),
                    Offset(size.width, y),
                    3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(11f, 8f)),
                )
            }
            Row {
                dates.forEach { day ->
                    Column(
                        Modifier.weight(1f).clickable { select(day) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "${day.monthValue}/${day.dayOfMonth}",
                            color = if (day == selected) Pine else Muted,
                            fontSize = 12.sp,
                        )
                        Text(
                            energy(week.getValue(day), false),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
