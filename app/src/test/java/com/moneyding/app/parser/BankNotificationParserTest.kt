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
        assertTrue(bankMentioningTngNoVerb is ParseResult.NeedsReview)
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

    @Test
    fun ignoresPureBalanceAlertsButKeepsReceiptsWithBalanceSuffix() {
        val enBalance = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Balance Update",
            text = "Your current eWallet balance is RM 120.50.",
            userRules = emptyList()
        )
        assertTrue(enBalance is ParseResult.Ignored)

        val msBalance = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Baki Akaun",
            text = "Baki semasa akaun anda ialah RM 450.00.",
            userRules = emptyList()
        )
        assertTrue(msBalance is ParseResult.Ignored)

        val receiptWithBalance = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Payment Successful",
            text = "You paid RM 12.90 to ZUS COFFEE. Available balance: RM 88.10.",
            userRules = emptyList()
        )
        assertTrue(receiptWithBalance is ParseResult.Success)
        val tx = (receiptWithBalance as ParseResult.Success).tx
        assertEquals(1290L, tx.amountCents)
        assertEquals(TransactionType.EXPENSE, tx.type)
    }

    @Test
    fun detectsSelfNameTransfersWithAliases() {
        val outgoingSelf = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Transfer Successful",
            text = "You've transferred RM200.00 to TAN AH KOW via DuitNow.",
            userRules = emptyList(),
            ownerName = "TAN AH KOW, AH KOW"
        )
        assertTrue(outgoingSelf is ParseResult.Success)
        val outTx = (outgoingSelf as ParseResult.Success).tx
        assertEquals(TransactionType.TRANSFER, outTx.type)
        assertEquals(Categories.TRANSFER.id, outTx.categoryId)
        assertEquals("Self transfer", outTx.note)

        val incomingSelf = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Money Received",
            text = "RM 200.00 received from AH KOW.",
            userRules = emptyList(),
            ownerName = "TAN AH KOW, AH KOW"
        )
        assertTrue(incomingSelf is ParseResult.Success)
        assertEquals(TransactionType.TRANSFER, (incomingSelf as ParseResult.Success).tx.type)

        val toFriend = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Transfer Successful",
            text = "You've transferred RM20.00 to LIM AH SENG via DuitNow.",
            userRules = emptyList(),
            ownerName = "TAN AH KOW, AH KOW"
        )
        assertTrue(toFriend is ParseResult.Success)
        assertEquals(TransactionType.EXPENSE, (toFriend as ParseResult.Success).tx.type)
    }

    @Test
    fun routesForeignCurrencyAndUnclearRmAlertsToReview() {
        val usd = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Card Purchase",
            text = "You spent USD 12.50 at OPENAI on 22 Dec.",
            userRules = emptyList()
        )
        assertTrue(usd is ParseResult.NeedsReview)
        val usdItem = (usd as ParseResult.NeedsReview).item
        assertEquals("USD", usdItem.currency)
        assertEquals("USD 12.50", usdItem.rawAmount)
        assertEquals(0L, usdItem.amountCents)
        assertEquals(TransactionType.EXPENSE, usdItem.suggestedType)

        val unclear = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Transaction Notice",
            text = "Ref #12345 · RM 35.00 processed at MY MERCHANT.",
            userRules = emptyList()
        )
        assertTrue(unclear is ParseResult.NeedsReview)
        val item = (unclear as ParseResult.NeedsReview).item
        assertEquals("MYR", item.currency)
        assertEquals(3500L, item.amountCents)
    }

    @Test
    fun parsesMyPurrseTngAndMaeExamples() {
        val tng = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Payment",
            text = "Payment of RM12.50 to KEDAI KOPI successful",
            userRules = emptyList()
        )
        assertTrue(tng is ParseResult.Success)
        val tngTx = (tng as ParseResult.Success).tx
        assertEquals(1250L, tngTx.amountCents)
        assertEquals(TransactionType.EXPENSE, tngTx.type)
        assertEquals("KEDAI KOPI", tngTx.merchant)

        val maeDuitNow = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "DuitNow",
            text = "You've transferred RM20.00 to TAN AH KOW via DuitNow",
            userRules = emptyList()
        )
        assertTrue(maeDuitNow is ParseResult.Success)
        val maeTx = (maeDuitNow as ParseResult.Success).tx
        assertEquals(2000L, maeTx.amountCents)
        assertEquals(TransactionType.EXPENSE, maeTx.type)

        val reload = BankNotificationParser.parse(
            packageName = "com.maybank2u.life",
            sourceName = "Maybank",
            title = "Reload",
            text = "Reload RM50.00 to Touch 'n Go eWallet",
            userRules = emptyList()
        )
        assertTrue(reload is ParseResult.Success)
        assertEquals(TransactionType.TRANSFER, (reload as ParseResult.Success).tx.type)
    }

    @Test
    fun rejectsPronounYourAsMerchantName() {
        val res = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Payment Successful",
            text = "RM 4.40 deducted from your eWallet.",
            userRules = emptyList()
        )
        assertTrue(res is ParseResult.Success)
        val tx = (res as ParseResult.Success).tx
        assertEquals(440L, tx.amountCents)
        assertEquals("TNG Payment", tx.merchant)
    }

    @Test
    fun mapsLocalTimeToMealPeriodTags() {
        val zone = java.time.ZoneId.of("Asia/Kuala_Lumpur")
        fun ms(h: Int, m: Int): Long =
            java.time.LocalDateTime.of(2026, 12, 24, h, m).atZone(zone).toInstant().toEpochMilli()

        assertEquals("Breakfast", com.moneyding.app.data.L10n.mealTagForTimestamp(ms(7, 30), zone))
        assertEquals("Lunch", com.moneyding.app.data.L10n.mealTagForTimestamp(ms(12, 30), zone))
        assertEquals("Dinner", com.moneyding.app.data.L10n.mealTagForTimestamp(ms(19, 0), zone))
        assertEquals("Supper", com.moneyding.app.data.L10n.mealTagForTimestamp(ms(23, 30), zone))
        assertEquals("Supper", com.moneyding.app.data.L10n.mealTagForTimestamp(ms(1, 15), zone))
        assertEquals(
            "晚餐 · kopitiam",
            com.moneyding.app.data.L10n.localizedMealNote("Dinner · kopitiam", com.moneyding.app.data.AppLanguage.ZH)
        )

        fun txAt(h: Int, m: Int, merch: String, note: String) = com.moneyding.app.data.Transaction(
            timestamp = ms(h, m),
            amountCents = 800L,
            type = TransactionType.EXPENSE,
            merchant = merch,
            categoryId = Categories.FOOD.id,
            sourceApp = "TNG",
            note = note
        )
        assertEquals("Breakfast", com.moneyding.app.data.L10n.inferMealTag(txAt(12, 0, "Kedai", "两天早餐"), zone))
        assertEquals("OtherMeal", com.moneyding.app.data.L10n.inferMealTag(txAt(12, 0, "TI HOCK HAN", "Transfer to Wallet"), zone))
        assertEquals("Dinner", com.moneyding.app.data.L10n.inferMealTag(txAt(19, 15, "TI HOCK HAN", ""), zone))
        assertEquals("Supper", com.moneyding.app.data.L10n.inferMealTag(txAt(23, 10, "Mamak", ""), zone))
    }

    @Test
    fun parsesTransferredToYouAndCustomReceivedReason() {
        val selfIn = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "You’ve received money!",
            text = "ALEX LIM has transferred RM 500.00 to you. Tap here to check the transaction details.",
            userRules = emptyList(),
            ownerName = "ALEX LIM"
        )
        assertTrue(selfIn is ParseResult.Success)
        val selfTx = (selfIn as ParseResult.Success).tx
        assertEquals(50000L, selfTx.amountCents)
        assertEquals(TransactionType.TRANSFER, selfTx.type)
        assertEquals("ALEX LIM", selfTx.merchant)
        assertEquals("Self transfer", selfTx.note)

        val friendIn = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "You’ve received money!",
            text = "JANE TAN has transferred RM 25.00 to you. Tap here to check the transaction details.",
            userRules = emptyList()
        )
        assertTrue(friendIn is ParseResult.Success)
        val friendTx = (friendIn as ParseResult.Success).tx
        assertEquals(TransactionType.INCOME, friendTx.type)
        assertEquals("JANE TAN", friendTx.merchant)

        val withReason = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Ka-ching! Incoming Money.",
            text = "RM 44.00 received from JANE TAN for dinner split!.",
            userRules = emptyList()
        )
        assertTrue(withReason is ParseResult.Success)
        val reasonTx = (withReason as ParseResult.Success).tx
        assertEquals(4400L, reasonTx.amountCents)
        assertEquals(TransactionType.INCOME, reasonTx.type)
        assertEquals("JANE TAN", reasonTx.merchant)
        assertEquals("dinner split", reasonTx.note)

        val reloadPromo = BankNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            sourceName = "TNG",
            title = "Reload eWallet, get 10% cashback!",
            text = "Link your Mastercard credit card to your eWallet and top up min RM30 to enjoy this reward. Do it now!",
            userRules = emptyList()
        )
        assertTrue(reloadPromo is ParseResult.Ignored)
    }

    @Test
    fun parsesGoogleWalletTapAndPayNotificationWithNbsp() {
        val fuel = BankNotificationParser.parse(
            packageName = "com.google.android.apps.walletnfcrel",
            sourceName = "Google Wallet",
            title = "PETRON EXAMPLE STATION",
            text = "MYR\u00A050.00 with Maybank Visa Platinum Debit ••9876",
            userRules = emptyList()
        )
        assertTrue(fuel is ParseResult.Success)
        val tx = (fuel as ParseResult.Success).tx
        assertEquals(5000L, tx.amountCents)
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(Categories.TRANSPORT.id, tx.categoryId)
        assertEquals("PETRON EXAMPLE STATION", tx.merchant)
        assertEquals("Maybank Visa Platinum Debit ••9876", tx.note)

        val fx = BankNotificationParser.parse(
            packageName = "com.google.android.apps.walletnfcrel",
            sourceName = "Google Wallet",
            title = "CHALLENGE STORE SG",
            text = "SGD\u00A018.50 with Maybank Visa ••1234",
            userRules = emptyList()
        )
        assertTrue(fx is ParseResult.NeedsReview)
        assertEquals("SGD", (fx as ParseResult.NeedsReview).item.currency)

        val nonTx = BankNotificationParser.parse(
            packageName = "com.google.android.apps.walletnfcrel",
            sourceName = "Google Wallet",
            title = "Google Wallet",
            text = "Your boarding pass is ready to view.",
            userRules = emptyList()
        )
        assertTrue(nonTx is ParseResult.Ignored)
    }
}

