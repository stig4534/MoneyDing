package com.moneyding.app.parser

import com.moneyding.app.data.Categories
import com.moneyding.app.data.MerchantRule
import com.moneyding.app.data.PendingReviewItem
import com.moneyding.app.data.TransactionType
import java.util.Locale
import kotlin.math.roundToLong

data class ParsedTransaction(
    val amountCents: Long,
    val type: TransactionType,
    val merchant: String,
    val categoryId: String,
    val dedupKey: String,
    val note: String = ""
)

sealed class ParseResult {
    data class Success(val tx: ParsedTransaction) : ParseResult()
    data class NeedsReview(val item: PendingReviewItem) : ParseResult()
    data class Ignored(val reason: String) : ParseResult()
}

object BankNotificationParser {

    // 明显属于 OTP / 验证码 / 营销广告 / 审批弹窗的关键词
    private val ignoreKeywords = listOf(
        "otp", "tac", "secure2u", "verification code", "one-time password", "one time password",
        "approve or reject", "tap to approve", "authorise", "authorize", "security alert",
        "login detected", "new login", "logged in", "password", "pin changed",
        "promo", "promotion", "voucher", "cash voucher", "promo code", "use code",
        "win up to", "stand a chance", "lucky draw", "giveaway", "spin & win", "spin and win",
        "cashback up to", "enjoy up to", "limited time", "limited-time", "flash sale",
        "exclusive deal", "exclusive offer", "special offer", "don't miss",
        "refer a friend", "invite friends", "earn up to", "get up to", "rebate up to",
        "welcome reward", "welcome bonus", "welcome gift", "fractional share", "worth of",
        "sign up", "sign-up", "open an account", "open account",
        "apply now", "claim now", "claim your", "redeem now", "enjoy this reward", "do it now",
        "tap to claim", "tap to redeem", "tap to explore",
        "terms and conditions", "terms & conditions", "t&c apply", "t&cs apply", "% off",
        "promosi", "baucar", "tawaran", "pulangan tunai sehingga", "diskaun sehingga",
        "berpeluang menang",
        "reminder to pay", "bill is due", "statement is ready", "e-statement", "estatement"
    )

    // 匹配动态营销/开户/满减/奖励文案的正则规则
    private val ignorePatterns = listOf(
        // "Open a Webull account and deposit RM200* to get RM30..."
        Regex("""(?i)\bopen\s+an?\s+[\w .&'-]{1,30}\baccount\b"""),
        // "get RM30", "earn RM50", "enjoy RM10", "save up to RM20", "win RM100", "claim RM5"
        Regex("""(?i)\b(?:get|earn|enjoy|save|win|claim|redeem|unlock)\s+(?:up\s+to\s+)?(?:rm|myr)\s*[0-9]"""),
        // "up to RM888"
        Regex("""(?i)\bup\s+to\s+(?:rm|myr)\s*[0-9]"""),
        // "deposit RM200* to get...", "spend RM50 and earn..."
        Regex("""(?i)\b(?:deposit|spend|pay|reload|top[\s-]?up)\s+(?:min(?:imum)?\s+)?(?:rm|myr)\s*[0-9,.]+\*?\s+(?:and|or|to)\s+(?:get|earn|enjoy|win|receive|claim|redeem|unlock)\b"""),
        // "get 10% cashback", "enjoy 5% rebate"
        Regex("""(?i)\b(?:get|earn|enjoy)\s+[0-9]+(?:\.[0-9]+)?%\s*(?:cashback|rebate|off|discount)\b"""),
        // "when you spend/pay ..."
        Regex("""(?i)\bwhen\s+you\s+(?:spend|pay|reload|top[\s-]?up|deposit|use|shop)\b"""),
        // "RM10 off", "MYR 20.00 off"
        Regex("""(?i)\b(?:rm|myr)\s*[0-9,.]+\s+off\b"""),
        // "campaign" / "contest" / "t&c" as whole words
        Regex("""(?i)\b(?:campaign|contest|t&cs?)\b""")
    )

    // 内部充值/转账去重关键词（例如 Maybank 给 TNG 充值，或 TNG 自身显示 Reload）
    private val transferKeywords = listOf(
        "reload", "top up", "top-up", "topup", "auto-reload", "auto reload",
        "go+", "goplus", "own account", "own a/c", "self transfer", "between own",
        "credit card payment", "card repayment", "ewallet reload", "wallet reload",
        "tambah nilai", "for fund transfer"
    )

