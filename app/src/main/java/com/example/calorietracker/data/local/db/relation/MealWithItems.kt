package com.example.calorietracker.data.local.db.relation

import androidx.room.*
import com.example.calorietracker.data.local.db.entity.*
import kotlinx.serialization.Serializable

@Serializable
data class MealWithItems(
    @Embedded val entry: MealEntryEntity,
    @Relation(parentColumn = "id", entityColumn = "mealEntryId") val items: List<MealItemEntity>,
)

@Serializable
data class DailyAggregateRow(
    val dateKey: String,
    val totalKcal: Int,
    val totalProteinG: Double,
    val totalCarbsG: Double,
    val totalFatG: Double,
)
