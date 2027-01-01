package br.com.contasalfa.data

import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.DemoEnvironment
import br.com.contasalfa.finance.MonthlySummary
import java.time.LocalDate
import java.time.YearMonth
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class SceneClock(private val only: String? = null) : TestWatcher() {
    private var installed = false
    override fun starting(description: Description) {
        if (only != null && only != description.methodName) return
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        if (app.packageName != "br.com.contasalfa.cadastros.test") return
        DemoEnvironment.setVisualDate(app, VisualScene.today)
        installed = true
    }

    override fun finished(description: Description) {
        if (installed) DemoEnvironment.setVisualDate(InstrumentationRegistry.getInstrumentation().targetContext, null)
    }
}

// Arcanum-93-conferencia-visual.html · 3b26b34de95876c15db9542bc4d376c526df2912e8242ddfa5938ea49a373125
// The HTML defines independent category counters. Keep those apart from the ledger sums.
internal object VisualScene {
    val today = LocalDate.of(2026, 12, 16)
    val december = YearMonth.from(today)
    val entries = listOf(
        TransactionEntity(21850, "Supermercado Estação", TransactionType.EXPENSE, december.atDay(16).toEpochDay(), "Alimentação"),
        TransactionEntity(2840, "Padaria Artesanal", TransactionType.EXPENSE, december.atDay(16).toEpochDay(), "Alimentação"),
        TransactionEntity(14000, "Combustível Posto Sol", TransactionType.EXPENSE, december.atDay(14).toEpochDay(), "Transporte"),
        TransactionEntity(31000, "Teclado Mecânico Key", TransactionType.EXPENSE, december.atDay(12).toEpochDay(), "Compras"),
        TransactionEntity(70000, "Aluguel Apartamento", TransactionType.EXPENSE, december.atDay(10).toEpochDay(), "Moradia"),
        TransactionEntity(6490, "Farmácia Central", TransactionType.EXPENSE, december.atDay(8).toEpochDay(), "Saúde"),
        TransactionEntity(464000, "Salário Mensal", TransactionType.INCOME, december.atDay(5).toEpochDay(), "Renda"),
        TransactionEntity(25000, "Luminária de Mesa", TransactionType.EXPENSE, december.atDay(4).toEpochDay(), "Casa"),
        TransactionEntity(11000, "Energia Elétrica", TransactionType.EXPENSE, december.atDay(3).toEpochDay(), "Moradia")
    )
    // sampleTimes and habitEntries() in Francisco.html. Never written to checkout records.
    val timedHabits = mapOf(1 to 18, 2 to 8, 3 to 12, 4 to 21, 6 to 10, 8 to 19).map { (id, hour) ->
        val entry = entries[id - 1]
        br.com.contasalfa.feature.AcquisitionEntry(
            "t$id", LocalDate.ofEpochDay(entry.dateEpochDay), entry.description, entry.amountCents,
            reversed = false, recorded = true, details = emptyList(),
            categoryTotals = mapOf(entry.category to entry.amountCents), minuteOfDay = hour * 60)
    }

    val usage = listOf(
        Triple("Alimentação", 65000L, 38690L),
        Triple("Transporte", 25000L, 14000L),
        Triple("Lazer", 15000L, 18500L),
        Triple("Casa & Saúde", 25000L, 6490L)
    ).map { (name, ceiling, spent) ->
        br.com.contasalfa.data.CategoryLimit(december.toString(), name, ceiling,
            br.com.contasalfa.data.LimitIcon.GENERAL.name) to spent
    }
    val reference = MonthlySummary(december, 182180, 464000, null,
        fixedSpentCents = 81000, pendingFixedCents = 33490, pendingIncomeCents = 60000,
        fixedPaidCount = 2, pendingFixedCount = 4, expectedCreditCents = 99000,
        cashExpenseCents = 182180, statementOutstandingCents = 99000, overdrawnCategoryCount = 1)

