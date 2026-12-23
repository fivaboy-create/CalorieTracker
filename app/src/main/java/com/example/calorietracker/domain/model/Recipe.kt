package com.example.calorietracker.domain.model

import com.example.calorietracker.domain.calculator.MealAdjustmentCalculator

fun Nutrients.atWeight(weight: Double): Nutrients {
    require(grams > 0 && weight > 0)
    val ratio = weight / grams
    return Nutrients(weight, kcal * ratio, protein * ratio, carbs * ratio, fat * ratio)
}

@kotlinx.serialization.Serializable
data class Recipe(
    val id: Long = 0,
    val name: String = "",
    val yieldGrams: Double = 0.0,
    val ingredients: List<Food> = emptyList(),
) {
    val valid
        get() = name.isNotBlank() && yieldGrams in 1.0..99999.0 && ingredients.isNotEmpty()

    val per100: Nutrients
        get() =
            ingredients
                .fold(Nutrients()) { sum, f -> sum + f.base }
                .copy(grams = yieldGrams)
                .atWeight(100.0)

    fun serving(grams: Double): Food {
        require(valid && grams in 1.0..3000.0)
        return Food(name.trim(), per100, manual = grams, method = "我的配方")
    }

    fun matches(hint: String): Boolean {
        val key = name.trim().replace(Regex("^(自制|我的|我做的|无糖|少油)+"), "").trim()
        return hint.isNotBlank() &&
            (hint.contains(name.trim(), true) || (key.length >= 2 && hint.contains(key, true)))
    }

    companion object {
        fun fromMeal(d: MealDraft): Recipe {
            val whole = MealAdjustmentCalculator.adjust(d.copy(eaten = 1.0))
            return Recipe(
                name = d.summary.take(48),
                yieldGrams = whole.total.grams,
                ingredients =
                    d.items.mapIndexed { i, f -> f.copy(base = whole.values[i], manual = null) },
            )
        }
    }
}
