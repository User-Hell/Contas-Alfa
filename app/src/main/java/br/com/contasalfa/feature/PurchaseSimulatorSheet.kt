package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.data.PurchaseConversion
import br.com.contasalfa.data.PurchaseSimulationDraft
import br.com.contasalfa.data.SavedPurchaseSimulation
import br.com.contasalfa.data.ShoppingItem
import br.com.contasalfa.data.ShoppingRepository
import br.com.contasalfa.finance.PurchasePayment
import br.com.contasalfa.finance.PurchaseQuote
import br.com.contasalfa.finance.PurchaseTerms
import br.com.contasalfa.finance.ShoppingProjection
import br.com.contasalfa.finance.formatBalance
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import br.com.contasalfa.finance.projectPurchase
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class PurchaseMode(val title: String) {
    CASH("À vista"), NO_INTEREST("Sem juros"), PRICE("Price"),
    SURCHARGE("Acréscimo total"), MANUAL_PARTS("Parcelas manuais"), MANUAL_TOTAL("Total manual"),
}

@Composable
internal fun PurchaseSimulatorSheet(
    repository: ShoppingRepository,
    item: ShoppingItem,
    projection: ShoppingProjection?,
    close: () -> Unit,
) {
    val simulations by remember(repository, item.id) { repository.observeSimulations(item.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var compareIds by rememberSaveable { mutableStateOf(longArrayOf()) }
    var conversionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var paidToday by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun act(onSuccess: () -> Unit, operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                operation()
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Não foi possível concluir a operação. Confira os dados da simulação."
            } finally {
                busy = false
            }
        }
    }

    val canConvert = item.expenseId == null && simulations.none { it.convertedOn != null }
    val conversion = simulations.find { it.id == conversionId }
    val deletion = simulations.find { it.id == deletionId }
    val editing = simulations.find { it.id == editId }
    when {
        conversion != null -> {
            val quote = conversion.draft.quote
            val initial = quote.initialPayment
            val today = br.com.contasalfa.DemoEnvironment.today()
            ArcanumSheet(
                onDismissRequest = { if (!busy) conversionId = null },
                title = { Text("Confirmar compra real") },
                text = {
                    MovementPanel(item.name, ArcanumLineIcons.Cart, listOf(
                        "Condição" to conversion.draft.label,
                        if (quote.installments.isEmpty()) "Pagamento" to "À vista"
                        else "Parcelas" to quote.installments.size.toString()
                    ), "Total" to formatMoney(quote.totalCents))
                    if (initial != null && initial.month == YearMonth.from(today)) {
                        Row(Modifier.fillMaxWidth().toggleable(paidToday, enabled = !busy, role = Role.Checkbox) { paidToday = it }
                            .heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Checkbox(paidToday, null, enabled = !busy)
                            Text("Já paguei ${formatMoney(initial.cents)} hoje")
                        }
                    } else if (initial != null) {
                        AmountLine("Pagamento em aberto", formatMoney(initial.cents), monthLabel(initial.month))
                    }
                    ReadingNote("Os pagamentos ainda em aberto entram no planejamento nas datas previstas.")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                },
                confirmButton = {
                    SheetButton(enabled = !busy, onClick = {
                        act({ conversionId = null }) {
                            repository.convertSimulation(item.id, conversion.id, PurchaseConversion(today, today.takeIf { paidToday }))
                        }
                    }) { Text("Confirmar e registrar") }
                },
                dismissButton = { ContextAction(enabled = !busy, onClick = { conversionId = null }) { Text("Voltar") } },
            )
        }
        deletion != null -> ArcanumSheet(
            onDismissRequest = { if (!busy) deletionId = null },
            title = { Text("Excluir simulação?") },
            text = {
                AmountLine(deletion.draft.label, formatMoney(deletion.draft.quote.totalCents), item.name, strong = true)
                ReadingNote("Apenas esta condição será excluída. O produto continua na lista.", warning = true)
                error?.let { ReadingNote(it, warning = true) }
            },
            confirmButton = {
                SheetButton(enabled = !busy, destructive = true, onClick = {
                    act({ deletionId = null }) { check(repository.deleteSimulation(item.id, deletion.id)) }
                }) { Text("Excluir") }
            },
            dismissButton = { ContextAction(enabled = !busy, onClick = { deletionId = null }) { Text("Voltar") } },
        )
        editId == 0L || editing != null -> key(editId) {
            PurchaseSimulationEditor(item, editing, projection, error, busy, { if (!busy) editId = null }) { draft ->
                act({ editId = null }) { repository.saveSimulation(item.id, draft, editing?.id ?: 0L) }
            }
        }
        else -> ArcanumSheet(
            onDismissRequest = { if (!busy) close() },
            title = { Text("Simular compra") },
            text = {
                AmountLine(item.name, item.price?.let(::formatMoney) ?: "Sem preço", "Preço de referência", strong = true)
                if (simulations.isEmpty()) ReadingNote("Compare condições de pagamento antes de registrar uma compra.")
                simulations.forEach { saved ->
                    val selected = saved.id in compareIds
                    FinanceCard {
                        val quote = saved.draft.quote
                        val plan = when (val count = quote.installments.size) {
                            0 -> "À vista"
                            1 -> "1 parcela"
                            else -> "$count parcelas"
                        }
                        AmountLine(saved.draft.label, formatMoney(quote.totalCents),
                            "$plan · ${monthLabel(saved.draft.firstMonth)}", strong = true)
                        if (quote.additionalCostCents != 0L)
                            AmountLine("Diferença à vista", formatMoney(quote.additionalCostCents))
                        FilterChip(selected, {
                            compareIds = if (selected) compareIds.filterNot { it == saved.id }.toLongArray()
                            else compareIds + saved.id
                        }, { Text("Comparar") }, modifier = Modifier.heightIn(min = 48.dp))
                        if (saved.convertedOn == null) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ContextAction(modifier = Modifier.weight(1f), enabled = !busy, onClick = { error = null; editId = saved.id }) { Text("Editar") }
                                ContextAction(modifier = Modifier.weight(1f), enabled = !busy, onClick = { error = null; deletionId = saved.id }) {
                                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (canConvert) ArcanumActionRow("Registrar compra", {
                                error = null
                                paidToday = false
                                conversionId = saved.id
                            }, enabled = !busy)
                        } else StatusMark("Compra registrada")
                    }
                }
                simulations.filter { it.id in compareIds }.forEach { saved ->
                    FinanceCard {
                        Text(saved.draft.label, style = MaterialTheme.typography.titleMedium)
                        PurchaseQuoteDetails(saved.draft.quote, projection)
                    }
                }
            },
            confirmButton = { SheetButton(onClick = { error = null; editId = 0 }) { Text("Nova condição") } },
            dismissButton = { ContextAction(onClick = close) { Text("Fechar") } },
        )
    }
}

