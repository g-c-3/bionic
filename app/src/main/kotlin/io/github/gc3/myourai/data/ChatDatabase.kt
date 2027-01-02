package io.github.gc3.myourai.data

import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase

@Entity(tableName = "exchange")
data class ExchangeRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val answer: String,
    val savedAt: Long,
)

@Dao
interface ExchangeDao {
    @Query("SELECT * FROM exchange ORDER BY id")
    suspend fun all(): List<ExchangeRow>

    @Insert
    suspend fun add(row: ExchangeRow)

    @Query("DELETE FROM exchange")
    suspend fun clear()
}

/** A change to these tables needs a new version and a tested migration. */
@Database(
    entities = [
        ExchangeRow::class,
        PersonRow::class,
        CategoryRow::class,
        TxnRow::class,
        LoanRow::class,
        RepaymentRow::class,
        MoneyChangeRow::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class ChatDatabase : RoomDatabase() {
    abstract fun exchanges(): ExchangeDao
}
