package br.com.contasalfa.feature

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.formatBalance
import br.com.contasalfa.mascot.MascotAvatar
import br.com.contasalfa.mascot.MascotPresentation
import java.time.YearMonth
import java.time.LocalDate
import br.com.contasalfa.finance.HomeStatus
import br.com.contasalfa.finance.homeStatus
import br.com.contasalfa.app.AlfaTokens
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton

@Composable
fun HomeScreen(
    summary: MonthlySummary,
    month: YearMonth,
    onBudget: () -> Unit,
    recent: List<TransactionEntity>,
    onViewTransactions: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    showMascot: Boolean,
) {
    val status = summary.homeStatus(LocalDate.now())
    val mascot = status.mascot.takeIf { showMascot }
    FinanceScreen(title = "Contas Alfa") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(monthLabel(month), color = MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton(onClick = onBudget) { Icon(Icons.Default.Settings, "Ajustes") }
        }

        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (mascot != null) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(mascot.message, Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
            }
            BudgetDial(status, mascot)

            val balance = summary.incomeCents - summary.spentCents
            Text("Saldo do mês", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                formatBalance(balance),
                style = AlfaTokens.Number,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            val limit = summary.limitCents
            if (limit != null) {
                val remaining = checkNotNull(summary.goalDifferenceCents)
                val status = when {
                    remaining < 0 -> "${formatMoney(-remaining)} acima da meta"
                    remaining == 0L -> "Meta atingida"
                    else -> "${formatMoney(remaining)} até a meta"
                }
                Text("Meta de gastos · $status", textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            } else {
                TextButton(onClick = onBudget) { Text("Definir meta") }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            QuickAction("Gasto", "−", onAddExpense)
            QuickAction("Receita", "+", onAddIncome)
        }
        FinanceCard {
            Text("Resumo do mês", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Entradas", color = AlfaTokens.Income, style = MaterialTheme.typography.labelLarge)
                    Text(formatMoney(summary.incomeCents))
                }
                Column(Modifier.weight(1f)) {
                    Text("Saídas", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge)
                    Text(formatMoney(summary.spentCents))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("Recentes", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onViewTransactions) { Text("Ver todos") }
        }
        FinanceCard { TransactionList(recent, onEditTransaction) }
    }
}

@Composable
private fun QuickAction(label: String, symbol: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.size(56.dp).semantics { contentDescription = label },
        ) {
            Text(symbol, style = MaterialTheme.typography.headlineSmall)
        }
        Text(label, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun BudgetDial(status: HomeStatus, mascot: MascotPresentation?) {
    val progress = animateFloatAsState(status.arc, label = "Disponível")
    val track = MaterialTheme.colorScheme.outlineVariant
    val accent = AlfaTokens.Accent
    Box(Modifier.size(218.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2
            val area = Size(size.width - stroke, size.height - stroke)
            val style = Stroke(width = stroke, cap = StrokeCap.Round)
            drawArc(track, 145f, 250f, false, Offset(inset, inset), area, style = style)
            if (progress.value > 0f) {
                drawArc(accent.copy(alpha = if (status.alert) 1f else .78f), 145f, 250f * progress.value,
                    false, Offset(inset, inset), area, style = style)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (mascot != null) MascotAvatar(mascot, Modifier.size(104.dp))
            if (status.balance < 0) {
                Text(formatBalance(status.balance), Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.titleLarge)
            }
            Surface(shape = AlfaTokens.Pill, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(status.label, Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
