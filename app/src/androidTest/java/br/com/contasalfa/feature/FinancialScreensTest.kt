package br.com.contasalfa.feature

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.padding
import br.com.contasalfa.app.AppBottomBar
import br.com.contasalfa.app.AppTab
import br.com.contasalfa.app.NavigationOptions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.app.ContasAlfaTheme
import br.com.contasalfa.data.CategoryLimitChange
import br.com.contasalfa.data.FixedDraft
import br.com.contasalfa.data.LimitIcon
import br.com.contasalfa.data.LedgerExpenseSource
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test

class FinancialScreensTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun capturesPrimaryCompositionsForVisualReview() {
        fun capture(name: String) {
            compose.waitForIdle()
            val bitmap = checkNotNull(
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot(),
            )
            java.io.File(compose.activity.cacheDir, "rev2-$name.png").outputStream().use {
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        compose.waitUntil(15_000) { compose.onAllNodesWithText("O mês em uma conta").fetchSemanticsNodes().isNotEmpty() }
        val app = compose.activity.application as ContasAlfaApplication
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val ids = runBlocking {
            listOf(app.financeRepository.saveTransaction(entry(250_000L, TransactionType.INCOME, today).copy(description = "Salário visual"), null, 1),
                app.financeRepository.saveTransaction(entry(50_000L, TransactionType.EXPENSE, today).copy(category = "Alimentação"), null, 1))
        }
        val fixed = runBlocking { app.planningRepository.addFixed(month, fixedDraft("Energia", 18_500L)) }
        val shopping = app.shoppingRepository
        runBlocking {
            shopping.save(br.com.contasalfa.data.ShoppingItem("Luminária", br.com.contasalfa.data.ListKind.WISH,
                14900L, "Iluminação", br.com.contasalfa.data.ListPriority.MEDIUM, "Loja de teste", "", ""))
        }
        val reviewItem = runBlocking { shopping.items.first().single { it.name == "Luminária" } }
        try {
            compose.onNodeWithTag("tab-lists").performClick()
            compose.waitUntil(15_000) { compose.onAllNodesWithText("Luminária").fetchSemanticsNodes().isNotEmpty() }
            capture("listas")
            compose.onNodeWithText("Novo item", substring = true).performClick()
            compose.waitUntil(15_000) { compose.onAllNodesWithText("O que você quer comprar?").fetchSemanticsNodes().isNotEmpty() }
            capture("formulario")
            compose.onNodeWithContentDescription("Fechar", substring = false).performClick()
            compose.onNodeWithText("Luminária").performClick()
            compose.onNodeWithText("Detalhes do item").assertIsDisplayed()
            capture("validade-item")

            compose.onNodeWithTag("tab-monthly-overview").performClick()
            compose.waitUntil(15_000) { compose.onAllNodesWithText("Resultado realizado").fetchSemanticsNodes().isNotEmpty() }
            capture("analises")
            compose.onNodeWithText("Abrir diagnóstico").performScrollTo().performClick()
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Diagnóstico do mês", substring = false).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Diagnóstico", substring = false).performScrollTo().assertIsDisplayed()
            compose.waitForIdle()
            java.io.File(compose.activity.cacheDir, "rev2-diagnostico.png").outputStream().use {
                val frame = compose.onRoot().captureToImage().asAndroidBitmap()
                check(frame.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }

            compose.onNodeWithTag("tab-transactions").performClick()
            compose.onNodeWithContentDescription("Opções do extrato").performClick()
            compose.onNodeWithText("Calendário", substring = false).performClick()
            compose.waitUntil(15_000) { compose.onAllNodesWithText("Calendário financeiro").fetchSemanticsNodes().isNotEmpty() }
            capture("calendario")

            compose.onNodeWithTag("tab-home").performClick()
            compose.waitUntil(15_000) { compose.onAllNodesWithText("O mês em uma conta").fetchSemanticsNodes().isNotEmpty() }
            capture("home")
            compose.onNodeWithText("Fixos", substring = false).performScrollTo().performClick()
            compose.waitUntil(15_000) { compose.onAllNodesWithText("Fixos e recorrências").fetchSemanticsNodes().isNotEmpty() }
            capture("fixos")
            compose.onNodeWithTag("tab-home").performClick()
            compose.onNodeWithText("Próximos vencimentos").performScrollTo()
            capture("vencimentos")
        } finally {
            runBlocking {
                shopping.delete(reviewItem)
                app.planningRepository.endFixed(month, fixed)
                ids.forEach { app.financeRepository.deleteTransaction(it) }
            }
        }
    }

    @Test
    fun capturesLedgerAndItsSheetsThroughRealNavigation() {
        val app = compose.activity.application as ContasAlfaApplication
        val today = LocalDate.now()
        val expenseName = "Mercado M02"
        val ids = runBlocking {
            listOf(
                app.financeRepository.saveTransaction(entry(100_000L, TransactionType.INCOME, today)
                    .copy(description = "Salário da comparação M02"), null, 1),
                app.financeRepository.saveTransaction(entry(35_000L, TransactionType.EXPENSE, today)
                    .copy(description = expenseName, category = "Alimentação"), null, 1),
            )
        }
        fun capture(name: String) {
            compose.waitForIdle()
            val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            val bitmap = checkNotNull(automation.takeScreenshot())
            java.io.File(compose.activity.cacheDir, "rev2-$name.png").outputStream().use {
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        try {
            compose.onNodeWithTag("tab-transactions").performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText(expenseName).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("ledger-result").assertTextEquals(formatMoney(65_000L))
            capture("extrato-navegacao")
            compose.onNodeWithText("Filtros").performScrollTo().performClick()
            compose.onNodeWithText("Filtrar lançamentos").assertIsDisplayed()
            compose.onNodeWithText("Aplicar filtros").assertIsDisplayed()
            capture("extrato-filtros")
            compose.onNodeWithText("Cancelar").assertIsDisplayed().performClick()
            compose.onNodeWithText(expenseName).performScrollTo().performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Editar lançamento").fetchSemanticsNodes().isNotEmpty()
            }
            capture("extrato-editor")
            compose.onNodeWithTag("ledger-editor-delete").performScrollTo().performClick()
            compose.onNodeWithText("Excluir lançamento?").assertIsDisplayed()
            capture("extrato-exclusao")
            compose.onNodeWithText("Excluir lançamento?").assertIsDisplayed()
        } finally {
            runBlocking { ids.forEach { app.financeRepository.deleteTransaction(it) } }
        }
    }

    @Test
    fun projectionHorizonSeparatesAccumulatedMarginFromMissingMonths() {
        val today = LocalDate.of(2026, 12, 1)
        val month = YearMonth.from(today)
        val periods = (1L..3L).map { MonthlySummary(month.plusMonths(it), 0L, 10_000L, null) }
        val projection = br.com.contasalfa.finance.ShoppingProjection(periods, today)
        compose.runOnUiThread {
            compose.activity.setContent {
                ContasAlfaTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        FinanceScreen(title = "Projeções") { FinancialProjectionCard(projection) }
                    }
                }
            }
        }
        compose.onNodeWithText("Margem livre acumulada").assertIsDisplayed()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        java.io.File(compose.activity.cacheDir, "rev2-projecoes.png").outputStream().use {
            check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
        compose.onNodeWithText("6 meses").assertIsDisplayed().performClick()
        compose.onNodeWithText("Margem acumulada indisponível. 3 de 6 meses têm base de cálculo.")
            .assertIsDisplayed()
        compose.onNodeWithText("Composição").performScrollTo().performClick()
        compose.onNodeWithText("Composição (Sankey)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Margem livre", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("100,0% da receita prevista").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun rendersSeparateSettingsBackupAndStorageCompositions() {
        val application = compose.activity.application as ContasAlfaApplication
        val screen = mutableStateOf(0)
        compose.runOnUiThread {
            compose.activity.setContent {
                ContasAlfaTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        when (screen.value) {
                            0 -> SettingsScreen(false, {}, false, {}, null,
                                onOpenData = { screen.value = 1 }, onOpenStorage = { screen.value = 2 })
                            1 -> FinanceScreen(title = "Backup e restauração") { DataSettings(application.backups) }
                            else -> FinanceScreen(title = "Dados e aplicativo") {
                                DataSettings(application.backups, storageScreen = true)
                            }
                        }
                    }
                }
            }
        }
        fun capture(name: String) {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            java.io.File(compose.activity.cacheDir, "rev2-$name.png").outputStream().use {
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        compose.onNodeWithText("PERSONALIZAÇÃO").performScrollTo().assertIsDisplayed()
        capture("ajustes")
        compose.onNodeWithText("Backup e restauração").performScrollTo().performClick()
        compose.onNodeWithText("Criar backup").assertIsDisplayed()
        compose.onNodeWithText("Restaurar").assertIsDisplayed()
        capture("backup")
        compose.runOnIdle { screen.value = 2 }
        compose.onNodeWithText("Armazenamento").assertIsDisplayed()
        capture("armazenamento")
        compose.onNodeWithText("Gerenciar dados").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun appearanceEditsBothPalettesWithoutLeavingSystemTheme() {
        var applied: Triple<Boolean, Int, Int>? = null
        compose.runOnUiThread {
            compose.activity.setContent {
                ContasAlfaTheme {
                    SettingsScreen(false, {}, false, {}, null, followsSystem = true,
                        applyAppearance = { system, _, day, night, _ -> applied = Triple(system, day, night) })
                }
            }
        }
        compose.onNodeWithText("Editar aparência").performScrollTo().performClick()
        compose.onNodeWithText("Tema e cores").performClick()
        compose.onNodeWithText("Paleta clara").performClick()
        compose.onNodeWithText("Oceano").performScrollTo().performClick()
        compose.onNodeWithText("Paleta escura").performScrollTo().performClick()
        compose.onNodeWithText("Ametista").performScrollTo().performClick()
        compose.onNodeWithText("Aplicar aparência").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(Triple(true, 0xFF126E92.toInt(), 0xFF9253AC.toInt()), applied)
        }
    }

    @Test
    fun subscriptionBreakdownChangesWithPeriodAndFiltersEndedServices() {
        val month = YearMonth.of(2026, 12)
        val active = br.com.contasalfa.data.FixedSubscription("a", "Streaming", 1, 5500, null, null, "Lazer")
        val annual = br.com.contasalfa.data.FixedSubscription("c", "Domínio", 12, 18000, null, null, "Serviços")
        val ended = br.com.contasalfa.data.FixedSubscription("b", "Arquivo antigo", 12, 24000, month, null, null)
        compose.runOnUiThread {
            compose.activity.setContent {
                ContasAlfaTheme {
                    SubscriptionsScreen(listOf(active, annual, ended), month, false, null,
                        onBack = {}, onAdd = {}, onManage = {}, onEnd = {}, onResume = {}, onHistory = {})
                }
            }
        }
        compose.onNodeWithText("Custo das assinaturas").assertIsDisplayed()
        val snapshot = compose.onRoot().captureToImage().asAndroidBitmap()
        java.io.File(compose.activity.cacheDir, "rev2-assinaturas.png").outputStream().use {
            check(snapshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
        compose.onNodeWithText("Anual").performClick()
        compose.onNodeWithText(formatMoney(active.annualCents + annual.annualCents)).assertIsDisplayed()
        compose.onNodeWithTag("subscription-cost-c").performScrollTo().assertIsDisplayed()
            .assertTextEquals(formatMoney(annual.annualCents))
        compose.onNodeWithText("Encerradas").performScrollTo().performClick()
        compose.onNodeWithText("Arquivo antigo").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Detalhes").performScrollTo().performClick()
        compose.onNodeWithText("Reativar assinatura").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun walletDistinguishesCurrentInvoiceFromTotalCreditAndOpensInstallments() {
        val month = YearMonth.now()
        val card = br.com.contasalfa.data.BankCard("wallet-card", "Cartão da carteira", 0xff2b3350L, 23, 5, 100_000L, idealUsagePercent = 40)
        val purchase = br.com.contasalfa.data.CardPurchase(
            "wallet-purchase", card.id, 60_000L, 3, month.atDay(1).toEpochDay(),
            month.toString(), "Notebook", "Tecnologia",
        )
        val repository = (compose.activity.application as ContasAlfaApplication).cardRepository
        compose.runOnUiThread {
            compose.activity.setContent {
                ContasAlfaTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        CardsScreen(
                            repository = repository,
                            data = br.com.contasalfa.data.CardSnapshot(cards = listOf(card), purchases = listOf(purchase)),
                            month = month,
                            changeMonth = {},
                            commitments = { kotlinx.coroutines.flow.flowOf(emptyList()) },
                            summary = { kotlinx.coroutines.flow.flowOf(MonthlySummary(it, 0L, 0L, null)) },
                            newPurchase = {},
                            back = {},
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Cartão da carteira").assertIsDisplayed()
        val snapshot = compose.onRoot().captureToImage().asAndroidBitmap()
        java.io.File(compose.activity.cacheDir, "rev2-cartoes.png").outputStream().use {
            check(snapshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
        compose.onNodeWithText("Fatura · ${monthLabel(month)}").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("card-current-invoice-total").performScrollTo().assertIsDisplayed().assertTextEquals(formatMoney(20_000L))
        compose.onNodeWithText("Crédito comprometido agora").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("card-credit-exposure-used").performScrollTo().assertIsDisplayed().assertTextEquals(formatMoney(60_000L))
        compose.onNodeWithText("Uso ideal: 40%").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Gerenciar fatura").performScrollTo().performClick()
        compose.onNodeWithTag("card-invoice-management").assertIsDisplayed()
        val invoicePanel = compose.onNodeWithTag("card-invoice-management").captureToImage().asAndroidBitmap()
        java.io.File(compose.activity.cacheDir, "rev2-cartoes-fatura.png").outputStream().use {
            check(invoicePanel.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
        compose.onNodeWithText("Composição").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ver lançamentos").performScrollTo().performClick()
        compose.onNode(hasText("Notebook") and hasAnyAncestor(hasTestTag("card-invoice-management")))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pagamentos e estornos").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Fechar painel").performScrollTo().performClick()
        compose.onNodeWithText("Parcelamentos", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Suas compras").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Notebook").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun categoryLimitSelectionKeepsTheGeneralBudgetAndShowsTheCorrectOverage() {
        val month = YearMonth.now()
        val limits = listOf("Alimentação" to 50_000L, "Transporte" to 20_000L, "Lazer" to 8_000L, "Outros" to 22_000L)
            .map { (name, cents) -> br.com.contasalfa.data.CategoryLimit(month.toString(), name, cents, LimitIcon.GENERAL.name) }
        val entries = listOf("Alimentação" to 32_000L, "Transporte" to 18_000L, "Lazer" to 10_000L, "Outros" to 500L)
            .map { (name, cents) ->
                TransactionEntity(cents, name, TransactionType.EXPENSE, month.atDay(1).toEpochDay(), name)
            }
        compose.runOnUiThread {
            compose.activity.setContent {
                ContasAlfaTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        PlanningScreen(
                            summary = MonthlySummary(month, spentCents = 60_500L, incomeCents = 120_000L,
                                limitCents = 100_000L, categoryLimitBaseCents = 100_000L,
                                categoryLimitUsedCents = 60_500L, categoryLimitRemainingCents = 41_500L),
                            limits = limits, transactions = entries, fixed = emptyList(), categories = limits.map { it.name },
                            onMonth = {}, onSaveLimit = { _, _ -> }, showLimits = false, onStatementPaid = {},
                            onSaveSavings = { _, _ -> }, onFixedPaid = { _, _ -> }, onEndFixed = {}, onCreateFixed = {},
                            saving = false, error = null, onBackFromLimits = {},
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Orçamento de gastos").assertIsDisplayed()
        fun capture(name: String) {
            val snapshot = compose.onRoot().captureToImage().asAndroidBitmap()
            java.io.File(compose.activity.cacheDir, "rev2-$name.png").outputStream().use {
                check(snapshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        capture("limites")
        compose.onNode(
            hasText("Lazer") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        ).performScrollTo().performClick()
        compose.onNodeWithText("Ver geral").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Excedido: ${formatMoney(2_000L)}")[0].performScrollTo().assertIsDisplayed()
        capture("limites-categoria")
        compose.onNodeWithText("Ver geral").performScrollTo().performClick()
        compose.onNodeWithText("Orçamento de gastos").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun goalsAndEmergencyCoverageUseSeparateBalances() {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            compose.activity.applicationContext, br.com.contasalfa.data.ContasAlfaDatabase::class.java,
        ).build()
        val month = YearMonth.now()
        val day = month.atDay(1).toEpochDay()
        val reserveId = br.com.contasalfa.data.EMERGENCY_RESERVE_ID
        val reserve = br.com.contasalfa.data.ReserveAccount(
            reserveId, "Reserva de emergência", 600_000L, 30_000L, "HIGH", "ACTIVE", null,
            essentialMonthlyCents = 100_000L,
        )
        val goal = br.com.contasalfa.data.ReserveAccount(
            "fixture-goal", "Impressora 3D", 250_000L, 15_000L, "MEDIUM", "ACTIVE", null,
        )
        val repository = br.com.contasalfa.data.ReserveLedgerRepository(db, br.com.contasalfa.data.FinanceRepository(db))
        val showReserve = mutableStateOf(false)
        try {
            runBlocking {
                val dao = db.reserveLedgerDao()
                dao.save(reserve)
                dao.save(goal)
                dao.insert(listOf(
                    br.com.contasalfa.data.ReserveMovement("fixture-reserve", reserveId, day, 300_000L),
                    br.com.contasalfa.data.ReserveMovement("fixture-goal-deposit", goal.id, day, 75_000L),
                ))
            }
            compose.runOnUiThread {
                compose.activity.setContent {
                    ContasAlfaTheme {
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                            val budget = calculateMonthlyBudget(MonthlySummary(month, 0L, 0L, null), month.atDay(1))
                            FinanceScreen(title = if (showReserve.value) "Reserva de emergência" else "Metas") {
                                ReserveLedgerPanel(repository, budget, month, 1, emergencyOnly = showReserve.value)
                            }
                        }
                    }
                }
            }
            awaitText("Total reservado para metas")
            compose.onNodeWithText("Total reservado para metas").performScrollTo().assertIsDisplayed()
            fun capture(name: String) {
                val snapshot = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(compose.activity.cacheDir, "rev2-$name.png").outputStream().use {
                    check(snapshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
            }
            capture("metas")
            compose.onNodeWithText("30% concluído", substring = true).performScrollTo().assertIsDisplayed()
            compose.runOnIdle { showReserve.value = true }
            awaitText("Sua proteção")
            compose.onNodeWithText("Sua proteção").performScrollTo().assertIsDisplayed()
            capture("reserva")
            compose.onNodeWithTag("reserve-autonomy").performScrollTo().assertIsDisplayed()
                .assertTextEquals("3 meses")
            compose.onNodeWithTag("reserve-target-coverage").performScrollTo().assertIsDisplayed()
                .assertTextEquals("6 meses")
        } finally {
            compose.runOnUiThread { compose.activity.setContent {} }
            db.close()
        }
    }

    @Test
    fun cardShortcutOpensEditorInCreditWithTheSelectedCard() {
        val card = br.com.contasalfa.data.BankCard("wallet-card", "Cartão da carteira", 0xff2b3350L, 23, 5, 100_000L)
        compose.runOnUiThread {
            compose.activity.setContent {
                ContasAlfaTheme {
                    Box(Modifier.verticalScroll(rememberScrollState())) {
                        TransactionEditorScreen(
                            transaction = null,
                            initialType = TransactionType.EXPENSE,
                            onSave = { _, _, _, _, _, _, _ -> error("Expected the card purchase route") },
                            onDelete = null,
                            onCancel = {},
                            saving = false,
                            error = null,
                            cards = listOf(card),
                            initialCardId = card.id,
                            onSaveCard = { _, _, _, _, _, _ -> },
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Nova compra no crédito").assertIsDisplayed()
        compose.onNodeWithText("Cartão da carteira").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Primeiro vencimento · DD/MM/AAAA").assertDoesNotExist()
    }

    @Test
    fun ledgerSummaryUsesTheVisibleEntriesAndRecoversTheMonthlyResult() {
        val date = LocalDate.of(2026, 11, 12)
        val entries = listOf(
            TransactionEntity(100_000, "Salário", TransactionType.INCOME, date.toEpochDay(), "Outros", id = 1),
            TransactionEntity(30_000, "Mercado", TransactionType.EXPENSE, date.toEpochDay(), "Outros", id = 2),
            TransactionEntity(5_000, "Café", TransactionType.EXPENSE, date.toEpochDay(), "Outros", id = 3),
        )
        compose.runOnUiThread {
            compose.activity.setContent {
                ContasAlfaTheme {
                    Scaffold(bottomBar = { AppBottomBar(AppTab.EXTRACT, NavigationOptions()) {} }) { inset ->
                        TransactionsScreen(entries, {}, month = YearMonth.from(date),
                            modifier = Modifier.padding(inset), onMonthChange = {}, onTools = {},
                            expenseSources = mapOf(2L to LedgerExpenseSource.EVERYDAY, 3L to LedgerExpenseSource.SHOPPING))
                    }
                }
            }
        }

        val monthScope = compose.onNodeWithText("Todas as movimentações do mês")
        monthScope.assertIsDisplayed()
        compose.onNodeWithTag("ledger-result").assertTextEquals(formatMoney(65_000))

        val capture = compose.onRoot().captureToImage().asAndroidBitmap()
        java.io.File(compose.activity.cacheDir, "rev2-extrato.png").outputStream().use {
            check(capture.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
        compose.onNodeWithContentDescription("Buscar lançamentos").performClick()
        compose.onNodeWithTag("ledger-search").performScrollTo().performTextReplacement("cafe")
        compose.onNodeWithText("Filtros ativos: Busca: cafe").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ledger-result").assertTextEquals(formatMoney(-5_000))
        compose.onNodeWithText("Mercado").assertDoesNotExist()

        compose.onNodeWithText("Limpar filtros").performScrollTo().performClick()
        monthScope.performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ledger-result").assertTextEquals(formatMoney(65_000))

        compose.onNodeWithText("Filtros").performScrollTo().performClick()
        compose.onNodeWithText("Compras").performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").assertIsDisplayed().performClick()
        monthScope.performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Filtros").performScrollTo().performClick()
        compose.onNodeWithText("Compras").performScrollTo().performClick()
        compose.onNodeWithText("Aplicar filtros").assertIsDisplayed().performClick()
        compose.onNodeWithText("Filtros ativos: Compras").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ledger-result").assertTextEquals(formatMoney(-5_000))
    }

    @Test
    fun pendingFixedChangesForecastWithoutMovingHomeDial() {
        val app = compose.activity.application as ContasAlfaApplication
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val previousMascot = runBlocking {
            app.preferencesRepository.mascotEnabled.first().also { app.preferencesRepository.setMascotEnabled(true) }
        }
        val transactions = runBlocking {
            listOf(
                app.financeRepository.saveTransaction(entry(300_000L, TransactionType.INCOME, today), null, 1),
                app.financeRepository.saveTransaction(entry(60_000L, TransactionType.EXPENSE, today), null, 1),
            )
        }
        val fixedName = "Aluguel da regressão"
        var fixedId: String? = null
        try {
            val firstDial = waitForDial(80)
            val portrait = compose.onNode(
                hasContentDescription("Gojo") and hasAnyAncestor(hasStateDescription("80% da sobra disponível")),
                useUnmergedTree = true,
            )
            val portraitBounds = portrait.fetchSemanticsNode().boundsInRoot
            val dialBounds = firstDial.fetchSemanticsNode().boundsInRoot
            awaitAmount(240_000L)

            val id = runBlocking {
                app.planningRepository.addFixed(month, fixedDraft(fixedName, 80_000L))
            }
            fixedId = id
            awaitText("Valor comprometido")
            awaitAmount(80_000L)
            awaitAmount(160_000L)

            val pendingDial = waitForDial(80)
            assertEquals(dialBounds, pendingDial.fetchSemanticsNode().boundsInRoot)
            assertEquals(portraitBounds, portrait.fetchSemanticsNode().boundsInRoot)
            awaitAmount(240_000L)

            compose.onNodeWithText("Detalhes de contas e cartões").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Detalhes de $fixedName").performScrollTo().performClick()
            awaitText("Previsto originalmente")
            compose.onNode(hasText("Valor efetivo") and hasSetTextAction()).performScrollTo()
                .performTextReplacement("300,00")
            compose.onNodeWithText("Parcial").performScrollTo().performClick()
            compose.onNodeWithText("Registrar parcial").performScrollTo().performClick()
            waitForDial(70).performScrollTo().assertIsDisplayed()
            awaitAmount(50_000L)
            awaitAmount(160_000L)

            compose.onNodeWithContentDescription("Marcar como pago: $fixedName").performScrollTo().performClick()
            waitForDial(53).performScrollTo().assertIsDisplayed()
            awaitAmount(160_000L)
            compose.onNode(hasText("Saldo previsto") and hasAnyAncestor(hasTestTag("home-forecast")))
                .performScrollTo().assertIsDisplayed()

            compose.onNodeWithContentDescription("Reabrir pagamento: $fixedName").performScrollTo().performClick()
            waitForDial(80).performScrollTo().assertIsDisplayed()
            awaitAmount(240_000L)
            awaitAmount(160_000L)
        } finally {
            runBlocking {
                fixedId?.let {
                    app.planningRepository.revertPayment(month, it, today)
                    app.planningRepository.endFixed(month, it)
                }
                transactions.forEach { app.financeRepository.deleteTransaction(it) }
                app.preferencesRepository.setMascotEnabled(previousMascot)
            }
        }
    }

    @Test
    fun homeDistinguishesCashAndForecastAndPlanningShowsTheShortfall() {
        val app = compose.activity.application as ContasAlfaApplication
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val income = runBlocking {
            app.financeRepository.saveTransaction(entry(100_000L, TransactionType.INCOME, today), null, 1)
        }
        val plan = app.planningRepository
        val fixedIds = runBlocking {
            listOf(
                plan.addFixed(month, fixedDraft("Despesa do plano de teste", 120_000L)),
                plan.addFixed(month, fixedDraft("Renda futura de teste", 90_000L, income = true)),
            )
        }
        val limit = CategoryLimitChange(
            previous = null,
            name = "Limite da regressão",
            cents = 60_000L,
            icon = LimitIcon.GENERAL,
        )
        try {
            runBlocking {
                app.financeRepository.setSavings(month, target = 20_000L, saved = 0L)
                plan.saveLimits(month, listOf(limit))
            }
            awaitAmount(120_000L)
            compose.onNodeWithText("Quanto posso gastar?").performScrollTo().performClick()
            awaitText("Disponibilidade para gastos")
            compose.onNodeWithText("Disponível agora").performScrollTo().assertIsDisplayed()
            awaitText("Com o dinheiro que já entrou")
            awaitAmount(0L)
            awaitText("Déficit com o dinheiro já recebido · ${formatMoney(40_000L)}")
            compose.onNodeWithText("Disponibilidade projetada").performScrollTo().assertIsDisplayed()
            awaitText("Se as entradas previstas forem recebidas")
            awaitAmount(50_000L)
            awaitText("por semana", substring = true)
            compose.onNodeWithText("Fechar").performScrollTo().performClick()

            compose.onNodeWithTag("tab-planning").performClick()
            awaitText("Planejamento mensal")
            listOf(
                "Entradas previstas",
                "Cartões e parcelas",
                "Dinheiro a guardar",
                "Limites de gastos",
                "Déficit no plano",
            ).forEach { label -> awaitText(label) }
            compose.onNodeWithText("Seu plano passa ${formatMoney(10_000L)} da renda prevista")
                .performScrollTo().assertIsDisplayed()
            compose.onNode(
                hasText("Alertas do plano") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
            ).performScrollTo().assertIsDisplayed()
        } finally {
            runBlocking {
                plan.saveLimits(month, listOf(limit.copy(previous = limit.name, cents = null)))
                app.financeRepository.setSavings(month, target = null, saved = 0L)
                fixedIds.forEach { plan.endFixed(month, it) }
                app.financeRepository.deleteTransaction(income)
            }
        }
    }

    private fun waitForDial(percent: Int) = hasStateDescription("$percent% da sobra disponível").let { description ->
        compose.waitUntil(10_000L) {
            compose.onAllNodes(description, useUnmergedTree = true).fetchSemanticsNodes().size == 1
        }
        compose.onNode(description, useUnmergedTree = true)
    }

    private fun awaitText(label: String, substring: Boolean = false) {
        compose.waitUntil(10_000L) {
            compose.onAllNodesWithText(label, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitAmount(cents: Long) = awaitText(formatMoney(cents))

    private fun entry(cents: Long, type: TransactionType, date: LocalDate) =
        TransactionEntity(cents, "Lançamento da regressão", type, date.toEpochDay(), "Categoria da regressão")

    private fun fixedDraft(name: String, cents: Long, income: Boolean = false) =
        FixedDraft(
            name = name,
            cents = cents,
            income = income,
            dueDay = 28,
            card = "",
            method = null,
            firstInstallment = null,
            totalInstallments = null,
        )
}

class BudgetDialRenderingTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun pendingFixedLeavesArcAndPortraitPixelsUnchanged() {
        val month = YearMonth.of(2026, 11)
        val today = month.atDay(25)
        val base = MonthlySummary(month, 60_000, 300_000, null)
        val summary = mutableStateOf(base)
        compose.runOnIdle {
            compose.activity.setContent {
                ContasAlfaTheme {
                    // Keep the backdrop fixed. The real panel's decorative gradient
                    // follows its height as the comment and obligation count change.
                    Box(Modifier.fillMaxWidth().background(Color.Black)) {
                        val status = calculateMonthlyBudget(summary.value, today)
                        BudgetDial(status, status.mascot)
                    }
                }
            }
        }

        val dial = compose.onNode(hasStateDescription("80% da sobra disponível"), useUnmergedTree = true)
        val before = dial.captureToImage()
        compose.runOnIdle {
            summary.value = base.copy(pendingFixedCents = 80_000, plannedFixedCents = 80_000, pendingFixedCount = 1)
        }
        val after = dial.captureToImage()

        assertEquals(before.width, after.width)
        assertEquals(before.height, after.height)
        assertArrayEquals(pixels(before), pixels(after))
    }

    private fun pixels(image: ImageBitmap): IntArray =
        IntArray(image.width * image.height).also { image.readPixels(it) }
}
