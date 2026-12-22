package com.example.calorietracker.ui.home

import android.app.Application
import androidx.lifecycle.*
import com.example.calorietracker.CalorieTrackerApp
import com.example.calorietracker.domain.model.*
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as CalorieTrackerApp).container
    private val date = MutableStateFlow(LocalDate.now())
    private val today = MutableStateFlow(LocalDate.now())
    private val sharing = SharingStarted.WhileSubscribed(5000)

    data class State(
        val ready: Boolean = false,
        val profile: Profile? = null,
        val date: LocalDate = LocalDate.now(),
        val meals: List<Meal> = emptyList(),
        val week: Map<LocalDate, Int> = emptyMap(),
        val kj: Boolean = false,
    )

    val state =
        combine(
                c.profiles.profile,
                date.flatMapLatest { d ->
                    combine(c.meals.day(d), today.flatMapLatest { c.meals.week(it) }) { meals, week
                        ->
                        State(date = d, meals = meals, week = week)
                    }
                },
                c.prefs.kj,
            ) { p, s, kj ->
                s.copy(ready = true, profile = p, kj = kj)
            }
            .stateIn(viewModelScope, sharing, State())
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 3)

    init {
        launchTask("未能整理未使用的图片") { c.meals.cleanup() }
    }

    fun select(d: LocalDate) {
        date.value = d
    }

    fun resume() {
        if (date.value == today.value) select(LocalDate.now())
        today.value = LocalDate.now()
    }

    fun launchTask(error: String, block: suspend () -> Unit) =
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                messages.emit(error)
            }
        }

    fun profile(p: Profile, done: () -> Unit) =
        launchTask("档案保存失败，请重试") {
            c.profiles.save(p)
            done()
        }

    fun delete(id: Long) = launchTask("删除未完成，请检查本地存储") { c.meals.delete(id) }
}
