package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import br.com.contasalfa.data.ObligationPayment
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import br.com.contasalfa.finance.parseSettlementMoney
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun ObligationPaymentSheet(
    name: String,
    competence: YearMonth,
    paidCents: Long,
    remainingCents: Long,
    plannedCents: Long,
    settled: Boolean,
    busy: Boolean,
    error: String?,
    onClose: () -> Unit,
    onPayment: (Long, Boolean, LocalDate, String?) -> Unit,
    payments: List<ObligationPayment> = emptyList(),
    onReverse: ((LocalDate) -> Unit)? = null,
    onEditAmount: ((Long) -> Unit)? = null,
    onReviseAmount: ((YearMonth, Long) -> Unit)? = null,
    rateHistory: br.com.contasalfa.data.FixedRateHistory? = null,
    onCancelOccurrence: (() -> Unit)? = null,
    onEditEntry: (() -> Unit)? = null,
    variableAmount: Boolean = false,
    ruleNote: String? = null,
    revisionAfter: YearMonth = competence,
    allowPaymentNote: Boolean = false,
    onEditAppearance: (() -> Unit)? = null,
    fixedIncome: Boolean? = null,
    subscription: Boolean = false,
    occurrenceCents: Long = plannedCents,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var futureChange by rememberSaveable { mutableStateOf(false) }
    var editingPayment by rememberSaveable { mutableStateOf(false) }
    var cancelOccurrence by rememberSaveable { mutableStateOf(false) }
    var closeObligation by rememberSaveable { mutableStateOf(true) }
    val suggested = if (remainingCents > 0 && !variableAmount) moneyInput(remainingCents) else ""
    var amountText by rememberSaveable { mutableStateOf(suggested) }
    var paymentNote by rememberSaveable { mutableStateOf("") }
    var previousAmount by rememberSaveable { mutableStateOf("") }
    var previousDate by rememberSaveable { mutableStateOf("") }
    var previousNote by rememberSaveable { mutableStateOf("") }
    var previousSettlement by rememberSaveable { mutableStateOf(true) }
    var plannedText by rememberSaveable { mutableStateOf(moneyInput(occurrenceCents)) }
    val today = br.com.contasalfa.DemoEnvironment.today()
    var paymentDate by rememberSaveable { mutableStateOf(today.format(transactionDateFormat)) }
    val date = runCatching { LocalDate.parse(paymentDate, transactionDateFormat) }
        .getOrNull()?.takeIf { it.format(transactionDateFormat) == paymentDate }
    val amount = if (closeObligation && !variableAmount) parseSettlementMoney(amountText) else parseMoney(amountText)
    val adjustedPlan = parseMoney(plannedText)
    var firstAffected by rememberSaveable(revisionAfter.toString()) { mutableStateOf(revisionAfter.plusMonths(1).toString()) }
    val effectiveMonth = if (futureChange) runCatching { YearMonth.parse(firstAffected.trim()) }
        .getOrNull()?.takeIf { it > revisionAfter } else null
    var review by androidx.compose.runtime.remember(name, competence) { mutableStateOf<ObligationPayment?>(null) }
    val movement = review
    if (movement != null && onReverse != null) {
        val current = movement in payments
        ArcanumSheet(onDismissRequest = { if (!busy) review = null },
            title = { Text("Estornar movimento?") },
            text = {
                MovementPanel(name, br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                    listOf("Competência" to monthLabel(competence),
                        "Data" to movement.date.format(transactionDateFormat),
                        "Registro" to if (movement.settled) "Quitação" else "Parcial"),
                    "Valor a estornar" to formatMoney(movement.cents))
                ReadingNote(if (current) "Só este registro será removido do histórico."
                    else "O movimento mudou. Volte ao histórico e confira os valores.", warning = true)
                error?.let { ReadingNote(it, warning = true) }
            },
            confirmButton = { SheetButton(enabled = current && !busy, destructive = true,
                onClick = { onReverse(movement.date) }) { Text("Confirmar estorno") } },
            dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy,
                onClick = { review = null }) { Text("Manter movimento") } })
        return
    }
    ArcanumSheet(onDismissRequest = { if (!busy) onClose() },
        scrollKey = when {
            editing -> if (futureChange) "revision" else "monthly"
            editingPayment -> "movement"
            cancelOccurrence -> "cancel"
            else -> "summary"
        }, title = { Text(name) }, text = {
        val calendar = br.com.contasalfa.app.ArcanumLineIcons.Calendar
        if (cancelOccurrence) {
            MovementPanel("Remover desta competência", calendar,
                listOf("Competência" to monthLabel(competence), "Recorrência" to name),
                "Valor em aberto" to formatMoney(remainingCents))
            ReadingNote("Remover a obrigação desta competência?", warning = true)
        } else if (editing) {
            val label = when {
                fixedIncome == true -> "Receita prevista"
                subscription -> "Cobrança da assinatura"
                else -> "Novo valor da obrigação"
            }
            FormLabel(if (futureChange) "Reajuste programado" else "Ajuste deste mês", calendar)
            SheetMoneyField(plannedText, { plannedText = it }, label, !busy)
            val reference = if (futureChange) plannedCents else occurrenceCents
            val difference = adjustedPlan?.minus(reference)
            MovementPanel(if (futureChange) "Vigência do reajuste" else "Somente nesta competência",
                br.com.contasalfa.app.ArcanumLineIcons.Swap,
                listOf("Vigência" to if (futureChange) effectiveMonth?.let { monthLabel(it) } ?: "Confira o mês"
                    else monthLabel(competence),
                    "Valor atual" to formatMoney(reference)),
                when {
                    difference == null -> "Variação" to "A definir"
                    difference == 0L -> "Variação" to "Sem alteração"
                    difference > 0 -> "Aumento" to formatMoney(difference)
                    else -> "Redução" to formatMoney(-difference)
                })
            if (plannedText.isNotEmpty() && adjustedPlan == null) ReadingNote("Informe um valor maior que zero.", warning = true)
            if (futureChange) {
                AlfaField(firstAffected, { firstAffected = it.take(7) }, { Text("Primeira competência · AAAA-MM") },
                    modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true)
                ReadingNote(if (effectiveMonth == null) "Informe uma competência posterior a ${monthLabel(revisionAfter)}."
                    else "O reajuste preserva os valores já realizados.", warning = effectiveMonth == null)
            }
        } else {
            MovementPanel(monthLabel(competence), calendar,
                buildList {
                    add((if (variableAmount) "Estimativa original" else "Previsto originalmente") to formatMoney(plannedCents))
                    if (occurrenceCents != plannedCents) add("Ajustado neste mês" to formatMoney(occurrenceCents))
                    add((if (fixedIncome == true) "Recebido" else "Já registrado") to formatMoney(paidCents))
                },
                (if (fixedIncome == true) "A receber" else "Em aberto") to formatMoney(remainingCents))
            ruleNote?.let { ReadingNote(it) }
        }
        if (!cancelOccurrence && !editing && (!settled || editingPayment)) {
            if (editingPayment) payments.firstOrNull { it.date == date }?.let { original ->
                MovementPanel("Movimento de $paymentDate", br.com.contasalfa.app.ArcanumLineIcons.Edit,
                    listOf("Registrado" to formatMoney(original.cents)),
                    "Novo valor" to (amount?.let(::formatMoney) ?: "A definir"))
            }
            val focus = androidx.compose.ui.platform.LocalFocusManager.current
            AlfaSegments(listOf("Quitação", "Parcial"), if (closeObligation) 0 else 1, enabled = !busy) {
                closeObligation = it == 0
                focus.clearFocus()
            }
            SheetMoneyField(amountText, { amountText = it }, "Valor efetivo", !busy)
            if (!editingPayment) {
                AlfaField(paymentDate, { paymentDate = it.take(10) }, { Text("Data do movimento") },
                    modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                    supportingText = { Text("DD/MM/AAAA", style = MaterialTheme.typography.labelSmall) })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Ontem" to today.minusDays(1), "Hoje" to today).forEach { (title, value) ->
                        androidx.compose.material3.FilterChip(selected = date == value,
                            onClick = { paymentDate = value.format(transactionDateFormat); focus.clearFocus() },
                            enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            label = { Text(title) })
                    }
                }
            }
            if (date == null || date > today) {
                ReadingNote(if (date == null) "Confira a data no formato DD/MM/AAAA." else "Use hoje ou uma data anterior.", warning = true)
            }
            if (allowPaymentNote) AlfaField(paymentNote, { paymentNote = it.take(500) },
                label = { Text("Observação opcional") }, modifier = Modifier.fillMaxWidth(), enabled = !busy)
            if (!closeObligation && amount != null && date != null && date <= today && fixedIncome != null) {
                val replaced = payments.firstOrNull { it.date == date }?.cents ?: 0L
                val remaining = occurrenceCents - (paidCents - replaced)
                if (amount >= remaining) ReadingNote("Use Quitação quando o valor cobre o saldo da obrigação.", warning = true)
                else AmountLine(if (fixedIncome) "A receber depois" else "Em aberto depois",
                    formatMoney(remaining - amount), strong = true, ink = MaterialTheme.colorScheme.primary)
            }
            if (fixedIncome != null && closeObligation && amount != null && date != null) {
                val replaced = payments.firstOrNull { it.date == date }?.cents ?: 0L
                val difference = br.com.contasalfa.data.fixedSettlementDifference(occurrenceCents, paidCents, replaced, amount)
                if (difference != 0L) {
                    val favorable = (difference > 0L) == fixedIncome
                    val color = if (favorable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    Text("Diferença do previsto · ${if (difference > 0L) "+" else ""}${formatMoney(difference)}", color = color)
                    Text("A diferença vale só para esta ocorrência.", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (!editingPayment && payments.any { it.date == date }) {
                ReadingNote("Já existe um movimento nesse dia. Salvar atualiza o registro existente.")
            }
            ReadingNote(if (closeObligation) "Encerra a obrigação e registra o valor efetivo."
                else "Registra o valor e mantém o restante em aberto.")
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (!editing && !editingPayment && !cancelOccurrence && (onEditAmount != null || onReviseAmount != null)) {
            FormLabel("Ajustar recorrência", br.com.contasalfa.app.ArcanumLineIcons.Sliders)
            if (onEditAmount != null) ArcanumActionRow("Editar valor deste mês", {
                plannedText = moneyInput(occurrenceCents)
                futureChange = false
                editing = true
            }, enabled = !busy)
            if (onReviseAmount != null) ArcanumActionRow("Programar reajuste", {
                plannedText = moneyInput(plannedCents)
                firstAffected = revisionAfter.plusMonths(1).toString()
                futureChange = true
                editing = true
            }, enabled = !busy)
        }
        if (!editing && !editingPayment && !cancelOccurrence) {
            onEditEntry?.let { ContextAction(onClick = it, enabled = !busy) { Text("Editar lançamento") } }
            onEditAppearance?.let { ArcanumActionRow("Observação e aparência", it, enabled = !busy) }
            rateHistory?.let { history ->
                FormLabel("Histórico de valores", br.com.contasalfa.app.ArcanumLineIcons.Trend)
                history.rates.asReversed().forEach { (month, cents) ->
                    OverviewLine(monthLabel(month), "", formatMoney(cents))
                }
                OverviewLine("Pago em ${history.year}", "", formatMoney(history.realizedCents))
                history.futureOpenCents?.let { future ->
                    OverviewLine("Previsto em aberto até dezembro", "", formatMoney(future))
                }
            }
            if (payments.isNotEmpty()) FormLabel("Movimentos registrados", calendar)
            payments.sortedByDescending { it.date }.forEach { payment ->
                val label = payment.date.format(transactionDateFormat)
                val palette = MaterialTheme.colorScheme
                androidx.compose.material3.Surface(modifier = Modifier.fillMaxWidth(),
                    color = palette.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusMark(if (payment.settled) "Quitação" else "Parcial")
                        AmountLine(label, formatMoney(payment.cents), strong = true)
                        payment.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant) }
                        androidx.compose.material3.HorizontalDivider(color = palette.outlineVariant)
                        ArcanumActionRow("Editar movimento de $label", {
                            previousAmount = amountText
                            previousNote = paymentNote
                            previousDate = paymentDate
                            previousSettlement = closeObligation
                            paymentNote = payment.note.orEmpty()
                            editingPayment = true
                            paymentDate = label
                            amountText = moneyInput(payment.cents)
                            closeObligation = payment.settled
                        }, enabled = !busy)
                        if (onReverse != null) {
                            ContextAction(onClick = { review = payment }, enabled = !busy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                    containerColor = palette.errorContainer, contentColor = palette.onErrorContainer)) {
                                Text("Estornar movimento de $label", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
            if (paidCents == 0L) onCancelOccurrence?.let {
                ContextAction(onClick = { cancelOccurrence = true }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer)) { Text("Remover deste mês") }
            }
        }
    }, confirmButton = {
        if (cancelOccurrence) SheetButton(
            enabled = !busy,
            onClick = { onCancelOccurrence?.invoke() },
        ) { Text("Confirmar remoção") }
        else if (editing) SheetButton(
            enabled = !busy && adjustedPlan != null && (!futureChange || effectiveMonth != null),
            onClick = {
                adjustedPlan?.let { amount ->
                    if (futureChange) effectiveMonth?.let { onReviseAmount?.invoke(it, amount) }
                    else onEditAmount?.invoke(amount)
                }
            },
        ) {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Text("Salvar valor", style = MaterialTheme.typography.labelMedium)
                adjustedPlan?.let { Text(formatMoney(it), style = MaterialTheme.typography.titleSmall) }
            }
        }
        else if (!settled || editingPayment) SheetButton(
            enabled = !busy && amount != null && date != null && date <= today,
            onClick = { if (amount != null && date != null) onPayment(amount, closeObligation, date, paymentNote.takeIf { allowPaymentNote }) },
        ) {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Text(if (closeObligation) "Registrar quitação" else "Registrar parcial",
                    style = MaterialTheme.typography.labelMedium)
                amount?.let { Text(formatMoney(it), style = MaterialTheme.typography.titleSmall) }
            }
        }
    }, dismissButton = {
        ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { when {
            cancelOccurrence -> cancelOccurrence = false
            editing -> editing = false
            editingPayment -> {
                editingPayment = false
                paymentDate = previousDate
                amountText = previousAmount
                paymentNote = previousNote
                closeObligation = previousSettlement
            }
            else -> onClose()
        } }, enabled = !busy) { Text("Voltar") }
    })
}
