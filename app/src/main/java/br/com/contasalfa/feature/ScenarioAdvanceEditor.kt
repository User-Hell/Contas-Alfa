package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import br.com.contasalfa.finance.ScenarioAdvance
import br.com.contasalfa.finance.ScenarioChange
import br.com.contasalfa.finance.ScenarioReference
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate

@Composable
internal fun ScenarioAdvanceEditor(
    reference: ScenarioReference,
    old: ScenarioChange?,
    taken: Set<String>,
    busy: Boolean,
    onClose: () -> Unit,
    onSave: (ScenarioChange) -> Unit,
) {
    val eligible = reference.cardBills.filter { it.id !in taken && reference.margins[reference.competence(it.due)] != null }
    var selected by rememberSaveable { mutableStateOf(old?.advance?.bill?.id) }
    var dateText by rememberSaveable { mutableStateOf(old?.advance?.date?.toString().orEmpty()) }
    val bill = eligible.firstOrNull { it.id == selected }
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val move = if (bill != null && date != null && date < bill.due) ScenarioAdvance(bill, date).takeIf { it.applies(reference) } else null
    SectionCard {
        Text("Antecipação simulada de fatura", style = MaterialTheme.typography.titleMedium)
        if (eligible.isEmpty()) Text("Sem faturas elegíveis na referência salva.")
        eligible.forEach { item ->
            FilterChip(item.id == selected, { selected = item.id },
                label = { Text("${item.title} · ${item.due.format(transactionDateFormat)} · ${formatMoney(item.cents)}") },
                enabled = !busy)
        }
        if (bill != null) {
            OutlinedTextField(dateText, { dateText = it }, Modifier.fillMaxWidth(), singleLine = true, enabled = !busy,
                label = { Text("Pagar em (AAAA-MM-DD)") })
            if (move == null) Text("Informe uma data anterior ao vencimento em competência com margem conhecida.")
            else if (reference.competence(move.date) == reference.competence(bill.due)) {
                Text("A data muda dentro da mesma competência. A margem mensal permanece igual.")
            } else {
                OverviewLine("Desembolso antecipado", monthLabel(reference.competence(move.date)), formatMoney(bill.cents))
                OverviewLine("Liberado no vencimento", monthLabel(reference.competence(bill.due)), formatMoney(bill.cents))
            }
        }
        Row {
            TextButton(enabled = !busy && move != null, onClick = {
                move?.let { advance ->
                    onSave(ScenarioChange(reference.competence(advance.date), "Antecipação · ${advance.bill.title}", 0,
                        enabled = old?.enabled ?: true, advance = advance))
                }
            }) { Text("Salvar antecipação") }
            TextButton(enabled = !busy, onClick = onClose) { Text("Cancelar") }
        }
    }
}
