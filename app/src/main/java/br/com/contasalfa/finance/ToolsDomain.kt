package br.com.contasalfa.finance

import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.time.LocalDate
import java.time.YearMonth

data class UpcomingPayment(
    val occurrence: String,
    val preferenceKey: String,
    val title: String,
    val due: LocalDate,
    val cents: Long,
)

internal fun invoiceReminderKey(cardId: String, month: YearMonth) = "invoice:$cardId:$month"

internal fun upcomingPayments(
    today: LocalDate,
    fixed: List<Pair<YearMonth, List<FixedCommitment>>>,
    cards: CardSnapshot,
    periods: List<YearMonth>,
): List<UpcomingPayment> {
    val commitments = fixed.flatMap { (_, items) ->
        items.mapNotNull { item ->
            val competence = item.competence
            val date = item.due ?: obligationDueDate(competence, item.dueDay)
            if (item.income || item.settled || item.remainingCents <= 0 || date == null) null
            else UpcomingPayment("fixed:${item.id}:$competence", "fixed:${item.id}", item.name, date, item.remainingCents)
        }
    }
    val invoices = periods.flatMap { month ->
        cards.cards.mapNotNull { card ->
            val invoice = cards.invoice(card, month)
            val key = invoiceReminderKey(card.id, month)
            if (invoice.paid || invoice.remainingCents <= 0) null
            else UpcomingPayment(key, key, "Fatura · ${card.name}", invoice.due, invoice.remainingCents)
        }
    }
    return (commitments + invoices).filter { it.due >= today }.distinctBy { it.occurrence }
        .sortedWith(compareBy(UpcomingPayment::due, UpcomingPayment::title))
}

internal fun shouldNotifyPlan(overrun: Long, wasOver: Boolean, sentToday: Boolean): Boolean =
    overrun > 0L && !wasOver && !sentToday

internal fun planWarning(cents: Long) = "Seu plano passa ${formatMoney(cents)} da renda prevista"
internal const val PLAN_MASCOT = "Eu revisaria os limites ou o quanto você quer guardar neste mês."

internal class ShoppingProjection(
    summaries: List<MonthlySummary>,
    private val today: LocalDate,
) {
    private val month = YearMonth.from(today)
    private val budgets = summaries.associate { it.month to calculateMonthlyBudget(it, today) }
    private val current = budgets.getValue(month)
    val spare = current.availability.nowCents
    // A missing future income entry uses the current month's expected income as an estimate.
    private val runningCosts = (1L..3).sumOf { budgets[month.minusMonths(it)]?.everydayCents ?: 0L } / 3
    val future = (1L..24).map { offset ->
        val period = month.plusMonths(offset)
        val budget = budgets[period] ?: current
        val income = budget.plannedIncomeCents.takeIf { it > 0 } ?: current.plannedIncomeCents
        period to income - budget.plannedCommitmentsCents - budget.plannedSavingsCents - runningCosts
    }

    fun label(price: Long): String {
        if (price <= spare) return "Cabe agora (sobra ${formatMoney(spare - price)})"
        var saved = spare
        for ((period, change) in future) {
            saved += change
            if (saved >= price) return "A partir de ${period.atDay(1).format(toolDateFormat)}"
        }
        return "Não cabe no ritmo atual"
    }

    fun installments(price: Long, count: Int): List<ProjectedInstallment> =
        creditSchedule(price, month.atDay(1), count).zip(listOf(spare) + future.map { it.second }) { (date, amount), available ->
            ProjectedInstallment(YearMonth.from(date), amount, available - amount)
        }
}

internal data class ProjectedInstallment(val month: YearMonth, val amountCents: Long, val remainingCents: Long)

internal val toolDateFormat = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val wordSeparator = Regex("[^\\p{L}\\p{N}]+")
private fun descriptionKey(text: String) = wordSeparator.replace(transactionSearchKey(text), " ").trim()

internal class TransactionSuggestions(records: List<TransactionEntity> = emptyList()) {
    private val history = records.sortedWith(compareByDescending(TransactionEntity::dateEpochDay).thenByDescending { it.id })
        .filter { descriptionKey(it.description).isNotEmpty() }

    val frequent = history.groupBy { listOf(it.type, descriptionKey(it.description), it.amountCents, transactionSearchKey(it.category)) }
        .values.filter { it.size > 1 }.sortedByDescending { it.size }.take(4).map { it.first() }

    fun matching(description: String, type: TransactionType): TransactionEntity? {
        val key = descriptionKey(description)
        if (key.length < 2) return null
        val matches = history.filter { it.type == type && descriptionKey(it.description) == key }.ifEmpty {
            val prefix = history.firstOrNull { it.type == type && descriptionKey(it.description).startsWith(key) }
                ?: return null
            history.filter { it.type == type && descriptionKey(it.description) == descriptionKey(prefix.description) }
        }
        val category = matches.filter { it.category.isNotBlank() && transactionSearchKey(it.category) != "sem categoria" }
            .groupBy { transactionSearchKey(it.category) }.values.maxByOrNull { it.size }?.first()?.category.orEmpty()
        return matches.first().copy(category = category)
    }
}
