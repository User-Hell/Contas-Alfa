package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.data.*
import br.com.contasalfa.finance.*
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun CheckoutReview(repository: ShoppingRepository, items: List<ShoppingItem>, busy: Boolean,
    error: String?, close: () -> Unit, confirm: (CheckoutConfirmation) -> Unit) {
    val cards by remember(repository) { repository.checkoutCards() }.collectAsStateWithLifecycle(CardSnapshot())
    val goals by remember(repository) { repository.checkoutGoals() }.collectAsStateWithLifecycle(emptyList())
    val operationId = rememberSaveable { UUID.randomUUID().toString() }
    val selected = remember { mutableStateMapOf<Long, Boolean>().apply { items.forEach { put(it.id, true) } } }
    val prices = remember { mutableStateMapOf<Long, String>().apply {
        items.forEach { put(it.id, it.price?.let { cents -> BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',') }.orEmpty()) }
    } }
    var freight by rememberSaveable { mutableStateOf("") }
    var discount by rememberSaveable { mutableStateOf("") }
    var cash by rememberSaveable { mutableStateOf("") }
    var record by rememberSaveable { mutableStateOf(true) }
    val components = remember { mutableStateListOf<String>() }
    val selectedCards = remember { mutableStateMapOf<String, String>() }
    val principals = remember { mutableStateMapOf<String, String>() }
    val installments = remember { mutableStateMapOf<String, String>() }
    val interests = remember { mutableStateMapOf<String, String>() }
    val goalAmounts = remember { mutableStateMapOf<String, String>() }
    val date = LocalDate.now()
    val preview = runCatching {
        val products = items.filter { selected[it.id] == true }.associate { it.id to requireNotNull(parseMoney(prices[it.id].orEmpty())) }
        val shipping = freight.zeroOrMoney()
        val rebate = discount.zeroOrMoney()
        val cardComponents = components.mapIndexed { index, id ->
            val card = requireNotNull(cards.cards.find { it.id == selectedCards[id] })
            val count = requireNotNull(installments[id]?.toIntOrNull())
            require(count in 1..24)
            CheckoutCardComponent(id, card.id, card.closeDay, count,
                requireNotNull(interests[id].orEmpty().ifBlank { "0" }.replace(',', '.').toBigDecimalOrNull()),
                if (index == components.lastIndex) null else requireNotNull(parseMoney(principals[id].orEmpty())))
        }
        val cashCents = if (cardComponents.isEmpty()) Math.subtractExact(
            Math.addExact(products.values.fold(0L, Math::addExact), shipping), rebate,
        ) else cash.zeroOrMoney()
        val quote = quoteCombinedCheckout(products.map { CheckoutProduct(it.key.toString(), it.value) },
            shipping, rebate, cashCents, cardComponents, date)
        val withdrawals = if (!record) emptyMap() else goalAmounts.filterValues { it.isNotBlank() }.mapValues { (id, amount) ->
            requireNotNull(parseMoney(amount)).also { cents ->
                require(cents in 1..(goals.find { it.account.id == id }?.savedCents ?: 0L))
            }
        }
        require(withdrawals.values.fold(0L, Math::addExact) <= cashCents)
        CheckoutConfirmation(operationId, products, shipping, rebate, cashCents, cardComponents, withdrawals, date, record) to quote
    }.getOrNull()

    ArcanumSheet(onDismissRequest = close, title = { Text("Revisar compra") }, text = {
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                Row {
                    Checkbox(selected[item.id] == true, { selected[item.id] = it }, enabled = !busy)
                    Text(item.name)
                }
                if (selected[item.id] == true) CheckoutField("Preço", prices[item.id].orEmpty(), !busy) { prices[item.id] = it }
            }
            CheckoutField("Frete", freight, !busy) { freight = it }
            CheckoutField("Desconto", discount, !busy) { discount = it }
            if (components.isNotEmpty()) CheckoutField("À vista", cash, !busy) { cash = it }
            components.forEachIndexed { index, id ->
                key(id) {
                    Text("Cartão ${index + 1}")
                    Column {
                        cards.cards.forEach { card ->
                            FilterChip(selectedCards[id] == card.id, { selectedCards[id] = card.id },
                                label = { Text(card.name) }, enabled = !busy)
                        }
                    }
                    if (index != components.lastIndex) CheckoutField("Principal", principals[id].orEmpty(), !busy) { principals[id] = it }
                    else Text("Principal restante")
                    CheckoutField("Parcelas", installments[id].orEmpty(), !busy) { installments[id] = it }
                    CheckoutField("Juros totais (%)", interests[id].orEmpty(), !busy) { interests[id] = it }
                    TextButton(onClick = { components.remove(id) }, enabled = !busy) { Text("Remover cartão") }
                }
            }
            TextButton(enabled = !busy && cards.cards.isNotEmpty(), onClick = {
                val id = UUID.randomUUID().toString()
                selectedCards[id] = cards.cards.first().id
                installments[id] = "1"
                components.add(id)
            }) { Text("Adicionar cartão") }
            Row {
                Checkbox(record, { record = it }, enabled = !busy)
                Text("Registrar nas finanças")
            }
            if (record) goals.forEach { goal ->
                CheckoutField("Usar da meta ${goal.account.name} (até ${formatMoney(goal.savedCents)})",
                    goalAmounts[goal.account.id].orEmpty(), !busy) { goalAmounts[goal.account.id] = it }
            }
            preview?.second?.let { quote ->
                Text("Total: ${formatMoney(quote.totalCents)}")
                Text("À vista: ${formatMoney(quote.cashCents)} · Juros: ${formatMoney(quote.interestCents)}")
                quote.cards.forEach { payment ->
                    val cardName = cards.cards.first { it.id == payment.component.cardId }.name
                    Text("$cardName · ${payment.quote.installments.size} parcelas · ${formatMoney(payment.quote.totalCents)}")
                }
            } ?: Text("Confira os produtos, valores e pagamentos.")
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = {
        SheetButton(enabled = !busy && preview != null, onClick = { preview?.first?.let(confirm) }) {
            Text("Confirmar compra")
        }
    }, dismissButton = { TextButton(onClick = close, enabled = !busy) { Text("Cancelar") } })
}

private fun String.zeroOrMoney() = if (isBlank()) 0L else requireNotNull(parseMoney(this))

@Composable
private fun CheckoutField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        label = { Text(label) })
}
