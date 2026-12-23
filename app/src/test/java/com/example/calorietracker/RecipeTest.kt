package com.example.calorietracker

import com.example.calorietracker.domain.calculator.MealAdjustmentCalculator
import com.example.calorietracker.domain.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class RecipeTest {
    private val milk = Food("牛奶", Nutrients(100.0, 60.0, 3.0, 5.0, 3.0).atWeight(1000.0))
    private val starter = Food("菌种", Nutrients(20.0, 12.0, 0.6, 1.0, 0.6))
    private val yogurt =
        Recipe(name = "自制酸奶", yieldGrams = 900.0, ingredients = listOf(milk, starter))

    @Test
    fun portionUsesFinishedWeightAndKeepsSnapshot() {
        assertEquals(68.0, yogurt.per100.kcal, 1e-6)
        val d = MealDraft(portion = PortionSize.LARGE).withFoods(listOf(yogurt.serving(150.0)))
        val edited = yogurt.copy(yieldGrams = 800.0)
        assertNotEquals(edited.per100, d.items.single().base)
        with(MealAdjustmentCalculator.adjust(d).total) {
            assertEquals(150.0, grams, 1e-6)
            assertEquals(102.0, kcal, 1e-6)
            assertEquals(5.1, protein, 1e-6)
            assertEquals(8.5, carbs, 1e-6)
            assertEquals(5.1, fat, 1e-6)
        }
        assertEquals(51.0, MealAdjustmentCalculator.adjust(d.copy(eaten = .5)).total.kcal, 1e-6)
    }

    @Test
    fun saveWholeMealDoesNotDoubleApplyAdjustments() {
        val d =
            MealDraft(
                summary = "牛奶",
                items = listOf(milk.copy(manual = 500.0)),
                eaten = .25,
                oil = OilLevel.HEAVY,
            )
        val r = Recipe.fromMeal(d)
        assertEquals(500.0, r.yieldGrams, 0.0)
        assertNull(r.ingredients.single().manual)
        assertEquals(
            MealAdjustmentCalculator.adjust(d).total.kcal,
            r.per100.atWeight(125.0).kcal,
            1e-6,
        )
        assertEquals(r, Json.decodeFromString<Recipe>(Json.encodeToString(r)))
    }

    @Test
    fun invalidRecipesAndServingsAreRejected() {
        assertFalse(yogurt.copy(name = " ").valid)
        assertFalse(yogurt.copy(ingredients = emptyList()).valid)
        assertFalse(yogurt.copy(yieldGrams = 0.0).valid)
        assertThrows(IllegalArgumentException::class.java) { yogurt.serving(-1.0) }
    }

    @Test
    fun suggestRecipeAndGramsFromDescription() {
        val hint = "这是我做的酸奶，今天吃了150克。"
        assertTrue(yogurt.matches(hint))
        assertFalse(yogurt.matches("清炒时蔬"))
        assertFalse(yogurt.matches(""))
        assertEquals(150.0, FoodHint.grams(hint))
        assertEquals(150.0, FoodHint.grams("自制酸奶 0.15 KG"))
        assertEquals(120.5, FoodHint.grams("120.5g"))
    }

    @Test
    fun ambiguousOrInvalidWeightNeedsConfirmation() {
        listOf("牛奶1000克，酸奶150克", "半份，整份200克", "100到200克", "每100克", "0g", "-12g", "4000克", "一碗")
            .forEach { assertNull(it, FoodHint.grams(it)) }
    }

    @Test
    fun explicitServingMismatchIsFlaggedWithoutModelWarning() {
        val d =
            MealDraft(
                items =
                    listOf(
                        yogurt
                            .serving(190.0)
                            .copy(base = yogurt.per100.atWeight(190.0), manual = null)
                    )
            )
        assertNotNull(FoodHint.checkResult(d, "酸奶吃了150克"))
        assertNull(FoodHint.checkResult(d, "酸奶吃了约192克"))
        assertNull(FoodHint.checkResult(d, "加了150克牛奶"))
        assertNull(FoodHint.checkResult(d.copy(items = listOf(milk, starter)), "吃了150克"))
    }

    @Test
    fun tagsToggleWithoutDamagingFreeText() {
        val original = "无糖酸奶，少油煎蛋"
        assertFalse(FoodHint.selected(original, "无糖"))
        val added = FoodHint.toggle(original, "无糖")
        assertTrue(FoodHint.selected(added, "无糖"))
        assertEquals(original, FoodHint.toggle(added, "无糖"))
        assertEquals("半份", FoodHint.toggle("自制，半份", "自制"))
        assertEquals("", FoodHint.toggle("无糖", "无糖"))
    }
}
