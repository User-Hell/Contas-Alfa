package br.com.contasalfa.feature

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isDialog
import br.com.contasalfa.data.captureArcanumRoute
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.app.AppBottomBar
import br.com.contasalfa.app.AppTab
import br.com.contasalfa.app.NavigationOptions
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.HomeLayout
import br.com.contasalfa.data.ShoppingItem
import br.com.contasalfa.data.ListKind
import br.com.contasalfa.data.ListPriority
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import br.com.contasalfa.data.ReserveAccount
import br.com.contasalfa.data.ReserveMovement
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.app.ContasAlfaTheme
import br.com.contasalfa.data.MonthlyLedger
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.mascot.KyuExpressionEditor
import br.com.contasalfa.mascot.KyuMediaOptions
import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.mascot.defaultPhrases
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

class VisualPortReviewTest {
    @get:Rule val compose = createAndroidComposeRule<br.com.contasalfa.MainActivity>()

    private fun showContent(content: @androidx.compose.runtime.Composable () -> Unit) {
        val activity = compose.activity
        compose.runOnIdle { activity.setContent { content() } }
    }
    private val today = LocalDate.now()
    private val month = YearMonth.from(today)
    private val tx = listOf(
        TransactionEntity(464000, "Salário", TransactionType.INCOME, month.atDay(1).toEpochDay(), "Renda"),
        TransactionEntity(81000, "Fixos", TransactionType.EXPENSE, month.atDay(2).toEpochDay(), "Despesas fixas"),
        TransactionEntity(48080, "Mercado", TransactionType.EXPENSE, month.atDay(3).toEpochDay(), "Alimentação"),
        TransactionEntity(18500, "Cinema", TransactionType.EXPENSE, month.atDay(4).toEpochDay(), "Lazer"),
    )
    private val summary = MonthlySummary(month, 147580, 464000, null, pendingIncomeCents = 22000, pendingFixedCents = 56000)

    private fun capture(name: String) {
        compose.waitForIdle()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "$name.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun graphFamilies() {
        showContent {
            ContasAlfaTheme { ChartPreviewScreen(MonthlyLedger(tx, emptyList(), summary)) {} }
        }
        compose.onNodeWithText("Em aberto").performClick()
        compose.onNodeWithText(formatMoney(282420)).assertIsDisplayed()
        compose.onNodeWithText("Previsto").performClick()
        capture("01-cascata")
        listOf("Linhas", "Colunas", "Anéis", "Divergentes", "Mapa de calor").forEachIndexed { index, label ->
            compose.onAllNodesWithText(label)[0].performClick()
            if (label == "Anéis") {
                compose.onNodeWithText("Lazer · ${formatMoney(18500)}").performClick()
                compose.onNodeWithText("13%\ndo total").assertIsDisplayed()
                compose.onNodeWithText("Despesas fixas · ${formatMoney(81000)}").performClick()
            }
            capture("0${index + 2}-grafico")
        }
    }

