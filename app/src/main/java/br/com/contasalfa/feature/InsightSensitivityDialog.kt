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
    var deficit by rememberSaveable { mutableStateOf(sensitivity.minimumDeficitCents.decimalInput()) }
    var deficitMonths by rememberSaveable { mutableStateOf(sensitivity.deficitMonths.toString()) }
    var marginDrop by rememberSaveable { mutableStateOf(sensitivity.minimumMarginDropBasisPoints.toLong().decimalInput()) }
    val value = runCatching {
        val amount = requireNotNull(parseSettlementMoney(minimum))
        val basis = relative.trim().replace(',', '.').toBigDecimal().movePointRight(2).intValueExact()
        InsightSensitivity(amount, basis, requireNotNull(months.toIntOrNull()),
            requireNotNull(parseSettlementMoney(deficit)), requireNotNull(deficitMonths.toIntOrNull()),
            marginDrop.trim().replace(',', '.').toBigDecimal().movePointRight(2).intValueExact())
    }.getOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sensibilidade dos diagnósticos") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Crescimento das saídas")
                Text("Cada comparação precisa atingir os dois mínimos. Com percentual positivo, a base precisa ser maior que zero.")
                OutlinedTextField(minimum, { minimum = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Aumento mínimo (R$)") })
                OutlinedTextField(relative, { relative = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Aumento mínimo (%)") })
                OutlinedTextField(months, { months = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Competências consecutivas (3 a 6)") })
                Text("Déficit recorrente e recuperação")
                OutlinedTextField(deficit, { deficit = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Déficit mínimo (R$)") })
                OutlinedTextField(deficitMonths, { deficitMonths = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Competências em déficit (2 a 5)") })
                Text("Queda da margem realizada")
                OutlinedTextField(marginDrop, { marginDrop = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Queda mínima por competência (p.p.)") })
                TextButton(onClick = {
                    deficit = "0"
                    deficitMonths = "2"
                    marginDrop = "0"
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
