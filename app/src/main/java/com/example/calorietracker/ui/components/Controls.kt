package com.example.calorietracker.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.ui.components.*
import com.example.calorietracker.ui.theme.*

const val disclaimer = "本应用提供的热量与营养素数据由 AI 视觉估算生成，仅供日常饮食记录参考，不构成医疗诊断、营养处方或临床控糖/称重指导。"

@Composable
fun Caption(value: String) {
    Text(value, color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
}

@Composable
fun Heading(value: String) {
    Text(value, fontSize = 19.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun Note(value: String) {
    Text(
        value,
        Modifier.fillMaxWidth()
            .background(Color(0xFFFFF2D2), RoundedCornerShape(14.dp))
            .padding(12.dp),
        color = Color(0xFF835006),
        fontSize = 14.sp,
    )
}

@Composable
fun Panel(color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(color, RoundedCornerShape(24.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

@Composable
fun Primary(label: String, enabled: Boolean = true, click: () -> Unit) {
    Button(
        click,
        Modifier.fillMaxWidth().heightIn(min = 54.dp),
        enabled = enabled,
        shape = RoundedCornerShape(17.dp),
    ) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun <T> Choices(options: List<T>, current: T, label: (T) -> String, onPick: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Paper, RoundedCornerShape(15.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { item ->
            val active = item == current
            Box(
                Modifier.weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Pine else Color.Transparent)
                    .selectable(active, role = androidx.compose.ui.semantics.Role.RadioButton) {
                        onPick(item)
                    }
                    .heightIn(min = 42.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(item),
                    color = if (active) Color.White else Muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
fun Field(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    number: Boolean = false,
    error: Boolean = false,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        text,
        { if (!number || it.matches(Regex("[0-9]{0,6}([.][0-9]{0,3})?"))) onChange(it) },
        modifier.fillMaxWidth(),
        label = { Text(title, fontSize = 13.sp) },
        singleLine = true,
        isError = error,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions =
            KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
    )
}

@Composable
fun ConfirmDelete(title: String, message: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(
        dismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(confirm) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(dismiss) { Text("取消") } },
    )
}
