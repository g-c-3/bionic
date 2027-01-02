package io.github.gc3.myourai.data

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

// Money records (spec/03, appendix A). Amounts are whole minor units. The migration must match these exactly.

@Entity(
    tableName = "person",
)
data class PersonRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val aliases: String?,
    val phoneHint: String?,
    val createdAt: Long,
)

@Entity(
    tableName = "category",
    foreignKeys = [
        ForeignKey(entity = CategoryRow::class, parentColumns = ["id"], childColumns = ["parentId"]),
    ],
    indices = [Index("name", unique = true), Index("parentId")],
)
data class CategoryRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val aliases: String?,
    val parentId: Long?,
    val kind: String,
)

@Entity(
    tableName = "txn",
    foreignKeys = [
        ForeignKey(entity = CategoryRow::class, parentColumns = ["id"], childColumns = ["categoryId"]),
        ForeignKey(entity = PersonRow::class, parentColumns = ["id"], childColumns = ["counterpartyId"]),
    ],
    indices = [Index("categoryId"), Index("counterpartyId")],
)
data class TxnRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amountMinor: Long,
    val currency: String,
    val occurredAt: Long,
    val categoryId: Long?,
    val paymentMethod: String?,
    val account: String?,
    val counterpartyId: Long?,
    val note: String?,
    val sourceText: String?,
    val inputMode: String?,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    // For an entry in another currency: the home currency, the amount in it, and the rate used (exact decimal text).
    val homeCurrency: String? = null,
    val homeAmountMinor: Long? = null,
    val rate: String? = null,
    val rateDate: String? = null,
)

@Entity(
    tableName = "loan",
    foreignKeys = [
        ForeignKey(entity = PersonRow::class, parentColumns = ["id"], childColumns = ["counterpartyId"]),
    ],
    indices = [Index("counterpartyId")],
)
data class LoanRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: String,
    val counterpartyId: Long,
    val principalMinor: Long,
    val currency: String,
    val startDate: Long,
    val dueDate: Long?,
    val interestRatePct: Double?,
    val note: String?,
    val status: String,
    val sourceText: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "repayment",
    foreignKeys = [
        ForeignKey(entity = LoanRow::class, parentColumns = ["id"], childColumns = ["loanId"]),
    ],
    indices = [Index("loanId")],
)
data class RepaymentRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loanId: Long,
    val amountMinor: Long,
    val paidAt: Long,
    val method: String?,
    val note: String?,
    val status: String,
    val createdAt: Long,
)

@Entity(
    tableName = "audit_log",
)
data class MoneyChangeRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entity: String,
    val entityId: Long,
    val action: String,
    val beforeJson: String?,
    val afterJson: String?,
    val at: Long,
    val actor: String,
)
