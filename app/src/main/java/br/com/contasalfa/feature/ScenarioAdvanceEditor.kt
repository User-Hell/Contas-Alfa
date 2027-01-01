package br.com.contasalfa.feature

import androidx.compose.ui.unit.dp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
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
        FormLabel(if (old == null) "Antecipação simulada de fatura" else "Editar antecipação", br.com.contasalfa.app.ArcanumLineIcons.Calendar)
        old?.advance?.let {
            AmountLine("Data salva", it.date.format(transactionDateFormat))
            AmountLine("Valor salvo", formatMoney(it.cents))
        }
        if (eligible.isEmpty()) ArcanumEmptyMessage("Sem faturas elegíveis na referência salva.")
        eligible.forEach { item ->
            val active = item.id == selected
            val colors = MaterialTheme.colorScheme
            Surface(color = if (active) colors.primary.copy(alpha = .10f) else colors.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                border = if (active) androidx.compose.foundation.BorderStroke(1.dp, colors.primary) else null) {
                Row(Modifier.fillMaxWidth().selectable(active, enabled = !busy, role = Role.RadioButton) {
                    if (!active) {
                        selected = item.id
                        partId = null
                    }
                }.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RadioButton(active, onClick = null, enabled = !busy)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text(item.due.format(transactionDateFormat), style = MaterialTheme.typography.bodySmall)
                        Text(formatMoney(item.cents), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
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
            FormLabel("Data simulada", br.com.contasalfa.app.ArcanumLineIcons.Calendar)
            val suggested = listOf(1L, 7L, 14L).map { bill.due.minusDays(it) }
                .filter { reference.competence(it) in reference.margins }
            if (suggested.isNotEmpty()) {
                Column(Modifier.fillMaxWidth()) {
                    suggested.forEach { day ->
                        FilterChip(day == date, { dateText = day.toString() },
                            { Text("${day.format(transactionDateFormat)} · ${bill.due.toEpochDay() - day.toEpochDay()} d antes") }, Modifier.fillMaxWidth(), enabled = !busy)
                    }
                }
            }
            OutlinedTextField(dateText, { dateText = it }, Modifier.fillMaxWidth(), singleLine = true, enabled = !busy,
                label = { Text("Pagar em (AAAA-MM-DD)") },
                isError = dateText.isNotBlank() && (date == null || date >= bill.due))
            if (move == null) {
                val reason = when {
                    dateText.isBlank() -> "Escolha uma data antes de ${bill.due.format(transactionDateFormat)}."
                    date == null -> "Use uma data válida no formato AAAA-MM-DD."
                    date >= bill.due -> "A data deve ser anterior a ${bill.due.format(transactionDateFormat)}."
                    reference.margins[reference.competence(date)] == null -> "Escolha um mês com margem conhecida."
                    else -> "Escolha um valor disponível que ainda não foi antecipado."
                }
                ReadingNote(reason, warning = dateText.isNotBlank())
            }
            else if (reference.competence(move.date) == reference.competence(bill.due)) {
                Column(Modifier.testTag("advance-same-month")) {
                    AmountLine("Pagamento simulado", formatMoney(move.cents), move.date.format(transactionDateFormat), strong = true)
                }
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
