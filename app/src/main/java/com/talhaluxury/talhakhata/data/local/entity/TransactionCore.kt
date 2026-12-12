package com.talhaluxury.talhakhata.data.local.entity

import java.time.LocalDate
import java.time.LocalTime

/** Columns shared by every money table (embedded, so each table stays independent). */
data class TransactionCore(
    val amountPaisa: Long,
    val date: LocalDate,
    val time: LocalTime,
    val description: String,
    val categoryId: String,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long,
)
