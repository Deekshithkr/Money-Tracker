package com.moneytracker.app.util

import android.content.Context
import android.provider.Telephony
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.model.TransactionType
import java.security.MessageDigest
import java.util.Locale

object SmsTransactionParser {

    private val IGNORE_KEYWORDS = listOf(
        "otp", "one time password", "verification code", "login code",
        "pre-approved", "preapproved", "apply now", "loan offer",
        "eligible for", "congratulations", "click here", "will be debited",
        "requesting", "has requested", "mandate", "reminder:", "is due on",
        "statement is generated", "minimum due", "min due"
    )

    private val DEBIT_KEYWORDS = listOf(
        "debited", "spent", "paid", "withdrawn", "sent", "deducted",
        "charged", "purchase", "purchased", "dr.", "dr ", "transferred to",
        "auto-debit", "autopay", "emi paid", "txn of", "payment of"
    )

    private val CREDIT_KEYWORDS = listOf(
        "credited", "received", "deposited", "refund", "cashback",
        "reversed", "cr.", "cr ", "salary", "transferred from", "added to"
    )

    private val BANK_PATTERNS = listOf(
        "HDFC" to "HDFC Bank",
        "ICICI" to "ICICI Bank",
        "SBI" to "State Bank of India",
        "AXIS" to "Axis Bank",
        "KOTAK" to "Kotak Mahindra",
        "PNB" to "Punjab National Bank",
        "BANK OF BARODA" to "Bank of Baroda",
        "BOB" to "Bank of Baroda",
        "IDFC" to "IDFC First Bank",
        "YES BANK" to "Yes Bank",
        "YESBK" to "Yes Bank",
        "INDUS" to "IndusInd Bank",
        "FEDERAL" to "Federal Bank",
        "FEDBK" to "Federal Bank",
        "CANARA" to "Canara Bank",
        "UNION BANK" to "Union Bank",
        "BANK OF INDIA" to "Bank of India",
        "BOI" to "Bank of India",
        "INDIAN BANK" to "Indian Bank",
        "IOB" to "Indian Overseas Bank",
        "UCO" to "UCO Bank",
        "IDBI" to "IDBI Bank",
        "BANDHAN" to "Bandhan Bank",
        "DBS" to "DBS Bank",
        "AU BANK" to "AU Small Finance Bank",
        "AUBANK" to "AU Small Finance Bank",
        "ONECARD" to "OneCard",
        "SLICE" to "Slice",
        "JUPITER" to "Jupiter Bank",
        "SCB" to "Standard Chartered",
        "STANDARD CHARTERED" to "Standard Chartered",
        "AMEX" to "American Express",
        "AMERICAN EXPRESS" to "American Express",
        "RBL" to "RBL Bank",
        "CITI" to "Citibank",
        "HSBC" to "HSBC",
        "CHASE" to "Chase",
        "PAYTM" to "Paytm Payments Bank",
        "AIRTEL" to "Airtel Payments Bank"
    )

    private val GENERIC_BANK_REGEX = Regex(
        "(?i)(?:from|on|via|using|your)\\s+([A-Z][A-Za-z0-9&\\- ]{2,28}\\s+(?:Bank|Credit Card|Card))"
    )

    private val AMOUNT_REGEX_CURRENCY = Regex(
        "(?i)(?:rs\\.?|inr|₹|\\$|usd)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"
    )

    private val AMOUNT_REGEX_ACTION = Regex(
        "(?i)(?:debited|credited|spent|paid|received|withdrawn|amt|amount)\\s*(?:by|with|of|for|:)?\\s*(?:rs\\.?|inr|₹|\\$)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"
    )

    private val LAST4_REGEX = Regex(
        "(?i)(?:xx+|\\*{2,}|ending\\s*(?:with|in)?\\s*|card\\s*(?:no\\.?)?\\s*|a/c\\s*(?:no\\.?)?\\s*)([0-9]{4})\\b"
    )

    private val MERCHANT_REGEX = Regex(
        "(?i)(?:to|at|towards|for|info[:\\s]+|vpa\\s+|from)\\s+([A-Za-z0-9&._@\\- ]{3,36})(?=\\s+(?:on|via|ref|upi|avl|bal|not|if|using|through|\\d{2}[/-]\\d{2})|[.,;\\n]|$)"
    )

