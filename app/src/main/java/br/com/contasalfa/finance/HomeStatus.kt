package br.com.contasalfa.finance

import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.mascot.MascotPresentation
import java.time.LocalDate
import java.time.YearMonth

private const val SevereDeficit = 0.50
private const val LowRemaining = 0.10
private const val PaceTolerance = 0.10
private const val NearGoal = 0.90

internal data class HomeStatus(
    val balance: Long,
    val arc: Float,
    val alert: Boolean,
    val label: String,
    val mascot: MascotPresentation,
)

internal fun MonthlySummary.homeStatus(today: LocalDate): HomeStatus {
    val balance = incomeCents - spentCents
    val remaining = if (incomeCents > 0) balance.toDouble() / incomeCents else 0.0
    val elapsed = when {
        YearMonth.from(today) == month -> today.dayOfMonth.toDouble() / month.lengthOfMonth()
        YearMonth.from(today) > month -> 1.0
        else -> 0.0
    }
    val goal = limitCents?.takeIf { it > 0 }
    val deficit = (spentCents - incomeCents).coerceAtLeast(0)
    val expression = when {
        balance < 0 && (deficit.toDouble() / spentCents > SevereDeficit || goal != null && spentCents > goal) ->
            MascotExpression.DISAPPOINTED
        balance < 0 -> MascotExpression.SERIOUS
        incomeCents == 0L && spentCents == 0L -> MascotExpression.CONFIDENT
        balance > 0 && (remaining <= LowRemaining || goal != null && spentCents.toDouble() / goal >= NearGoal) ->
            MascotExpression.HURT
        balance == 0L || 1 - remaining > elapsed + PaceTolerance -> MascotExpression.SIX_EYES
        else -> MascotExpression.CONFIDENT
    }
    val label = when {
        balance < 0 -> "Negativo"
        incomeCents == 0L -> "Começando"
        expression != MascotExpression.CONFIDENT -> "Apertado"
        else -> "No ritmo"
    }
    val message = when {
        balance < 0 -> "Faltam ${formatMoney(deficit)} pra voltar ao zero. Nem eu faço esse milagre."
        incomeCents == 0L -> "Lance uma entrada ou um gasto. Quero ver como começa esse mês."
        expression == MascotExpression.HURT -> "Só sobraram ${formatMoney(balance)}. Ainda estamos de pé."
        expression == MascotExpression.SIX_EYES -> "Restam ${formatMoney(balance)}. Tô de olho nesse ritmo."
        else -> "Ainda tem ${formatMoney(balance)} no mês. Até que você tá indo bem."
    }
    return HomeStatus(balance, if (balance < 0) 1f else remaining.coerceIn(0.0, 1.0).toFloat(),
        balance < 0 || expression != MascotExpression.CONFIDENT, label, MascotPresentation(expression, message))
}

internal fun creditRemainder(expected: Long, detailed: Long): Long =
    (expected - detailed).coerceAtLeast(0)
