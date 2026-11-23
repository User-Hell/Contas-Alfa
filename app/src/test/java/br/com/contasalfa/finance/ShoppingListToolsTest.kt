package br.com.contasalfa.finance

import br.com.contasalfa.data.ListKind
import br.com.contasalfa.data.ListPriority
import br.com.contasalfa.data.ListStatus
import br.com.contasalfa.data.ShoppingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingListToolsTest {
    @Test
    fun searchMatchesAccentsAndMultipleFieldsAlongsideFilters() {
        val matching = item(1, "Café em grãos").copy(
            category = "Alimentação", platform = "Armazém Central",
            notes = "Torra média", status = ListStatus.CART,
        )
        val purchased = matching.copy(id = 2, status = ListStatus.BOUGHT)
        val otherCategory = matching.copy(id = 3, category = "Presentes")
        val result = filterShoppingItems(
            listOf(matching, purchased, otherCategory), ListStatus.CART, "Alimentação",
            "  central  CAFE media  ", ShoppingSort.RECENT,
        )

        assertEquals(listOf(1L), result.map(ShoppingItem::id))
    }

    @Test
    fun sortingKeepsUnpricedItemsLastAndBreaksTiesByRecency() {
        val items = listOf(
            item(1, "A", 3000), item(2, "B"), item(3, "C", 1000),
            item(4, "D", 3000).copy(priority = ListPriority.HIGH),
        )
        fun ids(sort: ShoppingSort) =
            filterShoppingItems(items, null, null, "", sort).map(ShoppingItem::id)

        assertEquals(listOf(3L, 4L, 1L, 2L), ids(ShoppingSort.PRICE_ASC))
        assertEquals(listOf(4L, 1L, 3L, 2L), ids(ShoppingSort.PRICE_DESC))
        assertEquals(listOf(4L, 3L, 2L, 1L), ids(ShoppingSort.PRIORITY))
    }

    @Test
    fun sharingUsesTheSelectedListAndOmitsNotesAndLinks() {
        val sample = item(1, "Fone", 12900).copy(
            status = ListStatus.CART, notes = "Anotação privada", link = "https://example.org/item",
        )
        val shared = shoppingShareText(ListKind.WISH, listOf(sample))

        assertTrue(shared.startsWith("Lista de desejos"))
        assertTrue(shared.contains("Fone · No carrinho · ${formatMoney(12900)}"))
        assertFalse(shared.contains(sample.notes))
        assertFalse(shared.contains(sample.link))
    }

    private fun item(id: Long, name: String, price: Long? = null) = ShoppingItem(
        id = id, name = name, kind = ListKind.SHOPPING, price = price,
        category = "", priority = ListPriority.MEDIUM, platform = "", link = "", notes = "",
    )
}
