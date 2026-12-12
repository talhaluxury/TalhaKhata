package com.talhaluxury.talhakhata.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.talhaluxury.talhakhata.domain.model.CategoryType

@Entity(tableName = "categories", indices = [Index(value = ["type", "name"], unique = true)])
data class CategoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val type: CategoryType,
    val isDefault: Boolean,
    val isArchived: Boolean,
)