    fun readInboxTransactions(context: Context, limit: Int = 250): List<ProcessedSmsEntity> {
        val results = mutableListOf<ProcessedSmsEntity>()
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        try {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)

                var count = 0
                while (cursor.moveToNext() && count < limit) {
                    val sender = if (addrIdx >= 0) cursor.getString(addrIdx) ?: "Unknown" else "Unknown"
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx) ?: "" else ""
                    val dateMillis = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()

                    val parsed = parseSmsBody(sender, body, dateMillis)
                    if (parsed != null) {
                        results.add(parsed)
                    }
                    count++
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return results
    }

    private val EMAIL_FOOTER_IGNORE = listOf("click here")

    fun parseSmsBody(sender: String, body: String, dateMillis: Long): ProcessedSmsEntity? {
        return parseMessageCore(
            uniqueKey = "$sender|$dateMillis|$body",
            displaySender = sender,
            bankDetectSender = sender,
            parseText = body,
            previewBody = body.trim(),
            dateMillis = dateMillis,
            hashPrefix = ""
        )
    }

    fun parseEmailMessage(
        uniqueId: String,
        sender: String,
        subject: String,
        bodyText: String,
        dateMillis: Long
    ): ProcessedSmsEntity? {
        val cleanSubject = subject.trim()
        val cleanBody = bodyText.trim()
        val combined = buildString {
            if (cleanSubject.isNotBlank()) {
                append(cleanSubject)
                append('\n')
            }
            append(cleanBody.take(4000))
        }
        val cleanFrom = cleanEmailSender(sender)
        val preview = buildString {
            if (cleanSubject.isNotBlank()) {
                append(cleanSubject)
                if (cleanBody.isNotBlank()) append(" — ")
            }
            append(cleanBody.take(260))
        }.ifBlank { combined.take(260) }

        return parseMessageCore(
            uniqueKey = "$uniqueId|$cleanFrom|$cleanSubject",
            displaySender = "EMAIL • $cleanFrom",
            bankDetectSender = "$sender $cleanSubject",
            parseText = combined,
            previewBody = preview,
            dateMillis = dateMillis,
            hashPrefix = "EMAIL:"
        )
    }

    private fun cleanEmailSender(rawFrom: String): String {
        val trimmed = rawFrom.trim()
        val displayPart = trimmed.substringBefore('<').trim().trim('"')
        val addrPart = trimmed.substringAfter('<', "").substringBefore('>').trim()
        return displayPart.ifBlank { addrPart.ifBlank { trimmed.ifBlank { "Mail Alert" } } }.take(40)
    }

    private fun parseMessageCore(
        uniqueKey: String,
        displaySender: String,
        bankDetectSender: String,
        parseText: String,
        previewBody: String,
        dateMillis: Long,
        hashPrefix: String
    ): ProcessedSmsEntity? {
        if (parseText.isBlank() || parseText.length < 12) return null
        val lower = parseText.lowercase(Locale.ENGLISH)

        // Ignore OTPs, marketing offers, and future due alerts without actual txn
        val hasDebit = DEBIT_KEYWORDS.any { lower.contains(it) }
        val hasCredit = CREDIT_KEYWORDS.any { lower.contains(it) }
        if (!hasDebit && !hasCredit) return null

        val strictIgnoreKeywords = IGNORE_KEYWORDS.filterNot { it in EMAIL_FOOTER_IGNORE }
        val hasStrongTxnVerb = lower.contains("debited") ||
            lower.contains("credited") ||
            lower.contains("spent") ||
            lower.contains("withdrawn") ||
            lower.contains("charged") ||
            lower.contains("payment of")

        if (strictIgnoreKeywords.any { lower.contains(it) } && !(lower.contains("debited") || lower.contains("credited") || lower.contains("spent"))) {
            return null
        }
        if (EMAIL_FOOTER_IGNORE.any { lower.contains(it) } && !hasStrongTxnVerb) {
            return null
        }

        val amount = extractAmount(parseText) ?: return null
        if (amount <= 0.0 || amount > 100_000_000.0) return null

        val type = when {
            hasCredit && !hasDebit -> TransactionType.INCOME
            hasDebit && !hasCredit -> TransactionType.EXPENSE
            lower.indexOf("credited") in 0..lower.indexOf("debited").let { if (it < 0) Int.MAX_VALUE else it } -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }

        val method = detectPaymentMethod(lower)
        val bankName = detectBankName(bankDetectSender, parseText)
        val last4 = LAST4_REGEX.find(parseText)?.groupValues?.getOrNull(1)
        val merchant = extractMerchant(parseText, displaySender, bankName, type)

        val hash = "$hashPrefix${sha256(uniqueKey)}"

        return ProcessedSmsEntity(
            smsHash = hash,
            sender = displaySender,
            body = previewBody.trim(),
            dateMillis = dateMillis,
            parsedAmount = amount,
            detectedType = type,
            detectedMethod = method,
            detectedMerchant = merchant,
            detectedBankName = bankName,
            detectedCardLast4 = last4
        )
    }

