package com.example.calorietracker.di

import android.content.Context
import androidx.room.Room
import com.example.calorietracker.data.local.db.AppDatabase
import com.example.calorietracker.data.local.prefs.AppPreferencesDataStore
import com.example.calorietracker.data.repository.*

class AppContainer(context: Context) {
    private val database =
        Room.databaseBuilder(context, AppDatabase::class.java, "calorie_tracker.db").build()
    val prefs = AppPreferencesDataStore(context)
    val profiles = UserProfileRepository(database.profiles(), prefs)
    val images = com.example.calorietracker.core.image.ImageStorageManager(context)
    val vision =
        VisionRepository(
            prefs,
            com.example.calorietracker.core.security.SecureCredentialStore(context),
        )
    val recipes = RecipeRepository(database.recipes())
    val meals = MealRepository(database.meals(), context)
}
