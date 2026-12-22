package com.example.calorietracker

import android.app.Application
import com.example.calorietracker.di.AppContainer

class CalorieTrackerApp : Application() {
    val container by lazy { AppContainer(this) }
}