    // 当 Maybank 给这些目标付款时，视为给电子钱包充值（防双重计算）
    private val ewalletReloadMerchants = listOf(
        "tng digital", "touch 'n go", "touch n go", "tng ewallet", "tngd",
        "grabpay", "boost wallet", "shopeepay", "bigpay", "mae wallet"
    )

    private val incomeKeywords = listOf(
        "received", "you've received", "you have received", "credited",
        "refund", "refunded", "cashback", "money received", "duitnow received",
        "salary", "dividend", "interest", "earnings", "diterima", "dikreditkan"
    )

    private val expenseKeywords = listOf(
        "paid", "payment", "spent", "you've spent", "you have spent",
        "deducted", "debited", "purchase", "charged", "sent", "transferred",
        "duitnow qr", "duitnow", "bill payment", "auto debit", "direct debit",
        "dibayar", "pembayaran", "tolak", "bayaran", "transaction of"
    )

    // Pure balance/limit alerts (ignored only when no transaction action keyword is present)
    private val balanceOnlyKeywords = listOf(
        "balance", "baki", "account summary", "available funds", "remaining limit", "credit limit"
    )

    // 匹配 RM 12.50 / RM12.50 / MYR 1,234.50 / RM 20
    private val amountRegex = Regex(
        """(?i)(?:RM|MYR)\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)"""
    )

    // Foreign currency amounts (routed to "To review" when accompanied by a transaction keyword)
    private val foreignAmountRegex = Regex(
        """(?i)(?:^|[\s(])(USD|SGD|EUR|GBP|JPY|THB|IDR|CNY|RMB|AUD|HKD|TWD|KRW|PHP|VND|INR)\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)"""
    )

    // "RM 44.00 received from JANE TAN for <custom reason>."
    private val receivedFromWithReasonRegex = Regex(
        """(?i)(?:RM|MYR)\s*[0-9,.]+\s+received\s+from\s+(.+?)\s+for\s+([^.!?\n]+)"""
    )
    // "NAME has transferred RM 500.00 to you."
    private val transferredToYouRegex = Regex(
        """(?i)^(.+?)\s+has\s+transferred\s+(?:RM|MYR)\s*[0-9,.]+\s+to\s+you\b"""
    )
    // Google Wallet tap-to-pay: title = merchant, body = "MYR 50.00 with Maybank Visa Platinum Debit ••1457"
    private val walletWithCardRegex = Regex(
        """(?i)^(?:RM|MYR|[A-Z]{3})\s*[0-9,.]+\s+with\s+(.+)$"""
    )

    // 常见商户提取正则（按优先级尝试）
    private val merchantPatterns = listOf(
        // "NAME has transferred RM 500.00 to you."
        transferredToYouRegex,
        // "RM 44.00 received from NAME for Reason."
        receivedFromWithReasonRegex,
        // "paid RM 15.50 to ZUS COFFEE via DuitNow."
        Regex("""(?i)(?:paid|payment|transferred|sent)\s+(?:of\s+)?(?:RM|MYR)\s*[0-9,.]+\s+(?:to|at|for)\s+([^.!?\n]+)"""),
        // "RM 15.50 was spent at 99 SPEEDMART on 12 Dec"
        Regex("""(?i)(?:spent|charged|deducted|debited|used|purchase[d]?)\s+(?:at|to|for|with|on)\s+([^.!?\n]+)"""),
        // "received RM 50.00 from JOHN DOE via DuitNow" / "RM 11.50 received from JOHN DOE for Fund Transfer."
        Regex("""(?i)received\s+(?:RM|MYR)\s*[0-9,.]+\s+from\s+([^.!?\n]+)"""),
        Regex("""(?i)(?:RM|MYR)\s*[0-9,.]+\s+received\s+from\s+([^.!?\n]+)"""),
        // "RM 5.50 has been successfully transferred to MERCHANT NAME."
        Regex("""(?i)(?:RM|MYR)\s*[0-9,.]+\s+has\s+been\s+(?:successfully\s+)?(?:transferred|paid|sent)\s+to\s+([^.!?\n]+)"""),
        // "to MERCHANT NAME" / "at MERCHANT NAME" 兜底
        Regex("""(?i)\b(?:to|at|from)\s+([A-Za-z0-9][A-Za-z0-9 &'\-./()]{1,48})""")
    )

