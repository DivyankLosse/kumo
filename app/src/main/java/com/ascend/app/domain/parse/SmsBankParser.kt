package com.ascend.app.domain.parse

import java.math.BigDecimal
import java.security.MessageDigest

enum class TxnDirection { DEBIT, CREDIT }

data class BankSms(
    val amountMinor: Long,
    val direction: TxnDirection,
    val merchant: String?,
    val accountTail: String?,
    val balanceMinor: Long?,
    val reference: String?,
    val dedupeKey: String,
)

/**
 * Parses Indian bank / UPI transaction SMS. Returns null whenever the message is not clearly a
 * completed transaction from a bank sender; it never guesses.
 */
object SmsBankParser {

    private val BANK_PREFIXES = listOf(
        "HDFC" to "HDFC", "ICICI" to "ICICI", "SBI" to "SBI", "ATMSBI" to "SBI", "CBSSBI" to "SBI",
        "AXIS" to "AXIS", "KOTAK" to "KOTAK", "PAYTM" to "PAYTM", "PYTM" to "PAYTM",
        "PHONEPE" to "PHONEPE", "PNB" to "PNB", "BOI" to "BOI", "BOB" to "BOB", "CANBNK" to "CANARA",
        "UNIONB" to "UNION", "IDFC" to "IDFC", "YESB" to "YES", "YESBNK" to "YES", "INDUS" to "INDUSIND",
        "IDBI" to "IDBI", "FEDBNK" to "FEDERAL", "RBL" to "RBL", "AUBANK" to "AU", "SCBANK" to "SC",
        "CITI" to "CITI", "AMEX" to "AMEX", "JKBANK" to "JK", "IOBCHN" to "IOB", "INDBNK" to "INDIAN",
        "KVBANK" to "KVB", "TMBANK" to "TMB",
    )

    private val REJECT = Regex(
        """\breceived towards\b.*\bcard\b|\bon (?:every )?purchase of\b|\botp\b|one[- ]time password|verification code|\bwill be (?:debited|credited|deducted|charged)\b|""" +
            """\bto be (?:debited|deducted)\b|\bkyc\b|\bpre-?approved\b|\boffers?\b|\bapply (?:now|for|today)\b|""" +
            """\beligible\b|\bcongratulations\b|\bfailed\b|\bdeclined\b|\bunsuccessful\b|\brevers(?:ed|al)\b|""" +
            """\binsufficient\b|\bnot (?:processed|successful|completed)\b|\bcould not\b|""" +
            """\b(?:has|have) requested\b|\bcollect request\b|\bis due\b|\bdue (?:on|by|date)\b|""" +
            """\b(?:minimum|total) (?:amount )?due\b|\bstatement\b|\bconvert\b.*\bemi\b""",
    )

    private val DEBIT_VERB = Regex("""\b(?:debited|spent|sent|paid|withdrawn|purchase|deducted)\b""")
    private val CREDIT_VERB = Regex("""\b(?:credited|received|deposited)\b""")

    private const val NUM = """\d+(?:,\d+)*(?:\.\d+)?"""
    private val CURRENCY_AMOUNT = Regex("""(?<![a-z])(?:rs\.?|inr|₹)\s*($NUM)""")
    private val VERB_AMOUNT = Regex("""\b(?:debited|credited)\s+(?:by|with|for|of)\s+($NUM)""")
    private val BALANCE = Regex(
        """(?:\b(?:avl|avail(?:able)?)\.?\s*)?\bbal(?:ance)?\b\s*(?:is|:|-)?\s*(?:rs\.?|inr|₹)?\s*($NUM)""",
    )
    private val NON_TXN_AMOUNT_CONTEXT = Regex("""(?:bal(?:ance)?|lmt|limit|avl|available)(?:\s*(?:is|of))?[^a-z]*$""")

    private val ACCOUNT_TAIL = Regex(
        """(?<![a-z])(?:a/?c|acct?|account|card)\b(?:\s*(?:no\.?|number|ending(?:\s+with)?))?\s*[:\-]?\s*[x*.]*\s*(\d{3,})""",
    )

    private val UPI_PATH = Regex("""upi/[a-z0-9]*/(\d{9,})/([^/\n]+?)(?=/|\.\s|\s+(?:avl|bal|not)\b|$)""", RegexOption.IGNORE_CASE)
    private val REFERENCE = Regex(
        """(?:upi\s*ref(?:\s*(?:no|number|id))?|ref(?:\s*(?:no|number|id))?|refno|rrn|utr|txn\s*(?:id|no)|imps|upi)""" +
            """\.?\s*[:\-#]?\s*(?:no\.?\s*)?(\d{6,22})""",
    )

