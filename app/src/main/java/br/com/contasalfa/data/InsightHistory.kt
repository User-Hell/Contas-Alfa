package br.com.contasalfa.data

import br.com.contasalfa.finance.InsightSignal
import br.com.contasalfa.finance.InsightTrendEvidence
import br.com.contasalfa.finance.RealizedMonth
import java.time.LocalDate
import java.time.YearMonth
import org.json.JSONArray
import org.json.JSONObject

internal const val INSIGHT_HISTORY_KEY = "insight_occurrences"

internal data class RecordedInsight(val startDay: Int, val discovered: LocalDate, val evidence: InsightTrendEvidence) {
    init {
        require(startDay in 1..31 && evidence.months.size in 2..6)
        require(evidence.months.zipWithNext().all { (previous, next) -> previous.month.plusMonths(1) == next.month })
    }

    val id = "$startDay:${evidence.months.last().month}:${evidence.signal.name}"
}

internal fun encodeInsightHistory(items: Collection<RecordedInsight>): String = JSONArray(
    items.sortedBy { it.id }.map { entry ->
        JSONObject().put("start", entry.startDay).put("date", entry.discovered.toString())
            .put("signal", entry.evidence.signal.name).put("months", JSONArray(entry.evidence.months.map { sample ->
                JSONObject().put("month", sample.month.toString()).put("income", sample.receivedIncomeCents)
                    .put("expense", sample.cashExpenseCents).put("balance", sample.realBalanceCents)
            }))
    }
).toString()

internal fun decodeInsightHistory(raw: String): Map<String, RecordedInsight>? = runCatching {
    val rows = JSONArray(raw)
    buildMap {
        repeat(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            val samples = row.getJSONArray("months")
            require(samples.length() in 2..6)
            val record = RecordedInsight(Math.toIntExact(row.exactLong("start")), LocalDate.parse(row.getString("date")),
                InsightTrendEvidence(InsightSignal.valueOf(row.getString("signal")), List(samples.length()) { sample ->
                    val item = samples.getJSONObject(sample)
                    RealizedMonth(YearMonth.parse(item.getString("month")), item.exactLong("income"),
                        item.exactLong("expense"), item.exactLong("balance"))
                }))
            require(put(record.id, record) == null)
        }
    }
}.getOrNull()

private fun JSONObject.exactLong(key: String): Long = get(key).let {
    require(it is Int || it is Long)
    (it as Number).toLong()
}
