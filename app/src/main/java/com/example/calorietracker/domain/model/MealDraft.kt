package com.example.calorietracker.domain.model

import java.time.LocalDate

data class Nutrients(
    val grams: Double = 0.0,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
) {
    operator fun plus(v: Nutrients) =
        Nutrients(grams + v.grams, kcal + v.kcal, protein + v.protein, carbs + v.carbs, fat + v.fat)
}

data class Food(
    val name: String,
    val base: Nutrients,
    val manual: Double? = null,
    val method: String = "未知",
    val oil: OilLevel = OilLevel.NORMAL,
    val confidence: Double = 1.0,
)

data class MealDraft(
    val id: Long = 0,
    val date: LocalDate = LocalDate.now(),
    val type: MealType = MealType.at(),
    val scene: SceneType = SceneType.MANUAL,
    val summary: String = "",
    val items: List<Food> = emptyList(),
    val image: String? = null,
    val label: Boolean = false,
    val reference: String? = null,
    val note: String? = null,
    val clamped: Boolean = false,
    val raw: Int = 0,
    val low: Int = 0,
    val high: Int = 0,
    val portion: PortionSize = PortionSize.MEDIUM,
    val oil: OilLevel = OilLevel.NORMAL,
    val eaten: Double = 1.0,
    val recorded: Long = System.currentTimeMillis(),
)

data class Adjusted(val values: List<Nutrients>, val total: Nutrients, val low: Int, val high: Int)

data class Meal(val draft: MealDraft, val actual: Adjusted)
