package com.ascend.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Money is always Long paise (minor units); dates are epoch days like the rest of the schema. */

object MoneyType {
    const val EXPENSE = "EXPENSE"
    const val INCOME = "INCOME"
}

object MoneySource {
    const val MANUAL = "MANUAL"
    const val SMS = "SMS"
    const val RECEIPT = "RECEIPT"
    const val RECURRING = "RECURRING"
}

object MoneyStatus {
    const val CONFIRMED = "CONFIRMED"
    const val PENDING = "PENDING"
    /** Dismissed from review; kept so its dedupeKey stops the same SMS being queued again. */
    const val IGNORED = "IGNORED"
}

@Serializable
@Entity(tableName = "money_categories")
data class MoneyCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val kind: String = MoneyType.EXPENSE,
    val monthlyLimitMinor: Long? = null,
    val archived: Boolean = false,
    val order: Int = 0,
)

@Serializable
@Entity(
    tableName = "money_transactions",
    foreignKeys = [ForeignKey(MoneyCategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("date"), Index("categoryId"), Index("dedupeKey", unique = true)],
)
data class MoneyTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val amountMinor: Long,
    val type: String = MoneyType.EXPENSE,
    val categoryId: Long? = null,
    val note: String = "",
    val merchant: String? = null,
    val source: String = MoneySource.MANUAL,
    val status: String = MoneyStatus.CONFIRMED,
    val dedupeKey: String? = null,
    val recurringId: Long? = null,
    val createdAt: Long = 0,
)

@Serializable
@Entity(
    tableName = "recurring_items",
    foreignKeys = [ForeignKey(MoneyCategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("categoryId")],
)
data class RecurringItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val type: String = MoneyType.EXPENSE,
    val categoryId: Long? = null,
    /** 1..28 so every month has the day. */
    val dayOfMonth: Int,
    val active: Boolean = true,
    /** "2027-03"; null until first posted. */
    val lastPostedMonth: String? = null,
)

@Serializable
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetMinor: Long,
    val savedMinor: Long = 0,
    val deadline: Long? = null,
    val createdAt: Long = 0,
)

@Serializable
@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Serializable
@Entity(
    tableName = "split_entries",
    foreignKeys = [
        ForeignKey(PersonEntity::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(MoneyTransactionEntity::class, ["id"], ["transactionId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("personId"), Index("transactionId")],
)
data class SplitEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    /** Signed: positive means they owe me, negative means I owe them. */
    val amountMinor: Long,
    val note: String = "",
    val date: Long,
    val settled: Boolean = false,
    val transactionId: Long? = null,
)
