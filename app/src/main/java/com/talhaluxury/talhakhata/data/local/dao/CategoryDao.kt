package com.talhaluxury.talhakhata.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.talhaluxury.talhakhata.data.local.entity.CategoryEntity
import com.talhaluxury.talhakhata.domain.model.CategoryType
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert
    suspend fun insert(category: CategoryEntity)

    @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY type, name")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun findById(id: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE type = :type AND name = :name")
    suspend fun findByName(type: CategoryType, name: String): CategoryEntity?

    @Query("UPDATE categories SET isArchived = :archived WHERE id = :id AND isDefault = 0")
    suspend fun setArchived(id: String, archived: Boolean)
}
