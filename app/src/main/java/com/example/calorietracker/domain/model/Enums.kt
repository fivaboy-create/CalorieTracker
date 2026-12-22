package com.example.calorietracker.domain.model

import java.time.LocalTime

enum class Gender(val label: String) {
    MALE("男"),
    FEMALE("女"),
}

enum class ActivityLevel(val label: String, val example: String, val factor: Double) {
    SEDENTARY("久坐", "日常办公，几乎不运动", 1.2),
    LIGHT("轻度活动", "每周运动 1–3 次", 1.375),
    MODERATE("中度活动", "每周运动 3–5 次", 1.55),
    VERY_ACTIVE("高度活动", "每周高强度运动 6–7 次", 1.725),
    EXTRA_ACTIVE("极高活动", "重体力劳动或每天高强度训练", 1.9),
}

enum class GoalType(val label: String, val delta: Int, val protein: Double, val fat: Double) {
    CUT("减脂", -400, .30, .30),
    MAINTAIN("维持", 0, .25, .30),
    BULK("增肌", 250, .25, .25),
}

enum class MealType(val label: String) {
    BREAKFAST("早餐"),
    LUNCH("午餐"),
    DINNER("晚餐"),
    SNACK("加餐");

    companion object {
        fun at(time: LocalTime = LocalTime.now()) =
            when (time.toSecondOfDay() / 60) {
                in 300..<630 -> BREAKFAST
                in 630..<870 -> LUNCH
                in 1020..<1260 -> DINNER
                else -> SNACK
            }
    }
}

enum class SceneType(val label: String) {
    PACKAGED_FOOD("包装食品"),
    RAW_INGREDIENT("原材料"),
    COOKED_DISH("成品菜肴"),
    MANUAL("手动记录"),
}

enum class PortionSize(val label: String, val scale: Double) {
    SMALL("小", .75),
    MEDIUM("中", 1.0),
    LARGE("大", 1.35),
}

enum class OilLevel(val label: String) {
    LIGHT("清淡"),
    NORMAL("正常"),
    HEAVY("偏油"),
}
