package com.autoledgermy.app.parser

import com.autoledgermy.app.data.Categories
import com.autoledgermy.app.data.MerchantRule
import com.autoledgermy.app.data.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BankNotificationParserTest {

    @Test
    fun parsesTngCoffeePayment() {
        val res = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Payment Successful",
            text = "You have successfully paid RM 12.90 to ZUS COFFEE BUKIT BINTANG. Tap to view details.",
            userRules = emptyList()
        )
        assertTrue(res is ParseResult.Success)
        val tx = (res as ParseResult.Success).tx
        assertEquals(1290L, tx.amountCents)
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(Categories.DRINKS.id, tx.categoryId)
        assertEquals("ZUS COFFEE BUKIT BINTANG", tx.merchant)
    }

    @Test
    fun parsesMaybankDuitNowFood() {
        val res = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "DuitNow QR",
            text = "Successful payment of RM 16.50 to RESTORAN NASI LEMAK ANTARABANGSA via DuitNow.",
            userRules = emptyList()
        )
        assertTrue(res is ParseResult.Success)
        val tx = (res as ParseResult.Success).tx
        assertEquals(1650L, tx.amountCents)
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(Categories.FOOD.id, tx.categoryId)
    }

    @Test
    fun marksMaybankTopUpToTngAsTransferToPreventDoubleCounting() {
        val res = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Transfer Successful",
            text = "Successful payment of RM 100.00 to TNG DIGITAL SDN BHD via DuitNow.",
            userRules = emptyList()
        )
        assertTrue(res is ParseResult.Success)
        val tx = (res as ParseResult.Success).tx
        assertEquals(TransactionType.TRANSFER, tx.type)
        assertEquals(Categories.TRANSFER.id, tx.categoryId)
    }

    @Test
    fun ignoresOtpAndPromoAlerts() {
        val otp = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Secure2u",
            text = "Tap to approve payment of RM 250.00 at SHOPEE.",
            userRules = emptyList()
        )
        assertTrue(otp is ParseResult.Ignored)

        val promo = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Flash Sale",
            text = "Win up to RM 888 cashback voucher today!",
            userRules = emptyList()
        )
        assertTrue(promo is ParseResult.Ignored)
    }

    @Test
    fun userLearnedRuleOverridesBuiltInCategory() {
        val customRules = listOf(MerchantRule(1, "kedai pak ali", Categories.GROCERIES.id))
        val res = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Payment Successful",
            text = "You have successfully paid RM 23.40 to KEDAI PAK ALI.",
            userRules = customRules
        )
        assertTrue(res is ParseResult.Success)
        val tx = (res as ParseResult.Success).tx
        assertEquals(Categories.GROCERIES.id, tx.categoryId)
    }

    @Test
    fun parsesRealTngIncomingAndTransferFormats() {
        val incoming = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Ka-ching! Incoming Money.",
            text = "RM 11.50 received from JANE TAN for Fund Transfer.",
            userRules = emptyList()
        )
        assertTrue(incoming is ParseResult.Success)
        val inTx = (incoming as ParseResult.Success).tx
        assertEquals(1150L, inTx.amountCents)
        assertEquals(TransactionType.TRANSFER, inTx.type)
        assertEquals("JANE TAN", inTx.merchant)
        assertEquals("Fund Transfer", inTx.note)

        val outgoing = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Transfer Successful.",
            text = "RM 5.50 has been successfully transferred to JOHN DOE.",
            userRules = emptyList()
        )
        assertTrue(outgoing is ParseResult.Success)
        val outTx = (outgoing as ParseResult.Success).tx
        assertEquals(550L, outTx.amountCents)
        assertEquals(TransactionType.EXPENSE, outTx.type)
        assertEquals("JOHN DOE", outTx.merchant)

        val goplus = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Cash In Successful",
            text = "You have successfully cashed in RM11.50 into your GO+ account.",
            userRules = emptyList()
        )
        assertTrue(goplus is ParseResult.Success)
        val goTx = (goplus as ParseResult.Success).tx
        assertEquals(TransactionType.TRANSFER, goTx.type)
        assertEquals("GO+", goTx.note)

        val tinyIncoming = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Ka-ching! Incoming Money.",
            text = "RM 0.01 received from ALEX LIM for Fund Transfer.",
            userRules = emptyList()
        )
        assertTrue(tinyIncoming is ParseResult.Success)
        val tinyTx = (tinyIncoming as ParseResult.Success).tx
        assertEquals(1L, tinyTx.amountCents)
        assertEquals(TransactionType.TRANSFER, tinyTx.type)
        assertEquals("ALEX LIM", tinyTx.merchant)

        val cashback = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Cashback Received",
            text = "RM 2.50 cashback credited to your eWallet.",
            userRules = emptyList()
        )
        assertTrue(cashback is ParseResult.Success)
        assertEquals(TransactionType.INCOME, (cashback as ParseResult.Success).tx.type)
    }
}
