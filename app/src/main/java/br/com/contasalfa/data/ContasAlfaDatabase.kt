package br.com.contasalfa.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [TransactionEntity::class, MonthlyBudgetEntity::class],
    version = 1,
    exportSchema = true,
)
internal abstract class ContasAlfaDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao
}