    // 清洗商户名尾部噪音
    private val merchantTrailingNoise = Regex(
        """(?i)\s*(?:for\s+fund\s+transfer.*|via\s+duitnow.*|via\s+qr.*|using\s+.*|with\s+.*|on\s+\d{1,2}\s+[a-z]{3}.*|on\s+\d{1,2}/\d{1,2}.*|at\s+\d{1,2}:\d{2}.*|tap\s+to\s+.*|ref(?:erence)?\s*(?:no|id)?.*|successful(?:ly)?\.?|is\s+successful.*)$"""
    )

    // 马来西亚本地高频商户与中英马关键词分类词库
    private val builtInCategoryKeywords: List<Pair<String, List<String>>> = listOf(
        Categories.DRINKS.id to listOf(
            "zus", "starbucks", "chagee", "tealive", "mixue", "gong cha", "koi",
            "gigi coffee", "kenangan", "coffee bean", "san francisco coffee",
            "bask bear", "luckin", "boost juice", "lkao", "chicha", "the alley",
            "daboba", "xing fu tang", "black whale", "cafe", "coffee", "kopi",
            "tea", "bubble", "boba", "beutea", "bingxue", "ai-cha", "aicha", "奶茶", "咖啡"
        ),
        Categories.FOOD.id to listOf(
            "mcdonald", "mcd", "kfc", "burger king", "pizza hut", "domino", "subway",
            "nando", "texas chicken", "marrybrown", "secret recipe", "oriental kopi",
            "oldtown", "papparich", "madam kwan", "din tai fung", "hai di lao", "haidilao",
            "sushi king", "sushi zanmai", "sukiya", "yoshinoya", "ramen", "ichiban",
            "kenny rogers", "chicken rice", "nasi lemak", "nasi kandar", "mamak",
            "kopitiam", "restoran", "restaurant", "kedai makan", "foodpanda", "grabfood",
            "shopeefood", "bakery", "rotiboy", "lavender", "rt pastry", "bake",
            "steamboat", "bbq", "mookata", "hawker", "food court", "canteen", "bistro",
            "kitchen", "noodle", "mee", "laksa", "dim sum", "curry", "ayam", "satay",
            "chicking", "4fingers", "kyochon", "myburgerlab", "woodfire", "familymart oden",
            "餐", "饭", "面", "茶室", "火锅", "烧烤", "小吃", "外卖"
        ),
        Categories.GROCERIES.id to listOf(
            "99 speedmart", "speedmart", "kk super", "kk mart", "7-eleven", "7 eleven",
            "familymart", "family mart", "mynews", "cu mart", "emart", "lotus", "tesco",
            "jaya grocer", "village grocer", "aeon", "giant", "mydin", "econsave",
            "nsk", "tf value", "hero market", "cold storage", "ben's independent",
            "mercato", "big grocer", "mr.diy", "mr diy", "mr.dollar", "daiso", "eco-shop",
            "eco shop", "ninso", "watsons", "guardian", "mart", "mini market", "pasar",
            "supermarket", "grocer", "fresh", "超市", "便利店", "百货", "日用"
        ),
        Categories.TRANSPORT.id to listOf(
            "grab", "airasia ride", "maxim", "indrive", "petronas", "shell", "bhp",
            "caltex", "petron", "setel", "toll", "rfid", "plus", "ldp", "sprint",
            "duke", "mex", "kesas", "smart tunnel", "parking", "park", "jomparking",
            "flexi parking", "smart selangor", "rapidkl", "ktm", "erl", "klia",
            "lrt", "mrt", "monorail", "bus", "lalamove", "pos laju", "j&t", "ninja van",
            "car wash", "workshop", "tyre", "service centre", "petrol", "fuel", "油站", "打油", "停车", "过路费"
        ),
        Categories.BILLS.id to listOf(
            "tnb", "tenaga nasional", "air selangor", "syabas", "indah water", "iwk",
            "unifi", "tm ", "telekom", "maxis", "hotlink", "celcom", "digi", "celcomdigi",
            "u mobile", "umobile", "yes 5g", "time dotcom", "time internet", "astro",
            "coway", "cuckoo", "insurance", "prudential", "aia", "great eastern",
            "allianz", "etiqa", "takaful", "jompay", "bill", "postpaid", "prepaid",
            "broadband", "水费", "电费", "电话费", "网费", "账单", "保险"
        ),
        Categories.SHOPPING.id to listOf(
            "shopee", "lazada", "tiktok", "taobao", "temu", "shein", "amazon",
            "uniqlo", "h&m", "zara", "padini", "brands outlet", "cotton on", "nike",
            "adidas", "skechers", "decathlon", "ikea", "harvey norman", "senheng",
            "courts", "machines", "switch", "apple", "samsung", "xiaomi", "popular",
            "kinokuniya", "mph", "sephora", "bath & body", "muji", "kaison", "sports direct",
            "jd sports", "shopping", "mall", "boutique", "store", "网购", "购物", "衣服", "鞋"
        ),
        Categories.ENTERTAINMENT.id to listOf(
            "gsc", "golden screen", "tgv", "mbo", "dadi cinema", "cinema", "movie",
            "spotify", "netflix", "youtube", "disney", "iqiyi", "viu", "steam",
            "playstation", "psn", "nintendo", "xbox", "riot", "codashop", "razer gold",
            "google play", "app store", "karaoke", "red box", "loud speaker", "bowling",
            "sunway lagoon", "genting", "ticket", "concert", "gym", "fitness", "anytime fitness",
            "celebrity fitness", "badminton", "pickleball", "电影", "游戏", "娱乐", "健身", "羽毛球"
        ),
        Categories.HEALTH.id to listOf(
            "clinic", "klinik", "hospital", "medical", "dental", "dentist", "pergigian",
            "pharmacy", "farmasi", "caring", "big pharmacy", "alpro", "aa pharmacy",
            "health lane", "sunway medical", "gleneagles", "pantai", "kpj", "columbia asia",
            "doctor", "physio", "optical", "focus point", "mog", "owndays", "眼镜", "诊所", "药房", "医院"
        ),
        Categories.HOUSING.id to listOf(
            "rent", "rental", "sewa", "condo", "residence", "jmb", "management office",
            "maintenance fee", "sinking fund", "cukai pintu", "cukai tanah", "assessment",
            "hardware", "plumber", "aircond", "laundry", "dobi", "房租", "管理费", "洗衣"
        )
    )

