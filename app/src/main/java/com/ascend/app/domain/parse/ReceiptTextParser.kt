package com.ascend.app.domain.parse

import java.math.BigDecimal
import java.time.LocalDate

data class ReceiptGuess(
    val totalMinor: Long?,
    val date: LocalDate?,
    val merchant: String?,
    val confidence: Float,
)

/** Best-effort extraction from OCR lines (top to bottom). Missing fields stay null. */
object ReceiptTextParser {
    private const val TIER_HIGH = 0.9f
    private const val TIER_MEDIUM = 0.7f
    private const val TIER_FALLBACK = 0.2f

    private val HIGH_TOTAL = Regex(
        """GRAND\s*TOTAL|NET\s*AMOUNT|AMOUNT\s*PAYABLE|BILL\s*AMOUNT|NET\s*PAYABLE|TOTAL\s*PAYABLE|AMOUNT\s*DUE|TOTAL\s*AMOUNT|NET\s*TOTAL|TOTAL\s*DUE""",
    )
    private val PLAIN_TOTAL = Regex("""\bTOTAL\b""")
    private val IGNORED_LINE = Regex(
        """SUB\s*-?\s*TOTAL|\bTAX|\bGST|CGST|SGST|IGST|DISCOUNT|\bCHANGE\b|TENDER|SAVED|SAVINGS?|\bCASH\b|\bQTY\b|\bITEMS?\b|ROUND|\bCARD\b|\bUPI\b""",
    )
    private val INCLUSIVE_NOTE = Regex("""INCL(?:USIVE|\.)?\s*(?:OF\s*)?(?:ALL\s*)?(?:TAXES|TAX|GST)""")
    private val PARENTHESES = Regex("""\([^)]*\)""")
    private val MONEY_TOKEN = Regex("""(?<![\d.,])(\d+(?:,\d+)*(?:\.\d{1,2})?)(?![\d])""")
    private val STRICT_MONEY = Regex("""(?<![\d.,])(\d+(?:,\d+)*\.\d{2})(?!\d)""")
    private val AMOUNT_ONLY_LINE = Regex("""^(?:₹|RS\.?|INR)?\s*(\d+(?:,\d+)*(?:\.\d{1,2})?)\s*(?:/-)?$""")

    private val DATE_ISO = Regex("""(?<!\d)(\d{4})-(\d{2})-(\d{2})(?!\d)""")
    private val DATE_DMY = Regex("""(?<!\d)(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{4}|\d{2})(?!\d)""")
    private val DATE_NAMED = Regex(
        """(?<!\d)(\d{1,2})(?:st|nd|rd|th)?[\s\-/,.]+([A-Za-z]{3,9})[\s\-/,.]+(\d{4}|\d{2})(?!\d)""",
    )
    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    private val ADDRESS_WORD = Regex(
        """\b(?:road|rd|street|st|nagar|floor|sector|plot|near|opp|lane|colony|marg|highway|cross|block|phase|bldg|building)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val PINCODE = Regex("""\b\d{6}\b""")
    private val PHONE_LABEL = Regex("""\b(?:ph|tel|mob|phone|contact|call)\b""", RegexOption.IGNORE_CASE)
    private val GSTIN = Regex(
        """\b\d{2}[A-Z]{5}\d{4}[A-Z]\d[A-Z0-9]Z[A-Z0-9]\b|\b(?:gstin|gst\s*no|fssai|cin|pan)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val TITLE_LINE = Regex(
        """^(?:tax\s+|retail\s+|cash\s+)?(?:invoice|receipt|cash\s*memo|bill|welcome|original|duplicate)(?:\s+copy)?$""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(lines: List<String>): ReceiptGuess {
        val cleaned = lines.map { it.trim() }.filter { it.isNotEmpty() }
        val (total, totalConfidence) = findTotal(cleaned)
        val date = cleaned.firstNotNullOfOrNull(::findDate)
        val merchant = findMerchant(cleaned)

        val confidence = totalConfidence * 0.7f +
            (if (date != null) 0.15f else 0f) +
            (if (merchant != null) 0.15f else 0f)
        return ReceiptGuess(total, date, merchant, confidence)
    }

    private fun findTotal(lines: List<String>): Pair<Long?, Float> {
        data class Candidate(val tier: Float, val index: Int, val minor: Long)

        val candidates = mutableListOf<Candidate>()
        lines.forEachIndexed { index, line ->
            val upper = comparable(line)
            val tier = when {
                IGNORED_LINE.containsMatchIn(upper) -> return@forEachIndexed
                HIGH_TOTAL.containsMatchIn(upper) -> TIER_HIGH
                PLAIN_TOTAL.containsMatchIn(upper) -> TIER_MEDIUM
                else -> return@forEachIndexed
            }
            val raw = MONEY_TOKEN.findAll(line).lastOrNull()?.groupValues?.get(1)
                ?: lines.getOrNull(index + 1)?.let { AMOUNT_ONLY_LINE.find(it.uppercase())?.groupValues?.get(1) }
            toMinor(raw)?.takeIf { it > 0 }?.let { candidates += Candidate(tier, index, it) }
        }
        val best = candidates.maxWithOrNull(compareBy<Candidate> { it.tier }.thenBy { it.index })
        if (best != null) return best.minor to best.tier

        val largest = lines.asSequence()
            .filterNot { IGNORED_LINE.containsMatchIn(comparable(it)) || findDate(it) != null }
            .flatMap { STRICT_MONEY.findAll(it).map { m -> m.groupValues[1] } }
            .mapNotNull(::toMinor)
            .maxOrNull()
        return if (largest != null && largest > 0) largest to TIER_FALLBACK else null to 0f
    }

    private fun comparable(line: String): String =
        line.uppercase().replace(PARENTHESES, " ").replace(INCLUSIVE_NOTE, " ")

    private fun toMinor(raw: String?): Long? = raw?.let {
        runCatching { BigDecimal(it.replace(",", "")).movePointRight(2).toLong() }.getOrNull()
    }

    private fun findDate(line: String): LocalDate? {
        DATE_ISO.findAll(line).forEach { m ->
            date(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())?.let { return it }
        }
        DATE_DMY.findAll(line).forEach { m ->
            date(year(m.groupValues[3]), m.groupValues[2].toInt(), m.groupValues[1].toInt())?.let { return it }
        }
        DATE_NAMED.findAll(line).forEach { m ->
            val month = MONTHS.indexOf(m.groupValues[2].take(3).lowercase()) + 1
            if (month > 0) date(year(m.groupValues[3]), month, m.groupValues[1].toInt())?.let { return it }
        }
        return null
    }

    private fun year(raw: String): Int = raw.toInt().let { if (raw.length == 2) 2000 + it else it }

    private fun date(year: Int, month: Int, day: Int): LocalDate? =
        if (year !in 2000..2100) null else runCatching { LocalDate.of(year, month, day) }.getOrNull()

    private fun findMerchant(lines: List<String>): String? = lines.take(4).firstOrNull(::isMerchantLine)

    private fun isMerchantLine(line: String): Boolean {
        val letters = line.count(Char::isLetter)
        val digits = line.count(Char::isDigit)
        if (letters < 3 || letters <= digits) return false
        if (digits >= 10 || PHONE_LABEL.containsMatchIn(line) || GSTIN.containsMatchIn(line)) return false
        if (ADDRESS_WORD.containsMatchIn(line) || PINCODE.containsMatchIn(line)) return false
        if (line.count { it == ',' } >= 2) return false
        if (TITLE_LINE.matches(line) || findDate(line) != null) return false
        return true
    }
}
