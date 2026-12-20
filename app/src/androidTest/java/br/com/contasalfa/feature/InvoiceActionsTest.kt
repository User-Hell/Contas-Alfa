package br.com.contasalfa.feature

import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import br.com.contasalfa.MainActivity
import br.com.contasalfa.app.ContasAlfaTheme
import br.com.contasalfa.data.*
import br.com.contasalfa.finance.MonthlySummary
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class InvoiceActionsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun confirmLockAndReopenWithoutPaying() {
        val activity = compose.activity
        val db = Room.inMemoryDatabaseBuilder(activity, ContasAlfaDatabase::class.java).build()
        try {
            val repo = CardRepository(db)
            val date = br.com.contasalfa.DemoEnvironment.today()
            val month = YearMonth.from(date)
            val card = runBlocking {
                repo.saveCard("Teste", 0xff2b3350L, 31, 5, 250000L)
                repo.state.first().cards.single().also {
                    repo.purchase(it.id, 50000L, 1, date, "Compra de teste", "")
                }
            }
            val initial = runBlocking { repo.state.first() }
            compose.runOnIdle {
                activity.setContent {
                    ContasAlfaTheme(dark = false) {
                        CardsScreen(repo, repo.state.collectAsState(initial).value, month, {}, { flowOf(emptyList()) },
                            { flowOf(MonthlySummary(it, 0L, 0L, null)) }, back = {})
                    }
                }
            }
            fun click(label: String) {
                val action = hasText(label) and hasClickAction()
                compose.waitUntil(10_000) { compose.onAllNodes(action).fetchSemanticsNodes().size == 1 }
                compose.onNode(action).performScrollTo().performClick()
                compose.waitForIdle()
            }
            fun awaitBill(predicate: (CardInvoice) -> Boolean) {
                compose.waitUntil(10_000) {
                    predicate(runBlocking { repo.state.first().invoice(card, month) })
                }
            }
            click("Gerenciar fatura")
            click("Confirmar valor")
            click("Confirmar valor")
            awaitBill { it.saved?.actualCents == 50000L && !it.locked }
            click("Fechar e travar")
            click("Fechar e travar")
            awaitBill { it.locked && !it.paid }
            click("Gerenciar fatura")
            click("Reabrir fatura")
            click("Reabrir fatura")
            awaitBill { !it.locked }
            val bill = runBlocking { repo.state.first().invoice(card, month) }
            assertEquals(50000L, bill.remainingCents)
            assertTrue(bill.payments.isEmpty())
            click("Gerenciar fatura")
            click("Registrar pagamento antecipado")
            click("Registrar pagamento")
            awaitBill { !it.locked && it.paidCents == 50000L }
            runBlocking { repo.purchase(card.id, 8000L, 1, date, "Posterior", "") }
            awaitBill { it.remainingCents == 8000L && !it.locked }
        } finally {
            compose.runOnIdle { activity.setContent {} }
            compose.waitForIdle()
            db.close()
        }
    }
}
