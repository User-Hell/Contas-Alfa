package br.com.contasalfa.finance

import br.com.contasalfa.data.ListKind
import br.com.contasalfa.data.ListStatus
import br.com.contasalfa.data.ShoppingItem
import java.text.Normalizer
import java.util.Locale

internal enum class ShoppingSort(val label: String) {
    DEFAULT("Padrão"),
    PRICE_ASC("Menor preço"),
    PRICE_DESC("Maior preço"),
    PRIORITY("Prioridade"),
    RECENT("Recentes"),
    NAME("A–Z"),
}

private val searchSpaces = Regex("\\s+")
private val storeSpaces = Regex("[\\s\\p{Z}\\u200B\\uFEFF]+")

internal fun shoppingStoreLabel(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFC).replace(storeSpaces, " ").trim()

private val storeAccents = Regex("\\p{M}+")

internal fun shoppingStoreKey(value: String): String =
    Normalizer.normalize(shoppingStoreLabel(value), Normalizer.Form.NFD)
        .replace(storeAccents, "").lowercase(Locale.ROOT)

internal fun filterShoppingItems(
    items: List<ShoppingItem>,
    status: ListStatus?,
    category: String?,
    query: String,
    sort: ShoppingSort,
): List<ShoppingItem> {
    val key = transactionSearchKey(query)
    val words = if (key.isEmpty()) emptyList() else key.split(searchSpaces)
    val filtered = items.filter { item ->
        (status == null || item.status == status) &&
            (category == null || item.category == category) &&
            (words.isEmpty() || words.all(shoppingSearchText(item)::contains))
    }
    return when (sort) {
        ShoppingSort.NAME -> filtered.sortedWith(compareBy<ShoppingItem> { transactionSearchKey(it.name) }
            .thenByDescending { it.id })
        ShoppingSort.DEFAULT, ShoppingSort.RECENT -> filtered.sortedByDescending(ShoppingItem::id)
        ShoppingSort.PRIORITY -> filtered.sortedWith(compareByDescending(ShoppingItem::priority)
            .thenByDescending(ShoppingItem::id))
        ShoppingSort.PRICE_ASC -> filtered.sortedWith(compareBy<ShoppingItem> { it.price == null }
            .thenBy(ShoppingItem::price).thenByDescending(ShoppingItem::id))
        ShoppingSort.PRICE_DESC -> filtered.sortedWith(compareBy<ShoppingItem> { it.price == null }
            .thenByDescending(ShoppingItem::price).thenByDescending(ShoppingItem::id))
    }
}

private fun shoppingSearchText(item: ShoppingItem): String =
    transactionSearchKey(listOf(item.name, item.category, item.platform, item.notes).joinToString(" "))

internal fun shoppingShareText(kind: ListKind, items: List<ShoppingItem>): String = buildString {
    appendLine(if (kind == ListKind.SHOPPING) "Lista de compras" else "Lista de desejos")
    appendLine()
    items.forEach { item ->
        append("• ").append(item.name).append(" · ").append(item.status.label)
        item.price?.let { append(" · ").append(formatMoney(it)) }
        appendLine()
    }
}.trimEnd()
