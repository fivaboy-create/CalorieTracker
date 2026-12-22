package com.example.calorietracker

import com.example.calorietracker.domain.calculator.CalorieCalculator
import com.example.calorietracker.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class CalorieCalculatorTest {
    private val sample = Profile(Gender.MALE, 30, 175.0, 75.0, ActivityLevel.MODERATE, GoalType.CUT)

    @Test
    fun example() {
        assertEquals(
            DailyTargets(1698.75, 2633, 2233, 167, 225, 74, false),
            CalorieCalculator.calculate(sample),
        )
    }

    @Test
    fun floors() {
        val small = sample.copy(height = 150.0, weight = 40.0, activity = ActivityLevel.SEDENTARY)
        assertEquals(1500, CalorieCalculator.calculate(small).kcal)
        val female = CalorieCalculator.calculate(small.copy(gender = Gender.FEMALE))
        assertEquals(1026.5, female.bmr, 0.0)
        assertTrue(female.limited)
        assertEquals(1200, female.kcal)
    }

    @Test
    fun activitiesAndGoals() {
        assertEquals(
            listOf(2038, 2336, 2633, 2930, 3228),
            ActivityLevel.entries.map {
                CalorieCalculator.calculate(sample.copy(activity = it, goal = GoalType.MAINTAIN))
                    .kcal
            },
        )
        assertEquals(2883, CalorieCalculator.calculate(sample.copy(goal = GoalType.BULK)).kcal)
    }

    @Test(expected = IllegalArgumentException::class)
    fun badAge() {
        CalorieCalculator.calculate(sample.copy(age = 11))
    }

    @Test(expected = IllegalArgumentException::class)
    fun badWeight() {
        CalorieCalculator.calculate(sample.copy(weight = Double.NaN))
    }
}
