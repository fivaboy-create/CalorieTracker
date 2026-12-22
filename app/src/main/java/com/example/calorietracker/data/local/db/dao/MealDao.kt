package com.example.calorietracker.data.local.db.dao

import androidx.room.*
import com.example.calorietracker.data.local.db.entity.*
import com.example.calorietracker.data.local.db.relation.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MealDao {
    @Transaction
    @Query("SELECT * FROM meal_entries WHERE dateKey=:dateKey ORDER BY recordedAtEpochMs")
    fun observeMealsByDate(dateKey: String): Flow<List<MealWithItems>>

    @Query(
        """SELECT dateKey, SUM(totalKcal) AS totalKcal, SUM(totalProteinG) AS totalProteinG,
        SUM(totalCarbsG) AS totalCarbsG, SUM(totalFatG) AS totalFatG
        FROM meal_entries WHERE dateKey BETWEEN :startDateKey AND :endDateKey GROUP BY dateKey"""
    )
    fun observeDailyAggregates(
        startDateKey: String,
        endDateKey: String,
    ): Flow<List<DailyAggregateRow>>

    @Transaction
    @Query("SELECT * FROM meal_entries WHERE id=:id")
    suspend fun getMealWithItemsById(id: Long): MealWithItems?

    @Transaction
    @Query("SELECT * FROM meal_entries ORDER BY dateKey, recordedAtEpochMs")
    suspend fun getAllMealsForExport(): List<MealWithItems>

    @Query("SELECT imageLocalPath FROM meal_entries WHERE imageLocalPath IS NOT NULL")
    suspend fun images(): List<String>

    @Query("DELETE FROM meal_entries WHERE id=:id") suspend fun deleteMealById(id: Long)

    @Query("DELETE FROM meal_entries") suspend fun deleteAllMeals()

    @Query("DELETE FROM meal_items WHERE mealEntryId=:id") suspend fun removeItems(id: Long)

    @Insert suspend fun insertEntry(entry: MealEntryEntity): Long

    @Update suspend fun updateEntry(entry: MealEntryEntity): Int

    @Insert suspend fun addItems(items: List<MealItemEntity>)

    @Transaction
    suspend fun insertMealWithItems(entry: MealEntryEntity, items: List<MealItemEntity>): Long {
        val id = insertEntry(entry)
        addItems(items.map { it.copy(mealEntryId = id) })
        return id
    }

    @Transaction
    suspend fun replaceMealWithItems(entry: MealEntryEntity, items: List<MealItemEntity>) {
        check(updateEntry(entry) == 1)
        removeItems(entry.id)
        addItems(items.map { it.copy(mealEntryId = entry.id) })
    }
}
