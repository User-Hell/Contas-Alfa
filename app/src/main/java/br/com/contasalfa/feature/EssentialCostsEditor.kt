package br.com.contasalfa.feature

import androidx.activity.compose.BackHandler
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.ReserveAccount
import br.com.contasalfa.data.decodeEssentialCosts
import br.com.contasalfa.finance.*

@Composable
internal fun EssentialCostsEditor(account: ReserveAccount, candidates: List<EssentialFixedSource>, period: FinancialMonth, savedCents: Long,
    busy: Boolean, error: String?,
    close: () -> Unit, save: (List<EssentialCost>) -> Unit) {
    val initial = remember(account) {
        account.essentialCosts?.let(::decodeEssentialCosts) ?: account.essentialMonthlyCents
            ?.let { listOf(EssentialCost("Custo essencial informado", it)) }.orEmpty()
    }
    var names by rememberSaveable { mutableStateOf(ArrayList(initial.map { it.name })) }
    var values by rememberSaveable { mutableStateOf(ArrayList(initial.map { moneyInput(it.cents) })) }
    var historyWindow by rememberSaveable { mutableIntStateOf(0) }
    var sourceIds by rememberSaveable { mutableStateOf(ArrayList(initial.map { it.fixedId.orEmpty() })) }
    var lastDates by rememberSaveable { mutableStateOf(ArrayList(initial.map { it.lastDue?.toString().orEmpty() })) }
    val sources = remember(candidates) {
        candidates.associateBy { it.id }
    }
    val costs = names.indices.mapNotNull { index ->
        parseMoney(values[index])?.let {
            EssentialCost(names[index].trim(), it, sourceIds[index].ifBlank { null },
                lastDates[index].takeIf(String::isNotBlank)?.let(java.time.LocalDate::parse))
        }
    }
    val total = if (costs.size == names.size) runCatching {
        essentialMonthlyTotal(costs)
        essentialMonthlyTotal(costs.activeIn(period))
    }.getOrNull() else null
    BackHandler { if (!busy) close() }
    FinanceScreen(title = null, referencePalette = ReferencePalette.RESERVE, footer = {
        Button(enabled = total != null && !busy, onClick = { save(costs) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.background)) {
            Text("Salvar despesas essenciais")
        }
    }) {
        ReserveBar("Despesas essenciais", { if (!busy) close() }, "O custo mensal define a autonomia da reserva. Alterar as despesas não movimenta dinheiro.")
        val active = costs.activeIn(period)
        val tones = listOf(0xFF5CD3A3, 0xFF88AAFF, 0xFFEDCE78, 0xFFCE9DFF, 0xFFFF909D)
        fun tint(i: Int) = androidx.compose.ui.graphics.Color(tones[i % tones.size])
        ProtectionPanel {
            FormLabel(monthLabel(period.competence), ArcanumLineIcons.Calendar)
            AmountLine("Custo essencial mensal", total?.let(::formatMoney) ?: "Em revisão", strong = true)
            if (total != null && total > 0L) {
                Row(Modifier.fillMaxWidth().height(8.dp)) {
                    costs.forEachIndexed { i, cost ->
                        if (cost in active) Surface(Modifier.weight(cost.cents.toFloat()).fillMaxHeight(), color = tint(i)) {}
                    }
                }
                val coverage = reserveCoverageMonths(savedCents, total)
                AmountLine("Autonomia atual", coverage?.setScale(1, java.math.RoundingMode.HALF_UP)
                    ?.toPlainString()?.replace('.', ',')?.plus(" meses") ?: "—")
            }
            AmountLine("Objetivo da reserva", formatMoney(account.targetCents))
        }
        var expanded by rememberSaveable { mutableIntStateOf(-1) }
        var mode by rememberSaveable { mutableIntStateOf(0) }
        FormLabel("Incluir despesa", ArcanumLineIcons.Plus)
        AlfaSegments(listOf("Manual", "Fixos e parcelas", "Média de gastos"), mode, !busy) { mode = it }
        if (mode == 0) {
            FilledTonalButton(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = {
                expanded = names.size
                names = ArrayList(names + "")
                values = ArrayList(values + "")
                sourceIds = ArrayList(sourceIds + "")
                lastDates = ArrayList(lastDates + "")
            }) { Text("Adicionar despesa") }
        }
        val fixed = candidates.filter { it.historyMonths == null && it.lastDue == null }
        val installments = candidates.filter { it.lastDue != null }
        val averages = candidates.filter { it.historyMonths == listOf(3, 6, 12)[historyWindow] }
        val selected = sourceIds.map(::essentialSourceIdentity).toSet()
        val addSource: (EssentialFixedSource) -> Unit = { source ->
            names = ArrayList(names + source.name.take(80))
            values = ArrayList(values + moneyInput(source.monthlyCents))
            sourceIds = ArrayList(sourceIds + source.id)
            lastDates = ArrayList(lastDates + source.lastDue?.toString().orEmpty())
        }
        @Composable fun sourcesList(title: String, entries: List<EssentialFixedSource>) {
            if (entries.isEmpty()) return
            FormLabel(title, ArcanumLineIcons.List)
            entries.forEach { source ->
                val linked = essentialSourceIdentity(source.id) in selected
                Surface(onClick = { addSource(source) }, enabled = !busy && !linked,
                    shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(12.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(if (linked) ArcanumLineIcons.Check else ArcanumLineIcons.Plus,
                            if (linked) "Vinculada" else "Vincular", tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(source.name, style = MaterialTheme.typography.titleSmall)
                            Text(formatMoney(source.monthlyCents) + " por mês", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (mode == 1) {
            if (fixed.isEmpty() && installments.isEmpty()) ReadingNote("Nenhum compromisso disponível para vincular.")
            sourcesList("Contas fixas ativas", fixed)
            if (installments.isNotEmpty()) ReadingNote("Parcelas usam o valor previsto da próxima cobrança até o último vencimento.")
            sourcesList("Compromissos parcelados", installments)
        }
        if (mode == 2) {
            AlfaSegments(listOf("3 meses", "6 meses", "12 meses"), historyWindow, !busy) { historyWindow = it }
            ReadingNote("Considera competências encerradas com movimentação. Fixos e parcelas já vinculados ficam fora da média.")
            if (averages.isEmpty()) ReadingNote("Sem gastos elegíveis nesta janela.")
            sourcesList("Média por categoria", averages)
        }
        FormLabel("Despesas consideradas · ${active.size}", ArcanumLineIcons.List)
        if (names.isEmpty()) ReadingNote("Inclua uma despesa para calcular a autonomia.")
        else FinanceCard(compact = true) {
            names.indices.forEach row@ { index ->
                if (index > 0) HorizontalDivider()
                Surface(onClick = { expanded = if (expanded == index) -1 else index }, enabled = !busy,
                    color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        val name = names[index]
                        val tint = tint(index)
                        val source = sources[sourceIds[index]]
                        val origin = when {
                            lastDates[index].isNotBlank() -> "Parcela"
                            source?.historyMonths != null -> "Categoria"
                            source != null -> "Fixo"
                            sourceIds[index].isNotBlank() -> "Valor salvo"
                            else -> "Manual"
                        }
                        Surface(modifier = Modifier.padding(start = 10.dp),
                            color = tint.copy(alpha = .12f), shape = MaterialTheme.shapes.medium) {
                            Box(Modifier.size(36.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                ReferenceItemGlyph(name, Modifier.size(20.dp), tint)
                            }
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 10.dp)) {
                            Text(name.ifBlank { "Nova despesa" }, style = MaterialTheme.typography.titleSmall)
                            Text(origin, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val valid = name.isNotBlank() && parseMoney(values[index]) != null
                            Text(if (valid) formatMoney(checkNotNull(parseMoney(values[index]))) else "Preenchimento pendente",
                                color = if (valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelLarge)
                        }
                        Text(if (expanded == index) "  ⌃" else "  ›")
                    }
                }
                if (expanded != index && names[index].isNotBlank() && parseMoney(values[index]) != null) return@row
                val sourceId = sourceIds[index]
                val source = sources[sourceId]
                if (sourceId.isNotEmpty()) {
                    val origin = when {
                        lastDates[index].isNotBlank() -> "Parcela até ${java.time.LocalDate.parse(lastDates[index]).format(transactionDateFormat)}"
                        source == null -> "Fonte fora do recorte · último valor salvo"
                        source.historyMonths != null -> "Média de categoria · ${source.observedMonths}/${source.historyMonths} competências com dados"
                        else -> "Equivalente mensal da conta fixa"
                    }
                    OverviewLine(names[index], origin, values[index])
                    if (source != null) {
                        if (source.intervalMonths > 1) Text("${formatMoney(source.occurrenceCents)} a cada ${source.intervalMonths} meses")
                        ContextAction(enabled = !busy, onClick = {
                            names = ArrayList(names).apply { set(index, source.name.take(80)) }
                            values = ArrayList(values).apply { set(index, moneyInput(source.monthlyCents)) }
                            lastDates = ArrayList(lastDates).apply { set(index, source.lastDue?.toString().orEmpty()) }
                        }) { Text("Atualizar pela fonte") }
                    }
                } else {
                    AlfaField(names[index], { value -> names = ArrayList(names).apply { set(index, value.take(80)) } },
                        { Text("Despesa") }, enabled = !busy, singleLine = true)
                }
                SheetMoneyField(values[index], { value -> values = ArrayList(values).apply { set(index, value) } },
                    if (sourceId.isEmpty()) "Valor mensal" else "Valor considerado", !busy)
                if (names[index].isBlank()) ReadingNote("Dê um nome à despesa.", warning = true)
                else if (parseMoney(values[index]) == null) ReadingNote("Informe um valor mensal positivo.", warning = true)
                OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = {
                    expanded = -1
                    names = ArrayList(names).apply { removeAt(index) }
                    values = ArrayList(values).apply { removeAt(index) }
                    sourceIds = ArrayList(sourceIds).apply { removeAt(index) }
                    lastDates = ArrayList(lastDates).apply { removeAt(index) }
                }) { Text("Remover despesa") }
            }
        }
        if (total != null) OverviewLine("Custo na competência", monthLabel(period.competence), formatMoney(total))
        else Text("Preencha o nome e o valor mensal de cada despesa.", color = MaterialTheme.colorScheme.error)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

    }
}
