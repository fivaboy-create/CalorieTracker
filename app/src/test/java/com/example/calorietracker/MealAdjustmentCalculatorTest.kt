package com.example.calorietracker

import com.example.calorietracker.domain.calculator.MealAdjustmentCalculator.adjust
import com.example.calorietracker.domain.model.*
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class MealAdjustmentCalculatorTest {
    val food = Food("示例", Nutrients(200.0, 400.0, 20.0, 35.0, 20.0))
    val d = MealDraft(items = listOf(food), raw = 400, low = 350, high = 450)

    @Test
    fun oilOnlyAffectsFatAndEnergy() {
        assertEquals(
            Nutrients(100.0, 227.0, 10.0, 17.5, 13.0),
            adjust(d.copy(oil = OilLevel.HEAVY, eaten = .5)).total,
        )
        assertEquals(373.0, adjust(d.copy(oil = OilLevel.LIGHT)).total.kcal, 0.0)
        val fatty = food.copy(base = food.base.copy(fat = 100.0))
        assertEquals(
            95.0,
            adjust(d.copy(items = listOf(fatty), oil = OilLevel.LIGHT)).total.fat,
            0.0,
        )
    }

    @Test
    fun zeroFatFallback() {
        val fried = Food("青菜", Nutrients(100.0, 20.0), method = "清炒")
        assertEquals(
            56.0,
            adjust(d.copy(items = listOf(fried), oil = OilLevel.HEAVY)).total.kcal,
            0.0,
        )
    }

    @Test
    fun overrideAndRange() {
        val a =
            adjust(
                d.copy(
                    items = listOf(food.copy(manual = 100.0)),
                    portion = PortionSize.LARGE,
                    eaten = .5,
                )
            )
        assertEquals(100.0, a.total.kcal, 0.0)
        assertEquals(88, a.low)
        assertEquals(113, a.high)
        assertEquals(340, adjust(d.copy(raw = 0)).low)
    }

    @Test
    fun reversible() {
        var draft = d
        repeat(1000) {
            for (p in PortionSize.entries) {
                draft = draft.copy(portion = p)
                assertEquals(400 * p.scale, adjust(draft).total.kcal, 0.0)
            }
        }
        assertEquals(food.base, adjust(draft.copy(portion = PortionSize.MEDIUM)).total)
    }

    @Test
    fun manualOnlyAppliesToOneItem() {
        val result =
            adjust(
                d.copy(
                    items = listOf(food, food.copy(manual = 50.0)),
                    portion = PortionSize.LARGE,
                    eaten = .5,
                )
            )
        assertEquals(320.0, result.total.kcal, 1e-6)
        assertEquals(160.0, result.total.grams, 1e-6)
        assertEquals(16.0, result.total.protein, 1e-6)
    }

    @Test
    fun zeroBaseIsFinite() {
        val empty = Food("无", Nutrients(), manual = 25.0)
        val result = adjust(MealDraft(items = listOf(empty), oil = OilLevel.HEAVY))
        assertEquals(Nutrients(), result.total)
        assertEquals(0, result.high)
    }

    @Test
    fun timeBuckets() {
        assertEquals(
            listOf(3, 0, 1, 3, 2, 3),
            listOf("04:59", "05:00", "10:30", "14:30", "17:00", "21:00").map {
                MealType.at(LocalTime.parse(it)).ordinal
            },
        )
    }
}
