package br.com.contasalfa.data

import androidx.room.DatabaseView

// The payment row owns the entry. Ending a recurrence preserves payments already made.
internal const val ledgerTransactionsQuery =
    "SELECT id, amountCents, description, type, dateEpochDay, category, purchaseDay, creditGroup FROM transactions " +
    "UNION ALL SELECT -p.rowid, f.cents, f.name, CASE WHEN f.income = 1 THEN 'INCOME' ELSE 'EXPENSE' END, " +
    "COALESCE(p.paidEpochDay, CAST(strftime('%s', p.month || '-01') AS INTEGER) / 86400), 'Fixos', NULL, NULL " +
    "FROM monthly_payments p JOIN fixed_items f ON f.id = p.id WHERE p.paid = 1 AND f.starts <= p.month"

@DatabaseView(value = ledgerTransactionsQuery, viewName = "ledger_transactions")
internal data class LedgerTransaction(
    val id: Long,
    val amountCents: Long,
    val description: String,
    val type: TransactionType,
    val dateEpochDay: Long,
    val category: String,
    val purchaseDay: Long?,
    val creditGroup: String?,
)

internal const val STATEMENT_LEDGER_ID = Long.MIN_VALUE

internal val TransactionEntity.isManagedPayment: Boolean get() = id < 0

enum class LedgerExpenseSource { FIXED, CARD, INSTALLMENT, EVERYDAY, SHOPPING }

internal data class StatementLedgerEntry(val transaction: TransactionEntity, val source: LedgerExpenseSource)
