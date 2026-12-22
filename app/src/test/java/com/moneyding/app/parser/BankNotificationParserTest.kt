package com.moneyding.app.parser

import com.moneyding.app.data.Categories
import com.moneyding.app.data.MerchantRule
import com.moneyding.app.data.TransactionType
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

    @Test
    fun ignoresTngWebullWelcomeRewardAndOtherPromotions() {
        val webull = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "RM30 Welcome Reward",
            text = "Go Global\nExplore fractional shares in Meta, Tesla and Microsoft. Open a Webull account and deposit RM200* to get RM30 worth of Apple shares.",
            userRules = emptyList()
        )
        assertTrue(webull is ParseResult.Ignored)

        val payWithPromo = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Pay with TNG eWallet",
            text = "Get RM5 cashback when you pay via DuitNow QR today. T&C apply.",
            userRules = emptyList()
        )
        assertTrue(payWithPromo is ParseResult.Ignored)

        val spendToEarn = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Enjoy RM10 Cashback",
            text = "Spend RM50 and get RM10 cashback credited to your account.",
            userRules = emptyList()
        )
        assertTrue(spendToEarn is ParseResult.Ignored)

        val grabPaySubstring = BankNotificationParser.parse(
            packageName = "com.grabtaxi.passenger",
            sourceName = "Grab",
            title = "GrabPay Deal",
            text = "GrabPay special: RM10 off your next KFC order.",
            userRules = emptyList()
        )
        assertTrue(grabPaySubstring is ParseResult.Ignored)

        val malayPromo = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Tawaran Hebat",
            text = "Dapatkan pulangan tunai sehingga RM20 hari ini!",
            userRules = emptyList()
        )
        assertTrue(malayPromo is ParseResult.Ignored)

        val noTxVerb = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Monthly Highlight",
            text = "Your balance goal is RM500 this month.",
            userRules = emptyList()
        )
        assertTrue(noTxVerb is ParseResult.Ignored)

        val bankMentioningTngNoVerb = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Reminder",
            text = "Link your TNG eWallet and check RM100 limit settings.",
            userRules = emptyList()
        )
        assertTrue(bankMentioningTngNoVerb is ParseResult.Ignored)
    }

    @Test
    fun keepsRealTransactionsWithCommonMerchantWords() {
        val kedaiHadiah = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Payment Successful",
            text = "You have successfully paid RM 18.00 to KEDAI HADIAH SRI PETALING.",
            userRules = emptyList()
        )
        assertTrue(kedaiHadiah is ParseResult.Success)
        val tx = (kedaiHadiah as ParseResult.Success).tx
        assertEquals(1800L, tx.amountCents)
        assertEquals(TransactionType.EXPENSE, tx.type)
    }
}