@Composable
private fun PurchaseSimulationEditor(
    item: ShoppingItem,
    saved: SavedPurchaseSimulation?,
    projection: ShoppingProjection?,
    error: String?,
    busy: Boolean,
    back: () -> Unit,
    save: (PurchaseSimulationDraft) -> Unit,
) {
    val previous = saved?.draft
    val oldTerms = previous?.terms
    var label by rememberSaveable { mutableStateOf(previous?.label ?: "Nova condição") }
    var description by rememberSaveable { mutableStateOf(previous?.description ?: item.name) }
    var category by rememberSaveable { mutableStateOf(previous?.category ?: item.category) }
    var price by rememberSaveable { mutableStateOf((previous?.cashPriceCents ?: item.price)?.let(::formatBalance).orEmpty()) }
    var first by rememberSaveable { mutableStateOf((previous?.firstMonth ?: br.com.contasalfa.DemoEnvironment.month()).toString()) }
    var entry by rememberSaveable { mutableStateOf(previous?.downPayment?.cents?.let(::formatBalance).orEmpty()) }
    var entryMonth by rememberSaveable { mutableStateOf((previous?.downPayment?.month ?: br.com.contasalfa.DemoEnvironment.month()).toString()) }
    var mode by rememberSaveable { mutableStateOf(when (oldTerms) {
        null, PurchaseTerms.Cash -> PurchaseMode.CASH
        is PurchaseTerms.NoInterest -> PurchaseMode.NO_INTEREST
        is PurchaseTerms.Price -> PurchaseMode.PRICE
        is PurchaseTerms.Surcharge -> PurchaseMode.SURCHARGE
        is PurchaseTerms.ManualInstallments -> PurchaseMode.MANUAL_PARTS
        is PurchaseTerms.ManualTotal -> PurchaseMode.MANUAL_TOTAL
    }) }
    var count by rememberSaveable { mutableStateOf(when (oldTerms) {
        is PurchaseTerms.NoInterest -> oldTerms.count.toString()
        is PurchaseTerms.Price -> oldTerms.count.toString()
        is PurchaseTerms.Surcharge -> oldTerms.count.toString()
        is PurchaseTerms.ManualTotal -> oldTerms.count.toString()
        else -> "2"
    }) }
    var extra by rememberSaveable { mutableStateOf(when (oldTerms) {
        is PurchaseTerms.Price -> oldTerms.monthlyPercent.toPlainString()
        is PurchaseTerms.Surcharge -> oldTerms.totalPercent.toPlainString()
        is PurchaseTerms.ManualTotal -> formatBalance(oldTerms.financedTotalCents)
        is PurchaseTerms.ManualInstallments -> oldTerms.cents.joinToString("\n", transform = ::formatBalance)
        else -> ""
    }) }
    val draft = remember(label, description, category, price, first, entry, entryMonth, mode, count, extra) {
        runCatching {
            val number = count.toIntOrNull() ?: 0
            val terms = when (mode) {
                PurchaseMode.CASH -> PurchaseTerms.Cash
                PurchaseMode.NO_INTEREST -> PurchaseTerms.NoInterest(number)
                PurchaseMode.PRICE -> PurchaseTerms.Price(number, extra.trim().replace(',', '.').toBigDecimal())
                PurchaseMode.SURCHARGE -> PurchaseTerms.Surcharge(number, extra.trim().replace(',', '.').toBigDecimal())
                PurchaseMode.MANUAL_PARTS -> PurchaseTerms.ManualInstallments(extra.lineSequence().filter { it.isNotBlank() }
                    .map { requireNotNull(parseMoney(it)) }.toList())
                PurchaseMode.MANUAL_TOTAL -> PurchaseTerms.ManualTotal(number, requireNotNull(parseMoney(extra)))
            }
            val payment = if (mode == PurchaseMode.CASH || entry.isBlank()) null
                else PurchasePayment(YearMonth.parse(entryMonth), requireNotNull(parseMoney(entry)))
            PurchaseSimulationDraft(label.trim(), description.trim(), category.trim(), requireNotNull(parseMoney(price)),
                YearMonth.parse(first), terms, payment).also { it.quote }
        }.getOrNull()
    }

    ArcanumSheet(
        onDismissRequest = back,
        title = { Text("Condição de pagamento") },
        text = {
            FormLabel("Identificação", ArcanumLineIcons.Edit)
            SimulationField(label, { label = it }, "Nome da condição")
            SimulationField(description, { description = it }, "Descrição do lançamento")
            SimulationField(category, { category = it }, "Categoria do lançamento")
            SheetMoneyField(price, { price = it }, "Preço à vista", !busy)
            FormLabel("Modalidade", ArcanumLineIcons.Card)
            val alternatives = rememberSaveable { ArrayList(List(PurchaseMode.entries.size) { "" }) }
            AlfaSegments(PurchaseMode.entries.map { it.title }, mode.ordinal, enabled = !busy) { next ->
                if (next != mode.ordinal) {
                    alternatives[mode.ordinal] = extra
                    mode = PurchaseMode.entries[next]
                    extra = alternatives[next]
                }
            }
            FormLabel("Calendário", ArcanumLineIcons.Calendar)
            SimulationField(first, { first = it }, if (mode == PurchaseMode.CASH) "Mês do pagamento · AAAA-MM"
                else "Primeira parcela · AAAA-MM")
            if (mode != PurchaseMode.CASH) {
                SheetMoneyField(entry, { entry = it }, "Entrada · opcional", !busy)
                if (entry.isNotBlank()) SimulationField(entryMonth, { entryMonth = it }, "Mês da entrada · AAAA-MM")
                if (mode != PurchaseMode.MANUAL_PARTS) LeadDaysField(count, { count = it }, "Número de parcelas · 1 a 60")
            }
            when (mode) {
                PurchaseMode.PRICE -> SimulationField(extra, { extra = it }, "Taxa mensal (%)")
                PurchaseMode.SURCHARGE -> SimulationField(extra, { extra = it }, "Acréscimo total (%)")
                PurchaseMode.MANUAL_TOTAL -> SheetMoneyField(extra, { extra = it }, "Total das parcelas", !busy)
                PurchaseMode.MANUAL_PARTS -> AlfaField(extra, { extra = it }, label = { Text("Valor de uma parcela por linha") },
                    modifier = Modifier.fillMaxWidth())
                else -> Unit
            }
            if (draft == null) {
                val reason = when {
                    label.isBlank() -> "Informe o nome da condição."
                    description.isBlank() -> "Informe a descrição do lançamento."
                    parseMoney(price) == null -> "Confira o preço à vista."
                    runCatching { YearMonth.parse(first) }.isFailure -> "Use AAAA-MM no mês do primeiro pagamento."
                    mode != PurchaseMode.CASH && entry.isNotBlank() && runCatching { YearMonth.parse(entryMonth) }.isFailure ->
                        "Use AAAA-MM no mês da entrada."
                    mode != PurchaseMode.CASH && mode != PurchaseMode.MANUAL_PARTS && (count.toIntOrNull() ?: 0) !in 1..60 ->
                        "Informe de 1 a 60 parcelas."
                    else -> "Confira os valores da entrada e da modalidade selecionada."
                }
                ReadingNote(reason, warning = true)
            } else PurchaseQuoteDetails(draft.quote, projection)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        },
        confirmButton = {
            SheetButton(enabled = !busy && label.isNotBlank() && description.isNotBlank() && draft != null,
                onClick = { draft?.let(save) }) { Text("Salvar condição") }
        },
        dismissButton = { ContextAction(enabled = !busy, onClick = back) { Text("Voltar") } },
    )
}

