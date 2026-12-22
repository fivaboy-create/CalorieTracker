package com.example.calorietracker.domain.calculator

import com.example.calorietracker.domain.model.*
import kotlin.math.roundToInt

object MealAdjustmentCalculator {
    fun adjust(draft: MealDraft): Adjusted =
        with(draft) {
            val values =
                items.map { food ->
                    val base = food.base
                    val scale =
                        food.manual?.takeIf { base.grams > 0 }?.div(base.grams) ?: portion.scale
                    val fat = base.fat * scale
                    val grams = base.grams * scale
                    val extra =
                        when (oil) {
                            OilLevel.LIGHT -> -minOf(fat * .15, 5.0)
                            OilLevel.NORMAL -> 0.0
                            OilLevel.HEAVY -> if (fat > .5) fat * .30 else grams * .04
                        }
                    Nutrients(
                        grams * eaten,
                        (base.kcal * scale + extra * 9).coerceAtLeast(0.0) * eaten,
                        base.protein * scale * eaten,
                        base.carbs * scale * eaten,
                        (fat + extra) * eaten,
                    )
                }
            val total = values.fold(Nutrients(), Nutrients::plus)
            // The effective total already includes the eaten fraction.
            val min = if (raw > 0) total.kcal * low / raw else total.kcal * .85
            val max = if (raw > 0) total.kcal * high / raw else total.kcal * 1.15
            Adjusted(values, total, min.roundToInt(), max.roundToInt())
        }
}
