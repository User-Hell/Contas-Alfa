package br.com.contasalfa.data

import br.com.contasalfa.feature.revealControl

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import br.com.contasalfa.MainActivity
import br.com.contasalfa.ContasAlfaApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import br.com.contasalfa.feature.transactionDateFormat
import java.time.YearMonth
import org.junit.Rule
import org.junit.Test

class ArcanumFeaturesTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun hidesHomeAmountsAndRemembersTheChoiceAcrossRecreation() {
        val prefs = (compose.activity.application as ContasAlfaApplication).preferencesRepository
        val original = runBlocking { prefs.privateHome.first() }
        try {
            runBlocking { prefs.setPrivateHome(false) }
            await("Ocultar valores")
            compose.onNodeWithText("Ocultar valores").performScrollTo().assertIsDisplayed().performClick()
            await("Valores ocultos")
            compose.onNodeWithText("Pode gastar").assertDoesNotExist()

            compose.activityRule.scenario.recreate()
            await("Valores ocultos")
            compose.onNodeWithText("Mostrar valores").performScrollTo().assertIsDisplayed().performClick()
            await("Ocultar valores")
        } finally {
            runBlocking { prefs.setPrivateHome(original) }
        }
    }

    @Test
    fun calendarOpensADayFilterInTheLedgerAndCanGoBack() {
        compose.onNodeWithTag("tab-transactions").performClick()
        compose.onNodeWithContentDescription("Opções do extrato").performClick()
        compose.onNodeWithText("Calendário").performClick()
        await("Calendário financeiro")
        compose.onNodeWithTag("calendar-day-2").performScrollTo().assertIsDisplayed().performClick()
        val day = YearMonth.now().atDay(2).format(transactionDateFormat)
        compose.onNodeWithText("Dia $day").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ver extrato do dia").performScrollTo().performClick()
        await("Filtros ativos: $day")
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("Calendário financeiro")
        fun capture(name: String) {
            val rendered = compose.onRoot().captureToImage().asAndroidBitmap()
            java.io.File(compose.activity.cacheDir, "rev2-$name.png").outputStream().use {
                check(rendered.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        compose.onNodeWithTag("calendar-mode-0").performScrollTo().assertIsSelected()
        capture("calendario-agenda")
        compose.onNodeWithTag("calendar-mode-1").performScrollTo().performClick().assertIsSelected()
        await("Fluxo financeiro diário")
        compose.onNodeWithTag("calendar-mode-2").revealControl().performClick()
        compose.onNodeWithTag("calendar-habits-heading").revealControl().assertIsSelected()
        await("Aquisições registradas em Compras, na data da aquisição.")
        compose.onNodeWithContentDescription("Voltar").revealControl().performClick()
        compose.onNodeWithTag("calendar-mode-0").revealControl().assertIsSelected()
        compose.onNodeWithTag("calendar-mode-3").performScrollTo().performClick().assertIsSelected()
        await("Concentração de compromissos")
        capture("calendario-projecoes")
    }

    @Test
    fun calendarOpensTheScheduledObligationAndRecordsItsPayment() {
        val app = compose.activity.application as ContasAlfaApplication
        val month = YearMonth.now()
        val title = "Obrigação do calendário"
        val draft = FixedDraft(title, 12_345L, false, 2, "", null, null, null)
        val id = runBlocking { app.planningRepository.addFixed(month, draft) }

        try {
            compose.onNodeWithTag("tab-transactions").performClick()
            compose.onNodeWithContentDescription("Opções do extrato").performClick()
            compose.onNodeWithText("Calendário").performClick()
            await("Calendário financeiro")
            compose.onNodeWithTag("calendar-day-2").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithText(title).performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Detalhes e pagamentos · $title").performScrollTo().performClick()
            compose.onNodeWithText("Registrar quitação").revealControl().performClick()

            compose.waitUntil(10_000) {
                runBlocking { app.planningRepository.commitments(month).first().any { it.id == id && it.settled } }
            }
            await("Calendário financeiro")
        } finally {
            runBlocking {
                val fixed = app.planningRepository.commitments(month).first().firstOrNull { it.id == id }
                fixed?.payments?.forEach { app.planningRepository.revertPayment(month, id, it.date) }
                app.planningRepository.cancelOccurrence(month, id)
            }
        }
    }

    @Test
    fun clearsTheSearchInTheLedger() {
        compose.onNodeWithTag("tab-transactions").performClick()
        await("Resultado das movimentações")
        compose.onNodeWithContentDescription("Buscar lançamentos").performClick()
        val search = compose.onNodeWithTag("ledger-search")
        search.performScrollTo().performTextInput("consulta teste")
        val clearSearch = compose.onNodeWithContentDescription("Limpar busca")
        clearSearch.performScrollTo().assertIsDisplayed().performClick()
        clearSearch.assertDoesNotExist()
        compose.onNodeWithText("consulta teste").assertDoesNotExist()
    }

    @Test
    fun payingAFixedExpenseMovesItToRealizedTransactionsInTheSameLedger() {
        val name = "Aluguel teste Android"
        val month = YearMonth.now()
        val application = compose.activity.application as ContasAlfaApplication
        val planning = application.planningRepository
        val finance = application.financeRepository
        val id = runBlocking {
            planning.addFixed(month, name, 30_000, false)
            planning.commitments(month).first().single { it.name == name }.id
        }
        try {
            compose.onNodeWithTag("tab-transactions").performClick()
            await("Resultado das movimentações")
            compose.onNodeWithText(name).assertDoesNotExist()
            compose.onNodeWithTag("tab-planning").performClick()
            await("Ajustar plano")
            compose.onNodeWithText("Ajustar plano").performScrollTo().performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("plan-open-records").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("plan-open-records").performScrollTo().assertIsDisplayed().performClick()
            await("Fixos e salário")
            val pay = "Marcar como pago: $name"
            compose.onNodeWithContentDescription(pay).performScrollTo().assertIsDisplayed().performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithContentDescription(pay).fetchSemanticsNodes().isEmpty()
            }
            // Records and the plan editor are nested destinations without the tab bar.
            compose.onNodeWithContentDescription("Voltar").revealControl().performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("plan-open-records").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithContentDescription("Voltar").revealControl().performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("tab-transactions").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("tab-transactions").performClick()
            await("Resultado das movimentações")
            val list = compose.onNodeWithTag("ledger-list")
            list.performScrollToNode(hasText(name))
            compose.onNodeWithText(name).assertIsDisplayed()
            compose.onNodeWithContentDescription(pay).assertDoesNotExist()
            val ledger = runBlocking { finance.observeLedger(month).first() }
            assertEquals(30_000L, ledger.transactions.single { it.description == name }.amountCents)
            assertEquals(0, ledger.pendingFixed.count { it.id == id })
        } finally {
            runBlocking {
                planning.setPaid(month, id, false)
                planning.endFixed(month, id)
            }
        }
    }

    @Test
    fun legacyShoppingAndWishAppearInOneList() {
        val application = compose.activity.application as ContasAlfaApplication
        val shopping = application.shoppingRepository
        runBlocking {
            shopping.save(ShoppingItem("Compra teste", ListKind.SHOPPING, null, "", ListPriority.HIGH, "", "", ""))
            shopping.save(ShoppingItem("Desejo teste", ListKind.WISH, null, "", ListPriority.LOW, "", "", ""))
        }
        try {
            compose.onNodeWithTag("tab-lists").performClick()
            val testItems = listOf("Compra teste", "Desejo teste")
            // Wait for the repository snapshot. Lazy rows below the summary are composed on scroll.
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("shopping-loaded").fetchSemanticsNodes().isNotEmpty()
            }
            val list = compose.onNodeWithTag("shopping-list")
            list.performScrollToNode(hasText("Compra teste"))
            compose.onNodeWithText("Compra teste").assertIsDisplayed()
            list.performScrollToNode(hasText("Desejo teste"))
            compose.onNodeWithText("Desejo teste").assertIsDisplayed()
        } finally {
            runBlocking {
                shopping.items.first().filter { it.name in listOf("Compra teste", "Desejo teste") }
                    .forEach { shopping.delete(it) }
            }
        }
    }

    private fun await(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
}
