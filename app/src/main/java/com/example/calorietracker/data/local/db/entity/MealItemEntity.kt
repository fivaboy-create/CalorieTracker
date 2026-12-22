package com.example.calorietracker.data.local.db.entity

import androidx.room.*
import com.example.calorietracker.data.local.db.entity.*
import kotlinx.serialization.Serializable

@Entity(
    tableName = "meal_items",
    foreignKeys =
        [
            ForeignKey(
                entity = MealEntryEntity::class,
                parentColumns = ["id"],
                childColumns = ["mealEntryId"],
                onDelete = ForeignKey.CASCADE,
            )
        ],
    indices = [Index(value = ["mealEntryId"])],
)
@Serializable
data class MealItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mealEntryId: Long,
    val name: String,
    val cookingMethod: String = "未知", // 如 "清炒" / "油炸" / "生鲜" / "包装即食"
    val oilLevel: String = "NORMAL", // 单项油度参考
    val confidence: Double = 0.7, // 0.0 ~ 1.0
    // AI 原始基准值（无损重算锚点）
    val baseGrams: Double,
    val baseKcal: Double,
    val baseProteinG: Double,
    val baseCarbsG: Double,
    val baseFatG: Double,
    // 若用户手动改过克重，保存覆盖值（否则为 null）
    val manualGramsOverride: Double? = null,
    // 当前生效值（按 5.6 公式计算后落库）
    val effectiveGrams: Double,
    val effectiveKcal: Double,
    val effectiveProteinG: Double,
    val effectiveCarbsG: Double,
    val effectiveFatG: Double,
)
