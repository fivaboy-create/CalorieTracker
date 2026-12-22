package com.example.calorietracker.data.repository

import com.example.calorietracker.data.local.db.dao.UserProfileDao
import com.example.calorietracker.data.local.db.entity.UserProfileEntity
import com.example.calorietracker.data.local.prefs.AppPreferencesDataStore
import com.example.calorietracker.domain.calculator.CalorieCalculator
import com.example.calorietracker.domain.model.*
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.map

class UserProfileRepository(
    private val dao: UserProfileDao,
    private val prefs: AppPreferencesDataStore,
) {
    val profile =
        dao.observe().map { row ->
            row?.let {
                Profile(
                    Gender.valueOf(it.gender),
                    it.age,
                    it.heightCm,
                    it.weightKg,
                    ActivityLevel.valueOf(it.activityLevel),
                    GoalType.valueOf(it.goalType),
                )
            }
        }

    suspend fun save(p: Profile) =
        withContext(Dispatchers.IO) {
            val t = CalorieCalculator.calculate(p)
            dao.save(
                UserProfileEntity(
                    1,
                    p.gender.name,
                    p.age,
                    p.height,
                    p.weight,
                    p.activity.name,
                    p.goal.name,
                    t.bmr.roundToInt(),
                    t.tdee,
                    t.kcal,
                    t.protein,
                    t.carbs,
                    t.fat,
                    System.currentTimeMillis(),
                )
            )
            prefs.onboard()
        }
}
