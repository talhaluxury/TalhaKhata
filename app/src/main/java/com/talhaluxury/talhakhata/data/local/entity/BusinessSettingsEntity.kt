package com.talhaluxury.talhakhata.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A single row table (id is always SINGLE_ID). */
@Entity(tableName = "business_settings")
data class BusinessSettingsEntity(
    @PrimaryKey val id: Int = SINGLE_ID,
    val businessName: String = "",
    val ownerName: String = "",
    val phone: String = "",
    val address: String = "",
    val currencyCode: String = "PKR",
) {
    companion object {
        const val SINGLE_ID = 1
    }
}
