package br.com.contasalfa.feature

import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import br.com.contasalfa.data.FixedCommitment
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
    onSettings: () -> Unit,
    recent: List<TransactionEntity>,
    onViewTransactions: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    showMascot: Boolean,
    limits: Map<String, Long>,
    fixed: List<FixedCommitment>,
    onMonth: (YearMonth) -> Unit,
    onFixedPaid: (String, Boolean) -> Unit,
    onCreateFixed: (String, Long, Boolean) -> Unit,
    onCreditPaid: (Boolean) -> Unit,
    onStatement: () -> Unit,
) {
    val status = summary.homeStatus(LocalDate.now())
    val mascot = status.mascot.takeIf { showMascot }
    val statement = maxOf(summary.creditCents, summary.expectedCreditCents)
    val everyday = (summary.spentCents - statement).coerceAtLeast(0)
    val projectedIncome = summary.incomeCents + fixed.filter { it.income }.sumOf { it.cents }
    val commitments = fixed.filterNot { it.income }.sumOf { it.cents } + statement
    val obligations = fixed.count { !it.income } + if (statement > 0) 1 else 0
    val paid = fixed.count { !it.income && it.settled } + if (statement > 0 && summary.creditPaid) 1 else 0
    val allowance = limits.values.sum()
    var creatingFixed by rememberSaveable(month.toString()) { mutableStateOf(false) }
    FinanceScreen(title = "Sobra", bottomSpace = 104.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            MonthPill(month, onMonth)
            Surface(shape = AlfaTokens.Pill, color = MaterialTheme.colorScheme.surface) {
                IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Ajustes") }
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimatedContent(mascot?.message, label = "Comentário do Gojo") { message ->
                if (message != null) Surface(shape = AlfaTokens.Card, color = MaterialTheme.colorScheme.surface) {
                    Text(message, Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
            }
            BudgetDial(status, mascot)
            Text("Saldo do mês", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatBalance(status.balance), style = AlfaTokens.Number, textAlign = TextAlign.Center)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            QuickAction("Gasto", "−", onAddExpense)
            QuickAction("Receita", "+", onAddIncome)
            QuickAction("Fixos", "⇄", onBudget)
            QuickAction("Limites", "◔", onBudget)
        }
        SectionCard {
            SectionHeading("O mês em uma conta", Icons.Default.List)
            OverviewLine("Entra", if (projectedIncome == 0L) "Lance seu salário em Planejar" else "Receitas e salário previsto",
                "+" + formatMoney(projectedIncome))
            OverviewLine("Fixos", if (obligations == 0) "Sem compromissos" else if (paid == obligations) "Tudo pago" else "$paid de $obligations pagos",
                "−" + formatMoney(commitments))
            OverviewLine("Dia a dia", if (allowance > 0) "Limite de ${formatMoney(allowance)}" else "Gastos avulsos",
                "−" + formatMoney(everyday))
            if (summary.savedCents > 0) OverviewLine("Guardado", "Separado neste mês", "−" + formatMoney(summary.savedCents))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OverviewLine("Sobra", "Contando o que ainda vai entrar e sair",
                formatBalance(projectedIncome - commitments - everyday - summary.savedCents), total = true)
        }
        SectionCard {
            SectionHeading("Limites do mês", Icons.Default.DateRange, "Ajustar", onBudget)
            if (limits.isEmpty()) Text("Defina um teto para as categorias que você quer acompanhar.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            limits.forEach { (name, limit) ->
                key(name) {
                    val entries = categoryExpenses(recent, name)
                    LimitRow(name, entries.sumOf { it.amountCents }, limit, entries, onEditTransaction)
                }
            }
            val target = summary.savingsTargetCents
            if (target != null) LimitRow("Meta de dinheiro guardado", summary.savedCents, target, expandable = false)
            else OverviewLine("Dinheiro guardado", "Você pode definir uma meta em Planejar", formatMoney(summary.savedCents))
        }
        FixedCard(fixed, false, onBudget, { creatingFixed = true }, onFixedPaid)
        StatementCard(summary, recent, onEditTransaction, onCreditPaid, onStatement)
        SectionCard {
            SectionHeading("Recentes", Icons.Default.List, "Ver todos", onViewTransactions)
            TransactionList(recent.take(4), onEditTransaction)
        }
    }
    if (creatingFixed) FixedDialog(onClose = { creatingFixed = false }) { name, cents, income ->
        creatingFixed = false
        onCreateFixed(name, cents, income)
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
    Box(Modifier.size(174.dp), contentAlignment = Alignment.Center) {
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
            if (mascot != null) MascotAvatar(mascot, Modifier.size(84.dp))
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
