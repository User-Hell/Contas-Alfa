package br.com.contasalfa.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import br.com.contasalfa.finance.FinancialScenario
import br.com.contasalfa.finance.ScenarioChange
import br.com.contasalfa.finance.ScenarioReference
import br.com.contasalfa.finance.months
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.scenarioData by preferencesDataStore(name = "financial_scenarios")

internal val scenarioWriteMutex = Mutex()

internal class ScenarioStore(private val data: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.scenarioData)
    private val key = stringPreferencesKey("scenarios_v1")
    val scenarios = data.data.map { decodeScenarios(JSONArray(it[key] ?: "[]")) }

    suspend fun save(scenario: FinancialScenario) = scenarioWriteMutex.withLock {
        scenario.validate()
        data.edit { settings ->
            val existing = decodeScenarios(JSONArray(settings[key] ?: "[]"))
            val next = existing.filterNot { it.id == scenario.id } + scenario
            settings[key] = encodeScenarios(next).toString()
        }
        Unit
    }

    suspend fun delete(id: String) = scenarioWriteMutex.withLock {
        data.edit { settings ->
            val existing = decodeScenarios(JSONArray(settings[key] ?: "[]"))
            settings[key] = encodeScenarios(existing.filterNot { it.id == id }).toString()
        }
        Unit
    }

    suspend fun backupSnapshot(): JSONObject = JSONObject()
        .put("version", 1)
        .put("items", encodeScenarios(scenarios.first()))

    // The backup coordinator holds scenarioWriteMutex from journal creation through commit or recovery.
    internal suspend fun restoreBackupLocked(incoming: List<FinancialScenario>, replace: Boolean) {
        data.edit { settings ->
            val next = if (replace) incoming else {
                val local = decodeScenarios(JSONArray(settings[key] ?: "[]"))
                (local + incoming).distinctBy { it.id }
            }
            settings[key] = encodeScenarios(next).toString()
        }
    }
}

internal fun decodeScenarioBackup(payload: JSONObject): List<FinancialScenario> {
    require(payload.get("version") == 1) { "Versão de cenários incompatível." }
    return decodeScenarios(payload.getJSONArray("items")).also { scenarios ->
        require(scenarios.map { it.id }.distinct().size == scenarios.size) { "Cenário duplicado no backup." }
        scenarios.forEach { it.validate() }
    }
}

private fun FinancialScenario.validate() {
    require(id.isNotBlank() && name.isNotBlank())
    LocalDate.ofEpochDay(reference.capturedEpochDay)
    months()
}

private fun encodeScenarios(scenarios: List<FinancialScenario>) = JSONArray(scenarios.map(::encode))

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

private fun decodeScenarios(array: JSONArray): List<FinancialScenario> {
    return List(array.length()) { index ->
        val entry = array.getJSONObject(index)
        val margins = entry.getJSONObject("margins")
        val changes = entry.getJSONArray("changes")
        FinancialScenario(entry.getString("id"), entry.getString("name"),
            ScenarioReference(entry.requiredInteger("captured"), margins.keys().asSequence().associate { month ->
                YearMonth.parse(month) to if (margins.isNull(month)) null else margins.requiredInteger(month)
            }),
            List(changes.length()) {
                val item = changes.getJSONObject(it)
                val month = YearMonth.parse(item.getString("month"))
                val lastMonth = when {
                    !item.has("lastMonth") -> month
                    item.isNull("lastMonth") -> null
                    else -> YearMonth.parse(item.getString("lastMonth"))
                }
                ScenarioChange(month, item.getString("description"), item.requiredInteger("cents"),
                    lastMonth, item.optBoolean("enabled", true))
            })
    }
}

private fun JSONObject.requiredInteger(key: String): Long {
    val value = get(key)
    require(value is Int || value is Long) { "Valor de cenário inválido: $key." }
    return (value as Number).toLong()
}
