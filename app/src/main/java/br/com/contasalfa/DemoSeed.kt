package br.com.contasalfa

import androidx.room.withTransaction
import br.com.contasalfa.data.*
import br.com.contasalfa.finance.FinancialScenario
import br.com.contasalfa.finance.GoalPriority
import br.com.contasalfa.finance.GoalStatus
import br.com.contasalfa.finance.ScenarioChange
import kotlinx.coroutines.flow.first
import java.time.YearMonth

internal suspend fun ContasAlfaApplication.seedDemo() {
    check(DemoEnvironment.active)
    val today = DemoEnvironment.today()
    val current = YearMonth.from(today)
    val months = (2L downTo 0L).map(current::minusMonths)
    val first = months.first()
    val expenses = listOf(
        Triple("Supermercado", "Mercado", 38_500L),
        Triple("Metrô e ônibus", "Transporte", 12_000L),
        Triple("Cinema", "Lazer", 6_400L),
        Triple("Farmácia", "Saúde", 9_850L),
        Triple("Jantar", "Delivery", 11_400L),
        Triple("Feira", "Mercado", 13_750L),
        Triple("Combustível", "Transporte", 15_500L),
    )
    database.withTransaction {
        for ((index, month) in months.withIndex()) {
            financeRepository.saveTransaction(
                TransactionEntity(595_000 - index * 22_000L, "Salário", TransactionType.INCOME,
                    month.atDay(2).toEpochDay(), ""),
                null, 1,
            )
            expenses.forEachIndexed { item, (title, category, cents) ->
                financeRepository.saveTransaction(
                    TransactionEntity(cents + index * 2_500L, title, TransactionType.EXPENSE,
                        month.atDay(3 + item * 2).toEpochDay(), category),
                    null, 1,
                )
            }
            planningRepository.saveLimits(month, listOf(
                CategoryLimitChange(null, "Mercado", 55_000, LimitIcon.GROCERIES),
                CategoryLimitChange(null, "Transporte", 48_000, LimitIcon.TRANSPORT),
                CategoryLimitChange(null, "Lazer", 25_000, LimitIcon.LEISURE),
                CategoryLimitChange(null, "Saúde", 26_000, LimitIcon.HEALTH),
                CategoryLimitChange(null, "Delivery", 29_000, LimitIcon.DELIVERY),
            ))
        }
        val fixed = listOf(
            Triple("Aluguel", 138_000L, 5), Triple("Internet", 9_990L, 10),
            Triple("Energia", 18_500L, 12), Triple("Seguro residencial", 7_490L, 24),
        )
        fixed.forEachIndexed { index, (name, cents, day) ->
            val id = planningRepository.addFixed(first,
                FixedDraft(name, cents, false, day, "", null, null, null))
            for (month in months) {
                val due = month.atDay(day)
                if (due <= today && (month != current || index != 2)) {
                    planningRepository.recordPayment(month, id, cents, true, due)
                }
            }
        }
        planningRepository.addFixed(first, FixedDraft("Freelance", 90_000, true, 25, "", null, null, null))
        listOf("Streaming" to 4_490L, "Música" to 2_190L, "Nuvem" to 1_290L).forEach { (name, cents) ->
            planningRepository.addFixed(first, FixedDraft(name, cents, false, 20, "", null, null, null, subscription = true))
        }

        cardRepository.saveCard("Nubank", 0xff8a52c7, 9, 17, 450_000, "demo-nubank")
        cardRepository.saveCard("Inter", 0xffdf7830, 12, 22, 360_000, "demo-inter")
        cardRepository.purchase("demo-nubank", 168_000, 8, first.atDay(6), "Notebook", "Estudos")
        cardRepository.purchase("demo-inter", 78_000, 5, first.plusMonths(1).atDay(8), "Mesa de trabalho", "Casa")
        cardRepository.purchase("demo-nubank", 14_900, 1, current.atDay(7), "Jogo", "Lazer")

        val reserve = database.reserveLedgerDao()
        val accounts = listOf(
            ReserveAccount(EMERGENCY_RESERVE_ID, "Reserva de emergência", 1_350_000, 45_000,
                GoalPriority.HIGH.name, GoalStatus.ACTIVE.name, 225_000, essentialMonthlyCents = 225_000),
            goal("viagem", "Viagem", 475_000, 40_000),
            goal("casa", "Casa nova", 755_000, 30_000),
            goal("estudos", "Estudos", 280_000, 25_000),
        )
        for (account in accounts) reserve.save(account)
        reserve.insert(months.flatMapIndexed { index, month ->
            accounts.map { ReserveMovement("demo-$index", it.id, month.atDay(10).toEpochDay(),
                it.monthlyCents * (index + 1)) }
        })

        shoppingRepository.saveCollection("demo-casa", "Casa nova")
        shoppingRepository.saveCollection("demo-tech", "Tech")
        val items = listOf("Cadeira" to 67_900L, "Luminária" to 14_900L, "Estante" to 36_900L,
            "Fone" to 29_900L, "Monitor" to 98_900L, "Teclado" to 24_900L)
        items.forEachIndexed { index, (name, cents) ->
            val collection = if (index < 3) "demo-casa" else "demo-tech"
            val id = shoppingRepository.createProduct(
                ShoppingItem(name, ListKind.SHOPPING, cents, if (index < 3) "Casa" else "Tech",
                    ListPriority.MEDIUM, if (index % 2 == 0) "Mercado Livre" else "Amazon", "", ""),
                collection,
            )
            if (index == 0 || index == 3) {
                val item = checkNotNull(database.shoppingDao().find(id))
                shoppingRepository.save(item.copy(status = ListStatus.CART), updateStatus = true)
            }
        }
    }
    val reference = financeRepository.observeScenarioReference(today, 1).first()
    val next = current.plusMonths(1)
    scenarioStore.save(FinancialScenario("demo-compra", "Trocar de celular", reference,
        listOf(ScenarioChange(next, "Compra à vista", -165_000))))
    scenarioStore.save(FinancialScenario("demo-imprevisto", "Manutenção do carro", reference,
        listOf(ScenarioChange(next, "Reparo", -85_000))))
}

private fun goal(id: String, name: String, target: Long, monthly: Long) =
    ReserveAccount(id, name, target, monthly, GoalPriority.MEDIUM.name, GoalStatus.ACTIVE.name, null)
