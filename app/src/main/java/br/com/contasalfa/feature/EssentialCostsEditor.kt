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
internal fun EssentialCostsEditor(account: ReserveAccount, candidates: List<EssentialFixedSource>, busy: Boolean, error: String?,
    close: () -> Unit, save: (List<EssentialCost>) -> Unit) {
    val initial = remember(account) {
        account.essentialCosts?.let(::decodeEssentialCosts) ?: account.essentialMonthlyCents
            ?.let { listOf(EssentialCost("Custo essencial informado", it)) }.orEmpty()
    }
    var names by rememberSaveable { mutableStateOf(ArrayList(initial.map { it.name })) }
    var values by rememberSaveable { mutableStateOf(ArrayList(initial.map { moneyInput(it.cents) })) }
    var historyWindow by rememberSaveable { mutableIntStateOf(0) }
    var sourceIds by rememberSaveable { mutableStateOf(ArrayList(initial.map { it.fixedId.orEmpty() })) }
    val sources = remember(candidates) {
        candidates.associateBy { it.id }
    }
    val costs = names.indices.mapNotNull { index ->
        parseMoney(values[index])?.let { EssentialCost(names[index].trim(), it, sourceIds[index].ifBlank { null }) }
    }
    val total = if (costs.size == names.size) runCatching { essentialMonthlyTotal(costs) }.getOrNull() else null
    BackHandler { if (!busy) close() }
    FinanceScreen(title = "Despesas essenciais") {
        TextButton(onClick = close, enabled = !busy) { Text("‹ Voltar") }
        names.indices.forEach { index ->
            FinanceCard {
                val sourceId = sourceIds[index]
                val source = sources[sourceId]
                if (sourceId.isNotEmpty()) {
                    val origin = when {
                        source == null -> "Fonte fora do recorte · último valor salvo"
                        source.historyMonths != null -> "Média de categoria · ${source.observedMonths}/${source.historyMonths} competências com dados"
                        else -> "Equivalente mensal da conta fixa"
                    }
                    OverviewLine(names[index], origin, values[index])
                    if (source != null) {
                    if (source.intervalMonths > 1) Text("${formatMoney(source.occurrenceCents)} a cada ${source.intervalMonths} meses")
                    TextButton(enabled = !busy, onClick = {
                        names = ArrayList(names).apply { set(index, source.name.take(80)) }
                        values = ArrayList(values).apply { set(index, moneyInput(source.monthlyCents)) }
                    }) { Text("Atualizar pela fonte") }
                    }
                } else {
                    AlfaField(names[index], { value -> names = ArrayList(names).apply { set(index, value.take(80)) } },
                        { Text("Despesa") }, enabled = !busy, singleLine = true)
                }
                SheetMoneyField(values[index], { value -> values = ArrayList(values).apply { set(index, value) } },
                    if (sourceId.isEmpty()) "Valor mensal" else "Valor considerado", !busy)
                TextButton(enabled = !busy, onClick = {
                    names = ArrayList(names).apply { removeAt(index) }
                    values = ArrayList(values).apply { removeAt(index) }
                    sourceIds = ArrayList(sourceIds).apply { removeAt(index) }
                }) { Text("Remover despesa") }
            }
        }
        TextButton(enabled = !busy, onClick = {
            names = ArrayList(names + "")
            values = ArrayList(values + "")
            sourceIds = ArrayList(sourceIds + "")
        }) { Text("Adicionar despesa") }
        val fixed = candidates.filter { it.historyMonths == null }
        val averages = candidates.filter { it.historyMonths == listOf(3, 6, 12)[historyWindow] }
        val selected = sourceIds.map(::essentialSourceIdentity).toSet()
        val addSource: (EssentialFixedSource) -> Unit = { source ->
            names = ArrayList(names + source.name.take(80))
            values = ArrayList(values + moneyInput(source.monthlyCents))
            sourceIds = ArrayList(sourceIds + source.id)
        }
        if (fixed.isNotEmpty()) {
            Text("Contas fixas ativas", style = MaterialTheme.typography.titleMedium)
            fixed.forEach { source ->
                TextButton(enabled = !busy && essentialSourceIdentity(source.id) !in selected, onClick = { addSource(source) }) {
                    Text("Vincular ${source.name} · ${formatMoney(source.monthlyCents)}")
                }
            }
        }
        Text("Média de gastos por categoria", style = MaterialTheme.typography.titleMedium)
        AlfaSegments(listOf("3 meses", "6 meses", "12 meses"), historyWindow, !busy) { historyWindow = it }
        Text("Considera competências encerradas com movimentação. Fixos e parcelas já vinculados ficam fora da média.")
        if (averages.isEmpty()) Text("Sem gastos elegíveis nesta janela.")
        averages.forEach { source ->
            TextButton(enabled = !busy && essentialSourceIdentity(source.id) !in selected, onClick = { addSource(source) }) {
                Text("${source.name} · ${formatMoney(source.monthlyCents)}")
            }
        }
        if (total != null) OverviewLine("Total mensal", "", formatMoney(total))
        else Text("Preencha o nome e o valor mensal de cada despesa.", color = MaterialTheme.colorScheme.error)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(enabled = total != null && !busy, onClick = { save(costs) }, modifier = Modifier.fillMaxWidth()) {
            Text("Salvar despesas essenciais")
        }
    }
}