    fun parse(
        packageName: String,
        sourceName: String,
        title: String,
        text: String,
        userRules: List<MerchantRule>,
        ownerName: String = ""
    ): ParseResult {
        val normTitle = title.replace(Regex("""[\u00A0\u2007\u202F]"""), " ").trim()
        val normText = text.replace(Regex("""[\u00A0\u2007\u202F]"""), " ").trim()
        val combined = listOf(normTitle, normText).filter { it.isNotEmpty() }.joinToString(" - ")
        if (combined.isBlank()) return ParseResult.Ignored("Empty notification")

        val lower = combined.lowercase(Locale.ROOT)
        val isGoogleWallet = packageName == "com.google.android.apps.walletnfcrel"
        val walletCardMatch = if (isGoogleWallet) walletWithCardRegex.find(normText) else null
        val walletCardNote = walletCardMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()

        // 1. Filter OTP / TAC / promo / bill-due alerts
        for (kw in ignoreKeywords) {
            if (lower.contains(kw)) {
                return ParseResult.Ignored("Non-payment ($kw)")
            }
        }
        for (pattern in ignorePatterns) {
            if (pattern.containsMatchIn(combined)) {
                return ParseResult.Ignored("Promo/marketing pattern")
            }
        }

        val isTransferText = transferKeywords.any { lower.contains(it) }
        val isIncomeText = incomeKeywords.any { lower.contains(it) }
        val isExpenseText = expenseKeywords.any { lower.contains(it) } || walletCardMatch != null
        val hasTxKeyword = isTransferText || isIncomeText || isExpenseText

        // 2. Extract RM/MYR amount, or check for foreign currency alerts
        val amountMatch = amountRegex.find(combined)
        if (amountMatch == null) {
            if (!hasTxKeyword && balanceOnlyKeywords.any { lower.contains(it) }) {
                return ParseResult.Ignored("Balance alert")
            }
            val fxMatch = foreignAmountRegex.find(combined)
            if (fxMatch != null && hasTxKeyword) {
                val currency = fxMatch.groupValues[1].uppercase(Locale.ROOT)
                val rawAmt = fxMatch.groupValues[2]
                val merchant = extractMerchant(normTitle, normText, sourceName)
                val suggestedType = when {
                    isTransferText -> TransactionType.TRANSFER
                    isIncomeText && !isExpenseText -> TransactionType.INCOME
                    else -> TransactionType.EXPENSE
                }
                val suggestedCat = when (suggestedType) {
                    TransactionType.TRANSFER -> Categories.TRANSFER.id
                    TransactionType.INCOME -> Categories.INCOME.id
                    TransactionType.EXPENSE -> classifyExpense(merchant, combined, userRules)
                }
                return ParseResult.NeedsReview(
                    PendingReviewItem(
                        timestamp = System.currentTimeMillis(),
                        packageName = packageName,
                        sourceApp = sourceName,
                        title = normTitle,
                        body = normText,
                        currency = currency,
                        amountCents = 0L,
                        rawAmount = "$currency $rawAmt",
                        suggestedMerchant = merchant,
                        suggestedType = suggestedType,
                        suggestedCategoryId = suggestedCat,
                        reason = "Foreign currency ($currency $rawAmt)"
                    )
                )
            }
            return ParseResult.Ignored("No RM amount")
        }

        val rawNum = amountMatch.groupValues[1].replace(",", "")
        val amountDouble = rawNum.toDoubleOrNull()
            ?: return ParseResult.Ignored("Invalid amount")
        val amountCents = (amountDouble * 100.0).roundToLong()
        if (amountCents <= 0L) return ParseResult.Ignored("Zero amount")

        // 3. No recognized transaction keyword: ignore pure balance alerts, send unclear RM alerts to review
        if (!hasTxKeyword) {
            if (balanceOnlyKeywords.any { lower.contains(it) }) {
                return ParseResult.Ignored("Balance alert")
            }
            val merchant = extractMerchant(normTitle, normText, sourceName)
            val suggestedCat = classifyExpense(merchant, combined, userRules)
            return ParseResult.NeedsReview(
                PendingReviewItem(
                    timestamp = System.currentTimeMillis(),
                    packageName = packageName,
                    sourceApp = sourceName,
                    title = normTitle,
                    body = normText,
                    currency = "MYR",
                    amountCents = amountCents,
                    rawAmount = "RM $rawNum",
                    suggestedMerchant = merchant,
                    suggestedType = TransactionType.EXPENSE,
                    suggestedCategoryId = suggestedCat,
                    reason = "Unclear notification"
                )
            )
        }

        // 4. Determine transaction type (transfer/self/reload vs income vs expense)
        val isTransferredToYou = transferredToYouRegex.containsMatchIn(normText) ||
            (lower.contains("has transferred") && lower.contains("to you"))
        val effectiveIncome = isIncomeText || isTransferredToYou
        val effectiveExpense = isExpenseText && !isTransferredToYou
        val reasonFromReceived = receivedFromWithReasonRegex.find(normText)?.groupValues?.getOrNull(2)?.trim().orEmpty()

        val merchant = if (walletCardMatch != null && normTitle.length >= 2) {
            cleanMerchantName(normTitle)
        } else {
            extractMerchant(normTitle, normText, sourceName)
        }
        val merchantLower = merchant.lowercase(Locale.ROOT)
        val isEwalletReloadFromBank =
            sourceName != "TNG" && sourceName != "Google Wallet" &&
                ewalletReloadMerchants.any { merchantLower.contains(it) || lower.contains(it) }
        val isSelfTransfer = matchesOwnerName(merchant, ownerName)

        val type = when {
            isTransferText || isEwalletReloadFromBank || isSelfTransfer -> TransactionType.TRANSFER
            effectiveIncome && !effectiveExpense -> TransactionType.INCOME
            effectiveExpense -> TransactionType.EXPENSE
            else -> return ParseResult.Ignored("No transaction keyword")
        }

        // 5. Category classification (user rules -> built-in Malaysian merchants -> Other)
        val categoryId = when (type) {
            TransactionType.TRANSFER -> Categories.TRANSFER.id
            TransactionType.INCOME -> Categories.INCOME.id
            TransactionType.EXPENSE -> classifyExpense(merchant, combined, userRules)
        }

        val txNote = when {
            walletCardNote.isNotBlank() -> walletCardNote
            isSelfTransfer -> "Self transfer"
            lower.contains("for fund transfer") -> "Fund Transfer"
            lower.contains("go+") || lower.contains("goplus") -> "GO+"
            reasonFromReceived.isNotBlank() -> reasonFromReceived.trim(' ', '.', '。', '!', '！')
            else -> ""
        }
        val dedupKey = "${packageName}|${amountCents}|${merchantLower.take(24)}|${type.name}"
        return ParseResult.Success(
            ParsedTransaction(
                amountCents = amountCents,
                type = type,
                merchant = merchant,
                categoryId = categoryId,
                dedupKey = dedupKey,
                note = txNote
            )
        )
    }

