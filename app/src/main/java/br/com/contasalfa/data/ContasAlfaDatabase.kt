package br.com.contasalfa.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal const val DATABASE_SCHEMA = 30

@Database(
    entities = [TransactionEntity::class, MonthlyBudgetEntity::class, CreditStatement::class, ShoppingItem::class, MonthlySavings::class,
        CategoryLimit::class, CategoryLimitRule::class, FixedItem::class, MonthlyPayment::class, RecurringStatement::class,
        BankCard::class, CardPurchase::class, SavedCardInvoice::class, ObligationPaymentRow::class, PurchaseSimulationRow::class,
        MonthlyClosingPlan::class, FixedAmountRevision::class, ReserveAccount::class, ReserveMovement::class, ReserveCostConfirmation::class, CheckoutRecord::class, CheckoutProductLink::class, CheckoutDraft::class, ShoppingCollection::class, CollectionProduct::class, ShoppingProductGoal::class, ProductPhoto::class, GoalPhoto::class],
    views = [LedgerTransaction::class],
    version = DATABASE_SCHEMA,
    exportSchema = true,
)
internal abstract class ContasAlfaDatabase : RoomDatabase() {
    abstract fun shoppingCollectionDao(): ShoppingCollectionDao
    abstract fun checkoutDao(): CheckoutDao
    abstract fun reserveLedgerDao(): ReserveLedgerDao
    abstract fun cardsDao(): CardsDao
    abstract fun financeDao(): FinanceDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun purchaseSimulationDao(): PurchaseSimulationDao
    abstract fun monthlyClosingPlanDao(): MonthlyClosingPlanDao
    abstract fun planningDao(): PlanningDao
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

internal val migrateFinance4To5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS category_limits (month TEXT NOT NULL, name TEXT NOT NULL, cents INTEGER NOT NULL, icon TEXT NOT NULL, PRIMARY KEY(month, name))")
        db.execSQL("CREATE TABLE IF NOT EXISTS fixed_items (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, cents INTEGER NOT NULL, income INTEGER NOT NULL, starts TEXT NOT NULL, endsBefore TEXT)")
        db.execSQL("CREATE TABLE IF NOT EXISTS monthly_payments (month TEXT NOT NULL, id TEXT NOT NULL, paid INTEGER NOT NULL, PRIMARY KEY(month, id))")
        db.execSQL("CREATE TABLE IF NOT EXISTS recurring_statements (month TEXT NOT NULL PRIMARY KEY, cents INTEGER NOT NULL)")
    }
}

internal val migrateFinance5To6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE monthly_payments ADD COLUMN paidEpochDay INTEGER")
        db.execSQL("CREATE VIEW `ledger_transactions` AS $ledgerTransactionsQuery")
    }
}

internal val migrateFinance6To7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE shopping_items SET status = 'OPEN' WHERE status = 'WANTED'")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN dueDay INTEGER")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN card TEXT")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN method TEXT")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN firstInstallment INTEGER")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN totalInstallments INTEGER")
    }
}

internal val migrateFinance7To8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS bank_cards (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, color INTEGER NOT NULL, closeDay INTEGER NOT NULL, dueDay INTEGER NOT NULL, limitCents INTEGER)")
        db.execSQL("CREATE TABLE IF NOT EXISTS card_purchases (id TEXT NOT NULL PRIMARY KEY, cardId TEXT NOT NULL, totalCents INTEGER NOT NULL, count INTEGER NOT NULL, dateEpochDay INTEGER NOT NULL, firstInvoice TEXT NOT NULL, description TEXT NOT NULL, category TEXT NOT NULL, stopMonth TEXT, stoppedAs TEXT)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_card_purchases_cardId ON card_purchases(cardId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS card_invoices (cardId TEXT NOT NULL, month TEXT NOT NULL, expectedCents INTEGER, actualCents INTEGER, paidEpochDay INTEGER, PRIMARY KEY(cardId, month))")
    }
}

internal val migrateFinance8To9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE monthly_payments ADD COLUMN overrideCents INTEGER")
        db.execSQL("ALTER TABLE monthly_payments ADD COLUMN originalCents INTEGER")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS obligation_payments (
                month TEXT NOT NULL, id TEXT NOT NULL, paidEpochDay INTEGER NOT NULL,
                cents INTEGER NOT NULL, settled INTEGER NOT NULL, plannedCents INTEGER NOT NULL,
                PRIMARY KEY(month, id, paidEpochDay)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_obligation_payments_paidEpochDay ON obligation_payments(paidEpochDay)")
    }
}

internal val migrateFinance9To10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN category TEXT")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS purchase_simulations (
                itemId INTEGER NOT NULL, productName TEXT NOT NULL, label TEXT NOT NULL,
                description TEXT NOT NULL, category TEXT NOT NULL, cashPriceCents INTEGER NOT NULL,
                firstMonth TEXT NOT NULL, terms TEXT NOT NULL, initialMonth TEXT, initialCents INTEGER,
                convertedEpochDay INTEGER, convertedExpenseId INTEGER, obligationIds TEXT,
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_simulations_itemId ON purchase_simulations(itemId)")
    }
}

internal val migrateFinance10To11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS monthly_closing_plans (
                month TEXT NOT NULL PRIMARY KEY, incomeCents INTEGER NOT NULL,
                expenseCents INTEGER NOT NULL, savingsCents INTEGER NOT NULL
            )
        """.trimIndent())
    }
}

internal val migrateFinance11To12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS fixed_amount_revisions (
                id TEXT NOT NULL, month TEXT NOT NULL, cents INTEGER NOT NULL,
                PRIMARY KEY(id, month)
            )
        """.trimIndent())
    }
}

