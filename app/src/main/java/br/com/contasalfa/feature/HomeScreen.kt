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
import br.com.contasalfa.data.STATEMENT_LEDGER_ID
import br.com.contasalfa.data.isManagedPayment
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.data.CategoryLimitChange
import br.com.contasalfa.data.LimitIcon
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Settings
import br.com.contasalfa.app.LocalAlfaDark
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.formatBalance
import br.com.contasalfa.mascot.MascotAvatar
import br.com.contasalfa.mascot.MascotPresentation
import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.R
import java.time.YearMonth
import java.time.LocalDate
import br.com.contasalfa.finance.HomeStatus
import br.com.contasalfa.finance.homeStatus
import br.com.contasalfa.app.AlfaTokens
import androidx.compose.material.icons.Icons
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
    onViewOverview: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    showMascot: Boolean,
    privateHome: Boolean,
    onPrivateHomeChange: (Boolean) -> Unit,
    limits: List<CategoryLimit>,
    onAdjustLimits: () -> Unit,
    onSaveLimit: (CategoryLimitChange, () -> Unit) -> Unit,
    planningBusy: Boolean,
    planningError: String?,
    fixed: List<FixedCommitment>,
    onMonth: (YearMonth) -> Unit,
    onFixedPaid: (String, Boolean) -> Unit,
    onCreateFixed: (String, Long, Boolean) -> Unit,
    onCreditPaid: (Boolean) -> Unit,
    onStatement: () -> Unit,
) {
    val today = LocalDate.now()
    val status = summary.homeStatus(today)
    val daysLeft = when {
        month == YearMonth.from(today) -> month.lengthOfMonth() - today.dayOfMonth + 1
        month > YearMonth.from(today) -> month.lengthOfMonth()
        else -> 0
    }
    val mascot = status.mascot.takeIf { showMascot }
    val statement = maxOf(summary.creditCents, summary.expectedCreditCents)
    val everyday = (summary.spentCents - statement - summary.fixedSpentCents).coerceAtLeast(0)
    val pending = fixed.filter { it.installment == null && !it.settled }
    val projectedIncome = summary.incomeCents + pending.filter { it.income }.sumOf { it.cents }
    val pendingExpenses = pending.filterNot { it.income }
    val commitments = summary.fixedSpentCents + pendingExpenses.sumOf { it.cents } + statement
    val paidExpenses = recent.count { it.isManagedPayment && it.id != STATEMENT_LEDGER_ID && it.type == TransactionType.EXPENSE }
    val obligations = paidExpenses + pendingExpenses.size + if (statement > 0) 1 else 0
    val paid = paidExpenses + if (statement > 0 && summary.creditPaid) 1 else 0
    val categoryTransactions = recent.filterNot { it.isManagedPayment }
    val allowance = limits.sumOf { it.cents }
    var suggesting by rememberSaveable(month.toString()) { mutableStateOf(false) }
    var configuringLimit by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    var creatingFixed by rememberSaveable(month.toString()) { mutableStateOf(false) }
    FinanceScreen(title = null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.app_name), style = AlfaTokens.Title,
                color = MaterialTheme.colorScheme.primary)
            Surface(shape = AlfaTokens.Pill, color = MaterialTheme.colorScheme.surface) {
                IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, "Ajustes", Modifier.size(21.dp)) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { MonthPill(month, onMonth) }
            AssistChip(
                onClick = { onPrivateHomeChange(!privateHome) },
                label = { Text(if (privateHome) "Mostrar valores" else "Ocultar valores") },
            )
        }
        if (privateHome) {
            SectionCard {
                if (showMascot) MascotAvatar(
                    MascotPresentation(MascotExpression.CONFIDENT, ""), Modifier.size(72.dp), framed = false,
                )
                Text("Valores ocultos", style = MaterialTheme.typography.titleLarge)
            }
        } else Column(
            Modifier.fillMaxWidth().clip(AlfaTokens.Card).background(
                Brush.verticalGradient(listOf(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = .54f),
                    MaterialTheme.colorScheme.surface,
                )),
            ).padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(mascot?.message, label = "Comentário do Gojo") { message ->
                if (message != null) GojoBubble(message)
            }
            BudgetDial(status, mascot, emptyMonth = summary.spentCents == 0L && summary.incomeCents == 0L)
            val supportingText = buildList {
                if (summary.incomeCents > 0) add("de ${formatMoney(summary.incomeCents)}")
                if (daysLeft > 0) add(if (daysLeft == 1) "1 dia" else "$daysLeft dias")
            }.joinToString(" · ")
            Text(
                if (status.balance < 0 || summary.savedCents > 0 || daysLeft == 0) "Saldo do mês" else "Pode gastar",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HomeAmount(status.balance)
            if (supportingText.isNotEmpty()) Text(
                supportingText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Surface(shape = AlfaTokens.Pill, color = MaterialTheme.colorScheme.surface) {
                Row(
                    Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (status.alert) "!" else "✓", fontWeight = FontWeight.Bold,
                        color = if (status.alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    Text(status.label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            QuickAction("Gasto", HomeAction.Expense, onAddExpense)
            QuickAction("Receita", HomeAction.Income, onAddIncome)
            QuickAction("Fixos", HomeAction.Fixed, onBudget)
            QuickAction("Limites", HomeAction.Limits, onAdjustLimits)
        }
        if (privateHome) {
            if (planningError != null) Text(planningError, color = MaterialTheme.colorScheme.error)
            return@FinanceScreen
        }
        SectionCard {
            SectionHeading("O mês em uma conta", Icons.Default.List, "Análises", onViewOverview)
            OverviewLine("Entra", if (projectedIncome == 0L) "Lance seu salário em Planejar" else "Receitas e salário previsto",
                "+" + formatMoney(projectedIncome))
            OverviewLine("Fixos", if (obligations == 0) "Sem compromissos" else if (paid == obligations) "Tudo pago" else "$paid de $obligations pagos",
                "−" + formatMoney(commitments))
            OverviewLine("Dia a dia", if (allowance > 0) "Limite de ${formatMoney(allowance)}" else "Gastos avulsos",
                "−" + formatMoney(everyday))
            if (summary.savedCents > 0) OverviewLine("Guardado", "Separado neste mês", "−" + formatMoney(summary.savedCents))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OverviewLine("Sobra", "Contando o que ainda vai entrar e sair",
                formatMoney(projectedIncome - commitments - everyday - summary.savedCents), total = true)
        }
        SectionCard {
            SectionHeading("Limites por mês", Icons.Default.DateRange, "Ajustar", onAdjustLimits)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                limits.forEach { limit ->
                    key(limit.name) {
                        val entries = categoryExpenses(categoryTransactions, limit.name)
                        LimitRow(limit.name, entries.sumOf { it.amountCents }, limit.cents, entries,
                            onEditTransaction, icon = limit.symbol)
                    }
                }
                limitTemplates.filter { template ->
                    template.icon in homeLimitIcons && limits.none { it.name.equals(template.name, ignoreCase = true) }
                }.forEach { template ->
                    key(template.name) {
                        val spent = categoryExpenses(categoryTransactions, template.name).sumOf { it.amountCents }
                        LimitRow(template.name, spent, null, icon = template.icon,
                            onConfigure = { configuringLimit = template.name })
                    }
                }
                val uncategorized = categoryExpenses(categoryTransactions, "Sem categoria")
                val unassignedTotal = uncategorized.sumOf { it.amountCents }
                if (unassignedTotal > 0) {
                    LimitRow("Sem categoria", unassignedTotal, null, uncategorized, onEditTransaction)
                }
            }
            if (limits.isEmpty()) {
                TextButton(onClick = { suggesting = true }) { Text("Sugerir categorias") }
            }
        }
        FixedCard(fixed, false, onBudget, { creatingFixed = true }, onFixedPaid,
            statementCents = statement, statementPaid = summary.creditPaid, onStatementPaid = onCreditPaid,
            busy = planningBusy)
        val target = summary.savingsTargetCents
        if (target != null || summary.savedCents > 0) SectionCard {
            SectionHeading("Dinheiro guardado", Icons.Default.List, "Ajustar", onBudget)
            if (target != null) LimitRow("Meta do mês", summary.savedCents, target, expandable = false)
            else OverviewLine("Guardado no mês", "", formatMoney(summary.savedCents))
        }
        if (planningError != null && !suggesting && configuringLimit == null) {
            Text(planningError, color = MaterialTheme.colorScheme.error)
        }
        StatementCard(summary, recent, onEditTransaction, onCreditPaid, onStatement)
        SectionCard {
            SectionHeading("Recentes", Icons.Default.List, "Ver todos", onViewTransactions)
            TransactionList(recent.take(4), onEditTransaction)
        }
    }
    if (privateHome) return
    if (suggesting) LimitSuggestions(limits, planningBusy, planningError, { suggesting = false }, onSaveLimit)
    limitTemplates.firstOrNull { it.name == configuringLimit }?.let { template ->
        LimitEditor(limits, planningBusy, planningError, { configuringLimit = null }, onSaveLimit,
            suggestedName = template.name, suggestedCents = template.cents, suggestedIcon = template.icon)
    }
    if (creatingFixed) FixedDialog(onClose = { creatingFixed = false }) { name, cents, income ->
        creatingFixed = false
        onCreateFixed(name, cents, income)
    }
}

private val homeLimitIcons = setOf(LimitIcon.GROCERIES, LimitIcon.TRANSPORT, LimitIcon.LEISURE)

@Composable
private fun GojoBubble(message: String) {
    val bubble = AlfaTokens.Ink
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(.91f),
            shape = RoundedCornerShape(16.dp),
            color = bubble,
            contentColor = Color.White,
            border = if (LocalAlfaDark.current) androidx.compose.foundation.BorderStroke(
                1.dp, MaterialTheme.colorScheme.outlineVariant,
            ) else null,
        ) {
            Text(message, Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        Canvas(Modifier.size(16.dp, 7.dp)) {
            drawPath(Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2, size.height)
                close()
            }, bubble)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun HomeAmount(cents: Long) {
    val amount = formatBalance(cents)
    val whole = amount.substringBeforeLast(',').removePrefix("−")
    val currency = if (cents < 0) "−R$\u00a0" else "R$\u00a0"
    val fraction = amount.substringAfterLast(',')
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val digitSize = minOf(54f, maxWidth.value / (whole.length * .65f + 2.3f))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = (digitSize * .43f).sp)) { append(currency) }
                append(whole)
                withStyle(SpanStyle(fontSize = (digitSize * .43f).sp)) { append(",$fraction") }
            },
            style = AlfaTokens.Number.copy(fontSize = digitSize.sp, lineHeight = (digitSize * 1.09f).sp),
            color = if (cents < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

private enum class HomeAction { Expense, Income, Fixed, Limits }

@Composable
private fun QuickAction(label: String, action: HomeAction, onClick: () -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurface
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.size(50.dp).semantics { contentDescription = label },
            colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        ) {
            Canvas(Modifier.size(24.dp)) {
                val unit = size.width / 24
                val stroke = 1.8.dp.toPx()
                fun line(fromX: Float, fromY: Float, toX: Float, toY: Float) {
                    drawLine(tint, Offset(fromX * unit, fromY * unit), Offset(toX * unit, toY * unit),
                        stroke, StrokeCap.Round)
                }
                when (action) {
                    HomeAction.Expense -> line(5f, 12f, 19f, 12f)
                    HomeAction.Income -> {
                        line(5f, 12f, 19f, 12f)
                        line(12f, 5f, 12f, 19f)
                    }
                    HomeAction.Fixed -> {
                        line(4f, 8f, 20f, 8f)
                        line(16f, 4f, 20f, 8f)
                        line(16f, 12f, 20f, 8f)
                        line(20f, 16f, 4f, 16f)
                        line(8f, 12f, 4f, 16f)
                        line(8f, 20f, 4f, 16f)
                    }
                    HomeAction.Limits -> {
                        drawArc(tint, 145f, 250f, false, Offset(3 * unit, 3 * unit),
                            Size(18 * unit, 18 * unit), style = Stroke(stroke, cap = StrokeCap.Round))
                        line(12f, 13f, 16f, 8f)
                    }
                }
            }
        }
        Text(label, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun BudgetDial(status: HomeStatus, mascot: MascotPresentation?, emptyMonth: Boolean) {
    val progress = animateFloatAsState(if (emptyMonth) 1f else status.arc, tween(380), label = "Disponível")
    val track = MaterialTheme.colorScheme.surface
    val accent = if (status.balance < 0) AlfaTokens.Deficit else AlfaTokens.Accent
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val diameter = ((maxWidth + AlfaTokens.ScreenPadding * 2) * .66f).coerceAtMost(maxWidth).coerceAtMost(294.dp)
        val avatarSize = diameter * .46f
        Box(Modifier.size(diameter, diameter * .873f), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.matchParentSize()) {
                val stroke = 12.dp.toPx()
                val inset = stroke / 2
                val area = Size(size.width - stroke, size.width - stroke)
                val style = Stroke(width = stroke, cap = StrokeCap.Round)
                drawArc(track, 135f, 270f, false, Offset(inset, inset), area, style = style)
                if (progress.value > 0f) {
                    drawArc(accent, 135f, 270f * progress.value,
                        false, Offset(inset, inset), area, style = style)
                }
            }
            if (mascot != null) MascotAvatar(
                mascot, Modifier.offset(y = (diameter - avatarSize) / 2).size(avatarSize), framed = false,
            )
        }
    }
}