    /** Matches comma/semicolon/newline/slash-separated user name aliases against extracted counterparty name. */
    fun matchesOwnerName(merchant: String, ownerName: String): Boolean {
        val rawOwner = ownerName.trim()
        if (rawOwner.isEmpty()) return false
        val normMerchant = merchant.trim().lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")
        if (normMerchant.length < 3) return false

        val aliases = rawOwner.split(',', ';', '\n', '/')
            .map { it.trim().lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ") }
            .filter { it.length >= 3 }

        return aliases.any { alias ->
            normMerchant == alias || Regex("""(?i)\b${Regex.escape(alias)}\b""").containsMatchIn(normMerchant)
        }
    }

    fun classifyExpense(
        merchant: String,
        fullText: String,
        userRules: List<MerchantRule>
    ): String {
        val target = "$merchant $fullText".lowercase(Locale.ROOT)

        // 1. 优先匹配用户自己教过的规则（按关键词长度降序）
        for (rule in userRules) {
            val kw = rule.keyword.trim().lowercase(Locale.ROOT)
            if (kw.isNotEmpty() && target.contains(kw)) {
                return rule.categoryId
            }
        }

        // 2. 匹配内置马来西亚高频商户关键词
        for ((catId, keywords) in builtInCategoryKeywords) {
            if (keywords.any { target.contains(it) }) {
                return catId
            }
        }

        return Categories.OTHER.id
    }

    private val invalidMerchantWords = setOf(
        "you", "your", "my", "our", "the", "a", "an", "this", "that",
        "wallet", "ewallet", "e-wallet", "tng ewallet", "account", "card"
    )

    private fun isInvalidMerchantName(name: String): Boolean {
        val lower = name.trim().lowercase(Locale.ROOT)
        return lower.length < 2 ||
            lower in invalidMerchantWords ||
            lower.startsWith("your ") ||
            lower.startsWith("my ") ||
            lower.startsWith("our ")
    }

    private fun extractMerchant(title: String, text: String, sourceName: String): String {
        val candidates = listOf(text, "$title $text")
        for (input in candidates) {
            for (pattern in merchantPatterns) {
                val m = pattern.find(input)
                if (m != null) {
                    val cleaned = cleanMerchantName(m.groupValues[1])
                    if (!isInvalidMerchantName(cleaned)) return cleaned
                }
            }
        }

        // 若正文没抽出具体商户名，检查标题是否本身就是商户名（排除泛泛的 "Payment Successful" 等标题）
        val cleanedTitle = cleanMerchantName(title)
        val genericTitles = listOf(
            "payment", "successful", "transaction", "duitnow", "mae", "maybank",
            "touch 'n go", "tng", "ewallet", "transfer", "reload", "alert", "notification"
        )
        if (cleanedTitle.length >= 2 && genericTitles.none { cleanedTitle.lowercase(Locale.ROOT).contains(it) }) {
            return cleanedTitle
        }

        return "$sourceName Payment"
    }

    private fun cleanMerchantName(raw: String): String {
        var s = raw.trim()
        s = merchantTrailingNoise.replace(s, "")
        s = s.trim(' ', '.', ',', '-', ':', ';', '(', ')')
        s = s.replace(Regex("""\s{2,}"""), " ")
        return s.take(40)
    }
}
