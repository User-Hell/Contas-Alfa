package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    val value = runCatching {
        val amount = requireNotNull(parseSettlementMoney(minimum))
        val basis = relative.trim().replace(',', '.').toBigDecimal().movePointRight(2).intValueExact()
        InsightSensitivity(amount, basis, requireNotNull(months.toIntOrNull()))
    }.getOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crescimento das saídas") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Cada comparação precisa atingir os dois mínimos. Com percentual positivo, a base precisa ser maior que zero.")
                OutlinedTextField(minimum, { minimum = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Aumento mínimo (R$)") })
                OutlinedTextField(relative, { relative = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Aumento mínimo (%)") })
                OutlinedTextField(months, { months = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Competências consecutivas (3 a 6)") })
                TextButton(onClick = {
                    minimum = "0"
                    relative = "0"
                    months = "3"
                }) { Text("Restaurar valores iniciais") }
            }
        },
        confirmButton = { TextButton(enabled = value != null, onClick = { value?.let(onSave) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun Long.decimalInput() = BigDecimal.valueOf(this, 2).toPlainString().replace('.', ',')