internal val migrateFinance12To13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS category_limit_rules (month TEXT NOT NULL, name TEXT NOT NULL, cents INTEGER, icon TEXT NOT NULL, carry INTEGER NOT NULL, PRIMARY KEY(month, name))")
    }
}

internal val migrateFinance13To14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN intervalMonths INTEGER")
    }
}

internal val migrateFinance14To15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS reserve_accounts (
                id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, targetCents INTEGER NOT NULL,
                monthlyCents INTEGER NOT NULL, priority TEXT NOT NULL, status TEXT NOT NULL, referenceCents INTEGER
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS reserve_movements (
                operationId TEXT NOT NULL, accountId TEXT NOT NULL, epochDay INTEGER NOT NULL, cents INTEGER NOT NULL,
                PRIMARY KEY(operationId, accountId),
                FOREIGN KEY(accountId) REFERENCES reserve_accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_reserve_movements_accountId ON reserve_movements(accountId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_reserve_movements_epochDay ON reserve_movements(epochDay)")
    }
}

internal val migrateFinance15To16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS checkout_records (id TEXT NOT NULL PRIMARY KEY, request TEXT NOT NULL, snapshot TEXT NOT NULL, cashExpenseId INTEGER)")
        db.execSQL("CREATE TABLE IF NOT EXISTS checkout_products (productId INTEGER NOT NULL PRIMARY KEY, checkoutId TEXT NOT NULL)")
    }
}

internal val migrateFinance16To17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS checkout_drafts (draftKey TEXT NOT NULL PRIMARY KEY, operationId TEXT NOT NULL, content TEXT NOT NULL)")
    }
}

internal val migrateFinance17To18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE reserve_accounts ADD COLUMN essentialMonthlyCents INTEGER")
        db.execSQL("ALTER TABLE reserve_accounts ADD COLUMN temporaryMonthlyCents INTEGER")
    }
}

internal val migrateFinance18To19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS shopping_collections (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS shopping_collection_products (
            collectionId TEXT NOT NULL, productId INTEGER NOT NULL,
            PRIMARY KEY (collectionId, productId),
            FOREIGN KEY (collectionId) REFERENCES shopping_collections(id) ON DELETE CASCADE,
            FOREIGN KEY (productId) REFERENCES shopping_items(id) ON DELETE CASCADE)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_shopping_collection_products_productId ON shopping_collection_products(productId)")
    }
}

internal val migrateFinance19To20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE shopping_collections ADD COLUMN icon TEXT")
        db.execSQL("ALTER TABLE shopping_collections ADD COLUMN tint INTEGER")
        db.execSQL("""CREATE TABLE IF NOT EXISTS shopping_product_goals (
            productId INTEGER NOT NULL PRIMARY KEY, goalId TEXT NOT NULL,
            FOREIGN KEY (productId) REFERENCES shopping_items(id) ON DELETE CASCADE,
            FOREIGN KEY (goalId) REFERENCES reserve_accounts(id) ON DELETE CASCADE)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_shopping_product_goals_goalId ON shopping_product_goals(goalId)")
    }
}

internal val migrateFinance20To21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS shopping_product_photos (
            productId INTEGER NOT NULL PRIMARY KEY, jpeg TEXT NOT NULL,
            FOREIGN KEY (productId) REFERENCES shopping_items(id) ON DELETE CASCADE)""")
    }
}

internal val migrateFinance21To22 = object : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS goal_photos (
            goalId TEXT NOT NULL PRIMARY KEY, jpeg TEXT NOT NULL,
            FOREIGN KEY (goalId) REFERENCES reserve_accounts(id) ON DELETE CASCADE)""")
    }
}

internal val migrateFinance22To23 = object : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE reserve_accounts ADD COLUMN desiredMonth TEXT")
    }
}

internal val migrateFinance23To24 = object : Migration(23, 24) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE reserve_accounts ADD COLUMN essentialCosts TEXT")
    }
}

internal val migrateFinance24To25 = object : Migration(24, 25) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN subscription INTEGER")
    }
}

internal val migrateFinance25To26 = object : Migration(25, 26) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE card_purchases ADD COLUMN advancedParts TEXT")
    }
}

internal val migrateFinance26To27 = object : Migration(26, 27) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN intervalDays INTEGER")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN firstDueEpochDay INTEGER")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN variableAmount INTEGER")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN note TEXT")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN symbol TEXT")
        db.execSQL("ALTER TABLE fixed_items ADD COLUMN colorRgb INTEGER")
        db.execSQL("ALTER TABLE obligation_payments ADD COLUMN note TEXT")
        db.execSQL("ALTER TABLE fixed_amount_revisions ADD COLUMN effectiveEpochDay INTEGER")
    }
}

internal val migrateFinance27To28 = object : Migration(27, 28) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS reserve_cost_history (
                id TEXT NOT NULL PRIMARY KEY,
                dateEpochDay INTEGER NOT NULL,
                costCents INTEGER NOT NULL,
                coverageBalanceCents INTEGER NOT NULL
            )
        """.trimIndent())
    }
}

internal val migrateFinance28To29 = object : Migration(28, 29) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bank_cards ADD COLUMN idealUsagePercent INTEGER")
    }
}

internal val migrateFinance29To30 = object : Migration(29, 30) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE card_invoices ADD COLUMN locked INTEGER NOT NULL DEFAULT 0")
    }
}
