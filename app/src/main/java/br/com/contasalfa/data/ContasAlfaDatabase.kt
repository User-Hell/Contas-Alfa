package br.com.contasalfa.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TransactionEntity::class, MonthlyBudgetEntity::class, CreditStatement::class, ShoppingItem::class, MonthlySavings::class],
    version = 4,
    exportSchema = true,
)
internal abstract class ContasAlfaDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao
    abstract fun shoppingDao(): ShoppingDao
}

internal val migrateFinance1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN purchaseDay INTEGER")
        db.execSQL("ALTER TABLE transactions ADD COLUMN creditGroup TEXT")
        db.execSQL("CREATE TABLE IF NOT EXISTS credit_statements (month TEXT NOT NULL PRIMARY KEY, expectedCents INTEGER NOT NULL, paid INTEGER NOT NULL)")
    }
}

internal val migrateFinance2To3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS shopping_items (
                name TEXT NOT NULL, kind TEXT NOT NULL, price INTEGER, category TEXT NOT NULL,
                priority TEXT NOT NULL, platform TEXT NOT NULL, link TEXT NOT NULL, notes TEXT NOT NULL,
                status TEXT NOT NULL, expenseId INTEGER, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
            )
        """.trimIndent())
    }
}

internal val migrateFinance3To4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS monthly_savings (month TEXT NOT NULL PRIMARY KEY, targetCents INTEGER, savedCents INTEGER NOT NULL)")
    }
}
