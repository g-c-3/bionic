package io.github.gc3.myourai.data

import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** A database as version 1 made it is opened by today's code: the chat must still be there. */
@RunWith(AndroidJUnit4::class)
class DatabaseUpdateTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val key = "x'${"1f".repeat(32)}'"

    @Test
    fun keepsTheChatAndAddsTheMoneyTables() {
        System.loadLibrary("sqlcipher")
        val file = context.getDatabasePath("update-test.db")
        file.parentFile?.mkdirs()
        context.deleteDatabase(file.name)

        SQLCipherDriver(key.encodeToByteArray(), null, null).open(file.absolutePath).use { old ->
            old.execSQL(
                "CREATE TABLE IF NOT EXISTS `exchange` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`question` TEXT NOT NULL, `answer` TEXT NOT NULL, `savedAt` INTEGER NOT NULL)",
            )
            old.execSQL("INSERT INTO exchange (question, answer, savedAt) VALUES ('hello', 'hi', 5)")
            old.execSQL("PRAGMA user_version = 1")
        }

        // Room checks every table against today's classes after the update and fails on any difference.
        repeat(2) {
            val database = openChatDatabase(context, file.absolutePath, key.encodeToByteArray())
            val rows = runBlocking { database.exchanges().all() }
            database.close()
            assertEquals(listOf(ExchangeRow(1, "hello", "hi", 5)), rows)
        }
        context.deleteDatabase(file.name)
    }
}
