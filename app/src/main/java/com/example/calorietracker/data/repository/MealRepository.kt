package com.example.calorietracker.data.repository

import android.content.Context
import android.net.Uri
import com.example.calorietracker.data.local.db.dao.MealDao
import com.example.calorietracker.data.local.db.entity.*
import com.example.calorietracker.data.local.db.relation.MealWithItems
import com.example.calorietracker.domain.calculator.MealAdjustmentCalculator
import com.example.calorietracker.domain.model.*
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MealRepository(private val dao: MealDao, private val context: Context) {
    private val exportJson = Json { encodeDefaults = true }

    fun day(date: LocalDate) =
        dao.observeMealsByDate(date.toString())
            .map { rows -> rows.map { row -> row.toMeal() } }
            .flowOn(Dispatchers.Default)

    fun week(end: LocalDate) =
        dao.observeDailyAggregates(end.minusDays(6).toString(), end.toString()).map { rows ->
            (6L downTo 0L).associate { offset ->
                val day = end.minusDays(offset)
                day to (rows.find { it.dateKey == day.toString() }?.totalKcal ?: 0)
            }
        }

    private fun MealWithItems.toMeal(): Meal =
        with(entry) {
            val foods =
                items
                    .sortedBy { it.id }
                    .map {
                        Food(
                            it.name,
                            Nutrients(
                                it.baseGrams,
                                it.baseKcal,
                                it.baseProteinG,
                                it.baseCarbsG,
                                it.baseFatG,
                            ),
                            it.manualGramsOverride,
                            it.cookingMethod,
                            OilLevel.valueOf(it.oilLevel),
                            it.confidence,
                        )
                    }
            val draft =
                MealDraft(
                    id,
                    LocalDate.parse(dateKey),
                    MealType.valueOf(mealType),
                    SceneType.valueOf(sceneType),
                    dishSummary,
                    foods,
                    imageLocalPath,
                    nutritionLabelDetected,
                    referenceObjectUsed,
                    assumptionNote,
                    wasClamped,
                    rawTotalKcal,
                    rawRangeMinKcal,
                    rawRangeMaxKcal,
                    PortionSize.valueOf(portionSize),
                    OilLevel.valueOf(oilLevel),
                    eatenRatio,
                    recordedAtEpochMs,
                    userHint.orEmpty(),
                    hintConflict,
                )
            Meal(draft, MealAdjustmentCalculator.adjust(draft))
        }

    suspend fun save(d: MealDraft) =
        withContext(Dispatchers.IO) {
            require(d.items.isNotEmpty())
            val a = MealAdjustmentCalculator.adjust(d)
            val t = a.total
            val entry =
                MealEntryEntity(
                    d.id,
                    d.date.toString(),
                    d.type.name,
                    d.scene.name,
                    d.label,
                    d.summary.ifBlank { d.items.joinToString("、") { it.name } },
                    d.image,
                    d.reference,
                    d.note,
                    d.portion.name,
                    d.oil.name,
                    d.eaten,
                    t.kcal.roundToInt(),
                    a.low,
                    a.high,
                    t.protein,
                    t.carbs,
                    t.fat,
                    d.raw,
                    d.low,
                    d.high,
                    d.recorded,
                    d.clamped,
                    System.currentTimeMillis(),
                    d.userHint.trim().ifBlank { null },
                    d.hintConflict,
                )
            val items =
                d.items.mapIndexed { i, f ->
                    val v = a.values[i]
                    with(f.base) {
                        MealItemEntity(
                            0,
                            d.id,
                            f.name,
                            f.method,
                            f.oil.name,
                            f.confidence,
                            grams,
                            kcal,
                            protein,
                            carbs,
                            fat,
                            f.manual,
                            v.grams,
                            v.kcal,
                            v.protein,
                            v.carbs,
                            v.fat,
                        )
                    }
                }
            if (d.id == 0L) dao.insertMealWithItems(entry, items)
            else dao.replaceMealWithItems(entry, items)
            Unit
        }

    suspend fun delete(id: Long) =
        withContext(Dispatchers.IO) {
            val path = dao.getMealWithItemsById(id)?.entry?.imageLocalPath
            dao.deleteMealById(id)
            path?.let { remove(File(it)) }
        }

    private fun remove(file: File) {
        check(!file.exists() || file.delete()) { "图片删除失败" }
    }

    suspend fun cleanup() =
        withContext(Dispatchers.IO) {
            val keep = dao.images().toSet()
            File(context.filesDir, "meals")
                .listFiles()
                ?.filter { it.isFile && it.path !in keep }
                ?.forEach(::remove)
        }

    suspend fun clear() =
        withContext(Dispatchers.IO) {
            dao.deleteAllMeals()
            cleanup()
        }

    private fun csvText(value: String) =
        value.replace("\"", "\"\"").trimStart().let {
            if (it.firstOrNull() in listOf('=', '+', '-', '@')) "'$it" else it
        }

    suspend fun export(uri: Uri, csv: Boolean) =
        withContext(Dispatchers.IO) {
            val rows = dao.getAllMealsForExport()
            checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                .bufferedWriter()
                .use { out ->
                    if (!csv) {
                        out.write(
                            exportJson.encodeToString(
                                rows.map { it.copy(entry = it.entry.copy(imageLocalPath = null)) }
                            )
                        )
                    } else {
                        out.write("\uFEFF日期,餐次,名称,实吃比例,kcal,蛋白质g,碳水g,脂肪g,补充说明\r\n")
                        rows.forEach { row ->
                            with(row.entry) {
                                val name = csvText(dishSummary)
                                out.write(
                                    "$dateKey,${MealType.valueOf(mealType).label},\"$name\",$eatenRatio,$totalKcal,$totalProteinG,$totalCarbsG,$totalFatG,\"${csvText(userHint.orEmpty())}\"\r\n"
                                )
                            }
                        }
                    }
                }
        }
}
