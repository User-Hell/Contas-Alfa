package br.com.contasalfa.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TransactionEntity::class, MonthlyBudgetEntity::class],
    version = 2,
    exportSchema = true,
)
internal abstract class ContasAlfaDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao
}

internal val migrateFinance1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN purchaseDay INTEGER")
        db.execSQL("ALTER TABLE transactions ADD COLUMN creditGroup TEXT")
    }
}