    fun cards(): CardSnapshot {
        val card = br.com.contasalfa.data.BankCard("primary", "Cartão Principal", 0xff2c3e6bL, 14, 21, 250000L, 35)
        val second = br.com.contasalfa.data.BankCard("secondary", "Cartão Reserva", 0xff254e46L, 3, 10, 150000L, 30)
        fun purchase(id: String, name: String, offset: Long, count: Int, monthly: Long) =
            br.com.contasalfa.data.CardPurchase(id, card.id, monthly * count, count,
                december.minusMonths(offset).atDay(1).toEpochDay(), december.minusMonths(offset).toString(), name, "Compras")
        fun invoice(offset: Long, amount: Long) = br.com.contasalfa.data.SavedCardInvoice(card.id,
            december.minusMonths(offset).toString(), amount, amount,
            if (offset == 0L) null else december.minusMonths(offset).atDay(21).toEpochDay())
        return br.com.contasalfa.data.CardSnapshot(cards = listOf(card, second),
            purchases = listOf(purchase("p1", "Monitor Ultrawide 29\"", 2, 6, 24000),
                purchase("p2", "Cadeira Ergonômica", 1, 5, 18000),
                purchase("p3", "Curso Arquitetura", 3, 4, 12000)),
            invoices = listOf(invoice(0, 78000), invoice(1, 69000), invoice(2, 54000),
                SavedCardInvoice(second.id, december.toString(), 21000, 21000, null)))
    }

    private data class Order(val date: String, val name: String, val amount: Long, val category: String,
        val priority: ListPriority, val store: String)

    private val acquisitions = listOf(
        Order("2026-09-14", "Cadeira Ergonômica Mesh", 89000, "Escritório", ListPriority.HIGH, "TechShop"),
        Order("2026-10-18", "Microfone Condensador USB", 54000, "Áudio", ListPriority.HIGH, "Loja Som"),
        Order("2026-11-09", "Luminária Chão Minimalista", 39000, "Casa", ListPriority.LOW, "Casa & Cia"),
        Order("2026-12-04", "Luminária de Mesa Articulada", 25000, "Casa", ListPriority.MEDIUM, "Casa & Cia"),
        Order("2026-12-12", "Teclado Mecânico Key", 31000, "Escritório", ListPriority.HIGH, "TechShop"),
    )

