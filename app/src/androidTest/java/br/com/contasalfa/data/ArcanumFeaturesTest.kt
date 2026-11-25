package br.com.contasalfa.data

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import br.com.contasalfa.MainActivity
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

    private fun await(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
}
