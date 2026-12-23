package com.example.calorietracker.data.local.db.entity

import androidx.room.*
import com.example.calorietracker.data.local.db.entity.*
import kotlinx.serialization.Serializable

@Entity(
    tableName = "meal_entries",
    indices =
        [
            Index(value = ["dateKey"]),
            Index(value = ["recordedAtEpochMs"]),
            Index(value = ["dateKey", "mealType"]),
        ],
)
@Serializable
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String, // 本地日期 "YYYY-MM-DD"，用于高效按日聚合
    val mealType: String, // "BREAKFAST" | "LUNCH" | "DINNER" | "SNACK"
    val sceneType: String, // "PACKAGED_FOOD" | "RAW_INGREDIENT" | "COOKED_DISH" | "MANUAL"
    val nutritionLabelDetected: Boolean = false,
    val dishSummary: String, // 例如 "番茄炒蛋盖饭"
    val imageLocalPath: String? = null, // app-private 路径，如 filesDir/meals/xxx.jpg
    val referenceObjectUsed: String? = null,
    val assumptionNote: String? = null,
    // 微调控制态
    val portionSize: String = "MEDIUM", // "SMALL" | "MEDIUM" | "LARGE"
    val oilLevel: String = "NORMAL", // "LIGHT" | "NORMAL" | "HEAVY"
    val eatenRatio: Double = 1.0, // 0.25 ~ 1.0
    // 当前生效的整餐汇总值（便于首页列表与 7 日趋势高速查询）
    val totalKcal: Int,
    val rangeMinKcal: Int,
    val rangeMaxKcal: Int,
    val totalProteinG: Double,
    val totalCarbsG: Double,
    val totalFatG: Double,
    // 原始 AI 估值（供重置或重算区间）
    val rawTotalKcal: Int,
    val rawRangeMinKcal: Int,
    val rawRangeMaxKcal: Int,
    val recordedAtEpochMs: Long,
    val wasClamped: Boolean = false,
    val updatedAtEpochMs: Long,
    val userHint: String? = null,
    val hintConflict: String? = null,
)
