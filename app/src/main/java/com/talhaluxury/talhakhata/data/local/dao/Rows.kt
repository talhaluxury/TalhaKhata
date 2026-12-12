package com.talhaluxury.talhakhata.data.local.dao

import androidx.room.Embedded
import com.talhaluxury.talhakhata.data.local.entity.CashMovementEntity
import com.talhaluxury.talhakhata.data.local.entity.TransactionCore
import com.talhaluxury.talhakhata.domain.model.PaymentAccount

data class TradeRow(
    val id: String,
    @Embedded val core: TransactionCore,
    val partyName: String,
    val billNumber: String,
    val imagePath: String,
    val categoryName: String,
    val paidPaisa: Long,
)

data class CashRow(
    @Embedded val movement: CashMovementEntity,
    val categoryName: String,
)

data class AccountBalanceRow(
    val account: PaymentAccount,
    val balancePaisa: Long,
)
