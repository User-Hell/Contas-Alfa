package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.data.*
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@Composable
internal fun CardHomeTile(cards: CardSnapshot, month: YearMonth, open: () -> Unit) {
    val today = LocalDate.now()
    val invoiceMonth = cards.cards.map { cards.invoice(it, month) }
    val upcoming = maxOf(month, YearMonth.from(today)).minusMonths(1)
    val next = cards.cards.flatMap { card -> (0..7).map { cards.invoice(card, upcoming.plusMonths(it.toLong())) } }
        .filter { it.total > 0L && !it.paid && it.due >= today }.minByOrNull { it.due }
    FinanceCard {
        SectionHeading("Cartões", Icons.Outlined.DateRange, "Abrir", open)
        Text(formatMoney(invoiceMonth.sumOf { it.total }), style = MaterialTheme.typography.headlineSmall)
        Text(next?.let { "Próximo vencimento · ${it.due.format(transactionDateFormat)}" } ?: "Sem vencimento futuro registrado",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun CardsScreen(
    repository: CardRepository, data: CardSnapshot, month: YearMonth, changeMonth: (YearMonth) -> Unit,
    commitments: (YearMonth) -> Flow<List<FixedCommitment>>,
    summary: (YearMonth) -> Flow<MonthlySummary>,
    reminders: Map<String, Int> = emptyMap(),
    setReminder: (String, Int?) -> Unit = { _, _ -> },
    back: () -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var form by rememberSaveable { mutableStateOf<String?>(null) }
    var fixing by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val feedback = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val card = data.cards.firstOrNull { it.id == selected } ?: data.cards.firstOrNull()
    val invoice = card?.let { data.invoice(it, month) }
    val today = LocalDate.now()

    fun write(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                error = "Não foi possível salvar a alteração."
            } finally {
                busy = false
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        FinanceScreen(title = null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = back) { Text("‹ Voltar") }
                Text("Cartões", Modifier.weight(1f), style = AlfaTokens.Title)
                TextButton(onClick = { form = "" }) { Text("+ Novo") }
            }
            MonthPill(month, changeMonth)
            if (card == null || invoice == null) {
                FinanceCard {
                    Text("Cadastre um cartão para acompanhar as faturas.")
                    Button(onClick = { form = "" }) { Text("Adicionar cartão") }
                }
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    data.cards.forEach { item -> InvoiceTile(data.invoice(item, month), item.id == card.id, today) { selected = item.id } }
                }
                AlfaSegments(listOf("Fatura", "Parcelas", "Linha do tempo"), tab) { tab = it }
                when (tab) {
                    0 -> InvoiceDetail(invoice, { fixing = true }, { form = card.id }, busy) {
                        write { repository.setPaid(card, month, !invoice.paid) }
                    }
                    1 -> InstallmentList(data, card, month) { item, status ->
                        write {
                            val start = if (status == "Cancelado") month else month.plusMonths(1)
                            val undo = repository.stop(item.id, start, status)
                            if (undo != null) scope.launch {
                                feedback.currentSnackbarData?.dismiss()
                                if (feedback.showSnackbar(
                                        if (status == "Cancelado") "Parcelamento cancelado" else "Parcelamento encerrado",
                                        "Desfazer", duration = SnackbarDuration.Long,
                                    ) == SnackbarResult.ActionPerformed
                                ) write { undo() }
                            }
                        }
                    }
                    else -> CardTimeline(data, card, month, commitments, summary)
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        SnackbarHost(feedback, Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp))
    }
    form?.let { id ->
        key(id) {
            CardForm(data.cards.firstOrNull { it.id == id }, busy, error, { if (!busy) form = null }) { name, color, close, due, limit ->
                write { repository.saveCard(name, color, close, due, limit, id.ifBlank { null }); form = null }
            }
        }
    }
    if (fixing && invoice != null) {
        key(invoice.card.id, invoice.month.toString()) {
            val key = br.com.contasalfa.finance.invoiceReminderKey(invoice.card.id, invoice.month)
            CorrectInvoice(invoice, busy, error, reminders[key], { if (!busy) fixing = false }) { expected, actual, lead ->
                write {
                    repository.correct(invoice.card, invoice.month, expected, actual)
                    setReminder(key, lead)
                    fixing = false
                }
            }
        }
    }
}

@Composable
private fun InvoiceTile(invoice: CardInvoice, selected: Boolean, today: LocalDate, choose: () -> Unit) {
    val palette = MaterialTheme.colorScheme
    val days = ChronoUnit.DAYS.between(today, invoice.due)
    val whenDue = when {
        invoice.paid -> "Fatura paga"
        days < 0L -> "venceu há ${-days} dias"
        days == 0L -> "vence hoje"
        else -> "vence dia ${invoice.due.dayOfMonth} · em $days dias"
    }
    Surface(onClick = choose, modifier = Modifier.width(208.dp), shape = AlfaTokens.Card,
        color = if (selected) palette.primaryContainer else palette.surfaceContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp).clip(AlfaTokens.Pill).background(Color(invoice.card.color.toInt())))
                Text(invoice.card.name, style = MaterialTheme.typography.titleMedium)
            }
            Text(formatMoney(invoice.total), style = MaterialTheme.typography.headlineSmall)
            Text(whenDue, style = MaterialTheme.typography.bodySmall)
            Text("Fecha dia ${invoice.card.closeDay}", style = MaterialTheme.typography.bodySmall)
            invoice.card.limitCents?.let { limit ->
                val fraction = invoice.total.toFloat() / limit
                LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(),
                    color = if (fraction > 1) palette.error else palette.primary)
                Text("Fatura de ${formatMoney(invoice.total)} · limite ${formatMoney(limit)}",
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun InvoiceDetail(invoice: CardInvoice, correct: () -> Unit, edit: () -> Unit, busy: Boolean, pay: () -> Unit) {
    var expanded by rememberSaveable(invoice.card.id, invoice.month.toString()) { mutableStateOf(false) }
    FinanceCard {
        Text("Total da fatura", style = MaterialTheme.typography.labelLarge)
        Text(formatMoney(invoice.total), style = MaterialTheme.typography.headlineMedium)
        Text(if (invoice.paid) "Paga" else "Pendente")
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Ocultar detalhes" else "Ver compras e parcelas") }
        if (expanded) {
            invoice.parts.forEach { part ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${part.purchase.name} · ${part.index}/${part.purchase.count}", Modifier.weight(1f))
                    Text(formatMoney(part.cents))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Não detalhado")
                Text(formatMoney(invoice.remainder))
            }
        }
        Button(onClick = pay, enabled = !busy && (invoice.total > 0L || invoice.paid), modifier = Modifier.fillMaxWidth()) {
            Text(if (invoice.paid) "Reabrir fatura" else "Marcar como paga")
        }
        TextButton(onClick = correct, enabled = !busy) { Text("Corrigir valor da fatura") }
        TextButton(onClick = edit, enabled = !busy) { Text("Editar cartão") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstallmentList(data: CardSnapshot, card: BankCard, month: YearMonth, stop: (CardPurchase, String) -> Unit) {
    val purchases = data.purchases.filter { it.cardId == card.id && it.count > 1 }.sortedBy { it.end }
    if (purchases.isEmpty()) FinanceCard { Text("Nenhum parcelamento neste cartão.") }
    purchases.forEach { purchase ->
        key(purchase.id) {
            val parts = data.parts(purchase)
            val remaining = parts.filter { it.month > month }
            val cleared = parts.count { it.month <= month }
            val status = purchase.stoppedAs ?: if (purchase.end <= month) "Finalizado" else "Ativo"
            val current = parts.lastOrNull { it.month <= month } ?: parts.firstOrNull()
            val row: @Composable () -> Unit = {
                FinanceCard {
                    Text(purchase.name, style = MaterialTheme.typography.titleMedium)
                    Text("$cleared/${purchase.count} · $status")
                    current?.let { Text("Parcela de ${formatMoney(it.cents)}") }
                    val value = remaining.firstOrNull()?.cents
                    val remainderLabel = if (value != null && remaining.all { it.cents == value }) {
                        "${remaining.size} × ${formatMoney(value)}"
                    } else "${remaining.size} restantes"
                    Text("$remainderLabel · ${formatMoney(remaining.sumOf { it.cents })}")
                    parts.lastOrNull()?.let { Text("Término · ${monthLabel(it.month)}") }
                    LinearProgressIndicator(progress = { cleared.toFloat() / purchase.count }, modifier = Modifier.fillMaxWidth())
                    if (status == "Ativo") TextButton(onClick = { stop(purchase, "Finalizado") }) { Text("Encerrar após este mês") }
                }
            }
            if (status == "Ativo") {
                SwipeToDismissBox(
                    state = rememberSwipeToDismissBoxState(confirmValueChange = { target ->
                        when (target) {
                            SwipeToDismissBoxValue.EndToStart -> stop(purchase, "Cancelado")
                            SwipeToDismissBoxValue.StartToEnd -> stop(purchase, "Finalizado")
                            else -> Unit
                        }
                        false
                    }),
                    backgroundContent = {
                        Surface(Modifier.fillMaxSize(), shape = AlfaTokens.Card, color = MaterialTheme.colorScheme.errorContainer) {
                            Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                Text("Encerrar  ←  Parcela  →  Cancelar")
                            }
                        }
                    },
                ) { row() }
            } else row()
        }
    }
}

private data class TimelineMonth(val month: YearMonth, val fixed: List<FixedCommitment>, val recurring: Long)

@Composable
private fun CardTimeline(
    data: CardSnapshot, card: BankCard, month: YearMonth,
    fixed: (YearMonth) -> Flow<List<FixedCommitment>>, summary: (YearMonth) -> Flow<MonthlySummary>,
) {
    val flow = remember(month) {
        combine((0L..5L).map { index ->
            val period = month.plusMonths(index)
            combine(fixed(period), summary(period)) { items, state ->
                TimelineMonth(period, items.filter { !it.income && it.installment == null },
                    if (state.recurringStatement) calculateMonthlyBudget(state, LocalDate.now()).statementCents else 0)
            }
        }) { it.toList() }
    }
    val entries by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    val totals = entries.map { entry ->
        Triple(data.invoice(card, entry.month).detailed, entry.fixed.sumOf { it.cents },
            entry.recurring + data.invoice(card, entry.month).remainder)
    }
    val scale = totals.maxOfOrNull { it.first + it.second + it.third }?.coerceAtLeast(1L) ?: 1L
    var opened by rememberSaveable(card.id, month.toString()) { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    FinanceCard {
        Text("Próximos 6 meses", style = MaterialTheme.typography.titleMedium)
        Text("Parcelas · Fixos · Faturas não detalhadas e recorrentes", style = MaterialTheme.typography.bodySmall)
        entries.forEachIndexed { index, entry ->
            val (parts, fixedAmount, recurring) = totals[index]
            val total = parts + fixedAmount + recurring
            val ends = data.invoice(card, entry.month).parts.filter { part ->
                part.purchase.count > 1 && data.parts(part.purchase).lastOrNull()?.month == entry.month
            }
            val followingFixed = entries.getOrNull(index + 1)?.fixed
            val fixedEnding = if (followingFixed == null) 0L
                else entry.fixed.filter { old -> followingFixed.none { it.id == old.id } }.sumOf { it.cents }
            val freed = ends.sumOf { it.cents } + fixedEnding
            TextButton(onClick = { opened = entry.month.toString() }) {
                Text("${monthLabel(entry.month)} · ${formatMoney(total)}")
            }
            Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)).background(colors.surfaceVariant)) {
                if (parts > 0) Box(Modifier.weight(parts.toFloat()).fillMaxHeight().background(colors.primary))
                if (fixedAmount > 0) Box(Modifier.weight(fixedAmount.toFloat()).fillMaxHeight().background(colors.secondary))
                if (recurring > 0) Box(Modifier.weight(recurring.toFloat()).fillMaxHeight().background(colors.tertiary))
                if (scale > total) Spacer(Modifier.weight((scale - total).toFloat()))
            }
            if (freed > 0) Text("Em ${monthLabel(entry.month.plusMonths(1)).lowercase(brazil)} você libera ${formatMoney(freed)} por mês",
                style = MaterialTheme.typography.labelMedium, color = colors.primary)
        }
    }
    entries.firstOrNull { it.month.toString() == opened }?.let { entry ->
        val bill = data.invoice(card, entry.month)
        ArcanumSheet(onDismissRequest = { opened = null }, title = { Text(monthLabel(entry.month)) }, text = {
            bill.parts.forEach { Text("${it.purchase.name} · ${it.index}/${it.purchase.count} · ${formatMoney(it.cents)}") }
            entry.fixed.forEach { Text("${it.name} · ${formatMoney(it.cents)}") }
            if (bill.remainder + entry.recurring > 0) Text("Faturas previstas · ${formatMoney(bill.remainder + entry.recurring)}")
            if (bill.total == 0L && entry.fixed.isEmpty() && entry.recurring == 0L) Text("Sem compromissos registrados.")
        })
    }
}

private val cardColors = listOf("Roxo" to 0xFF8067F2, "Azul" to 0xFF287FA8, "Verde" to 0xFF359971,
    "Laranja" to 0xFFD98149, "Rosa" to 0xFFC34B76)

@Composable
private fun CardForm(card: BankCard?, busy: Boolean, error: String?, close: () -> Unit,
    save: (String, Long, Int, Int, Long?) -> Unit) {
    var name by rememberSaveable { mutableStateOf(card?.name.orEmpty()) }
    var closing by rememberSaveable { mutableStateOf(card?.closeDay?.toString().orEmpty()) }
    var due by rememberSaveable { mutableStateOf(card?.dueDay?.toString().orEmpty()) }
    var limit by rememberSaveable { mutableStateOf(card?.limitCents?.let(::moneyInput).orEmpty()) }
    var color by rememberSaveable { mutableLongStateOf(card?.color ?: cardColors.first().second) }
    val c = closing.toIntOrNull()
    val d = due.toIntOrNull()
    ArcanumSheet(onDismissRequest = close, title = { Text(if (card == null) "Novo cartão" else "Editar cartão") }, text = {
        AlfaField(name, { name = it }, { Text("Nome") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AlfaField(closing, { closing = it.filter(Char::isDigit).take(2) }, { Text("Fechamento") }, modifier = Modifier.weight(1f),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
            AlfaField(due, { due = it.filter(Char::isDigit).take(2) }, { Text("Vencimento") }, modifier = Modifier.weight(1f),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
        }
        SheetMoneyField(limit, { limit = it }, "Limite opcional")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cardColors.forEach { (name, choice) ->
                FilterChip(color == choice, { color = choice }, label = {
                    Box(Modifier.size(18.dp).clip(AlfaTokens.Pill).background(Color(choice.toInt())))
                }, modifier = Modifier.semantics { contentDescription = name })
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy && name.isNotBlank() && c != null && c in 1..31 && d != null && d in 1..31 &&
            (limit.isBlank() || (parseMoney(limit) ?: 0L) > 0L), onClick = {
            save(name, color, checkNotNull(c), checkNotNull(d), parseMoney(limit))
        }) { Text("Salvar cartão") }
    })
}

@Composable
private fun CorrectInvoice(invoice: CardInvoice, busy: Boolean, error: String?, reminder: Int?, close: () -> Unit, save: (Long?, Long?, Int?) -> Unit) {
    var expected by rememberSaveable { mutableStateOf(invoice.saved?.expectedCents?.let(::moneyInput).orEmpty()) }
    var actual by rememberSaveable { mutableStateOf(invoice.saved?.actualCents?.let(::moneyInput).orEmpty()) }
    var lead by rememberSaveable { mutableStateOf(reminder?.toString().orEmpty()) }
    val e = parseMoney(expected)
    val a = parseMoney(actual)
    ArcanumSheet(onDismissRequest = close, title = { Text("Corrigir valor da fatura") }, text = {
        SheetMoneyField(expected, { expected = it }, "Valor esperado")
        SheetMoneyField(actual, { actual = it }, "Valor real")
        var details by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { details = !details }) { Text("Mais detalhes") }
        if (details) LeadDaysField(lead, { lead = it }, "Dias de antecedência · opcional")
        Text("O valor real tem prioridade. O total inclui, no mínimo, as compras já lançadas.")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy && (expected.isBlank() || e != null) && (actual.isBlank() || a != null) &&
            (lead.isBlank() || lead.toIntOrNull()?.let { it in 0..30 } == true),
            onClick = { save(e, a, lead.toIntOrNull()) }) { Text("Salvar valores") }
    })
}
