package br.com.contasalfa.feature

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.data.ListKind
import br.com.contasalfa.data.ListPriority
import br.com.contasalfa.data.ShoppingItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PurchaseSimulatorScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun savedQuoteCanBeComparedWithoutChangingTheLedger() {
        val app = compose.activity.application as ContasAlfaApplication
        val shopping = app.shoppingRepository
        val month = YearMonth.now()
        val item = runBlocking {
            shopping.save(ShoppingItem("Compra para simular", ListKind.WISH, 15_000, "Compras",
                ListPriority.MEDIUM, "", "", ""))
            shopping.items.first().single { it.name == "Compra para simular" }
        }
        val before = runBlocking { app.financeRepository.observeTransactions(month).first() }
        try {
            compose.onNodeWithTag("tab-lists").performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Listas").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText("Simular compra"))
            compose.onNodeWithText("Simular compra").performClick()
            compose.onNodeWithText("Nova condição").performScrollTo().performClick()
            compose.onNodeWithText("Salvar condição").performScrollTo().performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Comparar").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Comparar").performScrollTo().performClick()
            compose.onNodeWithText("Valor financiado").performScrollTo().assertIsDisplayed()
            assertEquals(before, runBlocking { app.financeRepository.observeTransactions(month).first() })
        } finally {
            runBlocking { shopping.delete(item) }
        }
    }
}
