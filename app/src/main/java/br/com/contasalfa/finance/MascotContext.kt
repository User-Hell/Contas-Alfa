package br.com.contasalfa.finance

import br.com.contasalfa.mascot.MascotExpression
import java.time.LocalDate

internal fun monthlyComment(
    summary: MonthlySummary,
    today: LocalDate,
    realDeficit: Long,
    plannedBalance: Long,
    committed: Long,
    planOverrun: Long,
    freeMargin: Long,
    remainingSavings: Long,
    limitRemaining: Long?,
    availability: SpendingAvailability,
    neutral: Boolean,
    expression: MascotExpression,
): String {
    val dateIndex = today.toEpochDay()
    fun line(vararg options: String) = options[Math.floorMod(dateIndex, options.size.toLong()).toInt()]
    return when {
        realDeficit > 0 -> line(
            "O saldo real ficou ${formatMoney(realDeficit)} no vermelho.",
            "Já saíram ${formatMoney(realDeficit)} a mais do que entrou. Isso já aconteceu.",
        )
        summary.overdueObligationsCents > 0 -> line(
            "Tem ${formatMoney(summary.overdueObligationsCents)} em contas atrasadas. Eu começaria por elas.",
            "As contas atrasadas ainda estão em aberto e somam ${formatMoney(summary.overdueObligationsCents)}.",
        )
        planOverrun > 0 -> line(
            "O plano passa ${formatMoney(planOverrun)} da renda prevista. Alguma parte vai ter que mudar.",
            "Os valores reservados passam da renda prevista em ${formatMoney(planOverrun)}. Melhor rever o plano.",
        )
        plannedBalance < 0 -> line(
            "Mesmo com as entradas previstas, faltam ${formatMoney(-plannedBalance)} pra fechar o mês.",
            "Feitas as contas do mês, o saldo previsto tá negativo em ${formatMoney(-plannedBalance)}.",
        )
        summary.upcomingObligationCount > 0 -> line(
            "Tem vencimento chegando. Deixa o dinheiro dessa conta separado.",
            "Olhei os próximos vencimentos. Já sabe quais contas vão bater à porta?",
        )
        summary.futureInstallmentCount > 0 -> line(
            "Tem parcela nos próximos meses. Vale olhar o que já ficou reservado lá na frente.",
            "As próximas parcelas já têm mês certo. Confere isso antes de prometer o mesmo dinheiro.",
        )
        committed > 0 -> line(
            "Ainda tem ${formatMoney(committed)} comprometidos com contas em aberto.",
            "Parte da grana já tem destino. São ${formatMoney(committed)} em contas a pagar.",
        )
        summary.pendingIncomeCents > 0 -> line(
            "Ainda falta cair ${formatMoney(summary.pendingIncomeCents)} em entradas previstas.",
            "A previsão inclui ${formatMoney(summary.pendingIncomeCents)} que ainda não entrou.",
        )
        remainingSavings > 0 -> line(
            "Faltam ${formatMoney(remainingSavings)} pra completar a meta de economia.",
            "Ainda tem ${formatMoney(remainingSavings)} da meta pra guardar este mês.",
        )
        summary.overdrawnCategoryCount > 0 || limitRemaining != null && limitRemaining <= 0 -> line(
            "Tem limite do dia a dia esgotado. Dá uma olhada nos gastos por categoria.",
            "O limite de gastos já apertou. Confere onde isso aconteceu antes de seguir.",
        )
        neutral -> "Lance uma entrada ou um gasto pra começar o mês."
        expression == MascotExpression.HURT ->
            "O saldo dos gastos realizados tá quase no fim. Fica de olho nesse mês."
        expression == MascotExpression.SIX_EYES ->
            "Já vimos esse ritmo antes. Olha quanto saiu até agora."
        freeMargin > 0 && (summary.limitCents != null || summary.savingsTargetCents != null) ->
            "Depois da distribuição do plano, ficam ${formatMoney(freeMargin)} de margem livre."
        else -> line(
            "A estimativa disponível pra novos gastos é ${formatMoney(availability.nowCents)}.",
            "Já olhei as contas. A estimativa de gasto pra este mês fica em ${formatMoney(availability.nowCents)}.",
            "Com o dinheiro já recebido, dá pra estimar ${formatMoney(availability.nowCents)} pra novos gastos.",
        )
    }
}
