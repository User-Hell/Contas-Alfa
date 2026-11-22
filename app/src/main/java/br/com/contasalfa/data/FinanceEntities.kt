package br.com.contasalfa.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "credit_statements")
data class CreditStatement(
    @PrimaryKey val month: String,
    val expectedCents: Long,
    val paid: Boolean,
)

enum class TransactionType { INCOME, EXPENSE }

@Entity(tableName = "transactions", indices = [Index("dateEpochDay")])
data class TransactionEntity(
    val amountCents: Long,
    val description: String,
    val type: TransactionType,
    val dateEpochDay: Long,
    val category: String,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseDay: Long? = null,
    val creditGroup: String? = null,
)

@Entity(tableName = "monthly_budgets")
data class MonthlyBudgetEntity(
    @PrimaryKey val month: String,
    val limitCents: Long,
)
