package com.ascend.app

import com.ascend.app.data.backup.BackupBundle
import com.ascend.app.data.backup.TABLES_CHILD_FIRST
import com.ascend.app.data.local.MoneyCategoryEntity
import com.ascend.app.data.local.MoneySource
import com.ascend.app.data.local.MoneyStatus
import com.ascend.app.data.local.MoneyTransactionEntity
import com.ascend.app.data.local.MoneyType
import com.ascend.app.domain.BudgetInsights
import com.ascend.app.domain.Inr
import com.ascend.app.domain.RecurringRules
import com.ascend.app.domain.SeedData
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class InrTest {
    @Test fun formatsIndianGrouping() {
        assertEquals("₹0", Inr.format(0))
        assertEquals("₹5", Inr.format(500))
        assertEquals("₹999", Inr.format(99_900))
        assertEquals("₹1,000", Inr.format(100_000))
        assertEquals("₹1,00,000", Inr.format(10_000_000))
        assertEquals("₹1,00,00,000", Inr.format(1_000_000_000))
        assertEquals("₹1,234.50", Inr.format(123_450))
        assertEquals("₹0.05", Inr.format(5))
        assertEquals("-₹1,234.50", Inr.format(-123_450))
        assertEquals("-₹0.50", Inr.format(-50))
    }

    @Test fun parsesCommonInputs() {
        assertEquals(123_450L, Inr.parse("1,234.5"))
        assertEquals(25_000L, Inr.parse("₹ 250"))
        assertEquals(25_075L, Inr.parse("250.75"))
        assertEquals(120_000L, Inr.parse("1.2k"))
        assertEquals(10_000_000L, Inr.parse("1l"))
        assertEquals(1_000_000_000L, Inr.parse("1cr"))
        assertEquals(50L, Inr.parse(".5"))
    }

    @Test fun rejectsInvalidInput() {
        listOf("", "abc", "-5", "1.2.3", "250.755", "₹", "k", "1e5", "99999999999999999999").forEach {
            assertNull("'$it'", Inr.parse(it))
        }
    }

    @Test fun plainDecimalForCsv() {
        assertEquals("1234.50", Inr.plain(123_450))
        assertEquals("0.05", Inr.plain(5))
        assertEquals("-12.00", Inr.plain(-1200))
    }
}

class BudgetInsightsTest {
    private val monthStart = LocalDate.of(2027, 3, 1).toEpochDay()
    private val today = monthStart + 9 // day 10 of 31

    private fun tx(day: Int, amount: Long, category: Long? = 1, type: String = MoneyType.EXPENSE, source: String = MoneySource.MANUAL, status: String = MoneyStatus.CONFIRMED) =
        MoneyTransactionEntity(date = monthStart + day - 1, amountMinor = amount, type = type, categoryId = category, source = source, status = status)

    private val food = MoneyCategoryEntity(id = 1, name = "Food", iconKey = "food", monthlyLimitMinor = 300_000)
    private val transport = MoneyCategoryEntity(id = 2, name = "Transport", iconKey = "transport", monthlyLimitMinor = 100_000)
    private val other = MoneyCategoryEntity(id = 3, name = "Other", iconKey = "other")

    @Test fun paceProjectsMonthEndSpend() {
        val rows = listOf(tx(1, 100_000), tx(5, 100_000), tx(10, 50_000, category = 2), tx(3, 500_000, category = null, type = MoneyType.INCOME))
        val r = BudgetInsights.month(rows, listOf(food, transport, other), today, monthStart, 31)
        assertEquals(250_000, r.totalSpentMinor)
        assertEquals(500_000, r.totalIncomeMinor)
        assertEquals(200_000L, r.spentByCategory[1L])
        val foodPace = r.pace.single { it.categoryId == 1L }
        assertEquals(620_000, foodPace.projectedMinor) // 200000 / 10 * 31
        assertTrue(foodPace.overPace)
        assertEquals(320_000, foodPace.projectedOvershootMinor)
        val transportPace = r.pace.single { it.categoryId == 2L }
        assertEquals(155_000, transportPace.projectedMinor)
        assertTrue(transportPace.overPace)
        assertEquals(400_000, r.totalLimitMinor)
        assertEquals(400_000 - 250_000, r.leftMinor)
    }

    @Test fun underPaceHasNoOvershoot() {
        val r = BudgetInsights.month(listOf(tx(2, 50_000)), listOf(food), today, monthStart, 31)
        val p = r.pace.single()
        assertFalse(p.overPace)
        assertEquals(0, p.projectedOvershootMinor)
    }

    @Test fun categoryWithoutLimitGetsNoPaceClaim() {
        val r = BudgetInsights.month(listOf(tx(1, 900_000, category = 3)), listOf(other), today, monthStart, 31)
        assertTrue(r.pace.isEmpty())
        assertEquals(0, r.totalLimitMinor)
        assertEquals(0, r.leftMinor)
        assertEquals(900_000, r.totalSpentMinor)
    }

    @Test fun emptyMonthIsZeros() {
        val r = BudgetInsights.month(emptyList(), listOf(food, other), today, monthStart, 31)
        assertEquals(0, r.totalSpentMinor)
        assertEquals(0, r.totalIncomeMinor)
        assertEquals(0.0, r.recurringShare, 0.0)
        assertEquals(0, r.pace.single().projectedMinor)
        assertEquals(300_000, r.leftMinor)
        assertEquals(List(10) { 0L }, r.dailyCumulativeMinor)
    }

