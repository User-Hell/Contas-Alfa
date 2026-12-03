package br.com.contasalfa.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import br.com.contasalfa.finance.FinancialScenario
import br.com.contasalfa.finance.ScenarioChange
import br.com.contasalfa.finance.ScenarioReference
import br.com.contasalfa.finance.months
import java.time.YearMonth
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.scenarioData by preferencesDataStore(name = "financial_scenarios")

internal class ScenarioStore(context: Context) {
    private val data = context.applicationContext.scenarioData
    private val key = stringPreferencesKey("scenarios_v1")
    val scenarios = data.data.map { decode(it[key]) }

    suspend fun save(scenario: FinancialScenario) {
        require(scenario.id.isNotBlank() && scenario.name.isNotBlank())
        scenario.months()
        data.edit { settings ->
            val next = decode(settings[key]).filterNot { it.id == scenario.id } + scenario
            settings[key] = JSONArray(next.map(::encode)).toString()
        }
    }

    suspend fun delete(id: String) {
        data.edit { settings -> settings[key] = JSONArray(decode(settings[key]).filterNot { it.id == id }.map(::encode)).toString() }
    }

    private fun encode(scenario: FinancialScenario) = JSONObject()
        .put("id", scenario.id).put("name", scenario.name).put("captured", scenario.reference.capturedEpochDay)
        .put("margins", JSONObject(scenario.reference.margins.mapKeys { it.key.toString() }
            .mapValues { it.value ?: JSONObject.NULL }))
        .put("changes", JSONArray(scenario.changes.map {
            JSONObject().put("month", it.month.toString())
                .put("description", it.description)
                .put("cents", it.deltaCents)
                .put("lastMonth", it.lastMonth?.toString() ?: JSONObject.NULL)
                .put("enabled", it.enabled)
        }))

    private fun decode(raw: String?): List<FinancialScenario> {
        val array = JSONArray(raw ?: "[]")
        return List(array.length()) { index ->
            val entry = array.getJSONObject(index)
            val margins = entry.getJSONObject("margins")
            val changes = entry.getJSONArray("changes")
            FinancialScenario(entry.getString("id"), entry.getString("name"),
                ScenarioReference(entry.getLong("captured"), margins.keys().asSequence().associate { month ->
                    YearMonth.parse(month) to if (margins.isNull(month)) null else margins.getLong(month)
                }),
                List(changes.length()) {
                    val item = changes.getJSONObject(it)
                    val month = YearMonth.parse(item.getString("month"))
                    val lastMonth = when {
                        !item.has("lastMonth") -> month
                        item.isNull("lastMonth") -> null
                        else -> YearMonth.parse(item.getString("lastMonth"))
                    }
                    ScenarioChange(month, item.getString("description"), item.getLong("cents"),
                        lastMonth, item.optBoolean("enabled", true))
                })
        }
    }
}
