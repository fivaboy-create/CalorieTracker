package com.example.calorietracker.domain.model

data class Profile(
    val gender: Gender,
    val age: Int,
    val height: Double,
    val weight: Double,
    val activity: ActivityLevel,
    val goal: GoalType,
)

data class DailyTargets(
    val bmr: Double,
    val tdee: Int,
    val kcal: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val limited: Boolean,
)