    @Test fun recurringShareAndCumulativeSeries() {
        val rows = listOf(
            tx(1, 30_000, source = MoneySource.RECURRING),
            tx(1, 10_000),
            tx(3, 60_000),
            tx(4, 99_999, status = MoneyStatus.PENDING),
            tx(40, 99_999),
        )
        val r = BudgetInsights.month(rows, listOf(food), today, monthStart, 31)
        assertEquals(100_000, r.totalSpentMinor)
        assertEquals(0.3, r.recurringShare, 1e-9)
        assertEquals(10, r.dailyCumulativeMinor.size)
        assertEquals(40_000L, r.dailyCumulativeMinor[0])
        assertEquals(40_000L, r.dailyCumulativeMinor[1])
        assertEquals(100_000L, r.dailyCumulativeMinor[2])
        assertEquals(100_000L, r.dailyCumulativeMinor.last())
    }

    @Test fun pastMonthUsesFullLengthAndFutureMonthHasNoSeries() {
        val past = BudgetInsights.month(listOf(tx(2, 100_000)), listOf(food), monthStart + 100, monthStart, 31)
        assertEquals(31, past.dailyCumulativeMinor.size)
        assertEquals(100_000, past.pace.single().projectedMinor)
        val future = BudgetInsights.month(emptyList(), listOf(food), monthStart - 5, monthStart, 31)
        assertTrue(future.dailyCumulativeMinor.isEmpty())
        assertFalse(future.pace.single().overPace)
    }
}

class RecurringRulesTest {
    private val mar15 = LocalDate.of(2027, 3, 15)

    @Test fun dueOnOrAfterDayWhenNotPostedThisMonth() {
        assertTrue(RecurringRules.isDue(true, 15, null, mar15))
        assertTrue(RecurringRules.isDue(true, 1, "2027-02", mar15))
    }

    @Test fun notDueBeforeDayOrAlreadyPostedOrInactive() {
        assertFalse(RecurringRules.isDue(true, 16, null, mar15))
        assertFalse(RecurringRules.isDue(true, 5, "2027-03", mar15))
        assertFalse(RecurringRules.isDue(false, 5, null, mar15))
    }

    @Test fun monthKeyIsZeroPadded() {
        assertEquals("2027-03", RecurringRules.monthKey(mar15))
        assertEquals("2027-12", RecurringRules.monthKey(LocalDate.of(2027, 12, 31)))
    }
}

class SeedMoneyTest {
    @Test fun defaultCategoriesHaveNoLimitsAndBothKinds() {
        val seeds = SeedData.moneyCategories()
        assertEquals(15, seeds.size)
        assertTrue(seeds.all { it.monthlyLimitMinor == null && it.iconKey.isNotBlank() })
        assertEquals(11, seeds.count { it.kind == MoneyType.EXPENSE })
        assertEquals(4, seeds.count { it.kind == MoneyType.INCOME })
    }
}

class BackupCoverageTest {
    // @Database has binary retention, so the entity list is read from the declaring source file.
    private val entityClasses: List<Class<*>> = run {
        val source = File("src/main/java/com/ascend/app/data/local/AscendDatabase.kt").readText()
        val declaration = source.substringAfter("entities = [").substringBefore("]")
        Regex("""(\w+)::class""").findAll(declaration).map { Class.forName("com.ascend.app.data.local." + it.groupValues[1]) }.toList()
            .also { assertTrue("entity list not found", it.size > 40) }
    }

    @Test fun everyDatabaseEntityHasABundleField() {
        val bundleElementTypes = BackupBundle::class.java.declaredFields
            .filter { List::class.java.isAssignableFrom(it.type) }
            .mapNotNull { (it.genericType as? java.lang.reflect.ParameterizedType)?.actualTypeArguments?.firstOrNull() as? Class<*> }
            .toSet()
        val missing = entityClasses.filter { it !in bundleElementTypes }.map { it.simpleName }
        assertTrue("Entities missing from BackupBundle: $missing", missing.isEmpty())
    }

    @Test fun everyEntityTableIsClearedOnRestore() {
        val schema = File("schemas/com.ascend.app.data.local.AscendDatabase/${com.ascend.app.data.local.AscendDatabase.VERSION}.json").readText()
        val tables = Regex(""""tableName": "(\w+)",\s*"createSql"""").findAll(schema).map { it.groupValues[1] }.toList()
        assertEquals(entityClasses.size, tables.size)
        val missing = tables.filter { it !in TABLES_CHILD_FIRST }
        assertTrue("Tables missing from TABLES_CHILD_FIRST: $missing", missing.isEmpty())
        assertEquals(tables.size, TABLES_CHILD_FIRST.size)
    }

    @Test fun oldBackupWithoutMoneyFieldsStillDecodes() {
        val json = Json { ignoreUnknownKeys = true }
        val bundle = json.decodeFromString(BackupBundle.serializer(), """{"schemaVersion":2,"exportedAt":1}""")
        assertTrue(bundle.moneyTransactions.isEmpty() && bundle.splitEntries.isEmpty())
    }
}
