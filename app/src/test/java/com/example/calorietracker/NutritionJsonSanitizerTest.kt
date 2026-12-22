package com.example.calorietracker

import com.example.calorietracker.domain.model.*
import com.example.calorietracker.domain.parser.NutritionJsonSanitizer.parse
import org.junit.Assert.*
import org.junit.Test

class NutritionJsonSanitizerTest {
    @Test
    fun markdownAndDefaults() {
        val d =
            parse(
                """说明 ```json {"extra":1,"scene_type":"other","items":[{"name":"饭","kcal":123,"oil_level":"?"}]} ``` 完"""
            )
        assertEquals("饭", d.summary)
        assertEquals(123, d.raw)
        assertEquals(SceneType.COOKED_DISH, d.scene)
        assertEquals(OilLevel.NORMAL, d.items.single().oil)
        assertEquals(.5, d.items.single().confidence, 0.0)
    }

    @Test
    fun clampAndReconcile() {
        val d =
            parse(
                """{"total_kcal_estimate":25,"total_kcal_range":[99,1],"items":[
            {"name":"a","kcal":9999,"estimated_grams":0,"confidence":2,"protein_g":800,"carbs_g":-1,"fat_g":"NaN"}]}"""
            )
        assertTrue(d.clamped)
        assertEquals(Nutrients(1.0, 5000.0, 500.0, 0.0, 0.0), d.items.single().base)
        assertEquals(5000, d.raw)
        assertTrue(d.low <= d.raw && d.raw <= d.high)
    }

    @Test
    fun invertedRange() {
        val d =
            parse(
                """{"items":[{"kcal":310}],"total_kcal_estimate":310,"total_kcal_range":[490,140]}"""
            )
        assertTrue(d.clamped)
        assertEquals(310, d.low)
        assertEquals(310, d.high)
    }

    @Test
    fun rawIngredient() {
        val d =
            parse(
                """{"scene_type":"raw_ingredient","items":[{"estimated_grams":"3100","name":"南瓜","kcal":600,"confidence":0.45}]}"""
            )
        assertEquals(SceneType.RAW_INGREDIENT, d.scene)
        assertEquals(3000.0, d.items.single().base.grams, 0.0)
        assertTrue(d.clamped)
        assertEquals(600, d.raw)
    }

    @Test
    fun packaged() {
        val d =
            parse(
                """{"scene_type":"packaged_food","nutrition_label_detected":true,"total_kcal_estimate":100,
            "total_kcal_range":[80,110],"items":[{"name":"奶","kcal":99,"estimated_grams":250}]}"""
            )
        assertEquals(SceneType.PACKAGED_FOOD, d.scene)
        assertTrue(d.label)
        assertEquals(80, d.low)
        assertEquals(110, d.high)
    }

    @Test
    fun nonFood() {
        assertTrue(parse("""{"dish_summary":"未检测到食物","items":[]}""").items.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalid() {
        parse("not json")
    }

    @Test(expected = IllegalArgumentException::class)
    fun missing() {
        parse("{}")
    }
}
