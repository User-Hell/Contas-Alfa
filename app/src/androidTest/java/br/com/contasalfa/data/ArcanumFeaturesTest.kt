package br.com.contasalfa.data

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
        await("Arcanum")
        compose.onNodeWithText("Ocultar valores").performClick()
        await("Valores ocultos")
        compose.onNodeWithText("Pode gastar").assertDoesNotExist()

        compose.activityRule.scenario.recreate()
        await("Valores ocultos")
        compose.onNodeWithText("Mostrar valores").performClick()
        await("Ocultar valores")
    }

    @Test
    fun calendarOpensADayFilterInTheLedgerAndCanGoBack() {
        compose.onNodeWithTag("tab-transactions").performClick()
        compose.onNodeWithText("Calendário").performClick()
        await("Calendário financeiro")
        compose.onNodeWithTag("calendar-day-2").performClick()
        val day = YearMonth.now().atDay(2).format(transactionDateFormat)
        compose.onNodeWithText("Dia $day").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ver extrato do dia").performScrollTo().performClick()
        await("Dia $day ×")
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("Calendário financeiro")
    }

    @Test
    fun clearsTheSearchInTheLedger() {
        compose.onNodeWithTag("tab-transactions").performClick()
        await("Saldo do mês")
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
            await("Saldo do mês")
            compose.onNodeWithText(name).assertDoesNotExist()
            compose.onNodeWithTag("tab-planning").performClick()
            await("Fixos e salário")
            val pay = "Marcar como pago: $name"
            compose.onNodeWithContentDescription(pay).performScrollTo().assertIsDisplayed().performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithContentDescription(pay).fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("tab-transactions").performClick()
            await("Saldo do mês")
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
            // The header can render before Room loads the first page of the list.
            compose.waitUntil(10_000) {
                testItems.any { compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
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
