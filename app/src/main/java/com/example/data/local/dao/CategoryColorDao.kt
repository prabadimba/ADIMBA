package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.CategoryColorEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryColorDao {
    @Query("SELECT * FROM category_colors ORDER BY categoryName ASC")
    fun observeCategoryColors(): Flow<List<CategoryColorEntity>>

    @Query("SELECT * FROM category_colors WHERE LOWER(categoryName) = LOWER(:categoryName) LIMIT 1")
    suspend fun getCategoryColor(categoryName: String): CategoryColorEntity?

    @Query("SELECT * FROM category_colors ORDER BY categoryName ASC")
    suspend fun getAllCategoryColors(): List<CategoryColorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategoryColor(entity: CategoryColorEntity)

    @Query("DELETE FROM category_colors WHERE LOWER(categoryName) = LOWER(:categoryName)")
    suspend fun deleteCategoryByName(categoryName: String)
}