    @Test fun spending() {
        showContent {
            ContasAlfaTheme { InsightsScreen(summary, tx, null, {}, month, {}, {}) }
        }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Participação acumulada").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Ver anel").performScrollTo().performClick()
        compose.onNodeWithText("Participação acumulada").performScrollTo().performClick()
        compose.onNodeWithText("3. Lazer").performScrollTo()
        compose.onNodeWithText("3. Lazer").performClick()
        compose.onNodeWithText("13% do total").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Participação acumulada").performScrollTo()
        capture("07-composicao")
    }

    @Test fun kyu() {
        val expression = MascotExpression.CONFIDENT
        showContent {
            ContasAlfaTheme(dark = false) {
                KyuExpressionEditor(expression, expression.defaultPhrases(), KyuMediaOptions(), false,
                    {}, { null }, { _, _, _ -> }, switchExpression = {})
            }
        }
        compose.onNodeWithText("Testar outra fala").performScrollTo()
        compose.onNodeWithText("Falas do Kyu").assertIsDisplayed()
        compose.onNodeWithText("Adicionar do catálogo").assertIsDisplayed()
        capture("08-kyu")
        compose.onNodeWithText("Falas do Kyu").assertIsDisplayed()
    }

    @Test fun homeBento() {
        showContent {
            ContasAlfaTheme { Scaffold(bottomBar = {
                AppBottomBar(AppTab.HOME, NavigationOptions(), onSelect = {})
            }) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    HomeScreen(summary = summary, month = month, onBudget = {}, onSettings = {}, recent = tx,
                        onViewTransactions = {}, onViewOverview = {}, onEditTransaction = {}, onAddExpense = {},
                        onAddIncome = {}, showMascot = true, privateHome = false, onPrivateHomeChange = {},
                        layout = HomeLayout.BENTO, limits = emptyList(), onAdjustLimits = {},
                        onSaveLimit = { _, _ -> }, planningBusy = false, planningError = null, fixed = emptyList(),
                        onMonth = {}, onFixedPaid = { _, _ -> }, onCreateFixed = {}, onCreditPaid = {},
                        onStatement = {}, onTools = {})
                }
            } }
        }
        capture("12-inicio")
        compose.onNodeWithText("Saldo previsto").performScrollTo().assertIsDisplayed()
        capture("09-home")
    }

    @Test fun fixedLedger() {
        val entries = listOf(
            FixedCommitment("aluguel", "Aluguel", 81000, false, month, true, paidCents = 81000, due = month.atDay(10)),
            FixedCommitment("internet", "Internet", 56000, false, month, false, due = month.atDay(18)),
            FixedCommitment("freela", "Freela", 22000, true, month, false, due = month.atDay(28)),
        )
        showContent { ContasAlfaTheme {
            FixedCenter(month, entries, {}, {}, {}, onManage = {}, onPaid = { _, _ -> }, onLimits = {},
                onHistory = {}, busy = false, error = null)
        } }
        compose.onNodeWithText("Total comprometido em despesas").assertIsDisplayed()
        capture("10-fixos")
    }

    @Test fun shoppingList() {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(compose.activity,
            br.com.contasalfa.data.ContasAlfaDatabase::class.java).build()
        val repository = br.com.contasalfa.data.ShoppingRepository(db)
        val name = "Fone de ouvido"
        val item = runBlocking {
            repository.save(ShoppingItem(name, ListKind.WISH, 42000, "Casa", ListPriority.HIGH, "", "", "", status = br.com.contasalfa.data.ListStatus.CART), updateStatus = true)
            repository.items.first().first { it.name == name }
        }
        try {
            showContent { ContasAlfaTheme {
                ShoppingScreen(repository, 300000, detailId = null, onProductDetailChanged = {}, onTools = {})
            } }
            compose.waitUntil(15000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("shopping-loaded")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText("Revisar"))
            compose.onNodeWithText("Revisar").assertIsDisplayed()
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText(name))
            compose.onNodeWithText(name).assertIsDisplayed()
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText("Compras"))
            capture("11-listas")
        } finally {
            showContent {}
            compose.waitForIdle()
            db.close()
        }
    }

    // Original HTML 93 r4 · ba5f970f4c4dfe2f5cb787c2b87cf22388912de0504214cf61b5c9354605c301
    private val december = YearMonth.of(2026, 12)
    private val entries = listOf(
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
    private val usage = listOf(
        Triple("Alimentação", 65000L, 38690L),
        Triple("Transporte", 25000L, 14000L),
        Triple("Lazer", 15000L, 18500L),
        Triple("Casa & Saúde", 25000L, 6490L)
    ).map { (name, ceiling, spent) ->
        br.com.contasalfa.data.CategoryLimit(december.toString(), name, ceiling,
            br.com.contasalfa.data.LimitIcon.GENERAL.name) to spent
    }
    private val reference = MonthlySummary(december, 182180, 464000, null,
        fixedSpentCents = 81000, pendingFixedCents = 33490, pendingIncomeCents = 60000,
        fixedPaidCount = 2, pendingFixedCount = 4, expectedCreditCents = 99000,
        cashExpenseCents = 182180, statementOutstandingCents = 99000, overdrawnCategoryCount = 1)

    private fun renderReference(tab: AppTab, hideBar: () -> Boolean = { false }, seed: () -> Int = { br.com.contasalfa.app.DefaultAccent }, content: @androidx.compose.runtime.Composable () -> Unit) {
        showContent {
            ContasAlfaTheme(dark = false, seed = seed()) {
                val hidden = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateListOf<Any>() }
                androidx.compose.runtime.CompositionLocalProvider(br.com.contasalfa.app.LocalHiddenTabs provides hidden) {
                Scaffold(bottomBar = { if (!hideBar() && hidden.isEmpty()) AppBottomBar(tab, NavigationOptions(), onSelect = {}) }) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) { content() }
                }
                }
            }
        }
    }

    @Test fun referenceHome() {
        renderReference(AppTab.HOME) {
                    HomeScreen(summary = reference, month = december, onBudget = {}, onSettings = {}, recent = entries,
                        onViewTransactions = {}, onViewOverview = {}, onEditTransaction = {}, onAddExpense = {},
                        onAddIncome = {}, showMascot = true, privateHome = false, onPrivateHomeChange = {},
                        layout = HomeLayout.ESSENTIAL, limits = usage.map { it.first }, limitUsage = usage, onAdjustLimits = {},
                        onSaveLimit = { _, _ -> }, planningBusy = false, planningError = null, fixed = emptyList(),
                        onMonth = {}, onFixedPaid = { _, _ -> }, onCreateFixed = {}, onCreditPaid = {},
                        onStatement = {}, onTools = {}, onToggleTheme = {})
        }
        compose.onAllNodesWithText(formatMoney(281820))[0].assertIsDisplayed()
        capture("13-r5-home")
    }

    @Test fun referenceAnalysis() {
        renderReference(AppTab.ANALYSIS) {
            val trend = listOf(184000L, 153000L, 192000L, 175000L, 183000L, 182180L).mapIndexed { i, spent ->
                br.com.contasalfa.finance.RealizedMonth(december.minusMonths(5L - i), 464000L, spent, 464000L - spent)
            }
            InsightsScreen(reference, entries, MonthlySummary(december.minusMonths(1), 183000L, 464000L, null),
                {}, december, {}, {}, trend = trend, limitUsage = usage, onBackToSummary = {}, onTools = {})
        }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Composição das despesas").fetchSemanticsNodes().isNotEmpty() }
        capture("14-r5-analises")
        compose.onNodeWithText("Planejamento × Realidade").performScrollTo().performClick()
        compose.onNodeWithText("No plano").assertIsDisplayed()
        captureArcanumRoute(130, "plan-comparison")
        compose.onNodeWithContentDescription("Voltar").performClick()
        compose.onNodeWithText("Participação acumulada").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ver anel").performScrollTo().performClick()
        compose.onNodeWithText("44%").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Evolução").performScrollTo().performClick()
        compose.onNodeWithText("Comparação mensal").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Evolução financeira")[0].performScrollTo().assertIsDisplayed()
        capture("24-evolucao")
    }

    @Test fun referenceShopping() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context,
            br.com.contasalfa.data.ContasAlfaDatabase::class.java).build()
        val repo = br.com.contasalfa.data.ShoppingRepository(db)
        val groups = listOf("Áudio", "Escritório", "Casa", "Setup & Games")
        val keys = groups.map { java.util.UUID.randomUUID().toString() }
        fun product(name: String, price: Long?, group: Int, priority: ListPriority, store: String, cart: Boolean = false) =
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
        try {
            runBlocking {
                groups.forEachIndexed { i, name -> repo.saveCollection(keys[i], name) }
                products.asReversed().forEach { repo.createProduct(it, keys[groups.indexOf(it.category)]) }
            }
            val selectedId = androidx.compose.runtime.mutableStateOf<Long?>(null)
            val palette = androidx.compose.runtime.mutableStateOf(br.com.contasalfa.app.DefaultAccent)
            fun checkPalette(name: String, expected: String) {
                val before = compose.onRoot().captureToImage().asAndroidBitmap()
                    .let { Bitmap.createBitmap(it, 0, 130, it.width, it.height - 260) }
                compose.runOnIdle { palette.value = br.com.contasalfa.app.CarbonAccent }
                compose.onNodeWithText(expected).assertIsDisplayed()
                capture(name)
                val after = compose.onRoot().captureToImage().asAndroidBitmap()
                    .let { Bitmap.createBitmap(it, 0, 130, it.width, it.height - 260) }
                fun containsSurface(bitmap: Bitmap, rgb: Int): Boolean =
                    (0 until bitmap.height step 8).sumOf { y ->
                        (0 until bitmap.width step 8).count { x -> bitmap.getPixel(x, y) == rgb }
                    } > 100
                check(containsSurface(before, 0xFFF0F2E9.toInt())) { "Superfície Linha ausente em $name" }
                check(containsSurface(after, 0xFF151619.toInt())) { "Superfície Carbon ausente em $name" }
                compose.runOnIdle { palette.value = br.com.contasalfa.app.DefaultAccent }
                compose.waitForIdle()
                compose.onNodeWithText(expected).assertIsDisplayed()
            }
            val checkoutVisible = androidx.compose.runtime.mutableStateOf(false)
            renderReference(AppTab.SHOPPING, hideBar = { checkoutVisible.value }, seed = { palette.value }) {
                ShoppingScreen(repo, 281820, detailId = selectedId.value, onCheckoutVisibility = { checkoutVisible.value = it }, onBackToHome = {}, onProductDetailChanged = { selectedId.value = it }, onTools = {})
            }
            compose.waitUntil(15000) { compose.onAllNodesWithText("CARRINHO · 2 ITENS").fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodesWithText(formatMoney(60000))[0].assertIsDisplayed()
            capture("15-r5-compras")
            checkPalette("21-carbon-compras", "CARRINHO · 2 ITENS")
            compose.runOnIdle { palette.value = br.com.contasalfa.app.CarbonAccent }
            compose.onNodeWithContentDescription("Filtros").performClick()
            compose.onNodeWithText("Filtros e ordenação").assertIsDisplayed()
            captureArcanumRoute(131, "shopping-filters")
            compose.onNodeWithContentDescription("Fechar painel").performClick()
            compose.onNodeWithText("Gerenciar coleções").performScrollTo().performClick()
            compose.onNodeWithText("Nova coleção").performScrollTo().assertIsDisplayed()
            captureArcanumRoute(132, "collections")
            compose.onNodeWithContentDescription("Fechar painel").performClick()
            compose.runOnIdle { palette.value = br.com.contasalfa.app.DefaultAccent }
            val view = compose.onNodeWithTag("shopping-view")
            view.assertIsOff().performClick()
            view.assertIsOn()
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText(products.first().name))
            capture("18-r5-grade")
            compose.onNodeWithTag("shopping-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("shopping-view"))
            view.performClick()
            view.assertIsOff()
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText(products.first().name))
            compose.onNodeWithText(products.first().name).performClick()
            compose.onNodeWithText("Detalhes do Produto").assertIsDisplayed()
            capture("19-r5-produto")
            compose.runOnIdle { palette.value = br.com.contasalfa.app.CarbonAccent }
            compose.waitForIdle()
            compose.onNodeWithText("Detalhes do Produto").assertIsDisplayed()
            capture("23-carbon-produto")
            compose.runOnIdle { palette.value = br.com.contasalfa.app.DefaultAccent }
            compose.waitForIdle()
            compose.runOnIdle { selectedId.value = null }
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText("Revisar"))
            compose.onNodeWithText("Revisar").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithText("RESUMO · 2/2 SELECIONADOS").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("RESUMO · 2/2 SELECIONADOS").assertIsDisplayed()
            capture("20-r5-carrinho")
            checkPalette("22-carbon-carrinho", "RESUMO · 2/2 SELECIONADOS")
            compose.runOnIdle { palette.value = br.com.contasalfa.app.CarbonAccent }
            compose.onNodeWithText("Revisar e confirmar compra").performClick()
            compose.onNodeWithText("Confirmação Combinada").assertIsDisplayed()
            captureArcanumRoute(142, "checkout-carbon-confirm")
            val saved = runBlocking { repo.items.first() }
            check(saved.size == 6 && saved.filter { it.status == br.com.contasalfa.data.ListStatus.CART }
                .sumOf { it.price ?: 0L } == 60000L)
        } finally {
            showContent {}
            compose.waitForIdle()
            db.close()
        }
    }

    @Test fun referencePlan() {
        val plan = reference.copy(categoryLimitBaseCents = 130000, savingsTargetCents = 110000)
        val budget = br.com.contasalfa.finance.calculateMonthlyBudget(plan, december.atDay(16))
        check(budget.plannedIncomeCents == 524000L && budget.freeMarginCents == 70510L)
        var adjusted = false
        renderReference(AppTab.PLANNING) {
            PlanningScreen(plan, usage.map { it.first }, entries, emptyList(), usage.map { it.first.name },
                onMonth = {}, onSaveLimit = { _, _ -> }, showLimits = false, onStatementPaid = {},
                onSaveSavings = { _, _ -> }, onFixedPaid = { _, _ -> }, onEndFixed = {}, onCreateFixed = {},
                saving = false, error = null, onBackToHome = {}, onTools = {}, onOpenLimits = {},
                onAdjustPlan = { adjusted = true })
        }
        listOf(70510L, 524000L, 453490L).forEach {
            compose.onAllNodesWithText(formatMoney(it))[0].assertIsDisplayed()
        }
        capture("16-r5-planejar")
        compose.onNodeWithText("Ajustar plano").performClick()
        compose.runOnIdle { check(adjusted) }
        listOf(114490L, 99000L, 130000L, 110000L).forEach {
            compose.onAllNodesWithText(formatMoney(it))[0].performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun editingPlanWithTheReferenceBudget() {
        val plan = reference.copy(categoryLimitBaseCents = 130000, savingsTargetCents = 110000)
        renderReference(AppTab.PLANNING, hideBar = { true }) {
            PlanEditor(plan, listOf(
                br.com.contasalfa.data.FixedCommitment("salary", "Salário principal", 464000L, true, december, true, dueDay = 5, paidCents = 464000L, due = december.atDay(5)),
                br.com.contasalfa.data.FixedCommitment("freela", "Freela UI/UX", 60000L, true, december, false, dueDay = 28, due = december.atDay(28))
            ), false, null, onBack = {}, onAddIncome = {}, onIncome = {},
                onFixed = {}, onCards = {}, onLimits = {}, onGoals = {}, onSave = {})
        }
        compose.onAllNodesWithText(formatMoney(70510))[0].assertIsDisplayed()
        capture("26-editar-plano")
    }

    @Test fun referenceGoals() {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(compose.activity.applicationContext,
            br.com.contasalfa.data.ContasAlfaDatabase::class.java).build()
        val repo = br.com.contasalfa.data.ReserveLedgerRepository(db, br.com.contasalfa.data.FinanceRepository(db))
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
        try {
            runBlocking {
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
            // The goals module has its own free balance in the HTML.
            val summary = MonthlySummary(december, 0, 255000, null, netReserveMovementCents = deposits.sum())
            val budget = br.com.contasalfa.finance.calculateMonthlyBudget(summary, december.atDay(16))
            check(br.com.contasalfa.data.freeReserveCash(budget) == 145000L)
            renderReference(AppTab.PLANNING, hideBar = { true }) {
                GoalLedgerScreen(repo, budget, december, 1, {}, {}, {}, {})
            }
            fun awaitValue(value: Long) {
                compose.waitUntil(15000) { compose.onAllNodesWithText(formatMoney(value)).fetchSemanticsNodes().isNotEmpty() }
            }
            awaitValue(612000)
            awaitValue(110000)
            compose.onAllNodesWithText(formatMoney(873000))[0].assertIsDisplayed()
            capture("17-r5-metas")
            compose.onAllNodesWithText("Notebook Trabalho")[0].performScrollTo().performClick()
            compose.onNodeWithText("Ver geral").performScrollTo().assertIsDisplayed()
            awaitValue(185000)
            capture("25-meta-selecionada")
            compose.onNodeWithText("Ver geral").performClick()
            awaitValue(612000)
            compose.onNodeWithText("Pausadas").performScrollTo().performClick()
            compose.onAllNodesWithText("Console Nova Geração")[0].performScrollTo().assertIsDisplayed()
            renderReference(AppTab.PLANNING, hideBar = { true }) {
                FinanceScreen(null, referencePalette = ReferencePalette.GOALS) {
                    ReserveHeader("Detalhes da meta", december, {}, {})
                    ReserveLedgerPanel(repo, budget, december, 1, detailId = goals.first().id)
                }
            }
            compose.waitUntil(15000) { compose.onAllNodesWithText("Notebook Trabalho").fetchSemanticsNodes().isNotEmpty() }
            captureArcanumRoute(133, "goal-detail")
        } finally {
            showContent {}
            compose.waitForIdle()
            db.close()
        }
    }

    @Test fun reserveAndItsEditors() {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(compose.activity.applicationContext,
            br.com.contasalfa.data.ContasAlfaDatabase::class.java).build()
        val repo = br.com.contasalfa.data.ReserveLedgerRepository(db, br.com.contasalfa.data.FinanceRepository(db))
        val id = br.com.contasalfa.data.EMERGENCY_RESERVE_ID
        val account = ReserveAccount(id, "Reserva de emergência", 720000L, 40000L, "HIGH", "ACTIVE", 480000L, temporaryMonthlyCents = 60000L,
            essentialMonthlyCents = 120000L, essentialCosts = br.com.contasalfa.data.encodeEssentialCosts(listOf(
                br.com.contasalfa.finance.EssentialCost("Aluguel e condomínio", 68000L),
                br.com.contasalfa.finance.EssentialCost("Alimentação básica", 30000L),
                br.com.contasalfa.finance.EssentialCost("Energia e internet", 15000L),
                br.com.contasalfa.finance.EssentialCost("Transporte essencial", 7000L),
            )))
        try {
            runBlocking {
                db.reserveLedgerDao().save(account)
                db.reserveLedgerDao().insert(listOf(
                    ReserveMovement("opening", id, december.minusMonths(5).atDay(2).toEpochDay(), 360000L),
                    ReserveMovement("august", id, december.minusMonths(4).atDay(8).toEpochDay(), 50000L),
                    ReserveMovement("september", id, december.minusMonths(3).atDay(7).toEpochDay(), 30000L),
                    ReserveMovement("october", id, december.minusMonths(2).atDay(5).toEpochDay(), 40000L),
                    ReserveMovement("november", id, december.minusMonths(1).atDay(18).toEpochDay(), -100000L),
                    ReserveMovement("deposit", id, december.atDay(2).toEpochDay(), 40000L),
                    ReserveMovement("withdrawal", id, december.atDay(10).toEpochDay(), -60000L),
                ))
            }
            renderReference(AppTab.PLANNING, hideBar = { true }) {
                FinanceScreen(null, referencePalette = ReferencePalette.GOALS) {
                    ReserveHeader("Reserva de emergência", december, {}, {})
                    ReserveLedgerPanel(repo, br.com.contasalfa.finance.calculateMonthlyBudget(reference, december.atDay(16)),
                        december, 1, emergencyOnly = true)
                }
            }
            compose.waitUntil(15000) { compose.onAllNodesWithText("Autonomia estimada").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("reserve-autonomy").assertIsDisplayed()
            captureArcanumRoute(134, "reserve")
            fun sheet(label: String, title: String, index: Int) {
                compose.onNodeWithText(label).performScrollTo().performClick()
                compose.onNodeWithText(title).assertIsDisplayed()
                captureArcanumRoute(index, "reserve-$index")
                compose.onNode(hasContentDescription("Voltar") and hasAnyAncestor(isDialog())).performClick()
                compose.waitForIdle()
            }
            sheet("Histórico da reserva", "Movimentações da reserva", 135)
            sheet("Ajustar objetivo", "Objetivo de Proteção", 136)
            sheet("Ajustar recomposição", "Plano de recomposição", 137)
            compose.onNodeWithText("Editar despesas essenciais").performScrollTo().performClick()
            compose.onNodeWithText("Despesas essenciais").assertIsDisplayed()
            captureArcanumRoute(138, "essential-costs")
            runBlocking {
                val dao = db.reserveLedgerDao()
                repo.configureRecovery(account, 60000L, fullTarget = true, end = false)
                val full = checkNotNull(dao.account(id))
                check(full.referenceCents == 720000L && full.temporaryMonthlyCents == 60000L)
                check(dao.balance(id) == 360000L)
                repo.configureRecovery(full, null, fullTarget = false, end = true)
                val ended = checkNotNull(dao.account(id))
                check(ended.referenceCents == null && ended.temporaryMonthlyCents == null)
                check(ended.monthlyCents == 40000L && dao.balance(id) == 360000L)
            }
        } finally {
            showContent {}
            compose.waitForIdle()
            db.close()
        }
    }

    @Test fun cardTabsWithInstallments() {
        val card = br.com.contasalfa.data.BankCard("primary", "Cartão Principal", 0xff2c3e6bL, 14, 21, 250000L, 35)
        val second = br.com.contasalfa.data.BankCard("secondary", "Cartão Reserva", 0xff254e46L, 3, 10, 150000L, 30)
        fun purchase(id: String, name: String, offset: Long, count: Int, monthly: Long) =
            br.com.contasalfa.data.CardPurchase(id, card.id, monthly * count, count,
                december.minusMonths(offset).atDay(1).toEpochDay(), december.minusMonths(offset).toString(), name, "Compras")
        fun invoice(offset: Long, amount: Long) = br.com.contasalfa.data.SavedCardInvoice(card.id,
            december.minusMonths(offset).toString(), amount, amount,
            if (offset == 0L) null else december.minusMonths(offset).atDay(21).toEpochDay())
        val sample = br.com.contasalfa.data.CardSnapshot(cards = listOf(card, second),
            purchases = listOf(purchase("p1", "Monitor Ultrawide 29\"", 2, 6, 24000),
                purchase("p2", "Cadeira Ergonômica", 1, 5, 18000),
                purchase("p3", "Curso Arquitetura", 3, 4, 12000)),
            invoices = listOf(invoice(0, 78000), invoice(1, 69000), invoice(2, 54000)))
        val repository = (compose.activity.application as br.com.contasalfa.ContasAlfaApplication).cardRepository
        renderReference(AppTab.PLANNING) {
            CardsScreen(repository, sample,
                december, {}, { kotlinx.coroutines.flow.flowOf(emptyList()) },
                { kotlinx.coroutines.flow.flowOf(MonthlySummary(it, 0L, 0L, null)) }, newPurchase = {}, tools = {}, back = {})
        }
        compose.onNode(hasText("Cartão Principal") and androidx.compose.ui.test.isSelected()).assertIsDisplayed()
        captureArcanumRoute(139, "cards-filled")
        compose.onNodeWithText("Parcelamentos").performScrollTo().performClick()
        compose.onNodeWithText("Suas compras").performScrollTo().assertIsDisplayed()
        captureArcanumRoute(140, "installments")
        compose.onNodeWithContentDescription("Voltar").performScrollTo().performClick()
        compose.onNodeWithText("Histórico").performScrollTo().performClick()
        compose.onNodeWithText("Histórico de faturas").performScrollTo().assertIsDisplayed()
        captureArcanumRoute(141, "annual-invoices")
    }
}
