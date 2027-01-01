package br.com.contasalfa.feature

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.data.ListStatus
import br.com.contasalfa.data.ListKind
import br.com.contasalfa.data.ListPriority
import br.com.contasalfa.data.ShoppingItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PurchaseSimulatorScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun galleryShowsStoredPhotoAndRemovingItInDetailsClearsTheThumbnail() {
        val app = compose.activity.application as ContasAlfaApplication
        val shopping = app.shoppingRepository
        val name = "Produto com miniatura"
        val item = runBlocking {
            shopping.save(ShoppingItem(name, ListKind.WISH, 2400L, "", ListPriority.HIGH, "", "", ""))
            shopping.items.first().single { it.name == name }
        }
        try {
            val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
            val bytes = java.io.ByteArrayOutputStream()
            try { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, bytes) } finally { bitmap.recycle() }
            runBlocking { shopping.setProductPhoto(item.id, android.util.Base64.encodeToString(bytes.toByteArray(),
                android.util.Base64.NO_WRAP)) }
            compose.onNodeWithTag("tab-lists").performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("shopping-loaded").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText(name))
            compose.waitUntil(10_000) {
                compose.onAllNodesWithContentDescription("Foto de $name").fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithText(name).performClick()
            compose.onNodeWithContentDescription("Remover foto").performScrollTo().performClick()
            compose.onNodeWithText("Remover foto do produto?").assertIsDisplayed()
            compose.onNodeWithText("Confirmar remoção").performClick()
            compose.waitUntil(10_000) { runBlocking { shopping.observeProductPhoto(item.id).first() == null } }
            compose.onNodeWithContentDescription("Voltar").revealControl().performClick()
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText(name))
            compose.onAllNodesWithContentDescription("Foto de $name").assertCountEquals(0)
        } finally {
            runBlocking { shopping.delete(item) }
        }
    }

    @Test fun reviewingPaymentAndReturningLeavesTheCartAndLedgerIntact() {
        val app = compose.activity.application as ContasAlfaApplication
        val shopping = app.shoppingRepository
        val month = YearMonth.now()
        val item = runBlocking {
            shopping.save(ShoppingItem("Produto para revisão", ListKind.WISH, 2400L, "", ListPriority.HIGH,
                "", "", "", status = ListStatus.CART), updateStatus = true)
            shopping.items.first().single { it.name == "Produto para revisão" }
        }
        val before = runBlocking { app.financeRepository.observeTransactions(month).first() }
        fun await(label: String) = compose.waitUntil(10_000) {
            compose.onAllNodesWithText(label, substring = false).fetchSemanticsNodes().size == 1
        }
        try {
            compose.onNodeWithTag("tab-lists").performClick()
            compose.waitUntil(15_000) { compose.onAllNodesWithTag("shopping-loaded").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText("Revisar"))
            compose.onNodeWithText("Revisar").performClick()
            await("Revisão do Carrinho")
            compose.waitForIdle()
            br.com.contasalfa.data.captureArcanumRoute(102, "checkout")
            compose.onNodeWithText("Revisar e confirmar compra").performClick()
            await("Confirmação Combinada")
            compose.waitForIdle()
            br.com.contasalfa.data.captureArcanumRoute(103, "checkout-confirm")
            compose.onNodeWithContentDescription("Voltar").performClick()
            await("Revisão do Carrinho")
            compose.onNodeWithContentDescription("Voltar").performClick()
            await("Revisar")
            assertEquals(ListStatus.CART, runBlocking { shopping.items.first().single { it.id == item.id }.status })
            assertEquals(before, runBlocking { app.financeRepository.observeTransactions(month).first() })
        } finally {
            runBlocking { shopping.delete(item) }
        }
    }

    @Test fun productDetailTogglesCartAndSurvivesRecreationWithoutPostingExpense() {
        val app = compose.activity.application as ContasAlfaApplication
        val shopping = app.shoppingRepository
        val name = "Produto de teste da ficha"
        val month = YearMonth.now()
        val item = runBlocking {
            shopping.save(ShoppingItem(name, ListKind.WISH, null, "", ListPriority.HIGH, "", "", ""))
            shopping.items.first().single { it.name == name }
        }
        val before = runBlocking { app.financeRepository.observeTransactions(month).first() }
        try {
            compose.onNodeWithTag("tab-lists").performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("shopping-loaded").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Compras").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText(name))
            compose.onNodeWithText(name).performClick()
            compose.waitForIdle()
            br.com.contasalfa.data.captureArcanumRoute(104, "product-detail")
            compose.onNodeWithText("No carrinho").performScrollTo().performClick()
            compose.waitUntil(10_000) { runBlocking { shopping.items.first().any { it.id == item.id && it.status == ListStatus.CART } } }
            assertEquals(ListStatus.CART, runBlocking { shopping.items.first().single { it.id == item.id }.status })
            compose.activityRule.scenario.recreate()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Detalhes do Produto").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("tab-lists").assertDoesNotExist()
            compose.waitUntil(10_000) { runBlocking { shopping.items.first().any { it.id == item.id && it.status == ListStatus.CART } } }
            compose.onNodeWithText("A comprar").performScrollTo().performClick()
            compose.waitUntil(10_000) { runBlocking { shopping.items.first().any { it.id == item.id && it.status == ListStatus.OPEN } } }
            assertEquals(ListStatus.OPEN, runBlocking { shopping.items.first().single { it.id == item.id }.status })
            compose.onNodeWithContentDescription("Voltar").revealControl().performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("tab-lists").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("tab-lists").assertIsSelected()
            assertEquals(before, runBlocking { app.financeRepository.observeTransactions(month).first() })
        } finally {
            runBlocking { shopping.delete(item) }
        }
    }

    @Test fun reviewingFilteredCartKeepsProductsOutsideTheScopeInTheCart() {
        val app = compose.activity.application as ContasAlfaApplication
        val shopping = app.shoppingRepository
        val month = YearMonth.now()
        val names = listOf("Produto no recorte D07", "Produto fora do recorte D07")
        val items = runBlocking {
            names.forEachIndexed { index, name ->
                shopping.save(ShoppingItem(name, ListKind.WISH, 2400L, "", ListPriority.HIGH,
                    "Loja D07 ${index + 1}", "", "", status = ListStatus.CART), updateStatus = true)
            }
            shopping.items.first().filter { it.name in names }
        }
        val before = runBlocking { app.financeRepository.observeTransactions(month).first() }
        try {
            compose.onNodeWithTag("tab-lists").performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("shopping-loaded").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText("Todas as lojas"))
            compose.onNodeWithTag("shopping-store-Loja D07 1").performClick()
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText("Revisar itens do recorte"))
            compose.onNodeWithText("Revisar itens do recorte").performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Itens do recorte selecionado").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithText(names.first()).performScrollTo().assertIsDisplayed()
            compose.onAllNodesWithText(names.last()).assertCountEquals(0)
            compose.onNodeWithContentDescription("Voltar").assertIsDisplayed().performClick()
            assertEquals(listOf(ListStatus.CART, ListStatus.CART),
                runBlocking { shopping.items.first().filter { it.name in names }.map { it.status } })
            assertEquals(before, runBlocking { app.financeRepository.observeTransactions(month).first() })
        } finally {
            runBlocking { items.forEach { shopping.delete(it) } }
        }
    }

    @Test fun savedQuoteCanBeComparedWithoutChangingTheLedger() {
        val app = compose.activity.application as ContasAlfaApplication
        val shopping = app.shoppingRepository
        val month = YearMonth.now()
        val item = runBlocking {
            shopping.save(ShoppingItem("Compra para simular", ListKind.WISH, 15_000, "Compras",
                ListPriority.MEDIUM, "", "", ""))
            shopping.items.first().single { it.name == "Compra para simular" }
        }
        val before = runBlocking { app.financeRepository.observeTransactions(month).first() }
        try {
            compose.onNodeWithTag("tab-lists").performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("shopping-loaded").fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithTag("shopping-list").performScrollToNode(hasText("Simular compra"))
            compose.onNodeWithText("Simular compra").performClick()
            compose.onNodeWithText("Nova condição").revealControl().performClick()
            compose.onNodeWithText("Salvar condição").revealControl().performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Comparar").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Comparar").revealControl().performClick()
            compose.onNodeWithText("Valor financiado").performScrollTo().assertIsDisplayed()
            assertEquals(before, runBlocking { app.financeRepository.observeTransactions(month).first() })
        } finally {
            runBlocking { shopping.delete(item) }
        }
    }
}
