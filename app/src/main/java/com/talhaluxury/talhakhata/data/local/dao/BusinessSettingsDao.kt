package com.talhaluxury.talhakhata.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.talhaluxury.talhakhata.data.local.entity.BusinessSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessSettingsDao {
    @Upsert
    suspend fun save(settings: BusinessSettingsEntity)

    @Query("SELECT * FROM business_settings WHERE id = 1")
    fun observe(): Flow<BusinessSettingsEntity?>
}
