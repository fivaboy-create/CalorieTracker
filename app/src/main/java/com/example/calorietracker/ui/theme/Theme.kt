package com.example.calorietracker.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

val Pine = Color(0xFF145840)
val Ink = Color(0xFF17362D)
val Muted = Color(0xFF5B7069)
val Paper = Color(0xFFF5F7F2)
val Mint = Color(0xFFE3F2E5)
val Lime = Color(0xFFC1EF87)
val Coral = Color(0xFFD45C40)
val LocalKj = compositionLocalOf { false }

@Composable
fun energy(kcal: Number, unit: Boolean = true): String {
    val kj = LocalKj.current
    val value = (kcal.toDouble() * if (kj) 4.184 else 1.0).roundToInt()
    return if (!unit) "$value" else if (kj) "$value kJ" else "$value kcal"
}

fun Double.short() =
    java.math.BigDecimal.valueOf(this)
        .setScale(1, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()

@Composable
fun TrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        lightColorScheme(
            primary = Pine,
            onPrimary = Color.White,
            primaryContainer = Mint,
            secondaryContainer = Mint,
            onSecondaryContainer = Pine,
            background = Paper,
            onBackground = Ink,
            surface = Color.White,
            onSurface = Ink,
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            surfaceContainerLow = Paper,
            outline = Color(0xFFB8C8BE),
            onSurfaceVariant = Muted,
        ),
        content = content,
    )
}
