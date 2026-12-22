package com.example.calorietracker.data.local.db.dao

import androidx.room.*
import com.example.calorietracker.data.local.db.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id=1") fun observe(): Flow<UserProfileEntity?>

    @Upsert suspend fun save(value: UserProfileEntity)
}