    val groups = listOf("Áudio", "Escritório", "Casa", "Setup & Games")
    val keys = groups.map { java.util.UUID.nameUUIDFromBytes(it.toByteArray()).toString() }
    private fun product(name: String, price: Long?, group: Int, priority: ListPriority, store: String, cart: Boolean = false) =
        ShoppingItem(name, ListKind.WISH, price, groups[group], priority, store, "", "",
            if (cart) br.com.contasalfa.data.ListStatus.CART else br.com.contasalfa.data.ListStatus.OPEN)
    val products = listOf(
        product("Fone Referência Studio", 42000, 0, ListPriority.HIGH, "Loja Som", true),
        product("Suporte Articulado a Gás", 18000, 1, ListPriority.MEDIUM, "TechShop", true),
        product("Monitor Ultrawide 29\"", 129900, 1, ListPriority.HIGH, "TechShop"),
        product("Cafeteira Italiana Inox", 16500, 2, ListPriority.LOW, "Casa & Cia"),
        product("Controle Sem Fio Pro", 34990, 3, ListPriority.MEDIUM, ""),
        product("Cabo XLR Trançado 3m", null, 0, ListPriority.LOW, "")
    )
    suspend fun seedShopping(repo: ShoppingRepository) {
                val icons = listOf("headphones", "monitor", "home", "gamepad")
                val colors = listOf(0xFFA992FA, 0xFF78B7FF, 0xFF5FD3A4, 0xFFF0C46B)
                groups.forEachIndexed { i, name -> repo.saveCollection(keys[i], name, icons[i], colors[i].toInt()) }
                products.asReversed().forEach { repo.createProduct(it, keys[groups.indexOf(it.category)]) }
    }
    val goals = listOf(
        ReserveAccount("g1", "Notebook Trabalho", 420000, 45000, "HIGH", "ACTIVE", null, desiredMonth = "2027-06"),
        ReserveAccount("g2", "Viagem Serra Gaúcha", 250000, 30000, "MEDIUM", "ACTIVE", null, desiredMonth = "2027-05"),
        ReserveAccount("g3", "Fone Referência Studio", 45000, 10000, "HIGH", "ACTIVE", null, desiredMonth = "2027-02"),
        ReserveAccount("g4", "Reserva Móveis Casa", 300000, 25000, "LOW", "PAUSED", null, desiredMonth = "2027-10"),
        ReserveAccount("g5", "Curso Arquitetura Web", 120000, 0, "MEDIUM", "COMPLETED", null, desiredMonth = "2026-12"),
        ReserveAccount("g6", "Console Nova Geração", 350000, 20000, "LOW", "PAUSED", null)
    )
    val saved = listOf(185000L, 140000L, 32000L, 90000L, 120000L, 45000L)
    val deposits = listOf(45000L, 30000L, 15000L, 0L, 20000L, 0L)
    val days = listOf(14, 12, 12, 1, 5, 1)
    suspend fun seedGoals(db: ContasAlfaDatabase) {
                val dao = db.reserveLedgerDao()
                goals.forEachIndexed { index, account ->
                    dao.save(account)
                    val opening = ReserveMovement("opening", account.id, december.atDay(1).minusDays(1).toEpochDay(),
                        saved[index] - deposits[index])
                    dao.insert(listOf(opening))
                    if (deposits[index] > 0L) dao.insert(listOf(ReserveMovement("dec-$index", account.id,
                        december.atDay(days[index]).toEpochDay(), deposits[index])))
                }
    }
    val id = br.com.contasalfa.data.EMERGENCY_RESERVE_ID
    val account = ReserveAccount(id, "Reserva de emergência", 720000L, 40000L, "HIGH", "ACTIVE", 480000L, temporaryMonthlyCents = 60000L,
        essentialMonthlyCents = 120000L, essentialCosts = br.com.contasalfa.data.encodeEssentialCosts(listOf(
            br.com.contasalfa.finance.EssentialCost("Aluguel e condomínio", 68000L),
            br.com.contasalfa.finance.EssentialCost("Alimentação básica", 30000L),
            br.com.contasalfa.finance.EssentialCost("Energia e internet", 15000L),
            br.com.contasalfa.finance.EssentialCost("Transporte essencial", 7000L),
        )))
    suspend fun seedReserve(db: ContasAlfaDatabase) {
                db.reserveLedgerDao().save(account)
                db.reserveLedgerDao().insert(listOf(
                    ReserveMovement("m1", id, LocalDate.of(2026, 1, 8).toEpochDay(), 60000L),
                    ReserveMovement("m2", id, LocalDate.of(2026, 2, 7).toEpochDay(), 50000L),
                    ReserveMovement("m3", id, LocalDate.of(2026, 3, 6).toEpochDay(), 60000L),
                    ReserveMovement("m4", id, LocalDate.of(2026, 4, 8).toEpochDay(), 50000L),
                    ReserveMovement("m5", id, LocalDate.of(2026, 5, 5).toEpochDay(), 60000L),
                    ReserveMovement("m6", id, LocalDate.of(2026, 6, 9).toEpochDay(), 40000L),
                    ReserveMovement("m7", id, LocalDate.of(2026, 7, 6).toEpochDay(), 40000L),
                    ReserveMovement("august", id, december.minusMonths(4).atDay(8).toEpochDay(), 50000L),
                    ReserveMovement("september", id, december.minusMonths(3).atDay(7).toEpochDay(), 30000L),
                    ReserveMovement("october", id, december.minusMonths(2).atDay(5).toEpochDay(), 40000L),
                    ReserveMovement("november", id, december.minusMonths(1).atDay(18).toEpochDay(), -100000L),
                    ReserveMovement("deposit", id, december.atDay(2).toEpochDay(), 40000L),
                    ReserveMovement("withdrawal", id, december.atDay(10).toEpochDay(), -60000L),
                ))
    }

