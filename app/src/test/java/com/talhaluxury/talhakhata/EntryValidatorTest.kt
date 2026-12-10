package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.validation.EntryValidator
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EntryValidatorTest {
    private val details = EntryDetails(1_000, LocalDate.of(2026, 1, 1), LocalTime.NOON, "Rice", "c1")
    private val draft = TradeDraft(details, partyName = "Ali", paidNowPaisa = 0, account = PaymentAccount.CASH)

    @Test fun acceptsCreditBill() {
        assertNull(EntryValidator.validate(TradeType.MARKET_BILL, draft))
    }

    @Test fun rejectsBadEntries() {
        assertNotNull(EntryValidator.validate(details.copy(amountPaisa = 0)))
        assertNotNull(EntryValidator.validate(details.copy(description = "  ")))
        assertNotNull(EntryValidator.validate(details.copy(categoryId = "")))
        assertNotNull(EntryValidator.validate(TradeType.MARKET_BILL, draft.copy(partyName = "")))
        assertNotNull(EntryValidator.validate(TradeType.SALE, draft.copy(paidNowPaisa = 1_001)))
    }

    @Test fun paymentCannotExceedOutstanding() {
        assertNull(EntryValidator.validatePayment(500, 500))
        assertNotNull(EntryValidator.validatePayment(501, 500))
        assertNotNull(EntryValidator.validatePayment(0, 500))
    }
}
