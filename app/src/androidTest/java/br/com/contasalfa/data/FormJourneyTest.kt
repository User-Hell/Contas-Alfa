package br.com.contasalfa.data

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

/** Full UI journeys, restricted to the disposable application and seeded clock. */
class FormJourneyTest {
    @get:Rule(order = 0) val clock = SceneClock()
    @get:Rule(order = 1) val ui = createAndroidComposeRule<MainActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun node(m: SemanticsMatcher): SemanticsNodeInteraction {
        ui.waitUntil(12000) { ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
        return ui.onAllNodes(m).onFirst()
    }
    private fun tap(label: String) = node(hasText(label)).assertIsDisplayed().performClick()
    private fun select(value: String) = node(hasTestTag("registration-choice-$value"))
        .performScrollTo().assertIsDisplayed().performClick()
    private fun input(value: String) {
        node(hasSetTextAction() and hasAnyAncestor(hasTestTag("registration-form"))).performTextReplacement(value)
        ui.waitForIdle()
    }
    private fun scene(key: String, title: String) {
        node(hasText(title)).assertIsDisplayed()
        ui.waitForIdle()
        Thread.sleep(250)
        val image = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        java.io.File(ui.activity.cacheDir, "form-$key.jpg").outputStream().use {
            check(image.compress(android.graphics.Bitmap.CompressFormat.JPEG, 94, it))
        }
        image.recycle()
        instrumentation.inspectScreen("form-$key")
    }

    // Only the system file chooser is stubbed. The app still opens, compresses and persists the file.
    private fun pick(button: String, uri: Uri) {
        Intents.init()
        try {
            val request = hasAction(Intent.ACTION_GET_CONTENT)
            Intents.intending(request).respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(uri)))
            node(hasText(button) and hasAnyAncestor(hasTestTag("registration-form")))
                .performScrollTo().assertIsDisplayed().performClick()
            ui.waitForIdle()
            Intents.intended(request)
        } finally {
            Intents.release()
        }
    }

    @Test fun itemAndEntry() {
        org.junit.Assume.assumeTrue(ui.activity.packageName == "br.com.contasalfa.cadastros.test" &&
            InstrumentationRegistry.getArguments().getString("structure") == "disposable")
        val app = ui.activity.application as ContasAlfaApplication
        runBlocking {
            app.preferencesRepository.setHomeLayout(HomeLayout.BENTO)
            VisualScene.populate(app)
        }
        node(hasText("Layout: Bento"))
        node(hasContentDescription("Gasto")).performScrollTo().performClick()
        scene("expense01", "O que você vai lançar?")
        tap("Continuar")
        scene("expense02", "Qual foi o valor?")
        node(hasText("Continuar")).assertIsNotEnabled()
        input("0")
        node(hasText("Informe um valor maior que zero.")).assertIsDisplayed()
        node(hasText("Continuar")).assertIsNotEnabled()
        input("52,90")
        tap("Continuar")
        scene("expense03", "Em qual categoria?")
        tap("Pular")
        scene("expense04", "Quando foi?")
        select("other")
        scene("expense05", "Qual foi a data?")
        input("31/02/2026")
        node(hasText("Continuar")).assertIsNotEnabled()
        node(hasText("Confira o dia, o mês e o ano.", substring = true)).performScrollTo().assertIsDisplayed()
        input("15/12/2026")
        ui.onNodeWithText("Confira o dia, o mês e o ano.", substring = true).assertDoesNotExist()
        tap("Continuar")
        scene("expense06", "Como você pagou?")
        select("credit")
        scene("expense07", "Em qual cartão?")
        select("primary")
        scene("expense08", "Em quantas parcelas?")
        select("other")
        scene("expense09", "Quantas parcelas?")
        node(hasContentDescription("Diminuir")).assertIsNotEnabled()
        node(hasContentDescription("Aumentar")).performClick()
        node(hasContentDescription("Diminuir")).assertIsNotEnabled()
        node(hasContentDescription("Aumentar")).performClick()
        node(hasContentDescription("Diminuir")).assertIsEnabled().performClick()
        tap("Continuar")
        scene("expense10", "Quer dar um nome?")
        node(hasText("Como identificar no extrato?") and hasAnyAncestor(hasTestTag("registration-form"))).assertIsDisplayed()
        input("Ensaio parcelado")
        tap("Continuar")
        scene("expense11", "Revisar antes de salvar")
        node(hasText("Pagamento")).performScrollTo().performClick()
        select("pix")
        node(hasText("Salvar")).assertIsDisplayed()
        ui.onNodeWithText("Parcelas").assertDoesNotExist()
        tap("Salvar")
        scene("expense12", "Salvo!")
        fun rows() = runBlocking {
            app.financeRepository.observeTransactions(VisualScene.december).first().filter { it.description == "Ensaio parcelado" }
        }
        check(rows().single().amountCents == 5290L)
        tap("Desfazer")
        node(hasText("Salvar"))
        check(rows().isEmpty())
        node(hasContentDescription("Voltar")).performClick()
        node(hasText("Quer dar um nome?"))
        repeat(6) {
            val back = ui.onAllNodes(hasContentDescription("Voltar"))
            if (back.fetchSemanticsNodes().isNotEmpty()) back.onFirst().performClick()
            ui.waitForIdle()
        }
        node(hasContentDescription("Fechar")).performClick()
        node(hasTestTag("tab-lists")).performClick()
        node(hasTestTag("shopping-loaded"))
        node(hasTestTag("shopping-list")).performScrollToNode(hasText("+ Novo"))
        tap("+ Novo")
        scene("item01", "O que você quer comprar?")
        node(hasText("Ex.: luminária de mesa") and hasAnyAncestor(hasTestTag("registration-form"))).assertIsDisplayed()
        node(hasText("Continuar")).assertIsNotEnabled()
        input("Luminária articulada")
        node(hasText("Continuar")).assertIsEnabled()
        tap("Continuar")
        scene("item02", "Quanto custa?")
        node(hasText("Ainda sem preço? Pule e informe o valor quando souber.") and hasAnyAncestor(hasTestTag("registration-form"))).assertIsDisplayed()
        input("125,90")
        tap("Continuar")
        scene("item03", "Em qual coleção fica?")
        node(hasText("Nova coleção")).performScrollTo().assertIsDisplayed().performClick()
        node(hasText("Criar e selecionar")).performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        ui.onNode(hasText("Pular") and hasAnyAncestor(hasTestTag("registration-form"))).assertDoesNotExist()
        input("Nome provisório")
        node(hasText("Criar e selecionar")).assertIsEnabled()
        node(hasText("Cancelar") and hasAnyAncestor(hasTestTag("registration-form")))
            .performScrollTo().assertIsDisplayed().performClick()
        node(hasText("Nova coleção") and hasClickAction()).performScrollTo().performClick()
        node(hasText("Criar e selecionar")).assertIsNotEnabled()
        node(hasContentDescription("Voltar") and hasAnyAncestor(hasTestTag("registration-form"))).performClick()
        node(hasText("Em qual coleção fica?")).assertIsDisplayed()
        tap("Pular")
        scene("item04", "Qual é a prioridade?")
        node(hasContentDescription("Voltar") and hasAnyAncestor(hasTestTag("registration-form")))
            .assertIsDisplayed().performClick()
        node(hasText("Em qual coleção fica?")).assertIsDisplayed()
        val group = VisualScene.keys[2]
        select(group)
        node(hasTestTag("registration-choice-$group")).assertIsSelected().assert(hasText("Casa"))
        tap("Continuar")
        node(hasText("Qual é a prioridade?")).assertIsDisplayed()
        node(hasTestTag("registration-choice-LOW")).assert(hasText("Baixa"))
        node(hasTestTag("registration-choice-MEDIUM")).assert(hasText("Média"))
        node(hasTestTag("registration-choice-HIGH")).assert(hasText("Alta"))
        select("HIGH")
        scene("item05", "Em qual lista fica?")
        node(hasTestTag("registration-choice-WISH")).assertIsDisplayed().assert(hasText("Desejos"))
        node(hasTestTag("registration-choice-SHOPPING")).assertIsDisplayed().assert(hasText("Compras"))
        select("SHOPPING")
        scene("item06", "Em que etapa está?")
        node(hasTestTag("registration-choice-BOUGHT")).performScrollTo().assertIsDisplayed()
            .assert(hasText("Com preço, abre a revisão da compra"))
        node(hasTestTag("registration-choice-CART")).assert(hasText("Incluir no carrinho"))
        select("OPEN")
        scene("item07", "Qual é a categoria?")
        node(hasText("Ex.: iluminação") and hasAnyAncestor(hasTestTag("registration-form"))).assertIsDisplayed()
        input("Estúdio")
        tap("Continuar")
        scene("item08", "Em qual loja ou plataforma?")
        node(hasText("Nome da loja ou do site") and hasAnyAncestor(hasTestTag("registration-form"))).assertIsDisplayed()
        input("Loja de teste")
        tap("Continuar")
        scene("item09", "Qual é o link do produto?")
        node(hasText("https://") and hasAnyAncestor(hasTestTag("registration-form"))).assertIsDisplayed()
        tap("Pular")
        scene("item10", "Quer acrescentar alguma nota?")
        node(hasText("0 / 500") and hasAnyAncestor(hasTestTag("registration-form"))).assertIsDisplayed()
        input("Medir a distância\naté a tomada")
        tap("Continuar")
        scene("item11", "Quer adicionar uma foto?")
        node(hasText("Escolher foto")).assertIsDisplayed()
        val image = java.io.File(ui.activity.cacheDir, "fixture-product.png")
        val invalid = java.io.File(ui.activity.cacheDir, "fixture-invalid.png").apply { writeText("invalid") }
        val pixel = Bitmap.createBitmap(96, 64, Bitmap.Config.ARGB_8888)
        pixel.eraseColor(android.graphics.Color.rgb(65, 145, 134))
        image.outputStream().use { check(pixel.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        pixel.recycle()
        pick("Escolher foto", Uri.fromFile(invalid))
        node(hasText("Imagem inválida. Escolha outra ou pule esta etapa.")).performScrollTo().assertIsDisplayed()
        node(hasText("Pular")).assertIsEnabled()
        pick("Escolher foto", Uri.fromFile(image))
        node(hasContentDescription("Prévia da foto")).performScrollTo().assertIsDisplayed()
        node(hasText("Remover foto")).performScrollTo().performClick()
        node(hasText("Pular")).assertIsEnabled()
        pick("Escolher foto", Uri.fromFile(image))
        node(hasContentDescription("Prévia da foto")).performScrollTo().assertIsDisplayed()
        pick("Trocar foto", Uri.fromFile(invalid))
        node(hasText("Imagem inválida. A foto anterior foi mantida.")).performScrollTo().assertIsDisplayed()
        node(hasContentDescription("Prévia da foto")).performScrollTo().assertIsDisplayed()
        check(image.delete())
        check(invalid.delete())
        tap("Continuar")
        scene("item12", "Revisar antes de salvar")
        val editPrice = hasContentDescription("Editar Valor") and hasAnyAncestor(hasTestTag("registration-form"))
        node(editPrice).performScrollTo().assertIsDisplayed().performClick()
        node(hasText("Quanto custa?"))
        input("")
        tap("Pular")
        node(hasText("Sem preço") and hasAnyAncestor(hasTestTag("registration-form"))).performScrollTo().assertIsDisplayed()
        scene("unpriced", "Revisar antes de salvar")
        node(editPrice).performScrollTo().assertIsDisplayed().performClick()
        node(hasText("Quanto custa?"))
        input("125,90")
        tap("Continuar")
        node(hasText("Nome")).performScrollTo().performClick()
        node(hasText("O que você quer comprar?"))
        input("Luminária de mesa")
        tap("Continuar")
        tap("Salvar")
        scene("item13", "Salvo!")
        fun products() = runBlocking { app.shoppingRepository.items.first().filter { it.name == "Luminária de mesa" } }
        val item = products().single()
        check(item.price == 12590L && item.category == "Estúdio" && item.priority == ListPriority.HIGH)
        check(item.platform == "Loja de teste" && item.notes == "Medir a distância\naté a tomada")
        check(item.status == ListStatus.OPEN && item.kind == ListKind.SHOPPING && item.link.isEmpty())
        runBlocking {
            val repository = app.shoppingRepository
            validateProductPhoto(checkNotNull(repository.observeProductPhoto(item.id).first()).jpeg)
            check(repository.collectionProducts.first().any { it.productId == item.id && it.collectionId == group })
        }
        tap("Desfazer")
        node(hasText("Salvar"))
        check(products().isEmpty())
        runBlocking {
            check(app.shoppingRepository.observeProductPhoto(item.id).first() == null)
            check(app.shoppingRepository.collectionProducts.first().none { it.productId == item.id })
        }
    }
}
