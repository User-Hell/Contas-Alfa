package br.com.contasalfa.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.json.JSONObject
import java.util.UUID
import java.time.YearMonth
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.contasAlfaPreferences by preferencesDataStore(name = "contas_alfa_settings")

class PreferencesRepository internal constructor(context: Context) {
    private val preferences = context.applicationContext.contasAlfaPreferences
    private val mascotEnabledKey = booleanPreferencesKey("mascot_enabled")

    val mascotEnabled: Flow<Boolean> = preferences.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it[mascotEnabledKey] ?: true }

    private val lightKey = booleanPreferencesKey("light_theme")
    val lightTheme: Flow<Boolean> = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[lightKey] ?: false }

    fun commitments(month: YearMonth): Flow<List<FixedCommitment>> = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { values ->
            values.asMap().mapNotNull { (key, value) ->
                if (!key.name.startsWith("fixed_item_") || value !is String) return@mapNotNull null
                val id = key.name.removePrefix("fixed_item_")
                val item = JSONObject(value)
                val start = YearMonth.parse(item.getString("month"))
                val end = item.optString("endsBefore").takeIf { it.isNotBlank() }?.let(YearMonth::parse)
                if (start > month || end != null && month >= end) return@mapNotNull null
                FixedCommitment(id, item.getString("name"), item.getLong("cents"),
                    item.getBoolean("income"), start, values[booleanPreferencesKey("fixed_paid_${month}_$id")] ?: false)
            }.sortedBy { it.name }
        }

    suspend fun addCommitment(month: YearMonth, name: String, cents: Long, income: Boolean) {
        require(name.isNotBlank() && cents > 0)
        val key = stringPreferencesKey("fixed_item_" + UUID.randomUUID())
        val value = JSONObject().put("month", month.toString()).put("name", name)
            .put("cents", cents).put("income", income).toString()
        preferences.edit { it[key] = value }
    }

    suspend fun setCommitmentPaid(month: YearMonth, id: String, paid: Boolean) {
        preferences.edit { it[booleanPreferencesKey("fixed_paid_${month}_$id")] = paid }
    }

    suspend fun endCommitment(month: YearMonth, id: String) {
        val key = stringPreferencesKey("fixed_item_$id")
        preferences.edit { values ->
            val item = values[key]?.let(::JSONObject) ?: return@edit
            val oldEnd = item.optString("endsBefore").takeIf { it.isNotBlank() }?.let(YearMonth::parse)
            if (oldEnd == null || month < oldEnd) values[key] = item.put("endsBefore", month.toString()).toString()
        }
    }

    fun categoryLimits(month: YearMonth): Flow<Map<String, Long>> {
        val prefix = "category_limit_${month}_"
        return preferences.data
            .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
            .map { values ->
                values.asMap().mapNotNull { (key, value) ->
                    if (key.name.startsWith(prefix) && value is Long && value > 0)
                        key.name.removePrefix(prefix) to value else null
                }.toMap()
            }
    }

    suspend fun setCategoryLimit(month: YearMonth, category: String, cents: Long?) {
        require(category.isNotBlank() && (cents == null || cents > 0))
        val key = longPreferencesKey("category_limit_${month}_${category.trim()}")
        preferences.edit { if (cents == null) it.remove(key) else it[key] = cents }
    }

    suspend fun setLightTheme(light: Boolean) {
        preferences.edit { it[lightKey] = light }
    }

    suspend fun setMascotEnabled(enabled: Boolean) {
        preferences.edit { it[mascotEnabledKey] = enabled }
    }
}
