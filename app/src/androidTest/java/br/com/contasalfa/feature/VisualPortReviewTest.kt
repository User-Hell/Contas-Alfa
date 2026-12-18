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
import kotlinx.coroutines.flow.first
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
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
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

class VisualPortReviewTest {
    @get:Rule val compose = createComposeRule()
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
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "$name.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun graphFamilies() {
        compose.setContent {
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
        compose.setContent {
            ContasAlfaTheme { InsightsScreen(summary, tx, null, {}, month, {}, {}) }
        }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Participação acumulada").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Participação acumulada").performScrollTo().performClick()
        compose.onNodeWithText("3. Lazer").performScrollTo()
        compose.onNodeWithText("3. Lazer").performClick()
        compose.onNodeWithText("13% do total").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Participação acumulada").performScrollTo()
        capture("07-composicao")
    }

    @Test fun kyu() {
        val expression = MascotExpression.CONFIDENT
        compose.setContent {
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
        compose.setContent {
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
        compose.setContent { ContasAlfaTheme {
            FixedCenter(month, entries, {}, {}, {}, onManage = {}, onPaid = { _, _ -> }, onLimits = {},
                onHistory = {}, busy = false, error = null)
        } }
        compose.onNodeWithText("Total comprometido em despesas").assertIsDisplayed()
        capture("10-fixos")
    }

    @Test fun shoppingList() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ContasAlfaApplication
        val repository = app.shoppingRepository
        val name = "Fone de ouvido"
        val item = runBlocking {
            repository.save(ShoppingItem(name, ListKind.WISH, 42000, "Casa", ListPriority.HIGH, "", "", "", status = br.com.contasalfa.data.ListStatus.CART), updateStatus = true)
            repository.items.first().first { it.name == name }
        }
        try {
            compose.setContent { ContasAlfaTheme {
                ShoppingScreen(repository, 300000, detailId = null, onProductDetailChanged = {}, onTools = {})
            } }
            compose.waitUntil(10000) { compose.onAllNodesWithText("Revisar carrinho").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText(name))
            compose.onNodeWithText(name).assertIsDisplayed()
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText("Compras"))
            capture("11-listas")
        } finally {
            runBlocking { repository.delete(item) }
        }
    }
}
