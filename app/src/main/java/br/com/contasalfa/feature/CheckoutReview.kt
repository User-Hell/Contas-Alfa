package br.com.contasalfa.feature

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.data.*
import br.com.contasalfa.finance.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun CheckoutReview(repository: ShoppingRepository, draftKey: String, items: List<ShoppingItem>,
    busy: Boolean, error: String?, close: () -> Unit, scopeLabel: String? = null,
    confirm: (CheckoutConfirmation) -> Unit) {
    var loaded by remember(draftKey) { mutableStateOf(false) }
    var draft by remember(draftKey) { mutableStateOf<CheckoutDraft?>(null) }
    var loadFailed by remember(draftKey) { mutableStateOf(false) }
    LaunchedEffect(repository, draftKey) {
        try {
            val stored = repository.checkoutDraft(draftKey)
            draft = stored?.takeIf {
                draftKey != SCOPED_CART_DRAFT_ID.toString() ||
                    JSONObject(it.content).optJSONObject("prices")?.keys()?.asSequence()?.toSet() ==
                    items.map { item -> item.id.toString() }.toSet()
            }
            loaded = true
        } catch (failure: CancellationException) {
            throw failure
        } catch (_: Exception) {
            loadFailed = true
        }
    }
    if (loaded) CheckoutReviewEditor(repository, draftKey, draft, items, busy, error, close, scopeLabel, confirm)
    else {
        BackHandler(onBack = close)
        FinanceScreen(title = "Revisar compra") {
            ArcanumBackButton(onClick = close)
            if (loadFailed) Text("Não foi possível abrir o rascunho.") else CircularProgressIndicator()
        }
    }
}

