package br.com.contasalfa.feature

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.asAndroidBitmap
import br.com.contasalfa.app.ContasAlfaTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.MainActivity
import br.com.contasalfa.data.BankCard
import br.com.contasalfa.data.CheckoutConfirmation
import br.com.contasalfa.data.ContasAlfaDatabase
import br.com.contasalfa.data.ListKind
import br.com.contasalfa.data.ListPriority
import br.com.contasalfa.data.ShoppingItem
import br.com.contasalfa.data.ShoppingRepository
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CheckoutPaymentScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun changingCardsAndRemovingComponentsRequotesBeforeConfirmingCashOnly() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        val repository = ShoppingRepository(db)
        val command = AtomicReference<CheckoutConfirmation>()
        val product = ShoppingItem("Produto de checkout", ListKind.SHOPPING, 2_000, "Compras",
            ListPriority.MEDIUM, "", "", "", id = 1)
        fun await(label: String) = compose.waitUntil(10_000) {
            compose.onAllNodesWithText(label, substring = false).fetchSemanticsNodes().isNotEmpty()
        }
        fun click(label: String) = compose.onNodeWithText(label).performScrollTo().performClick()
        try {
            runBlocking {
                db.shoppingDao().insert(product)
                db.cardsDao().save(BankCard("a", "Cartão A", 0, 31, 15, null))
                db.cardsDao().save(BankCard("b", "Cartão B", 0, 1, 5, null))
            }
            compose.runOnUiThread {
                compose.activity.setContent {
                    ContasAlfaTheme {
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                            CheckoutReview(repository, "payment-test", listOf(product), false, null, {}) { command.set(it) }
                        }
                    }
                }
            }
            fun capture(name: String) {
                val rendered = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(compose.activity.cacheDir, "rev2-$name.png").outputStream().use {
                    check(rendered.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
            }
            await("Revisar e confirmar compra")
            compose.onNodeWithText("Subtotal").assertIsDisplayed()
            capture("compras-revisao")
            compose.onNodeWithText("Revisar e confirmar compra").performClick()
            compose.onNodeWithTag("purchase-only").assertIsSelected()
            compose.onNodeWithText("Confirmar comprado").assertIsDisplayed()
            compose.onNodeWithTag("purchase-record").performScrollTo().performClick().assertIsSelected()
            compose.onNodeWithTag("purchase-only").performClick().assertIsSelected()
            compose.onNodeWithTag("purchase-record").performClick().assertIsSelected()
            click("Pix")
            compose.onNodeWithText("Débito").performClick()
            compose.onNodeWithText("Débito").performScrollTo().assertIsDisplayed()
            await("Total efetivo")
            compose.onNodeWithText("Total efetivo").performScrollTo().assertIsDisplayed()
            capture("compras-confirmacao")
            click("Opções avançadas")
            await("Adicionar cartão")
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Adicionar cartão").fetchSemanticsNodes().any { node ->
                    androidx.compose.ui.semantics.SemanticsProperties.Disabled !in node.config
                }
            }
            click("Adicionar cartão")
            compose.onNodeWithTag("checkout-card-0-b").performScrollTo().performClick().assertIsSelected()
            compose.onNodeWithText("À vista (opcional)").performScrollTo().performTextReplacement("5,00")
            click("Adicionar cartão")
            compose.onNodeWithText("Principal").performScrollTo().performTextReplacement("3,00")
            compose.onNodeWithText("Cartão B · 1 parcelas · ${formatMoney(300)}").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Cartão A · 1 parcelas · ${formatMoney(1200)}").performScrollTo().assertIsDisplayed()

            compose.onNodeWithTag("checkout-remove-card-1").performScrollTo().performClick()
            compose.onNodeWithText("Cartão B · 1 parcelas · ${formatMoney(1500)}").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("checkout-remove-card-0").performScrollTo().performClick()
            compose.onNodeWithText("À vista: ${formatMoney(2000)} · Juros: ${formatMoney(0)}").performScrollTo().assertIsDisplayed()
            runBlocking {
                val today = LocalDate.now().toEpochDay()
                assertTrue(db.financeDao().cashTransactions(today, today + 1).isEmpty())
                assertTrue(db.cardsDao().purchases().isEmpty())
            }
            val confirm = compose.onNodeWithText("Confirmar e lançar").assertIsDisplayed()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Confirmar e lançar").fetchSemanticsNodes().any { node ->
                    androidx.compose.ui.semantics.SemanticsProperties.Disabled !in node.config
                }
            }
            confirm.performClick()
            val finalCommand = checkNotNull(command.get())
            assertEquals(br.com.contasalfa.data.CashMethod.DEBIT, finalCommand.cashMethod)
            assertEquals(emptyList<br.com.contasalfa.finance.CheckoutCardComponent>(), finalCommand.cards)
            assertEquals(2_000L, finalCommand.cashCents)
            runBlocking {
                val result = repository.confirmCheckout(finalCommand)
                assertEquals(2_000L, db.financeDao().findTransaction(checkNotNull(result.cashExpenseId))?.amountCents)
                assertTrue(db.cardsDao().purchases().isEmpty())
            }
        } finally {
            db.close()
        }
    }
}
