package com.example.calorietracker.data.local.db.dao

import androidx.room.*
import com.example.calorietracker.data.local.db.entity.RecipeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes ORDER BY id DESC") fun observe(): Flow<List<RecipeEntity>>

    @Insert suspend fun insert(row: RecipeEntity)

    @Update suspend fun update(row: RecipeEntity): Int

    @Query("DELETE FROM recipes WHERE id = :id") suspend fun delete(id: Long)
}
