package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.data.ScenarioStore
import br.com.contasalfa.finance.*
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun GeneralSimulatorScreen(store: ScenarioStore, projection: ShoppingProjection?) {
    val scenarios by store.scenarios.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var monthIndex by rememberSaveable { mutableIntStateOf(0) }
    var expense by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var action by rememberSaveable { mutableStateOf<String?>(null) }
    var renamed by rememberSaveable { mutableStateOf("") }
    val active = scenarios.find { it.id == selected }
    fun reference() = projection?.let {
        ScenarioReference(LocalDate.now().toEpochDay(), it.months(12).associate { month -> month.month to month.freeMarginCents })
    }
    fun persist(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = false
        scope.launch {
            try { action() }
            catch (failure: CancellationException) { throw failure }
            catch (_: Exception) { error = true }
            finally { busy = false }
        }
    }
    FinanceScreen(title = "Simulador financeiro") {
        if (active == null) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nome do cenário") }, singleLine = true)
            TextButton(enabled = !busy && name.isNotBlank() && projection != null, onClick = {
                val scenario = FinancialScenario(UUID.randomUUID().toString(), name.trim(), checkNotNull(reference()))
                persist { store.save(scenario); selected = scenario.id; name = "" }
            }) { Text("Criar cenário") }
            scenarios.forEach { scenario ->
                SectionCard {
                    Text(scenario.name, style = MaterialTheme.typography.titleMedium)
                    Text("${scenario.changes.size} hipóteses · Base de ${LocalDate.ofEpochDay(scenario.reference.capturedEpochDay).format(transactionDateFormat)}",
                        style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { selected = scenario.id; monthIndex = 0 }) { Text("Abrir") }
                        TextButton(enabled = !busy, onClick = {
                            val copy = scenario.copy(id = UUID.randomUUID().toString(), name = "${scenario.name} (cópia)")
                            persist { store.save(copy); selected = copy.id; monthIndex = 0 }
                        }) { Text("Duplicar") }
                    }
                }
            }
        } else {
            SectionCard {
                Text(active.name, style = MaterialTheme.typography.headlineSmall)
                Text("Referência: ${LocalDate.ofEpochDay(active.reference.capturedEpochDay).format(transactionDateFormat)}",
                    style = MaterialTheme.typography.labelMedium)
                Text("As hipóteses são salvas apenas neste cenário.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { selected = null }) { Text("Meus cenários") }
                TextButton(enabled = !busy && projection != null, onClick = {
                    reference()?.let { fresh -> persist { store.save(active.copy(reference = fresh)) } }
                }) { Text("Atualizar referência") }
            }
            Row {
                TextButton(enabled = !busy, onClick = { renamed = active.name; action = "rename" }) { Text("Renomear cenário") }
                TextButton(enabled = !busy, onClick = { action = "delete" }) { Text("Excluir cenário") }
            }
            if (action != null) {
                val deleting = action == "delete"
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { if (!busy) action = null },
                    title = { Text(if (deleting) "Excluir cenário?" else "Renomear cenário") },
                    text = {
                        if (deleting) Text(active.name)
                        else OutlinedTextField(renamed, { renamed = it }, label = { Text("Nome do cenário") }, singleLine = true)
                    },
                    confirmButton = {
                        TextButton(enabled = !busy && (deleting || renamed.isNotBlank()), onClick = {
                            val newName = renamed.trim()
                            persist {
                                if (deleting) { store.delete(active.id); selected = null }
                                else store.save(active.copy(name = newName))
                                action = null
                            }
                        }) { Text(if (deleting) "Excluir" else "Salvar nome") }
                    },
                    dismissButton = { TextButton(enabled = !busy, onClick = { action = null }) { Text("Cancelar") } },
                )
            }
            val months = active.months()
            val chosen = months.getOrNull(monthIndex)
            if (chosen != null) {
                Row {
                    TextButton(enabled = monthIndex > 0, onClick = { monthIndex-- }) { Text("Anterior") }
                    Text(chosen.month.toString())
                    TextButton(enabled = monthIndex < months.lastIndex, onClick = { monthIndex++ }) { Text("Próximo") }
                }
                OutlinedTextField(description, { description = it }, label = { Text("Hipótese") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Valor") }, singleLine = true)
                TextButton(onClick = { expense = !expense }) { Text(if (expense) "Reduz a margem" else "Aumenta a margem") }
                val cents = parseMoney(amount)?.takeIf { it > 0 }
                TextButton(enabled = !busy && cents != null, onClick = {
                    val value = checkNotNull(cents)
                    val change = ScenarioChange(chosen.month, description.ifBlank { if (expense) "Despesa" else "Entrada" },
                        if (expense) -value else value)
                    persist { store.save(active.copy(changes = active.changes + change)); amount = ""; description = "" }
                }) { Text("Adicionar hipótese") }
            }
            SectionCard {
                Text("Impacto mensal", style = MaterialTheme.typography.titleMedium)
                months.forEach { month ->
                    OverviewLine(monthLabel(month.month),
                        "Original: ${month.originalCents?.let(::formatMoney) ?: "Sem referência"}",
                        month.simulatedCents?.let(::formatMoney) ?: "Sem referência")
                }
            }
            active.changes.forEachIndexed { index, item ->
                TextButton(enabled = !busy, onClick = {
                    persist { store.save(active.copy(changes = active.changes.filterIndexed { i, _ -> i != index })) }
                }) { Text("Remover ${item.description} · ${formatMoney(item.deltaCents)}") }
            }
        }
        if (error) Text("Não foi possível salvar o cenário.")
    }
}
