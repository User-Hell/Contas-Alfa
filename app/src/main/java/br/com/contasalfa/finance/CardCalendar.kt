package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth

internal fun cardFirstInvoice(purchase: LocalDate, closingDay: Int): YearMonth {
    val month = YearMonth.from(purchase)
    return if (purchase.dayOfMonth <= closingDay.coerceAtMost(month.lengthOfMonth())) month else month.plusMonths(1)
}

internal fun cardDue(invoice: YearMonth, closingDay: Int, dueDay: Int): LocalDate {
    val dueMonth = if (dueDay > closingDay) invoice else invoice.plusMonths(1)
    return dueMonth.atDay(dueDay.coerceAtMost(dueMonth.lengthOfMonth()))
}
