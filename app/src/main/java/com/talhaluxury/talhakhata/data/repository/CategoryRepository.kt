package com.talhaluxury.talhakhata.data.repository

import androidx.room.withTransaction
import com.talhaluxury.talhakhata.data.local.TalhaKhataDatabase
import com.talhaluxury.talhakhata.data.local.entity.CategoryEntity
import com.talhaluxury.talhakhata.domain.model.CategoryType
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class CategoryRepository(private val db: TalhaKhataDatabase) {
    private val dao = db.categoryDao()

    fun observeActive(): Flow<List<CategoryEntity>> = dao.observeActive()

    /** Adding the name of an archived category brings the old one back. */
    suspend fun add(type: CategoryType, name: String) {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Enter a category name" }
        db.withTransaction {
            val existing = dao.findByName(type, clean)
            when {
                existing == null ->
                    dao.insert(CategoryEntity(UUID.randomUUID().toString(), clean, type, false, false))
                existing.isArchived -> dao.setArchived(existing.id, false)
                else -> throw IllegalArgumentException("This category already exists")
            }
        }
    }

    /** Categories are archived, not deleted, so that old records keep their category. */
    suspend fun archive(id: String) = dao.setArchived(id, true)
}
