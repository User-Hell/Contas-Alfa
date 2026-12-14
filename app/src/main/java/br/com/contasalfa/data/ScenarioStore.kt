package br.com.contasalfa.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import br.com.contasalfa.finance.FinancialScenario
import br.com.contasalfa.finance.ScenarioOfficialSource
import br.com.contasalfa.finance.ScenarioOfficialChange
import br.com.contasalfa.finance.ScenarioSourceType
import br.com.contasalfa.finance.ScenarioChange
import br.com.contasalfa.finance.ScenarioReference
import br.com.contasalfa.finance.ScenarioAdvance
import br.com.contasalfa.finance.ScenarioBill
import br.com.contasalfa.finance.ScenarioBillPart
import br.com.contasalfa.finance.ScenarioPurchase
import br.com.contasalfa.finance.ScenarioCardPayment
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

    suspend fun reviseReference(id: String, next: ScenarioReference) = scenarioWriteMutex.withLock {
        data.edit { settings ->
            val existing = decodeScenarios(JSONArray(settings[key] ?: "[]"))
            require(existing.any { it.id == id })
            settings[key] = encodeScenarios(existing.map {
                if (it.id == id) it.reviseReference(next).also { revised -> revised.validate() } else it
            }).toString()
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
        .put("version", 8)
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
    require(payload.get("version") in setOf(1, 2, 3, 4, 5, 6, 7, 8)) { "Versão de cenários incompatível." }
    return decodeScenarios(payload.getJSONArray("items")).also { scenarios ->
        require(scenarios.map { it.id }.distinct().size == scenarios.size) { "Cenário duplicado no backup." }
        scenarios.forEach { it.validate() }
    }
}

private fun FinancialScenario.validate() {
    require(id.isNotBlank() && name.isNotBlank() && displayHorizon in setOf(3, 6, 12, 24))
    (previousReferences + reference).forEach { LocalDate.ofEpochDay(it.capturedEpochDay) }
    changes.forEach { it.purchase?.quote() }
    months()
}

private fun encodeScenarios(scenarios: List<FinancialScenario>) = JSONArray(scenarios.map(::encode))

private fun ScenarioReference.toJson() = JSONObject()
    .put("captured", capturedEpochDay)
    .put("startDay", startDay ?: JSONObject.NULL)
    .put("bills", JSONArray(cardBills.map { it.toJson() }))
    .put("sources", JSONArray(officialSources.map { it.toJson() }))
    .put("margins", JSONObject(margins.mapKeys { it.key.toString() }.mapValues { it.value ?: JSONObject.NULL }))

private fun encode(scenario: FinancialScenario) = scenario.reference.toJson()
        .put("id", scenario.id).put("name", scenario.name).put("displayHorizon", scenario.displayHorizon)
        .put("revisions", JSONArray(scenario.previousReferences.map { it.toJson() }))
        .put("changes", JSONArray(scenario.changes.map {
            JSONObject().put("month", it.month.toString())
                .put("description", it.description)
                .put("cents", it.deltaCents)
                .put("lastMonth", it.lastMonth?.toString() ?: JSONObject.NULL)
                .put("enabled", it.enabled)
                .put("purchase", it.purchase?.toJson())
                .put("official", it.officialChange?.let { change ->
                    JSONObject().put("source", change.source.toJson()).put("remaining", change.remainingCents)
                        .put("following", JSONArray(change.following.map { it.toJson() }))
                })
                .put("advance", it.advance?.let { move -> JSONObject().put("date", move.date.toString()).put("bill", move.bill.toJson())
                    .put("part", move.partId) })
        }))

private fun decodeScenarios(array: JSONArray): List<FinancialScenario> {
    return List(array.length()) { index ->
        val entry = array.getJSONObject(index)
        val changes = entry.getJSONArray("changes")
        FinancialScenario(entry.getString("id"), entry.getString("name"), entry.scenarioReference(),
            List(changes.length()) {
                val item = changes.getJSONObject(it)
                val month = YearMonth.parse(item.getString("month"))
                val lastMonth = when {
                    !item.has("lastMonth") -> month
                    item.isNull("lastMonth") -> null
                    else -> YearMonth.parse(item.getString("lastMonth"))
                }
                ScenarioChange(month, item.getString("description"), item.requiredInteger("cents"),
                    lastMonth, item.optBoolean("enabled", true), item.optJSONObject("purchase")?.scenarioPurchase(),
                    item.optJSONObject("advance")?.let { move ->
                        ScenarioAdvance(move.getJSONObject("bill").scenarioBill(), LocalDate.parse(move.getString("date")),
                            if (move.isNull("part")) null else move.getString("part"))
                    }, item.optJSONObject("official")?.let { adjustment ->
                        ScenarioOfficialChange(adjustment.getJSONObject("source").scenarioOfficialSource(),
                            adjustment.requiredInteger("remaining"), adjustment.optJSONArray("following")?.let { occurrences ->
                                List(occurrences.length()) { occurrences.getJSONObject(it).scenarioOfficialSource() }
                            }.orEmpty())
                    })
            }, entry.optJSONArray("revisions")?.let { revisions ->
                List(revisions.length()) { revisions.getJSONObject(it).scenarioReference() }
            }.orEmpty(), entry.optInt("displayHorizon", 12))
    }
}

private fun JSONObject.scenarioReference(): ScenarioReference {
    val margins = getJSONObject("margins")
    return ScenarioReference(requiredInteger("captured"), margins.keys().asSequence().associate { month ->
        YearMonth.parse(month) to if (margins.isNull(month)) null else margins.requiredInteger(month)
    }, if (isNull("startDay")) null else Math.toIntExact(requiredInteger("startDay")),
        optJSONArray("bills")?.let { bills -> List(bills.length()) { bills.getJSONObject(it).scenarioBill() } }.orEmpty(),
        optJSONArray("sources")?.let { sources ->
            List(sources.length()) { sources.getJSONObject(it).scenarioOfficialSource() }
        }.orEmpty())
}

private fun ScenarioOfficialSource.toJson() = JSONObject()
    .put("id", id).put("title", title).put("type", type.name)
    .put("month", month.toString()).put("due", due?.toString()).put("cents", cents)
    .put("series", seriesId).put("minimum", minimumCents).put("maximum", maximumCents)

private fun JSONObject.scenarioOfficialSource() = ScenarioOfficialSource(
    getString("id"), getString("title"), ScenarioSourceType.valueOf(getString("type")),
    YearMonth.parse(getString("month")), if (isNull("due")) null else LocalDate.parse(getString("due")),
    requiredInteger("cents"), if (isNull("series")) null else getString("series"),
    if (has("minimum")) requiredInteger("minimum") else if (getString("type") == "INCOME") 0L else requiredInteger("cents"),
    if (has("maximum")) requiredInteger("maximum") else br.com.contasalfa.finance.MAX_AMOUNT_CENTS,
)

private fun JSONObject.requiredInteger(key: String): Long {
    val value = get(key)
    require(value is Int || value is Long) { "Valor de cenário inválido: $key." }
    return (value as Number).toLong()
}

private fun ScenarioPurchase.toJson() = JSONObject()
    .put("date", date.toString()).put("price", priceCents).put("cash", cashCents)
    .put("cards", JSONArray(cards.map { card ->
        JSONObject().put("id", card.cardId).put("name", card.name).put("close", card.closingDay)
            .put("due", card.dueDay).put("count", card.count).put("interest", card.interest.toPlainString())
            .put("principal", card.principalCents ?: JSONObject.NULL)
            .put("available", card.availableCents ?: JSONObject.NULL)
    }))

private fun JSONObject.scenarioPurchase(): ScenarioPurchase {
    val cards = getJSONArray("cards")
    return ScenarioPurchase(LocalDate.parse(getString("date")), requiredInteger("price"), requiredInteger("cash"),
        List(cards.length()) { index ->
            val card = cards.getJSONObject(index)
            ScenarioCardPayment(card.getString("id"), card.getString("name"),
                Math.toIntExact(card.requiredInteger("close")), Math.toIntExact(card.requiredInteger("due")),
                Math.toIntExact(card.requiredInteger("count")), card.getString("interest").toBigDecimal(),
                if (card.isNull("principal")) null else card.requiredInteger("principal"),
                if (card.isNull("available")) null else card.requiredInteger("available"))
        })
}

private fun ScenarioBill.toJson() = JSONObject().put("id", id).put("title", title)
    .put("due", due.toString()).put("cents", cents)
    .put("parts", JSONArray(parts.map { JSONObject().put("id", it.id).put("title", it.title).put("cents", it.cents) }))

private fun JSONObject.scenarioBill() = ScenarioBill(getString("id"), getString("title"),
    LocalDate.parse(getString("due")), requiredInteger("cents"), optJSONArray("parts")?.let { rows ->
        List(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            ScenarioBillPart(row.getString("id"), row.getString("title"), row.requiredInteger("cents"))
        }
    }.orEmpty())
