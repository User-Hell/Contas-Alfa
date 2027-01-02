package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.shape.RoundedCornerShape
import br.com.contasalfa.app.incomeAccent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import br.com.contasalfa.finance.CardCreditExposure
import br.com.contasalfa.finance.ForecastComponent
import br.com.contasalfa.finance.forecastComponents
import br.com.contasalfa.data.HomeLimitStyle
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.FinancialCalendar
import br.com.contasalfa.finance.MonthlyBudget
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.limitUsageRatio
import java.time.LocalDate

@Composable
internal fun HomeInvoiceAndMetrics(
    budget: MonthlyBudget,
    invoiceTotal: Long,
    invoiceOutstanding: Long,
    exposure: CardCreditExposure?,
    onCards: () -> Unit,
    onFixed: () -> Unit,
    compact: Boolean = false,
    onSpending: () -> Unit,
) {
    val invoice: @Composable (Modifier) -> Unit = { slot ->
        Surface(onClick = onCards, modifier = slot,
            color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Fatura do mês", style = MaterialTheme.typography.labelMedium)
                val utilization = exposure?.utilization
                if (compact) {
                    val colors = MaterialTheme.colorScheme
                    Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                        if (utilization == null) {
                            Canvas(Modifier.size(76.dp)) {
                                drawCircle(colors.outlineVariant,
                                    radius = (size.minDimension - 5.dp.toPx()) / 2,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(5.dp.toPx()))
                            }
                        } else CircularProgressIndicator(
                            progress = { utilization.coerceIn(0f, 1f) },
                            modifier = Modifier.size(76.dp).semantics { contentDescription = "Crédito comprometido" },
                            strokeWidth = 5.dp,
                            color = if ((exposure?.excessCents ?: 0L) > 0L) colors.error else colors.primary,
                            trackColor = colors.outlineVariant,
                        )
                        Text(if (utilization == null) "—" else "${(utilization * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge)
                    }
                    Text(formatMoney(invoiceTotal),color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleMedium)
                } else {
                    Text(formatMoney(invoiceTotal),color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleMedium)
                    if (utilization != null) CircularProgressIndicator(
                        progress = { utilization.coerceIn(0f, 1f) },
                        modifier = Modifier.size(44.dp),
                    )
                }
                if (utilization != null) Text(
                    "${(utilization * 100).toInt()}% de ${formatMoney(requireNotNull(exposure?.limitCents))}",
                    style = MaterialTheme.typography.labelSmall,
                )
                if (!compact) Text("Em aberto: ${formatMoney(invoiceOutstanding)}",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    val metrics: @Composable (Modifier) -> Unit = { slot ->
        Column(slot, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeMetric("Disponível por dia", formatMoney(budget.availability.dailyCents), onSpending)
            HomeMetric("Compromissos", "${budget.paymentsSettled} de ${budget.paymentCount} pagos", onFixed) {
                val progress = if (budget.paymentCount > 0)
                    (budget.paymentsSettled.toFloat() / budget.paymentCount).coerceIn(0f, 1f) else 0f
                val colors = MaterialTheme.colorScheme
                val positive = incomeAccent()
                if (budget.paymentCount in 1..12) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(budget.paymentCount) { index ->
                            Box(Modifier.weight(1f).height(5.dp).background(
                                if (index < budget.paymentsSettled) positive else colors.outlineVariant,
                                RoundedCornerShape(3.dp),
                            ))
                        }
                    }
                } else LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(),
                    color = positive, trackColor = colors.outlineVariant)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth / LocalDensity.current.fontScale < 280.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                invoice(Modifier.fillMaxWidth())
                metrics(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                invoice(Modifier.weight(1f))
                metrics(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun HomeAgendaMetrics(
    budget: MonthlyBudget,
    invoiceTotal: Long,
    onCards: () -> Unit,
    onLimits: () -> Unit,
    onFixed: () -> Unit,
    onSpending: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeMetric("Cartões", formatMoney(invoiceTotal), onCards, Modifier.weight(1f))
        HomeMetric("Limite restante", budget.limitRemainingCents?.let(::formatMoney) ?: "Sem limite",
            onLimits, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeMetric("Fixos em aberto", "${budget.paymentCount - budget.paymentsSettled}",
            onFixed, Modifier.weight(1f))
        HomeMetric("Disponível por dia", formatMoney(budget.availability.dailyCents),
            onSpending, Modifier.weight(1f))
    }
}

@Composable
private fun HomeMetric(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    indicator: @Composable () -> Unit = {},
) {
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label,color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
            Text(value,color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleMedium)
            indicator()
        }
    }
}

@Composable
internal fun HomeCategoryLimits(
    usage: List<Pair<CategoryLimit, Long>>,
    style: HomeLimitStyle,
    onLimits: () -> Unit,
) {
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("Limites do mês", Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.titleSmall)
            ContextAction(onClick = onLimits) { Text("Ajustar") }
        }
        if (usage.isEmpty()) Text("Nenhum limite configurado.")
        when (style) {
        HomeLimitStyle.RINGS -> {
            BoxWithConstraints(Modifier.fillMaxWidth().testTag("home-limit-grid")) {
                val columns = ((maxWidth + 8.dp) / (100.dp * LocalDensity.current.fontScale + 8.dp)).toInt().coerceIn(1, 4)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    usage.chunked(columns).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { (limit, used) ->
                                val colors = MaterialTheme.colorScheme
                                val progress = limitUsageRatio(used, limit.cents)
                                val excess = used > limit.cents
                                val tint = if (excess) colors.error else colors.primary
                                Column(Modifier.weight(1f).testTag("home-limit-${limit.name}")
                                    .semantics(mergeDescendants = true) {}
                                    .background(if (excess) colors.errorContainer.copy(alpha = .36f) else colors.surfaceContainerHigh,
                                        RoundedCornerShape(14.dp)).padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CircularProgressIndicator(progress = { progress.coerceIn(0f, 1f) },
                                        modifier = Modifier.size(38.dp), color = tint)
                                    Text(limit.name, style = MaterialTheme.typography.labelMedium)
                                    Text(formatMoney(used), style = MaterialTheme.typography.labelLarge, color = tint)
                                    Text("de ${formatMoney(limit.cents)}", style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant)
                                    if (excess) Text("Excedido", style = MaterialTheme.typography.labelSmall, color = colors.error)
                                }
                            }
                            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        HomeLimitStyle.BARS -> usage.forEach { (limit, used) ->
            OverviewLine(limit.name, "", "${formatMoney(used)} / ${formatMoney(limit.cents)}")
            LinearProgressIndicator(progress = { limitUsageRatio(used, limit.cents).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth())
        }
        HomeLimitStyle.SEGMENTS, HomeLimitStyle.COMPACT -> if (usage.isNotEmpty()) {
            val totals = br.com.contasalfa.finance.categoryLimitTotals(usage.map { (limit, used) -> limit.cents to used })
            OverviewLine("Uso dos limites", "", "${formatMoney(totals.used)} / ${formatMoney(totals.effective)}")
            if (style == HomeLimitStyle.COMPACT) {
                LinearProgressIndicator(progress = { limitUsageRatio(totals.used, totals.effective).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth())
            } else {
                val colors = MaterialTheme.colorScheme
                val palette = listOf(colors.primary, colors.secondary, colors.tertiary)
                Row(Modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    usage.forEachIndexed { index, (limit, used) ->
                        if (used > 0L) Box(Modifier.weight(used.toFloat()).height(10.dp)
                            .background(if (used > limit.cents) colors.error else palette[index % palette.size]))
                    }
                    if (totals.remaining > 0L) Box(Modifier.weight(totals.remaining.toFloat()).height(10.dp)
                        .background(colors.surfaceVariant))
                }
                usage.forEachIndexed { index, (limit, used) ->
                    Text("${limit.name} · ${formatMoney(used)}", style = MaterialTheme.typography.labelMedium,
                        color = if (used > limit.cents) colors.error else palette[index % palette.size])
                }
            }
        } else Unit
        }
    }
}

@Composable
internal fun HomeAgenda(
    calendar: FinancialCalendar?,
    compact: Boolean,
    onCalendar: () -> Unit,
    onDay: (LocalDate) -> Unit,
    listMode: Boolean = false,
    onListMode: (Boolean) -> Unit = {},
) {
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(if (compact) "Agenda compacta" else "Agenda do mês", style = MaterialTheme.typography.titleMedium)
            ContextAction(onClick = onCalendar) { Text("Calendário") }
        }
        if (!compact) AlfaSegments(listOf("Mensal", "Compromissos"), if (listMode) 1 else 0) { onListMode(it == 1) }
        if (calendar == null) {
            Text("Carregando agenda…")
        } else if (compact || listMode) {
            val events = remember(calendar) {
                (calendar.weeks.flatten().filterNotNull().flatMap { it.events } + calendar.undated)
                    .filter { !it.includedInInvoice && (it.remainingCents ?: 0L) > 0L }
                    .sortedWith(compareBy({ it.date == null }, { it.date }, { it.title }))
            }
            if (events.isEmpty()) Text("Nenhum compromisso em aberto nesta competência.")
            val formatter = remember { java.time.format.DateTimeFormatter.ofPattern("dd/MM") }
            (if (compact) events.take(3) else events).forEach { event ->
                val date = event.date?.format(formatter) ?: "Sem data"
                OverviewLine(event.title, if (event.overdue) "$date · Atrasado" else date,
                    formatMoney(requireNotNull(event.remainingCents)))
            }
        } else {
            val today = br.com.contasalfa.DemoEnvironment.today()
            val initial = if (today in calendar.period) today else calendar.period.start
            var selected by rememberSaveable(calendar.period.start.toString()) { mutableStateOf(initial.toString()) }
            val date = LocalDate.parse(selected)
            FinancialCalendarGrid(calendar.weeks, date, today) { selected = it.toString() }
            val day = calendar.weeks.flatten().firstOrNull { it?.date == date }
            val events = day?.events.orEmpty().filterNot { it.includedInInvoice }
            if (events.isEmpty()) Text("Nenhum evento financeiro neste dia.")
            events.take(4).forEach { event ->
                OverviewLine(event.title, if (event.remainingCents != null) "Vencimento" else "Realizado",
                    formatMoney(event.amountCents))
            }
            androidx.compose.material3.FilledTonalButton(onClick = { onDay(date) }) { Text("Ver extrato do dia") }
        }
    }
}

@Composable
internal fun HomeForecastChart(budget: MonthlyBudget, essential: Boolean = false) {
    val amounts = if (essential) listOf(
        "Entradas" to budget.receivedIncomeCents,
        "Fixos" to -budget.realizedFixedCents,
        "Aberto" to -budget.periodOpenObligationsCents,
        "Dia a dia" to -(budget.cashExpenseCents - budget.realizedFixedCents),
        "Previsto" to budget.plannedBalanceCents,
    ) else budget.forecastComponents().map { (component, cents) ->
        val label = when (component) {
            ForecastComponent.RECEIVED -> "Entradas recebidas"
            ForecastComponent.EXPECTED -> "Entradas previstas"
            ForecastComponent.FIXED_PAID -> "Fixos pagos"
            ForecastComponent.OTHER_OBLIGATIONS_PAID -> "Parcelas e faturas pagas"
            ForecastComponent.OTHER_EXPENSES -> "Demais despesas realizadas"
            ForecastComponent.OPEN -> "Obrigações em aberto no período"
            ForecastComponent.BALANCE -> "Saldo previsto"
        }
        label to cents
    }
    // In Essencial the open bills start at the actual balance, independently of the daily spending bar.
    val levels = if (essential) listOf(0L, budget.receivedIncomeCents,
        budget.receivedIncomeCents - budget.realizedFixedCents, budget.realBalanceCents,
        budget.realBalanceCents - budget.periodOpenObligationsCents)
    else amounts.dropLast(1).runningFold(0L) { running, (_, delta) -> running + delta }
    val lower = minOf(0L, levels.min(), budget.plannedBalanceCents)
    val upper = maxOf(1L, levels.max(), budget.plannedBalanceCents)
    val colors = MaterialTheme.colorScheme
    val incomeTint = incomeAccent()
    var focused by rememberSaveable(essential) { mutableStateOf(amounts.lastIndex) }
    Box(Modifier.fillMaxWidth().height(if (essential) 86.dp else 116.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val slot = size.width / amounts.size
            fun y(cents: Long) = size.height * ((upper.toDouble() - cents) / (upper.toDouble() - lower)).toFloat()
            drawLine(colors.outlineVariant, Offset(0f, y(0)), Offset(size.width, y(0)))
            amounts.forEachIndexed { index, (_, delta) ->
                val total = index == amounts.lastIndex
                val step = if (essential && index in 2..3) 5 - index else index
                val start = if (total) 0L else levels[step]
                val end = if (total) budget.plannedBalanceCents else levels[step + 1]
                val left = slot * (index + if (essential) .17f else .2f)
                val tint = when {
                    total -> colors.primary
                    essential && index == 2 -> androidx.compose.ui.graphics.Color(0xFFB58641)
                    essential && index == 0 -> incomeTint
                    essential -> androidx.compose.ui.graphics.Color(0xFFAA4A72)
                    delta < 0 -> colors.error
                    else -> colors.secondary
                }
                val barWidth = slot * (if (essential) .66f else .6f)
                val barHeight = kotlin.math.abs(y(end) - y(start)).coerceAtLeast(2.dp.toPx())
                val radius = minOf(5.dp.toPx(), barWidth / 2, barHeight / 2)
                drawRoundRect(
                    color = tint.copy(alpha = if (index == focused) 1f else .62f),
                    topLeft = Offset(left, minOf(y(start), y(end)).coerceAtMost(size.height - barHeight)),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(radius),
                )
                if (essential && total) drawRoundRect(colors.onSurface, Offset(left, minOf(y(start), y(end)).coerceAtMost(size.height - barHeight)), Size(barWidth, barHeight), CornerRadius(radius), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                if (!total && (!essential || index == 0)) drawLine(colors.outline,
                    Offset(left + slot * .6f, y(end)), Offset(left + slot, y(end)),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f)))
            }
        }
        Row(Modifier.matchParentSize()) {
            amounts.forEachIndexed { index, (label, cents) ->
                Box(Modifier.weight(1f).height(if (essential) 86.dp else 116.dp).clickable { focused = index }.semantics {
                    contentDescription = "$label, ${formatMoney(cents)}"
                    selected = index == focused
                })
            }
        }
    }
    if (essential) Row(Modifier.fillMaxWidth()) {
        amounts.forEachIndexed { index, (label, _) ->
            Text(label, Modifier.weight(1f).clickable { focused = index },
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = MaterialTheme.typography.labelSmall)
        }
    }
    val (label, cents) = amounts[focused]
    Text("$label · ${formatMoney(cents)}", style = MaterialTheme.typography.labelMedium)
}
