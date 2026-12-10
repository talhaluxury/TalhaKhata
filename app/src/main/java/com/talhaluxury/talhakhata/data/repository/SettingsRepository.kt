package com.talhaluxury.talhakhata.data.repository

import com.talhaluxury.talhakhata.data.local.dao.BusinessSettingsDao
import com.talhaluxury.talhakhata.data.local.entity.BusinessSettingsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(private val dao: BusinessSettingsDao) {
    fun observe(): Flow<BusinessSettingsEntity> = dao.observe().map { it ?: BusinessSettingsEntity() }

    suspend fun save(settings: BusinessSettingsEntity) =
        dao.save(settings.copy(id = BusinessSettingsEntity.SINGLE_ID, currencyCode = "PKR"))
}
