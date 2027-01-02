package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import br.com.contasalfa.finance.ScenarioSourceType
import br.com.contasalfa.finance.formatBalance
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseSettlementMoney
import java.time.YearMonth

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
    var recurring by rememberSaveable { mutableStateOf(previous != null && previous.lastMonth != previous.month) }
    var end by rememberSaveable { mutableStateOf(previous?.lastMonth?.takeIf { recurring }?.toString().orEmpty()) }
    val choices = reference.officialSources.filter { it.id !in taken && reference.margins[it.month] != null }
    val selected = choices.firstOrNull { it.id == selectedId }
    val cents = parseSettlementMoney(amount)
    val hasDuration = recurring && selected?.seriesId != null
    val last = if (hasDuration && end.isNotBlank()) runCatching { YearMonth.parse(end.trim()) }.getOrNull() else null
    val validEnd = !hasDuration || end.isBlank() || last != null && selected != null && last >= selected.month
    val recurringSources = if (hasDuration && selected != null && validEnd) reference.officialSources.filter { source ->
        source.seriesId == selected.seriesId && source.type == selected.type &&
            (source.month > selected.month ||
                source.month == selected.month && source.due != null && selected.due != null && source.due > selected.due) &&
            (last == null || source.month <= last) && reference.margins[source.month] != null
    } else emptyList()
    val overlaps = recurringSources.any { it.id in taken }
    val following = recurringSources.filterNot { it.id in taken }
    val adjustment = if (selected != null && cents != null && validEnd && !overlaps)
        runCatching { ScenarioOfficialChange(selected, cents, following) }.getOrNull() else null
    SectionCard {
        FormLabel(if (old == null) "Ajustar fonte oficial" else "Editar fonte simulada", br.com.contasalfa.app.ArcanumLineIcons.Cash)
        ReadingNote("Ajuste uma fonte da referência congelada. Os valores oficiais permanecem no orçamento original.")
        old?.let { AmountLine("Valor salvo na hipótese", formatMoney(it.remainingCents), it.source.title) }
        Box {
            ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy && choices.isNotEmpty(), onClick = { expanded = true }) {
                Text(selected?.let { "${it.title} · ${monthLabel(it.month)}" } ?: "Escolher previsão da referência")
            }
            DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 360.dp)) {
                choices.forEach { source ->
                    DropdownMenuItem(text = {
                        androidx.compose.foundation.layout.Column {
                            Text(formatMoney(source.cents), color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
                            Text(source.title, style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
                            Text("${source.type.label} · ${monthLabel(source.month)}",
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                        }
                    }, onClick = {
                        if (selectedId != source.id) {
                            selectedId = source.id
                            recurring = false
                            end = ""
                            amount = formatBalance(source.cents)
                        }
                        expanded = false
                    })
                }
            }
        }
        if (choices.isEmpty()) ArcanumEmptyMessage("Nenhuma previsão disponível nesta referência.")
        selected?.let {
            if (amount != formatBalance(it.cents)) {
                ContextAction(enabled = !busy, onClick = { amount = formatBalance(it.cents) }) {
                    Text("Usar valor da referência")
                }
            }
            AmountLine("Valor na referência", formatMoney(it.cents), strong = true)
            if (it.minimumCents > 0) AmountLine("Mínimo nesta ocorrência", formatMoney(it.minimumCents))
            if (it.maximumCents < MAX_AMOUNT_CENTS) AmountLine("Teto na referência", formatMoney(it.maximumCents))
            if (it.type == ScenarioSourceType.RESERVE_DRAW) {
                Text("Esta retirada hipotética usa apenas o saldo da Reserva capturado na referência.")
            }
        }
        if (selected?.seriesId != null) {
            AlfaSegments(listOf("Pontual", "Por vigência"), if (recurring) 1 else 0, enabled = !busy) { recurring = it == 1 }
        }
        if (hasDuration) {
            OutlinedTextField(end, { end = it.take(7) }, Modifier.fillMaxWidth(),
                label = { Text("Até (AAAA-MM) · opcional") }, singleLine = true, enabled = !busy, isError = !validEnd)
            if (!validEnd) ReadingNote("Use AAAA-MM a partir da primeira competência.", warning = true)
            else ReadingNote("${following.size + 1} ocorrência(s) da referência. Vazio inclui todas as ocorrências elegíveis futuras.")
            if (overlaps) ReadingNote("Já há hipótese ativa sobre uma ocorrência nessa vigência.", warning = true)
        }
        OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(),
            label = { Text(if (selected?.type?.isAdditionalFunding == true) "Valor hipotético" else "Novo valor em aberto") },
            singleLine = true, enabled = !busy, prefix = { Text("R$") },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
            isError = selected != null && amount.isNotBlank() && cents == null)
        if (adjustment != null) {
            val impact = adjustment.impactCents
            val colors = androidx.compose.material3.MaterialTheme.colorScheme
            val count = adjustment.occurrences.size
            AmountLine("Impacto na margem", formatMoney(impact),
                if (count == 1) "Uma ocorrência" else "$count ocorrências", strong = true,
                ink = when {
                    impact < 0 -> colors.error
                    impact > 0 -> colors.primary
                    else -> colors.onSurface
                })
        } else if (selected != null && validEnd && !overlaps) {
            ReadingNote(if (cents == null) "Informe um valor válido."
                else "Confira o mínimo e o teto das ocorrências selecionadas.", warning = true)
        }
        androidx.compose.foundation.layout.Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            SheetButton(enabled = !busy && adjustment != null, onClick = {
                val valid = checkNotNull(adjustment)
                val source = valid.source
                save(ScenarioChange(source.month, source.title, 0, lastMonth = if (hasDuration) last else source.month,
                    enabled = previous?.enabled ?: true, officialChange = valid))
            }) { Text("Salvar hipótese") }
            ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = close) { Text("Cancelar") }
        }
    }
}