    private val VPA = Regex("""(?:vpa|to|from)\s+(?:vpa\s+)?([a-z0-9._-]{2,}@[a-z0-9]{2,})""")
    private val TRF_TO = Regex("""trf to\s+([a-z][a-z0-9 &'_-]*?)(?=\s+(?:ref|refno|upi|on|if|not|avl|bal)\b|\s-|[.,;(]|$)""")
    private val INFO = Regex("""info:\s*([^\n]+?)(?=\s+(?:avl|bal)\b|\.\s|$)""")
    private val SEMICOLON_PAYEE = Regex(""";\s*([a-z][a-z0-9 &'._-]*?)\s+credited""")
    private val AT_MERCHANT = Regex("""\bat\s+([a-z][a-z0-9 &'._-]*?)(?=\s+on\b|\s+(?:avl|bal|limit)\b|\.(?:\s|$)|[,;]|$)""")
    private val ON_MERCHANT = Regex("""(?<=\d)\s+on\s+([a-z][a-z0-9 &'_-]*?)(?=[.,;]|\s+(?:avl|bal|limit)\b|$)""")
    private val AXIS_CARD_MERCHANT = Regex("""\d{2}:\d{2}(?::\d{2})?\s+([a-z][a-z0-9 &'._-]*?)(?=\s+(?:avl|bal|sms)\b|[.,;]|$)""")
    private val TO_MERCHANT = Regex(
        """\b(?:to|towards)\s+([a-z][a-z0-9 &'_-]*?)(?=\s+(?:on|from|via|using|ref|refno|upi|avl|bal|info|at|ending|credited|debited|to|is|has)\b|[.,;(]|\s-|$)""",
    )
    private val FROM_MERCHANT = Regex(
        """\bfrom\s+([a-z][a-z0-9 &'_-]*?)(?=\s+(?:on|via|using|ref|refno|upi|avl|bal|info|at|ending|credited|debited|to|is|has)\b|[.,;(]|\s-|$)""",
    )
    private val NOT_A_PAYEE = Regex("""\b(?:a/c|ac|account|card|bank|your|you)\b""")

    fun parse(sender: String, body: String, receivedAtMs: Long): BankSms? {
        val bank = bankCode(sender) ?: return null
        val text = body.replace(Regex("""\s+"""), " ").trim()
        val lc = text.lowercase()
        if (REJECT.containsMatchIn(lc)) return null

        val direction = direction(lc) ?: return null
        val amountMinor = transactionAmount(lc) ?: return null
        if (amountMinor <= 0) return null

        val balance = BALANCE.find(lc)?.groupValues?.get(1)?.let(::toMinor)
        val tail = ACCOUNT_TAIL.find(lc)?.groupValues?.get(1)?.takeLast(4)
        val reference = UPI_PATH.find(lc)?.groupValues?.get(1)
            ?: REFERENCE.find(lc)?.groupValues?.get(1)
        val merchant = merchant(text, lc, direction)

        val dedupeSeed = "$bank|$amountMinor|$direction|" +
            (reference ?: "${tail.orEmpty()}@${receivedAtMs / 60_000}")
        return BankSms(amountMinor, direction, merchant, tail, balance, reference, sha256(dedupeSeed).take(32))
    }

    private fun bankCode(sender: String): String? {
        var parts = sender.trim().uppercase().split('-')
        if (parts.size > 1 && parts.first().length == 2) parts = parts.drop(1)
        if (parts.size > 1 && parts.last().length == 1) parts = parts.dropLast(1)
        val code = parts.joinToString("")
        if (code.length < 3 || !code.all { it.isLetterOrDigit() } || code.all { it.isDigit() }) return null
        BANK_PREFIXES.firstOrNull { code.startsWith(it.first) }?.let { return it.second }
        return if (code.length >= 5 && (code.endsWith("BK") || code.endsWith("BNK") || code.endsWith("BANK"))) code else null
    }

    private fun direction(lc: String): TxnDirection? {
        val debit = DEBIT_VERB.find(lc)?.range?.first
        val credit = CREDIT_VERB.find(lc)?.range?.first
        return when {
            debit == null && credit == null -> null
            credit == null || (debit != null && debit < credit) -> TxnDirection.DEBIT
            else -> TxnDirection.CREDIT
        }
    }

    private fun transactionAmount(lc: String): Long? {
        CURRENCY_AMOUNT.findAll(lc).forEach { match ->
            val before = lc.substring(0, match.range.first).takeLast(30)
            if (!NON_TXN_AMOUNT_CONTEXT.containsMatchIn(before)) return toMinor(match.groupValues[1])
        }
        return VERB_AMOUNT.find(lc)?.groupValues?.get(1)?.let(::toMinor)
    }

    private fun toMinor(raw: String): Long? = runCatching {
        BigDecimal(raw.replace(",", "")).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
    }.getOrNull()

    // Regexes run on lowercase text for matching; the merchant is sliced from the original by range.
    private fun merchant(text: String, lc: String, direction: TxnDirection): String? {
        UPI_PATH.find(text)?.let { cleanName(it.groupValues[2])?.let { name -> return name } }
        INFO.find(lc)?.let { match -> cleanName(text.slice(match.groups[1]!!.range))?.let { return it } }
        VPA.find(lc)?.let { return it.groupValues[1] }
        TRF_TO.find(lc)?.let { match -> cleanName(text.slice(match.groups[1]!!.range))?.let { return it } }

        val ordered = when (direction) {
            TxnDirection.DEBIT -> listOf(SEMICOLON_PAYEE, AT_MERCHANT, ON_MERCHANT, AXIS_CARD_MERCHANT, TO_MERCHANT)
            TxnDirection.CREDIT -> listOf(FROM_MERCHANT)
        }
        for (regex in ordered) {
            for (match in regex.findAll(lc)) {
                val name = cleanName(text.slice(match.groups[1]!!.range)) ?: continue
                if (NOT_A_PAYEE.containsMatchIn(name.lowercase())) continue
                return name
            }
        }
        return null
    }

    private fun cleanName(raw: String): String? {
        val name = raw.trim().trimEnd('.', ',', ';', ':', '-', '/', ' ').replace(Regex("""\s+"""), " ")
        return name.takeIf { it.length in 2..60 && it.any(Char::isLetter) }
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
}
