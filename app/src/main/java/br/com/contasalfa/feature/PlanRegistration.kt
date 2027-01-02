package br.com.contasalfa.feature

import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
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
        preview = { step, answers ->
            if (step == 0) {
                MovementPanel(monthLabel(summary.month), ArcanumLineIcons.Cash,
                    listOf("Origem" to if (previous == null) "Registros" else "Distribuição manual"),
                    "Previsão atual" to formatMoney(official.plannedIncomeCents))
                if (previous != null) ArcanumActionRow("Voltar aos valores dos registros", { restoring = true }, enabled = !busy)
            } else decode(answers)?.let { choice ->
                val label = listOf("Contas fixas", "Cartões e parcelas", "Limites de gastos", "Dinheiro a guardar")[step - 1]
                val icon = listOf(ArcanumLineIcons.Repeat, ArcanumLineIcons.Card, ArcanumLineIcons.Gauge, ArcanumLineIcons.Target)[step - 1]
                val projected = listOf(choice.fixedCents, choice.cardCents, choice.limitCents, choice.savingsCents)[step - 1]
                val base = listOf(official.plannedFixedCents, official.plannedOtherObligationsCents,
                    official.plannedEverydayLimitCents, official.plannedSavingsCents)[step - 1]
                val margin = calculateMonthlyBudget(summary.copy(planOverride = choice),
                    br.com.contasalfa.DemoEnvironment.today()).freeMarginCents
                MovementPanel(label, icon, listOf("Plano atual" to (base?.let(::formatMoney) ?: "Sem limite"),
                    "Margem simulada" to formatMoney(margin)), "Com ${answers[step]}%" to formatMoney(projected))
            }
        },
        reviewPanel = { answers ->
            decode(answers)?.let { choice ->
                val margin = calculateMonthlyBudget(summary.copy(planOverride = choice),
                    br.com.contasalfa.DemoEnvironment.today()).freeMarginCents
                MovementPanel(monthLabel(summary.month), ArcanumLineIcons.Chart,
                    listOf("Receita prevista" to formatMoney(choice.incomeCents),
                        "Distribuição" to "${choice.fixed + choice.cards + choice.limits + choice.savings}%"),
                    (if (margin < 0) "Excesso" else "Restante") to formatMoney(kotlin.math.abs(margin)))
                if (margin < 0) ReadingNote("A distribuição ultrapassa a renda prevista.", warning = true)
                else ReadingNote("Toque em uma linha para ajustar a distribuição antes de salvar.")
            }
        },
        receiptPanel = { answers ->
            decode(answers)?.let { choice ->
                MovementPanel(monthLabel(summary.month), ArcanumLineIcons.Chart,
                    listOf("Contas fixas" to formatMoney(choice.fixedCents),
                        "Cartões e parcelas" to formatMoney(choice.cardCents),
                        "Limites de gastos" to formatMoney(choice.limitCents),
                        "Dinheiro a guardar" to formatMoney(choice.savingsCents)),
                    "Entradas previstas" to formatMoney(choice.incomeCents))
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
    if (restoring && previous != null) ArcanumSheet(
        onDismissRequest = { if (!busy) restoring = false },
        title = { Text("Voltar aos valores dos registros?") },
        text = {
            val restored = calculateMonthlyBudget(summary.copy(planOverride = null), br.com.contasalfa.DemoEnvironment.today())
            MovementPanel(monthLabel(summary.month), ArcanumLineIcons.Repeat,
                listOf("Margem manual" to formatMoney(official.freeMarginCents),
                    "Variação da margem" to formatMoney(
                        restored.freeMarginCents - official.freeMarginCents)),
                "Margem pelos registros" to formatMoney(restored.freeMarginCents))
            ReadingNote("A distribuição manual será removida desta competência.", warning = true)
            error?.let { ReadingNote(it, warning = true) }
        },
        confirmButton = {
            SheetButton(enabled = !busy, destructive = true, onClick = { save(previous, null) { restoring = false; close() } }) {
                Text("Restaurar")
            }
        },
        dismissButton = { ContextAction(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), enabled = !busy, onClick = { restoring = false }) { Text("Cancelar") } },
    )
}