@Composable
private fun CheckoutReviewEditor(repository: ShoppingRepository, draftKey: String, draft: CheckoutDraft?, items: List<ShoppingItem>, busy: Boolean,
    error: String?, close: () -> Unit, scopeLabel: String?, confirm: (CheckoutConfirmation) -> Unit) {
    val cards by remember(repository) { repository.checkoutCards() }.collectAsStateWithLifecycle(CardSnapshot())
    val goals by remember(repository) { repository.checkoutGoals() }.collectAsStateWithLifecycle(emptyList())
    val goalLinks by remember(repository) { repository.observeCheckoutGoalLinks() }
        .collectAsStateWithLifecycle(emptyMap())
    val saved = remember(draft) { draft?.let { JSONObject(it.content) } ?: JSONObject() }
    val operationId = rememberSaveable { draft?.operationId ?: UUID.randomUUID().toString() }
    val selected = remember { mutableStateMapOf<Long, Boolean>().apply { items.forEach { put(it.id, saved.optJSONObject("selected")?.optBoolean(it.id.toString(), false) ?: true) } } }
    val prices = remember { mutableStateMapOf<Long, String>().apply {
        items.forEach { put(it.id, saved.optJSONObject("prices")?.optString(it.id.toString()) ?: it.price?.let { cents -> BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',') }.orEmpty()) }
    } }
    var freight by rememberSaveable { mutableStateOf(saved.optString("freight")) }
    var discount by rememberSaveable { mutableStateOf(saved.optString("discount")) }
    var cash by rememberSaveable { mutableStateOf(saved.optString("cash")) }
    var record by rememberSaveable { mutableStateOf(saved.optBoolean("record", true)) }
    val components = remember {
        mutableStateListOf<String>().apply {
            val array = saved.optJSONArray("components") ?: JSONArray()
            repeat(array.length()) { add(array.getString(it)) }
        }
    }
    val selectedCards = remember { saved.stringState("selectedCards") }
    val principals = remember { saved.stringState("principals") }
    val installments = remember { saved.stringState("installments") }
    val interests = remember { saved.stringState("interests") }
    val goalAmounts = remember { saved.stringState("goalAmounts") }
    var dateText by rememberSaveable { mutableStateOf(saved.optString("dateText", saved.optString("date").ifBlank { br.com.contasalfa.DemoEnvironment.today().toString() })) }
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    var reviewingPayment by rememberSaveable { mutableStateOf(false) }
    var advancedReview by rememberSaveable { mutableStateOf(false) }
    var advancedPayment by rememberSaveable { mutableStateOf(false) }
    var confirmCash by rememberSaveable { mutableStateOf(false) }
    fun addCard() {
        val first = cards.cards.firstOrNull() ?: return
        val id = UUID.randomUUID().toString()
        selectedCards[id] = first.id
        installments[id] = "1"
        components.add(id)
    }
    fun back() {
        if (busy) return
        if (reviewingPayment) reviewingPayment = false else close()
    }
    var saveFailed by remember { mutableStateOf(false) }
    var savedContent by remember { mutableStateOf(draft?.content) }
    fun payload() = JSONObject()
        .put("selected", JSONObject(selected.entries.associate { it.key.toString() to it.value }))
        .put("prices", JSONObject(prices.entries.associate { it.key.toString() to it.value }))
        .put("freight", freight).put("discount", discount).put("cash", cash).put("record", record)
        .put("dateText", dateText)
        .put("date", date?.toString() ?: saved.optString("date").ifBlank { br.com.contasalfa.DemoEnvironment.today().toString() }).put("components", JSONArray(components.toList()))
        .put("selectedCards", JSONObject(selectedCards.toMap())).put("principals", JSONObject(principals.toMap()))
        .put("installments", JSONObject(installments.toMap())).put("interests", JSONObject(interests.toMap()))
        .put("goalAmounts", JSONObject(goalAmounts.toMap())).toString()
    val pendingContent = payload()
    LaunchedEffect(repository, draftKey, operationId) {
        snapshotFlow { payload() }.collect { content ->
            try {
                repository.saveCheckoutDraft(CheckoutDraft(draftKey, operationId, content))
                savedContent = content
                saveFailed = false
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                saveFailed = true
            }
        }
    }
    val selectedProducts = items.filter { selected[it.id] == true }
    val products = selectedProducts.mapNotNull { item ->
        parseMoney(prices[item.id].orEmpty())?.let { item.id to it }
    }.toMap()
    val productLines = products.map { CheckoutProduct(it.key.toString(), it.value) }
    val productQuote = runCatching {
        require(products.size == selectedProducts.size)
        checkoutProductQuote(productLines, freight.zeroOrMoney(), discount.zeroOrMoney())
    }.getOrNull()
    val preview = runCatching {
        val purchaseDate = requireNotNull(date)
        require(purchaseDate <= br.com.contasalfa.DemoEnvironment.today())
        val pricedProducts = requireNotNull(productQuote)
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
        val cashCents = if (cardComponents.isEmpty()) pricedProducts.principalCents else cash.zeroOrMoney()
        val quote = quoteCombinedCheckout(productLines, shipping, rebate, cashCents, cardComponents, purchaseDate) { component ->
            cards.purchaseStart(cards.cards.first { it.id == component.cardId }, purchaseDate, br.com.contasalfa.DemoEnvironment.today())
        }
        val caps = quote.goalFundingCaps(goalLinks)
        val withdrawals = if (!record) emptyMap() else goalAmounts.filterValues { it.isNotBlank() }.mapValues { (id, amount) ->
            requireNotNull(parseMoney(amount)).also { cents ->
                val balance = goals.find { it.account.id == id }?.savedCents ?: 0L
                require(cents in 1..minOf(balance, caps.getOrDefault(id, 0L)))
            }
        }
        require(withdrawals.values.fold(0L, Math::addExact) <= cashCents)
        CheckoutConfirmation(operationId, products, shipping, rebate, cashCents, cardComponents, withdrawals, purchaseDate, record) to quote
    }.getOrNull()
    val today = br.com.contasalfa.DemoEnvironment.today()
    val blockedInvoice = preview?.second?.takeIf { record }?.cards?.firstNotNullOfOrNull { payment ->
        val card = cards.cards.first { it.id == payment.component.cardId }
        val months = payment.quote.installments.map { it.month }
        cards.lockedMonth(card.id, months)?.let { month ->
            "${card.name} · Reabra a fatura de ${monthLabel(month)} para registrar esta compra."
        } ?: cards.paymentConflict(card, months, checkNotNull(date))?.let { month ->
            "${card.name} · ${monthLabel(month)}: estorne os pagamentos da fatura antes de incluir a compra."
        }
    }
    val goalDateError = record && date != null && date != today && goalAmounts.values.any(String::isNotBlank)
    val limitError = preview?.second?.takeIf { record }?.let { cards.checkoutLimitError(it.exposureByCard) }

    val selectedCount = selectedProducts.size
    val productsReady = selectedCount > 0 && products.size == selectedCount
    val caps = preview?.second?.goalFundingCaps(goalLinks).orEmpty()
    val eligible = goals.filter { goal -> selectedProducts.any { goalLinks[it.id] == goal.account.id } }
    val usingGoals = goalAmounts.values.any { it.isNotBlank() }
    val totalEligible = eligible.sumOf { minOf(it.savedCents, caps[it.account.id] ?: 0L) }
    val availableGoals = totalEligible.coerceAtMost(preview?.second?.cashCents ?: 0L)
    if (confirmCash) AlertDialog(onDismissRequest = { confirmCash = false },
        title = { Text("Trocar para à vista?") },
        text = { Text("A divisão entre cartões será removida deste rascunho.") },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            components.clear()
            selectedCards.clear()
            principals.clear()
            installments.clear()
            interests.clear()
            cash = ""
            confirmCash = false
        }) { Text("Trocar para à vista") } },
        dismissButton = { TextButton(onClick = { confirmCash = false }) { Text("Cancelar") } })
    BackHandler { back() }
    FinanceScreen(title = null, referencePalette = ReferencePalette.SHOPPING, scrollKey = reviewingPayment) {
        ReferenceHeader(::back, null) {
            Text(if (reviewingPayment) "Confirmação Combinada" else "Revisão do Carrinho", style = MaterialTheme.typography.titleMedium)
        }
        if (!reviewingPayment) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CheckoutSummary(
                    title = "Resumo do carrinho", total = productQuote?.principalCents,
                    detail = "$selectedCount de ${items.size} produtos selecionados", scopeLabel = scopeLabel,
                ) {
                    productQuote?.let { product ->
                        CheckoutMoneyLine("Subtotal", product.subtotalCents)
                        CheckoutMoneyLine("Frete", freight.zeroOrMoney())
                        CheckoutMoneyLine("Desconto", -discount.zeroOrMoney())
                    }
                }
            }
            FinanceCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Itens no carrinho", style = MaterialTheme.typography.titleSmall)
                    TextButton(enabled = !busy, onClick = {
                        items.forEach { selected[it.id] = selectedCount != items.size }
                    }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                        Text(if (selectedCount == items.size) "Desmarcar todos" else "Selecionar todos",
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
                items.forEach { item ->
                    key(item.id) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(selected[item.id] == true, { selected[item.id] = it }, enabled = !busy)
                            val photo by remember(repository, item.id) { repository.observeProductPhoto(item.id) }
                                .collectAsStateWithLifecycle(null)
                            ShoppingThumbnail(rememberProductBitmap(photo?.jpeg), item.name, 42.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                if (item.platform.isNotBlank()) Text(item.platform, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            if (selected[item.id] == true) {
                                if (advancedReview || item.price == null) Box(Modifier.width(108.dp)) {
                                    CheckoutField("Preço", prices[item.id].orEmpty(), !busy) { prices[item.id] = it }
                                } else Text(products[item.id]?.let(::formatMoney) ?: "Revisar preço",
                                    style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { CheckoutField("Frete", freight, !busy) { freight = it } }
                    Box(Modifier.weight(1f)) { CheckoutField("Desconto", discount, !busy) { discount = it } }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(components.isEmpty(), { if (components.isNotEmpty()) confirmCash = true },
                    label = { Text("À vista") }, enabled = !busy, modifier = Modifier.weight(1f))
                FilterChip(components.isNotEmpty(), { if (components.isEmpty()) addCard() },
                    label = { Text("Crédito") }, enabled = !busy && cards.cards.isNotEmpty(), modifier = Modifier.weight(1f))
            }
            if (record && (eligible.isNotEmpty() || usingGoals)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Usar metas vinculadas (${formatMoney(availableGoals)})", Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall)
                    Switch(checked = usingGoals, enabled = !busy && (usingGoals || (availableGoals > 0 && date == today)),
                        onCheckedChange = { enable ->
                            goalAmounts.clear()
                            if (enable && availableGoals < totalEligible && eligible.size > 1) {
                                advancedReview = true
                            } else if (enable) {
                                eligible.forEach { goal ->
                                    val amount = minOf(availableGoals, goal.savedCents, caps[goal.account.id] ?: 0L)
                                    if (amount > 0L) goalAmounts[goal.account.id] = moneyInput(amount)
                                }
                            }
                        })
                }
            }
            ArcanumActionRow(if (advancedReview) "Recolher opções avançadas" else "Opções avançadas") {
                advancedReview = !advancedReview
            }
            if (advancedReview) {
                Text("Edite o preço de cada produto na lista acima.", style = MaterialTheme.typography.bodySmall)
                if (record && availableGoals in 1L until totalEligible && eligible.size > 1) {
                    Text("Divida até ${formatMoney(availableGoals)} entre as metas vinculadas.",
                        style = MaterialTheme.typography.bodySmall)
                }
                if (record) eligible.forEach { goal ->
                    CheckoutField("Usar da meta ${goal.account.name} (saldo ${formatMoney(goal.savedCents)})",
                        goalAmounts[goal.account.id].orEmpty(), !busy) { goalAmounts[goal.account.id] = it }
                }
            }
            if (!productsReady && selectedCount > 0) Text("Confira os preços em Opções avançadas.", color = MaterialTheme.colorScheme.error)
            SheetButton(enabled = productsReady && !busy, onClick = { reviewingPayment = true }) {
                Text("Revisar e confirmar compra")
            }
        } else {
          FinanceCard {
              Text("Marcar como comprado?", style = MaterialTheme.typography.titleLarge)
              Text(if (selectedCount == 1) "1 item selecionado" else "$selectedCount itens selecionados",
                  style = MaterialTheme.typography.labelMedium)
              Text("Quer lançar o gasto?", style = MaterialTheme.typography.bodySmall)
              listOf(false to "Só marcar como comprado", true to "Marcar e lançar nas finanças").forEach { (value, label) ->
                  Row(Modifier.fillMaxWidth().selectable(record == value, enabled = !busy,
                      role = androidx.compose.ui.semantics.Role.RadioButton) { record = value }.heightIn(min = 48.dp),
                      verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                      RadioButton(selected = record == value, onClick = null, enabled = !busy)
                      Text(label, style = MaterialTheme.typography.bodyMedium)
                  }
              }
          }
          FinanceCard {
            Text("Como foi pago?", style = MaterialTheme.typography.titleMedium)
            ArcanumActionRow(if (advancedPayment) "Recolher opções avançadas" else "Opções avançadas") {
                advancedPayment = !advancedPayment
            }
            if (components.isEmpty()) {
                Text("À vista")
            } else if (advancedPayment || cash.isNotBlank()) {
                CheckoutField("À vista (opcional)", cash, !busy) { cash = it }
            }
          }
          components.forEachIndexed { index, id ->
            key(id) {
                FinanceCard {
                    Text("Cartão ${index + 1}")
                    Column {
                        cards.cards.forEach { card ->
                            FilterChip(selectedCards[id] == card.id, { selectedCards[id] = card.id },
                                label = { Text(card.name) }, enabled = !busy,
                                modifier = Modifier.testTag("checkout-card-$index-${card.id}"))
                        }
                    }
                    if (index != components.lastIndex) CheckoutField("Principal", principals[id].orEmpty(), !busy) { principals[id] = it }
                    else Text("Principal restante")
                    CheckoutField("Parcelas", installments[id].orEmpty(), !busy) { installments[id] = it }
                    CheckoutField("Juros totais (%)", interests[id].orEmpty(), !busy) { interests[id] = it }
                    TextButton(onClick = {
                        components.remove(id)
                        selectedCards.remove(id)
                        principals.remove(id)
                        installments.remove(id)
                        interests.remove(id)
                        if (components.isEmpty()) cash = ""
                    }, enabled = !busy, modifier = Modifier.testTag("checkout-remove-card-$index")) {
                        Text("Remover cartão")
                    }
                }
            }
          }
          FinanceCard {
            if (advancedPayment) ArcanumActionRow("Adicionar cartão", ::addCard, enabled = !busy && cards.cards.isNotEmpty())
            CheckoutDateField(dateText, date, !busy) { dateText = it }
            val dateError = when {
                date == null -> "Informe uma data válida."
                date > today -> "A data da compra não pode ser futura."
                else -> null
            }
            dateError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (record && (advancedPayment || usingGoals)) {
                eligible.forEach { goal ->
                    CheckoutField("Usar da meta ${goal.account.name} (saldo ${formatMoney(goal.savedCents)})",
                        goalAmounts[goal.account.id].orEmpty(), !busy) { goalAmounts[goal.account.id] = it }
                }
                if (goalAmounts.values.any { it.isNotBlank() }) {
                    Text("A retirada respeita o saldo, o custo dos produtos vinculados e o valor à vista.",
                        style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { goalAmounts.clear() }, enabled = !busy) { Text("Limpar valores de metas") }
                }
            }
            if (goalDateError) Text("Use dinheiro de metas somente em compras com a data de hoje.",
                color = MaterialTheme.colorScheme.error)
            if (record && components.isNotEmpty() && date != null && date < today) {
                Text("Compra retroativa: limite disponível atual e faturas da data informada.",
                    style = MaterialTheme.typography.bodySmall)
            }
            limitError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            blockedInvoice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (preview == null) Text("Confira os produtos, valores e pagamentos.")
            if (saveFailed) Text("Não foi possível salvar o rascunho.", color = MaterialTheme.colorScheme.error)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
          }
          preview?.second?.let { quote ->
            FinanceCard {
                Text("Custos e vencimentos", style = MaterialTheme.typography.titleMedium)
                Text("À vista: ${formatMoney(quote.cashCents)} · Juros: ${formatMoney(quote.interestCents)}")
                quote.cards.forEach { payment ->
                    val card = cards.cards.first { it.id == payment.component.cardId }
                    Text("${card.name} · ${payment.quote.installments.size} parcelas · ${formatMoney(payment.quote.totalCents)}")
                    payment.quote.installments.forEach { installment ->
                        val due = cardDue(installment.month, card.closeDay, card.dueDay)
                        CheckoutMoneyLine("${monthLabel(installment.month)} · ${due.format(transactionDateFormat)}", installment.cents)
                    }
                }
            }
          }
          CheckoutSummary(
              title = "Total efetivo", total = preview?.second?.totalCents,
              detail = "$selectedCount de ${items.size} produtos selecionados", scopeLabel = scopeLabel,
          ) {
              preview?.second?.let { quote ->
                  CheckoutMoneyLine("Produtos com frete e desconto", quote.principalCents)
                  CheckoutMoneyLine("Juros", quote.interestCents)
              }
          }
          SheetButton(enabled = !busy && !saveFailed && savedContent == pendingContent &&
              preview != null && limitError == null && blockedInvoice == null && !goalDateError,
              onClick = { preview?.first?.let(confirm) }) { Text("Confirmar compra") }
        }
    }

}

@Composable
private fun CheckoutSummary(
    title: String, total: Long?, detail: String, scopeLabel: String?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        color = colors.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Text(total?.let(::formatMoney) ?: "Sem cotação", style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.horizontalScroll(rememberScrollState()), maxLines = 1, softWrap = false)
            Text(detail, style = MaterialTheme.typography.bodySmall)
            scopeLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            content()
        }
    }
}

