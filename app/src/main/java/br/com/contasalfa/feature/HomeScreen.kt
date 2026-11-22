package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import java.math.BigInteger
import java.time.YearMonth

@Composable
fun HomeScreen(
    summary: MonthlySummary,
    month: YearMonth,
    onAddExpense: () -> Unit,
    onBudget: () -> Unit,
    modifier: Modifier = Modifier,
    mascot: @Composable () -> Unit = {},
) {
    FinanceScreen(title = "Contas Alfa", modifier = modifier) {
        Text(monthLabel(month), style = MaterialTheme.typography.titleMedium)
        FinanceCard {
            val limit = summary.limitCents?.takeIf { it > 0 }
            if (limit == null) {
                Text("Gastos do mês", style = MaterialTheme.typography.titleMedium)
                Text(formatMoney(summary.spentCents), style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = onBudget) { Text("Definir limite mensal") }
            } else {
                val difference = limit - summary.spentCents
                val exceeded = difference < 0
                val budgetColor = if (exceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                val progress = (summary.spentCents.toDouble() / limit.toDouble()).toFloat().coerceIn(0f, 1f)
                val percent = BigInteger.valueOf(summary.spentCents)
                    .multiply(BigInteger.valueOf(100))
                    .divide(BigInteger.valueOf(limit))
                val percentageLabel = "$percent%"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(112.dp).clearAndSetSemantics {},
                        color = budgetColor,
                        strokeWidth = 8.dp,
                    )
                    if (percentageLabel.length <= 5) {
                        Text(percentageLabel, style = MaterialTheme.typography.titleLarge, color = budgetColor)
                    }
                }
                val moneyLabel = if (exceeded) "Acima do limite" else "Ainda disponível"
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (percentageLabel.length > 5) {
                        Text(percentageLabel, style = MaterialTheme.typography.titleLarge, color = budgetColor)
                    }
                    Text(moneyLabel, style = MaterialTheme.typography.titleMedium, color = budgetColor)
                    Text(
                        formatMoney(if (exceeded) -difference else difference),
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                    )
                }
                Text("Gastos de ${formatMoney(summary.spentCents)} · Limite de ${formatMoney(limit)}")
            }
        }
        Button(onClick = onAddExpense, modifier = Modifier.fillMaxWidth()) {
            Text("Nova despesa")
        }
        if (summary.incomeCents > 0) {
            FinanceCard {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Entradas", modifier = Modifier.weight(1f))
                    Text(formatMoney(summary.incomeCents))
                }
            }
        }
        mascot()
    }
}
