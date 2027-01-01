package br.com.contasalfa.feature

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.HorizontalDivider
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import br.com.contasalfa.finance.InsightSensitivity
import br.com.contasalfa.finance.parseSettlementMoney
import java.math.BigDecimal

@Composable
internal fun InsightSensitivityDialog(
    sensitivity: InsightSensitivity,
    onDismiss: () -> Unit,
    onSave: (InsightSensitivity) -> Unit,
) {
    var minimum by rememberSaveable { mutableStateOf(sensitivity.minimumGrowthCents.decimalInput()) }
    var relative by rememberSaveable { mutableStateOf(sensitivity.minimumGrowthBasisPoints.toLong().decimalInput()) }
    var months by rememberSaveable { mutableStateOf(sensitivity.growthMonths.toString()) }
    var deficit by rememberSaveable { mutableStateOf(sensitivity.minimumDeficitCents.decimalInput()) }
    var deficitMonths by rememberSaveable { mutableStateOf(sensitivity.deficitMonths.toString()) }
    var marginDrop by rememberSaveable { mutableStateOf(sensitivity.minimumMarginDropBasisPoints.toLong().decimalInput()) }
    fun basisPoints(raw: String) = runCatching {
        raw.trim().replace(',', '.').toBigDecimal().movePointRight(2).intValueExact()
    }.getOrNull()
    val amount = parseSettlementMoney(minimum)
    val basis = basisPoints(relative)?.takeIf { it in 0..100_000 }
    val count = months.toIntOrNull()?.takeIf { it in 3..6 }
    val loss = parseSettlementMoney(deficit)
    val duration = deficitMonths.toIntOrNull()?.takeIf { it in 2..5 }
    val drop = basisPoints(marginDrop)?.takeIf { it in 0..10_000 }
    val value = if (amount != null && basis != null && count != null && loss != null && duration != null && drop != null)
        InsightSensitivity(amount, basis, count, loss, duration, drop) else null
    ArcanumSheet(
        onDismissRequest = onDismiss,
        title = { Text("Sensibilidade dos diagnósticos") },
        text = {
            FormLabel("Crescimento das saídas", ArcanumLineIcons.Trend)
            ReadingNote("Cada comparação precisa atingir os dois mínimos. Com percentual positivo, a base precisa ser maior que zero.")
            DiagnosticInput("Aumento mínimo (R$)", minimum, amount != null, "Informe um valor em reais, a partir de zero.") { minimum = it }
            DiagnosticInput("Aumento mínimo (%)", relative, basis != null, "Use de 0 a 1.000% e até duas casas decimais.") { relative = it }
            FormLabel("Competências consecutivas (3 a 6)", ArcanumLineIcons.Calendar)
            AlfaSegments(listOf("3", "4", "5", "6"), (count ?: 2) - 3) { months = (it + 3).toString() }
            HorizontalDivider()
            FormLabel("Déficit recorrente e recuperação", ArcanumLineIcons.Gauge)
            DiagnosticInput("Déficit mínimo (R$)", deficit, loss != null, "Informe um valor em reais, a partir de zero.") { deficit = it }
            FormLabel("Competências em déficit (2 a 5)", ArcanumLineIcons.Calendar)
            AlfaSegments(listOf("2", "3", "4", "5"), (duration ?: 1) - 2) { deficitMonths = (it + 2).toString() }
            HorizontalDivider()
            FormLabel("Queda da margem realizada", ArcanumLineIcons.Chart)
            DiagnosticInput("Queda mínima por competência (p.p.)", marginDrop, drop != null,
                "Use de 0 a 100 pontos percentuais e até duas casas decimais.") { marginDrop = it }
            ArcanumActionRow("Restaurar valores iniciais") {
                val defaults = InsightSensitivity()
                deficit = defaults.minimumDeficitCents.decimalInput()
                deficitMonths = defaults.deficitMonths.toString()
                marginDrop = defaults.minimumMarginDropBasisPoints.toLong().decimalInput()
                minimum = defaults.minimumGrowthCents.decimalInput()
                relative = defaults.minimumGrowthBasisPoints.toLong().decimalInput()
                months = defaults.growthMonths.toString()
            }
        },
        confirmButton = { SheetButton(enabled = value != null, onClick = { value?.let(onSave) }) { Text("Salvar") } },
        dismissButton = { ContextAction(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun Long.decimalInput() = BigDecimal.valueOf(this, 2).toPlainString().replace('.', ',')

@Composable
private fun DiagnosticInput(label: String, raw: String, valid: Boolean, error: String, update: (String) -> Unit) {
    val region = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(valid, focused, keyboard) {
        if (!valid && focused) {
            withFrameNanos { }
            region.bringIntoView()
        }
    }
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(region)) {
        OutlinedTextField(raw, update, Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            singleLine = true, isError = !valid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text(label) })
        if (!valid) ReadingNote(error, warning = true)
    }
}