@Composable
private fun CheckoutMoneyLine(label: String, cents: Long) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(formatMoney(cents), Modifier.widthIn(max = 140.dp).horizontalScroll(rememberScrollState()),
            maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodySmall,
            color = if (cents < 0) shoppingColor(0xFF5FD3A4, br.com.contasalfa.app.incomeAccent()) else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun CheckoutDateField(text: String, date: LocalDate?, enabled: Boolean, onChange: (String) -> Unit) {
    val context = LocalContext.current
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        label = { Text("Data · AAAA-MM-DD") },
        trailingIcon = {
            TextButton(enabled = enabled, onClick = {
                val today = br.com.contasalfa.DemoEnvironment.today()
                val initial = date?.takeIf { it <= today } ?: today
                val picker = DatePickerDialog(
                    context,
                    { _, year, month, day -> onChange(LocalDate.of(year, month + 1, day).toString()) },
                    initial.year,
                    initial.monthValue - 1,
                    initial.dayOfMonth,
                )
                picker.datePicker.maxDate = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                picker.show()
            }) { Text("Calendário") }
        },
    )
}

private fun String.zeroOrMoney() = if (isBlank()) 0L else requireNotNull(parseMoney(this))

@Composable
private fun CheckoutField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        label = { Text(label) })
}

private fun JSONObject.stringState(key: String) = mutableStateMapOf<String, String>().apply {
    val values = optJSONObject(key) ?: JSONObject()
    values.keys().forEach { put(it, values.getString(it)) }
}
