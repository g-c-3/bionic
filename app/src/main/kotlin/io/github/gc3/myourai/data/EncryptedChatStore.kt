package io.github.gc3.myourai.data

import android.content.Context
import androidx.room3.Room
import io.github.gc3.myourai.security.SealedFile
import java.io.File
import java.security.SecureRandom
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver

private const val NAME = "chat.db"

/** The one way the database is opened, so that the update test opens it as the app does. */
internal fun openChatDatabase(context: Context, path: String, key: ByteArray): ChatDatabase =
    Room.databaseBuilder<ChatDatabase>(context, path)
        .setDriver(SQLCipherDriver(key, null, null))
        .addMigrations(ADD_MONEY, ADD_RATES)
        .build()

/** The chat in a SQLCipher database, under a random key that is itself sealed by Android Keystore. */
class EncryptedChatStore(private val context: Context, private val now: () -> Long) : ChatStore {
    private val dao by lazy { open().exchanges() }

    override suspend fun load(): List<Exchange> = dao.all().map { Exchange(it.question, it.answer, it.savedAt) }

    override suspend fun add(exchange: Exchange) =
        dao.add(ExchangeRow(question = exchange.question, answer = exchange.answer, savedAt = now()))

    override suspend fun clear() = dao.clear()

    private fun open(): ChatDatabase {
        System.loadLibrary("sqlcipher")
        val database = context.getDatabasePath(NAME)
        database.parentFile?.mkdirs()
        return openChatDatabase(context, database.absolutePath, passphrase(database))
    }

    /** SQLCipher's raw key form, which skips the slow stretching that only a typed password needs. */
    private fun passphrase(database: File): ByteArray {
        val file = SealedFile(File(context.noBackupFilesDir, "database.key"), "database-key")
        val key = file.read() ?: run {
            // A new key could not open an old database, and nothing is ever deleted to make it fit.
            check(!database.exists()) { "database without its key" }
            ByteArray(32).also { SecureRandom().nextBytes(it) }.also(file::write)
        }
        return key.joinToString("", "x'", "'") { "%02x".format(it) }.encodeToByteArray()
    }
}
