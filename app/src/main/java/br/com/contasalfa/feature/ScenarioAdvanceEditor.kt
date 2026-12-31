package br.com.contasalfa.feature

import androidx.compose.ui.unit.dp

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
    taken: List<ScenarioAdvance>,
    busy: Boolean,
    onClose: () -> Unit,
    onSave: (ScenarioChange) -> Unit,
) {
    val eligible = reference.cardBills.filter { reference.margins[reference.competence(it.due)] != null }
    var selected by rememberSaveable { mutableStateOf(old?.advance?.bill?.id) }
    var partId by rememberSaveable { mutableStateOf(old?.advance?.partId) }
    var dateText by rememberSaveable { mutableStateOf(old?.advance?.date?.toString().orEmpty()) }
    val bill = eligible.firstOrNull { it.id == selected }
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val move = if (bill != null && date != null && date < bill.due &&
        (partId == null || bill.parts.any { it.id == partId })) ScenarioAdvance(bill, date, partId)
        .takeIf { it.applies(reference) && taken.none(it::conflictsWith) } else null
    SectionCard {
        FormLabel("Antecipação simulada de fatura", br.com.contasalfa.app.ArcanumLineIcons.Calendar)
        if (eligible.isEmpty()) ArcanumEmptyMessage("Sem faturas elegíveis na referência salva.")
        eligible.forEach { item ->
            FilterChip(item.id == selected, { selected = item.id; partId = null },
                label = { Text("${item.title} · ${item.due.format(transactionDateFormat)} · ${formatMoney(item.cents)}") },
                enabled = !busy)
        }
        if (bill != null) {
            val existing = taken.filter { it.bill.id == bill.id }
            if (bill.parts.isNotEmpty()) {
                FilterChip(partId == null, { partId = null }, { Text("Saldo integral da fatura") }, enabled = !busy && existing.isEmpty())
                bill.parts.forEach { part ->
                    FilterChip(partId == part.id, { partId = part.id },
                        { Text("${part.title} · ${formatMoney(part.cents)}") },
                        enabled = !busy && existing.none { it.partId == null || it.partId == part.id })
                }
            }
            OutlinedTextField(dateText, { dateText = it }, Modifier.fillMaxWidth(), singleLine = true, enabled = !busy,
                label = { Text("Pagar em (AAAA-MM-DD)") })
            if (move == null) ReadingNote("Escolha um valor ainda não antecipado e uma data anterior ao vencimento em competência com margem conhecida.")
            else if (reference.competence(move.date) == reference.competence(bill.due)) {
                ReadingNote("A data muda dentro da mesma competência. A margem mensal permanece igual.")
            } else {
                OverviewLine("Desembolso antecipado", monthLabel(reference.competence(move.date)), formatMoney(move.cents))
                OverviewLine("Liberado no vencimento", monthLabel(reference.competence(bill.due)), formatMoney(move.cents))
            }
        }
        androidx.compose.foundation.layout.Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            SheetButton(enabled = !busy && move != null, onClick = {
                move?.let { advance ->
                    onSave(ScenarioChange(reference.competence(advance.date), "Antecipação · ${advance.sourceTitle}", 0,
                        enabled = old?.enabled ?: true, advance = advance))
                }
            }) { Text("Salvar antecipação") }
            ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = onClose) { Text("Cancelar") }
        }
    }
}
