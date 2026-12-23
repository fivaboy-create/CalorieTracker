package com.example.calorietracker.data.repository

import com.example.calorietracker.data.local.db.dao.RecipeDao
import com.example.calorietracker.data.local.db.entity.RecipeEntity
import com.example.calorietracker.domain.model.Recipe
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RecipeRepository(private val dao: RecipeDao) {
    private val json = Json { ignoreUnknownKeys = true }
    val all =
        dao.observe()
            .map { rows ->
                rows.map { row ->
                    Recipe(row.id, row.name, row.yieldGrams, json.decodeFromString(row.ingredients))
                }
            }
            .flowOn(Dispatchers.IO)

    suspend fun save(recipe: Recipe) =
        withContext(Dispatchers.IO) {
            require(recipe.valid)
            val row =
                RecipeEntity(
                    recipe.id,
                    recipe.name.trim(),
                    recipe.yieldGrams,
                    json.encodeToString(recipe.ingredients),
                )
            if (row.id == 0L) dao.insert(row) else check(dao.update(row) == 1)
        }

    suspend fun delete(id: Long) = dao.delete(id)
}
