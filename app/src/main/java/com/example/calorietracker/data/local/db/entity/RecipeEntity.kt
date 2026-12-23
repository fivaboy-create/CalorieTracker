package com.example.calorietracker.data.local.db.entity

import androidx.room.*

@Entity(tableName = "recipes", indices = [Index(value = ["name"], unique = true)])
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val yieldGrams: Double,
    val ingredients: String,
)
