package br.com.contasalfa.data

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.app.ContasAlfaApp
import br.com.contasalfa.finance.formatMoney
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class MovementJourneyTest {
    @get:Rule(order = 0) val clock = SceneClock()
    @get:Rule(order = 1) val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as ContasAlfaApplication
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val form = hasAnyAncestor(hasTestTag("registration-form"))

    private fun enter(route: String) {
        org.junit.Assume.assumeTrue(ui.activity.packageName == "br.com.contasalfa.cadastros.test" &&
            InstrumentationRegistry.getArguments().getString("structure") == "disposable")
        runBlocking { VisualScene.populate(app) }
        lateinit var nav: NavHostController
        ui.runOnUiThread {
            ui.activity.setContent {
                val controller = rememberNavController()
                SideEffect { nav = controller }
                StartupTheme { ContasAlfaApp(nav = controller) }
            }
        }
        ui.waitForIdle()
        ui.runOnIdle { nav.navigate(route) }
    }

    private fun find(match: SemanticsMatcher): SemanticsNodeInteraction {
        ui.waitUntil(12000) { ui.onAllNodes(match).fetchSemanticsNodes().size == 1 }
        return ui.onNode(match)
    }
    private fun tap(text: String) = find(hasText(text) and hasClickAction()).performScrollTo().assertIsDisplayed().performClick()
    private fun choose(key: String) = find(hasTestTag("registration-choice-$key")).performScrollTo().assertIsDisplayed().performClick()
    private fun action(text: String) = find(form and hasText(text) and hasClickAction()).assertIsDisplayed()
    private fun amount(raw: String) = find(form and hasSetTextAction()).performTextReplacement(raw)
    private fun capture(key: String) {
        ui.waitForIdle()
        Thread.sleep(350)
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        java.io.File(ui.activity.cacheDir, "movement-$key.jpg").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it))
        }
        bitmap.recycle()
    }

    @Test fun invoice() {
        enter("cards")
        fun invoice() = runBlocking {
            val snapshot = app.cardRepository.state.first()
            snapshot.invoice(snapshot.cards.first { it.id == "primary" }, VisualScene.december)
        }
        val before = invoice()
        tap("Gerenciar fatura")
        find(hasTestTag("card-invoice-management")).assertIsDisplayed()
        capture("manage")
        tap("Pagamentos e estornos")
        find(form and hasText("Qual fatura você vai pagar?")).assertIsDisplayed()
        find(hasTestTag("registration-choice-primary") and
            hasText("Em aberto · ${formatMoney(before.remainingCents)}")).assertIsDisplayed()
        capture("bills")
        choose("primary")
        find(form and hasText("Quanto vai pagar?")).assertIsDisplayed()
        find(hasTestTag("registration-choice-other") and
            hasText("Digitar e conferir o saldo restante")).assertIsDisplayed()
        capture("payment-kind")
        choose("other")
        amount("9999,00")
        action("Continuar").assertIsNotEnabled()
        find(form and hasText("O pagamento ultrapassa", substring = true)).performScrollTo().assertIsDisplayed()
        amount("25,90")
        find(form and hasText(formatMoney(before.remainingCents - 2590))).performScrollTo().assertIsDisplayed()
        capture("payment-value")
        action("Continuar").assertIsEnabled().performClick()
        find(form and hasText("Pagamento de hoje")).assertIsDisplayed()
        capture("payment-review")
        action("Registrar pagamento").performClick()
        find(form and hasText("Pagamento registrado")).assertIsDisplayed()
        find(form and hasText(formatMoney(2590))).assertIsDisplayed()
        capture("payment-receipt")
        check(invoice().remainingCents == before.remainingCents - 2590)
        action("Desfazer").performClick()
        action("Registrar pagamento")
        check(invoice().remainingCents == before.remainingCents)
    }

    @Test fun reserve() {
        enter("emergency-reserve")
        fun reserve() = runBlocking { app.reserveLedger.state.first().single { it.account.id == VisualScene.id } }
        val before = reserve()
        tap("Retirar")
        find(form and hasText("Guardado agora")).assertIsDisplayed()
        capture("reserve-action")
        choose("withdraw")
        amount("99999,00")
        action("Continuar").assertIsNotEnabled()
        find(form and hasText("Você pode retirar até", substring = true)).performScrollTo().assertIsDisplayed()
        amount("10,00")
        find(form and hasText(formatMoney(before.savedCents - 1000))).performScrollTo().assertIsDisplayed()
        capture("reserve-value")
        action("Continuar").performClick()
        find(form and hasText("Destino · saldo livre")).assertIsDisplayed()
        capture("reserve-source")
        choose("source")
        find(form and hasText("Guardado após a operação")).assertIsDisplayed()
        capture("reserve-review")
        action("Registrar movimento").performClick()
        find(form and hasText("Retirada registrada")).assertIsDisplayed()
        capture("reserve-receipt")
        check(reserve().savedCents == before.savedCents - 1000)
        action("Desfazer").performClick()
        action("Registrar movimento")
        check(reserve() == before)
    }

    @Test fun recurring() {
        enter("fixed-center")
        fun records() = runBlocking { app.database.planningDao().allFixed().toSet() }
        val before = records()
        tap("Internet Fibra 600Mb")
        tap("Gerenciar Internet Fibra 600Mb")
        fun back() = find(hasText("Voltar") and hasClickAction()).assertIsDisplayed().performClick()
        find(hasText("Previsto originalmente")).assertIsDisplayed()
        capture("recurring")
        tap("Editar valor deste mês")
        val field = hasText("Novo valor da obrigação") and hasSetTextAction()
        find(field).performScrollTo().performTextReplacement("132,00")
        find(hasText(formatMoney(13200))).assertIsDisplayed()
        capture("monthly")
        back()
        tap("Programar reajuste")
        find(field).assertTextContains("110,00")
        find(hasText("Reajuste programado")).assertIsDisplayed()
        capture("revision")
        back()
        tap("Remover deste mês")
        find(hasText("Remover desta competência")).assertIsDisplayed()
        capture("remove")
        back()
        tap("Observação e aparência")
        find(hasText("0 / 500")).assertIsDisplayed()
        capture("appearance")
        back()
        check(records() == before)
    }
}
