package com.moneytracker.app

import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.util.DateFilterType
import com.moneytracker.app.util.DateRangeHelper
import com.moneytracker.app.util.SmsTransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsTransactionParserTest {

    @Test
    fun `parses HDFC credit card debit SMS accurately`() {
        val sms = "Rs. 2,450.50 spent on your HDFC Bank Credit Card ending 4892 at Amazon India on 01-12-26."
        val parsed = SmsTransactionParser.parseSmsBody("AD-HDFCBK", sms, 1733050000000L)

        assertNotNull(parsed)
        assertEquals(2450.50, parsed!!.parsedAmount, 0.01)
        assertEquals(TransactionType.EXPENSE, parsed.detectedType)
        assertEquals(PaymentMethod.CREDIT_CARD, parsed.detectedMethod)
        assertEquals("4892", parsed.detectedCardLast4)
        assertEquals("HDFC Bank", parsed.detectedBankName)
    }

    @Test
    fun `parses UPI debit SMS accurately`() {
        val sms = "INR 340.00 debited from A/c XX7154 via UPI to Swiggy on 01-12-2026. Ref 123456."
        val parsed = SmsTransactionParser.parseSmsBody("VM-ICICIB", sms, 1733050000000L)

        assertNotNull(parsed)
        assertEquals(340.0, parsed!!.parsedAmount, 0.01)
        assertEquals(TransactionType.EXPENSE, parsed.detectedType)
        assertEquals(PaymentMethod.UPI, parsed.detectedMethod)
        assertEquals("ICICI Bank", parsed.detectedBankName)
    }

    @Test
    fun `parses salary credit SMS as INCOME`() {
        val sms = "Dear Customer, INR 1,45,000.00 credited to your SBI A/c XX3391 towards Monthly Salary on 01-12-26."
        val parsed = SmsTransactionParser.parseSmsBody("AD-SBIINB", sms, 1733050000000L)

        assertNotNull(parsed)
        assertEquals(145000.0, parsed!!.parsedAmount, 0.01)
        assertEquals(TransactionType.INCOME, parsed.detectedType)
        assertEquals("State Bank of India", parsed.detectedBankName)
    }

    @Test
    fun `ignores OTP and promotional messages`() {
        val otpSms = "Your OTP for Rs. 5,000 transaction is 482910. Do not share with anyone."
        val promoSms = "Congratulations! You are pre-approved for a personal loan of Rs. 5,00,000. Apply now!"

        assertNull(SmsTransactionParser.parseSmsBody("AD-HDFCBK", otpSms, 1733050000000L))
        assertNull(SmsTransactionParser.parseSmsBody("VK-PROMO", promoSms, 1733050000000L))
    }

    @Test
    fun `date range helper creates ordered custom range`() {
        val day1 = 1730419200000L
        val day2 = 1732924800000L
        val filter = DateRangeHelper.customRange(day2, day1)

        assertEquals(DateFilterType.CUSTOM_RANGE, filter.type)
        assertTrue(filter.startMillis < filter.endMillis)
    }
}
