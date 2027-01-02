package br.com.contasalfa.data

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.app.ContasAlfaApp
import br.com.contasalfa.finance.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test

class MovementJourneyTest {
    @get:Rule(order = 0) val clock = SceneClock()
    @get:Rule(order = 1) val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as ContasAlfaApplication
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val form = hasAnyAncestor(hasTestTag("registration-form"))

    private fun enter(route: String, includeReserve: Boolean = true, prepare: suspend () -> Unit = {}) {
        org.junit.Assume.assumeTrue(ui.activity.packageName == "br.com.contasalfa.cadastros.test" &&
            InstrumentationRegistry.getArguments().getString("structure") == "disposable")
        runBlocking { VisualScene.populate(app, includeReserve); prepare() }
        lateinit var nav: NavHostController
        ui.runOnUiThread {
            ui.activity.setContent {
                val controller = rememberNavController()
                SideEffect { nav = controller }
                StartupTheme { ContasAlfaApp(nav = controller) }
            }
        }
        ui.waitForIdle()
        ui.runOnIdle { nav.navigate(route) }
    }

    private fun find(match: SemanticsMatcher): SemanticsNodeInteraction {
        ui.waitUntil(12000) { ui.onAllNodes(match).fetchSemanticsNodes().size == 1 }
        return ui.onNode(match)
    }
    private fun tap(text: String) = find(hasText(text) and hasClickAction()).performScrollTo().assertIsDisplayed().performClick()
    private fun choose(key: String) = find(hasTestTag("registration-choice-$key")).performScrollTo().assertIsDisplayed().performClick()
    private fun action(text: String) = find(form and hasText(text) and hasClickAction()).assertIsDisplayed()
    private fun amount(raw: String) = find(form and hasSetTextAction()).performTextReplacement(raw)
    private fun capture(key: String) {
        ui.waitForIdle()
        Thread.sleep(350)
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        java.io.File(ui.activity.cacheDir, "movement-$key.jpg").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it))
        }
        bitmap.recycle()
    }

    @Test fun invoice() {
        enter("cards")
        fun invoice() = runBlocking {
            val snapshot = app.cardRepository.state.first()
            snapshot.invoice(snapshot.cards.first { it.id == "primary" }, VisualScene.december)
        }
        val before = invoice()
        tap("Gerenciar fatura")
        find(hasTestTag("card-invoice-management")).assertIsDisplayed()
        capture("manage")
        tap("Pagamentos e estornos")
        find(form and hasText("Qual fatura você vai pagar?")).assertIsDisplayed()
        find(hasTestTag("registration-choice-primary") and
            hasText("Em aberto · ${formatMoney(before.remainingCents)}")).assertIsDisplayed()
        capture("bills")
        choose("primary")
        find(form and hasText("Quanto vai pagar?")).assertIsDisplayed()
        find(hasTestTag("registration-choice-other") and
            hasText("Digitar e conferir o saldo restante")).assertIsDisplayed()
        capture("payment-kind")
        choose("other")
        amount("9999,00")
        action("Continuar").assertIsNotEnabled()
        find(form and hasText("O pagamento ultrapassa", substring = true)).performScrollTo().assertIsDisplayed()
        amount("25,90")
        find(form and hasText(formatMoney(before.remainingCents - 2590))).performScrollTo().assertIsDisplayed()
        capture("payment-value")
        action("Continuar").assertIsEnabled().performClick()
        find(form and hasText("Pagamento de hoje")).assertIsDisplayed()
        capture("payment-review")
        action("Registrar pagamento").performClick()
        find(form and hasText("Pagamento registrado")).assertIsDisplayed()
        find(form and hasText(formatMoney(2590))).assertIsDisplayed()
        capture("payment-receipt")
        check(invoice().remainingCents == before.remainingCents - 2590)
        action("Desfazer").performClick()
        action("Registrar pagamento")
        check(invoice().remainingCents == before.remainingCents)
    }

    @Test fun invoiceDecisions() {
        enter("cards")
        fun bill() = runBlocking {
            val data = app.cardRepository.state.first()
            data.invoice(data.cards.first { it.id == "primary" }, VisualScene.december)
        }
        val before = bill()
        fun back() = find(hasText("Voltar") and hasClickAction()).assertIsDisplayed().performClick()
        tap("Gerenciar fatura")
        tap("Registrar pagamento antecipado")
        find(hasText("Saldo após o pagamento")).assertIsDisplayed()
        val field = hasText("Valor pago") and hasSetTextAction()
        find(field).performScrollTo().performTextReplacement("99999,00")
        find(hasText("Registrar pagamento") and hasClickAction()).assertIsNotEnabled()
        find(field).performTextReplacement("20,00")
        find(hasText(formatMoney(before.remainingCents - 2000))).performScrollTo().assertIsDisplayed()
        capture("early")
        back()
        tap("Confirmar valor")
        find(hasText("Compras lançadas")).assertIsDisplayed()
        capture("bank")
        back()
        tap("Corrigir valor da fatura")
        find(hasText("Total atual")).assertIsDisplayed()
        capture("adjust")
        find(hasContentDescription("Fechar painel")).performClick()
        tap("Fechar e travar")
        find(hasText("Após o fechamento")).assertIsDisplayed()
        capture("lock")
        find(hasClickAction() and hasText("Fechar e travar")).performClick()
        ui.waitUntil(12000) { bill().locked }
        tap("Gerenciar fatura")
        tap("Reabrir fatura")
        find(hasText("Após reabrir")).assertIsDisplayed()
        capture("reopen")
        find(hasClickAction() and hasText("Reabrir fatura")).performClick()
        ui.waitUntil(12000) { !bill().locked }
        check(bill().total == before.total && bill().payments == before.payments &&
            bill().remainingCents == before.remainingCents)
    }

    @Test fun settlement() {
        enter("cards")
        fun bill() = runBlocking {
            val data = app.cardRepository.state.first()
            data.invoice(data.cards.first { it.id == "primary" }, VisualScene.december)
        }
        val before = bill()
        tap("Gerenciar fatura")
        tap("Pagamentos e estornos")
        choose("primary")
        choose("total")
        find(form and hasText(formatMoney(0))).performScrollTo().assertIsDisplayed()
        action("Registrar pagamento").performClick()
        find(form and hasText("Pagamento registrado")).assertIsDisplayed()
        find(form and hasText(formatMoney(before.remainingCents))).assertIsDisplayed()
        capture("settled")
        check(bill().paid && bill().remainingCents == 0L)
        action("Desfazer").performClick()
        action("Registrar pagamento")
        check(bill().remainingCents == before.remainingCents)
    }

    @Test fun duplicate() {
        enter("cards")
        tap("Gerenciar fatura")
        tap("Pagamentos e estornos")
        choose("primary")
        choose("other")
        amount("25,90")
        action("Continuar").assertIsEnabled().performClick()
        action("Registrar pagamento").performClick()
        find(form and hasText("Pagamento registrado")).assertIsDisplayed()
        val paid = runBlocking { app.database.planningDao().recordedPayments().toSet() }
        action("Cadastrar outro").performClick()
        choose("primary")
        find(form and hasText("Já existe um pagamento hoje", substring = true)).performScrollTo().assertIsDisplayed()
        action("Continuar").assertIsNotEnabled()
        capture("duplicate")
        tap("Histórico e ajustes de pagamento")
        find(hasText("Pagamento · Cartão Principal")).assertIsDisplayed()
        val field = hasSetTextAction() and hasText("Valor efetivo")
        find(field).performScrollTo().performTextReplacement("12,00")
        tap("Estornar movimento de 16/12/2026")
        find(hasText("Valor a estornar") and hasText(formatMoney(2590L))).performScrollTo().assertIsDisplayed()
        capture("card-reverse")
        find(hasText("Manter movimento") and hasClickAction()).assertIsDisplayed().performClick()
        find(field).performScrollTo().assertTextContains("12,00")
        tap("Editar movimento de 16/12/2026")
        find(hasText("Movimento de 16/12/2026")).performScrollTo().assertIsDisplayed()
        capture("edit-payment")
        find(hasText("Voltar") and hasClickAction()).performClick()
        find(field).assertTextContains("12,00")
        check(runBlocking { app.database.planningDao().recordedPayments().toSet() } == paid)
    }

    @Test fun simulation() {
        enter("general-simulator")
        fun scenarios() = runBlocking { app.scenarioStore.scenarios.first() }
        fun ledger() = runBlocking { app.financeRepository.observeTransactions(VisualScene.december).first().toSet() }
        val original = scenarios()
        val financial = ledger()
        val create = hasText("Criar cenário") and hasClickAction() and isEnabled()
        find(create).performScrollTo().assertIsDisplayed()
        capture("sim-start")
        find(create).performClick()
        find(form and hasText("Como se chama o cenário?")).assertIsDisplayed()
        capture("sim-name")
        amount("Estudo local")
        action("Continuar").performClick()
        find(hasTestTag("registration-choice-6")).performScrollTo().assertIsDisplayed()
        capture("sim-duration")
        choose("6")
        find(form and hasText("Período disponível")).performScrollTo().assertIsDisplayed()
        find(form and hasText("Horizonte solicitado") and hasText("6 meses")).performScrollTo().assertIsDisplayed()
        find(form and hasText("Cobertura")).performScrollTo().assertIsDisplayed()
        capture("sim-review")
        check(scenarios() == original)
        action("Salvar").performClick()
        find(form and hasText("Salvo!")).assertExists()
        find(form and hasText("Cobertura")).performScrollTo().assertIsDisplayed()
        capture("sim-saved")
        action("Concluir").performClick()
        fun current() = scenarios().single { item -> original.none { it.id == item.id } }
        check(current().displayHorizon == 6)
        val first = current().reference.margins.keys.minOrNull()!!
        find(hasText("Impacto líquido")).performScrollTo().assertIsDisplayed()
        capture("sim-detail")
        tap("+ Nova hipótese")
        find(form and hasText("Qual a hipótese?")).assertIsDisplayed()
        capture("hypothesis-name")
        amount("Curso")
        action("Continuar").performClick()
        find(hasTestTag("registration-choice-purchase")).performScrollTo().assertIsDisplayed()
        capture("hypothesis-kind")
        choose("purchase")
        find(form and hasText("Qual o valor?")).assertExists()
        amount("120")
        capture("hypothesis-cost")
        action("Continuar").performClick()
        find(hasTestTag("registration-choice-$first")).performScrollTo().assertIsDisplayed()
        capture("hypothesis-month")
        choose(first.toString())
        find(form and hasText("Após a hipótese")).performScrollTo().assertIsDisplayed()
        capture("hypothesis-review")
        check(current().changes.isEmpty())
        action("Salvar").performClick()
        find(form and hasText("Variação")).performScrollTo().assertIsDisplayed()
        capture("hypothesis-receipt")
        action("Concluir").performClick()
        check(current().changes.single().deltaCents == -12000L)
        val course = hasText("Curso") and isToggleable()
        find(course).performScrollTo().assertIsDisplayed().assertIsOn().performClick()
        ui.waitUntil(12000) { !current().changes.single().enabled }
        find(course and isEnabled()).performScrollTo().assertIsOff()
        capture("hypothesis-off")
        tap("Editar")
        find(hasText("A hipótese continuará", substring = true)).performScrollTo().assertIsDisplayed()
        capture("hypothesis-paused-edit")
        find(hasText("Valor") and hasSetTextAction()).performScrollTo().performTextReplacement("145")
        find(hasText("Variação pontual")).performScrollTo().assertIsDisplayed()
        capture("hypothesis-edited")
        tap("Salvar hipótese")
        ui.waitUntil(12000) { current().changes.single().deltaCents == -14500L }
        check(!current().changes.single().enabled)
        find(course and isEnabled()).performScrollTo().assertIsOff().performClick()
        ui.waitUntil(12000) { current().changes.single().enabled }
        find(course and isEnabled()).assertIsOn()
        tap("Remover")
        find(hasText("Remover hipótese?")).assertIsDisplayed()
        capture("hypothesis-removal")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(current().changes.single().description == "Curso")
        tap("Simular aquisição")
        find(hasText("Custo da compra") and hasSetTextAction()).performScrollTo().performTextReplacement("300")
        tap("Adicionar cartão")
        tap("3×")
        find(hasText("Saldo para este cartão")).performScrollTo().assertIsDisplayed()
        capture("purchase-split")
        find(hasText("Custo com juros")).performScrollTo().assertIsDisplayed()
        capture("purchase-quote")
        tap("Salvar aquisição simulada")
        ui.waitUntil(12000) { current().changes.size == 2 }
        val purchase = checkNotNull(current().changes.last().purchase)
        check(purchase.cards.single().count == 3 && purchase.quote().totalCents == 30000L)
        find(hasTestTag("edit-hypothesis-1") and isEnabled()).performScrollTo().performClick()
        find(hasText("Custo salvo com juros")).performScrollTo().assertIsDisplayed()
        val total = hasText("Total") and hasAnyAncestor(hasTestTag("purchase-requote"))
        find(total and hasText(formatMoney(30000))).assertExists()
        find(hasText("Salvar aquisição simulada") and hasClickAction()).assertIsEnabled()
        find(hasText(formatMoney(30000)) and hasAnyAncestor(hasTestTag("previous-purchase"))).performScrollTo().assertIsDisplayed()
        capture("purchase-original")
        find(hasText("Custo da compra") and hasSetTextAction()).performScrollTo().performTextReplacement("360")
        find(total and hasText(formatMoney(36000))).performScrollTo().assertIsDisplayed()
        capture("purchase-updated")
        tap("Cancelar")
        find(hasTestTag("edit-hypothesis-1") and isEnabled()).assertExists()
        check(current().changes.last().purchase == purchase)
        check(ledger() == financial)
        tap("Renomear cenário")
        val name = hasText("Nome do cenário") and hasSetTextAction()
        find(name).performTextReplacement("")
        find(hasText("Salvar nome") and hasClickAction()).assertIsNotEnabled()
        capture("sim-rename")
        find(name).performTextReplacement("Curso de teste")
        find(hasText("Salvar nome") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(12000) { current().name == "Curso de teste" }
        tap("Excluir cenário")
        find(hasText("Excluir cenário?")).assertIsDisplayed()
        capture("sim-removal")
        find(hasText("Excluir") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(12000) { scenarios() == original }
        check(ledger() == financial)
    }

    private val billMonth = VisualScene.december.plusMonths(1)
    private fun openSandbox() {
        val start = VisualScene.december
        val ref = ScenarioReference(start.atDay(1).toEpochDay(),
            (0L..5L).associate { start.plusMonths(it) to 100000L },
            cardBills = listOf(ScenarioBill("demo", "Fatura laboratório", billMonth.atDay(5), 35000,
                listOf(ScenarioBillPart("part", "Óculos", 9000)))),
            officialSources = listOf(ScenarioOfficialSource("freela", "Tradução", ScenarioSourceType.INCOME,
                start, start.atDay(21), 40000)))
        enter("general-simulator") {
            app.scenarioStore.save(FinancialScenario("visual-scenario", "Teste isolado", ref))
        }
        val open = hasTestTag("open-scenario-visual-scenario") and hasText("Abrir") and hasClickAction()
        find(open).performScrollTo().assertIsDisplayed().assertIsEnabled()
        fun checkWindow() {
            val group = hasAnyAncestor(hasTestTag("scenario-coverage"))
            find(group and hasText("6 de 12 meses com base")).performScrollTo().assertIsDisplayed()
            find(group and hasText("Fora do período da referência: 6")).performScrollTo().assertIsDisplayed()
        }
        checkWindow()
        find(open).performScrollTo().assertIsDisplayed()
        capture("scenario-open")
        find(open).performClick()
        find(hasText("Cenários (1)") and hasClickAction()).performScrollTo().assertIsDisplayed()
        checkWindow()
        capture("scenario-active")
    }

    private fun sandbox() = runBlocking { app.scenarioStore.scenarios.first().single() }

    @Test fun simulatedBill() {
        openSandbox()
        tap("Simular antecipação de fatura")
        tap("Fatura laboratório")
        find(hasText("Óculos", substring = true) and hasClickAction()).performScrollTo().performClick()
        tap("Fatura laboratório")
        find(hasText("7 d antes", substring = true) and hasClickAction()).performScrollTo().performClick()
        find(hasText("Desembolso antecipado")).performScrollTo().assertIsDisplayed()
        capture("advance-cross")
        tap("Salvar antecipação")
        ui.waitUntil(12000) { sandbox().changes.singleOrNull()?.advance?.cents == 9000L }
        val saved = sandbox()
        check(saved.changes.single().advance?.date == billMonth.atDay(5).minusDays(7))
        tap("Editar")
        find(hasText("1 d antes", substring = true) and hasClickAction()).performScrollTo().performClick()
        find(hasText("Pagamento simulado")).performScrollTo().assertIsDisplayed()
        find(hasText("04/01/2027")).performScrollTo().assertIsDisplayed()
        find(hasText(formatMoney(9000)) and hasAnyAncestor(hasTestTag("advance-same-month"))).performScrollTo().assertIsDisplayed()
        capture("advance-same")
        tap("Cancelar")
        find(hasText("Editar") and isEnabled()).assertExists()
        check(sandbox() == saved)
    }

    @Test fun partialReference() {
        org.junit.Assume.assumeTrue(ui.activity.packageName == "br.com.contasalfa.cadastros.test" &&
            InstrumentationRegistry.getArguments().getString("structure") == "disposable")
        val month = VisualScene.december
        val ref = ScenarioReference(VisualScene.today.toEpochDay(),
            (0L..5L).associate { month.plusMonths(it) to if (it == 3L) null else 0L })
        val store = app.scenarioStore
        ui.runOnUiThread {
            ui.activity.setContent {
                StartupTheme { br.com.contasalfa.feature.GeneralSimulatorScreen(store, ref) }
            }
        }
        tap("Novo cenário")
        amount("Referência parcial")
        action("Continuar").performClick()
        val requested = hasTestTag("registration-choice-12")
        find(requested and hasText("5 de 12 meses com base", substring = true)).performScrollTo().assertIsDisplayed()
        capture("partial-options")
        choose("12")
        val coverage = form and hasText("Cobertura") and hasText("5 de 12 meses com base")
        find(coverage).performScrollTo().assertIsDisplayed()
        find(form and hasText("O cenário mantém", substring = true)).performScrollTo().assertIsDisplayed()
        capture("partial-review")
        action("Salvar").performClick()
        find(form and hasText("Salvo!")).assertExists()
        find(coverage).performScrollTo().assertIsDisplayed()
        action("Concluir").performClick()
        val saved = runBlocking { store.scenarios.first().single() }
        check(saved.displayHorizon == 12 && saved.reference.margins == ref.margins)
        find(hasText("Meses sem margem no período: 1", substring = true)).performScrollTo().assertIsDisplayed()
        capture("partial-detail")
    }

    @Test fun simulatedSource() {
        openSandbox()
        tap("Ajustar fonte oficial")
        tap("Escolher previsão da referência")
        find(hasText("Tradução") and hasClickAction()).assertIsDisplayed().performClick()
        val field = hasText("Novo valor em aberto") and hasSetTextAction()
        find(field).performScrollTo().performTextReplacement("250")
        find(hasText("Tradução ·", substring = true) and hasClickAction()).performScrollTo().performClick()
        find(hasText("Tradução") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Impacto na margem")).performScrollTo().assertIsDisplayed()
        find(hasText(formatMoney(-15000L))).performScrollTo().assertIsDisplayed()
        capture("source-impact")
        tap("Salvar hipótese")
        ui.waitUntil(12000) { sandbox().changes.singleOrNull()?.officialChange?.remainingCents == 25000L }
        val saved = sandbox()
        check(saved.changes.single().officialChange?.impactCents == -15000L)
        tap("Editar")
        tap("Usar valor da referência")
        find(hasText("Valor salvo na hipótese")).performScrollTo().assertIsDisplayed()
        find(field and hasText(formatBalance(40000))).performScrollTo().assertIsDisplayed()
        capture("source-revert")
        tap("Cancelar")
        find(hasText("Editar") and isEnabled()).assertExists()
        check(sandbox() == saved)
    }

    @Test fun shareRecovery() {
        org.junit.Assume.assumeTrue(ui.activity.packageName == "br.com.contasalfa.cadastros.test" &&
            InstrumentationRegistry.getArguments().getString("structure") == "disposable")
        val content = shoppingShareText(ListKind.SHOPPING, VisualScene.products.take(2))
        val open = androidx.compose.runtime.mutableStateOf(true)
        val clipboard = checkNotNull(ui.activity.getSystemService(android.content.ClipboardManager::class.java))
        fun clip() = ui.runOnIdle { clipboard.primaryClip?.getItemAt(0)?.text?.toString() }
        ui.runOnUiThread {
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Teste", "Inicial"))
            ui.activity.setContent {
                StartupTheme {
                    if (open.value) br.com.contasalfa.feature.ShareRecovery(content) { open.value = false }
                }
            }
        }
        find(hasText(content)).performScrollTo().assertIsDisplayed()
        Thread.sleep(4200) // Android's clipboard overlay must be gone from the screenshot.
        capture("share")
        find(hasText("Fechar") and hasClickAction()).assertIsDisplayed().performClick()
        check(clip() == "Inicial")
        ui.runOnIdle { open.value = true }
        find(hasText("Copiar lista") and hasClickAction()).assertIsDisplayed().performClick()
        check(clip() == content)
    }

    @Test fun freeCategory() {
        enter("transactions")
        tap("+ Lançar")
        choose("EXPENSE")
        amount("31,50")
        action("Continuar").performClick()
        val input = form and hasSetTextAction() and hasText("Digitar categoria")
        find(input).performScrollTo().performTextReplacement("Ateliê")
        action("Continuar").assertIsEnabled()
        find(hasContentDescription("Limpar categoria")).performClick()
        action("Pular").assertIsEnabled()
        find(input).performTextReplacement("Ateliê")
        capture("category-free")
        action("Continuar").performClick()
        choose("today")
        choose("pix")
        action("Pular").performClick()
        val category = form and hasText("Categoria") and hasText("Ateliê")
        find(category and hasClickAction()).performScrollTo().assertIsDisplayed()
        find(category and !hasClickAction()).performScrollTo().assertIsDisplayed()
        capture("category-review")
        action("Salvar").performClick()
        find(form and hasText("Salvo!")).assertExists()
        find(category).performScrollTo().assertIsDisplayed()
        capture("category-saved")
        val rows = runBlocking { app.database.financeDao().cashTransactions(0L, 100000L) }
        check(rows.single { it.category == "Ateliê" }.amountCents == 3150L)
    }

    @Test fun productRevision() {
        val repo = app.shoppingRepository
        enter("lists")
        val original = runBlocking { repo.items.first().single { it.name == "Cafeteira Italiana Inox" } }
        fun read() = runBlocking { repo.items.first().single { it.id == original.id } }
        val product = hasText(original.name)
        find(hasTestTag("shopping-list")).performScrollToNode(product)
        find(product).assertIsDisplayed().performClick()
        tap("Editar")
        val field = hasSetTextAction() and hasText("Nome")
        val price = hasSetTextAction() and hasText("Preço · opcional")
        find(field).performScrollTo().assertTextContains(original.name)
        find(hasText("Prioridade")).performScrollTo().assertIsDisplayed()
        val status = hasTestTag("edit-status")
        find(status and hasText("A comprar")).assertIsDisplayed()
        capture("edit-product")
        find(field).performScrollTo().performTextReplacement("")
        find(hasText("Salvar item") and hasClickAction()).assertIsNotEnabled()
        find(hasText("Informe um nome para salvar o item.")).performScrollTo().assertIsDisplayed()
        tap("Restaurar dados salvos")
        find(field).assertTextContains(original.name)
        tap("Mais detalhes")
        val store = hasText("Loja ou plataforma") and hasSetTextAction()
        find(store).performScrollTo().performTextReplacement("Outro fornecedor")
        tap("Excluir item")
        find(hasText("A exclusão usa o item salvo.", substring = true)).performScrollTo().assertIsDisplayed()
        capture("edit-discard")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        find(store).performScrollTo().assertTextContains("Outro fornecedor")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(read() == original)
        tap("Editar")
        find(status).performScrollTo().performClick()
        find(hasText("No carrinho") and hasTestTag("product-choice-true-1")).performScrollTo().performClick()
        find(status and hasText("No carrinho")).performScrollTo().assertIsDisplayed()
        find(price).performScrollTo().performTextReplacement("180")
        find(hasText("Salvar item") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(10000) { read() == original.copy(price = 18000L, status = ListStatus.CART) }
        tap("Editar")
        find(price).performScrollTo().assertTextContains("180,00")
        find(status and hasText("No carrinho")).performScrollTo().assertIsDisplayed()
        find(status).performClick()
        find(hasText("Comprado") and hasTestTag("product-choice-true-2")).performScrollTo().assertIsDisplayed()
        capture("edit-status")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
    }

    @Test fun purchaseReversal() {
        val repo = app.shoppingRepository
        val db = app.database
        val name = "Fone Referência Studio"
        val other = "Suporte Articulado a Gás"
        val checkoutId = "scope-test"
        var before = 0L
        var ids = setOf<Long>()
        var expense = 0L
        enter("lists") {
            val products = repo.items.first().filter { it.name in setOf(name, other) }
            check(products.size == 2)
            val amounts = products.associate { it.id to checkNotNull(it.price) }
            ids = amounts.keys
            repo.setProductGoal(products.single { it.name == name }.id, "g1")
            before = db.reserveLedgerDao().balance("g1")
            val record = repo.confirmCheckout(CheckoutConfirmation(checkoutId, amounts, 0, 0, amounts.values.sum(),
                emptyList(), mapOf("g1" to 10000L), VisualScene.today, true, CashMethod.PIX))
            expense = checkNotNull(record.cashExpenseId)
        }
        fun states() = runBlocking { repo.items.first().filter { it.id in ids }.map { it.status } }
        fun saved() = runBlocking { db.reserveLedgerDao().balance("g1") }
        fun cash() = runBlocking { db.financeDao().findTransaction(expense) }
        check(cash()?.amountCents == 60000L && saved() == before - 10000L)
        val list = find(hasTestTag("shopping-list"))
        list.performScrollToNode(hasTestTag("shopping-view"))
        find(hasContentDescription("Filtros")).assertIsDisplayed().performClick()
        find(hasTestTag("shopping-status-3")).performScrollTo().performClick()
        find(hasText("Ver 7 produtos") and hasClickAction()).assertIsDisplayed().performClick()
        list.performScrollToNode(hasText(name))
        find(hasText(name)).assertIsDisplayed().performClick()
        find(hasText("Custo na aquisição")).performScrollTo().assertIsDisplayed()
        capture("reversal-detail")
        tap("Editar")
        find(hasText("Compra confirmada. Para mudar", substring = true)).performScrollTo().assertIsDisplayed()
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        fun review() {
            tap("Estornar aquisição")
            find(hasText(other) and hasText(formatMoney(18000L))).performScrollTo().assertIsDisplayed()
            find(hasText("Total da aquisição") and hasText(formatMoney(60000L))).performScrollTo().assertIsDisplayed()
        }
        review()
        capture("reversal-review")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(states() == listOf(ListStatus.BOUGHT, ListStatus.BOUGHT) && saved() == before - 10000L && cash() != null)
        review()
        find(hasText("Estornar aquisição") and hasClickAction() and hasAnyAncestor(hasTestTag("reversal-footer")))
            .assertIsDisplayed().performClick()
        ui.waitUntil(10000) { states() == listOf(ListStatus.CART, ListStatus.CART) }
        check(saved() == before && cash() == null)
        runBlocking {
            check(db.checkoutDao().products(checkoutId).isEmpty())
            check(org.json.JSONObject(checkNotNull(db.checkoutDao().record(checkoutId)).snapshot).has("reversedOn"))
            check(!repo.reverseCheckoutForProduct(ids.first()))
        }
        check(saved() == before)
    }

    @Test fun archiveGoal() {
        val repo = app.reserveLedger
        val goal = ReserveAccount("archive-test", "Móveis do estúdio", 90000L, 12000L, "MEDIUM", "ACTIVE", null)
        enter("goal-details/${goal.id}") { repo.save(goal) }
        fun read() = runBlocking { app.database.reserveLedgerDao().account(goal.id) }
        fun review() {
            find(hasContentDescription("Opções da meta")).performScrollTo().assertIsDisplayed().performClick()
            find(hasText("Guardado")).performScrollTo().assertIsDisplayed()
            capture("archive-menu")
            tap("Arquivar meta")
            find(hasText("Aporte planejado") and hasText(formatMoney(12000L))).performScrollTo().assertIsDisplayed()
            find(hasText("Ainda guardado") and hasText(formatMoney(0L))).performScrollTo().assertIsDisplayed()
        }
        review()
        capture("archive-review")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(read() == goal)
        review()
        find(hasText("Arquivar") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(10000) { read() == goal.copy(status = "ARCHIVED") }
        find(hasContentDescription("Opções da meta")).performScrollTo().performClick()
        tap("Reativar meta")
        ui.waitUntil(10000) { read() == goal }
        check(runBlocking { app.database.reserveLedgerDao().balance(goal.id) } == 0L)
    }

    @Test fun shoppingLayout() {
        val shopping = app.shoppingRepository
        var productId = 0L
        enter("lists") {
            productId = shopping.items.first().single { it.name == "Fone Referência Studio" }.id
            val image = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888)
            image.eraseColor(android.graphics.Color.rgb(32, 120, 119))
            val output = java.io.ByteArrayOutputStream()
            check(image.compress(Bitmap.CompressFormat.JPEG, 85, output))
            image.recycle()
            shopping.setProductPhoto(productId, android.util.Base64.encodeToString(output.toByteArray(), android.util.Base64.NO_WRAP))
        }
        val list = find(hasTestTag("shopping-list"))
        val view = hasTestTag("shopping-view")
        list.performScrollToNode(view)
        find(view).assertIsOff().performClick()
        find(view).assertIsOn().performClick()
        find(view).assertIsOff()
        capture("shop-tools")
        find(hasContentDescription("Filtros")).assertIsDisplayed().performClick()
        val bought = hasTestTag("shopping-status-3")
        find(bought).performScrollTo().assertIsDisplayed().performClick()
        find(bought).assertIsSelected()
        capture("shop-status")
        find(hasContentDescription("Fechar painel")).performClick()
        val product = hasText("Fone Referência Studio")
        list.performScrollToNode(product)
        find(product).assertIsDisplayed().performClick()
        find(hasText("Preço do produto")).performScrollTo().assertIsDisplayed()
        capture("shop-detail")
        val membership = hasText("Setup & Games") and isToggleable()
        find(membership).performScrollTo().assertIsDisplayed().assertIsOff().performClick()
        fun member() = runBlocking { shopping.collectionProducts.first().any {
            it.productId == productId && it.collectionId == VisualScene.keys.last()
        } }
        ui.waitUntil(12000) { member() }
        find(membership and isEnabled()).assertIsOn()
        capture("shop-links")
        find(membership).performClick()
        ui.waitUntil(12000) { !member() }
        find(hasContentDescription("Remover foto")).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Remover foto do produto?")).assertIsDisplayed()
        capture("shop-photo")
        find(hasText("Cancelar") and hasClickAction()).performClick()
        check(runBlocking { shopping.observeProductPhoto(productId).first() } != null)
        tap("Editar")
        find(hasText("Mais detalhes")).performScrollTo().performClick()
        find(hasText("Link da loja") and hasSetTextAction()).performScrollTo().performTextReplacement("sem protocolo")
        find(hasText("Use um endereço", substring = true)).performScrollTo().assertIsDisplayed()
        capture("shop-url")
        tap("Excluir item")
        find(hasText("Excluir este item da lista?")).assertIsDisplayed()
        find(hasText(formatMoney(42000)) and hasAnyAncestor(hasTestTag("saved-item-removal"))).assertIsDisplayed()
        capture("shop-delete")
        find(hasText("Cancelar") and hasClickAction()).performClick()
        find(hasText("Editar item")).assertIsDisplayed()
    }

    @Test fun checkoutFlow() {
        val repo = app.shoppingRepository
        enter("lists") {
            val cable = repo.items.first().single { it.name == "Cabo XLR Trançado 3m" }
            repo.save(cable.copy(status = ListStatus.CART), updateStatus = true)
        }
        fun snapshot() = runBlocking {
            repo.items.first().toSet() to app.financeRepository.observeTransactions(VisualScene.december).first().toSet()
        }
        val before = snapshot()
        val list = find(hasTestTag("shopping-list"))
        list.performScrollToNode(hasText("Subtotal conhecido"))
        find(hasText("Falta um preço.", substring = true)).assertIsDisplayed()
        capture("cart-partial")
        list.performScrollToNode(hasText("Revisar"))
        find(hasText("Revisar")).performClick()
        val next = hasText("Revisar e confirmar compra") and hasClickAction()
        find(next).assertIsNotEnabled()
        val cable = hasText("Cabo XLR Trançado 3m") and isToggleable()
        find(cable).performScrollTo().assertIsOn()
        capture("cart-item")
        find(cable).performClick()
        find(next).assertIsEnabled()
        tap("Opções avançadas")
        tap("Selecionar todos")
        find(cable).assertIsOn()
        tap("Desmarcar todos")
        find(next).assertIsNotEnabled()
        tap("Selecionar todos")
        find(cable).performScrollTo().assertIsOn().performClick()
        find(hasText("Crédito") and isEnabled()).performScrollTo().performClick()
        tap("À vista")
        find(hasText("Trocar para à vista?")).assertIsDisplayed()
        capture("cart-switch")
        find(hasText("Cancelar") and hasClickAction()).performClick()
        find(hasText("Crédito") and hasClickAction()).assertIsSelected()
        tap("À vista")
        find(hasText("Trocar para à vista") and hasClickAction()).performClick()
        find(next).assertIsEnabled().performClick()
        find(hasTestTag("purchase-only")).assertIsSelected()
        capture("cart-record")
        find(hasTestTag("purchase-record")).performScrollTo().performClick().assertIsSelected()
        tap("Ontem")
        find(hasTestTag("checkout-date") and hasText("15/12/2026")).performScrollTo().assertIsDisplayed()
        capture("cart-date")
        find(hasTestTag("checkout-date")).performTextReplacement("17/12/2026")
        find(hasText("A data da compra não pode ser futura.")).performScrollTo().assertIsDisplayed()
        find(hasText("Confirmar e lançar") and hasClickAction()).assertIsNotEnabled()
        tap("Hoje")
        tap("Opções avançadas")
        find(hasText("Adicionar cartão")).performScrollTo().assertIsDisplayed()
        capture("cart-advanced")
        find(hasText("Voltar") and hasClickAction()).performClick()
        find(hasText("Revisão do Carrinho")).assertIsDisplayed()
        check(snapshot() == before)
    }

    @Test fun paymentOptions() {
        enter("lists")
        val repo = app.shoppingRepository
        val item = runBlocking { repo.items.first().single { it.name == "Cafeteira Italiana Inox" } }
        fun ledger() = runBlocking { app.financeRepository.observeTransactions(VisualScene.december).first().toSet() }
        val before = ledger()
        val product = hasText(item.name)
        find(hasTestTag("shopping-list")).performScrollToNode(product)
        find(product).assertIsDisplayed().performClick()
        tap("Simular compra completa")
        fun button(label: String) = find(hasText(label) and hasClickAction()).assertIsDisplayed()
        button("Nova condição").performClick()
        tap("Price")
        val rate = hasText("Taxa mensal (%)") and hasSetTextAction()
        find(rate).performScrollTo().performTextReplacement("2")
        tap("Sem juros")
        tap("Price")
        find(rate and hasText("2")).performScrollTo().assertIsDisplayed()
        capture("quote-rate")
        tap("À vista")
        find(hasText("Resumo da condição")).performScrollTo().assertIsDisplayed()
        capture("quote-preview")
        button("Salvar condição").performClick()
        find(hasText("Comparar") and hasClickAction()).performScrollTo().assertIsDisplayed()
        capture("quote-list")
        tap("Registrar compra")
        find(hasText("Confirmar compra real")).assertIsDisplayed()
        find(hasText("Pagamento") and hasText("À vista")).performScrollTo().assertIsDisplayed()
        val paid = hasText("Já paguei", substring = true) and isToggleable()
        find(paid).performScrollTo().assertIsOff().performClick()
        find(paid).assertIsOn()
        capture("quote-confirm")
        button("Voltar").performClick()
        tap("Excluir")
        find(hasText("Excluir simulação?")).assertIsDisplayed()
        capture("quote-delete")
        button("Voltar").performClick()
        check(runBlocking { repo.observeSimulations(item.id).first().single().convertedOn == null })
        check(ledger() == before)
    }

    @Test fun collectionLayout() {
        enter("lists")
        val manage = hasContentDescription("Gerenciar coleções")
        find(hasTestTag("shopping-list")).performScrollToNode(manage)
        find(manage).assertIsDisplayed().performClick()
        val edit = hasContentDescription("Editar Áudio")
        find(edit).performScrollTo().assertIsDisplayed()
        capture("collection-actions")
        find(edit).performClick()
        find(hasText("Editar coleção")).assertIsDisplayed()
        capture("collection-edit")
        find(hasContentDescription("Rosa")).performScrollTo().performClick()
        find(hasContentDescription("Rosa")).assertIsSelected()
        capture("collection-color")
        val symbol = hasContentDescription("Câmera") and hasClickAction()
        find(symbol).performScrollTo().performClick()
        find(symbol).assertIsSelected()
        tap("Mais ícones e cores")
        find(hasContentDescription("Vinho")).performScrollTo().performClick()
        find(hasContentDescription("Vinho")).assertIsSelected()
        capture("collection-deep")
        tap("Cancelar")
        find(hasText("Nova coleção")).performScrollTo().assertIsDisplayed()
        val title = hasText("Nome da coleção") and hasSetTextAction()
        find(title).performScrollTo().performTextReplacement("Cinema")
        find(hasText("Cinema") and hasTestTag("collection-preview")).performScrollTo().assertIsDisplayed()
        capture("collection-new")
        find(hasContentDescription("Excluir Áudio")).performScrollTo().performClick()
        find(hasText("Produtos vinculados")).assertIsDisplayed()
        find(hasText("3") and hasAnyAncestor(hasTestTag("collection-removal"))).assertIsDisplayed()
        capture("collection-delete")
        find(hasText("Cancelar") and hasClickAction()).performClick()
        find(edit).performScrollTo().assertIsDisplayed()
    }

    @Test fun diagnostics() {
        enter("monthly-diagnostics")
        fun preferences() = runBlocking { app.preferencesRepository.insightSensitivity.first() }
        val original = preferences()
        tap("Marcar como revisado")
        tap("Revisados")
        find(hasText("Voltar para pendentes")).performScrollTo().assertIsDisplayed()
        find(hasText("Urgente") and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Selected)).performScrollTo().performClick()
        find(hasText("Urgente") and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Selected)).assertIsSelected()
        capture("diagnosis-band")
        tap("Voltar para pendentes")
        tap("Ver todos os diagnósticos")
        tap("Sensibilidade")
        val increase = hasSetTextAction() and hasText("Aumento mínimo (%)")
        find(increase).performScrollTo().performTextReplacement("1001")
        find(hasText("Salvar") and hasClickAction()).assertIsNotEnabled()
        find(hasText("Use de 0 a 1.000%", substring = true)).performScrollTo().assertIsDisplayed()
        capture("diagnosis-invalid")
        find(increase).performScrollTo().performTextReplacement("8,50")
        tap("Restaurar valores iniciais")
        find(hasText("Salvar") and hasClickAction()).assertIsEnabled()
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(preferences() == original)
    }

    @Test fun alertColor() {
        enter("planning-limits/${VisualScene.december}")
        fun stored() = runBlocking { app.preferencesRepository.limitPresentation.first() }
        val initial = stored()
        fun open() {
            find(hasContentDescription("Opções de Lazer")).performScrollTo().performClick()
            find(hasText("Cor e aviso")).assertIsDisplayed().performClick()
        }
        open()
        val color = hasSetTextAction() and hasText("Cor hexadecimal (opcional)")
        find(color).performTextReplacement("#G")
        find(hasText("Salvar") and hasClickAction()).assertIsNotEnabled()
        find(color).performTextReplacement("#9050DD")
        tap("90%")
        find(hasText("Avisar a partir de 90%")).performScrollTo().assertIsDisplayed()
        capture("alert-choice")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(stored() == initial)
        open()
        find(color).assertTextContains("")
        tap("75%")
        find(hasText("Salvar") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(12000) { stored()[limitCategoryKey("Lazer")]?.warningPercent == 75 }
    }

    @Test fun suggestions() {
        val month = VisualScene.december.plusMonths(1)
        enter("planning-limits/$month")
        fun stored() = runBlocking { app.database.planningDao().monthLimits(month.toString()) }
        val initial = stored()
        check(initial.isEmpty())
        find(hasText("Reaproveitar limites de", substring = true) and hasClickAction())
            .performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Selecionadas")).performScrollTo().assertIsDisplayed()
        capture("copy-empty-month")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(stored() == initial)
        tap("Sugerir categorias")
        val option = hasText("Mercado e alimentação") and hasClickAction()
        find(option).performScrollTo().assertIsDisplayed()
        capture("suggestions")
        find(option).performClick()
        find(hasText("Sugestão inicial de", substring = true)).performScrollTo().assertIsDisplayed()
        capture("suggestion-review")
        tap("Descartar sugestão")
        find(hasText("Concluir") and hasClickAction()).assertIsDisplayed()
        ui.onNode(option).assertDoesNotExist()
        check(initial == stored())
        find(hasText("Concluir") and hasClickAction()).assertIsDisplayed().performClick()
        val source = runBlocking { app.database.planningDao().monthLimits(VisualScene.december.toString()) }
        check(source.size == 4)
        find(hasText("Reaproveitar limites de", substring = true) and hasClickAction())
            .performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Copiar (4)") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(12000) { stored().size == source.size }
        check(stored().toSet() == source.map { it.copy(month = month.toString()) }.toSet())
        find(hasContentDescription("Opções de Alimentação")).performScrollTo().assertIsDisplayed()
        capture("copy-persisted")
    }

    @Test fun analysisModules() {
        enter("monthly-overview")
        find(hasTestTag("expense-rank-1")).performScrollTo().assertIsDisplayed().performClick()
        find(hasTestTag("expense-rank-1")).assertIsSelected()
        find(hasText("Acumulado até a posição 2")).performScrollTo().assertIsDisplayed()
        capture("overview-rank")
        tap("Ver anel")
        find(hasTestTag("expense-legend-Transporte")).performScrollTo().assertIsDisplayed().performClick()
        find(hasTestTag("expense-legend-Transporte")).performScrollTo().assertIsSelected()
        capture("overview-ring")
        tap("Participação acumulada")
        find(hasText("Consumido")).performScrollTo().assertIsDisplayed()
        find(hasText("Disponível nos limites") or hasText("Acima dos limites")).performScrollTo().assertIsDisplayed()
        find(hasText("Limite")).performScrollTo().assertIsDisplayed()
        capture("overview-usage")
        find(hasText("Organizar esta tela") or hasContentDescription("Organizar esta tela"))
            .performScrollTo().assertIsDisplayed().performClick()
        val up = hasContentDescription("Subir Situação financeira")
        find(up).performScrollTo().assertIsNotEnabled()
        find(hasContentDescription("Descer Situação financeira")).performScrollTo().assertIsDisplayed().performClick()
        find(up).performScrollTo().assertIsEnabled()
        capture("modules-order")
        find(up).performClick()
        find(up).assertIsNotEnabled()
        ui.onAllNodes(hasText("Espaçamento · Padrão") and hasClickAction()).onFirst()
            .performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Compacto") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Espaçamento · Compacto")).performScrollTo().assertIsDisplayed()
        capture("modules-density")
        tap("Restaurar esta tela")
        find(hasText("Fechar") and hasClickAction()).assertIsDisplayed().performClick()
        tap("Planejamento × Realidade")
        tap("Fixos")
        find(hasText("Real")).performScrollTo().assertIsDisplayed()
        capture("plan-compare")
        tap("Resumo")
        find(hasText("Obrigações")).performScrollTo().assertIsDisplayed()
        find(hasContentDescription("Voltar")).performScrollTo().performClick()
        tap("Evolução")
        find(hasText("Entradas e saídas por intervalo")).performScrollTo().assertIsDisplayed()
        capture("evolution")
        find(hasText(" – ", substring = true) and hasText(" · Entradas", substring = true) and
            hasText("1 dez – 7 dez", substring = true)).performScrollTo().assertIsDisplayed()
        capture("intervals")
        tap("Gastos")
        find(hasText("Onde você gasta")).performScrollTo().assertIsDisplayed()
        capture("categories")
        find(hasText("Categorias com limite")).performScrollTo().assertIsDisplayed()
        val food = hasText("Alimentação") and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Selected)
        find(food).performScrollTo().performClick()
        find(food).assertIsSelected()
        find(hasText("Ver geral")).performScrollTo().assertIsDisplayed()
        capture("category-selection")
        tap("Ver geral")
        find(food).assertIsNotSelected()
    }

    @Test fun recordsAndRestore() {
        val month = VisualScene.december.toString()
        val manual = PlanDistributionOverride(400000L, 25, 15, 10, 10)
        val other = VisualScene.december.minusMonths(1).toString()
        fun plans() = runBlocking { app.preferencesRepository.registrationRules.first().plans }
        fun totals() = runBlocking { app.database.financeDao().monthTotals(month) }
        enter("planning") {
            app.preferencesRepository.changeRegistrationRules {
                it.copy(plans = it.plans + mapOf(month to manual, other to manual))
            }
            app.financeRepository.setSavings(VisualScene.december, 50000L, 10000L)
        }
        tap("Ajustar plano")
        tap("Ajustar percentuais")
        tap("Voltar aos valores dos registros")
        find(hasText("Margem manual")).performScrollTo().assertIsDisplayed()
        find(hasText("Variação da margem")).performScrollTo().assertIsDisplayed()
        find(hasText("Margem pelos registros")).performScrollTo().assertIsDisplayed()
        capture("plan-return")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(plans()[month] == manual)
        tap("Voltar aos valores dos registros")
        find(hasText("Restaurar") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(12000) { month !in plans() }
        check(plans()[other] == manual)
        find(hasTestTag("plan-open-records")).performScrollTo().assertIsDisplayed().performClick()
        val target = hasSetTextAction() and hasText("Meta opcional")
        val saved = hasSetTextAction() and hasText("Já guardei no mês")
        fun set(matcher: SemanticsMatcher, value: String) {
            find(matcher).performScrollTo().performTextReplacement(value)
        }
        find(target).performScrollTo().assertTextContains("500,00")
        set(target, "0")
        find(hasText("Informe uma meta válida ou deixe em branco.")).performScrollTo().assertIsDisplayed()
        set(saved, "-1")
        find(hasText("Informe o valor já guardado ou zero.")).performScrollTo().assertIsDisplayed()
        find(hasText("Salvar reserva") and hasClickAction()).assertIsNotEnabled()
        tap("Restaurar campos")
        find(saved).performScrollTo().assertTextContains("100,00")
        find(target).performScrollTo().assertTextContains("500,00")
        set(saved, "0,0")
        find(hasText("Salvar reserva") and hasClickAction()).assertIsEnabled()
        set(saved, "550")
        find(hasText("Acima da meta")).performScrollTo().assertIsDisplayed()
        capture("plan-over")
        set(saved, "250")
        find(hasText("50% da meta")).performScrollTo().assertIsDisplayed()
        find(hasText("Falta guardar")).performScrollTo().assertIsDisplayed()
        capture("plan-savings")
        tap("Salvar reserva")
        ui.waitUntil(10000) { totals().savedCents == 25000L }
        check(totals().savingsTargetCents == 50000L && plans()[other] == manual)
    }

    @Test fun planAllocation() {
        enter("planning")
        fun plans() = runBlocking { app.preferencesRepository.registrationRules.first().plans }
        val before = plans()
        find(hasText("Ajustar plano") and hasClickAction()).performScrollTo().assertIsDisplayed()
        capture("plan-home")
        tap("Ajustar plano")
        find(hasText("Meta de dinheiro a guardar") and hasSetTextAction()).performScrollTo().assertIsDisplayed()
        capture("plan-money")
        tap("Ajustar percentuais")
        find(form and hasText("Previsão atual")).performScrollTo().assertIsDisplayed()
        capture("plan-income")
        action("Continuar").performClick()
        listOf("contas fixas", "cartões e parcelas", "limites de gastos", "dinheiro a guardar").forEachIndexed { i, name ->
            find(form and hasText("Quanto para $name?")).assertExists()
            if (i == 0) find(form and hasContentDescription("Aumentar")).performScrollTo().performClick()
            find(form and hasText("Margem simulada")).performScrollTo().assertIsDisplayed()
            capture(listOf("plan-fixed", "plan-cards", "plan-limits", "plan-savings")[i])
            action("Continuar").performClick()
        }
        find(form and hasText("Distribuição")).performScrollTo().assertIsDisplayed()
        capture("plan-review")
        check(before == plans())
        action("Salvar").performClick()
        find(form and hasText("Salvo!")).assertExists()
        find(form and hasText("Entradas previstas")).performScrollTo().assertIsDisplayed()
        capture("plan-saved")
        check(plans() != before)
        action("Desfazer").performClick()
        ui.waitUntil(12000) { plans() == before }
    }

    @Test fun weeklyLimit() {
        enter("planning-limits/${VisualScene.december}")
        fun rules() = runBlocking { app.preferencesRepository.registrationRules.first().weeklyLimits }
        val initial = rules()
        tap("Adicionar limite")
        choose("Lazer")
        amount("220")
        find(form and hasContentDescription("Voltar")).performClick()
        find(form and hasText("Valor informado") and hasText(formatMoney(22000L))).performScrollTo().assertIsDisplayed()
        capture("limit-draft")
        tap("Categoria e opções avançadas")
        find(hasSetTextAction() and hasText("Categoria")).performScrollTo().assertTextContains("Lazer")
        find(hasContentDescription("Limite mensal")).performScrollTo().assertTextContains("220,00")
        val chip = hasAnyAncestor(hasTestTag("limit-suggestions")) and hasText("Alimentação")
        find(chip).performScrollTo().assertIsDisplayed().performClick()
        find(chip).assertIsSelected()
        find(hasSetTextAction() and hasText("Categoria")).performScrollTo().assertTextContains("Alimentação")
        capture("limit-advanced")
        find(hasTestTag("limit-icon-selector")).performScrollTo().performClick()
        find(hasTestTag("limit-icon-TRANSPORT")).performScrollTo().assertIsDisplayed().performClick()
        find(hasTestTag("limit-icon-selector") and hasText(LimitIcon.TRANSPORT.label)).performScrollTo().assertIsDisplayed()
        find(hasContentDescription("Limite mensal")).assertTextContains("220,00")
        capture("limit-icon")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(rules() == initial)
        tap("Adicionar limite")
        choose("Lazer")
        find(form and hasText("Gasto na semana")).performScrollTo().assertIsDisplayed()
        capture("weekly-amount")
        amount("220")
        action("Continuar").performClick()
        find(hasTestTag("registration-choice-weekly")).performScrollTo().assertIsDisplayed()
        capture("weekly-period")
        choose("weekly")
        find(form and hasText("Utilizado")).performScrollTo().assertIsDisplayed()
        capture("weekly-review")
        check(rules() == initial)
        action("Salvar").performClick()
        find(form and hasText("Limite registrado")).performScrollTo().assertIsDisplayed()
        capture("weekly-saved")
        action("Concluir").performClick()
        check(rules()[limitCategoryKey("Lazer")]?.cents == 22000L)
        find(hasText("Disponível na semana") or hasText("Acima do limite")).performScrollTo().assertIsDisplayed()
        capture("focus-week")
        tap("Remover limite semanal")
        find(hasText("Limite semanal")).performScrollTo().assertIsDisplayed()
        capture("weekly-remove")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(rules() != initial)
        tap("Remover limite semanal")
        find(hasText("Remover") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(12000) { rules() == initial }
    }

    @Test fun navigationOrder() {
        enter("navigation-settings")
        val up = hasContentDescription("Subir Início")
        find(up).performScrollTo().assertIsNotEnabled()
        find(hasContentDescription("Descer Início")).performClick()
        find(up).performScrollTo().assertIsEnabled()
        capture("nav-order")
        find(up).performClick()
        find(up).assertIsNotEnabled()
        tap("Mostrar nomes")
        find(hasText("Mostrar nomes") and isToggleable()).assertIsOff()
        tap("Mostrar nomes")
        find(hasText("Mostrar nomes") and isToggleable()).assertIsOn()
    }

    @Test fun limits() {
        val month = VisualScene.december
        enter("planning-limits/$month") {
            app.database.planningDao().saveLimit(CategoryLimit(month.minusMonths(1).toString(),
                "Livros", 12345L, LimitIcon.GENERAL.name))
        }
        fun data() = runBlocking { app.database.planningDao().monthLimits(month.toString()).toSet() }
        fun footer(label: String) = find(hasText(label) and hasClickAction()).assertIsDisplayed().performClick()
        val before = data()
        val copy = hasText("Reaproveitar limites de", substring = true) and hasClickAction()
        find(copy).performScrollTo().assertIsDisplayed().performClick()
        tap("Limpar seleção")
        find(hasText("Copiar (0)")).assertIsNotEnabled()
        tap("Selecionar todas")
        find(hasText("Livros") and isToggleable()).performScrollTo().assertIsOn()
        capture("limits-copy")
        footer("Cancelar")
        check(data() == before)
        find(copy).performScrollTo().performClick()
        footer("Copiar (1)")
        val options = hasContentDescription("Opções de Livros")
        find(options).performScrollTo().assertIsDisplayed().performClick()
        check(data().single { it.name == "Livros" }.cents == 12345L)
        find(hasText("Editar limite e ícone")).performClick()
        find(hasContentDescription("Limite mensal")).performScrollTo().assertIsDisplayed()
        capture("limits-editor")
        val icon = hasTestTag("limit-icon-selector")
        find(icon).performScrollTo().assertIsDisplayed().performClick()
        find(hasTestTag("limit-icon-LEISURE")).performScrollTo().assertIsDisplayed()
        capture("limits-icons")
        find(hasTestTag("limit-icon-LEISURE")).performClick()
        find(icon and hasText("Lazer")).performScrollTo().assertIsDisplayed()
        footer("Salvar")
        ui.waitUntil(12000) { data().any { it.name == "Livros" && it.symbol == LimitIcon.LEISURE && it.cents == 12345L } }
        find(options).performScrollTo().performClick()
        find(hasText("Editar limite e ícone")).performClick()
        find(icon and hasText("Lazer")).performScrollTo().assertIsDisplayed()
        capture("limits-reread")
        footer("Cancelar")
        find(options).performScrollTo().performClick()
        find(hasText("Remover") and hasClickAction()).performClick()
        find(hasText("Limite atual")).performScrollTo().assertIsDisplayed()
        capture("limits-remove")
        footer("Cancelar")
        check(data().any { it.name == "Livros" })
        find(options).performScrollTo().performClick()
        find(hasText("Remover") and hasClickAction()).performClick()
        find(hasText("Remover limite?")).assertIsDisplayed()
        footer("Remover")
        ui.waitUntil(12000) { data() == before }
    }

    @Test fun projection() {
        enter("tool-projection")
        fun footer(label: String) = find(hasText(label) and hasClickAction()).assertIsDisplayed()
        tap("Premissas da projeção")
        find(hasContentDescription("Ajustar Receitas")).performScrollTo().performClick()
        footer("Aplicar premissas").assertIsNotEnabled()
        find(hasSetTextAction() and hasText("Valor hipotético")).performTextReplacement("5200")
        find(hasText("Margem simulada")).performScrollTo().assertIsDisplayed()
        capture("projection-draft")
        footer("Aplicar premissas").assertIsEnabled().performClick()
        tap("Restaurar base")
        val last = hasTestTag("margin-2027-06")
        find(last).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        find(last).assertIsSelected()
        capture("projection-bars")
        tap("Comparar cenários")
        val choices = hasAnyAncestor(hasTestTag("corridor-months")) and hasClickAction()
        val months = ui.onAllNodes(choices)
        ui.waitUntil(12000) { months.fetchSemanticsNodes().size >= 3 }
        months[1].performScrollTo().assertIsDisplayed().performClick()
        months[1].assertIsSelected()
        find(hasText("Distância entre cenários")).performScrollTo().assertIsDisplayed()
        capture("corridor-month")
        find(hasTestTag("corridor-line-2") and hasText("Prudente")).performScrollTo().assertIsDisplayed()
        capture("corridor-values")
        tap("Ajustar margens do corredor")
        val risk = hasSetTextAction() and hasText("Imprevistos mensais")
        find(risk).performScrollTo().performTextReplacement("")
        footer("Aplicar margens").assertIsNotEnabled()
        find(risk).performTextReplacement("75")
        footer("Aplicar margens").assertIsEnabled()
        find(hasText("Cenário favorável")).performScrollTo().assertIsDisplayed()
        capture("projection-range")
        footer("Cancelar").performClick()
        tap("Ajustar margens do corredor")
        find(risk).assertTextContains("0")
        footer("Cancelar").performClick()
    }

    @Test fun detailReading() {
        enter("transaction-detail-list")
        val list = find(hasTestTag("ledger-list"))
        find(hasText("Movimentações detalhadas")).assertIsDisplayed()
        capture("focus-ledger")
        val entry = hasText("Supermercado Estação") and hasClickAction()
        list.performScrollToNode(entry)
        find(entry).assertIsDisplayed().performClick()
        find(hasText("Editar") and hasClickAction()).assertIsDisplayed().performClick()
        tap("Hoje")
        find(hasText("Data selecionada")).performScrollTo().assertIsDisplayed()
        find(hasContentDescription("19/12/2026") and hasClickAction()).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("19/12/2026")).performScrollTo().assertIsDisplayed()
        capture("focus-date")
        find(hasTestTag("cancel-entry-date") and hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Hoje") and hasClickAction()).performScrollTo().assertIsDisplayed().performClick()
        tap("Digitar data")
        val input = hasTestTag("entry-day-input")
        fun confirm() = find(hasText("Selecionar") and hasClickAction()).assertIsDisplayed()
        find(input).performScrollTo().performTextReplacement("31022027")
        confirm().assertIsNotEnabled()
        find(hasText("Data inválida. Confira o dia, o mês e o ano.")).performScrollTo().assertIsDisplayed()
        capture("entry-invalid")
        find(input).performScrollTo().performTextReplacement("05/01/2027")
        find(hasText("05/01/2027")).performScrollTo().assertIsDisplayed()
        tap("Ver no calendário")
        find(hasContentDescription("05/01/2027") and hasClickAction()).performScrollTo().assertIsSelected()
        capture("entry-january")
        confirm().performClick()
        find(hasText("05/01/2027") and hasClickAction()).performScrollTo().assertIsDisplayed().performClick()
        tap("Digitar data")
        find(input).assertTextContains("05012027")
        find(input).performScrollTo().performTextReplacement("0202")
        confirm().assertIsNotEnabled()
        tap("Descartar digitação")
        find(hasContentDescription("05/01/2027") and hasClickAction()).performScrollTo().assertIsSelected()
    }

    @Test fun ledgerRevision() {
        enter("transaction-detail-list")
        val dao = app.database.financeDao()
        val original = runBlocking {
            dao.cashTransactions(VisualScene.today.toEpochDay(), VisualScene.today.plusDays(1).toEpochDay())
                .single { it.description == "Supermercado Estação" }
        }
        fun stored() = runBlocking { dao.findTransaction(original.id) }
        val name = hasText("Descrição") and hasSetTextAction()
        fun edit(label: String) {
            val entry = hasText(label) and hasClickAction()
            find(hasTestTag("ledger-list")).performScrollToNode(entry)
            find(entry).assertIsDisplayed().performClick()
            find(hasText("Saída") and hasText(formatMoney(original.amountCents))).performScrollTo().assertIsDisplayed()
            capture("ledger-options")
            find(hasText("Editar") and hasClickAction()).assertIsDisplayed().performClick()
            find(name).performScrollTo().assertTextContains(label)
            find(hasText("Categoria") and hasSetTextAction()).performScrollTo().assertTextContains(original.category)
            capture("ledger-fields")
        }
        edit(original.description)
        tap("Crédito")
        find(hasText("Primeiro vencimento · DD/MM/AAAA") and hasSetTextAction()).performScrollTo().assertIsDisplayed()
        tap("1x · Parcelas")
        val choice = find(hasText("3x") and hasClickAction() and hasText(formatMoney(7284L)))
        choice.performScrollTo().assertIsDisplayed()
        find(hasText("1x") and hasClickAction()).performScrollTo().assertIsSelected()
        capture("ledger-division")
        choice.performScrollTo()
        choice.performClick()
        find(hasText("Último vencimento") and hasText("16/03/2027")).performScrollTo().assertIsDisplayed()
        find(hasText("1x de ${formatMoney(7284L)} + 2x de ${formatMoney(7283L)}")).performScrollTo().assertIsDisplayed()
        capture("ledger-plan")
        tap("3x · Parcelas")
        find(hasText("3x") and hasClickAction()).performScrollTo().assertIsSelected()
        capture("ledger-selected")
        tap("3x")
        tap("Valor da parcela")
        find(hasText("Total da compra") and hasText(formatMoney(65550L))).performScrollTo().assertIsDisplayed()
        tap("Cancelar")
        check(stored() == original)
        edit(original.description)
        val revised = "Mercado da estação"
        find(name).performScrollTo().performTextReplacement(revised)
        tap("Salvar")
        ui.waitUntil(10000) { stored() == original.copy(description = revised) }
        edit(revised)
        tap("Cancelar")
        check(stored() == original.copy(description = revised))
    }

    @Test fun homeProfiles() {
        val prefs = app.preferencesRepository
        enter("settings")
        val original = runBlocking { prefs.homeLayout.first() }
        tap("Tela inicial")
        find(hasText(original.label) and hasClickAction()).performScrollTo().assertIsSelected()
        capture("home-profiles")
        tap("Bento")
        ui.waitUntil(8000) { runBlocking { prefs.homeLayout.first() == HomeLayout.BENTO } }
        find(hasText("Bento") and hasClickAction()).performScrollTo().assertIsSelected()
        tap("Visualizar na Home")
        find(hasText("Compromissos")).performScrollTo().assertIsDisplayed()
        capture("home-commitments")
        find(hasTestTag("home-limit-Alimentação")).performScrollTo().assertIsDisplayed()
        find(hasTestTag("home-limit-Transporte")).performScrollTo().assertIsDisplayed()
        capture("home-grid")
        find(hasTestTag("due-subtotal")).performScrollTo().assertIsDisplayed()
        find(hasTestTag("due-item-0") and hasClickAction()).performScrollTo().assertIsDisplayed()
        capture("home-upcoming")
        find(hasText("Ver todos ›") and hasClickAction()).performScrollTo().assertIsDisplayed()
        capture("home-all")
        tap("Layout: Bento")
        find(hasText("Bento") and hasClickAction()).assertIsSelected()
        capture("home-menu")
        find(hasText("Essencial") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(8000) { runBlocking { prefs.homeLayout.first() == HomeLayout.ESSENTIAL } }
        find(hasText("Layout: Essencial")).performScrollTo().assertIsDisplayed()
        tap("Quanto posso gastar?")
        find(hasText("Disponível agora")).performScrollTo().assertIsDisplayed()
        capture("home-now")
        find(hasText("Disponibilidade projetada")).performScrollTo().assertIsDisplayed()
        find(hasText("Se as entradas previstas forem recebidas")).performScrollTo().assertIsDisplayed()
        capture("home-projected")
        find(hasText("Fechar") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Layout: Essencial")).performScrollTo().assertIsDisplayed()
    }

    @Test fun companionSettings() {
        val prefs = app.preferencesRepository
        enter("settings")
        val visible = runBlocking { prefs.mascotEnabled.first() }
        val reduced = runBlocking { prefs.kyuReduceMotion.first() }
        tap("Kyu")
        find(hasText("Editar expressão e frases")).performScrollTo().assertIsDisplayed()
        capture("kyu-panel")
        tap("Mostrar mascote")
        ui.waitUntil(8000) { runBlocking { prefs.mascotEnabled.first() != visible } }
        tap("Reduzir movimento do Kyu")
        ui.waitUntil(8000) { runBlocking { prefs.kyuReduceMotion.first() != reduced } }
        find(hasText(if (visible) "Prévia · oculto" else "Na tela inicial")).performScrollTo().assertIsDisplayed()
        capture("kyu-hidden")
        tap("Mostrar mascote")
        tap("Reduzir movimento do Kyu")
        ui.waitUntil(8000) { runBlocking { prefs.mascotEnabled.first() == visible && prefs.kyuReduceMotion.first() == reduced } }
        tap("Editar expressão e frases")
        find(hasText("Falas do Kyu")).performScrollTo().assertIsDisplayed()
    }

    @Test fun toolFinder() {
        val prefs = app.preferencesRepository
        enter("home", prepare = { prefs.setPrivateHome(true) })
        find(hasText("Valores ocultos")).performScrollTo().assertIsDisplayed()
        find(hasContentDescription("Abrir menu Ferramentas")).performScrollTo().assertIsDisplayed().performClick()
        val query = hasText("Buscar ferramenta") and hasSetTextAction()
        find(query).performScrollTo().assertIsDisplayed()
        capture("tools-hidden")
        find(query).performTextReplacement("reserva")
        find(hasText("Reserva") and hasClickAction()).performScrollTo().assertIsDisplayed()
            .assert(!hasText("R$", substring = true))
        find(query).performScrollTo().performTextReplacement("xxxxxy")
        tap("Ver todas as ferramentas")
        find(query).performScrollTo().assertTextContains("")
        find(query).performTextReplacement("cartoes")
        find(hasText("Cartões") and hasClickAction()).performScrollTo().assertIsDisplayed()
        capture("tools-search")
        find(hasContentDescription("Limpar busca de ferramentas")).performScrollTo().performClick()
        find(query).performScrollTo().performTextReplacement("ajustes")
        tap("Ajustes")
        find(hasText("Aparência") and hasClickAction()).performScrollTo().assertIsDisplayed()
    }

    @Test fun preferencesReading() {
        enter("settings")
        tap("Aparência")
        find(hasText("Paletas do Arcanum")).performScrollTo().assertIsDisplayed()
        capture("focus-theme")
        find(hasContentDescription("Voltar")).performScrollTo().performClick()
        tap("Preferências gerais")
        tap("Períodos e datas")
        find(hasContentDescription("Próximo dia")).performScrollTo().assertIsDisplayed()
        capture("focus-period")
    }

    @Test fun kyuControls() {
        val expression = br.com.contasalfa.mascot.MascotExpression.CONFIDENT
        val file = br.com.contasalfa.mascot.mascotMedia(app, expression)
        enter("kyu-expression/CONFIDENT", prepare = {
            check(!file.exists())
            val image = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888)
            image.eraseColor(android.graphics.Color.rgb(32, 120, 119))
            file.outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
            image.recycle()
        })
        val original = file.readBytes()
        val field = hasText("Nova fala") and hasSetTextAction()
        find(field).performScrollTo().performTextReplacement("Tudo em ordem")
        find(hasText("Adicionar") and hasClickAction()).performScrollTo().assertIsEnabled()
        find(hasText("Salvar expressão") and hasClickAction()).performScrollTo().assertIsNotEnabled()
        val notice = find(hasText("Toque em Adicionar ou limpe o campo Nova fala antes de salvar."))
        ui.waitUntil(5000) { notice.performScrollTo().isDisplayed() }
        notice.assertIsDisplayed()
        capture("focus-phrase")
        tap("Adicionar")
        val query = hasText("Buscar fala") and hasSetTextAction()
        find(query).performScrollTo().performTextReplacement("inexistente-xyz")
        tap("Exibir todas as falas")
        find(query).performScrollTo().performTextReplacement("Tudo em ordem")
        val result = find(hasContentDescription("Editar fala ", substring = true) and
            hasText("Tudo em ordem") and hasClickAction())
        ui.waitUntil(5000) { result.performScrollTo().isDisplayed() }
        result.assertIsDisplayed().performClick()
        val editor = hasText("Texto da fala") and hasSetTextAction()
        find(editor).performScrollTo().performTextReplacement("Vamos em frente")
        find(editor).performScrollTo().assertTextContains("Vamos em frente")
        capture("phrase-edit")
        tap("Restaurar texto")
        find(editor).performScrollTo().assertTextContains("Tudo em ordem")
        find(editor).performScrollTo().performTextReplacement("")
        find(hasText("Concluir edição") and hasClickAction()).performScrollTo().assertIsNotEnabled()
        tap("Restaurar texto")
        tap("Testar")
        tap("Concluir edição")
        find(hasContentDescription("Limpar busca de falas")).performScrollTo().performClick()
        find(query).assertTextContains("")
        val selector = find(hasText("Confiante") and hasClickAction())
        ui.waitUntil(5000) { selector.performScrollTo().isDisplayed() }
        selector.assertIsDisplayed().performClick()
        find(hasText("Sério") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Destino")).performScrollTo().assertIsDisplayed()
        capture("focus-switch")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        tap("Mídia 1")
        find(hasContentDescription("Enquadramento horizontal")).performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(35f) }
        find(hasText("Horizontal · 35")).performScrollTo().assertIsDisplayed()
        capture("focus-crop")
        tap("Centralizar")
        find(hasText("Horizontal · 0")).performScrollTo().assertIsDisplayed()
        tap("Remover mídia")
        find(hasText("Remover mídia?")).assertIsDisplayed()
        capture("focus-media")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(file.readBytes().contentEquals(original))
        fun stageRemoval() {
            tap("Remover mídia")
            find(hasText("Confirmar remoção") and hasClickAction()).assertIsDisplayed().performClick()
            find(hasText("Recuperar mídia 1")).performScrollTo().assertIsDisplayed()
            check(file.readBytes().contentEquals(original))
        }
        stageRemoval()
        capture("flow-recover")
        tap("Recuperar mídia 1")
        find(hasText("Mídia 1")).performScrollTo().assertIsDisplayed()
        stageRemoval()
        tap("Salvar expressão")
        ui.waitUntil(10000) {
            !file.exists() && runBlocking { app.preferencesRepository.kyuPhrases.first()[expression]?.lines?.contains("Tudo em ordem") == true }
        }
    }

    @Test fun preferences() {
        enter("settings")
        val search = hasSetTextAction()
        find(search).performTextReplacement("mes financeiro")
        find(hasText("Mês financeiro") and hasClickAction()).assertIsDisplayed()
        capture("search")
        find(search).performTextReplacement("termo inexistente")
        tap("Ver todos os ajustes")
        tap("Mês financeiro")
        find(hasText("Último dia")).assertIsDisplayed()
        capture("month-range")
        find(hasContentDescription("Fechar painel")).performClick()
        tap("Agenda da Home")
        find(hasText("Ver os dias na grade do mês")).assertIsDisplayed()
        capture("agenda-choice")
        find(hasContentDescription("Fechar painel")).performClick()
        tap("Estilo dos ícones")
        find(hasContentDescription("Selecionado")).performScrollTo().assertIsDisplayed()
        capture("icon-choice")
        find(hasContentDescription("Fechar painel")).performClick()
        tap("Notificações")
        find(hasText("Horário padrão")).assertIsDisplayed()
        capture("notifications")
        tap("Horário padrão")
        androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withText("Salvar horário"))
            .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
            .check(androidx.test.espresso.assertion.ViewAssertions.matches(androidx.test.espresso.matcher.ViewMatchers.isDisplayed()))
        capture("focus-clock")
        androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(android.R.id.button2))
            .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(androidx.test.espresso.action.ViewActions.click())
    }

    @Test fun reminders() {
        enter("tool-due")
        tap("Antecedência padrão · 3 dias")
        val field = hasSetTextAction() and hasText("Dias de antecedência")
        find(field).performTextReplacement("31")
        find(hasText("Informe de 0 a 30 dias.")).performScrollTo().assertIsDisplayed()
        find(hasText("Salvar lembrete") and hasClickAction()).assertIsNotEnabled()
        tap("No dia")
        find(hasText("Avisar no vencimento.")).performScrollTo().assertIsDisplayed()
        capture("lead")
        find(hasText("Cancelar") and hasClickAction()).performClick()
        find(hasText("Antecedência padrão · 3 dias")).assertIsDisplayed()
        val buttons = ui.onAllNodes(hasText("Mais detalhes · lembrar", substring = true) and hasClickAction())
        ui.waitUntil(12000) { buttons.fetchSemanticsNodes().isNotEmpty() }
        buttons.onFirst().performScrollTo().assertIsDisplayed()
        capture("due")
        buttons.onFirst().performClick()
        tap("7d")
        find(hasText("Início da janela de aviso", substring = true)).performScrollTo().assertIsDisplayed()
        capture("individual-lead")
        find(hasText("Cancelar") and hasClickAction()).performClick()
    }

    @Test fun backupControls() {
        val repo = app.backups
        val automatic = repo.automatic
        enter("backup-settings", prepare = {
            repo.setFolder(android.net.Uri.parse("content://fixture.invalid/tree/backups"))
            automatic.setOptions(br.com.contasalfa.backup.AutomaticFrequency.WEEKLY, 5)
            br.com.contasalfa.backup.BackupHistoryKind.entries.forEach { automatic.record(it) }
        })
        val original = automatic.options.value
        fun footer(label: String) = find(hasText(label) and hasClickAction()).assertIsDisplayed()
        find(hasText("Pasta sem acesso")).performScrollTo().assertIsDisplayed()
        find(hasContentDescription("Agendamento de backup")).assertIsOn()
        find(hasText("Escolher pasta novamente") and hasClickAction()).performScrollTo().assertIsEnabled()
        capture("backup-access")
        find(hasText("Depende de acesso à pasta")).performScrollTo().assertIsDisplayed()
        capture("backup-date")
        tap("Histórico de backup")
        tap("Alertas (3)")
        find(hasText("Alertas (3)") and hasClickAction()).assertIsSelected()
        capture("backup-alerts")
        tap("Tudo (5)")
        footer("Fechar").performClick()
        tap("Retenção · 5 cópias gerenciadas")
        val field = hasSetTextAction() and hasText("Cópias")
        find(field).performScrollTo().performTextReplacement("100")
        find(field).assertTextContains("100")
        footer("Salvar").assertIsNotEnabled()
        find(hasText("Escolha entre 1 e 30 cópias.")).performScrollTo().assertIsDisplayed()
        capture("backup-invalid")
        tap("Manter configuração atual (5)")
        find(field).assertTextContains("5")
        find(hasContentDescription("Manter uma cópia a menos")).performScrollTo().performClick()
        find(field).assertTextContains("4")
        footer("Cancelar").performClick()
        check(automatic.options.value == original)
        tap("Retenção · 5 cópias gerenciadas")
        find(hasContentDescription("Manter uma cópia a mais")).performScrollTo().performClick()
        find(field).assertTextContains("6")
        capture("backup-count")
        footer("Salvar").performClick()
        ui.waitUntil(8000) { automatic.options.value.retention == 6 }
        check(br.com.contasalfa.backup.AutomaticBackupSettings(app).options.value == original.copy(retention = 6))
        tap("Retenção · 6 cópias gerenciadas")
        find(field).assertTextContains("6")
        footer("Cancelar").performClick()
        repo.setFolder(null)
    }

    @Test fun backupReview() {
        org.junit.Assume.assumeTrue(ui.activity.packageName == "br.com.contasalfa.cadastros.test" &&
            InstrumentationRegistry.getArguments().getString("structure") == "disposable")
        runBlocking {
            app.financeRepository.saveTransaction(VisualScene.entries.first(), null, 1)
        }
        val repo = app.backups
        fun ledger() = runBlocking { app.financeRepository.observeTransactions(VisualScene.december).first() }
        val before = ledger()
        val zip = java.io.ByteArrayOutputStream()
        val file = runBlocking {
            repo.writeBackup(zip)
            repo.readBackup(zip.toByteArray().inputStream())
        }
        check(file.summary.transactions > 0)
        val replace = androidx.compose.runtime.mutableStateOf(false)
        val open = androidx.compose.runtime.mutableStateOf(true)
        ui.runOnUiThread {
            ui.activity.setContent {
                StartupTheme {
                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                    if (open.value) br.com.contasalfa.feature.RestoreReview(file, replace.value, false, "", false,
                        { replace.value = it }, { open.value = false }, { error("Unexpected export") }) {
                        val mode = replace.value
                        scope.launch {
                            repo.restore(file, mode)
                            open.value = false
                        }
                    }
                }
            }
        }
        find(hasText("Arquivo válido")).performScrollTo().assertIsDisplayed()
        capture("backup-summary")
        find(hasText("Mesclar") and hasClickAction()).performScrollTo().assertIsSelected()
        tap("Substituir tudo")
        find(hasText("Substituir tudo") and hasClickAction()).assertIsSelected()
        find(hasText("Substitui os dados e as imagens atuais pelo conteúdo do ZIP.")).performScrollTo().assertIsDisplayed()
        find(hasText("Substituir e restaurar") and hasClickAction()).assertIsDisplayed()
        capture("backup-replace")
        tap("Mesclar")
        find(hasText("Mesclar e restaurar") and hasClickAction()).assertIsDisplayed()
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(5000) { !open.value }
        check(ledger() == before)

        fun addLocal() = runBlocking { app.financeRepository.saveTransaction(VisualScene.entries[1], null, 1) }
        fun restore(mode: String, action: String) {
            ui.runOnIdle { open.value = true }
            tap(mode)
            find(hasText(action) and hasClickAction()).assertIsDisplayed().performClick()
            ui.waitUntil(15000) { !open.value }
        }
        addLocal()
        val combined = ledger()
        check(combined.size == before.size + 1)
        restore("Mesclar", "Mesclar e restaurar")
        check(ledger() == combined)
        restore("Substituir tudo", "Substituir e restaurar")
        check(ledger() == before)
    }

    @Test fun legacyChoice() {
        enter("cards")
        val cards = VisualScene.cards().cards
        val current = androidx.compose.runtime.mutableStateOf<String?>("primary")
        val open = androidx.compose.runtime.mutableStateOf(true)
        ui.runOnUiThread {
            ui.activity.setContent {
                StartupTheme {
                    if (open.value) br.com.contasalfa.feature.PurchaseCardChoice(cards, current.value, { open.value = false }) {
                        current.value = it
                        open.value = false
                    }
                }
            }
        }
        fun option(name: String, cycle: String) = find(hasText(name) and hasText(cycle) and hasClickAction())
            .performScrollTo().assertIsDisplayed()
        find(hasText("Cartão da compra")).assertIsDisplayed()
        capture("legacy-current")
        option("Cartão Principal", "Fecha dia 14 · Vence dia 21").assertIsSelected()
        option("Cartão Reserva", "Fecha dia 3 · Vence dia 10").performClick()
        ui.waitUntil(5000) { !open.value && current.value == "secondary" }
        ui.runOnIdle { open.value = true }
        option("Cartão Reserva", "Fecha dia 3 · Vence dia 10").assertIsSelected()
        tap("Sem cartão · vencimento manual")
        ui.waitUntil(5000) { !open.value && current.value == null }
    }

    @Test fun groupReview() {
        enter("transaction-detail-list")
        val finance = app.financeRepository
        val dao = app.database.financeDao()
        val day = VisualScene.today
        val id = runBlocking {
            finance.saveTransaction(TransactionEntity(10000L, "Cadeira ajustável", TransactionType.EXPENSE,
                day.toEpochDay(), "Casa"), day.plusMonths(1), 3)
        }
        fun group() = runBlocking { dao.observeTransactionGroup(id).first() }
        val parts = group()
        check(parts.map { it.amountCents } == listOf(3334L, 3333L, 3333L))
        val close = androidx.compose.runtime.mutableStateOf(false)
        ui.runOnUiThread {
            ui.activity.setContent {
                StartupTheme {
                    if (!close.value) br.com.contasalfa.feature.ArcanumSheet(onDismissRequest = { close.value = true },
                        text = {
                            br.com.contasalfa.feature.TransactionEditorScreen(
                                transaction = parts.first().copy(amountCents = parts.sumOf { it.amountCents }),
                                initialType = TransactionType.EXPENSE,
                                onSave = { _, _, _, _, _, _, _ -> error("Unexpected save") },
                                onDelete = { error("Unexpected deletion") }, onCancel = { close.value = true },
                                saving = false, error = null, installmentCount = parts.size)
                        })
                }
            }
        }
        find(hasTestTag("ledger-editor-delete")).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Parcelas") and hasText("3")).performScrollTo().assertIsDisplayed()
        find(hasText("Total da compra") and hasText(formatMoney(10000L)) and
            hasAnyAncestor(hasTestTag("ledger-delete-summary"))).performScrollTo().assertIsDisplayed()
        capture("group-delete")
        find(hasText("Todas as parcelas serão removidas.")).performScrollTo().assertIsDisplayed()
        find(hasTestTag("ledger-delete-cancel")).assertIsDisplayed().performClick()
        find(hasTestTag("ledger-editor-delete")).performScrollTo().assertIsDisplayed()
        check(group() == parts)
    }

    @Test fun dataControls() {
        enter("storage-settings")
        fun entries() = runBlocking { app.financeRepository.observeTransactions(VisualScene.december).first().toSet() }
        val before = entries()
        check(before.isNotEmpty())
        fun footer(label: String) = find(hasText(label) and hasClickAction()).assertIsDisplayed().performClick()
        tap("Limpar cache")
        find(hasText("Arquivos temporários")).assertIsDisplayed()
        capture("cache")
        footer("Cancelar")
        tap("Restaurar preferências")
        find(hasText("Configurações do aplicativo")).assertIsDisplayed()
        capture("preferences")
        footer("Cancelar")
        for ((key, label) in listOf("finance" to "Apagar finanças e cenários", "local" to "Redefinir dados locais")) {
            tap(label)
            find(hasText("1 de 2 · Revisar alcance")).assertIsDisplayed()
            capture("scope-$key")
            footer("Continuar")
            find(hasText("2 de 2 · $label")).assertIsDisplayed()
            find(hasText("Apagar dados") and hasClickAction()).assertIsDisplayed()
            capture("confirm-$key")
            footer("Cancelar")
            check(entries() == before)
        }
        tap("Diagnóstico local")
        find(hasText("Integridade")).assertIsDisplayed()
        capture("diagnostic")
        footer("Fechar")
        check(entries() == before)
    }

    @Test fun acquisitions() {
        enter("acquisition-history")
        tap("Filtros")
        find(hasText("Período")).assertIsDisplayed()
        tap("3 meses")
        tap("Estornadas")
        find(hasText("Prévia do recorte")).performScrollTo().assertIsDisplayed()
        capture("purchase-filters")
        find(hasText("Aplicar filtros") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("3 meses · Estornadas")).assertIsDisplayed()
        capture("purchase-results")
        tap("Filtros (2)")
        tap("Limpar seleção")
        find(hasText("Aplicar filtros") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Tudo · Todas")).assertIsDisplayed()
        val history = find(hasTestTag("purchase-history"))
        history.performScrollToNode(hasText("Ocultar evolução"))
        find(hasText("Ocultar evolução")).performClick()
        find(hasText("Ver evolução das aquisições")).assertIsDisplayed().performClick()
        val row = hasText("Teclado Mecânico Key") and hasClickAction()
        history.performScrollToNode(row)
        find(row).assertIsDisplayed().performClick()
        history.performScrollToNode(hasText("Frete"))
        find(hasText("Composição da compra")).assertIsDisplayed()
        capture("purchase-breakdown")
        history.performScrollToNode(row)
        find(row).performClick()
        ui.onNodeWithText("Composição da compra").assertDoesNotExist()
    }

    @Test fun unexpected() {
        enter("transactions")
        fun reserve() = runBlocking { app.reserveLedger.state.first().single { it.account.id == VisualScene.id } }
        fun rows() = runBlocking { app.financeRepository.observeTransactions(VisualScene.december).first().toSet() }
        val before = reserve()
        val ledger = rows()
        tap("+ Lançar")
        tap("Lançar imprevisto")
        find(hasText("Consertos domésticos")).performScrollTo().assertIsDisplayed()
        capture("focus-reasons")
        choose("Casa")
        amount("99999,00")
        find(form and hasText("Excede a reserva em")).performScrollTo().assertIsDisplayed()
        capture("unexpected-value")
        action("Continuar").performClick()
        choose("reserve")
        find(form and hasText("O valor excede", substring = true)).performScrollTo().assertIsDisplayed()
        action("Continuar").assertIsNotEnabled()
        capture("unexpected-limit")
        find(form and hasContentDescription("Voltar")).performClick()
        amount("22,00")
        action("Continuar").performClick()
        choose("cash")
        find(form and hasText("Gasto imprevisto")).assertIsDisplayed()
        capture("unexpected-review")
        action("Salvar").performClick()
        find(form and hasText("Gasto registrado")).assertIsDisplayed()
        capture("unexpected-receipt")
        check((rows() - ledger).single().amountCents == 2200L && before == reserve())
        action("Desfazer").performClick()
        action("Salvar")
        check(rows() == ledger && before == reserve())
    }

    @Test fun periods() {
        enter("fixed-realization-history")
        find(hasText("Mensal")).assertIsDisplayed()
        capture("history-month")
        find(hasText("Anual")).assertIsDisplayed().performClick()
        find(hasText("Realizado no ano")).performScrollTo().assertIsDisplayed()
        find(hasText("Dez")).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Realizado no mês")).performScrollTo().assertIsDisplayed()
        capture("history-year")
    }

    @Test fun calendarReading() {
        enter("calendar")
        fun mode(index: Int) = find(hasTestTag("calendar-mode-$index")).performScrollTo().performClick()
        mode(1)
        find(hasContentDescription("Dia anterior do gráfico")).performScrollTo().assertIsEnabled().performClick()
        find(hasTestTag("calendar-selected-date")).assertTextEquals("Dia 15/12/2026")
        find(hasText("Resultado acumulado")).performScrollTo().assertIsDisplayed()
        capture("calendar-realized")
        find(hasContentDescription("Próximo dia do gráfico")).performScrollTo().performClick()
        find(hasTestTag("calendar-selected-date")).assertTextEquals("Dia 16/12/2026")
        mode(3)
        tap("Filtros")
        find(hasText("Eventos projetados")).performScrollTo().assertIsDisplayed()
        capture("calendar-filters")
        tap("Todos os cartões")
        find(hasText("Fatura legada") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Fechar") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Fatura legada · Tudo")).performScrollTo().assertIsDisplayed()
        capture("calendar-legacy")
        tap("Filtros")
        tap("Fatura legada")
        find(hasText("Todos os cartões") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Fechar") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Todos os cartões · Tudo")).performScrollTo().assertIsDisplayed()
        tap("Informar saldo inicial")
        val field = hasSetTextAction() and hasText("Saldo em R$")
        find(field).performScrollTo().performTextReplacement("-")
        find(hasText("Confirmar") and hasClickAction()).assertIsNotEnabled()
        find(field).performTextReplacement("-120,50")
        find(hasText("Nova referência")).performScrollTo().assertIsDisplayed()
        capture("calendar-opening")
        find(hasText("Confirmar") and hasClickAction()).assertIsEnabled().performClick()
        tap("Editar saldo inicial")
        find(field).assert(hasText("-120,50"))
        tap("Remover referência")
        find(hasText("Informar saldo inicial")).performScrollTo().assertIsDisplayed()
        find(hasText("Diferença no intervalo")).performScrollTo().assertIsDisplayed()
        capture("calendar-week")
        mode(2)
        tap("Pequenos gastos")
        find(hasSetTextAction() and hasText("Valor máximo por aquisição (R$)")).performScrollTo().performTextReplacement("45")
        find(hasText("Pequenos gastos") and hasClickAction()).performScrollTo().assertIsSelected()
        capture("calendar-small")
        tap("Valor")
        ui.onAllNodes(hasSetTextAction() and hasText("Valor máximo por aquisição (R$)")).assertCountEquals(0)
    }

    @Test fun walletSchedule() {
        enter("cards")
        fun purchases() = runBlocking { app.cardRepository.state.first().purchases.toSet() }
        fun sixth() = runBlocking {
            val snapshot = app.cardRepository.state.first()
            snapshot.parts(snapshot.purchases.single { it.id == "p1" }).single { it.index == 6 }
        }
        val before = purchases()
        val original = sixth()
        check(original.cents == 24000L && original.month == VisualScene.december.plusMonths(3))
        tap("Parcelamentos")
        find(hasText("Até este mês")).performScrollTo().assertIsDisplayed()
        capture("wallet-commitments")
        find(hasTestTag("installment-p1")).performScrollTo().assertIsDisplayed().performClick()
        tap("Ver próximas parcelas")
        find(hasText("Parcelas futuras")).performScrollTo().assertIsDisplayed()
        capture("wallet-future")
        tap("Encerrar após este mês")
        find(hasText("Retirado do parcelamento")).performScrollTo().assertIsDisplayed()
        capture("wallet-stop")
        find(hasText("Voltar") and hasClickAction()).assertIsDisplayed().performClick()
        tap("Cancelar parcelas")
        find(hasText("Cancelar parcelas?")).assertIsDisplayed()
        capture("wallet-cancel")
        find(hasText("Voltar") and hasClickAction()).assertIsDisplayed().performClick()
        check(purchases() == before)
        tap("Antecipar ou estornar parcelas")
        tap("Parcela 5")
        val discountField = hasSetTextAction() and hasText("Desconto")
        find(discountField).performScrollTo().performTextReplacement("15")
        tap("Parcela 6")
        find(discountField).assert(hasText("15").not())
        find(hasSetTextAction() and hasText("Desconto")).performScrollTo().performTextReplacement("10")
        find(hasText("Nova cobrança")).performScrollTo().assertIsDisplayed()
        capture("wallet-discount")
        find(hasText("Confirmar antecipação") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(8000) { purchases().single { it.id == "p1" }.advances().any { it.index == 6 && it.discountCents == 1000L } }
        val moved = sixth()
        check(moved.cents == 23000L && moved.month == VisualScene.december.plusMonths(1))
        find(hasText("Parcelas antecipadas")).performScrollTo().assertIsDisplayed()
        find(hasText("Desconto total")).performScrollTo().assertIsDisplayed()
        capture("wallet-reentry")
        tap("Antecipar ou estornar parcelas")
        find(hasText("Estornar parcela 6", substring = true) and hasClickAction()).performScrollTo().performClick()
        find(hasText("Parcela original")).performScrollTo().assertIsDisplayed()
        capture("wallet-reverse")
        find(hasText("Confirmar estorno") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(8000) { purchases() == before }
        check(sixth() == original)
        find(hasText("Antecipar ou estornar parcelas") and hasClickAction()).performScrollTo().assertIsDisplayed()
        ui.onNode(hasText("Parcelas antecipadas")).assertDoesNotExist()
        capture("wallet-return")
    }

    @Test fun walletMonths() {
        enter("cards")
        tap("Linha do tempo")
        val first = hasTestTag("timeline-2026-12")
        find(first).performScrollTo().assertIsDisplayed()
        capture("wallet-timeline")
        find(first).performClick()
        find(hasText("Total do mês")).performScrollTo().assertIsDisplayed()
        capture("wallet-breakdown")
    }

    @Test fun walletYear() {
        enter("cards")
        tap("Histórico")
        tap("Pagas")
        find(hasText("Total pago no ano")).performScrollTo().assertIsDisplayed()
        capture("wallet-year")
        tap(br.com.contasalfa.feature.monthLabel(VisualScene.december.minusMonths(1)))
        find(hasText("Já pago")).performScrollTo().assertIsDisplayed()
        capture("wallet-past")
        tap("Ver fatura completa")
        find(hasTestTag("card-current-invoice-total")).performScrollTo().assertIsDisplayed()
    }

    @Test fun walletAppearance() {
        enter("cards")
        val original = runBlocking { app.cardRepository.state.first().cards }
        tap("Gerenciar fatura")
        tap("Ver lançamentos")
        find(hasText("Subtotal das compras")).performScrollTo().assertIsDisplayed()
        capture("wallet-entries")
        tap("Ocultar lançamentos")
        tap("Editar cartão")
        find(hasTestTag("card-closing-day")).performScrollTo().assertIsDisplayed()
        capture("wallet-cycle")
        find(hasContentDescription("Verde")).performScrollTo().performClick()
        tap("Ajustar cor")
        find(hasText("#359971")).performScrollTo().assertIsDisplayed()
        capture("wallet-tint")
        tap("Restaurar cor inicial")
        find(hasText("#2C3E6B")).performScrollTo().assertIsDisplayed()
        find(hasContentDescription("Fechar painel")).assertIsDisplayed().performClick()
        check(runBlocking { app.cardRepository.state.first().cards } == original)
    }

    @Test fun walletSetup() {
        enter("cards")
        fun cards() = runBlocking { app.cardRepository.state.first().cards.toSet() }
        val before = cards()
        tap("+ Novo cartão")
        amount("Cartão de viagens e estudos")
        action("Continuar").performClick()
        find(form and hasText("Qual o limite total?")).assertIsDisplayed()
        amount("4500")
        find(form and hasText("Limite informado")).performScrollTo().assertIsDisplayed()
        capture("wallet-limit")
        action("Continuar").performClick()
        find(form and hasContentDescription("Verde")).performScrollTo().assertIsDisplayed().performClick()
        find(form and hasText("Cartão de viagens e estudos")).performScrollTo().assertIsDisplayed()
        capture("wallet-color")
        action("Continuar").performClick()
        fun day(n: String, summary: String, photo: String) {
            find(form and hasText(n) and hasClickAction()).performScrollTo().assertIsDisplayed().performClick()
            find(form and hasText(summary)).performScrollTo().assertIsDisplayed()
            capture(photo)
            action("Continuar").performClick()
        }
        day("27", "Fecha dia 27", "wallet-close")
        day("5", "Vence dia 5", "wallet-due")
        find(form and hasText("Resumo do cartão")).performScrollTo().assertIsDisplayed()
        capture("wallet-review")
        action("Salvar").performClick()
        find(form and hasText("Cartão cadastrado")).performScrollTo().assertIsDisplayed()
        capture("wallet-saved")
        val created = (cards() - before).single()
        check(created.name == "Cartão de viagens e estudos" && created.closeDay == 27 && created.dueDay == 5 &&
            created.limitCents == 450000L && created.color == 0xFF9FD8C3L)
        action("Desfazer").performClick()
        ui.waitUntil(8000) { cards() == before }
    }

    @Test fun walletPurchase() {
        enter("cards")
        fun records() = runBlocking { app.cardRepository.state.first() }
        val before = records()
        find(hasText("Nova compra") and hasClickAction()).performScrollTo().assertIsDisplayed()
        capture("credit-actions")
        tap("Nova compra")
        find(form and hasText("Ex.: passagem de ônibus")).assertIsDisplayed()
        capture("credit-name")
        amount("Mochila de viagem")
        action("Continuar").performClick()
        find(form and hasText("Qual foi o valor total?")).assertIsDisplayed()
        amount("100,00")
        find(form and hasText("Total no cartão")).performScrollTo().assertIsDisplayed()
        capture("credit-amount")
        action("Continuar").performClick()
        find(hasTestTag("registration-choice-primary") and hasText("Fecha dia 14 · Vence dia 21")).performScrollTo().assertIsDisplayed()
        capture("credit-issuer")
        choose("primary")
        find(hasTestTag("registration-choice-3") and hasText(formatMoney(3334L), substring = true)).performScrollTo().assertIsDisplayed()
        capture("credit-grid")
        choose("other")
        repeat(2) { find(form and hasContentDescription("Aumentar")).performScrollTo().assertIsDisplayed().performClick() }
        find(form and hasText("2 parcelas")).performScrollTo().assertIsDisplayed()
        find(form and hasText("${formatMoney(3333L)} cada")).assertIsDisplayed()
        capture("credit-parts")
        action("Continuar").performClick()
        find(form and hasText("1 parcela")).performScrollTo().assertIsDisplayed()
        capture("credit-review")
        action("Salvar").performClick()
        find(form and hasText("Valor registrado")).performScrollTo().assertIsDisplayed()
        capture("credit-saved")
        val saved = records()
        val purchase = (saved.purchases.toSet() - before.purchases.toSet()).single()
        check(purchase.cardId == "primary" && purchase.totalCents == 10000L && purchase.count == 3)
        check(saved.parts(purchase).map { it.cents } == listOf(3334L, 3333L, 3333L))
        action("Desfazer").performClick()
        ui.waitUntil(8000) { records().purchases.toSet() == before.purchases.toSet() }
    }

    @Test fun chartFamilies() {
        enter("chart-preview")
        tap("Em aberto")
        find(hasText("Em aberto") and isSelected()).assertIsDisplayed()
        capture("chart-cascade")
        tap("Linhas")
        find(hasText("Saldo acumulado por dia")).performScrollTo().assertIsDisplayed()
        capture("chart-line")
        tap("Colunas")
        find(hasText("Gastos por categoria")).performScrollTo().assertIsDisplayed()
        capture("chart-columns")
        tap("Anéis")
        val item = "Transporte · ${formatMoney(14000L)}"
        tap(item)
        find(hasText(item) and isSelected()).assertIsSelected()
        find(hasText("Participação nos gastos")).performScrollTo().assertIsDisplayed()
        capture("chart-ring")
        tap("Divergentes")
        find(hasText("A pagar na competência")).performScrollTo().assertIsDisplayed()
        capture("chart-diverging")
        tap("Mapa de calor")
        val day = hasContentDescription("Dia 14, ${formatMoney(-14000L)}") and hasClickAction()
        find(day).performScrollTo().assertIsDisplayed().performClick()
        find(day).assertIsSelected()
        find(hasText("Dia 14")).performScrollTo().assertIsDisplayed()
        capture("chart-heat")
        val last = hasContentDescription("Dia 31,", substring = true) and hasClickAction()
        find(last).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Dia 31")).performScrollTo().assertIsDisplayed()
        find(last).assertIsDisplayed().assertIsSelected()
        capture("chart-last")
    }

    @Test fun categoryIdentity() {
        enter("registration-category")
        fun categories() = runBlocking { app.preferencesRepository.limitPresentation.first() }
        val before = categories()
        amount("Sem categoria")
        action("Continuar").assertIsNotEnabled()
        find(form and hasText("Escolha um nome diferente de Sem categoria.")).performScrollTo().assertIsDisplayed()
        capture("identity-invalid")
        amount("Mobilidade urbana")
        action("Continuar").performClick()
        find(form and hasText("Categoria em edição")).performScrollTo().assertIsDisplayed()
        capture("identity-symbol")
        find(form and hasText("Transporte") and hasClickAction()).performScrollTo().performClick()
        find(form and hasContentDescription("Verde")).performScrollTo().assertIsDisplayed().performClick()
        find(form and hasText("Transporte · Verde")).performScrollTo().assertIsDisplayed()
        capture("identity-color")
        action("Continuar").performClick()
        find(form and hasText("Identidade da categoria")).performScrollTo().assertIsDisplayed()
        capture("identity-review")
        action("Salvar").performClick()
        find(form and hasText("Categoria cadastrada")).performScrollTo().assertIsDisplayed()
        capture("identity-receipt")
        check(categories().values.single { it.categoryName == "Mobilidade urbana" } ==
            LimitPresentation(0x79C9AD, null, "Mobilidade urbana", LimitIcon.TRANSPORT))
        action("Desfazer").performClick()
        ui.waitUntil(8000) { categories() == before }
    }

    @Test fun reserveCreation() {
        enter("emergency-reserve", includeReserve = false)
        tap("Configurar reserva")
        fun fill(label: String, value: String) {
            find(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(value)
        }
        fill("Objetivo", "6000")
        fill("Aporte mensal planejado", "250")
        fill("Custo essencial mensal", "0")
        find(hasText("Informe um custo positivo ou deixe vazio.")).performScrollTo().assertIsDisplayed()
        find(hasText("Salvar") and hasClickAction()).assertIsNotEnabled()
        capture("reserve-invalid")
        fill("Custo essencial mensal", "1000")
        find(hasText("6,0 meses")).performScrollTo().assertIsDisplayed()
        capture("reserve-new")
        find(hasText("Salvar") and hasClickAction()).assertIsEnabled().performClick()
        fun read() = runBlocking { app.reserveLedger.state.first().singleOrNull { it.account.id == VisualScene.id } }
        ui.waitUntil(8000) { read() != null }
        val record = checkNotNull(read())
        check(record.savedCents == 0L && record.account.targetCents == 600000L &&
            record.account.monthlyCents == 25000L && record.account.essentialMonthlyCents == 100000L)
    }

    @Test fun essentialBreakdown() {
        enter("emergency-reserve")
        fun read() = runBlocking { app.reserveLedger.state.first().single { it.account.id == VisualScene.id } }
        val initial = read()
        tap("Editar despesas essenciais")
        find(hasText("Custo essencial mensal")).performScrollTo().assertIsDisplayed()
        capture("essential-overview")
        tap("Fixos e parcelas")
        find(hasText("Contas fixas ativas")).performScrollTo().assertIsDisplayed()
        capture("essential-fixed")
        tap("Média de gastos")
        tap("6 meses")
        find(hasText("6 meses") and hasClickAction()).assertIsSelected()
        capture("essential-average")
        find(hasText("Manual") and isNotSelected()).performScrollTo().assertIsDisplayed().performClick()
        tap("Adicionar despesa")
        val save = hasText("Salvar despesas essenciais") and hasClickAction()
        find(save).assertIsNotEnabled()
        find(hasText("Dê um nome à despesa.")).performScrollTo().assertIsDisplayed()
        capture("essential-empty")
        find(hasSetTextAction() and hasText("Despesa")).performScrollTo().performTextReplacement("Farmácia")
        find(hasSetTextAction() and hasText("Valor mensal")).performScrollTo().performTextReplacement("100")
        find(hasText("Custo na competência")).performScrollTo().assertIsDisplayed()
        capture("essential-added")
        find(save).assertIsEnabled().performClick()
        ui.waitUntil(8000) { read().account.essentialMonthlyCents == 130000L }
        check(read().savedCents == initial.savedCents)
        check(decodeEssentialCosts(checkNotNull(read().account.essentialCosts)).any { it.name == "Farmácia" && it.cents == 10000L })
    }

    @Test fun goalControls() {
        val repo = app.reserveLedger
        enter("financial-goals", prepare = {
            val image = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888)
            image.eraseColor(android.graphics.Color.rgb(32, 120, 119))
            val output = java.io.ByteArrayOutputStream()
            check(image.compress(Bitmap.CompressFormat.JPEG, 85, output))
            image.recycle()
            repo.setGoalPhoto("g1", android.util.Base64.encodeToString(output.toByteArray(), android.util.Base64.NO_WRAP))
        })
        fun read() = runBlocking { repo.state.first().single { it.account.id == "g1" } }
        fun photo() = runBlocking { repo.observeGoalPhoto("g1").first() }
        val before = read()
        val original = checkNotNull(photo()).jpeg
        find(hasTestTag("goal-details-g1")).performScrollTo().performClick()
        find(hasContentDescription("Trocar foto da meta")).performScrollTo().assertIsDisplayed()
        fun remove() {
            find(hasContentDescription("Opções da meta")).performScrollTo().performClick()
            find(hasText("Arquivar meta") and hasClickAction()).performScrollTo().assertIsNotEnabled()
            capture("focus-menu")
            tap("Remover foto da meta")
            find(hasContentDescription("Foto atual")).performScrollTo().assertIsDisplayed()
            capture("focus-photo")
        }
        remove()
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        check(photo()?.jpeg == original)
        remove()
        find(hasText("Remover foto") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(8000) { photo() == null }
        find(hasContentDescription("Adicionar foto da meta")).performScrollTo().assertIsDisplayed()
        find(hasContentDescription("Aumentar Aporte mensal")).performScrollTo().performClick()
        find(hasText("Revisar ${formatMoney(before.account.monthlyCents + 2500)}/mês")).performScrollTo().assertIsDisplayed()
        capture("focus-scenario")
        tap("Restaurar plano atual")
        find(hasText("Revisar ${formatMoney(before.account.monthlyCents)}/mês")).performScrollTo().assertIsDisplayed()
        check(read() == before)
        fun increase(label: String) = find(hasContentDescription("Aumentar $label")).performScrollTo().performClick()
        increase("Aporte mensal")
        increase("Aporte extra hoje")
        increase("Rendimento est. (a.a.)")
        val next = before.account.monthlyCents + 2500L
        val review = "Revisar ${formatMoney(next)}/mês"
        val field = hasSetTextAction() and hasText("Aporte mensal")
        find(hasText("Simulado")).performScrollTo().assertIsDisplayed()
        capture("goal-curves")
        tap(review)
        find(hasText("Revisão do cenário")).performScrollTo().assertIsDisplayed()
        find(hasText("Aumento mensal")).performScrollTo().assertIsDisplayed()
        capture("goal-proposal")
        tap("Restaurar aporte")
        find(field).assertTextContains(br.com.contasalfa.feature.moneyInput(before.account.monthlyCents))
        find(hasContentDescription("Fechar painel")).performClick()
        check(read() == before)
        tap(review)
        find(field).assertTextContains(br.com.contasalfa.feature.moneyInput(next))
        find(hasText("Salvar") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(8000) { read().account.monthlyCents == next }
        check(read() == before.copy(account = before.account.copy(monthlyCents = next)))
        tap("Ajustar planejamento")
        find(field).performScrollTo().assertTextContains(br.com.contasalfa.feature.moneyInput(next))
        capture("goal-saved")
    }

    @Test fun serviceLifecycle() {
        val dao = app.database.planningDao()
        enter("fixed-subscriptions", prepare = { check(dao.endFixed("2026-12", "visual-news") == 1) })
        fun records() = runBlocking { dao.allFixed().associateBy { it.id } }
        val before = records()
        val paid = runBlocking { dao.recordedPayments().toSet() }
        find(hasTestTag("subscription-details-visual-music")).performScrollTo().performClick()
        tap("Gerenciar cobrança")
        tap("Editar valor deste mês")
        find(hasSetTextAction() and hasText("Cobrança da assinatura")).performScrollTo().performTextReplacement("50")
        find(hasText("Redução")).performScrollTo().assertIsDisplayed()
        capture("focus-service")
        repeat(2) { find(hasText("Voltar") and hasClickAction()).assertIsDisplayed().performClick() }
        tap("Encerrar assinatura")
        find(hasText("Encerrar") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(8000) { records()["visual-music"]?.endsBefore == "2027-01" }
        find(hasText("Desfazer encerramento")).performScrollTo().assertIsDisplayed()
        capture("focus-scheduled")
        tap("Desfazer encerramento")
        ui.waitUntil(8000) { records() == before }
        tap("Encerradas")
        find(hasTestTag("subscription-details-visual-news")).performScrollTo().performClick()
        tap("Reativar assinatura")
        ui.waitUntil(8000) { records().getValue("visual-news").endsBefore == null }
        tap("Ativas")
        find(hasTestTag("subscription-details-visual-news")).performScrollTo().assertIsDisplayed()
        capture("focus-resumed")
        check(runBlocking { dao.recordedPayments().toSet() } == paid)
    }

    @Test fun incomeCorrection() {
        enter("fixed-center")
        val dao = app.database.planningDao()
        val before = runBlocking { dao.allPayments().toSet() }
        find(hasTestTag("occurrence-visual-freelance-2026-12") and hasText("Freela UI/UX"))
            .performScrollTo().assertIsDisplayed().performClick()
        tap("Gerenciar Freela UI/UX")
        tap("Editar valor deste mês")
        find(hasSetTextAction() and hasText("Receita prevista")).performScrollTo().performTextReplacement("675")
        find(hasText("Aumento")).performScrollTo().assertIsDisplayed()
        capture("focus-income")
        find(hasText("Voltar") and hasClickAction()).assertIsDisplayed().performClick()
        check(runBlocking { dao.allPayments().toSet() } == before)
    }

    @Test fun weeklyOverage() {
        enter("planning-limits/${VisualScene.december}", prepare = {
            app.preferencesRepository.changeRegistrationRules { rules ->
                rules.copy(weeklyLimits = mapOf(limitCategoryKey("Alimentação") to WeeklyLimit("Alimentação", 20000L)))
            }
        })
        find(hasText("Acima do limite")).performScrollTo().assertIsDisplayed()
        find(hasText(formatMoney(4690))).performScrollTo().assertIsDisplayed()
        tap("Ver gastos da semana")
        find(hasText("Padaria Artesanal")).performScrollTo().assertIsDisplayed()
        find(hasText("Supermercado Estação")).performScrollTo().assertIsDisplayed()
        capture("flow-week")
        tap("Ocultar gastos da semana")
        ui.onNode(hasText("Padaria Artesanal")).assertDoesNotExist()
    }

    @Test fun incomeSettlement() {
        enter("fixed-center")
        val dao = app.database.planningDao()
        val id = "visual-freelance"
        fun movements() = runBlocking { dao.recordedPayments().map { it.data }.filter { it.id == id && it.month == "2026-12" } }
        fun current() = runBlocking { dao.allPayments().map { it.data }.singleOrNull { it.id == id && it.month == "2026-12" } }
        fun manage() {
            val row = hasTestTag("occurrence-visual-freelance-2026-12")
            find(row).performScrollTo().assertIsDisplayed()
            if (ui.onAllNodes(hasText("Gerenciar Freela UI/UX")).fetchSemanticsNodes().isEmpty()) find(row).performClick()
            tap("Gerenciar Freela UI/UX")
        }
        fun footer(label: String) = find(hasText(label) and hasClickAction()).assertIsDisplayed()
        fun replace(label: String, value: String) = find(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(value)
        check(movements().isEmpty())
        manage()
        tap("Editar valor deste mês")
        replace("Receita prevista", "675")
        footer("Salvar valor").performClick()
        ui.waitUntil(10000) { current()?.overrideCents == 67500L }
        check(current()?.originalCents == 60000L)
        manage()
        find(hasText("Ajustado neste mês")).performScrollTo().assertIsDisplayed()
        capture("flow-adjusted")
        tap("Editar valor deste mês")
        find(hasText("Receita prevista") and hasSetTextAction()).assertTextContains("675,00")
        replace("Receita prevista", "700")
        find(hasText("Aumento")).performScrollTo().assertIsDisplayed()
        find(hasText(formatMoney(2500L))).performScrollTo().assertIsDisplayed()
        capture("flow-change")
        footer("Voltar").performClick()
        replace("Data do movimento", "31/11/2026")
        footer("Registrar quitação").assertIsNotEnabled()
        find(hasText("Confira a data no formato DD/MM/AAAA.")).performScrollTo().assertIsDisplayed()
        replace("Data do movimento", "17/12/2026")
        footer("Registrar quitação").assertIsNotEnabled()
        find(hasText("Use hoje ou uma data anterior.")).performScrollTo().assertIsDisplayed()
        capture("flow-future")
        tap("Hoje")
        tap("Parcial")
        replace("Valor efetivo", "125")
        find(hasText("A receber depois")).performScrollTo().assertIsDisplayed()
        capture("flow-partial")
        footer("Registrar parcial").assertIsEnabled().performClick()
        ui.waitUntil(10000) { movements().singleOrNull()?.cents == 12500L }
        manage()
        replace("Valor efetivo", "23")
        tap("Editar movimento de 16/12/2026")
        find(hasText("Movimento de 16/12/2026")).performScrollTo().assertIsDisplayed()
        capture("flow-edit")
        footer("Voltar").performClick()
        find(hasText("Valor efetivo") and hasSetTextAction()).assertTextContains("23")
        tap("Editar movimento de 16/12/2026")
        replace("Valor efetivo", "150")
        find(hasText(formatMoney(52500L))).performScrollTo().assertIsDisplayed()
        capture("flow-balance")
        footer("Registrar parcial").performClick()
        ui.waitUntil(10000) { movements().singleOrNull()?.cents == 15000L }
        manage()
        find(hasText("Estornar movimento de 16/12/2026")).performScrollTo().assertIsDisplayed()
        capture("flow-reverse")
        tap("Estornar movimento de 16/12/2026")
        find(hasText("Valor a estornar") and hasText(formatMoney(15000L))).performScrollTo().assertIsDisplayed()
        capture("income-reverse")
        footer("Confirmar estorno").performClick()
        ui.waitUntil(10000) { movements().isEmpty() }
        check(current()?.overrideCents == 67500L && current()?.paid == false)
        manage()
        find(hasText("Valor efetivo") and hasSetTextAction()).assertTextContains("675,00")
        footer("Voltar").performClick()
    }

    @Test fun goalBudget() {
        enter("financial-goals")
        fun read() = runBlocking { app.reserveLedger.state.first().single { it.account.id == "g1" } }
        val before = read()
        find(hasTestTag("goal-details-g1")).performScrollTo().assertIsDisplayed()
        capture("goal-actions")
        find(hasTestTag("goal-details-g1")).performClick()
        tap("Ajustar planejamento")
        find(hasText("Falta juntar")).performScrollTo().assertIsDisplayed()
        capture("goal-schedule")
        find(hasText("Aporte mensal") and hasSetTextAction()).performScrollTo().performTextReplacement("500")
        val deadline = hasText("Prazo desejado · AAAA-MM (opcional)") and hasSetTextAction()
        find(deadline).performScrollTo().performTextReplacement("2027-13")
        find(hasText("Confira o prazo. Use AAAA-MM ou deixe vazio.")).performScrollTo().assertIsDisplayed()
        find(hasText("Salvar") and hasClickAction()).assertIsNotEnabled()
        capture("goal-invalid")
        find(deadline).performScrollTo().performTextReplacement("2027-07")
        find(hasText("Aumento mensal")).performScrollTo().assertIsDisplayed()
        capture("goal-difference")
        find(hasText("Salvar") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(8000) { read().account.monthlyCents == 50000L }
        check(read() == before.copy(account = before.account.copy(monthlyCents = 50000L, desiredMonth = "2027-07")))
    }

    @Test fun goalCreation() {
        enter("financial-goals")
        val name = "Curso de fotografia"
        fun account() = runBlocking { app.reserveLedger.state.first().singleOrNull { it.account.name == name } }
        find(hasContentDescription("Nova meta")).performScrollTo().assertIsDisplayed().performClick()
        amount(name)
        action("Continuar").performClick()
        find(form and hasText("Quanto quer juntar?")).assertIsDisplayed()
        amount("600,00")
        find(form and hasText("Saldo inicial")).performScrollTo().assertIsDisplayed()
        capture("goal-target")
        action("Continuar").performClick()
        find(hasTestTag("registration-choice-6") and hasText(formatMoney(10000L), substring = true)).performScrollTo().assertIsDisplayed()
        capture("goal-terms")
        choose("6")
        find(form and hasText("Sugestão mensal")).performScrollTo().assertIsDisplayed()
        capture("goal-plan")
        action("Salvar").performClick()
        find(form and hasText("Não definido")).performScrollTo().assertIsDisplayed()
        capture("goal-created")
        val created = checkNotNull(account())
        check(created.savedCents == 0L && created.account.monthlyCents == 0L &&
            created.account.targetCents == 60000L && created.account.desiredMonth == VisualScene.december.plusMonths(6).toString())
        action("Concluir").performClick()
        find(hasContentDescription("Opções de $name")).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Editar") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Sem aporte mensal planejado.")).performScrollTo().assertIsDisplayed()
        capture("goal-edit")
        find(hasText("Salvar") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(8000) { ui.onAllNodesWithText("Sem aporte mensal planejado.").fetchSemanticsNodes().isEmpty() }
        check(account() == created)
    }

    @Test fun goalAllocation() {
        enter("financial-goals")
        tap("Distribuir dinheiro")
        tap("Manual")
        val option = isToggleable() and hasText("Notebook Trabalho")
        find(option).performScrollTo().assertIsOn().performClick()
        find(option).assertIsOff()
        capture("goal-exclude")
        find(option).performClick()
        find(option).assertIsOn()
        find(hasText("Confirmar distribuição") and hasClickAction()).assertIsNotEnabled()
        val field = hasSetTextAction() and hasAnyAncestor(hasTestTag("allocation-g1"))
        find(field).performScrollTo().performTextReplacement("2400")
        find(hasText("Excede o objetivo", substring = true)).performScrollTo().assertIsDisplayed()
        capture("allocation-excess")
        tap("Usar o limite da meta")
        find(field).assertTextContains("2350,00")
        find(hasText("Confirmar distribuição") and hasClickAction()).assertIsNotEnabled()
        find(field).performScrollTo().performTextReplacement("20")
        find(hasSetTextAction() and hasText("Valor para distribuir")).performScrollTo().performTextReplacement("20")
        find(hasText("Após o aporte")).performScrollTo().assertIsDisplayed()
        capture("allocation-valid")
        find(hasText("Confirmar distribuição") and hasClickAction()).assertIsEnabled()
    }

    @Test fun goalHistory() {
        enter("financial-goals")
        find(hasContentDescription("Histórico de movimentos")).performScrollTo().assertIsDisplayed().performClick()
        val field = hasText("Buscar meta, movimento ou data") and hasSetTextAction()
        tap("Ritmo das metas")
        find(hasText("Até três meses completos anteriores")).performScrollTo().assertIsDisplayed()
        tap("Ocultar ritmo")
        find(field).performScrollTo().performTextReplacement("Notebook")
        find(hasText("Resultado do filtro · 2")).performScrollTo().assertIsDisplayed()
        capture("history-name")
        find(field).performScrollTo().performTextReplacement("14/12/2026")
        find(hasText("Resultado do filtro · 1")).performScrollTo().assertIsDisplayed()
        capture("history-date")
        find(field).performScrollTo().performTextReplacement("sem correspondência")
        find(hasText("Sem movimentos neste filtro.")).performScrollTo().assertIsDisplayed()
        capture("goal-empty")
        tap("Limpar filtros")
        find(field).performScrollTo().assertTextContains("")
        ui.onNodeWithText("Sem movimentos neste filtro.").assertDoesNotExist()
    }

    @Test fun reserveHistory() {
        enter("emergency-reserve")
        tap("Histórico da reserva")
        tap("Retiradas")
        val row = hasTestTag("reserve-move-withdrawal")
        find(row).performScrollTo().assertIsDisplayed()
        capture("reserve-list")
        find(row).performClick()
        find(hasText("Variação da reserva")).performScrollTo().assertIsDisplayed()
        capture("reserve-entry")
    }

    @Test fun protectionPlan() {
        enter("emergency-reserve")
        fun account() = runBlocking { app.reserveLedger.state.first().single { it.account.id == VisualScene.id } }
        val before = account()
        find(hasContentDescription("Ajustar objetivo")).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Falta proteger")).performScrollTo().assertIsDisplayed()
        capture("protection-target")
        find(hasContentDescription("Ajuda")).assertIsDisplayed().performClick()
        find(hasText("Meses de proteção", substring = true)).assertIsDisplayed()
        capture("help-target")
        find(hasText("Entendi") and hasClickAction()).performClick()
        find(hasContentDescription("Voltar à tela anterior")).assertIsDisplayed().performClick()
        find(hasContentDescription("Ajustar recomposição")).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Falta recompor")).performScrollTo().assertIsDisplayed()
        capture("protection-plan")
        find(hasContentDescription("Ajuda")).assertIsDisplayed().performClick()
        find(hasText("A proteção anterior repõe", substring = true)).assertIsDisplayed()
        capture("help-recovery")
        find(hasText("Entendi") and hasClickAction()).performClick()
        tap("Objetivo completo")
        find(hasText("Falta para o objetivo completo")).performScrollTo().assertIsDisplayed()
        capture("full-target")
        find(hasText("Encerrar plano de recomposição") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Saldo mantido")).assertIsDisplayed()
        capture("protection-stop")
        find(hasText("Cancelar") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasContentDescription("Voltar à tela anterior")).assertIsDisplayed().performClick()
        check(account() == before)
    }

    @Test fun reserveSettings() {
        enter("emergency-reserve")
        fun read() = runBlocking { app.reserveLedger.state.first().single { it.account.id == VisualScene.id } }
        val before = read()
        find(hasContentDescription("Opções da reserva")).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Editar") and hasClickAction()).assertIsDisplayed()
        capture("reserve-options")
        find(hasText("Editar") and hasClickAction()).performClick()
        tap("Usar habitual")
        tap("Pausar")
        find(hasText("Pausado")).performScrollTo().assertIsDisplayed()
        find(hasText("Pausar") and hasClickAction()).performScrollTo().assertIsSelected().assertIsDisplayed()
        capture("reserve-pause")
        find(hasText("Salvar") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(8000) { read().account.temporaryMonthlyCents == 0L }
        check(read() == before.copy(account = before.account.copy(temporaryMonthlyCents = 0L)))
        tap("Ajustar aporte habitual")
        val field = hasText("Aporte mensal") and hasSetTextAction()
        find(field).performScrollTo().performTextReplacement("500")
        find(hasText("Aumento mensal")).performScrollTo().assertIsDisplayed()
        capture("reserve-increase")
        tap("Restaurar aporte")
        find(field).assertTextContains("400,00")
        find(hasText("Salvar") and hasClickAction()).assertIsEnabled().performClick()
        ui.waitUntil(8000) { ui.onAllNodes(field).fetchSemanticsNodes().isEmpty() }
        check(read().account.monthlyCents == before.account.monthlyCents)
    }

    @Test fun completeRecovery() {
        enter("emergency-reserve")
        fun read() = runBlocking { app.reserveLedger.state.first().single { it.account.id == VisualScene.id } }
        val before = read()
        find(hasContentDescription("Ajustar recomposição")).performScrollTo().performClick()
        tap("Objetivo completo")
        find(hasText("Salvar plano") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(8000) { read().account.referenceCents == before.account.targetCents }
        find(hasContentDescription("Ajustar recomposição")).performScrollTo().performClick()
        find(hasText("Encerrar plano de recomposição") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Encerrar") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(8000) { read().account.referenceCents == null }
        check(read() == before.copy(account = before.account.copy(referenceCents = null, temporaryMonthlyCents = null)))
    }

    @Test fun goals() {
        enter("financial-goals")
        fun balance() = runBlocking { app.reserveLedger.state.first().single { it.account.id == "g1" } }
        val before = balance()
        find(hasTestTag("goal-withdraw")).performScrollTo().assertIsDisplayed()
        capture("goal-summary")
        find(hasTestTag("goal-withdraw")).performClick()
        val pick = hasTestTag("goal-picker-g1") and hasText(formatMoney(before.savedCents))
        find(pick).performScrollTo().assertIsDisplayed()
        capture("goal-picker")
        find(pick).performClick()
        find(hasTestTag("registration-choice-withdraw") and hasText("Devolver ao saldo livre")).performScrollTo().assertIsDisplayed()
        capture("goal-direction")
        choose("withdraw")
        find(hasTestTag("registration-choice-g1") and hasText("Guardado · ${formatMoney(before.savedCents)}")).assertIsDisplayed()
        capture("goal-choice")
        choose("g1")
        amount("99999,00")
        action("Continuar").assertIsNotEnabled()
        find(form and hasText("Você pode retirar até", substring = true)).performScrollTo().assertIsDisplayed()
        capture("goal-excess")
        amount("12,00")
        action("Continuar").assertIsEnabled().performClick()
        find(form and hasText(formatMoney(before.savedCents - 1200))).performScrollTo().assertIsDisplayed()
        capture("goal-review")
        action("Registrar movimento").performClick()
        find(form and hasText("Retirada registrada")).assertIsDisplayed()
        find(form and hasText(before.account.name)).assertIsDisplayed()
        capture("goal-receipt")
        check(balance().savedCents == before.savedCents - 1200)
        action("Desfazer").performClick()
        action("Registrar movimento")
        check(balance() == before)
    }

    @Test fun reserve() {
        enter("emergency-reserve")
        fun reserve() = runBlocking { app.reserveLedger.state.first().single { it.account.id == VisualScene.id } }
        val before = reserve()
        tap("Retirar")
        find(form and hasText("Guardado agora")).assertIsDisplayed()
        capture("reserve-action")
        choose("withdraw")
        amount("99999,00")
        action("Continuar").assertIsNotEnabled()
        find(form and hasText("Você pode retirar até", substring = true)).performScrollTo().assertIsDisplayed()
        amount("10,00")
        find(form and hasText(formatMoney(before.savedCents - 1000))).performScrollTo().assertIsDisplayed()
        capture("reserve-value")
        action("Continuar").performClick()
        find(form and hasText("Destino · saldo livre")).assertIsDisplayed()
        capture("reserve-source")
        choose("source")
        find(form and hasText("Guardado após a operação")).assertIsDisplayed()
        capture("reserve-review")
        action("Registrar movimento").performClick()
        find(form and hasText("Retirada registrada")).assertIsDisplayed()
        capture("reserve-receipt")
        check(reserve().savedCents == before.savedCents - 1000)
        action("Desfazer").performClick()
        action("Registrar movimento")
        check(reserve() == before)
    }

    @Test fun fixedBillForm() = scheduleForm("bill")
    @Test fun fixedIncomeForm() = scheduleForm("income")
    @Test fun fixedServiceForm() = scheduleForm("service")

    private fun scheduleForm(kind: String) {
        val service = kind == "service"
        val income = kind == "income"
        enter(if (service) "fixed-subscriptions" else "fixed-center")
        fun records() = runBlocking { app.database.planningDao().allFixed().toSet() }
        val before = records()
        if (income) {
            tap("Filtrar")
            tap("Receitas")
            find(hasText("Recorrências no recorte")).performScrollTo().assertIsDisplayed()
            capture("series-filter")
            tap("Limpar filtros")
            ui.onNode(hasText("Limpar filtros")).assertDoesNotExist()
            tap("Receitas")
            find(hasText("Concluir") and hasClickAction()).assertIsDisplayed().performClick()
        }
        if (!service) {
            find(hasText("Nova receita")).performScrollTo().assertIsDisplayed()
            capture("$kind-actions")
        }
        if (service) {
            find(hasTestTag("subscription-details-visual-music")).performScrollTo().assertIsDisplayed().performClick()
            find(hasText("Encerrar assinatura")).performScrollTo().assertIsDisplayed()
            capture("series-details")
            tap("Encerrar assinatura")
            find(hasText("Sem previsão a partir de")).performScrollTo().assertIsDisplayed()
            capture("series-ending")
            find(hasText("Voltar") and hasClickAction()).assertIsDisplayed().performClick()
            check(records() == before)
            find(hasContentDescription("Adicionar")).performScrollTo().assertIsDisplayed().performClick()
        } else tap(if (income) "Nova receita" else "Nova conta fixa")
        fun inspect(label: String, stage: String) {
            find(form and hasText(label)).performScrollTo().assertIsDisplayed()
            capture("$kind-$stage")
        }
        val name = when { income -> "Aulas de desenho"; service -> "Biblioteca digital"; else -> "Condomínio" }
        inspect("Competência", "name")
        amount(name)
        action("Continuar").performClick()
        find(form and hasText(if (income) "Quanto você recebe?" else "Qual é o valor?")).assertIsDisplayed()
        amount("120,00")
        inspect("Tipo", "amount")
        action("Continuar").performClick()
        if (service) {
            inspect("Por cobrança", "cycle")
            choose("annual")
        }
        find(form and hasText("23") and hasClickAction()).performScrollTo().performClick()
        inspect("23/12/2026", "day")
        action("Continuar").performClick()
        inspect("Dia escolhido", "options")
        choose(when { income -> "fortnightly"; service -> "Pix"; else -> "yes" })
        inspect(if (income) "Seguinte" else if (service) "Por cobrança" else "2 dias antes", "review")
        action("Salvar").performClick()
        action("Desfazer").assertIsEnabled()
        inspect(if (income) "Por recebimento" else "Por cobrança", "saved")
        val new = (records() - before).single()
        check(new.name == name && new.income == income && new.cents == 12000L)
        when {
            income -> check(new.intervalDays == 14 && new.firstDueEpochDay == VisualScene.december.atDay(23).toEpochDay())
            service -> check(new.subscription == true && new.intervalMonths == 12 && new.method == "Pix")
            else -> check(new.dueDay == 23)
        }
        action("Desfazer").performClick()
        ui.waitUntil(8000) { records() == before }
    }

    @Test fun recurring() {
        enter("fixed-center")
        fun records() = runBlocking { app.database.planningDao().allFixed().toSet() }
        val before = records()
        find(hasText("Internet Fibra 600Mb") and hasClickAction()).performScrollTo()
        capture("agenda")
        tap("Internet Fibra 600Mb")
        find(hasText("Gerenciar Internet Fibra 600Mb")).performScrollTo().assertIsDisplayed()
        capture("series-expanded")
        tap("Gerenciar Internet Fibra 600Mb")
        fun back() = find(hasText("Voltar") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Previsto originalmente")).assertIsDisplayed()
        capture("recurring")
        tap("Editar valor deste mês")
        val field = hasText("Novo valor da obrigação") and hasSetTextAction()
        find(field).performScrollTo().performTextReplacement("132,00")
        find(hasText(formatMoney(13200))).assertIsDisplayed()
        capture("monthly")
        back()
        tap("Programar reajuste")
        find(field).assertTextContains("110,00")
        find(hasText("Reajuste programado")).assertIsDisplayed()
        find(field).performTextReplacement("120")
        find(hasText("Aumento")).performScrollTo().assertIsDisplayed()
        find(hasText("Salvar valor") and hasText(formatMoney(12000))).assertIsDisplayed()
        capture("revision")
        back()
        tap("Remover deste mês")
        find(hasText("Remover desta competência")).assertIsDisplayed()
        capture("remove")
        back()
        tap("Observação e aparência")
        find(hasText("0 / 500")).assertIsDisplayed()
        capture("appearance")
        tap("Verde")
        find(hasText("#29936E")).performScrollTo().assertIsDisplayed()
        capture("flow-color")
        tap("Restaurar cor padrão")
        ui.onNode(hasText("#29936E")).assertDoesNotExist()
        back()
        check(records() == before)
        tap("Gerenciar Internet Fibra 600Mb")
        tap("Observação e aparência")
        tap("Verde")
        find(hasText("Salvar preferências") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(10000) { records().single { it.id == "visual-wifi" }.colorRgb == 0x29936e }
    }
}
