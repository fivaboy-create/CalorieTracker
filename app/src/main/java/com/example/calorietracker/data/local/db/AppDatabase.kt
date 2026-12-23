package com.example.calorietracker.data.local.db

import androidx.room.*
import com.example.calorietracker.data.local.db.dao.*
import com.example.calorietracker.data.local.db.entity.*

@Database(
    entities =
        [
            UserProfileEntity::class,
            MealEntryEntity::class,
            MealItemEntity::class,
            RecipeEntity::class,
        ],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profiles(): UserProfileDao

    abstract fun meals(): MealDao

    abstract fun recipes(): RecipeDao
}
