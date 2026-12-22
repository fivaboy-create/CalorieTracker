package com.example.calorietracker

import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.setContent
import com.example.calorietracker.ui.home.HomeViewModel
import com.example.calorietracker.ui.navigation.AppNavHost
import com.example.calorietracker.ui.theme.TrackerTheme

class MainActivity : ComponentActivity() {
    private val home by viewModels<HomeViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TrackerTheme { AppNavHost(home) } }
    }

    override fun onResume() {
        super.onResume()
        home.resume()
    }
}