    fun guessCategory(merchant: String, body: String, type: TransactionType): Category {
        val text = "$merchant $body".lowercase(Locale.ENGLISH)
        if (type == TransactionType.INCOME) {
            return when {
                text.contains("salary") || text.contains("payroll") -> Category.SALARY
                text.contains("cashback") || text.contains("reward") || text.contains("refund") -> Category.CASHBACK
                else -> Category.FREELANCE
            }
        }
        return when {
            text.contains("swiggy") || text.contains("zomato") || text.contains("starbucks") ||
                text.contains("mcdonald") || text.contains("kfc") || text.contains("domino") ||
                text.contains("cafe") || text.contains("restaurant") || text.contains("food") -> Category.FOOD
            text.contains("bigbasket") || text.contains("blinkit") || text.contains("zepto") ||
                text.contains("instamart") || text.contains("dmart") || text.contains("grocery") ||
                text.contains("supermarket") -> Category.GROCERIES
            text.contains("amazon") || text.contains("flipkart") || text.contains("myntra") ||
                text.contains("ajio") || text.contains("nykaa") || text.contains("mall") -> Category.SHOPPING
            text.contains("uber") || text.contains("ola") || text.contains("rapido") ||
                text.contains("petrol") || text.contains("fuel") || text.contains("hpcl") ||
                text.contains("bpcl") || text.contains("indianoil") || text.contains("irctc") ||
                text.contains("indigo") || text.contains("metro") || text.contains("fastag") -> Category.TRANSPORT
            text.contains("emi") || text.contains("loan") -> Category.LOAN_EMI
            text.contains("sip") || text.contains("mutual fund") || text.contains("zerodha") ||
                text.contains("groww") || text.contains("upstox") -> Category.INVESTMENT
            text.contains("netflix") || text.contains("spotify") || text.contains("prime") ||
                text.contains("hotstar") || text.contains("bookmyshow") || text.contains("pvr") -> Category.ENTERTAINMENT
            text.contains("pharmacy") || text.contains("apollo") || text.contains("pharmeasy") ||
                text.contains("1mg") || text.contains("hospital") || text.contains("clinic") -> Category.HEALTH
            text.contains("electricity") || text.contains("bescom") || text.contains("airtel") ||
                text.contains("jio") || text.contains("vi ") || text.contains("bill") ||
                text.contains("recharge") || text.contains("broadband") || text.contains("rent") -> Category.BILLS
            else -> Category.OTHER
        }
    }

    private fun extractAmount(body: String): Double? {
        val m1 = AMOUNT_REGEX_CURRENCY.find(body)
        val raw1 = m1?.groupValues?.getOrNull(1)?.replace(",", "")
        raw1?.toDoubleOrNull()?.let { return it }

        val m2 = AMOUNT_REGEX_ACTION.find(body)
        val raw2 = m2?.groupValues?.getOrNull(1)?.replace(",", "")
        return raw2?.toDoubleOrNull()
    }

    private fun detectPaymentMethod(lower: String): PaymentMethod {
        return when {
            lower.contains("credit card") || lower.contains("cc ") ||
                (lower.contains("card") && !lower.contains("debit card") && !lower.contains("atm")) ||
                lower.contains("visa") || lower.contains("mastercard") || lower.contains("amex") -> PaymentMethod.CREDIT_CARD
            lower.contains("upi") || lower.contains("vpa") || lower.contains("gpay") ||
                lower.contains("phonepe") || lower.contains("paytm") || lower.contains("@") -> PaymentMethod.UPI
            lower.contains("debit card") || lower.contains("atm") || lower.contains("pos ") -> PaymentMethod.DEBIT_CARD
            lower.contains("neft") || lower.contains("imps") || lower.contains("rtgs") ||
                lower.contains("netbanking") || lower.contains("a/c") || lower.contains("acct") -> PaymentMethod.NET_BANKING
            else -> PaymentMethod.UPI
        }
    }

