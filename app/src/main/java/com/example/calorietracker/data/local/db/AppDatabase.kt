package com.example.calorietracker.data.local.db

import androidx.room.*
import com.example.calorietracker.data.local.db.dao.*
import com.example.calorietracker.data.local.db.entity.*

@Database(
    entities = [UserProfileEntity::class, MealEntryEntity::class, MealItemEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profiles(): UserProfileDao

    abstract fun meals(): MealDao
}
