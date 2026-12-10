package com.ascend.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class PersonBalance(val personId: Long, val name: String, val netMinor: Long)

@Dao
interface MoneyDao {
    @Query("SELECT * FROM money_transactions WHERE status = 'CONFIRMED' AND date BETWEEN :fromDay AND :toDay ORDER BY date DESC, id DESC")
    fun observeConfirmedBetween(fromDay: Long, toDay: Long): Flow<List<MoneyTransactionEntity>>

    @Query("SELECT * FROM money_transactions WHERE status = 'PENDING' ORDER BY date DESC, id DESC")
    fun observePending(): Flow<List<MoneyTransactionEntity>>

    @Query("SELECT * FROM money_categories ORDER BY `order`, id")
    fun observeCategories(): Flow<List<MoneyCategoryEntity>>

    @Query("SELECT COUNT(*) FROM money_categories")
    suspend fun categoryCount(): Int

    @Query("SELECT * FROM recurring_items ORDER BY dayOfMonth, id")
    fun observeRecurring(): Flow<List<RecurringItemEntity>>

    @Query("SELECT * FROM recurring_items WHERE active = 1")
    suspend fun activeRecurring(): List<RecurringItemEntity>

    @Query("SELECT * FROM savings_goals ORDER BY createdAt, id")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM people WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findPerson(name: String): PersonEntity?

    @Query("SELECT * FROM people ORDER BY name")
    fun observePeople(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM split_entries ORDER BY date DESC, id DESC")
    fun observeSplits(): Flow<List<SplitEntryEntity>>

    @Query(
        "SELECT p.id AS personId, p.name AS name, COALESCE(SUM(CASE WHEN s.settled = 0 THEN s.amountMinor ELSE 0 END), 0) AS netMinor " +
            "FROM people p LEFT JOIN split_entries s ON s.personId = p.id GROUP BY p.id ORDER BY p.name",
    )
    fun observePersonBalances(): Flow<List<PersonBalance>>

    @Upsert suspend fun upsertCategory(row: MoneyCategoryEntity): Long
    @Upsert suspend fun upsertCategories(rows: List<MoneyCategoryEntity>)
    @Upsert suspend fun upsertTransaction(row: MoneyTransactionEntity): Long
    @Upsert suspend fun upsertRecurring(row: RecurringItemEntity): Long
    @Upsert suspend fun upsertGoal(row: SavingsGoalEntity): Long
    @Upsert suspend fun upsertPerson(row: PersonEntity): Long
    @Upsert suspend fun upsertSplit(row: SplitEntryEntity): Long

    /** Returns -1 when the dedupeKey already exists, so the same SMS is never logged twice. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertTransactionIgnoringDuplicate(row: MoneyTransactionEntity): Long

    @Query("UPDATE money_transactions SET status = 'CONFIRMED' WHERE id = :id") suspend fun confirm(id: Long)
    @Query("UPDATE recurring_items SET lastPostedMonth = :month WHERE id = :id") suspend fun markRecurringPosted(id: Long, month: String)
    @Query("UPDATE split_entries SET settled = 1 WHERE personId = :personId AND settled = 0") suspend fun settlePerson(personId: Long)

    @Query("DELETE FROM money_categories WHERE id = :id") suspend fun deleteCategory(id: Long)
    @Query("DELETE FROM money_transactions WHERE id = :id AND status = 'PENDING'") suspend fun deletePending(id: Long)
    @Query("UPDATE money_transactions SET status = 'IGNORED' WHERE id = :id AND status = 'PENDING'") suspend fun markIgnored(id: Long)
    @Query("DELETE FROM money_transactions WHERE id = :id") suspend fun deleteTransaction(id: Long)
    @Query("DELETE FROM recurring_items WHERE id = :id") suspend fun deleteRecurring(id: Long)
    @Query("DELETE FROM savings_goals WHERE id = :id") suspend fun deleteGoal(id: Long)
    @Query("DELETE FROM people WHERE id = :id") suspend fun deletePerson(id: Long)
    @Query("DELETE FROM split_entries WHERE id = :id") suspend fun deleteSplit(id: Long)
}
