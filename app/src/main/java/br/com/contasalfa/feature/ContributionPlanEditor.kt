package br.com.contasalfa.feature

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import br.com.contasalfa.data.ReserveAccountBalance
import br.com.contasalfa.finance.ReserveReplenishment
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.isDesiredMonth
import br.com.contasalfa.finance.parseSettlementMoney
import br.com.contasalfa.finance.reserveCoverageMonths
import java.time.YearMonth

@Composable
internal fun ContributionPlanEditor(
    action: String, balance: ReserveAccountBalance, month: YearMonth, busy: Boolean, error: String?,
    close: () -> Unit, save: (Long?, String?) -> Unit,
) {
    val account = balance.account
    val initial = when (action) {
        "target" -> account.targetCents
        "replenish" -> account.temporaryMonthlyCents
        else -> account.monthlyCents
    }
    val title = when (action) {
        "target" -> "Objetivo da reserva"
        "replenish" -> "Recompor proteção"
        "habitual" -> "Aporte habitual"
        else -> "Planejamento da meta"
    }
    var amount by rememberSaveable { mutableStateOf(initial?.let(::moneyInput).orEmpty()) }
    var deadline by rememberSaveable { mutableStateOf(account.desiredMonth.orEmpty()) }
    val parsed = parseSettlementMoney(amount)
    val validAmount = if (action == "target") parsed != null && parsed > 0L else amount.isBlank() || parsed != null
    val validDeadline = action != "goal" || deadline.isBlank() || isDesiredMonth(deadline)
    ArcanumSheet(onDismissRequest = close, title = { Text(title) }, text = {
        SheetMoneyField(amount, { amount = it }, if (action == "target") "Valor do objetivo" else "Aporte mensal", !busy)
        if (action == "target" && validAmount) {
            reserveCoverageMonths(checkNotNull(parsed), account.essentialMonthlyCents)?.let {
                OverviewLine("Cobertura do objetivo", "", "${it.stripTrailingZeros().toPlainString().replace('.', ',')} meses")
            }
        }
        if (action == "replenish") {
            Text("Deixe vazio para usar o aporte habitual. R$ 0 pausa o aporte temporário.")
            val reference = account.referenceCents
            val monthly = parsed ?: account.monthlyCents
            if (reference != null && validAmount) {
                val estimate = ReserveReplenishment(reference).estimatedMonths(balance.savedCents, monthly)
                OverviewLine("Recomposição estimada", "", estimate?.let { "$it meses" } ?: "Sem previsão")
            }
        }
        if (action == "goal") {
            AlfaField(deadline, { deadline = it }, { Text("Prazo desejado · AAAA-MM (opcional)") },
                enabled = !busy, singleLine = true)
            val remaining = (account.targetCents - balance.savedCents).coerceAtLeast(0)
            if ((parsed ?: 0) > 0 && validAmount) {
                val contribution = checkNotNull(parsed)
                val months = remaining / contribution + if (remaining % contribution == 0L) 0 else 1
                OverviewLine("Previsão pelo aporte", "", monthLabel(month.plusMonths(months)))
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy && validAmount && validDeadline,
            onClick = { save(parsed, deadline.takeIf { action == "goal" && it.isNotBlank() }) }) {
            Text("Salvar")
        }
    })
}
