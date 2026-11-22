package br.com.contasalfa.feature

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import java.math.BigInteger
import java.time.YearMonth

@Composable
fun HomeScreen(
    summary: MonthlySummary,
    month: YearMonth,
    onBudget: () -> Unit,
    recent: List<TransactionEntity>,
    onViewTransactions: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier,
    mascot: @Composable () -> Unit = {},
) {
    FinanceScreen(title = "Contas Alfa", modifier = modifier, bottomSpace = 88.dp) {
        Text(monthLabel(month), color = MaterialTheme.colorScheme.onSurfaceVariant)
        FinanceCard {
            val balance = summary.incomeCents - summary.spentCents
            val balanceColor = when {
                balance < 0 -> MaterialTheme.colorScheme.error
                balance > 0 -> Color(0xFFA1DBB8)
                else -> MaterialTheme.colorScheme.onSurface
            }
            Text("Saldo do mês", style = MaterialTheme.typography.titleMedium)
            Text(
                (if (balance > 0) "+ " else "") + formatMoney(balance),
                color = balanceColor,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val limit = summary.limitCents?.takeIf { it > 0 }
            val difference = limit?.minus(summary.spentCents)
            val exceeded = difference != null && difference < 0
            val accent = if (exceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            if (limit == null || difference == null) {
                TextButton(onClick = onBudget) { Text("Definir limite de gastos") }
            } else {
                val percentage = BigInteger.valueOf(summary.spentCents).multiply(BigInteger.valueOf(100))
                    .divide(BigInteger.valueOf(limit))
                val progress = animateFloatAsState(
                    (summary.spentCents.toDouble() / limit).toFloat().coerceIn(0f, 1f),
                    label = "Limite utilizado",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (exceeded) "Estouro do limite" else "Restante do limite", color = accent)
                        Text(formatMoney(difference),
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Limite de ${formatMoney(limit)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { progress.value },
                            modifier = Modifier.size(76.dp).clearAndSetSemantics {}, color = accent, strokeWidth = 6.dp)
                        if (percentage.toString().length <= 4) Text("$percentage%", color = accent)
                    }
                }
                if (percentage.toString().length > 4) Text("$percentage% do limite", color = accent)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FinanceCard(Modifier.weight(1f)) {
                Text("Entradas", color = Color(0xFFA1DBB8), style = MaterialTheme.typography.labelLarge)
                Text(formatMoney(summary.incomeCents), style = MaterialTheme.typography.titleMedium)
            }
            FinanceCard(Modifier.weight(1f)) {
                Text("Saídas", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                Text(formatMoney(summary.spentCents), style = MaterialTheme.typography.titleMedium)
            }
        }
        mascot()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Recentes", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onViewTransactions) { Text("Ver todos") }
        }
        FinanceCard {
            TransactionList(recent, onEditTransaction)
        }
    }
}
