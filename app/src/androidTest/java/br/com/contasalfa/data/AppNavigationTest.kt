package br.com.contasalfa.data

import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import br.com.contasalfa.MainActivity
import org.junit.Rule
import org.junit.Test

class AppNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensReportsUnderExtractAndKeepsShoppingAndPlanningInTheBar() {
        compose.onNodeWithTag("tab-home").assertIsSelected()
        compose.onNodeWithTag("add-transaction").assertIsDisplayed()
        compose.onNodeWithTag("tab-transactions").performClick().assertIsSelected()

        compose.onNodeWithText("Análises do mês").assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Análises").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Ver extrato do mês").performClick()
        compose.onNodeWithTag("ledger-search").assertIsDisplayed()
        compose.waitForIdle()
        Log.i("ArcanumNavigationTest", "Extrato de detalhe pronto; voltando para Análises")
        val backDispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnIdle { backDispatcher.onBackPressed() }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Análises").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Análises").assertIsDisplayed()
        compose.waitForIdle()
        Log.i("ArcanumNavigationTest", "Volta para Análises concluída")
        compose.onNodeWithTag("tab-transactions").assertIsSelected().performClick()
        compose.onNodeWithText("Histórico e fatura").assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Histórico").fetchSemanticsNodes().isNotEmpty() }

        compose.waitForIdle()
        compose.onNodeWithTag("tab-lists").performClick().assertIsSelected()
        compose.onNodeWithText("+ Novo item").assertIsDisplayed()
        compose.onNodeWithText("Desejos").assertDoesNotExist()
        compose.onNodeWithTag("tab-planning").performClick().assertIsSelected()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Fixos e salário").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Fixos e salário").assertIsDisplayed()
        compose.waitForIdle()
        Log.i("ArcanumNavigationTest", "Planejamento pronto para encerrar a Activity")
    }

    @Test
    fun toolsOpenAboveTheCurrentTabAndReturnToIt() {
        compose.onNodeWithTag("tab-lists").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Abrir menu Ferramentas").assertIsDisplayed().performClick()
        compose.onNodeWithText("Vencimentos e lembretes").assertIsDisplayed().performClick()
        compose.onNodeWithText("Antecedência padrão · 3 dias").assertIsDisplayed()
        compose.onNodeWithTag("tab-lists").assertIsSelected()
        compose.onNodeWithContentDescription("Voltar").performClick()
        compose.onNodeWithText("+ Novo item").assertIsDisplayed()
    }
}
