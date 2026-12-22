package com.example.calorietracker.data.local.db.entity

import androidx.room.*
import com.example.calorietracker.data.local.db.entity.*
import kotlinx.serialization.Serializable

@Entity(tableName = "user_profile")
@Serializable
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val gender: String, // "MALE" | "FEMALE"
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val activityLevel:
        String, // "SEDENTARY" | "LIGHT" | "MODERATE" | "VERY_ACTIVE" | "EXTRA_ACTIVE"
    val goalType: String, // "CUT" | "MAINTAIN" | "BULK"
    val bmr: Int,
    val tdee: Int,
    val targetCalories: Int,
    val targetProteinG: Int,
    val targetCarbsG: Int,
    val targetFatG: Int,
    val updatedAtEpochMs: Long,
)
