package br.com.contasalfa.data

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.app.*
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class StructureTest {
    @get:Rule(order=0) val clock=SceneClock()
    @get:Rule(order=1) val ui=createAndroidComposeRule<MainActivity>()
    private fun snap(name:String){
        ui.waitForIdle()
        Thread.sleep(850)
        val bitmap=checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        java.io.File(ui.activity.cacheDir,"estrutura-$name.png").outputStream().use {
            check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))
        }
        bitmap.recycle()
    }
    private fun find(m:SemanticsMatcher):SemanticsNodeInteraction {
        ui.waitUntil(15000){ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()}
        return ui.onAllNodes(m).onFirst()
    }
    @Test fun realNavigation(){
        val activity=ui.activity
        org.junit.Assume.assumeTrue(activity.packageName=="br.com.contasalfa.cadastros.test" &&
            InstrumentationRegistry.getArguments().getString("structure")=="disposable")
        val app=activity.application as ContasAlfaApplication
        runBlocking {
            app.preferencesRepository.applyAppearance(false,false,DefaultAccent,CarbonAccent)
            app.preferencesRepository.setHomeLayout(HomeLayout.BENTO)
            VisualScene.populate(app)
        }
        find(hasText("Layout: Bento"))
        snap("inicio")
        find(hasText("Organizar esta tela") or hasContentDescription("Organizar esta tela")).performScrollTo().assertIsDisplayed().performClick()
        find(hasText("Aplicar")).assertIsDisplayed()
        snap("editor")
        find(hasText("Restaurar esta tela")).performScrollTo().assertIsDisplayed()
        snap("previa")
        find(hasText("Cancelar")).performClick()
        find(hasContentDescription("Gasto")).performScrollTo().performClick()
        find(hasText("Continuar")).assertIsDisplayed()
        snap("gasto")
        find(hasText("Continuar")).performClick()
        find(hasText("Qual foi o valor?"))
        snap("valor")
        find(hasContentDescription("Voltar")).performClick()
        find(hasText("O que você vai lançar?"))
        find(hasContentDescription("Fechar")).performClick()
        find(hasTestTag("tab-lists")).performClick()
        find(hasTestTag("shopping-loaded"))
        snap("compras")
        find(hasTestTag("shopping-list")).performScrollToNode(hasContentDescription("Ordenar lista"))
        snap("produtos")
        find(hasContentDescription("Ordenar lista")).assertIsDisplayed().performClick()
        snap("ordem")
        androidx.test.espresso.Espresso.pressBack()
        lateinit var nav:androidx.navigation.NavHostController
        ui.runOnIdle {
            activity.setContent {
                val controller=androidx.navigation.compose.rememberNavController()
                androidx.compose.runtime.SideEffect {nav=controller}
                ContasAlfaTheme(dark=true,seed=CarbonAccent){ContasAlfaApp(nav=controller)}
            }
        }
        ui.waitForIdle()
        ui.runOnIdle {nav.navigate("monthly-diagnostics")}
        find(hasText("Diagnóstico financeiro"))
        snap("diagnostico")
        find(hasText("Marcar como revisado")).performScrollTo().assertIsDisplayed()
        snap("revisao")
    }
}
