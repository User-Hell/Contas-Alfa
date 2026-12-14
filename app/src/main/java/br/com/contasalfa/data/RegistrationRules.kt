package br.com.contasalfa.data

import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import br.com.contasalfa.finance.PlanDistributionOverride
import org.json.JSONArray
import org.json.JSONObject
import java.time.YearMonth

internal const val REGISTRATION_RULES_KEY = "registration_rules"

internal data class RegistrationRules(
    val plans: Map<String, PlanDistributionOverride> = emptyMap(),
    val invoiceMinimums: Map<String, Long> = emptyMap(),
    val weeklyLimits: Map<String, WeeklyLimit> = emptyMap(),
) {
    fun encode(): String = JSONObject()
        .put("plans", JSONObject(plans.mapValues { (_, value) ->
            JSONArray(listOf(value.incomeCents, value.fixed, value.cards, value.limits, value.savings))
        }))
        .put("minimums", JSONObject(invoiceMinimums))
        .put("weekly", JSONObject(weeklyLimits.mapValues { (_, value) -> JSONArray(listOf(value.name, value.cents)) }))
        .toString()
}

internal data class WeeklyLimit(val name: String, val cents: Long) {
    init { require(!isUncategorized(name) && name.length <= 80 && cents in 1..MAX_AMOUNT_CENTS) }
}

internal fun decodeRegistrationRules(raw: String): RegistrationRules? = runCatching {
    require(raw.length <= 262_144)
    val json = JSONObject(raw)
    fun <T> entries(name: String, read: (String, JSONObject) -> T): Map<String, T> {
        val objectMap = json.optJSONObject(name) ?: return emptyMap()
        return objectMap.keys().asSequence().associateWith { key -> read(key, objectMap) }
    }
    RegistrationRules(
        plans = entries("plans") { key, values ->
            require(YearMonth.parse(key).year in 1..9989)
            val row = values.getJSONArray(key)
            require(row.length() == 5)
            PlanDistributionOverride(row.getLong(0), row.getInt(1), row.getInt(2), row.getInt(3), row.getInt(4))
        },
        invoiceMinimums = entries("minimums") { key, values ->
            require(key.isNotBlank() && key.length <= 160)
            values.getLong(key).also { require(it in 1..MAX_AMOUNT_CENTS) }
        },
        weeklyLimits = entries("weekly") { key, values ->
            val row = values.getJSONArray(key)
            WeeklyLimit(row.getString(0), row.getLong(1)).also { require(limitCategoryKey(it.name) == key) }
        },
    )
}.getOrNull()
