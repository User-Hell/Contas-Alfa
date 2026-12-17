package br.com.contasalfa.feature

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.MainActivity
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
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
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
        val image = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        File(compose.activity.cacheDir, "$name.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun graphFamilies() {
        compose.runOnUiThread { compose.activity.setContent {
            ContasAlfaTheme { ChartPreviewScreen(MonthlyLedger(tx, emptyList(), summary)) {} }
        } }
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
        compose.runOnUiThread { compose.activity.setContent {
            ContasAlfaTheme { InsightsScreen(summary, tx, null, {}, month, {}, {}) }
        } }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Participação acumulada").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("3. Lazer").performScrollTo()
        compose.onNodeWithText("3. Lazer").performClick()
        compose.onNodeWithText("13% do total").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Participação acumulada").performScrollTo()
        capture("07-composicao")
    }

    @Test fun kyu() {
        compose.waitUntil(15000) { compose.onAllNodesWithText("Início").fetchSemanticsNodes().isNotEmpty() }
        val expression = MascotExpression.CONFIDENT
        compose.runOnUiThread { compose.activity.setContent {
            ContasAlfaTheme(dark = false) {
                KyuExpressionEditor(expression, expression.defaultPhrases(), KyuMediaOptions(), false,
                    {}, { null }, { _, _, _ -> }, switchExpression = {})
            }
        } }
        compose.onNodeWithText("Testar outra fala").performScrollTo()
        compose.onNodeWithText("Falas do Kyu").assertIsDisplayed()
        compose.onNodeWithText("Adicionar do catálogo").assertIsDisplayed()
        capture("08-kyu")
        compose.onNodeWithText("Falas do Kyu").assertIsDisplayed()
    }
}
