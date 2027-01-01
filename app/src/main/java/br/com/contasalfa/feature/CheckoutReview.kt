package br.com.contasalfa.feature

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import br.com.contasalfa.app.ArcanumLineIcons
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
    var record by rememberSaveable { mutableStateOf(saved.optBoolean("record", false)) }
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
    var dateText by rememberSaveable {
        val stored = saved.optString("dateText", saved.optString("date").ifBlank {
            br.com.contasalfa.DemoEnvironment.today().toString()
        })
        mutableStateOf(runCatching { LocalDate.parse(stored).format(checkoutDisplayDate) }.getOrDefault(stored))
    }
    val date = runCatching {
        if ('/' in dateText) LocalDate.parse(dateText, checkoutDisplayDate) else LocalDate.parse(dateText)
    }.getOrNull()
    var cashMethod by rememberSaveable {
        mutableStateOf(CashMethod.entries.firstOrNull { it.name == saved.optString("cashMethod") } ?: CashMethod.PIX)
    }
    var expandedItems by rememberSaveable { mutableStateOf(true) }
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
        .put("dateText", date?.toString() ?: dateText).put("cashMethod", cashMethod.name)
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
        CheckoutConfirmation(operationId, products, shipping, rebate, cashCents, cardComponents, withdrawals, purchaseDate, record, cashMethod.takeIf { cashCents > 0L }) to quote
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
    if (confirmCash) ArcanumSheet(onDismissRequest = { confirmCash = false },
        title = { Text("Trocar para à vista?") },
        text = {
            AmountLine("Novo pagamento à vista", productQuote?.principalCents?.let(::formatMoney) ?: "Confira os valores",
                "Sem juros de cartão", strong = true)
            components.forEachIndexed { position, key ->
                val card = cards.cards.firstOrNull { it.id == selectedCards[key] }
                AmountLine(card?.name ?: "Cartão ${position + 1}",
                    preview?.second?.cards?.getOrNull(position)?.quote?.totalCents?.let(::formatMoney) ?: "Sem cotação",
                    "Parcelas: ${installments[key].orEmpty()}")
            }
            ReadingNote("A divisão entre cartões será removida deste rascunho.", warning = true)
        },
        confirmButton = { SheetButton(enabled = !busy, onClick = {
            components.clear()
            selectedCards.clear()
            principals.clear()
            installments.clear()
            interests.clear()
            cash = ""
            confirmCash = false
        }) { Text("Trocar para à vista") } },
        dismissButton = { ContextAction(onClick = { confirmCash = false }) { Text("Cancelar") } })
    BackHandler { back() }
    ReferenceTheme(ReferencePalette.SHOPPING) {
      val colors = MaterialTheme.colorScheme
      Column(Modifier.fillMaxSize().background(colors.background).imePadding()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = br.com.contasalfa.app.AlfaTokens.ScreenPadding)) {
        ReferenceHeader(::back, null) {
            Text(if (reviewingPayment) "Confirmação Combinada" else "Revisão do Carrinho", style = MaterialTheme.typography.titleMedium)
        }
        }
        val reviewScroll = rememberScrollState()
        val paymentScroll = rememberScrollState()
        val sheetColor = shoppingColor(0xFF0E0F11, colors.background)
        if(reviewingPayment) {
            Text("RESUMO · $selectedCount/${items.size} SELECIONADOS",Modifier.padding(horizontal=18.dp,vertical=8.dp),
                color=colors.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
        }
        Surface(Modifier.weight(1f).fillMaxWidth(),
            shape = RoundedCornerShape(topStart = if (reviewingPayment) 24.dp else 0.dp, topEnd = if (reviewingPayment) 24.dp else 0.dp),
            color = if (reviewingPayment) sheetColor else colors.background) {
          Column(Modifier.fillMaxSize().verticalScroll(if (reviewingPayment) paymentScroll else reviewScroll)
              .padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(if (reviewingPayment) 8.dp else 12.dp)) {
        if (!reviewingPayment) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CheckoutSummary(
                    title = "RESUMO · $selectedCount/${items.size} SELECIONADOS", total = productQuote?.principalCents,
                    detail = "", scopeLabel = scopeLabel,
                ) {
                    productQuote?.let { product ->
                        CheckoutMoneyLine("Subtotal", product.subtotalCents)
                        CheckoutMoneyLine("Frete", freight.zeroOrMoney())
                        CheckoutMoneyLine("Desconto", -discount.zeroOrMoney())
                    }
                }
            }
            FinanceCard(compact = true) {
                Surface(onClick = { expandedItems = !expandedItems }, color = colors.surface,
                    shape = RoundedCornerShape(10.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Itens no carrinho", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Text("${items.size}", style = MaterialTheme.typography.labelMedium)
                        Icon(if (expandedItems) ArcanumLineIcons.Minus else ArcanumLineIcons.Plus,
                            if (expandedItems) "Recolher itens" else "Expandir itens", Modifier.padding(start = 8.dp).size(18.dp))
                    }
                }
                DetailSwitch(advancedReview, !busy, "Opções avançadas", opened = "Recolher opções avançadas") {
                    advancedReview = !advancedReview
                    if (advancedReview) expandedItems = true
                }
                if (advancedReview) {
                    ArcanumActionRow(if (selectedCount == items.size) "Desmarcar todos" else "Selecionar todos", {
                        val select = selectedCount != items.size
                        items.forEach { selected[it.id] = select }
                        expandedItems = true
                    }, enabled = !busy)
                }
                if (expandedItems) items.forEach { item ->
                    key(item.id) {
                        HorizontalDivider()
                        val checked = selected[item.id] == true
                        val editingPrice = checked && (advancedReview || item.price == null)
                        Row(Modifier.fillMaxWidth().toggleable(checked, enabled = !busy,
                            role = androidx.compose.ui.semantics.Role.Checkbox) { selected[item.id] = it }
                            .heightIn(min = 68.dp).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val photo by remember(repository, item.id) { repository.observeProductPhoto(item.id) }
                                .collectAsStateWithLifecycle(null)
                            ShoppingThumbnail(rememberProductBitmap(photo?.jpeg), item.name, 40.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                if (item.platform.isNotBlank()) Text(item.platform, style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant)
                                if (checked && !editingPrice) Text(products[item.id]?.let(::formatMoney) ?: "Revisar preço",
                                    style = MaterialTheme.typography.labelLarge, color = colors.primary)
                            }
                            Checkbox(checked, null, enabled = !busy)
                        }
                        if (editingPrice) {
                            CheckoutField("Preço", prices[item.id].orEmpty(), !busy) { prices[item.id] = it }
                            if (products[item.id] == null) ReadingNote("Informe o preço de ${item.name}.", warning = true)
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
            Surface(Modifier.fillMaxWidth(), color = colors.surfaceContainerHigh, shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.padding(3.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("À vista", "Crédito").forEachIndexed { index, label ->
                        val active = (index == 0) == components.isEmpty()
                        val available = !busy && (index == 0 || cards.cards.isNotEmpty())
                        Surface(Modifier.weight(1f).selectable(active, enabled = available,
                            role = androidx.compose.ui.semantics.Role.RadioButton) {
                                if (!active) {
                                    if (index == 0) confirmCash = true else addCard()
                                }
                            }, shape = RoundedCornerShape(11.dp),
                            color = if (active) colors.primary else colors.surfaceContainerHigh) {
                            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelLarge,
                                    color = if (active) colors.onPrimary else colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (eligible.isNotEmpty() || usingGoals) {
                if (!record) ArcanumActionRow("Marcar e lançar nas finanças", { record = true }, enabled = !busy)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Usar metas vinculadas (${formatMoney(availableGoals)})", Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall)
                    Switch(checked = record && usingGoals, enabled = record && !busy && (usingGoals || (availableGoals > 0 && date == today)),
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
            if (advancedReview) {
                if (record && availableGoals in 1L until totalEligible && eligible.size > 1) {
                    Text("Divida até ${formatMoney(availableGoals)} entre as metas vinculadas.",
                        style = MaterialTheme.typography.bodySmall)
                }
                if (record) eligible.forEach { goal ->
                    CheckoutField("Usar da meta ${goal.account.name} (saldo ${formatMoney(goal.savedCents)})",
                        goalAmounts[goal.account.id].orEmpty(), !busy) { goalAmounts[goal.account.id] = it }
                }
            }
            if (selectedCount == 0) ReadingNote("Selecione pelo menos um item para continuar.")
            else if (!productsReady) ReadingNote("Confira os preços em Opções avançadas.", warning = true)
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = colors.surface,
                  border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)) {
              Column(Modifier.padding(horizontal = 9.dp, vertical = 8.dp).selectableGroup(),
                  verticalArrangement = Arrangement.spacedBy(6.dp)) {
              FormLabel("Quer lançar o gasto?", ArcanumLineIcons.Cash)
              listOf(false to "Só marcar como comprado", true to "Marcar e lançar nas finanças").forEach { (value, label) ->
                  Row(Modifier.fillMaxWidth().selectable(record == value, enabled = !busy,
                      role = androidx.compose.ui.semantics.Role.RadioButton) { record = value }
                      .testTag(if (value) "purchase-record" else "purchase-only").heightIn(min = 48.dp),
                      verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      RadioButton(selected = record == value, onClick = null, enabled = !busy, modifier = Modifier.size(16.dp),
                          colors = RadioButtonDefaults.colors(selectedColor = shoppingColor(0xFF5FD3A4, colors.primary)))
                      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                          Text(label, style = MaterialTheme.typography.labelLarge,
                              color = if (record == value) colors.primary else colors.onSurface)
                          if (record == value) Text(if (value) "Registra a compra nas finanças." else "Guarda apenas no histórico de Compras.",
                              style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                      }
                  }
              }
              }
              }
          }
          Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            var paymentMenu by remember { mutableStateOf(false) }
            Text("Como foi pago?", style = MaterialTheme.typography.labelLarge)
            Box {
                PaymentSelector(if (components.isEmpty()) "À vista" else "Crédito", !busy) { paymentMenu = true }
                DropdownMenu(paymentMenu, { paymentMenu = false }) {
                    DropdownMenuItem(text = { Text("À vista") }, onClick = {
                        paymentMenu = false
                        if (components.isNotEmpty()) confirmCash = true
                    })
                    DropdownMenuItem(text = { Text("Crédito") }, enabled = cards.cards.isNotEmpty(), onClick = {
                        paymentMenu = false
                        if (components.isEmpty()) addCard()
                    })
                }
            }
            if (components.isNotEmpty() && (advancedPayment || cash.isNotBlank())) {
                CheckoutField("À vista (opcional)", cash, !busy) { cash = it }
            }
          }
          components.forEachIndexed { index, id ->
            key(id) {
                FinanceCard {
                    FormLabel("Cartão ${index + 1}", ArcanumLineIcons.Card)
                    Column {
                        cards.cards.forEach { card ->
                            FilterChip(selectedCards[id] == card.id, { selectedCards[id] = card.id },
                                label = { Text(card.name) }, enabled = !busy,
                                modifier = Modifier.testTag("checkout-card-$index-${card.id}"))
                        }
                    }
                    if (index != components.lastIndex) CheckoutField("Principal", principals[id].orEmpty(), !busy) { principals[id] = it }
                    else AmountLine("Principal restante", preview?.second?.cards?.getOrNull(index)?.quote?.principalCents?.let(::formatMoney) ?: "A calcular")
                    CheckoutField("Parcelas", installments[id].orEmpty(), !busy) { installments[id] = it }
                    CheckoutField("Juros totais (%)", interests[id].orEmpty(), !busy) { interests[id] = it }
                    ContextAction(onClick = {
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
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FormLabel("Data da compra", ArcanumLineIcons.Calendar)
            CheckoutDateField(dateText, date, !busy) { dateText = it }
            val days = listOf(today, today.minusDays(1))
            AlfaSegments(listOf("Hoje", "Ontem"), date?.let { days.indexOf(it) } ?: -1, enabled = !busy) {
                dateText = days[it].format(checkoutDisplayDate)
            }
            if (date == null) ReadingNote("Informe uma data válida.", warning = true)
            else if (date > today) ReadingNote("A data da compra não pode ser futura.", warning = true)
            if (components.isEmpty() || (parseMoney(cash) ?: 0L) > 0L) {
                var open by remember { mutableStateOf(false) }
                Text("Forma de pagamento", style = MaterialTheme.typography.labelMedium)
                Box {
                    PaymentSelector(cashMethod.label, !busy) { open = true }
                    DropdownMenu(open, { open = false }) {
                        CashMethod.entries.forEach { method ->
                            DropdownMenuItem(text = { Text(method.label) }, onClick = { cashMethod = method; open = false })
                        }
                    }
                }
            }
            AmountLine("Valor da compra", productQuote?.principalCents?.let(::formatMoney) ?: "Sem cotação",
                "Antes dos juros")
            ArcanumActionRow(if (advancedPayment) "Recolher opções avançadas" else "Opções avançadas") {
                advancedPayment = !advancedPayment
            }
            if (advancedPayment) {
                FormLabel("Divisão do pagamento", ArcanumLineIcons.Card)
                if (cards.cards.isEmpty()) ReadingNote("Cadastre um cartão para dividir o pagamento.")
                ArcanumActionRow("Adicionar cartão", ::addCard, enabled = !busy && cards.cards.isNotEmpty())
            }
            if (record && (advancedPayment || usingGoals)) {
                eligible.forEach { goal ->
                    CheckoutField("Usar da meta ${goal.account.name} (saldo ${formatMoney(goal.savedCents)})",
                        goalAmounts[goal.account.id].orEmpty(), !busy) { goalAmounts[goal.account.id] = it }
                }
                if (goalAmounts.values.any { it.isNotBlank() }) {
                    Text("A retirada respeita o saldo, o custo dos produtos vinculados e o valor à vista.",
                        style = MaterialTheme.typography.bodySmall)
                    ContextAction(onClick = { goalAmounts.clear() }, enabled = !busy) { Text("Limpar valores de metas") }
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
            if (preview == null && date != null && date <= today) ReadingNote("Confira os produtos, valores e pagamentos.", warning = true)
            if (saveFailed) Text("Não foi possível salvar o rascunho.", color = MaterialTheme.colorScheme.error)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
          }
          preview?.second?.let { quote ->
            FinanceCard {
                PanelTitle("Custos e vencimentos",br.com.contasalfa.app.ArcanumLineIcons.Calendar)
                Text("À vista: ${formatMoney(quote.cashCents)} · Juros: ${formatMoney(quote.interestCents)}",style=MaterialTheme.typography.labelLarge,color=colors.onSurface)
                quote.cards.forEach { payment ->
                    val card = cards.cards.first { it.id == payment.component.cardId }
                    AmountLine(card.name,formatMoney(payment.quote.totalCents),"${payment.quote.installments.size} parcelas")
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
        }
          }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (reviewingPayment) {
                OutlinedButton(onClick = ::back, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.onSurface.copy(alpha = .8f))) { Text("Voltar") }
                Button(enabled = !busy && !saveFailed && savedContent == pendingContent &&
                    preview != null && limitError == null && blockedInvoice == null && !goalDateError,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = shoppingColor(0xFF5FD3A4, colors.primary),
                        contentColor = shoppingColor(0xFF0E0F11, colors.onPrimary)),
                    onClick = { preview?.first?.let(confirm) }) { Text(if (record) "Confirmar e lançar" else "Confirmar comprado") }
            } else {
                SheetButton(enabled = productsReady && !busy, onClick = { reviewingPayment = true }) {
                    Text("Revisar e confirmar compra")
                }
            }
        }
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
            Text(total?.let(::formatMoney) ?: "Sem cotação", style = MaterialTheme.typography.titleLarge,
                color = colors.primary, fontWeight = FontWeight.SemiBold)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall)
            scopeLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            content()
        }
    }
}

@Composable
private fun CheckoutMoneyLine(label: String, cents: Long) {
    val formatted = when (label) {
        "Frete" -> "+ " + formatMoney(cents)
        "Desconto" -> "− " + formatMoney(kotlin.math.abs(cents))
        else -> formatMoney(cents)
    }
    AmountLine(label, formatted, ink = if (cents < 0 || label == "Desconto")
        shoppingColor(0xFF5FD3A4, br.com.contasalfa.app.incomeAccent()) else MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun CheckoutDateField(text: String, date: LocalDate?, enabled: Boolean, onChange: (String) -> Unit) {
    val context = LocalContext.current
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().testTag("checkout-date"),
        enabled = enabled,
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        textStyle = MaterialTheme.typography.bodySmall,
        trailingIcon = {
            IconButton(enabled = enabled, onClick = {
                val today = br.com.contasalfa.DemoEnvironment.today()
                val initial = date?.takeIf { it <= today } ?: today
                val picker = DatePickerDialog(
                    context,
                    { _, year, month, day -> onChange(LocalDate.of(year, month + 1, day).format(checkoutDisplayDate)) },
                    initial.year,
                    initial.monthValue - 1,
                    initial.dayOfMonth,
                )
                picker.datePicker.maxDate = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                picker.show()
            }) { Icon(Icons.Outlined.DateRange, "Calendário", Modifier.size(18.dp)) }
        },
    )
}

private fun String.zeroOrMoney() = if (isBlank()) 0L else requireNotNull(parseMoney(this))

@Composable
private fun CheckoutField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant),
        label = { Text(label) })
}

private fun JSONObject.stringState(key: String) = mutableStateMapOf<String, String>().apply {
    val values = optJSONObject(key) ?: JSONObject()
    values.keys().forEach { put(it, values.getString(it)) }
}

@Composable
private fun PaymentSelector(label: String, enabled: Boolean, open: () -> Unit) {
    Surface(onClick = open, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Icon(ArcanumLineIcons.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val checkoutDisplayDate = java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu", java.util.Locale.ROOT)
    .withResolverStyle(java.time.format.ResolverStyle.STRICT)
