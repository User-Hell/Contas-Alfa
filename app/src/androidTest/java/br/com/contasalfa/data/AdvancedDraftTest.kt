package br.com.contasalfa.data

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class AdvancedDraftTest {
    @get:Rule(order = 0) val clock = SceneClock()
    @get:Rule(order = 1) val ui = createAndroidComposeRule<MainActivity>()

    private fun find(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        ui.waitUntil(15000) { ui.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return ui.onNode(matcher)
    }

    @Test fun transferWithoutSaving() {
        org.junit.Assume.assumeTrue(ui.activity.packageName == "br.com.contasalfa.cadastros.test" &&
            InstrumentationRegistry.getArguments().getString("structure") == "disposable")
        val app = ui.activity.application as ContasAlfaApplication
        runBlocking { VisualScene.populate(app) }
        fun inventory() = runBlocking {
            Triple(app.cardRepository.state.first().cards.toSet(),
                app.database.planningDao().allFixed().toSet(), app.reserveLedger.state.first().toSet())
        }
        val before = inventory()
        lateinit var nav: NavHostController
        ui.runOnUiThread {
            ui.activity.setContent {
                val controller = rememberNavController()
                SideEffect { nav = controller }
                StartupTheme { ContasAlfaApp(nav = controller) }
            }
        }
        ui.waitForIdle()
        fun tryDraft(route: String, trigger: SemanticsMatcher, name: String) {
            ui.runOnIdle { nav.navigate(route) }
            find(trigger).performScrollTo().assertIsDisplayed().performClick()
            val form = hasAnyAncestor(hasTestTag("registration-form"))
            find(form and hasSetTextAction()).performTextReplacement(name)
            find(form and hasText("Opções avançadas")).performScrollTo().assertIsDisplayed().performClick()
            find(hasText(name) and hasSetTextAction()).performScrollTo().assertIsDisplayed()
            if (route == "cards") {
                find(hasTestTag("card-closing-day") and hasSetTextAction()).performScrollTo().performTextReplacement("32")
                find(hasText("O fechamento deve ficar entre os dias 1 e 31.")).performScrollTo().assertIsDisplayed()
                find(hasText("Salvar cartão")).assertIsNotEnabled()
                find(hasTestTag("card-closing-day") and hasSetTextAction()).performScrollTo().performTextReplacement("15")
                ui.onNodeWithText("O fechamento deve ficar entre os dias 1 e 31.").assertDoesNotExist()
                find(hasContentDescription("Amarelo")).performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
            }
            find(hasContentDescription("Fechar painel")).assertIsDisplayed().performClick()
            ui.waitUntil(10000) { ui.onAllNodes(hasContentDescription("Fechar painel")).fetchSemanticsNodes().isEmpty() }
            check(before == inventory()) { "Rascunho alterou dados em $route" }
        }
        tryDraft("cards", hasText("+ Novo cartão"), "Cartão de viagem")
        tryDraft("fixed-center", hasText("Nova recorrência"), "Clube de leitura")
        tryDraft("financial-goals", hasContentDescription("Nova meta"), "Oficina de cerâmica")
    }
}
