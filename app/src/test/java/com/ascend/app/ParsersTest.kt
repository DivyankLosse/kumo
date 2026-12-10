package com.ascend.app

import com.ascend.app.domain.parse.BankSms
import com.ascend.app.domain.parse.CategoryGuesser
import com.ascend.app.domain.parse.QuickAdd
import com.ascend.app.domain.parse.QuickAddParser
import com.ascend.app.domain.parse.ReceiptTextParser
import com.ascend.app.domain.parse.SmsBankParser
import com.ascend.app.domain.parse.TxnDirection
import com.ascend.app.domain.parse.TxnDirection.CREDIT
import com.ascend.app.domain.parse.TxnDirection.DEBIT
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParsersTest {

    private data class SmsCase(
        val sender: String,
        val body: String,
        val amountMinor: Long,
        val direction: TxnDirection,
        val merchant: String?,
        val tail: String?,
        val balanceMinor: Long?,
        val reference: String?,
    )

    private val at = 1_768_000_000_000L

    private val smsCases = listOf(
        SmsCase(
            "AD-SBIUPI",
            "Dear UPI user A/C X1234 debited by 250.0 on date 05Jan26 trf to ANITA VERMA Refno 601234567890. If not u? call 1800111109. -SBI",
            25_000, DEBIT, "ANITA VERMA", "1234", null, "601234567890",
        ),
        SmsCase(
            "JD-SBIINB",
            "Dear Customer, your A/C XXXXX671234 has been credited by Rs.15,000.00 on 05/01/26 by transfer from RAHUL NAIR Ref No 701234567890. Avl Bal Rs.20,500.75 -SBI",
            1_500_000, CREDIT, "RAHUL NAIR", "1234", 2_050_075, "701234567890",
        ),
        SmsCase(
            "VM-SBICRD",
            "Rs.1,299.00 spent on your SBI Credit Card ending 4321 at AMAZON PAY INDIA on 05/01/26. Trxn. not done by you? Report at 1800111",
            129_900, DEBIT, "AMAZON PAY INDIA", "4321", null, null,
        ),
        SmsCase(
            "AD-HDFCBK",
            "Sent Rs.450.00 From HDFC Bank A/C *5678 To VPA swiggy@icici (UPI Ref No 601122334455) On 06/01/26. Not You? Call 18002586161 to block UPI",
            45_000, DEBIT, "swiggy@icici", "5678", null, "601122334455",
        ),
        SmsCase(
            "VM-HDFCBK",
            "Credit Alert! Rs.5,000.00 credited to HDFC Bank A/c XX5678 on 06-01-26 from VPA riya.k@okaxis (UPI 601122334466)",
            500_000, CREDIT, "riya.k@okaxis", "5678", null, "601122334466",
        ),
        SmsCase(
            "AD-HDFCBK",
            "Rs.2,340.00 spent on your HDFC Bank Credit Card XX9012 at BIG BAZAAR on 06-Jan-26 Avl Lmt Rs.50,000",
            234_000, DEBIT, "BIG BAZAAR", "9012", null, null,
        ),
        SmsCase(
            "AD-HDFCBK",
            "Rs.10,000.00 withdrawn from HDFC Bank A/c XX5678 at ATM on 07-01-26. Avl Bal Rs.35,200.50",
            1_000_000, DEBIT, "ATM", "5678", 3_520_050, null,
        ),
        SmsCase(
            "VM-ICICIB",
            "ICICI Bank Acct XX345 debited for Rs 1,500.00 on 07-Jan-26; DMART AVENUE credited. UPI:601199887766. Call 18002662 for dispute.",
            150_000, DEBIT, "DMART AVENUE", "345", null, "601199887766",
        ),
        SmsCase(
            "VM-ICICIB-S",
            "ICICI Bank Account XX345 is credited with Rs 8,000.00 on 08-Jan-26 by UPI-601133445566 from KARTIK S. Avl Bal Rs 12,345.00",
            800_000, CREDIT, "KARTIK S", "345", 1_234_500, "601133445566",
        ),
        SmsCase(
            "VM-ICICIB",
            "INR 899.00 spent using ICICI Bank Card XX7788 on 08-Jan-26 on NETFLIX. Avl Limit: INR 1,20,000.00.",
            89_900, DEBIT, "NETFLIX", "7788", null, null,
        ),
        SmsCase(
            "AX-AXISBK",
            "INR 640.00 debited A/c no. XX3366 08-01-26 14:22:10 UPI/P2M/601155667788/ZOMATO LTD. Avl Bal INR 9,880.00. Not you? Call 18004195959",
            64_000, DEBIT, "ZOMATO LTD", "3366", 988_000, "601155667788",
        ),
        SmsCase(
            "VK-AXISBK",
            "Spent Card no. XX4455 INR 1,100.00 08-01-26 18:45:00 PVR CINEMAS Avl Lmt INR 78,000.00 SMS BLOCK 4455 to 5676766 if not you",
            110_000, DEBIT, "PVR CINEMAS", "4455", null, null,
        ),
        SmsCase(
            "AD-AXISBK",
            "INR 25,000.00 credited to A/c no. XX3366 on 09-01-26 UPI/CR/601166778899/MEERA IYER/HDFC/-. Avl Bal INR 40,100.00",
            2_500_000, CREDIT, "MEERA IYER", "3366", 4_010_000, "601166778899",
        ),
        SmsCase(
            "VM-KOTAKB",
            "Sent Rs.120.00 from Kotak Bank AC X7788 to chai.point@ybl on 09-01-26.UPI Ref 601177889900. Not you? Call 1800 or SMS BLOCK",
            12_000, DEBIT, "chai.point@ybl", "7788", null, "601177889900",
        ),
        SmsCase(
            "AD-KOTAKB",
            "Received Rs.700.00 in your Kotak Bank AC X7788 from dev.p@okicici on 10-01-26.UPI Ref 601188990011.",
            70_000, CREDIT, "dev.p@okicici", "7788", null, "601188990011",
        ),
        SmsCase(
            "JM-PAYTMB",
            "Paid Rs.60 to Raju Tea Stall from Paytm Payments Bank a/c. UPI Ref No 601100112233. Bal Rs.440.50",
            6_000, DEBIT, "Raju Tea Stall", null, 44_050, "601100112233",
        ),
        SmsCase(
            "AD-HDFCBK",
            "Rs 250 paid to UBER INDIA via PhonePe UPI. Txn ID T2601101234567890. UPI Ref 601100223344. Bank: HDFC a/c ...3456",
            25_000, DEBIT, "UBER INDIA", "3456", null, "601100223344",
        ),
        SmsCase(
            "VM-PAYTMB",
            "Received Rs.1,500.00 in your Paytm Payments Bank a/c XX0099 from Sneha R. UPI Ref 601133224455. Bal Rs.3,000.00",
            150_000, CREDIT, "Sneha R", "0099", 300_000, "601133224455",
        ),
        SmsCase(
            "VM-SBIINB",
            "Your a/c no. XXXXXXXX5566 is credited by Rs.2000.00 on 10-01-26 CASH DEPOSIT. Avl Bal Rs.7,000.00",
            200_000, CREDIT, null, "5566", 700_000, null,
        ),
        SmsCase(
            "AD-SBIUPI",
            "Dear UPI user A/C X9911 debited by 75.5 on date 11Jan26 trf to Chaiwala Refno 601144556677",
            7_550, DEBIT, "Chaiwala", "9911", null, "601144556677",
        ),
        SmsCase(
            "AD-AXISBK",
            "Rs 55,000.00 credited to your A/c XX3366 on 11-01-26. Info: NEFT-ACME TECHNOLOGIES-SALARY JAN. Avl Bal Rs 90,000.00",
            5_500_000, CREDIT, "NEFT-ACME TECHNOLOGIES-SALARY JAN", "3366", 9_000_000, null,
        ),
        SmsCase(
            "VM-ICICIB",
            "Rs.320.00 debited from A/c XX345 on 12-01-26. Info: UPI/P2A/601155009911/ARJUN MEHTA. Avl Bal Rs.1,100.00",
            32_000, DEBIT, "ARJUN MEHTA", "345", 110_000, "601155009911",
        ),
        SmsCase(
            "AD-HDFCBK",
            "Update! INR 1,25,000.00 deposited in HDFC Bank A/c XX5678 on 12-01-26 for NEFT Cr-ACME LTD-Priya S-N0123. Avl bal INR 1,50,000.00",
            12_500_000, CREDIT, null, "5678", 15_000_000, null,
        ),
        SmsCase(
            "VM-ICICIB",
            "Dear Customer, refund of Rs 499.00 from MYNTRA credited to your A/c XX345 on 13-01-26. UPI Ref 601166110022",
            49_900, CREDIT, "MYNTRA", "345", null, "601166110022",
        ),
        SmsCase(
            "AD-HDFCBK",
            "₹1,999 debited from A/c XX5678 on 13-01-26 to VPA spotify@axl (UPI Ref 601177002233)",
            199_900, DEBIT, "spotify@axl", "5678", null, "601177002233",
        ),
        SmsCase(
            "VM-ICICIB",
            "INR500.00 spent on ICICI Bank Card XX7788 on 14-Jan-26 at SWIGGY.",
            50_000, DEBIT, "SWIGGY", "7788", null, null,
        ),
        SmsCase(
            "AD-IDFCFB",
            "Your A/C XX2020 is debited for Rs.349.00 on 15-01-26 towards HOTSTAR. Ref 601199334455 Avl Bal INR 4,000.00",
            34_900, DEBIT, "HOTSTAR", "2020", 400_000, "601199334455",
        ),
        SmsCase(
            "HDFCBK",
            "Rs.80.00 debited from a/c XX5678 on 16-01-26 to VPA chai@paytm (UPI Ref No 601100998877)",
            8_000, DEBIT, "chai@paytm", "5678", null, "601100998877",
        ),
    )

    @Test
    fun smsSamplesParseToExpectedFields() {
        assertTrue(smsCases.size >= 25)
        smsCases.forEachIndexed { i, c ->
            val label = "case #$i (${c.sender}): ${c.body}"
            val sms: BankSms = SmsBankParser.parse(c.sender, c.body, at) ?: error("null for $label")
            assertEquals(label, c.amountMinor, sms.amountMinor)
            assertEquals(label, c.direction, sms.direction)
            assertEquals(label, c.merchant, sms.merchant)
            assertEquals(label, c.tail, sms.accountTail)
            assertEquals(label, c.balanceMinor, sms.balanceMinor)
            assertEquals(label, c.reference, sms.reference)
            assertTrue(label, sms.dedupeKey.isNotBlank())
        }
    }

    private val smsNegatives = listOf(
        "AD-HDFCBK" to "123456 is the OTP for txn of Rs 500.00 at AMAZON. Do not share. -HDFC Bank",
        "VM-ICICIB" to "Pre-approved personal loan of Rs 5,00,000 for you! Apply now at icici.com/loan",
        "AD-HDFCBK" to "Convert your purchase of Rs 12,000 to EMI. Offer valid till 31 Jan. T&C apply",
        "AD-SBIINB" to "Update KYC within 7 days else your account may be blocked. Rs 500 penalty may be debited",
        "AD-HDFCBK" to "Rs 999.00 will be debited from your A/c XX5678 on 20-Jan-26 towards Netflix mandate",
        "VM-ICICIB" to "Your UPI txn of Rs 500.00 to x@ybl failed. Amount debited, if any, will be refunded in 3-5 days",
        "AD-AXISBK" to "Txn of INR 1,200.00 declined at AMAZON due to insufficient balance on card XX4455",
        "AD-SBIUPI" to "Txn reversed. Rs 250.00 debited earlier has been reversed to A/c X1234",
        "AX-AMAZON" to "Rs 500 debited from your Amazon Pay balance for order #123",
        "+919876543210" to "Rs 500 debited from a/c XX1234 trf to RAVI Refno 601234567890",
        "AD-HDFCBK" to "Your a/c XX5678 debited. Please check the app for details",
        "AD-HDFCBK" to "Total due Rs 5,000.00 on your HDFC Credit Card XX9012 is due on 25-Jan-26",
        "AD-SBIUPI" to "Ravi has requested Rs 500.00 from you on UPI. Approve in your app",
        "AD-SBIUPI" to "Your a/c XX1234 Avl Bal Rs 5,000.00 as on 15-Jan-26",
    )

    @Test
    fun nonTransactionSmsReturnNull() {
        assertTrue(smsNegatives.size >= 8)
        smsNegatives.forEach { (sender, body) ->
            assertNull("expected null: $sender / $body", SmsBankParser.parse(sender, body, at))
        }
    }

    @Test
    fun dedupeKeyCollapsesDuplicateDeliveries() {
        val body = "Sent Rs.450.00 From HDFC Bank A/C *5678 To VPA swiggy@icici (UPI Ref No 601122334455) On 06/01/26."
        val a = SmsBankParser.parse("AD-HDFCBK", body, at)!!
        val b = SmsBankParser.parse("VM-HDFCBN", body, at + 90_000)!!
        assertEquals(a.dedupeKey, b.dedupeKey)

        val other = SmsBankParser.parse("AD-HDFCBK", body.replace("450.00", "451.00"), at)!!
        assertNotEquals(a.dedupeKey, other.dedupeKey)
        val otherBank = SmsBankParser.parse("AD-ICICIB", body, at)!!
        assertNotEquals(a.dedupeKey, otherBank.dedupeKey)
    }

    @Test
    fun dedupeKeyWithoutReferenceUsesAccountAndMinuteBucket() {
        val body = "Rs.2,340.00 spent on your HDFC Bank Credit Card XX9012 at BIG BAZAAR on 06-Jan-26"
        val minuteStart = 1_768_000_020_000L
        assertEquals(0L, minuteStart % 60_000)
        val a = SmsBankParser.parse("AD-HDFCBK", body, minuteStart + 1_000)!!
        val sameMinute = SmsBankParser.parse("AD-HDFCBK", body, minuteStart + 50_000)!!
        val nextMinute = SmsBankParser.parse("AD-HDFCBK", body, minuteStart + 61_000)!!
        assertEquals(a.dedupeKey, sameMinute.dedupeKey)
        assertNotEquals(a.dedupeKey, nextMinute.dedupeKey)
    }

    private val quickAddCases: List<Pair<String, QuickAdd?>> = listOf(
        "chai 20" to QuickAdd.Expense(2_000, "chai"),
        "₹250 uber" to QuickAdd.Expense(25_000, "uber"),
        "uber 250" to QuickAdd.Expense(25_000, "uber"),
        "rent 12000" to QuickAdd.Expense(1_200_000, "rent"),
        "Rs. 1,200 groceries" to QuickAdd.Expense(120_000, "groceries"),
        "lunch 149.50" to QuickAdd.Expense(14_950, "lunch"),
        "spent 200 on movie" to QuickAdd.Expense(20_000, "movie"),
        "₹500" to QuickAdd.Expense(50_000, ""),
        "+30000 salary" to QuickAdd.Income(3_000_000, "salary"),
        "salary 30000 received" to QuickAdd.Income(3_000_000, "salary"),
        "got 500 from mom" to QuickAdd.Income(50_000, "mom"),
        "got coffee 50" to QuickAdd.Expense(5_000, "coffee"),
        "stipend 8000 credited" to QuickAdd.Income(800_000, "stipend"),
        "250ml water" to QuickAdd.Water(250),
        "1.5L" to QuickAdd.Water(1_500),
        "2 glasses" to QuickAdd.Water(500),
        "water 500 ml" to QuickAdd.Water(500),
        "45m study" to QuickAdd.FocusMinutes(45, "study"),
        "1h30m coding" to QuickAdd.FocusMinutes(90, "coding"),
        "focus 25" to QuickAdd.FocusMinutes(25, "focus"),
        "2h reading" to QuickAdd.FocusMinutes(120, "reading"),
        "45m gym" to QuickAdd.Workout(45, "gym"),
        "run 30 min" to QuickAdd.Workout(30, "run"),
        "" to null,
        "   " to null,
        "hello" to null,
        "chai" to null,
        "250" to null,
        "0 chai" to null,
        "2 chai 40" to null,
        "chai 20 uber 30" to null,
        "45m" to null,
        "45m cooking" to null,
        "250ml chai" to null,
        "chai 1.234" to null,
        "30k salary" to null,
    )

    @Test
    fun quickAddCases() {
        assertTrue(quickAddCases.size >= 15)
        quickAddCases.forEach { (input, expected) ->
            assertEquals("input: '$input'", expected, QuickAddParser.parse(input))
        }
    }

    private fun receipt(vararg lines: String) = ReceiptTextParser.parse(lines.toList())

    @Test
    fun receiptRestaurantPrefersGrandTotalOverSubtotalAndTax() {
        val guess = receipt(
            "SPICE GARDEN RESTAURANT", "12, MG Road, Bengaluru 560001", "GSTIN: 29ABCDE1234F1Z5",
            "Ph: 080-12345678", "Date: 05/01/2026", "Paneer Butter Masala 280.00", "Naan 2 80.00",
            "Sub Total 360.00", "CGST 2.5% 9.00", "SGST 2.5% 9.00", "GRAND TOTAL 378.00", "Thank you",
        )
        assertEquals(37_800L, guess.totalMinor)
        assertEquals(LocalDate.of(2026, 1, 5), guess.date)
        assertEquals("SPICE GARDEN RESTAURANT", guess.merchant)
        assertTrue(guess.confidence > 0.85f)
    }

    @Test
    fun receiptSupermarketIgnoresCashChangeAndSavings() {
        val guess = receipt(
            "DMART", "Avenue Supermarts Ltd", "Plot 5, Sector 9, Navi Mumbai", "TAX INVOICE", "Bill Date 12-01-26",
            "Rice 5kg 420.00", "TOTAL 1,245.50", "TOTAL SAVED 40.00", "CASH 1,300.00", "CHANGE 54.50",
        )
        assertEquals(124_550L, guess.totalMinor)
        assertEquals(LocalDate.of(2026, 1, 12), guess.date)
        assertEquals("DMART", guess.merchant)
    }

    @Test
    fun receiptNamedMonthDateAndNetAmount() {
        val guess = receipt("Cafe Brew House", "Date: 7 Jan 2026", "Cappuccino 180", "NET AMOUNT 180.00")
        assertEquals(18_000L, guess.totalMinor)
        assertEquals(LocalDate.of(2026, 1, 7), guess.date)
        assertEquals("Cafe Brew House", guess.merchant)
    }

    @Test
    fun receiptIsoDateAndAmountOnNextLine() {
        val guess = receipt("QuickMart", "2026-01-09 18:42", "Milk 56.00", "Bread 40.00", "AMOUNT PAYABLE", "96.00")
        assertEquals(9_600L, guess.totalMinor)
        assertEquals(LocalDate.of(2026, 1, 9), guess.date)
    }

    @Test
    fun receiptWithoutTotalLabelFallsBackToLargestNumberWithLowConfidence() {
        val guess = receipt("Ravi Stationery", "Pen 20.00", "Notebook 120.00", "Geometry box 85.50")
        assertEquals(12_000L, guess.totalMinor)
        assertNull(guess.date)
        assertEquals("Ravi Stationery", guess.merchant)
        assertTrue(guess.confidence < 0.5f)
    }

    @Test
    fun receiptWithNothingUsableYieldsNullsAndZeroConfidence() {
        val guess = receipt("GSTIN 29ABCDE1234F1Z5", "98765 43210", "---")
        assertNull(guess.totalMinor)
        assertNull(guess.date)
        assertNull(guess.merchant)
        assertEquals(0f, guess.confidence, 0f)
    }

    @Test
    fun receiptRupeeSymbolBillAmountAndDiscountIgnored() {
        val guess = receipt(
            "Apollo Pharmacy", "Bill No 4455", "Bill Date 15/01/2026", "DISCOUNT 100.00", "BILL AMOUNT ₹ 2,340.00",
        )
        assertEquals(234_000L, guess.totalMinor)
        assertEquals(LocalDate.of(2026, 1, 15), guess.date)
    }

    @Test
    fun receiptSubtotalGstAndQuantityLinesAreNotTotals() {
        val guess = receipt("Mobile Store", "SUBTOTAL 1000.00", "GST 180.00", "TOTAL QTY 3", "TOTAL 1180.00")
        assertEquals(118_000L, guess.totalMinor)
    }

    @Test
    fun receiptGrandTotalBeatsPlainTotal() {
        val guess = receipt("Shop One", "TOTAL 1000.00", "GST 180.00", "GRAND TOTAL 1180.00")
        assertEquals(118_000L, guess.totalMinor)
    }

    @Test
    fun receiptInvalidCalendarDateIsNull() {
        val guess = receipt("Shop Two", "Date: 31/02/2026", "TOTAL 50.00")
        assertNull(guess.date)
        assertEquals(5_000L, guess.totalMinor)
    }

    @Test
    fun receiptTwoDigitYearWithDashes() {
        assertEquals(LocalDate.of(2026, 3, 4), receipt("Shop Three", "04-03-26", "TOTAL 10.00").date)
    }

    private val categoryCases = listOf(
        "Zomato" to "Food", "swiggy order" to "Food", "Blue Tokai Cafe" to "Food", "chai" to "Food",
        "UBER INDIA" to "Transport", "ola cabs" to "Transport", "Rapido" to "Transport",
        "metro card" to "Transport", "IRCTC" to "Transport", "petrol" to "Transport", "fuel" to "Transport",
        "Blinkit" to "Groceries", "zepto" to "Groceries", "BigBasket" to "Groceries", "DMART AVENUE" to "Groceries",
        "swiggy instamart" to "Groceries",
        "Netflix" to "Subscriptions", "spotify" to "Subscriptions", "Prime" to "Subscriptions",
        "hotstar" to "Subscriptions", "youtube premium" to "Subscriptions", "iCloud" to "Subscriptions",
        "amazon prime" to "Subscriptions",
        "Amazon Pay" to "Shopping", "flipkart" to "Shopping", "Myntra" to "Shopping",
        "Airtel" to "Bills", "jio recharge" to "Bills", "electricity" to "Bills", "BESCOM" to "Bills", "wifi" to "Bills",
        "Apollo Pharmacy" to "Health", "1mg" to "Health", "city hospital" to "Health",
        "Udemy" to "Education", "coursera" to "Education", "college fees" to "Education", "book" to "Education",
        "BookMyShow" to "Entertainment", "PVR CINEMAS" to "Entertainment", "steam" to "Entertainment",
        "rent" to "Rent",
        "salary" to "Salary", "stipend" to "Stipend", "pocket money" to "Allowance", "interest" to "Other income",
        "xyz traders" to null, "cola" to null, "" to null, "   " to null,
    )

    @Test
    fun categoryGuesser() {
        categoryCases.forEach { (input, expected) ->
            assertEquals("input: '$input'", expected, CategoryGuesser.guess(input))
        }
    }

    @Test
    fun parsedQuickAddNotesFeedCategoryGuesser() {
        val expense = QuickAddParser.parse("zomato 320") as QuickAdd.Expense
        assertNotNull(CategoryGuesser.guess(expense.note))
        assertEquals("Food", CategoryGuesser.guess(expense.note))
    }

    @Test fun cardPaymentAndPurchasePromosAreNotTransactions() {
        assertNull(SmsBankParser.parse("HDFCBK", "Payment of Rs 5,000.00 received towards your Credit Card ending 1234. Thank you.", 0L))
        assertNull(SmsBankParser.parse("AXISBK", "Earn 5X points on purchase of Rs 1000 or more with your Axis card this weekend.", 0L))
    }
}
