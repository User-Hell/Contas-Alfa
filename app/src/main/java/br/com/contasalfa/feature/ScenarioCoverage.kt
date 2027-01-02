package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import br.com.contasalfa.finance.ScenarioReference
import java.time.format.DateTimeFormatter

/** Uses the same sorted window as FinancialScenario.months(). Missing margins are not zeroes. */
internal data class ScenarioCoverage(val requested: Int, val slots: Int, val known: Int, val span: String) {
    val shortfall get() = requested - slots
    val gaps get() = slots - known
    val count get() = "$known de $requested meses com base"
    val detail get() = if (known == requested) span else "$span · $count"
}

internal fun ScenarioReference.coverageFor(requested: Int): ScenarioCoverage {
    val window = margins.entries.sortedBy { it.key }.take(requested)
    val formatter = DateTimeFormatter.ofPattern("MMM/uuuu", brazil)
    fun label(index: Int) = window[index].key.format(formatter).replace(".", "")
    val span = when (window.size) {
        0 -> "Sem competências disponíveis"
        1 -> label(0)
        else -> label(0) + " – " + label(window.lastIndex)
    }
    return ScenarioCoverage(requested, window.size, window.count { it.value != null }, span)
}

@Composable
internal fun CoverageStrip(coverage: ScenarioCoverage) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().testTag("scenario-coverage"), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(coverage.count, style = MaterialTheme.typography.titleSmall)
        LinearProgressIndicator(progress = { coverage.known.toFloat() / coverage.requested.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth().height(6.dp))
        Text(coverage.span, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        if (coverage.shortfall > 0) Text("Fora do período da referência: ${coverage.shortfall}",
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        if (coverage.gaps > 0) ReadingNote("Meses sem margem no período: ${coverage.gaps}. O acumulado fica indisponível.")
    }
}
