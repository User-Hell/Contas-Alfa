package br.com.contasalfa.mascot

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class MascotExpression(val drawableName: String) {
    CONFIDENT("gojo_confiante"),
    SERIOUS("gojo_serio"),
    SIX_EYES("gojo_seis_olhos"),
    DISAPPOINTED("gojo_decepcionado"),
}

data class MascotPresentation(
    val expression: MascotExpression,
    val message: String,
)

/**
 * Owns transient mascot reactions only. Call from the ViewModel's main-thread scope after writes.
 */
class MascotController(private val scope: CoroutineScope) {
    private var restingCue = MascotCue.NO_BUDGET
    private var reaction: Job? = null
    private val nextMessage = mutableMapOf<MascotCue, Int>()

    private val activePresentation = MutableStateFlow(pickPresentation(restingCue))
    val presentation: StateFlow<MascotPresentation> = activePresentation.asStateFlow()

    fun updateBudget(spentCents: Long, limitCents: Long?) {
        val newCue = budgetCue(spentCents, limitCents)
        if (restingCue == newCue) return
        restingCue = newCue
        if (reaction?.isActive != true) {
            activePresentation.value = pickPresentation(restingCue)
        }
    }

    fun onAppOpened() {
        if (reaction?.isActive != true) {
            react(MascotCue.OPENED, expression = restingCue.expression)
        }
    }

    fun onIncomeRecorded() {
        react(MascotCue.INCOME_RECORDED)
    }

    fun onExpenseRecorded(
        amountCents: Long,
        previousSpentCents: Long,
        newSpentCents: Long,
        limitCents: Long?,
    ) {
        val limit = limitCents?.takeIf { it > 0 }
        val largeExpenseThreshold = limit?.let { percentageThreshold(it, 25) } ?: 50_000L
        val cue = when {
            limit != null && previousSpentCents <= limit && newSpentCents > limit ->
                MascotCue.BUDGET_EXCEEDED
            limit != null && previousSpentCents < limit && newSpentCents == limit ->
                MascotCue.BUDGET_REACHED
            amountCents >= largeExpenseThreshold -> MascotCue.LARGE_EXPENSE
            else -> MascotCue.EXPENSE_RECORDED
        }
        react(cue)
    }

    private fun react(cue: MascotCue, expression: MascotExpression = cue.expression) {
        reaction?.cancel()
        activePresentation.value = pickPresentation(cue).copy(expression = expression)
        reaction = scope.launch {
            delay(4_500L)
            activePresentation.value = pickPresentation(restingCue)
        }
    }

    private fun pickPresentation(cue: MascotCue): MascotPresentation {
        val index = nextMessage[cue] ?: 0
        nextMessage[cue] = (index + 1) % cue.messages.size
        return MascotPresentation(cue.expression, cue.messages[index])
    }
}

private fun budgetCue(spentCents: Long, limitCents: Long?): MascotCue = when {
    limitCents == null || limitCents <= 0 -> MascotCue.NO_BUDGET
    spentCents > limitCents -> MascotCue.OVER_BUDGET
    spentCents == limitCents -> MascotCue.AT_LIMIT
    spentCents >= percentageThreshold(limitCents, 80) -> MascotCue.NEAR_LIMIT
    spentCents >= percentageThreshold(limitCents, 50) -> MascotCue.HALF_USED
    else -> MascotCue.UNDER_HALF
}

private fun percentageThreshold(limitCents: Long, percent: Int): Long {
    // Round up to the first cent that reaches the threshold, without overflowing the limit.
    return (limitCents / 100) * percent + ((limitCents % 100) * percent + 99) / 100
}

private enum class MascotCue(val expression: MascotExpression, val messages: List<String>) {
    NO_BUDGET(
        MascotExpression.CONFIDENT,
        listOf("Define um limite aí. Seu saldo não é infinito, sabia?", "Qual é o teto do mês? Quero ver a sua aposta."),
    ),
    UNDER_HALF(
        MascotExpression.CONFIDENT,
        listOf("Pelo menos dessa vez você se controlou.", "Olha só, ainda tem espaço no orçamento."),
    ),
    HALF_USED(
        MascotExpression.SERIOUS,
        listOf("Já foi metade. Ainda tem mês pela frente.", "Vou deixar você fazer a conta dessa vez."),
    ),
    NEAR_LIMIT(
        MascotExpression.SIX_EYES,
        listOf("Falta pouco pro teto. Eu tô de olho.", "Precisei dos Seis Olhos pra ver esse restinho."),
    ),
    AT_LIMIT(
        MascotExpression.SIX_EYES,
        listOf("Chegou no teto. Daqui pra frente a conta muda.", "Usou até o último centavo. Precisão impressionante."),
    ),
    OVER_BUDGET(
        MascotExpression.DISAPPOINTED,
        listOf("Estourou. Vou fingir que não vi. Mentira, vi sim.", "O teto era um limite, lembra?"),
    ),
    OPENED(
        MascotExpression.CONFIDENT,
        listOf("Voltou. Vamos ver essas contas.", "E aí, o que seu dinheiro andou fazendo?"),
    ),
    INCOME_RECORDED(
        MascotExpression.CONFIDENT,
        listOf("Entrou dinheiro. Pode sorrir.", "Finalmente um lançamento que eu gosto de ver."),
    ),
    EXPENSE_RECORDED(
        MascotExpression.SERIOUS,
        listOf("Você realmente precisava comprar isso?", "Anotado. Agora me conta se valeu a pena."),
    ),
    LARGE_EXPENSE(
        MascotExpression.SIX_EYES,
        listOf("Até eu precisei olhar duas vezes pra esse valor.", "Isso tudo numa tacada só?"),
    ),
    BUDGET_REACHED(
        MascotExpression.SIX_EYES,
        listOf("Na mosca. Você atingiu o limite.", "Cravou o teto do mês. Eu pararia por aqui."),
    ),
    BUDGET_EXCEEDED(
        MascotExpression.DISAPPOINTED,
        listOf("Pronto, passou do teto.", "Ah. Então era hoje que o orçamento ia estourar."),
    ),
}
