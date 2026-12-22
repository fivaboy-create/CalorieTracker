package com.example.calorietracker.domain.calculator

import com.example.calorietracker.domain.model.*
import kotlin.math.round

object CalorieCalculator {
    fun calculate(profile: Profile): DailyTargets =
        with(profile) {
            require(age in 12..100 && height in 100.0..250.0 && weight in 25.0..300.0)
            val male = gender == Gender.MALE
            val bmr = 10 * weight + 6.25 * height - 5 * age + if (male) 5 else -161
            val tdee = round(bmr * activity.factor).toInt()
            val floor = if (goal == GoalType.BULK) 0 else if (male) 1500 else 1200
            val kcal = maxOf(floor, tdee + goal.delta)
            val protein = round(kcal * goal.protein / 4).toInt()
            val fat = round(kcal * goal.fat / 9).toInt()
            val carbs = round((kcal - 4 * protein - 9 * fat) / 4.0).toInt().coerceAtLeast(0)
            DailyTargets(bmr, tdee, kcal, protein, carbs, fat, kcal > tdee + goal.delta)
        }
}
