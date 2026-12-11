package com.talhaluxury.talhakhata.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "market_bills",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("date"), Index("categoryId")],
)
data class MarketBillEntity(
    @PrimaryKey val id: String,
    @Embedded val core: TransactionCore,
    val partyName: String,
    val billNumber: String,
    /** File name of the bill photo in app storage; empty when there is none. */
    @ColumnInfo(defaultValue = "''") val imagePath: String = "",
    /** SHA-256 of the scanned photo; empty for bills typed in by hand. Stops one photo being saved twice. */
    @ColumnInfo(defaultValue = "''") val scanFingerprint: String = "",
)
