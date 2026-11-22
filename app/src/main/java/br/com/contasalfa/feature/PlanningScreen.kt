package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.contasalfa.finance.parseMoney
import br.com.contasalfa.finance.formatMoney
import java.time.YearMonth

@Composable
fun PlanningScreen(
    month: YearMonth,
    limitCents: Long?,
    onSaveBudget: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    saving: Boolean = false,
    error: String? = null,
    spentCents: Long = 0L,
    savingsTarget: Long? = null,
    savedCents: Long = 0L,
    onSaveSavings: (Long?, Long) -> Unit = { _, _ -> },
) {
    var limit by rememberSaveable(month.toString(), limitCents) {
        mutableStateOf(limitCents?.let(::moneyInput).orEmpty())
    }
    var submitted by rememberSaveable(month.toString(), limitCents) { mutableStateOf(false) }
    val value = parseMoney(limit)?.takeIf { it > 0 }
    FinanceScreen(title = "Planejar", modifier = modifier) {
        Text(monthLabel(month), color = MaterialTheme.colorScheme.onSurfaceVariant)
        FinanceCard {
            Text("Limite de gastos", style = MaterialTheme.typography.titleMedium)
            if (limitCents != null) {
                Text("${formatMoney(spentCents)} gastos de ${formatMoney(limitCents)} da meta",
                    style = MaterialTheme.typography.bodySmall)
            }
            OutlinedTextField(
                value = limit,
                onValueChange = { limit = it },
                label = { Text("Limite em reais") },
                placeholder = { Text("0,00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = submitted && value == null,
                supportingText = {
                    if (submitted && value == null) Text("Digite um limite maior que zero.")
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        submitted = true
                        if (value != null) onSaveBudget(value)
                    },
                    enabled = !saving,
                ) { Text("Salvar limite") }
                if (limitCents != null) {
                    TextButton(onClick = { onSaveBudget(null) }, enabled = !saving) {
                        Text("Remover limite")
                    }
                }
            }
        }
        SavingsSettings(month, savingsTarget, savedCents, saving, onSaveSavings)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun SavingsSettings(
    month: YearMonth, target: Long?, saved: Long, busy: Boolean, onSave: (Long?, Long) -> Unit,
) {
    var targetInput by rememberSaveable(month.toString(), target) { mutableStateOf(target?.let(::moneyInput).orEmpty()) }
    var savedInput by rememberSaveable(month.toString(), saved) { mutableStateOf(moneyInput(saved)) }
    val parsedTarget = parseMoney(targetInput)
    val parsedSaved = if (savedInput.isBlank() || savedInput.trim() in listOf("0", "0,00", "0.00")) 0L
        else parseMoney(savedInput)
    FinanceCard {
        Text("Meta de dinheiro guardado", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(targetInput, { targetInput = it }, label = { Text("Meta opcional") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(savedInput, { savedInput = it }, label = { Text("Já guardei no mês") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            supportingText = { Text("Esse valor é separado do dinheiro disponível.") })
        Button(
            onClick = { parsedSaved?.let { onSave(parsedTarget, it) } },
            enabled = !busy && parsedSaved != null && (targetInput.isBlank() || parsedTarget != null),
        ) { Text("Salvar reserva") }
    }
}
