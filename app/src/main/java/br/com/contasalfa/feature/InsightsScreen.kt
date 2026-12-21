package br.com.contasalfa.feature

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import br.com.contasalfa.app.incomeAccent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.CategorySpending
import br.com.contasalfa.finance.FinancialMonth
import br.com.contasalfa.finance.InsightSignal
import br.com.contasalfa.finance.realizedMarginBasisPoints
import br.com.contasalfa.finance.InsightSensitivity
import br.com.contasalfa.finance.InsightDiagnosticDetails
import br.com.contasalfa.finance.MonthlyInsights
import br.com.contasalfa.finance.RecordedSpendingComparison
import br.com.contasalfa.finance.recordedSpendingComparison
import br.com.contasalfa.finance.insightEvidenceHistory
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.comparePaidSpending
import br.com.contasalfa.finance.insightDiagnostics
import br.com.contasalfa.finance.limitUsageRatio
import java.time.LocalDate
import br.com.contasalfa.finance.monthlyInsights
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class InsightScreenData(
    val insights: MonthlyInsights,
    val comparison: RecordedSpendingComparison?,
    val earlierCategories: List<CategorySpending>?,
    val earlierDays: List<br.com.contasalfa.finance.InsightSpendingDay>,
)

@Composable
internal fun InsightsScreen(
    summary: MonthlySummary,
    transactions: List<TransactionEntity>,
    previous: MonthlySummary?,
    onMonthChange: (YearMonth) -> Unit,
    maxMonth: YearMonth,
    onOpenHistory: () -> Unit,
    onOpenTransactions: (category: String?) -> Unit,
    onOpenSimulator: () -> Unit = {},
    onOpenCalendarHabits: (() -> Unit)? = null,
    trend: List<br.com.contasalfa.finance.RealizedMonth> = emptyList(),
    modifier: Modifier = Modifier,
    previousTransactions: List<TransactionEntity>? = null,
    sensitivity: InsightSensitivity = InsightSensitivity(),
    onSaveSensitivity: (InsightSensitivity) -> Unit = {},
    recordedInsights: List<br.com.contasalfa.data.RecordedInsight> = emptyList(),
    onRecordInsights: suspend (List<br.com.contasalfa.data.RecordedInsight>) -> Unit = {},
    onOpenSpendingDay: (LocalDate, String) -> Unit = { _, category -> onOpenTransactions(category) },
    diagnosticDetails: InsightDiagnosticDetails? = null,
    onOpenProtection: (() -> Unit)? = null,
    onOpenCommitments: (() -> Unit)? = null,
    fullTrend: kotlinx.coroutines.flow.Flow<List<br.com.contasalfa.finance.RealizedMonth>>? = null,
    onOpenProjections: (() -> Unit)? = null,
    startsInDiagnostics: Boolean = false,
    startsInSpending: Boolean = false,
    calendar: br.com.contasalfa.finance.FinancialCalendar? = null,
    limitUsage: List<Pair<br.com.contasalfa.data.CategoryLimit, Long>> = emptyList(),
    onEditPlan: (() -> Unit)? = null,
    onBackToSummary: (() -> Unit)? = null,
    onTools: (() -> Unit)? = null,
) {
    val month = summary.month
    val today = br.com.contasalfa.DemoEnvironment.today()
    val budget = calculateMonthlyBudget(summary, today)
    val result = remember(summary, transactions, previous, previousTransactions, today) {
        mutableStateOf<InsightScreenData?>(null)
    }
    LaunchedEffect(result) {
        result.value = withContext(Dispatchers.Default) {
            val current = monthlyInsights(summary, transactions, previous)
            val earlierPeriod = if (previous != null && previousTransactions != null &&
                previous.month == month.minusMonths(1) &&
                previous.financialMonthStartDay == summary.financialMonthStartDay
            ) monthlyInsights(previous, previousTransactions, null) else null
            InsightScreenData(
                current,
                recordedSpendingComparison(summary, current, previous, previousTransactions, today),
                earlierPeriod?.categories,
                earlierPeriod?.dailySpending?.takeLast(7).orEmpty(),
            )
        }
    }
    var configuringSensitivity by rememberSaveable { mutableStateOf(false) }
    if (configuringSensitivity) InsightSensitivityDialog(sensitivity, { configuringSensitivity = false }) {
        onSaveSensitivity(it)
        configuringSensitivity = false
    }
    val evidenceHistory = remember(summary.financialMonthStartDay, today, trend, sensitivity) {
        insightEvidenceHistory(trend, summary.financialMonthStartDay, today, sensitivity)
    }
    val observed = remember(evidenceHistory, summary.financialMonthStartDay, today) {
        evidenceHistory.map { br.com.contasalfa.data.RecordedInsight(summary.financialMonthStartDay, today, it) }
    }
    LaunchedEffect(observed) { onRecordInsights(observed) }
    val archived = remember(recordedInsights, observed, summary.financialMonthStartDay) {
        recordedInsights.filter { it.startDay == summary.financialMonthStartDay &&
            observed.none { current -> current.id == it.id } }.map { it.evidence }
    }
    val trendEvidence = evidenceHistory.filter { it.months.last().month == month }
    var showEvidenceHistory by rememberSaveable { mutableStateOf(false) }
    var expandedOccurrence by rememberSaveable { mutableStateOf<String?>(null) }
    var diagnosticFilter by rememberSaveable { mutableIntStateOf(0) }
    var expandedSignal by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    var view by rememberSaveable { mutableIntStateOf(0) }
    var accumulated by rememberSaveable(month.toString()) { mutableStateOf(true) }
    var selectedCategory by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }

    var section by rememberSaveable(startsInDiagnostics, startsInSpending) {
        mutableIntStateOf(when {
            startsInDiagnostics -> 3
            startsInSpending -> 1
            else -> 0
        })
    }
    val isOverview = section == 0
    br.com.contasalfa.app.HideTabsOnDetail(!isOverview)
    BackHandler(enabled = !isOverview) { section = 0 }
    val dashboard = rememberScreenModules("Situação financeira", "Composição das despesas", "Compromissos e saldo previsto",
        "Saúde do orçamento", "O que merece sua atenção", "Explorar análises")
    FinanceScreen(
        title = null,
        modifier = modifier,
        referencePalette = if (section == 3) ReferencePalette.CALENDAR else ReferencePalette.SWISS,
        scrollKey = section,
    ) {
        if (isOverview) {
            dashboard.Header("Análises") {
                ReferenceHeader(onBackToSummary, onTools) {
                    InsightMonthPicker(month, maxMonth, onMonthChange)
                }
            }
        } else {
            ReferenceHeader({ section = 0 }, onTools) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(when (section) {
                        1 -> "Análise de gastos"
                        2 -> "Evolução financeira"
                        4 -> "Plano × Realidade"
                        else -> "Diagnóstico"
                    }, style = MaterialTheme.typography.labelSmall)
                    InsightMonthPicker(month, maxMonth, onMonthChange)
                }
            }
        }
        if (section == 4) {
            PlanComparison(budget, limitUsage, onEditPlan)
            return@FinanceScreen
        }
        val insights = result.value?.insights
        if (insights == null) {
            Text("Calculando análises…", style = MaterialTheme.typography.bodyMedium)
            return@FinanceScreen
        }
        if (section == 2) {
            val days = remember(month, summary.financialMonthStartDay, transactions) {
                val period = br.com.contasalfa.finance.FinancialMonth(month, summary.financialMonthStartDay)
                br.com.contasalfa.finance.ledgerCalendar(period, transactions).flatten().filterNotNull()
            }
            if (days.any { it.entries.isNotEmpty() }) {
                val series = days.runningFold(0L) { sum, day -> sum + day.incomeCents - day.expenseCents }.drop(1)
                val dates = (listOf(6, 13, 20) + days.lastIndex).filter { it in days.indices }.distinct()
                val peak = dates.maxOf { kotlin.math.abs(series[it].toDouble()) }.coerceAtLeast(1.0)
                FinanceCard(compact = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Evolução e comparação", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        androidx.compose.material3.FilledTonalButton(onClick = { section = 1 }) { Text("Gastos") }
                    }
                    LedgerSeries(series, "Resultado acumulado")
                    dates.forEach { i ->
                        val end = days[i].date
                        val day = end.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", brazil)).removeSuffix(".")
                        LedgerMeasure("Até $day", series[i], peak)
                    }
                }
                FinanceCard(compact = true) {
                    InsightHeading("Entradas e saídas por intervalo")
                    val intervals = dates.flatMapIndexed { index, i ->
                        val slice = days.subList(if (index == 0) 0 else dates[index - 1] + 1, i + 1)
                        val label = "Até ${days[i].date.dayOfMonth}"
                        listOf("$label · Entradas" to slice.sumOf { it.incomeCents },
                            "$label · Saídas" to -slice.sumOf { it.expenseCents })
                    }
                    val maximum = intervals.maxOf { kotlin.math.abs(it.second.toDouble()) }.coerceAtLeast(1.0)
                    intervals.forEach { (label, cents) -> LedgerMeasure(label, cents, maximum) }
                }
            }
            if (trend.isNotEmpty()) RealizedTrend(trend.takeLast(6), fullTrend)
            else FinanceCard {
                InsightHeading("Evolução financeira")
                Text("Nenhum histórico financeiro disponível.")
            }
        }
        if (section == 2) FinanceCard {
            InsightHeading("Comparação mensal")
            val previousMonth = insights.previousMonth
            if (previousMonth != null) {
                val comparison = comparePaidSpending(budget, previousMonth, today)
                InsightAmount("Saídas pagas em ${monthLabel(previousMonth.month).lowercase(brazil)}",
                    comparison.previousCents)
                val change = comparison.differenceCents
                val description = when {
                    change > 0L -> "${formatMoney(change)} a mais neste mês"
                    change < 0L -> "${formatMoney(-change)} a menos neste mês"
                    else -> "Mesmo total de saídas"
                }
                Text(description, style = MaterialTheme.typography.bodyLarge)
            } else {
                Text("Os dados do mês anterior aparecem aqui quando disponíveis.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.FilledTonalButton(onClick = onOpenHistory) { Text("Abrir histórico") }
        }

        val earlier = insights.previousMonth
        val comparable = earlier?.takeIf {
            it.financialMonthStartDay == summary.financialMonthStartDay &&
                FinancialMonth(month, summary.financialMonthStartDay).endExclusive <= today
        }
        val diagnostics = insightDiagnostics(
            budget.realBalanceCents,
            comparable?.let {
                val paid = comparePaidSpending(budget, it, today)
                val earlierBudget = calculateMonthlyBudget(it, today)
                paid.differenceCents.takeIf {
                    (earlierBudget.receivedIncomeCents != 0L || paid.previousCents != 0L) &&
                        sensitivity.matches(paid.previousCents, budget.cashExpenseCents)
                }
            },
            insights.categories,
        )
        val hasDiagnostics = diagnosticDetails?.income != null || diagnosticDetails?.commitments != null ||
            diagnosticDetails?.protection != null || diagnostics.realizedDeficit != null ||
            diagnostics.increaseInPaidSpending != null || diagnostics.largestCategory != null ||
            trendEvidence.isNotEmpty() || evidenceHistory.isNotEmpty() || archived.isNotEmpty()
        if (section == 3 && !hasDiagnostics) {
            ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Diagnostic, "Ainda sem diagnósticos",
                "Eles aparecem quando houver meses encerrados com movimentações.",
                primaryLabel = "Ver movimentações", onPrimary = { onOpenTransactions(null) },
                secondaryLabel = "Sensibilidade dos diagnósticos", onSecondary = { configuringSensitivity = true })
        }
        if (section == 3 && hasDiagnostics) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            var reviewed by rememberSaveable(month.toString()) { mutableStateOf(arrayListOf<String>()) }
            var status by rememberSaveable(month.toString()) { mutableIntStateOf(0) }
            val signals = buildList<Triple<String, String, Int>> {
                diagnosticDetails?.income?.let { add(Triple("income", "Dependência de renda", if (it.paidShortfallWithoutLargestCents > 0L) 1 else 2)) }
                diagnosticDetails?.commitments?.let { add(Triple("commitments", "Rigidez dos compromissos", if (it.commitmentsCents >= it.forecastIncomeCents) 1 else 2)) }
                diagnosticDetails?.protection?.let { add(Triple("protection", "Proteção da Reserva", protectionDiagnosticFilter(diagnosticDetails.protectionChange))) }
                if (diagnostics.realizedDeficit != null) add(Triple("deficit", "Déficit realizado", 1))
                if (diagnostics.increaseInPaidSpending != null) add(Triple("growth", "Aumento das saídas", 1))
                if (diagnostics.largestCategory != null) add(Triple("category", "Maior categoria de saída", 2))
                trendEvidence.forEach { add(Triple(it.signal.name, it.signal.title(), if (it.signal == InsightSignal.DEFICIT_RECOVERY) 3 else 1)) }
            }.filter { (key, _, band) ->
                (diagnosticFilter == 0 || diagnosticFilter == band) && (status == 2 || (key in reviewed) == (status == 1))
            }
            val focused = if (expandedSignal == "closed") null else signals.firstOrNull { it.first == expandedSignal }?.first ?: signals.firstOrNull()?.first
            FinanceCard {
                Text("Diagnóstico financeiro", style = MaterialTheme.typography.titleMedium)
                DiagnosticBreakdown(signals.map { it.third })
                FilterChipRow(listOf("Pendentes", "Revisados", "Todos"), setOf(status)) {
                    status = it
                    expandedSignal = null
                }
                if (signals.isEmpty()) ArcanumEmptyMessage("Nenhum diagnóstico neste recorte.")
                signals.forEach { (key, name, band) ->
                    val active = focused == key
                    val ink = listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary)[(band - 1).coerceIn(0, 2)]
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth().clickable { expandedSignal = if (active) "closed" else key }
                        .padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("●", color = ink)
                        Column(Modifier.weight(1f)) {
                            val label = listOf("Urgente", "Acompanhar", "Estável")[(band - 1).coerceIn(0, 2)]
                            Text(label + if (key in reviewed) " · Revisado" else "", style = MaterialTheme.typography.labelSmall)
                            Text(name, style = MaterialTheme.typography.titleSmall)
                        }
                        Text(if (active) "−" else "+")
                    }
                    if (active) {
            diagnosticDetails?.income?.let { income ->
                val filter = if (income.paidShortfallWithoutLargestCents > 0L) 1 else 2
                if (diagnosticFilter == 0 || diagnosticFilter == filter) {
                    if (focused == "income") {
                    FinanceCard {
                        InsightHeading("Dependência de renda")
                        InsightBar(income.largest.cents, income.receivedCents, MaterialTheme.colorScheme.tertiary)
                        InsightAmount(income.largest.title, income.largest.cents)
                        InsightAmount("Receitas recebidas", income.receivedCents)
                        val share = limitUsageRatio(income.largest.cents, income.receivedCents) * 100
                        Text(String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f%% das entradas na maior origem", share))
                        InsightAmount("Receitas lançadas fora de recorrências", income.unscheduledCents)
                        if (income.paidShortfallWithoutLargestCents > 0L) {
                            InsightAmount("Saídas descobertas sem a maior origem", income.paidShortfallWithoutLargestCents)
                        }
                        Text("A participação usa apenas as receitas recebidas na competência.")
                        androidx.compose.material3.FilledTonalButton(onClick = { onOpenTransactions(null) }) { Text("Ver lançamentos do mês") }
                    }
                    }
                }
            }
            diagnosticDetails?.commitments?.let { commitments ->
                val filter = if (commitments.commitmentsCents >= commitments.forecastIncomeCents) 1 else 2
                if (diagnosticFilter == 0 || diagnosticFilter == filter) {
                    if (focused == "commitments") {
                    FinanceCard {
                        InsightHeading("Rigidez dos compromissos")
                        InsightBar(commitments.commitmentsCents, commitments.forecastIncomeCents, MaterialTheme.colorScheme.primary)
                        InsightAmount("Fixos, faturas e parcelas planejados", commitments.commitmentsCents)
                        InsightAmount("Receitas recebidas e previstas", commitments.forecastIncomeCents)
                        if (commitments.forecastIncomeCents > 0L) {
                            val share = limitUsageRatio(commitments.commitmentsCents, commitments.forecastIncomeCents) * 100
                            Text(String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f%% das entradas", share))
                        } else Text("Sem receita prevista para calcular a proporção.")
                        onOpenCommitments?.let { open ->
                            androidx.compose.material3.FilledTonalButton(onClick = open) { Text("Ver compromissos no Calendário") }
                        }
                    }
                    }
                }
            }
            diagnosticDetails?.protection?.let { protection ->
                val change = diagnosticDetails.protectionChange
                val filter = protectionDiagnosticFilter(change)
                if (diagnosticFilter == 0 || diagnosticFilter == filter) {
                    if (focused == "protection") {
                    InsightHeading("Proteção da Reserva")
                    val previousCoverage = diagnosticDetails.previousProtection?.coverage?.toFloat()
                    val currentCoverage = protection.coverage?.toFloat()
                    if (previousCoverage != null && currentCoverage != null &&
                        previousCoverage.isFinite() && currentCoverage.isFinite()) {
                        val chartColor = incomeAccent()
                        val background = MaterialTheme.colorScheme.surfaceContainerHigh
                        Surface(shape = MaterialTheme.shapes.medium, color = background) {
                            Canvas(Modifier.fillMaxWidth().height(58.dp).padding(10.dp)) {
                                val scale = maxOf(previousCoverage, currentCoverage, 1f)
                                val start = Offset(0f, size.height * (1f - (previousCoverage / scale).coerceIn(0f, 1f)))
                                val end = Offset(size.width, size.height * (1f - (currentCoverage / scale).coerceIn(0f, 1f)))
                                drawLine(chartColor, start, end, strokeWidth = 2.dp.toPx())
                                drawCircle(chartColor, 3.dp.toPx(), start)
                                drawCircle(chartColor, 3.dp.toPx(), end)
                            }
                        }
                    }
                    run {
                        Text(protection.date.format(transactionDateFormat))
                        InsightAmount("Saldo protegido", protection.balanceCents)
                        protection.essentialCents?.let { InsightAmount("Custo essencial da referência", it) }
                        val coverage = protection.coverage?.stripTrailingZeros()?.toPlainString()?.replace('.', ',')
                        Text(coverage?.let { "$it meses de cobertura" } ?: "Cobertura indisponível sem custo essencial positivo.")
                        diagnosticDetails.previousProtection?.let { previous ->
                            val months = previous.coverage?.stripTrailingZeros()?.toPlainString()?.replace('.', ',')
                            if (months != null && change != null) {
                                val state = when {
                                    change < 0 -> "A cobertura diminuiu"
                                    change > 0 -> "A cobertura aumentou"
                                    else -> "A cobertura se manteve"
                                }
                                Text("$state desde ${previous.date.format(transactionDateFormat)} ($months meses).")
                            }
                        }
                        onOpenProtection?.let { open ->
                            androidx.compose.material3.FilledTonalButton(onClick = open) { Text("Ver Reserva atual") }
                        }
                    }
                    }
                }
            }
            if (diagnosticFilter == 0 || diagnosticFilter == 1) {
                diagnostics.realizedDeficit?.let {
                    if (focused == "deficit") {
                    InsightAmount("Déficit no resultado realizado", it)
                    }
                }
                diagnostics.increaseInPaidSpending?.let {
                    if (focused == "growth") {
                    InsightAmount("Aumento nas saídas pagas frente ao mês anterior", it)
                    }
                }
            }
            if (diagnosticFilter == 0 || diagnosticFilter == 2) {
                diagnostics.largestCategory?.let { leading ->
                    if (focused == "category") {
                    InsightAmount("Maior categoria de saída · ${leading.category}", leading.cents)
                    androidx.compose.material3.FilledTonalButton(onClick = { onOpenTransactions(leading.category) }) { Text("Ver lançamentos da categoria") }
                    }
                }
            }
            trendEvidence.forEach { evidence ->
                val recovery = evidence.signal == InsightSignal.DEFICIT_RECOVERY
                val evidenceFilter = if (recovery) 3 else 1
                if (diagnosticFilter == 0 || diagnosticFilter == evidenceFilter) {
                    if (focused == evidence.signal.name) {                        Text(
                            when (evidence.signal) {
                                InsightSignal.SPENDING_GROWTH -> "Saídas pagas em competências encerradas."
                                InsightSignal.MARGIN_EROSION -> "Resultado realizado dividido pela receita recebida. Três competências com margem positiva em queda."
                                else -> "Receitas recebidas menos saídas pagas em competências encerradas."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        evidence.months.forEach { sample ->
                            InsightEvidenceLine(evidence.signal, sample)
                        }
                        androidx.compose.material3.FilledTonalButton(onClick = onOpenHistory) { Text("Ver histórico financeiro") }
                    }
                }
            }
                        androidx.compose.material3.FilledTonalButton(onClick = {
                            reviewed = ArrayList(if (key in reviewed) reviewed - key else reviewed + key)
                            expandedSignal = null
                        }) { Text(if (key in reviewed) "Voltar para pendentes" else "Marcar como revisado") }
                    }
                }
            }
            DiagnosticFilterTabs(diagnosticFilter) { diagnosticFilter = it }
            androidx.compose.material3.OutlinedButton(onClick = { configuringSensitivity = true }) { Text("Sensibilidade") }

            TextButton(onClick = { showEvidenceHistory = !showEvidenceHistory }) {
                Text(if (showEvidenceHistory) "Ocultar histórico de diagnósticos" else "Histórico de diagnósticos")
            }
            if (showEvidenceHistory) {
                Text("Ocorrências registradas nas competências encerradas. Os valores de consultas anteriores permanecem disponíveis.",
                    style = MaterialTheme.typography.bodySmall)
                val history = (evidenceHistory + archived).sortedByDescending { it.months.last().month }.filter {
                    diagnosticFilter == 0 ||
                        diagnosticFilter == if (it.signal == InsightSignal.DEFICIT_RECOVERY) 3 else 1
                }
                if (history.isEmpty()) Text("Nenhuma ocorrência com evidência neste recorte.")
                history.forEach { occurrence ->
                    val competence = occurrence.months.last().month
                    val key = "$competence:${occurrence.signal.name}"
                    TextButton(onClick = { expandedOccurrence = key.takeUnless { it == expandedOccurrence } }) {
                        Text("${monthLabel(competence)} · ${occurrence.signal.title()}")
                    }
                    if (expandedOccurrence == key) {
                        occurrence.months.forEach { sample ->
                            InsightEvidenceLine(occurrence.signal, sample)
                        }
                        if (competence != month) TextButton(onClick = { onMonthChange(competence) }) {
                            Text("Abrir competência")
                        }
                    }
                }
            }
        }
        if (section == 1) {
            AlfaSegments(listOf("Por categoria", "Por semana", "Gastos"), view) { view = it }
            if (view == 0) {
                val colors = MaterialTheme.colorScheme
                Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                    color = if (colors.background.luminance() < .5f) Color(0xFF352630)
                        else androidx.compose.ui.graphics.lerp(colors.surface, colors.error, .08f)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Despesas realizadas", color = colors.error, style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(budget.cashExpenseCents), style = MaterialTheme.typography.headlineMedium)
                        Text("${insights.recordedExpenses} movimentações no mês", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        @Composable fun CompositionChart() {
            FinanceCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    InsightHeading(if (isOverview) "Composição das despesas" else "Onde você gasta")
                    if (isOverview) androidx.compose.material3.FilledTonalButton(onClick = { section = 1 }) { Text("Gastos") }
                }
                if (insights.categories.isEmpty()) {
                    Text("Nenhuma saída lançada neste mês.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val buckets = if (isOverview) emptyList() else limitUsage.mapNotNull { (limit, used) ->
                        if (used > 0L) CategorySpending(limit.name, used, 0) else null
                    }
                    val chartCategories = buckets.ifEmpty { insights.categories.filter { it.cents > 0 } }
                    val total = chartCategories.sumOf { it.cents }
                    val selected = chartCategories.firstOrNull { it.category == selectedCategory }
                    if (total > 0) {
                        val colors = MaterialTheme.colorScheme
                        val palette = if (br.com.contasalfa.app.LocalReferenceSwatch.current != null) listOf(
                            colors.primary, Color(0xFF319975), Color(0xFF3B82F6), Color(0xFF7354F5), Color(0xFFA17927), Color(0xFFC55078)
                        ) else listOf(colors.primary, colors.tertiary, colors.secondary, colors.error, colors.outline)
                        val select: (String) -> Unit = { name ->
                            selectedCategory = name.takeUnless { it == selectedCategory }
                        }
                        val donut: @Composable () -> Unit = {
                            SpendingDonut(chartCategories, total, selected, palette, select)
                        }
                        if (isOverview) {
                            val ranked = chartCategories.sortedByDescending { it.cents }
                            if (!accumulated) {
                                val focus = selected ?: ranked.first()

                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    SpendingDonut(chartCategories, total, focus, palette, select, percentage = true)
                                    Column(Modifier.weight(1f)) {
                                        ranked.forEach { category ->
                                            val index = chartCategories.indexOf(category)
                                            val highlighted = category == focus
                                            Row(Modifier.fillMaxWidth()
                                                .border(1.dp, if (highlighted) colors.primary else Color.Transparent,
                                                    androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                                .clickable { select(category.category) }.padding(horizontal = 6.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(Modifier.size(7.dp).background(palette[index % palette.size],
                                                    androidx.compose.foundation.shape.CircleShape))
                                                Text(category.category.ifBlank { "Sem categoria" }, Modifier.weight(1f),
                                                    style = MaterialTheme.typography.labelSmall)
                                                Text(formatMoney(category.cents), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                                TextButton(onClick = { accumulated = true }) { Text("Participação acumulada") }
                            } else {

                            val visible = ranked.take(10)
                            val curve = visible.runningFold(0L) { sum, entry -> sum + entry.cents }.drop(1)
                            val focus = selected ?: ranked.first()
                            Text("Total de despesas", style = MaterialTheme.typography.labelMedium)
                            Text(formatMoney(total), style = MaterialTheme.typography.headlineLarge)
                            Text("Participação acumulada", style = MaterialTheme.typography.labelMedium)
                            Row {
                                Column(Modifier.width(36.dp).height(112.dp).padding(vertical = 2.dp),
                                    verticalArrangement = Arrangement.SpaceBetween) {
                                    listOf(100, 75, 50, 25, 0).forEach { Text("$it%", style = MaterialTheme.typography.labelSmall) }
                                }
                            Canvas(Modifier.weight(1f).height(112.dp)
                                .pointerInput(visible, selectedCategory) {
                                    detectTapGestures { tap ->
                                        val edge = 8.dp.toPx()
                                        val fraction = ((tap.x - edge) / (size.width - 2 * edge).coerceAtLeast(1f)).coerceIn(0f, 1f)
                                        select(visible[Math.round(fraction * visible.lastIndex)].category)
                                    }
                                }.semantics {
                                contentDescription = "Curva acumulada de despesas por categoria"
                            }) {
                                val pad = 8.dp.toPx()
                                val height = size.height - 2 * pad
                                fun point(index: Int): Offset = Offset(
                                    pad + index * (size.width - 2 * pad) / (curve.size - 1).coerceAtLeast(1),
                                    pad + height * (1 - curve[index].toDouble() / total).toFloat(),
                                )
                                for (level in 0..4) {
                                    val y = pad + height * level / 4
                                    drawLine(colors.outline, Offset(pad, y), Offset(size.width - pad, y), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f, 4f)))
                                }
                                curve.indices.forEach { index ->
                                    val point = point(index)
                                    if (index > 0) {
                                        val previous = point(index - 1)
                                        val step = Offset(point.x, previous.y)
                                        drawLine(colors.primary, previous, step, 2.dp.toPx())
                                        drawLine(colors.primary, step, point, 2.dp.toPx())
                                    }
                                    drawCircle(if (visible[index] == focus) colors.onSurface else colors.primary, if (visible[index].category == focus.category) 6.dp.toPx() else 4.dp.toPx(), point)
                                }
                            }
                            }
                            Row(Modifier.fillMaxWidth().padding(start = 36.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                visible.indices.forEach { Text("${it + 1}", style = MaterialTheme.typography.labelSmall) }
                            }
                            OverviewLine(focus.category.ifBlank { "Sem categoria" }, "",
                                "${kotlin.math.round(focus.cents.toDouble() / total * 100).toInt()}% do total")
                            ranked.forEachIndexed { index, category ->
                                val name = category.category.ifBlank { "Sem categoria" }
                                val active = category == focus
                                Row(Modifier.fillMaxWidth()
                                    .background(if (active) colors.primary.copy(alpha = .10f) else Color.Transparent,
                                        androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                    .clickable { select(category.category) }
                                    .padding(horizontal = 8.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text("${index + 1}. $name", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                    Text(formatMoney(category.cents), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            androidx.compose.material3.FilledTonalButton(onClick = { accumulated = false }) { Text("Ver anel") }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { donut() }
                                Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    chartCategories.forEachIndexed { index, category ->
                                        Row(Modifier.clickable { select(category.category) }, verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(9.dp).background(palette[index % palette.size], androidx.compose.foundation.shape.CircleShape))
                                            Text(category.category, Modifier.weight(1f).padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall)
                                            Text(formatMoney(category.cents), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                        if (!isOverview && selected != null) androidx.compose.material3.FilledTonalButton(onClick = { selectedCategory = null }) { Text("Ver geral") }
                    }
                }
                if (isOverview) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Entradas  ${formatMoney(budget.receivedIncomeCents)}", Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium)
                    Text("Saídas  ${formatMoney(budget.cashExpenseCents)}", Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium)
                }
                    androidx.compose.material3.FilledTonalButton(onClick = { onOpenTransactions(null) }) { Text("Ver extrato do mês") }
                }
                if (insights.unitemizedCreditCents > 0L) {
                    HorizontalDivider()
                    InsightAmount("Previsão da fatura sem detalhamento", insights.unitemizedCreditCents)
                }
            }
        }
        if (section == 1 && view == 0) {
            CompositionChart()
            CategoryChanges(insights.categories, result.value?.earlierCategories)
            if (insights.categories.isNotEmpty()) FinanceCard {
                InsightHeading("Todas as saídas por categoria")
                val greatest = insights.categories.maxOf { it.cents }
                insights.categories.forEach { category ->
                    InsightCategoryRow(category, greatest) { onOpenTransactions(category.category) }
                }
            }
        } else if (section == 1 && view == 1) {
            WeeklySpendingPace(insights, today, result.value?.earlierDays.orEmpty())
        } else if (section == 1) {
            InsightSpendingPatterns(insights, result.value?.comparison, onOpenSpendingDay)
        }
        if (section == 1) onOpenCalendarHabits?.let {
            androidx.compose.material3.FilledTonalButton(onClick = it) { Text("Ver hábitos no Calendário") }
        }
        if (isOverview) {
            dashboard.visible.forEach { index ->
                androidx.compose.runtime.key(index) {
                    dashboard.Block(index) {
                        when (index) {
                            0 -> {
                                val colors = MaterialTheme.colorScheme
                                FinanceCard {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        InsightHeading("Situação financeira")
                                        androidx.compose.material3.FilledTonalButton(onClick = { section = 2 }) { Text("Evolução") }
                                    }
                                    Text("Saldo realizado", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                    Text(formatMoney(budget.realBalanceCents), style = MaterialTheme.typography.headlineLarge,
                                        color = if (budget.realBalanceCents < 0) colors.error else colors.onSurface)
                                    val daily = remember(summary.financialMonthStartDay, month, transactions) {
                                        val period = br.com.contasalfa.finance.FinancialMonth(month, summary.financialMonthStartDay)
                                        br.com.contasalfa.finance.ledgerCalendar(period, transactions).flatten().filterNotNull()
                                            .runningFold(0L) { total, day -> total + day.incomeCents - day.expenseCents }.drop(1)
                                    }
                                    LedgerSeries(daily, "Fluxo acumulado por dia")
                                }
                            }
                            1 -> {
                                CompositionChart()
                            }
                            2 -> {
                                FinanceCard {
                                    InsightHeading("Compromissos e saldo previsto")
                                    ReferenceCommitmentClock(calendar)
                                    OverviewLine("Em aberto", "", formatMoney(budget.periodOpenObligationsCents))
                                    OverviewLine("Saldo previsto", "", formatMoney(budget.plannedBalanceCents))
                                    onOpenProjections?.let { open ->
                                        androidx.compose.material3.OutlinedButton(onClick = open) { Text("Projeções") }
                                    }
                                    onOpenCommitments?.let { open ->
                                        androidx.compose.material3.OutlinedButton(onClick = open) { Text("Ver calendário") }
                                    }
                                }
                            }
                            3 -> {
                                FinanceCard {
                                    InsightHeading("Saúde do orçamento")
                                    val limits = limitUsage.filter { it.first.cents > 0L }
                                    if (limits.isNotEmpty()) {
                                        val ceiling = limits.sumOf { it.first.cents }
                                        val consumed = limits.sumOf { it.second }
                                        val ratio = consumed.toDouble() / ceiling
                                        val colors = MaterialTheme.colorScheme
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.width(124.dp).height(76.dp), contentAlignment = Alignment.BottomCenter) {
                                                Canvas(Modifier.fillMaxSize()) {
                                                    val line = Stroke(10.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                                    val diameter = size.width - line.width
                                                    val start = Offset(line.width / 2, line.width / 2)
                                                    val area = androidx.compose.ui.geometry.Size(diameter, diameter)
                                                    drawArc(colors.outlineVariant, 180f, 180f, false, start, area, style = line)
                                                    drawArc(if (ratio > 1) colors.error else colors.primary, 180f,
                                                        ratio.coerceIn(0.0, 1.0).toFloat() * 180f, false, start, area, style = line)
                                                }
                                                Text("${kotlin.math.round(ratio * 100).toLong()}%", style = MaterialTheme.typography.titleMedium)
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text("Consumido", style = MaterialTheme.typography.labelSmall)
                                                Text(formatMoney(consumed))
                                                Text("Limite", style = MaterialTheme.typography.labelSmall)
                                                Text(formatMoney(ceiling))
                                            }
                                        }
                                    }
                                    ReferenceBudgetAxes(limitUsage)
                                    ArcanumActionRow("Planejamento × Realidade") { section = 4 }
                                    androidx.compose.material3.OutlinedButton(onClick = { section = 3 }) { Text("Diagnóstico") }
                                }
                            }
                            4 -> {
                                FinanceCard {
                                    val signals = listOfNotNull(diagnostics.realizedDeficit, diagnostics.increaseInPaidSpending,
                                        diagnostics.largestCategory).size + trendEvidence.size
                                    InsightBanner("O que merece sua atenção", "Abrir diagnóstico", { section = 3 },
                                        if (signals == 0) "Nenhum sinal neste recorte." else "$signals sinais neste recorte.")
                                }
                            }
                            5 -> {
                                FinanceCard {
                                    InsightHeading("Explorar análises")
                                    InsightLink("Análise de gastos", Modifier.fillMaxWidth()) { section = 1 }
                                    HorizontalDivider()
                                    InsightLink("Comparar períodos", Modifier.fillMaxWidth()) { section = 2 }
                                    HorizontalDivider()
                                    InsightLink("Simulador financeiro", Modifier.fillMaxWidth(), onOpenSimulator)
                                    HorizontalDivider()
                                    InsightLink("Diagnóstico", Modifier.fillMaxWidth()) { section = 3 }
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }

        }
    }
}

@Composable
private fun SpendingDonut(
    categories: List<CategorySpending>,
    total: Long,
    selected: CategorySpending?,
    palette: List<Color>,
    onSelect: (String) -> Unit,
    percentage: Boolean = false,
) {
    val sweeps = remember(categories, total) {
        categories.map { (it.cents.toDouble() / total * 360).toFloat() }
    }
    val currentSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(if (percentage) 100.dp else 112.dp).pointerInput(categories, sweeps) {
            detectTapGestures { point ->
                val x = point.x - size.width / 2f
                val y = point.y - size.height / 2f
                val radius = size.width / 2f
                val distance = kotlin.math.sqrt(x * x + y * y)
                if (distance !in (radius - 26.dp.toPx())..radius) return@detectTapGestures
                val degrees = (Math.toDegrees(kotlin.math.atan2(y.toDouble(), x.toDouble())) + 450) % 360
                var end = 0f
                for (index in categories.indices) {
                    end += sweeps[index]
                    if (degrees < end) {
                        currentSelect(categories[index].category)
                        break
                    }
                }
            }
        }) {
            var start = -90f
            val stroke = Stroke(if (percentage) 9.dp.toPx() else 13.dp.toPx())
            sweeps.forEachIndexed { index, sweep ->
                val gap = minOf(2f, sweep / 4f)
                drawArc(
                    color = palette[index % palette.size].copy(
                        alpha = if (selected == null || categories[index] == selected) 1f else if (percentage) 1f else .26f,
                    ),
                    startAngle = start + gap / 2,
                    sweepAngle = sweep - gap,
                    useCenter = false,
                    topLeft = Offset(stroke.width / 2, stroke.width / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width),
                    style = stroke,
                )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (percentage && selected != null) {
                Text("${kotlin.math.round(selected.cents.toDouble() / total * 100).toInt()}%",
                    style = MaterialTheme.typography.titleLarge)
                Text("do total", style = MaterialTheme.typography.labelSmall)
            } else {
            Text(formatMoney(selected?.cents ?: total), style = MaterialTheme.typography.labelLarge)
            Text(selected?.let { "${(it.cents.toDouble() / total * 100).toInt()}%" } ?: "Total",
                style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun InsightMetric(
    label: String, value: String, modifier: Modifier,
    history: List<Pair<YearMonth, Long?>>, color: Color,
) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleMedium)
            val known = history.mapNotNull { it.second }
            if (known.size >= 2) {
                Canvas(Modifier.fillMaxWidth().height(32.dp)) {
                    val first = history.first().first
                    val span = java.time.temporal.ChronoUnit.MONTHS.between(first, history.last().first)
                        .coerceAtLeast(1L)
                    val low = known.min().toDouble()
                    val range = known.max().toDouble() - low
                    fun point(month: YearMonth, amount: Long): Offset {
                        val x = size.width * java.time.temporal.ChronoUnit.MONTHS.between(first, month) / span
                        val level = if (range == 0.0) 0.5f else ((amount.toDouble() - low) / range).toFloat()
                        return Offset(x, size.height * (0.9f - 0.8f * level))
                    }
                    history.zipWithNext().forEach { (left, right) ->
                        val start = left.second
                        val end = right.second
                        if (start != null && end != null && right.first == left.first.plusMonths(1)) {
                            drawLine(color, point(left.first, start), point(right.first, end), 2.dp.toPx())
                        }
                    }
                    history.forEach { (month, amount) ->
                        if (amount != null) drawCircle(color, 2.dp.toPx(), point(month, amount))
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightBanner(title: String, action: String, open: () -> Unit, detail: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        androidx.compose.material3.OutlinedButton(onClick = open) { Text(action) }
    }
}

@Composable
private fun InsightLink(label: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(Icons.Default.KeyboardArrowRight, null, Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun InsightMonthPicker(month: YearMonth, maxMonth: YearMonth, onChange: (YearMonth) -> Unit) {
    Surface(shape = AlfaTokens.Pill, color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(month.minusMonths(1)) }) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Mês anterior")
            }
            Text(monthLabel(month).replace(" de ", " "), modifier = Modifier.weight(1f, fill = false), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { onChange(month.plusMonths(1)) }, enabled = month < maxMonth) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Próximo mês")
            }
        }
    }
}

@Composable
private fun InsightHeading(label: String) {
    Text(label, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold)
}

@Composable
private fun InsightAmount(label: String, cents: Long) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(formatMoney(cents), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun InsightCategoryRow(category: CategorySpending, greatest: Long, onOpen: () -> Unit) {
    Surface(onClick = onOpen, shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(category.category.ifBlank { "Sem categoria" }, Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium)
                Text(formatMoney(category.cents), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
            }
            InsightBar(category.cents, greatest)
        }
    }
}

@Composable
private fun WeeklySpendingPace(
    insights: MonthlyInsights,
    today: LocalDate,
    earlierDays: List<br.com.contasalfa.finance.InsightSpendingDay>,
) {
    val weeks = insights.dailySpending.filter { it.date <= today }.chunked(7)
    if (weeks.isEmpty()) {
        FinanceCard { Text("Nenhuma semana registrada nesta competência.") }
        return
    }
    var weekIndex by rememberSaveable(weeks.first().first().date.toString()) {
        mutableIntStateOf(weeks.lastIndex)
    }
    val index = weekIndex.coerceIn(0, weeks.lastIndex)
    val week = weeks[index]
    val previous = (weeks.getOrNull(index - 1) ?: earlierDays).take(week.size)
    val currentTotals = remember(week) { week.runningFold(0L) { sum, day -> sum + day.cents }.drop(1) }
    val priorTotals = remember(previous) { previous.runningFold(0L) { sum, day -> sum + day.cents }.drop(1) }
    var selected by rememberSaveable(week.first().date.toString()) { mutableIntStateOf(week.lastIndex) }
    val dayIndex = selected.coerceIn(0, week.lastIndex)
    val current = currentTotals[dayIndex]
    val prior = priorTotals.getOrNull(dayIndex)
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val dateFormat = remember { java.time.format.DateTimeFormatter.ofPattern("dd/MM") }

    FinanceCard {
        InsightHeading("Gastos por semana")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { weekIndex = index - 1 }, enabled = index > 0) {
                Icon(Icons.Default.KeyboardArrowLeft, "Semana anterior")
            }
            Text("${week.first().date.format(dateFormat)} a ${week.last().date.format(dateFormat)}",
                Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = { weekIndex = index + 1 }, enabled = index < weeks.lastIndex) {
                Icon(Icons.Default.KeyboardArrowRight, "Próxima semana")
            }
        }
        Text("Acumulado até ${week[dayIndex].date.format(dateFormat)}", style = MaterialTheme.typography.labelMedium)
        Text(formatMoney(current), style = MaterialTheme.typography.headlineMedium)
        if (prior != null) {
            val delta = current - prior
            Text("${if (delta > 0) "+" else ""}${formatMoney(delta)} frente à semana anterior",
                style = MaterialTheme.typography.bodySmall)
        }
        Text(if (prior == null) "Semana selecionada · linha contínua" else
            "Semana selecionada · contínua  /  Semana anterior · tracejada",
            color = muted, style = MaterialTheme.typography.labelSmall)
        val dayLabel = week[dayIndex].date.format(dateFormat)
        val chartDescription = "Gasto acumulado em $dayLabel: ${formatMoney(current)}" +
            (prior?.let { ". Semana anterior: ${formatMoney(it)}" } ?: "")
        val peak = (currentTotals + priorTotals).max().coerceAtLeast(300L)
        val tickSize = peak / 3 + if (peak % 3 == 0L) 0 else 1
        val max = tickSize * 3.0
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.height(142.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                for (tick in 3 downTo 0) {
                    Text(formatMoney(if (tick == 3) max.toLong() else tickSize * tick), color = muted,
                        style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            Canvas(Modifier.weight(1f).height(142.dp)
                .semantics { contentDescription = chartDescription }
                .pointerInput(week) {
                    detectTapGestures { point -> selected = (point.x / size.width * week.size).toInt().coerceIn(0, week.lastIndex) }
                }) {
                val top = 8.dp.toPx()
                val bottom = size.height - top
                val step = size.width / week.size
                fun y(cents: Long) = bottom - (bottom - top) * (cents.toDouble() / max).toFloat()
                repeat(4) { line ->
                    val level = top + (bottom - top) * line / 3
                    drawLine(grid, Offset(0f, level), Offset(size.width, level))
                }
                fun series(totals: List<Long>) = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, bottom)
                    totals.forEachIndexed { day, total ->
                        lineTo(day * step, y(total))
                        lineTo((day + 1) * step, y(total))
                    }
                }
                val marker = (dayIndex + .5f) * step
                drawRect(primary.copy(alpha = .08f), Offset(dayIndex * step, top),
                    androidx.compose.ui.geometry.Size(step, bottom - top))
                if (priorTotals.isNotEmpty()) drawPath(series(priorTotals), muted, style = Stroke(2.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                drawPath(series(currentTotals), primary, style = Stroke(2.dp.toPx()))
                drawCircle(primary, 4.dp.toPx(), Offset(marker, y(current)))
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            week.forEachIndexed { day, entry ->
                Surface(
                    modifier = Modifier.weight(1f).selectable(day == dayIndex, onClick = { selected = day }),
                    color = if (day == dayIndex) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                        Text(entry.date.dayOfMonth.toString(), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        HorizontalDivider()
        InsightAmount("Gasto no dia · $dayLabel", week[dayIndex].cents)
        InsightAmount("Entradas na semana", insights.weeklyFlow[index].incomeCents)
        if (prior != null) {
            InsightAmount("Mesmo dia da semana anterior", previous[dayIndex].cents)
        } else {
            Text("Semana anterior sem dados para comparação.",
                color = muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun InsightBar(
    value: Long,
    scale: Long,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
) {
    val fraction = limitUsageRatio(value, scale).coerceIn(0f, 1f)
    LinearProgressIndicator(progress = { fraction }, color = color,
        modifier = Modifier.fillMaxWidth().height(5.dp).clearAndSetSemantics {})
}

private fun InsightSignal.title() = when (this) {
    InsightSignal.REPEATED_DEFICIT -> "Déficit em competências consecutivas"
    InsightSignal.SPENDING_GROWTH -> "Crescimento consecutivo das saídas pagas"
    InsightSignal.DEFICIT_RECOVERY -> "Resultado voltou ao equilíbrio"
    InsightSignal.MARGIN_EROSION -> "Margem realizada caiu em três competências"
}

@Composable
private fun InsightEvidenceLine(signal: InsightSignal, sample: br.com.contasalfa.finance.RealizedMonth) {
    if (signal == InsightSignal.MARGIN_EROSION) {
        val value = sample.realizedMarginBasisPoints()
        val percent = value?.let { java.math.BigDecimal.valueOf(it, 2).toPlainString().replace('.', ',') + "%" }
        OverviewLine(monthLabel(sample.month), "", percent ?: "Indisponível")
    } else {
        InsightAmount(monthLabel(sample.month),
            if (signal == InsightSignal.SPENDING_GROWTH) sample.cashExpenseCents else sample.realBalanceCents)
    }
}


private fun protectionDiagnosticFilter(change: Int?): Int = when {
    change == null || change == 0 -> 2
    change < 0 -> 1
    else -> 3
}

@Composable
private fun DiagnosticBreakdown(groups: List<Int>) {
    val labels = listOf("Urgente", "Acompanhar", "Estável")
    val colors = listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(colors[i]))
                Text(groups.count { it == i + 1 }.toString(), style = MaterialTheme.typography.titleLarge)
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun DiagnosticFilterTabs(selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("Todos", "Atenção", "Oportunidades", "Positivos").forEachIndexed { index, label ->
            val active = index == selected
            Surface(modifier = Modifier.weight(if (index == 2) 1.5f else 1f).heightIn(min = 44.dp)
                .selectable(active, role = androidx.compose.ui.semantics.Role.RadioButton) { onSelect(index) },
                shape = MaterialTheme.shapes.extraSmall,
                color = if (active) colors.primaryContainer else colors.surfaceContainer) {
                Box(Modifier.padding(horizontal = 3.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                    Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall,
                        color = if (active) colors.onPrimaryContainer else colors.onSurface)
                }
            }
        }
    }
}

@Composable
private fun CategoryChanges(current: List<CategorySpending>, prior: List<CategorySpending>?) {
    var percentage by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val previous = prior.orEmpty().associate { it.category to it.cents }
    val now = current.associate { it.category to it.cents }
    val changes = (now.keys + previous.keys).associateWith { name ->
        (now[name] ?: 0L) - (previous[name] ?: 0L)
    }
    val scale = changes.values.maxOfOrNull { kotlin.math.abs(it.toDouble()) }?.coerceAtLeast(1.0) ?: 1.0
    FinanceCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("O que mudou?", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (!prior.isNullOrEmpty()) androidx.compose.material3.FilledTonalButton(onClick = { percentage = !percentage }) {
                Text(if (percentage) "Em R$" else "Em %")
            }
        }
        if (prior.isNullOrEmpty()) {
            ArcanumEmptyMessage("Sem saídas no mês anterior para comparar.")
        } else changes.forEach { (name, delta) ->
            val base = previous[name] ?: 0L
            val tint = when {
                delta < 0 -> br.com.contasalfa.app.incomeAccent()
                delta > 0 -> colors.error
                else -> colors.onSurfaceVariant
            }
            val value = when {
                !percentage -> (if (delta > 0) "+" else "") + formatMoney(delta)
                base == 0L -> "—"
                else -> (if (delta > 0) "+" else "") + Math.round(100.0 * delta / base) + "%"
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(value, color = tint, style = MaterialTheme.typography.labelMedium)
                }
                Canvas(Modifier.fillMaxWidth().height(14.dp)
                    .background(colors.surfaceVariant, androidx.compose.foundation.shape.RoundedCornerShape(7.dp))) {
                    val dx = (delta / scale * size.width * .48).toFloat()
                    val inset = 2.dp.toPx()
                    if (delta != 0L) drawRoundRect(tint, Offset(center.x + minOf(0f, dx), inset),
                        androidx.compose.ui.geometry.Size(kotlin.math.abs(dx), size.height - 2 * inset),
                        androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
                    drawLine(colors.onSurfaceVariant, Offset(center.x, 0f), Offset(center.x, size.height), 1.5.dp.toPx())
                }
            }
        }
    }
}
