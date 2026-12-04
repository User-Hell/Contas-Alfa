package br.com.contasalfa.data

import br.com.contasalfa.finance.CalendarAgendaStatus
import br.com.contasalfa.finance.FinancialMonth
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import br.com.contasalfa.finance.isDesiredMonth
import org.json.JSONObject

internal const val CALENDAR_PREFERENCES_KEY = "calendar_context"

internal data class CalendarPreferences(
    val openings: Map<String, Long> = emptyMap(),
    val agendaStatus: CalendarAgendaStatus = CalendarAgendaStatus.ALL,
    val cardId: String? = null,
    val store: String? = null,
) {
    fun opening(period: FinancialMonth): Long? = openings[period.key()]

    fun withOpening(period: FinancialMonth, cents: Long?): CalendarPreferences {
        require(cents == null || cents in -MAX_AMOUNT_CENTS..MAX_AMOUNT_CENTS)
        return copy(openings = if (cents == null) openings - period.key() else openings + (period.key() to cents))
    }

    private fun FinancialMonth.key() = "$competence:$startDay"

    fun encode(): String = JSONObject().put("openings", JSONObject(openings))
        .put("status", agendaStatus.name).put("card", cardId).put("store", store).toString()
}

internal fun decodeCalendarPreferences(raw: String): CalendarPreferences? = runCatching {
    val json = JSONObject(raw)
    val amounts = json.getJSONObject("openings")
    val openings = amounts.keys().asSequence().associateWith { key ->
        val (month, day) = key.split(':').also { require(it.size == 2) }
        require(isDesiredMonth(month) && day.toInt() in 1..31 && day == day.toInt().toString())
        val number = amounts.get(key)
        require(number is Int || number is Long)
        (number as Number).toLong().also { require(it in -MAX_AMOUNT_CENTS..MAX_AMOUNT_CENTS) }
    }
    fun text(key: String) = if (json.isNull(key)) null else (json.get(key) as String)
        .also { require(it.isNotBlank() && it.length <= 240) }
    CalendarPreferences(openings, CalendarAgendaStatus.valueOf(json.getString("status")), text("card"), text("store"))
}.getOrNull()
