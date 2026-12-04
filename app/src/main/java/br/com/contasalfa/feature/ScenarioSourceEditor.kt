package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.contasalfa.finance.ScenarioChange
import br.com.contasalfa.finance.ScenarioOfficialChange
import br.com.contasalfa.finance.ScenarioReference
import br.com.contasalfa.finance.formatBalance
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseSettlementMoney

@Composable
internal fun ScenarioSourceEditor(
    reference: ScenarioReference,
    previous: ScenarioChange?,
    taken: Set<String>,
    busy: Boolean,
    close: () -> Unit,
    save: (ScenarioChange) -> Unit,
) {
    val old = previous?.officialChange
    var selectedId by rememberSaveable { mutableStateOf(old?.source?.id) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf(old?.let { formatBalance(it.remainingCents) }.orEmpty()) }
    val choices = reference.officialSources.filter { it.id !in taken && reference.margins[it.month] != null }
    val selected = choices.firstOrNull { it.id == selectedId }
    val cents = parseSettlementMoney(amount)
    SectionCard {
        Text("Ajustar fonte oficial")
        Text("Altere a receita prevista ou simule aumento de um compromisso. Zero representa perda integral da receita.")
        Box {
            TextButton(enabled = !busy && choices.isNotEmpty(), onClick = { expanded = true }) {
                Text(selected?.let { "${it.title} · ${monthLabel(it.month)}" } ?: "Escolher previsão da referência")
            }
            DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 360.dp)) {
                choices.forEach { source ->
                    DropdownMenuItem(text = {
                        Text("${source.title} · ${source.type.label} · ${monthLabel(source.month)}")
                    }, onClick = {
                        selectedId = source.id
                        amount = formatBalance(source.cents)
                        expanded = false
                    })
                }
            }
        }
        if (choices.isEmpty()) Text("Nenhuma previsão disponível nesta referência.")
        selected?.let { Text("Valor em aberto na referência · ${formatMoney(it.cents)}") }
        OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(),
            label = { Text("Novo valor em aberto") }, singleLine = true, enabled = !busy)
        Row {
            TextButton(enabled = !busy && selected != null && cents != null && selected.accepts(cents), onClick = {
                val source = checkNotNull(selected)
                val adjustment = ScenarioOfficialChange(source, checkNotNull(cents))
                save(ScenarioChange(source.month, source.title, 0, enabled = previous?.enabled ?: true,
                    officialChange = adjustment))
            }) { Text("Salvar hipótese") }
            TextButton(enabled = !busy, onClick = close) { Text("Cancelar") }
        }
    }
}
