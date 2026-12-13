package br.com.contasalfa.feature

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.finance.financialCompetence
import br.com.contasalfa.finance.formatMoney
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RegistrationNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun newPixExpenseCanEditItsSummaryAndUndoThePersistedEntry() {
        val app = compose.activity.application as ContasAlfaApplication
        val today = LocalDate.now()
        val label = "Cadastro v3 · ${System.nanoTime()}"
        val month = financialCompetence(today, runBlocking { app.preferencesRepository.financialMonthStart.first() })
        fun rows() = runBlocking { app.financeRepository.observeTransactions(month).first().filter { it.description == label } }
        fun tap(text: String) = compose.onNodeWithText(text).performClick()
        fun visible(text: String) = compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        fun capture(name: String) {
            compose.waitForIdle()
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.waitForIdle(350, 5_000)
            val bitmap = checkNotNull(automation.takeScreenshot())
            File(compose.activity.cacheDir, "rev2-v3-$name.png").outputStream().use {
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
        }

        try {
            visible("Gasto")
            compose.onNodeWithText("Gasto").performScrollTo().performClick()
            capture("tipo")
            compose.onNodeWithTag("registration-choice-EXPENSE").performClick()
            visible("Qual foi o valor?")
            tap("5")
            tap("0")
            tap("00")
            compose.onNodeWithContentDescription(formatMoney(5_000L)).assertIsDisplayed()
            capture("valor")
            tap("Continuar")
            tap("Pular")
            compose.onNodeWithTag("registration-choice-today").performClick()
            visible("Como você pagou?")
            capture("pagamento")
            compose.onNodeWithTag("registration-choice-pix").performClick()
            visible("Quer dar um nome?")
            compose.onNode(hasSetTextAction()).performTextReplacement(label)
            tap("Continuar")
            visible("Novo lançamento")
            compose.onNodeWithText("Nome").performScrollTo().performClick()
            visible("Quer dar um nome?")
            tap("Continuar")
            capture("resumo")
            tap("Salvar")
            visible("Salvo!")
            val saved = rows().single()
            assertEquals(5_000L, saved.amountCents)
            assertEquals("Sem categoria", saved.category)
            capture("salvo")
            tap("Desfazer")
            visible("Salvar")
            assertEquals(emptyList<Any>(), rows())
        } finally {
            runBlocking { rows().forEach { app.financeRepository.deleteTransaction(it.id) } }
        }
    }
}
