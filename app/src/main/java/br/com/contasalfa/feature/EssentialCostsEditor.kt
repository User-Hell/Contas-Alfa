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
internal fun EssentialCostsEditor(account: ReserveAccount, candidates: List<br.com.contasalfa.data.FixedCommitment>, busy: Boolean, error: String?,
    close: () -> Unit, save: (List<EssentialCost>) -> Unit) {
    val initial = remember(account) {
        account.essentialCosts?.let(::decodeEssentialCosts) ?: account.essentialMonthlyCents
            ?.let { listOf(EssentialCost("Custo essencial informado", it)) }.orEmpty()
    }
    var names by rememberSaveable { mutableStateOf(ArrayList(initial.map { it.name })) }
    var values by rememberSaveable { mutableStateOf(ArrayList(initial.map { moneyInput(it.cents) })) }
    var sourceIds by rememberSaveable { mutableStateOf(ArrayList(initial.map { it.fixedId.orEmpty() })) }
    val sources = remember(candidates) {
        candidates.filter { !it.income && it.recurring && it.installment == null && it.plannedCents in 1..MAX_AMOUNT_CENTS }
            .distinctBy { it.id }.associateBy { it.id }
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
                    OverviewLine(names[index], if (source == null) "Fonte fora do recorte · último valor salvo" else "Conta fixa vinculada", values[index])
                    if (source != null) TextButton(enabled = !busy, onClick = {
                        names = ArrayList(names).apply { set(index, source.name.take(80)) }
                        values = ArrayList(values).apply { set(index, moneyInput(source.plannedCents)) }
                    }) { Text("Atualizar pela fonte") }
                } else {
                AlfaField(names[index], { value -> names = ArrayList(names).apply { set(index, value.take(80)) } },
                    { Text("Despesa") }, enabled = !busy, singleLine = true)
                SheetMoneyField(values[index], { value -> values = ArrayList(values).apply { set(index, value) } },
                    "Valor mensal", !busy)
                }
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
        if (sources.isNotEmpty()) {
            Text("Contas fixas desta competência", style = MaterialTheme.typography.titleMedium)
            sources.values.forEach { source ->
                TextButton(enabled = !busy && source.id !in sourceIds, onClick = {
                    names = ArrayList(names + source.name.take(80))
                    values = ArrayList(values + moneyInput(source.plannedCents))
                    sourceIds = ArrayList(sourceIds + source.id)
                }) { Text("Vincular ${source.name} · ${formatMoney(source.plannedCents)}") }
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
