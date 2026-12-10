package com.ascend.app.domain

import com.ascend.app.data.local.MoneyCategoryEntity
import com.ascend.app.data.local.MoneySource
import com.ascend.app.data.local.MoneyStatus
import com.ascend.app.data.local.MoneyTransactionEntity
import com.ascend.app.data.local.MoneyType
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/** INR formatting and parsing. All amounts are Long paise. */
object Inr {
    fun format(minor: Long): String {
        val rupees = (minor / 100).toString().removePrefix("-")
        val paise = Math.abs(minor % 100).toInt()
        val sign = if (minor < 0) "-" else ""
        val fraction = if (paise == 0) "" else ".%02d".format(paise)
        return "$sign₹${group(rupees)}$fraction"
    }

    /** Indian grouping: last three digits, then pairs (1,00,000). */
    private fun group(digits: String): String {
        if (digits.length <= 3) return digits
        val head = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        return "$head,${digits.takeLast(3)}"
    }

    private val plainNumber = Regex("""\d+(\.\d+)?|\.\d+""")

    /** Accepts "1,234.5", "₹ 250", "250.75", "1.2k", "2l" (lakh), "1cr"; null when invalid or not representable in whole paise. */
    fun parse(text: String): Long? {
        var s = text.trim().lowercase().removePrefix("₹").removePrefix("rs.").removePrefix("rs").removePrefix("inr")
        s = s.replace(",", "").replace(" ", "")
        val multiplier = when {
            s.endsWith("cr") -> 10_000_000L.also { s = s.dropLast(2) }
            s.endsWith("k") -> 1_000L.also { s = s.dropLast(1) }
            s.endsWith("l") -> 100_000L.also { s = s.dropLast(1) }
            else -> 1L
        }
        if (!plainNumber.matches(s)) return null
        val paise = BigDecimal(s).multiply(BigDecimal(multiplier)).multiply(BigDecimal(100)).stripTrailingZeros()
        if (paise.scale() > 0) return null
        return runCatching { paise.longValueExact() }.getOrNull()
    }

    /** Plain decimal with two places for CSV export, e.g. "1234.50". */
    fun plain(minor: Long): String {
        val sign = if (minor < 0) "-" else ""
        return "%s%d.%02d".format(sign, Math.abs(minor / 100), Math.abs(minor % 100))
    }
}

/** Decides which recurring items post this month; kept pure so the repository stays idempotent. */
object RecurringRules {
    fun monthKey(date: LocalDate): String = YearMonth.from(date).toString()

    fun isDue(active: Boolean, dayOfMonth: Int, lastPostedMonth: String?, today: LocalDate): Boolean =
        active && dayOfMonth <= today.dayOfMonth && lastPostedMonth != monthKey(today)
}

data class CategoryPace(
    val categoryId: Long,
    val name: String,
    val limitMinor: Long,
    val spentMinor: Long,
    val projectedMinor: Long,
    val overPace: Boolean,
    val projectedOvershootMinor: Long,
)

data class MonthInsights(
    val totalSpentMinor: Long,
    val totalIncomeMinor: Long,
    /** Keyed by categoryId; null key collects uncategorised spend. */
    val spentByCategory: Map<Long?, Long>,
    val pace: List<CategoryPace>,
    val totalLimitMinor: Long,
    /** Sum of limits minus spend in those limited categories; may be negative. 0 when no limits are set. */
    val leftMinor: Long,
    val recurringSpentMinor: Long,
    /** 0.0..1.0; 0 when nothing was spent. */
    val recurringShare: Double,
    /** Running total of spend for day 1..daysElapsed; empty for a month that has not started. */
    val dailyCumulativeMinor: List<Long>,
)

object BudgetInsights {
    /** Only confirmed transactions dated inside the month are counted. */
    fun month(
        transactions: List<MoneyTransactionEntity>,
        categories: List<MoneyCategoryEntity>,
        today: Long,
        monthStart: Long,
        daysInMonth: Int,
    ): MonthInsights {
        val monthEnd = monthStart + daysInMonth - 1
        val inMonth = transactions.filter { it.status == MoneyStatus.CONFIRMED && it.date in monthStart..monthEnd }
        val expenses = inMonth.filter { it.type == MoneyType.EXPENSE }
        val totalSpent = expenses.sumOf { it.amountMinor }
        val totalIncome = inMonth.filter { it.type == MoneyType.INCOME }.sumOf { it.amountMinor }
        val byCategory = expenses.groupBy { it.categoryId }.mapValues { (_, rows) -> rows.sumOf { it.amountMinor } }

        val daysElapsed = (today - monthStart + 1).coerceIn(0, daysInMonth.toLong()).toInt()
        val pace = categories
            .filter { it.kind == MoneyType.EXPENSE && !it.archived && (it.monthlyLimitMinor ?: 0) > 0 }
            .map { category ->
                val limit = category.monthlyLimitMinor!!
                val spent = byCategory[category.id] ?: 0L
                val projected = if (daysElapsed == 0) spent else (spent * daysInMonth + daysElapsed / 2) / daysElapsed
                val over = projected > limit
                CategoryPace(category.id, category.name, limit, spent, projected, over, if (over) projected - limit else 0L)
            }
        val recurring = expenses.filter { it.source == MoneySource.RECURRING }.sumOf { it.amountMinor }

        val perDay = LongArray(daysElapsed)
        expenses.forEach { if (it.date - monthStart < daysElapsed) perDay[(it.date - monthStart).toInt()] += it.amountMinor }
        var running = 0L
        val cumulative = perDay.map { running += it; running }

        return MonthInsights(
            totalSpentMinor = totalSpent,
            totalIncomeMinor = totalIncome,
            spentByCategory = byCategory,
            pace = pace,
            totalLimitMinor = pace.sumOf { it.limitMinor },
            leftMinor = pace.sumOf { it.limitMinor - it.spentMinor },
            recurringSpentMinor = recurring,
            recurringShare = if (totalSpent == 0L) 0.0 else recurring.toDouble() / totalSpent,
            dailyCumulativeMinor = cumulative,
        )
    }
}
