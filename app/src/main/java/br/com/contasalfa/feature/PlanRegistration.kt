package br.com.contasalfa.feature

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.PlanDistributionOverride
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate

@Composable
internal fun PlanRegistration(
    summary: MonthlySummary,
    busy: Boolean,
    error: String?,
    close: () -> Unit,
    advanced: () -> Unit,
    save: (PlanDistributionOverride?, PlanDistributionOverride?, () -> Unit) -> Unit,
) {
    val previous = summary.planOverride
    val official = calculateMonthlyBudget(summary, br.com.contasalfa.DemoEnvironment.today())
    fun percent(cents: Long) = if (official.plannedIncomeCents <= 0L) "0"
        else (100.0 * cents / official.plannedIncomeCents).toInt().coerceIn(0, 100).toString()
    val initial = listOf(
        official.plannedIncomeCents.takeIf { it > 0 }?.toString().orEmpty(),
        previous?.fixed?.toString() ?: percent(official.plannedFixedCents),
        previous?.cards?.toString() ?: percent(official.plannedOtherObligationsCents),
        previous?.limits?.toString() ?: percent(official.plannedEverydayLimitCents ?: 0L),
        previous?.savings?.toString() ?: percent(official.plannedSavingsCents),
    )
    fun decode(values: List<String>): PlanDistributionOverride? =
        runCatching { PlanDistributionOverride(values[0].toLong(), values[1].toInt(), values[2].toInt(),
            values[3].toInt(), values[4].toInt()) }.getOrNull()
    var restoring by rememberSaveable { mutableStateOf(false) }
    var priorReceipt by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var savedReceipt by rememberSaveable { mutableStateOf(arrayListOf<String>()) }

    RegistrationWizard(
        title = "Ajustar plano",
        steps = listOf(
            RegistrationStep("Entradas previstas", "Quanto você prevê receber?", RegistrationInput.Money),
            RegistrationStep("Contas fixas", "Quanto para contas fixas?", RegistrationInput.Quantity, suffix = "%"),
            RegistrationStep("Cartões e parcelas", "Quanto para cartões e parcelas?", RegistrationInput.Quantity, suffix = "%"),
            RegistrationStep("Limites de gastos", "Quanto para limites de gastos?", RegistrationInput.Quantity, suffix = "%"),
            RegistrationStep("Dinheiro a guardar", "Quanto para dinheiro a guardar?", RegistrationInput.Quantity, suffix = "%"),
        ),
        initial = initial,
        busy = busy,
        error = error,
        close = close,
        alternative = "Ver registros e opções avançadas" to advanced,
        preview = { step, _ ->
            if (step == 0 && previous != null) TextButton(onClick = { restoring = true }, enabled = !busy) {
                Text("Voltar aos valores dos registros", color = RegistrationBlue)
            }
        },
        impact = { answers ->
            decode(answers)?.let { choice ->
                val margin = calculateMonthlyBudget(summary.copy(planOverride = choice), br.com.contasalfa.DemoEnvironment.today()).freeMarginCents
                if (margin < 0) "O plano passa ${formatMoney(-margin)} da renda prevista"
                else "Restam ${formatMoney(margin)} para distribuir"
            }
        },
        save = { answers, done ->
            val choice = checkNotNull(decode(answers))
            save(previous, choice) {
                priorReceipt = previous?.let { ArrayList(listOf(it.incomeCents, it.fixed, it.cards, it.limits, it.savings).map { n -> n.toString() }) } ?: arrayListOf()
                savedReceipt = ArrayList(answers)
                done()
            }
        },
        undo = { done -> save(decode(savedReceipt), decode(priorReceipt), done) },
    )
    if (restoring && previous != null) AlertDialog(
        onDismissRequest = { if (!busy) restoring = false },
        title = { Text("Voltar aos valores dos registros?") },
        text = { Text("A distribuição manual será removida desta competência.") },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { save(previous, null) { restoring = false; close() } }) {
                Text("Restaurar")
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { restoring = false }) { Text("Cancelar") } },
    )
}
