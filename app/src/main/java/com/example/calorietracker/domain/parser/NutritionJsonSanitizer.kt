package com.example.calorietracker.domain.parser

import com.example.calorietracker.domain.model.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.json.*

object NutritionJsonSanitizer {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private fun JsonObject.field(key: String) =
        (get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    fun parse(text: String): MealDraft {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        require(start >= 0 && end > start)
        val root =
            json.parseToJsonElement(text.substring(start, end + 1)) as? JsonObject ?: error("缺少对象")
        var clamped = false
        fun JsonObject.number(
            key: String,
            max: Double,
            min: Double = 0.0,
            default: Double = min,
        ): Double {
            val value = field(key) ?: return default
            val n = value.toDoubleOrNull()
            if (n == null || !n.isFinite()) {
                clamped = true
                return default
            }
            if (n !in min..max) clamped = true
            return n.coerceIn(min, max)
        }
        val array = requireNotNull(root["items"] as? JsonArray)
        require(array.size <= 100)
        val foods =
            array.map {
                val item = requireNotNull(it as? JsonObject)
                require(item.field("name") != null || item.field("kcal") != null)
                Food(
                    item.field("name") ?: "未命名餐品",
                    Nutrients(
                        item.number("estimated_grams", 3000.0, 1.0, 100.0),
                        item.number("kcal", 5000.0),
                        item.number("protein_g", 500.0),
                        item.number("carbs_g", 500.0),
                        item.number("fat_g", 500.0),
                    ),
                    method = item.field("cooking_method") ?: "未知",
                    oil =
                        OilLevel.entries.find { oil ->
                            oil.name == item.field("oil_level")?.uppercase()
                        } ?: OilLevel.NORMAL,
                    confidence = item.number("confidence", 1.0, default = .5),
                )
            }
        val sum = foods.sumOf { it.base.kcal }
        val estimate = root.number("total_kcal_estimate", 500000.0)
        val replace = estimate == 0.0 || abs(sum - estimate) > sum * .25
        val raw = if (replace) sum else estimate
        if (estimate > 0 && replace) clamped = true
        val range = root["total_kcal_range"] as? JsonArray
        fun bound(index: Int, factor: Double): Int {
            val v = (range?.getOrNull(index) as? JsonPrimitive)?.doubleOrNull
            if (
                v != null && (v !in 0.0..500000.0 || index == 0 && v > raw || index == 1 && v < raw)
            )
                clamped = true
            return (if (!replace && v != null && v in 0.0..500000.0) v else raw * factor)
                .roundToInt()
        }
        val low = minOf(raw.roundToInt(), bound(0, .85))
        val high = maxOf(raw.roundToInt(), bound(1, 1.15))
        return MealDraft(
            scene =
                when (root.field("scene_type")) {
                    "packaged_food" -> SceneType.PACKAGED_FOOD
                    "raw_ingredient" -> SceneType.RAW_INGREDIENT
                    else -> SceneType.COOKED_DISH
                },
            summary =
                root.field("dish_summary")
                    ?: foods.joinToString("、") { it.name }.ifBlank { "未命名餐品" },
            items = foods,
            label = root.field("nutrition_label_detected").toBoolean(),
            reference = root.field("reference_object_used"),
            note = root.field("assumption_note"),
            hintConflict =
                when (val reason = root.field("hint_conflict")) {
                    null,
                    "false",
                    "null",
                    "无" -> null
                    "true" -> "请核对食物种类和用量。"
                    else -> reason.take(240)
                },
            clamped = clamped,
            raw = raw.roundToInt(),
            low = low,
            high = high,
        )
    }
}