@Composable
private fun SimulationField(value: String, update: (String) -> Unit, name: String) {
    AlfaField(value, update, label = { Text(name) }, singleLine = true, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun PurchaseQuoteDetails(quote: PurchaseQuote, projection: ShoppingProjection?) {
    val impact = projection?.impact(quote) ?: projectPurchase(quote, emptyMap())
    FormLabel("Resumo da condição", ArcanumLineIcons.Cart)
    OverviewLine("Valor financiado", "", formatMoney(quote.principalCents))
    quote.initialPayment?.let { OverviewLine("Pagamento inicial", monthLabel(it.month), formatMoney(it.cents)) }
    OverviewLine("Total", "", formatMoney(quote.totalCents), total = true)
    if (quote.interestCents > 0) OverviewLine("Juros calculados", "", formatMoney(quote.interestCents))
    if (quote.adjustmentCents != 0L) OverviewLine(
        if (quote.adjustmentCents < 0) "Desconto" else "Acréscimo informado", "", formatMoney(kotlin.math.abs(quote.adjustmentCents)),
    )
    OverviewLine("Diferença sobre o preço à vista", "", formatMoney(quote.additionalCostCents))
    ReadingNote(when {
        impact.any { it.freeMarginAfterCents?.let { margin -> margin < 0 } == true } ->
            "A compra deixa a margem negativa em pelo menos um mês."
        impact.any { it.freeMarginAfterCents == null } ->
            "Falta planejamento em algum mês para dizer se essa compra cabe."
        else -> "Essa condição cabe na margem dos meses simulados."
    }, warning = impact.any { (it.freeMarginAfterCents ?: 0L) < 0 })
    var showSchedule by rememberSaveable { mutableStateOf(false) }
    if (quote.installments.isNotEmpty()) {
        DetailSwitch(showSchedule, true, "Parcelas (${quote.installments.size})", opened = "Ocultar parcelas") {
            showSchedule = !showSchedule
        }
        if (showSchedule) quote.installments.forEachIndexed { index, payment ->
            OverviewLine("Parcela ${index + 1}", monthLabel(payment.month), formatMoney(payment.cents))
        }
    }
    FormLabel("Impacto mensal", ArcanumLineIcons.Chart)
    impact.forEach { month ->
        val before = month.freeMarginBeforeCents
        val after = month.freeMarginAfterCents
        OverviewLine(monthLabel(month.month), if (before == null || after == null) "Sem planejamento suficiente"
            else "Margem ${formatMoney(before)} → ${formatMoney(after)}", formatMoney(month.costCents))
    }

}
