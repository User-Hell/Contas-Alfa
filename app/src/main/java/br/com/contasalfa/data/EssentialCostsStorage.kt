package br.com.contasalfa.data

import br.com.contasalfa.finance.EssentialCost
import br.com.contasalfa.finance.essentialMonthlyTotal
import org.json.JSONArray
import org.json.JSONObject

internal fun encodeEssentialCosts(costs: List<EssentialCost>): String =
    JSONArray(costs.map { JSONObject().put("name", it.name).put("cents", it.cents).put("fixedId", it.fixedId)
        .put("lastDue", it.lastDue?.toString()) }).toString()

internal fun decodeEssentialCosts(raw: String): List<EssentialCost> {
    val array = JSONArray(raw)
    return (0 until array.length()).map { index ->
        val row = array.getJSONObject(index)
        val cents = row.get("cents")
        require(cents is Int || cents is Long)
        EssentialCost(row.getString("name"), (cents as Number).toLong(),
            if (row.isNull("fixedId")) null else row.getString("fixedId"),
            if (row.isNull("lastDue")) null else java.time.LocalDate.parse(row.getString("lastDue")))
    }.also { essentialMonthlyTotal(it) }
}
