package com.talhaluxury.talhakhata.data.repository

import com.talhaluxury.talhakhata.data.local.dao.TradeRow
import com.talhaluxury.talhakhata.data.local.entity.TransactionCore
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.TradeEntry

internal fun EntryDetails.toCore(now: Long = System.currentTimeMillis()) = TransactionCore(
    amountPaisa = amountPaisa,
    date = date,
    time = time.withSecond(0).withNano(0),
    description = description.trim(),
    categoryId = categoryId,
    notes = notes.trim(),
    createdAt = now,
    updatedAt = now,
)

internal fun TransactionCore.toDetails() =
    EntryDetails(amountPaisa, date, time, description, categoryId, notes)

internal fun TradeRow.toEntry() = TradeEntry(
    id = id,
    details = core.toDetails(),
    categoryName = categoryName,
    partyName = partyName,
    billNumber = billNumber,
    paidPaisa = paidPaisa,
    imagePath = imagePath,
)
