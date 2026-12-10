package com.ascend.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 -> v2: tasks gain a priority so Home can surface the user's top three. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE planned_tasks ADD COLUMN priority INTEGER NOT NULL DEFAULT 0")
        // Career blocks were the de-facto priorities in v1; seed them so the upgrade feels continuous.
        db.execSQL("UPDATE planned_tasks SET priority = 1 WHERE category = 'CAREER'")
    }
}

/** v2 -> v3: budget tracker tables, plus em-dash copy cleanup in task titles. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `money_categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `kind` TEXT NOT NULL, `monthlyLimitMinor` INTEGER, `archived` INTEGER NOT NULL, `order` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `money_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, `type` TEXT NOT NULL, `categoryId` INTEGER, `note` TEXT NOT NULL, `merchant` TEXT, `source` TEXT NOT NULL, `status` TEXT NOT NULL, `dedupeKey` TEXT, `recurringId` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`categoryId`) REFERENCES `money_categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_money_transactions_date` ON `money_transactions` (`date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_money_transactions_categoryId` ON `money_transactions` (`categoryId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_money_transactions_dedupeKey` ON `money_transactions` (`dedupeKey`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `recurring_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `type` TEXT NOT NULL, `categoryId` INTEGER, `dayOfMonth` INTEGER NOT NULL, `active` INTEGER NOT NULL, `lastPostedMonth` TEXT, FOREIGN KEY(`categoryId`) REFERENCES `money_categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_items_categoryId` ON `recurring_items` (`categoryId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `targetMinor` INTEGER NOT NULL, `savedMinor` INTEGER NOT NULL, `deadline` INTEGER, `createdAt` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `people` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `split_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `personId` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, `note` TEXT NOT NULL, `date` INTEGER NOT NULL, `settled` INTEGER NOT NULL, `transactionId` INTEGER, FOREIGN KEY(`personId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`transactionId`) REFERENCES `money_transactions`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_split_entries_personId` ON `split_entries` (`personId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_split_entries_transactionId` ON `split_entries` (`transactionId`)")
        db.execSQL("UPDATE task_templates SET title = REPLACE(title, ' — ', ': ')")
        db.execSQL("UPDATE planned_tasks SET title = REPLACE(title, ' — ', ': ')")
    }
}

object Migrations {
    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
