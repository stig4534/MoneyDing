package com.moneyding.app.parser

import com.moneyding.app.data.Categories
import com.moneyding.app.data.Transaction
import com.moneyding.app.data.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TransferPairingHelperTest {

    private val t0 = 1_700_000_000_000L

    @Test
    fun pairsOutgoingBankExpenseWithIncomingEwalletWithin15Minutes() {
        val maybank = Transaction(
            id = 1L,
            timestamp = t0,
            amountCents = 5000L,
            type = TransactionType.EXPENSE,
            merchant = "OTHER BANK",
            categoryId = Categories.OTHER.id,
            sourceApp = "Maybank",
            rawText = "Transfer | You transferred RM 50.00 to JOHN"
        )
        val match = TransferPairingHelper.findMatch(
            newTimestamp = t0 + 10 * 60_000L,
            newAmountCents = 5000L,
            newType = TransactionType.INCOME,
            newSourceApp = "TNG",
            newRawText = "Money Received | RM 50.00 received from JOHN",
            newNote = "",
            candidates = listOf(maybank)
        )
        assertNotNull(match)
        assertEquals(1L, match!!.id)
    }

    @Test
    fun pairsWhenIncomingArrivesBeforeOutgoing() {
        val tngIncomingTransfer = Transaction(
            id = 2L,
            timestamp = t0,
            amountCents = 1150L,
            type = TransactionType.TRANSFER,
            merchant = "JANE TAN",
            categoryId = Categories.TRANSFER.id,
            sourceApp = "TNG",
            note = "Fund Transfer",
            rawText = "Ka-ching! Incoming Money. | RM 11.50 received from JANE TAN for Fund Transfer."
        )
        val match = TransferPairingHelper.findMatch(
            newTimestamp = t0 + 2 * 60_000L,
            newAmountCents = 1150L,
            newType = TransactionType.EXPENSE,
            newSourceApp = "Maybank",
            newRawText = "DuitNow | You've transferred RM 11.50 to JANE TAN",
            newNote = "",
            candidates = listOf(tngIncomingTransfer)
        )
        assertNotNull(match)
        assertEquals(2L, match!!.id)
    }

    @Test
    fun pairsOutgoingReloadTransferWithIncomingIncome() {
        val reload = Transaction(
            id = 3L,
            timestamp = t0,
            amountCents = 10000L,
            type = TransactionType.TRANSFER,
            merchant = "TNG DIGITAL",
            categoryId = Categories.TRANSFER.id,
            sourceApp = "Maybank",
            rawText = "Reload RM 100.00 to Touch 'n Go eWallet"
        )
        val match = TransferPairingHelper.findMatch(
            newTimestamp = t0 + 60_000L,
            newAmountCents = 10000L,
            newType = TransactionType.INCOME,
            newSourceApp = "TNG",
            newRawText = "Reload Received | RM 100.00 received",
            newNote = "",
            candidates = listOf(reload)
        )
        assertNotNull(match)
        assertEquals(3L, match!!.id)
    }

    @Test
    fun doesNotPairOutsideWindowSameAppSameDirectionOrManual() {
        val maybankExpense = Transaction(
            id = 10L,
            timestamp = t0,
            amountCents = 5000L,
            type = TransactionType.EXPENSE,
            merchant = "SHOP A",
            categoryId = Categories.OTHER.id,
            sourceApp = "Maybank",
            rawText = "Paid RM 50.00 to SHOP A"
        )

        // Outside 15 min window (16 min)
        assertNull(
            TransferPairingHelper.findMatch(
                newTimestamp = t0 + 16 * 60_000L,
                newAmountCents = 5000L,
                newType = TransactionType.INCOME,
                newSourceApp = "TNG",
                newRawText = "RM 50.00 received",
                newNote = "",
                candidates = listOf(maybankExpense)
            )
        )

        // Same sourceApp
        assertNull(
            TransferPairingHelper.findMatch(
                newTimestamp = t0 + 60_000L,
                newAmountCents = 5000L,
                newType = TransactionType.INCOME,
                newSourceApp = "Maybank",
                newRawText = "RM 50.00 received",
                newNote = "",
                candidates = listOf(maybankExpense)
            )
        )

        // Same direction (EXPENSE + EXPENSE)
        assertNull(
            TransferPairingHelper.findMatch(
                newTimestamp = t0 + 60_000L,
                newAmountCents = 5000L,
                newType = TransactionType.EXPENSE,
                newSourceApp = "TNG",
                newRawText = "Paid RM 50.00 to SHOP B",
                newNote = "",
                candidates = listOf(maybankExpense)
            )
        )

        // Manual entry
        assertNull(
            TransferPairingHelper.findMatch(
                newTimestamp = t0 + 60_000L,
                newAmountCents = 5000L,
                newType = TransactionType.INCOME,
                newSourceApp = "Manual",
                newRawText = "",
                newNote = "",
                candidates = listOf(maybankExpense)
            )
        )

        // Different amount
        assertNull(
            TransferPairingHelper.findMatch(
                newTimestamp = t0 + 60_000L,
                newAmountCents = 5100L,
                newType = TransactionType.INCOME,
                newSourceApp = "TNG",
                newRawText = "RM 51.00 received",
                newNote = "",
                candidates = listOf(maybankExpense)
            )
        )
    }
}
