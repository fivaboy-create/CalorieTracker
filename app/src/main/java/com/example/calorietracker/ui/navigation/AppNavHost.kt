package com.example.calorietracker.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.example.calorietracker.R
import com.example.calorietracker.domain.calculator.CalorieCalculator
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.ui.capture.*
import com.example.calorietracker.ui.components.*
import com.example.calorietracker.ui.confirm.MealConfirmScreen
import com.example.calorietracker.ui.history.WeekChart
import com.example.calorietracker.ui.home.*
import com.example.calorietracker.ui.navigation.AppRoute.ANALYZE
import com.example.calorietracker.ui.navigation.AppRoute.CAPTURE
import com.example.calorietracker.ui.navigation.AppRoute.CONFIRM
import com.example.calorietracker.ui.navigation.AppRoute.HISTORY
import com.example.calorietracker.ui.navigation.AppRoute.HOME
import com.example.calorietracker.ui.navigation.AppRoute.PROFILE
import com.example.calorietracker.ui.navigation.AppRoute.SETTINGS
import com.example.calorietracker.ui.onboarding.*
import com.example.calorietracker.ui.recipe.RecipeLibrary
import com.example.calorietracker.ui.settings.SettingsScreen
import com.example.calorietracker.ui.theme.*
import java.time.LocalDate

object AppRoute {
    const val HOME = "home"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val PROFILE = "onboarding"
    const val CAPTURE = "capture"
    const val ANALYZE = "analyzing"
    const val CONFIRM = "meal_confirm"
}

@Composable
fun AppNavHost(vm: HomeViewModel) {
    val capture: CaptureViewModel = viewModel()
    val editing by capture.state.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    val route = current?.destination?.route
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.messages.collect { snack.showSnackbar(it) } }
    val tabs = listOf(HOME, HISTORY, SETTINGS)
    CompositionLocalProvider(LocalKj provides state.kj) {
        Scaffold(
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                if (route in tabs && state.profile != null)
                    NavigationBar(containerColor = Color.White) {
                        tabs.forEachIndexed { i, r ->
                            NavigationBarItem(
                                route == r,
                                onClick = {
                                    if (r == HOME) vm.select(LocalDate.now())
                                    nav.navigate(r) {
                                        popUpTo(HOME)
                                        launchSingleTop = true
                                    }
                                },
                                icon = {
                                    when (i) {
                                        0 -> Icon(Icons.Default.Home, null)
                                        1 -> Icon(painterResource(R.drawable.chart), null)
                                        else -> Icon(Icons.Default.Settings, null)
                                    }
                                },
                                label = { Text(listOf("首页", "历史", "设置")[i]) },
                            )
                        }
                    }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                val profile = state.profile
                if (!state.ready) CircularProgressIndicator(Modifier.align(Alignment.Center))
                else if (profile == null) OnboardingScreen(null) { vm.profile(it) {} }
                else
                    NavHost(nav, HOME) {
                        fun close() {
                            capture.cancel()
                            nav.popBackStack()
                        }
                        fun confirm() {
                            capture.clearError()
                            nav.navigate(CONFIRM) { popUpTo(CAPTURE) { inclusive = true } }
                        }
                        composable(CAPTURE) {
                            BackHandler { close() }
                            if (editing.draft == null)
                                LaunchedEffect(Unit) {
                                    if (nav.currentDestination?.route == CAPTURE)
                                        nav.popBackStack(HOME, false)
                                }
                            else
                                CaptureScreen(
                                    capture,
                                    ::close,
                                    ::confirm,
                                    {
                                        nav.navigate(ANALYZE)
                                        capture.analyze(::confirm)
                                    },
                                    { nav.navigate("api") },
                                )
                        }
                        composable(ANALYZE) {
                            BackHandler {
                                capture.stopAnalysis()
                                nav.popBackStack()
                            }
                            if (editing.draft == null)
                                LaunchedEffect(Unit) {
                                    if (nav.currentDestination?.route == ANALYZE)
                                        nav.popBackStack(HOME, false)
                                }
                            else
                                AnalyzingScreen(
                                    capture,
                                    {
                                        capture.stopAnalysis()
                                        nav.popBackStack()
                                    },
                                    ::confirm,
                                    { nav.navigate("api") },
                                )
                        }
                        composable(CONFIRM) {
                            BackHandler { if (editing.busy == null) close() }
                            val draft = editing.draft
                            if (draft != null)
                                MealConfirmScreen(
                                    capture,
                                    draft,
                                    editing.busy != null,
                                    editing.error,
                                    capture::update,
                                    ::close,
                                ) {
                                    capture.save {
                                        vm.select(draft.date)
                                        nav.popBackStack(HOME, false)
                                    }
                                }
                            else
                                LaunchedEffect(Unit) {
                                    if (nav.currentDestination?.route == CONFIRM)
                                        nav.popBackStack(HOME, false)
                                }
                        }
                        composable("api") { SettingsScreen(true, { nav.popBackStack() }, {}) }
                        tabs.take(2).forEach { r ->
                            composable(r) {
                                var library by rememberSaveable { mutableStateOf(false) }
                                if (library)
                                    RecipeLibrary(capture, dismiss = { library = false }) { food ->
                                        library = false
                                        capture.update(
                                            MealDraft(date = state.date).withFoods(listOf(food))
                                        )
                                        nav.navigate(CONFIRM)
                                    }
                                HomeScreen(
                                    profile,
                                    state.date,
                                    state.meals,
                                    vm::select,
                                    { type, manual ->
                                        capture.begin(state.date, type)
                                        nav.navigate(if (manual) CONFIRM else CAPTURE)
                                    },
                                    {
                                        capture.begin(it.date, it.type, it)
                                        nav.navigate(CONFIRM)
                                    },
                                    { vm.delete(it) },
                                    { library = true },
                                    r == HISTORY,
                                ) {
                                    if (r == HISTORY)
                                        WeekChart(
                                            state.week,
                                            state.date,
                                            CalorieCalculator.calculate(profile).kcal,
                                            vm::select,
                                        )
                                }
                            }
                        }
                        composable(PROFILE) {
                            OnboardingScreen(profile) { vm.profile(it) { nav.popBackStack() } }
                        }
                        composable(SETTINGS) {
                            SettingsScreen(false, { nav.popBackStack() }, { nav.navigate(PROFILE) })
                        }
                    }
            }
        }
    }
}