    suspend fun populate(app: ContasAlfaApplication, includeReserve: Boolean = true) {
        check(!br.com.contasalfa.DemoEnvironment.active)
        check(app.packageName == "br.com.contasalfa.cadastros.test")
        val current = java.time.YearMonth.from(today)
        val db = app.database
        val plans = db.planningDao()
        val finance = db.financeDao()
        val start = current.minusMonths(5).toString()
        app.scenarioStore.save(br.com.contasalfa.finance.FinancialScenario("visual-scenario", "Cenário 01",
            br.com.contasalfa.finance.ScenarioReference(today.toEpochDay(),
                (0L..11L).associate { current.plusMonths(it) to 70510L }, startDay = 1),
            changes = listOf(
                br.com.contasalfa.finance.ScenarioChange(current, "Compra para o estúdio", -42000L),
                br.com.contasalfa.finance.ScenarioChange(current.plusMonths(1), "Freela recorrente", 22000L, null),
                br.com.contasalfa.finance.ScenarioChange(current, "Manutenção", -8000L, enabled = false))))
        val items = listOf(
            FixedItem("visual-rent", "Aluguel Apartamento", 70000, false, start, dueDay = 10, category = "Moradia"),
            FixedItem("visual-power", "Energia Elétrica", 11000, false, start, dueDay = 3, category = "Moradia"),
            FixedItem("visual-wifi", "Internet Fibra 600Mb", 11000, false, start, dueDay = 18, category = "Moradia"),
            FixedItem("visual-health", "Academia & Saúde", 12990, false, start, dueDay = 22, category = "Saúde"),
            FixedItem("visual-music", "Streaming & Música", 5500, false, start, dueDay = 20, subscription = true, intervalMonths = 1),
            FixedItem("visual-news", "Nuvem & Armazenamento", 4000, false, start, dueDay = 27, subscription = true, intervalMonths = 1),
        )
        plans.importFixed(items + listOf(
            FixedItem("visual-salary", "Salário Mensal", 464000, true, start, dueDay = 5),
            FixedItem("visual-freelance", "Freela UI/UX", 60000, true, start, dueDay = 28),
        ))
        usage.forEach { (limit, _) -> plans.saveLimit(limit) }
        val snapshot = cards()
        val dao = db.cardsDao()
        snapshot.cards.forEach { dao.save(it) }
        snapshot.purchases.forEach { dao.save(it) }
        snapshot.invoices.forEach { dao.save(it) }
        for (offset in 5 downTo 0) {
            val month = current.minusMonths(offset.toLong())
            fun day(n: Int) = month.atDay(n).coerceAtMost(today).toEpochDay()
            val increment = offset * 1000L
            if (offset == 0) {
                // Salary, rent and electricity are already generated by the paid recurring items.
                finance.insertTransactions(entries.filterNot { it.category in setOf("Renda", "Moradia") }.reversed())
            } else finance.insertTransactions(listOf(

                TransactionEntity(24000, "Freela", TransactionType.INCOME, day(7), "Renda"),
                TransactionEntity(48080 - increment, "Supermercado", TransactionType.EXPENSE, day(16), "Alimentação"),
                TransactionEntity(18500 + increment, "Cinema", TransactionType.EXPENSE, day(14), "Lazer"),
                TransactionEntity(21500 - increment, "Combustível", TransactionType.EXPENSE, day(11), "Transporte"),
                TransactionEntity(19100 + increment, "Farmácia", TransactionType.EXPENSE, day(9), "Casa & Saúde"),
            ))
            plans.savePayment(MonthlyPayment(month.toString(), "visual-salary", true, day(5)))
            items.take(if (offset == 0) 2 else items.size).forEach { item ->
                plans.savePayment(MonthlyPayment(month.toString(), item.id, true, day(item.dueDay ?: 1)))
            }
        }
        seedShopping(app.shoppingRepository)
        seedGoals(db)
        if (includeReserve) seedReserve(db)
        seedAcquisitions(db, app.shoppingRepository)
    }

    suspend fun seedAcquisitions(db: ContasAlfaDatabase, repo: ShoppingRepository) {
        acquisitions.forEachIndexed { index, order ->
            val product = 9000L + index
            db.shoppingDao().insert(ShoppingItem(order.name, ListKind.SHOPPING, order.amount,
                order.category, order.priority, order.store, "", "", id = product))
            repo.setCollectionProduct(keys[groups.indexOf(order.category)], product, true)
            repo.confirmCheckout(CheckoutConfirmation("visual-order-$index", mapOf(product to order.amount),
                0, 0, order.amount, emptyList(), emptyMap(), LocalDate.parse(order.date), false))
        }
    }
}
