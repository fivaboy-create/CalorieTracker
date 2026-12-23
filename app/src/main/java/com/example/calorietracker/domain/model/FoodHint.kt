package com.example.calorietracker.domain.model

object FoodHint {
    const val LIMIT = 400
    val tags = listOf("无糖", "少油", "自制", "半份")
    private val weight =
        Regex("""(?<![0-9.\-])(\d+(?:\.\d+)?)\s*(kg|千克|公斤|克|g)(?![a-z])""", RegexOption.IGNORE_CASE)
    private val uncertain = Regex("""半份|一半|每\s*\d|\d\s*[-~～至到]\s*\d""")

    fun grams(text: String): Double? {
        if (uncertain.containsMatchIn(text)) return null
        val match = weight.findAll(text).singleOrNull() ?: return null
        val n = match.groupValues[1].toDoubleOrNull() ?: return null
        val scale = if (match.groupValues[2].lowercase() in listOf("克", "g")) 1 else 1000
        return (n * scale).takeIf { it in 1.0..3000.0 }
    }

    fun checkResult(result: MealDraft, hint: String): String? {
        if (hint.isBlank()) return null
        result.hintConflict?.let {
            return it
        }
        val food = result.items.singleOrNull() ?: return null
        val amount = grams(hint) ?: return null
        val before = hint.substringBefore(weight.find(hint)?.value ?: return null).trimEnd()
        if (!Regex("""(吃了?|喝了?|实吃|食用|摄入)(约|大约)?$""").containsMatchIn(before)) return null
        if (kotlin.math.abs(food.base.grams - amount) <= maxOf(2.0, amount * .05)) return null
        return "说明中的实吃量与识别重量不一致，请核对克重。"
    }

    fun selected(text: String, tag: String) =
        text.split('，', ',', '、', '\n', '。').any { it.trim() == tag }

    fun toggle(text: String, tag: String): String {
        if (!selected(text, tag))
            return listOf(text.trimEnd(), tag)
                .filter { it.isNotBlank() }
                .joinToString("，")
                .takeIf { it.length <= LIMIT } ?: text
        return text
            .replace(Regex("""(^|[，,、。\n])\s*$tag\s*(?=[，,、。\n]|$)"""), "")
            .trimStart('，', ',', '、', '。', '\n')
    }
}
