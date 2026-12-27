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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHasClickAction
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
import br.com.contasalfa.data.VisualScene
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

class VisualPortReviewTest {
    @get:Rule(order = 0) val visualClock = br.com.contasalfa.data.SceneClock()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<br.com.contasalfa.MainActivity>()

    private fun showContent(content: @androidx.compose.runtime.Composable () -> Unit) {
        val activity = compose.activity
        compose.runOnIdle { activity.setContent { content() } }
    }
    private val today = VisualScene.today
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

    @Test fun pilotDestinations() {
        val app = compose.activity.application as ContasAlfaApplication
        org.junit.Assume.assumeTrue(app.packageName == "br.com.contasalfa.cadastros.test" &&
            InstrumentationRegistry.getArguments().getString("visualFixture") == "disposable")
        runBlocking { VisualScene.populate(app) }
        lateinit var controller: androidx.navigation.NavHostController
        showContent {
            val nav = androidx.navigation.compose.rememberNavController()
            androidx.compose.runtime.SideEffect { controller = nav }
            ContasAlfaTheme(dark = false, seed = br.com.contasalfa.app.DefaultAccent) {
                br.com.contasalfa.app.ContasAlfaApp(nav = nav)
            }
        }
        fun awaitLabel(label: String) {
            compose.waitUntil(20000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle()
        }
        fun open(path: String) {
            compose.runOnIdle { controller.navigate(path) { popUpTo(controller.graph.startDestinationId) } }
            compose.waitForIdle()
        }
        compose.waitForIdle()
        compose.onNodeWithTag("tab-lists").performClick()
        compose.onNodeWithContentDescription("Abrir menu Ferramentas").assertIsDisplayed().performClick()
        awaitLabel("Reserva")
        compose.onNodeWithText("Reserva").performScrollTo().assertIsDisplayed().performClick()
        awaitLabel("Autonomia estimada")
        compose.runOnIdle { check(controller.currentDestination?.route == "emergency-reserve") }
        compose.onNodeWithContentDescription("Ocultar saldo").assertIsDisplayed()
        capture("reserva-menu")
        if (InstrumentationRegistry.getArguments().getString("pilot") == "after") {
            compose.onNodeWithText("Reserva").assertIsDisplayed()
        }
        compose.onNodeWithContentDescription("Ocultar saldo").performClick()
        compose.onNodeWithContentDescription("Mostrar saldo").assertIsDisplayed().performClick()
        open("calendar")
        val candidate = InstrumentationRegistry.getArguments().getString("pilot") == "after"
        fun verifyCalendarFrame() {
            compose.waitForIdle()
            val top = compose.onNodeWithTag("app-bar-content").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
            check(compose.onNodeWithTag("navigation-content").fetchSemanticsNode().boundsInRoot.bottom <= top)
            for (tag in listOf("calendar-day-31", "calendar-selected-date")) {
                val bottom = compose.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.bottom
                check(bottom < top) { "$tag termina em $bottom, barra começa em $top" }
            }
        }
        awaitLabel("2 de 8 compromissos pagos")
        if (candidate) verifyCalendarFrame()
        compose.onNodeWithTag("calendar-day-18").assertIsDisplayed().performClick()
        if (candidate) verifyCalendarFrame()
        capture("calendario")
        open("general-simulator")
        awaitLabel("Abrir")
        compose.onNodeWithText("Abrir").performScrollTo().performClick()
        awaitLabel("Impacto líquido")
        compose.onNodeWithText("Simulador financeiro").performScrollTo()
        capture("simulador")
        open("acquisition-history")
        awaitLabel("Comprados")
        capture("aquisicoes")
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

    private val december = VisualScene.december
    private val entries = VisualScene.entries
    private val usage = VisualScene.usage
    private val reference = VisualScene.reference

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
        val products = VisualScene.products
        try {
            runBlocking {
                VisualScene.seedShopping(repo)
                VisualScene.seedAcquisitions(db, repo)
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
            compose.onNodeWithText("Ver 6 produtos").assertIsDisplayed()
            captureArcanumRoute(131, "shopping-filters")
            compose.onNodeWithTag("shopping-status-0").revealControl().performClick()
            compose.onNodeWithText("Ver 11 produtos").assertIsDisplayed()
            compose.onNodeWithText("Limpar").revealControl().performClick()
            compose.onNodeWithText("Ver 6 produtos").assertIsDisplayed()
            compose.onNodeWithContentDescription("Fechar painel").performClick()
            compose.onNodeWithText("Gerenciar coleções").revealControl().performClick()
            compose.onNodeWithText("Nova coleção").revealControl()
            captureArcanumRoute(132, "collections")
            compose.onNodeWithContentDescription("Fechar painel").performClick()
            compose.runOnIdle { palette.value = br.com.contasalfa.app.DefaultAccent }
            val view = compose.onNodeWithTag("shopping-view")
            view.revealControl().assertIsOff().performClick()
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
            val phase = InstrumentationRegistry.getArguments().getString("pilot")
            if (phase != null) {
                if (phase == "after") {
                    compose.onNodeWithText(products.first().name).assertIsDisplayed()
                    for (label in listOf("Editar", "Marcar comprado", "Adicionar foto")) {
                        compose.onNodeWithText(label).assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
                    }
                }
                val original = runBlocking { repo.items.first().single { it.id == selectedId.value } }
                val longName = "Fone de ouvido profissional com cancelamento de ruído e estojo de transporte"
                runBlocking { repo.save(original.copy(name = longName)) }
                compose.waitUntil(10000) { compose.onAllNodesWithText(longName).fetchSemanticsNodes().isNotEmpty() }
                capture("produto-longo")
                runBlocking { repo.save(original) }
                compose.waitUntil(10000) { compose.onAllNodesWithText(original.name).fetchSemanticsNodes().isNotEmpty() }
            }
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
            compose.onNodeWithText("Revisar e confirmar compra").revealControl().performClick()
            compose.onNodeWithText("Confirmação Combinada").assertIsDisplayed()
            captureArcanumRoute(142, "checkout-carbon-confirm")
            val saved = runBlocking { repo.items.first() }
            check(saved.size == 11)
            check(saved.count { it.status == br.com.contasalfa.data.ListStatus.BOUGHT } == 5)
            check(saved.count { it.status == br.com.contasalfa.data.ListStatus.OPEN } == 4)
            check(saved.count { it.status == br.com.contasalfa.data.ListStatus.CART } == 2)
            check(saved.filter { it.status == br.com.contasalfa.data.ListStatus.CART }
                .sumOf { it.price ?: 0L } == 60000L)
        } finally {
            showContent {}
            compose.waitForIdle()
            db.close()
        }
    }

    @Test fun referencePlan() = planScene(false)
    @Test fun largePlan() = planScene(true)

    private fun planScene(large: Boolean) {
        val plan = reference.copy(categoryLimitBaseCents = 130000, savingsTargetCents = 110000)
        val budget = br.com.contasalfa.finance.calculateMonthlyBudget(plan, december.atDay(16))
        check(budget.plannedIncomeCents == 524000L && budget.freeMarginCents == 70510L)
        var adjusted = false
        renderReference(AppTab.PLANNING) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides
                    if (large) androidx.compose.ui.unit.Density(density.density, 1.4f) else density
            ) {
                PlanningScreen(plan, usage.map { it.first }, entries, emptyList(), usage.map { it.first.name },
                    onMonth = {}, onSaveLimit = { _, _ -> }, showLimits = false, onStatementPaid = {},
                    onSaveSavings = { _, _ -> }, onFixedPaid = { _, _ -> }, onEndFixed = {}, onCreateFixed = {},
                    saving = false, error = null, onBackToHome = {}, onTools = {}, onOpenLimits = {},
                    onAdjustPlan = { adjusted = true })
            }
        }
        listOf(70510L, 524000L, 453490L).forEach {
            compose.onAllNodesWithText(formatMoney(it))[0].assertIsDisplayed()
        }
        capture(if (large) "plano-140" else "16-r5-planejar")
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
        val goals = VisualScene.goals
        val deposits = VisualScene.deposits
        try {
            runBlocking {
                VisualScene.seedGoals(db)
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
            capture("meta")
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
        val id = VisualScene.id
        val account = VisualScene.account
        try {
            runBlocking {
                VisualScene.seedReserve(db)
            }
            renderReference(AppTab.PLANNING, hideBar = { true }) {
                FinanceScreen(null, referencePalette = ReferencePalette.RESERVE) {
                    ReserveHeader("Reserva de emergência", december, {}, {})
                    ReserveLedgerPanel(repo, br.com.contasalfa.finance.calculateMonthlyBudget(reference, december.atDay(16)),
                        december, 1, emergencyOnly = true)
                }
            }
            compose.waitUntil(15000) { compose.onAllNodesWithText("Autonomia estimada").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("reserve-autonomy").assertIsDisplayed()
            capture("reserva")
            captureArcanumRoute(134, "reserve")
            fun sheet(label: String, title: String, index: Int) {
                compose.onNode(if (label.startsWith("Ajustar ")) hasContentDescription(label) else hasText(label)).revealControl().performClick()
                compose.onNodeWithText(title).assertIsDisplayed()
                captureArcanumRoute(index, "reserve-$index")
                compose.onNode(hasContentDescription("Voltar à tela anterior") and hasAnyAncestor(isDialog())).performClick()
                compose.waitForIdle()
            }
            sheet("Histórico da reserva", "Movimentações", 135)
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
        val sample = VisualScene.cards()
        val repository = (compose.activity.application as br.com.contasalfa.ContasAlfaApplication).cardRepository
        renderReference(AppTab.PLANNING) {
            CardsScreen(repository, sample,
                december, {}, { kotlinx.coroutines.flow.flowOf(emptyList()) },
                { kotlinx.coroutines.flow.flowOf(MonthlySummary(it, 0L, 0L, null)) }, newPurchase = {}, tools = {}, back = {})
        }
        compose.onNode(hasText("Cartão Principal") and androidx.compose.ui.test.isSelected()).assertIsDisplayed()
        capture("fatura")
        if (InstrumentationRegistry.getArguments().getString("pilot") == "after") {
            val create = compose.onNodeWithText("Novo cartão").assertIsDisplayed()
                .assertHasClickAction().assertHeightIsAtLeast(48.dp)
            check(create.fetchSemanticsNode().boundsInRoot.bottom <=
                compose.onNodeWithText("Por cartão").fetchSemanticsNode().boundsInRoot.top)
            create.performClick()
            compose.onNodeWithText("Qual o nome do cartão?").assertIsDisplayed()
            compose.onNode(hasContentDescription("Fechar") and hasAnyAncestor(isDialog())).performClick()
            compose.onNodeWithText("Novo cartão").assertIsDisplayed()
        }
        captureArcanumRoute(139, "cards-filled")
        compose.onNodeWithText("Parcelamentos").performScrollTo().performClick()
        compose.onNodeWithText("Suas compras").performScrollTo().assertIsDisplayed()
        captureArcanumRoute(140, "installments")
        compose.onNodeWithContentDescription("Voltar").revealControl().performClick()
        compose.onNodeWithText("Histórico").performScrollTo().performClick()
        compose.onNodeWithText("Histórico de faturas").revealControl()
        captureArcanumRoute(141, "annual-invoices")
    }
}
