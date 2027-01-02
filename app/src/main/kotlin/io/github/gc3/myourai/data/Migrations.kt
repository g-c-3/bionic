package io.github.gc3.myourai.data

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Adds the money tables. The chat table is not touched. Room runs this in one transaction. */
val ADD_MONEY = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `person` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "`displayName` TEXT NOT NULL," +
                "`aliases` TEXT," +
                "`phoneHint` TEXT," +
                "`createdAt` INTEGER NOT NULL)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `category` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "`name` TEXT NOT NULL," +
                "`aliases` TEXT," +
                "`parentId` INTEGER," +
                "`kind` TEXT NOT NULL," +
                "FOREIGN KEY(`parentId`) REFERENCES `category`(`id`))",
        )
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_category_name` ON `category` (`name`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_category_parentId` ON `category` (`parentId`)")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `txn` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "`type` TEXT NOT NULL," +
                "`amountMinor` INTEGER NOT NULL," +
                "`currency` TEXT NOT NULL," +
                "`occurredAt` INTEGER NOT NULL," +
                "`categoryId` INTEGER," +
                "`paymentMethod` TEXT," +
                "`account` TEXT," +
                "`counterpartyId` INTEGER," +
                "`note` TEXT," +
                "`sourceText` TEXT," +
                "`inputMode` TEXT," +
                "`status` TEXT NOT NULL," +
                "`createdAt` INTEGER NOT NULL," +
                "`updatedAt` INTEGER NOT NULL," +
                "FOREIGN KEY(`categoryId`) REFERENCES `category`(`id`)," +
                "FOREIGN KEY(`counterpartyId`) REFERENCES `person`(`id`))",
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_categoryId` ON `txn` (`categoryId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_counterpartyId` ON `txn` (`counterpartyId`)")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `loan` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "`direction` TEXT NOT NULL," +
                "`counterpartyId` INTEGER NOT NULL," +
                "`principalMinor` INTEGER NOT NULL," +
                "`currency` TEXT NOT NULL," +
                "`startDate` INTEGER NOT NULL," +
                "`dueDate` INTEGER," +
                "`interestRatePct` REAL," +
                "`note` TEXT," +
                "`status` TEXT NOT NULL," +
                "`sourceText` TEXT," +
                "`createdAt` INTEGER NOT NULL," +
                "`updatedAt` INTEGER NOT NULL," +
                "FOREIGN KEY(`counterpartyId`) REFERENCES `person`(`id`))",
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_counterpartyId` ON `loan` (`counterpartyId`)")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `repayment` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "`loanId` INTEGER NOT NULL," +
                "`amountMinor` INTEGER NOT NULL," +
                "`paidAt` INTEGER NOT NULL," +
                "`method` TEXT," +
                "`note` TEXT," +
                "`status` TEXT NOT NULL," +
                "`createdAt` INTEGER NOT NULL," +
                "FOREIGN KEY(`loanId`) REFERENCES `loan`(`id`))",
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_repayment_loanId` ON `repayment` (`loanId`)")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `audit_log` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "`entity` TEXT NOT NULL," +
                "`entityId` INTEGER NOT NULL," +
                "`action` TEXT NOT NULL," +
                "`beforeJson` TEXT," +
                "`afterJson` TEXT," +
                "`at` INTEGER NOT NULL," +
                "`actor` TEXT NOT NULL)",
        )
    }
}

/** Adds what an entry in another currency needs. Existing rows keep their values, with these left empty. */
val ADD_RATES = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `txn` ADD COLUMN `homeCurrency` TEXT")
        connection.execSQL("ALTER TABLE `txn` ADD COLUMN `homeAmountMinor` INTEGER")
        connection.execSQL("ALTER TABLE `txn` ADD COLUMN `rate` TEXT")
        connection.execSQL("ALTER TABLE `txn` ADD COLUMN `rateDate` TEXT")
    }
}