    private fun detectBankName(sender: String, body: String): String? {
        val combined = "${sender.uppercase(Locale.ENGLISH)} ${body.uppercase(Locale.ENGLISH)}"
        BANK_PATTERNS.firstOrNull { (key, _) -> combined.contains(key) }?.let { return it.second }

        val bodyBankMatch = GENERIC_BANK_REGEX.find(body)?.groupValues?.getOrNull(1)?.trim()
        if (!bodyBankMatch.isNullOrBlank()) {
            return bodyBankMatch.replace(Regex("(?i)\\s+(?:Credit Card|Card)$"), "").trim()
        }

        // Fallback to Indian/standard DLT sender code e.g. AD-SARASW -> SARASW (ignoring generic non-bank words)
        val dltMatch = Regex("^[A-Za-z]{2}-([A-Za-z]{3,12})$").find(sender.trim())
        val code = dltMatch?.groupValues?.getOrNull(1)?.uppercase(Locale.ENGLISH)
        val nonBankSenders = setOf("TXN", "INFO", "ALERT", "ALERTS", "MSG", "OTP", "VERIFY", "PROMO", "NOTICE", "UPDATE")
        if (!code.isNullOrBlank() && code !in nonBankSenders) {
            return code
        }
        return null
    }

    private fun extractMerchant(
        body: String,
        sender: String,
        bankName: String?,
        type: TransactionType
    ): String {
        val match = MERCHANT_REGEX.find(body)?.groupValues?.getOrNull(1)?.trim()
        if (!match.isNullOrBlank()) {
            val cleaned = match
                .replace(Regex("^(a/c|acct|account|rs\\.?|inr)\\s*", RegexOption.IGNORE_CASE), "")
                .trim()
            if (cleaned.length >= 3 && !cleaned.all { it.isDigit() || it == 'x' || it == 'X' }) {
                return cleaned.take(32)
            }
        }
        val cleanBank = bankName ?: sender.replace(Regex("^[A-Z]{2}-"), "").take(12)
        return "$cleanBank ${if (type == TransactionType.INCOME) "Credit" else "Payment"}".trim()
    }

    fun findMatchingBank(
        detectedBankName: String?,
        detectedLast4: String?,
        bankAccounts: List<BankAccountEntity>
    ): BankAccountEntity? {
        if (!detectedLast4.isNullOrBlank()) {
            bankAccounts.find { it.accountNumberLast4 == detectedLast4 }?.let { return it }
        }
        if (!detectedBankName.isNullOrBlank()) {
            val token = detectedBankName.split(" ").firstOrNull()?.trim().orEmpty()
            return bankAccounts.find { bank ->
                bank.bankName.equals(detectedBankName, ignoreCase = true) ||
                    (token.length >= 3 && bank.bankName.contains(token, ignoreCase = true)) ||
                    (bank.bankName.split(" ").firstOrNull()?.let { it.length >= 3 && detectedBankName.contains(it, ignoreCase = true) } == true)
            }
        }
        return null
    }

    fun findMatchingCard(
        detectedBankName: String?,
        detectedLast4: String?,
        creditCards: List<CreditCardEntity>
    ): CreditCardEntity? {
        if (!detectedLast4.isNullOrBlank()) {
            creditCards.find { it.last4Digits == detectedLast4 }?.let { return it }
        }
        if (!detectedBankName.isNullOrBlank()) {
            val token = detectedBankName.split(" ").firstOrNull()?.trim().orEmpty()
            return creditCards.find { card ->
                card.bankName.equals(detectedBankName, ignoreCase = true) ||
                    card.cardName.equals(detectedBankName, ignoreCase = true) ||
                    (token.length >= 3 && (card.bankName.contains(token, ignoreCase = true) || card.cardName.contains(token, ignoreCase = true))) ||
                    (card.bankName.split(" ").firstOrNull()?.let { it.length >= 3 && detectedBankName.contains(it, ignoreCase = true) } == true)
            }
        }
        return null
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
