package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.lerp
import br.com.contasalfa.app.incomeAccent
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.FixedDraft
import br.com.contasalfa.data.LimitIcon
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import br.com.contasalfa.finance.fixedMonthlyTotals
import java.time.YearMonth

@Composable
internal fun FixedCard(
    items: List<FixedCommitment>,
    planning: Boolean,
    onManage: () -> Unit,
    onAdd: () -> Unit,
    onPaid: (String, Boolean) -> Unit,
    onEnd: ((String) -> Unit)? = null,
    statementCents: Long = 0,
    statementPaid: Boolean = false,
    onStatementPaid: (Boolean) -> Unit = {},
    busy: Boolean = false,
    onManageFixed: ((FixedCommitment) -> Unit)? = null,
    onMarkFixed: ((FixedCommitment, Boolean) -> Unit)? = null,
    onManageStatement: (() -> Unit)? = null,
    competence: YearMonth? = null,
) {
    if (items.isEmpty() && statementCents == 0L) {
        ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Calendar, "Sem contas fixas",
            "Cadastre aluguel, internet e outras contas que se repetem.",
            primaryLabel = "Nova conta fixa", onPrimary = onAdd.takeUnless { busy })
        return
    }
    SectionCard {
        SectionHeading(if (planning) "Fixos e salário" else "Fixos por mês", Icons.Default.Refresh,
            if (planning) "Novo" else "Gerenciar", if (planning) onAdd else onManage)
        val monthly = fixedMonthlyTotals(items, statementCents, competence)
        if (planning) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(true, false).forEach { income ->
                Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(12.dp)) {
                        Text(if (income) "Entra por mês" else "Sai por mês",
                            style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(if (income) monthly.incomeCents else monthly.expenseCents),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (statementCents > 0) {
            FixedPaymentRow("Fatura do cartão", formatMoney(statementCents), statementPaid, !busy, onStatementPaid,
                onManagePayment = onManageStatement)
        }
        items.forEach { item ->
            key(item.id, item.competence) {
                val installment = item.installment
                val subtitle = (if (item.income) "+" else "−") + formatMoney(item.cents)
                val detail = listOfNotNull(installment?.let { "Parcela $it" }, subtitle,
                    item.details.takeIf { it.isNotBlank() },
                    item.competence.takeIf { item.overdue }?.let(::monthLabel),
                    item.paidCents.takeIf { it > 0 }?.let { "Registrado ${formatMoney(it)}" }
                ).joinToString(" · ")
                val title = item.name
                FixedPaymentRow(title, detail, item.settled, !busy, { paid ->
                    if (onMarkFixed != null) onMarkFixed(item, paid) else onPaid(item.id, paid)
                }, onEnd = if (onEnd != null && installment == null && !item.overdue) ({ onEnd(item.seriesId) }) else null,
                    overdue = item.overdue, symbol = item.symbol, colorRgb = item.colorRgb, onManagePayment = onManageFixed?.let { manage -> { manage(item) } })
            }
        }
    }
}

@Composable
internal fun FixedPaymentRow(
    name: String, detail: String, paid: Boolean, enabled: Boolean, onPaid: (Boolean) -> Unit,
    onEnd: (() -> Unit)? = null,
    overdue: Boolean = false,
    onManagePayment: (() -> Unit)? = null,
    symbol: LimitIcon? = null,
    colorRgb: Int? = null,
) {
    val colors = MaterialTheme.colorScheme
    val settledColor = incomeAccent()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            paid -> lerp(colors.surface, settledColor, .09f)
            colorRgb != null -> lerp(colors.surface, Color(0xff000000.toInt() or colorRgb), .14f)
            else -> colors.surfaceContainer
        },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            symbol?.let { LimitGlyph(it); Spacer(Modifier.width(8.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(when {
                    paid -> "Pago"
                    overdue -> "Atrasado"
                    else -> "Pendente"
                }, style = MaterialTheme.typography.labelSmall,
                    color = when {
                        paid -> settledColor
                        overdue -> colors.error
                        else -> colors.onSurfaceVariant
                    })
                onManagePayment?.let { manage ->
                    ContextAction(onClick = manage, enabled = enabled, modifier = Modifier.semantics {
                        contentDescription = "Detalhes de $name"
                    }) { Text("Detalhes") }
                }
            }
            Checkbox(
                paid, onPaid, enabled = enabled,
                colors = CheckboxDefaults.colors(checkedColor = settledColor, checkmarkColor = colors.surface),
                modifier = Modifier.semantics {
                    contentDescription = if (paid) "Reabrir pagamento: $name" else "Marcar como pago: $name"
                },
            )
            if (onEnd != null) ContextAction(onClick = onEnd, enabled = enabled) { Text("Encerrar") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FixedDialog(onClose: () -> Unit, initialIncome: Boolean = false, initialSubscription: Boolean = false, entered: List<String> = emptyList(), onSave: (FixedDraft) -> Unit) {
    var name by rememberSaveable { mutableStateOf(entered.firstOrNull().orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(entered.getOrNull(1)?.toLongOrNull()?.let(::moneyInput).orEmpty()) }
    var income by rememberSaveable { mutableStateOf(initialIncome) }
    var subscription by rememberSaveable { mutableStateOf(initialSubscription) }
    var expanded by rememberSaveable { mutableStateOf(entered.drop(2).any { it.isNotBlank() }) }
    var installment by rememberSaveable { mutableStateOf(false) }
    var intervalIndex by rememberSaveable { mutableStateOf(if (initialSubscription && entered.getOrNull(2) == "annual") 4 else 0) }
    var firstDueInput by rememberSaveable { mutableStateOf("") }
    var variableAmount by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    var iconName by rememberSaveable { mutableStateOf<String?>(null) }
    var rgb by rememberSaveable { mutableStateOf<Int?>(null) }
    val symbol = LimitIcon.entries.firstOrNull { it.name == iconName }
    var first by rememberSaveable { mutableStateOf("1") }
    var total by rememberSaveable { mutableStateOf("") }
    var reminder by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(entered.getOrNull(if (initialSubscription) 3 else 2).orEmpty()) }
    var category by rememberSaveable { mutableStateOf("") }
    var starts by rememberSaveable { mutableStateOf("") }
    var card by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf<Int?>(null) }
    val value = parseMoney(amount)
    val firstNumber = first.toIntOrNull()
    val totalNumber = total.toIntOrNull()
    val dueDay = day.toIntOrNull()
    val startMonth = runCatching { java.time.YearMonth.parse(starts.trim()) }.getOrNull()
    val intervalDays = if (!installment) when (intervalIndex) { 5 -> 7; 6 -> 14; else -> null } else null
    val firstDue = if (intervalDays != null) runCatching { java.time.LocalDate.parse(firstDueInput, transactionDateFormat) }
        .getOrNull()?.takeIf { it.year in 1..9989 && it.format(transactionDateFormat) == firstDueInput } else null
    val validStart = if (intervalDays != null) firstDue != null
        else starts.isBlank() || startMonth?.year?.let { it in 1..9989 } == true
    val scheduleValid = !installment ||
        (firstNumber != null && totalNumber != null && totalNumber <= 120 && firstNumber in 1..totalNumber)
    ArcanumSheet(
        onDismissRequest = onClose,
        title = { Text("Novo fixo") },
        text = {
            AlfaSegments(listOf("Gasto", "Receita"), if (income) 1 else 0) { income = it == 1 }
            AlfaField(name, { name = it }, label = { Text("Nome") },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            SheetMoneyField(amount, { amount = it }, if (variableAmount) "Valor estimado por ocorrência" else "Valor previsto")
            FixedToggle("Valor variável", variableAmount) { variableAmount = it }
            if (variableAmount) ReadingNote("Informe o valor efetivo na realização. A estimativa dos próximos períodos é preservada.")
            AlfaField(category, { category = it.take(80) }, label = { Text("Categoria · opcional") },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (!income && !installment) FixedToggle("Assinatura", subscription) { subscription = it }
            DetailSwitch(expanded, true, "Frequência e detalhes") { expanded = !expanded }
            if (!expanded && (!scheduleValid || !validStart ||
                (intervalDays == null && day.isNotBlank() && (dueDay == null || dueDay !in 1..31)) ||
                (!income && (dueDay != null || intervalDays != null) && reminder.isNotBlank() &&
                    reminder.toIntOrNull()?.let { it in 0..30 } != true))) {
                ReadingNote("Abra os detalhes para corrigir a programação.", warning = true)
            }
            if (expanded) {
                FormLabel("Tipo", br.com.contasalfa.app.ArcanumLineIcons.List)
                AlfaSegments(listOf("Recorrente", "Parcelado"), if (installment) 1 else 0) { installment = it == 1 }
                if (installment) {
                    MetricGroup { slot ->
                        FixedNumberField(first, { first = it }, "Parcela atual", slot)
                        FixedNumberField(total, { total = it }, "Total de parcelas", slot)
                    }
                }
                if (!installment) {
                    FormLabel("Periodicidade", br.com.contasalfa.app.ArcanumLineIcons.Repeat)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Mensal", "Bimestral", "Trimestral", "Semestral", "Anual", "Semanal", "Quinzenal")
                            .forEachIndexed { index, label ->
                                FilterChip(selected = intervalIndex == index, onClick = { intervalIndex = index },
                                    label = { Text(label) })
                            }
                    }
                }
                if (intervalDays == null) {
                    AlfaField(starts, { starts = it.take(7) }, label = { Text("Início (AAAA-MM) · opcional") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (!validStart) Text("Informe uma competência no formato AAAA-MM.", color = MaterialTheme.colorScheme.error)
                    FixedNumberField(day, { day = it }, "Dia do mês · opcional")
                    if (day.isNotBlank() && (dueDay == null || dueDay !in 1..31)) {
                        ReadingNote("Escolha um dia de 1 a 31.", warning = true)
                    }
                } else {
                    AlfaField(firstDueInput, { firstDueInput = it.take(10) },
                        label = { Text("Primeira ocorrência · DD/MM/AAAA") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (!validStart && firstDueInput.isNotEmpty()) Text("Informe uma data válida.", color = MaterialTheme.colorScheme.error)
                }
                AlfaField(note, { note = it.take(500) }, label = { Text("Observação · opcional") },
                    modifier = Modifier.fillMaxWidth())
                FixedAppearanceFields(name, symbol, rgb, { iconName = it?.name }, { rgb = it })
                if (!income) {
                    if (dueDay != null || intervalDays != null) LeadDaysField(reminder, { reminder = it }, "Dias de antecedência · opcional")
                    Text("Pagamento", style = MaterialTheme.typography.labelLarge)
                    AlfaSegments(listOf("Sem especificar", "Pix", "Cartão"), method ?: 0) { method = it }
                    if (method == 2) {
                        AlfaField(card, { card = it }, { Text("Cartão · opcional") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                    }
                }
            }
        },
        confirmButton = {
            SheetButton(
                onClick = {
                    val payment = if (income) null else when (method) { 1 -> "Pix"; 2 -> "Crédito"; else -> null }
                    onSave(FixedDraft(name.trim(), checkNotNull(value), income, dueDay.takeIf { intervalDays == null },
                        if (payment == null) "" else card, payment,
                        firstNumber.takeIf { installment }, totalNumber.takeIf { installment },
                        reminder.toIntOrNull().takeIf { !income && (dueDay != null || intervalDays != null) },
                        intervalMonths = if (installment || intervalDays != null) 1 else br.com.contasalfa.finance.fixedMonthlyIntervals[intervalIndex],
                        subscription = subscription && !income && !installment,
                        category = category.trim().ifEmpty { null }, starts = startMonth.takeIf { intervalDays == null },
                        intervalDays = intervalDays, firstDue = firstDue, variableAmount = variableAmount, note = note,
                        symbol = symbol, colorRgb = rgb))
                },
                enabled = name.isNotBlank() && value != null && scheduleValid && validStart &&
                    (income || dueDay == null && intervalDays == null || reminder.isBlank() ||
                        reminder.toIntOrNull()?.let { it in 0..30 } == true) &&
                    (intervalDays != null || day.isBlank() || dueDay != null && dueDay in 1..31),
            ) { Text("Salvar fixo") }
        },
        dismissButton = { ContextAction(onClick = onClose) { Text("Cancelar") } },
    )
}

@Composable
private fun FixedNumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    AlfaField(value, { onChange(it.filter(Char::isDigit).take(3)) }, { Text(label) },
        modifier = modifier, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}


@Composable
private fun FixedToggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(14.dp),
        color = if (checked) colors.secondaryContainer else colors.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().toggleable(checked, role = androidx.compose.ui.semantics.Role.Switch,
            onValueChange = change).heightIn(min = 52.dp).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                color = if (checked) colors.onSecondaryContainer else colors.onSurfaceVariant)
            Switch(checked, onCheckedChange = null)
        }
    }
}
