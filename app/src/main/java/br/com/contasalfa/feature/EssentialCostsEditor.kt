package br.com.contasalfa.feature

import androidx.activity.compose.BackHandler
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
        ArcanumInternalHeader("Despesas Essenciais", { if (!busy) close() })
        ReserveBar("Despesas essenciais", { if (!busy) close() }, "Inclua os gastos necessários para calcular o custo mensal da sua proteção.")
        ProtectionPanel {
            Text("CUSTO ESSENCIAL MENSAL", style = MaterialTheme.typography.labelMedium)
            Text(total?.let(::formatMoney) ?: "—", style = MaterialTheme.typography.headlineLarge)
            if (total != null && total > 0L) {
                Row(Modifier.fillMaxWidth().height(9.dp)) {
                    costs.activeIn(period).filter { it.cents > 0 }.forEachIndexed { i, cost ->
                        Surface(Modifier.weight(cost.cents.toFloat()).fillMaxHeight(),
                            color = androidx.compose.ui.graphics.Color(listOf(0xFF5CD3A3, 0xFF88AAFF, 0xFFEDCE78, 0xFFCE9DFF, 0xFFFF909D)[i % 5])) {}
                    }
                }
                Text("${costs.activeIn(period).size} despesas consideradas", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Reserva necessária", style = MaterialTheme.typography.labelSmall)
                        Text(formatMoney(account.targetCents), style = MaterialTheme.typography.titleMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Autonomia atual", style = MaterialTheme.typography.labelSmall)
                        val coverage = reserveCoverageMonths(savedCents, total)
                        Text(coverage?.setScale(1, java.math.RoundingMode.HALF_UP)?.toPlainString()?.replace('.', ',')?.plus("m") ?: "—",
                            style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else Text(monthLabel(period.competence), style = MaterialTheme.typography.bodySmall)
        }
        var expanded by rememberSaveable { mutableIntStateOf(-1) }
        var sourcesVisible by rememberSaveable { mutableStateOf(false) }
        var averagesVisible by rememberSaveable { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(onClick = { sourcesVisible = !sourcesVisible }, modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.padding(14.dp)) {
                    Text("Personalizado", style = MaterialTheme.typography.titleSmall)
                    Text("Fixos e parcelas", style = MaterialTheme.typography.bodySmall)
                }
            }
            Surface(onClick = { averagesVisible = !averagesVisible }, modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(14.dp)) {
                    Text("Média de gastos", style = MaterialTheme.typography.titleSmall)
                    Text("Por categoria", style = MaterialTheme.typography.bodySmall)
                }
            }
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
        if (sourcesVisible) {
            if (fixed.isEmpty() && installments.isEmpty()) Text("Nenhum compromisso disponível para vincular.")
        if (fixed.isNotEmpty()) {
            Text("Contas fixas ativas", style = MaterialTheme.typography.titleMedium)
            fixed.forEach { source ->
                ContextAction(enabled = !busy && essentialSourceIdentity(source.id) !in selected, onClick = { addSource(source) }) {
                    Text("Vincular ${source.name} · ${formatMoney(source.monthlyCents)}")
                }
            }
        }
        if (installments.isNotEmpty()) {
            Text("Compromissos parcelados", style = MaterialTheme.typography.titleMedium)
            ReadingNote("A referência usa o valor previsto da próxima competência com cobrança e termina no último vencimento.")
            installments.forEach { source ->
                ContextAction(enabled = !busy && essentialSourceIdentity(source.id) !in selected, onClick = { addSource(source) }) {
                    Text("${source.name} · ${formatMoney(source.monthlyCents)}")
                }
            }
        }
        }
        if (averagesVisible) {
        Text("Média de gastos por categoria", style = MaterialTheme.typography.titleMedium)
        AlfaSegments(listOf("3 meses", "6 meses", "12 meses"), historyWindow, !busy) { historyWindow = it }
        ReadingNote("Considera competências encerradas com movimentação. Fixos e parcelas já vinculados ficam fora da média.")
        if (averages.isEmpty()) Text("Sem gastos elegíveis nesta janela.")
        averages.forEach { source ->
            ContextAction(enabled = !busy && essentialSourceIdentity(source.id) !in selected, onClick = { addSource(source) }) {
                Text("${source.name} · ${formatMoney(source.monthlyCents)}")
            }
        }
        }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Despesas consideradas", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(costs.activeIn(period).size.toString(), Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        FilledTonalButton(enabled = !busy, onClick = {
            expanded = names.size
            names = ArrayList(names + "")
            values = ArrayList(values + "")
            sourceIds = ArrayList(sourceIds + "")
            lastDates = ArrayList(lastDates + "")
        }) { Text("+ Adicionar") }
        }
        FinanceCard(compact = true) {
            names.indices.forEach row@ { index ->
                if (index > 0) HorizontalDivider()
                Surface(onClick = { expanded = if (expanded == index) -1 else index }, enabled = !busy,
                    color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
                            color = if (parseMoney(values[index]) != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) {
                            Box(Modifier.size(20.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                Text(if (parseMoney(values[index]) != null) "✓" else "!", color = MaterialTheme.colorScheme.background)
                            }
                        }
                        val name = names[index]
                        val tint = androidx.compose.ui.graphics.Color(listOf(0xFF5CD3A3, 0xFF88AAFF, 0xFFEDCE78, 0xFFCE9DFF, 0xFFFF909D)[index % 5])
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
                        }
                        Text(parseMoney(values[index])?.let(::formatMoney) ?: "—", style = MaterialTheme.typography.labelMedium)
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
                ContextAction(enabled = !busy, onClick = {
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
