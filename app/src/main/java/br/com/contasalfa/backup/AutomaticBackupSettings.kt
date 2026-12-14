package br.com.contasalfa.backup

import android.content.Context
import android.net.Uri
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

internal enum class AutomaticFrequency(val label: String) {
    DAILY("Diário"), WEEKLY("Semanal"), MONTHLY("Mensal");

    fun next(after: LocalDate): LocalDate = when (this) {
        DAILY -> after.plusDays(1)
        WEEKLY -> after.plusWeeks(1)
        MONTHLY -> after.plusMonths(1)
    }
}

internal enum class BackupHistoryKind(val label: String) {
    MANUAL("Exportação manual"), AUTOMATIC("Cópia automática"),
    FOLDER_UNAVAILABLE("Pasta automática indisponível"), FAILED("Cópia automática falhou"),
    RETENTION_FAILED("Falha ao remover uma cópia antiga"),
}

internal data class BackupHistoryEntry(val dateMillis: Long, val kind: BackupHistoryKind)

internal data class AutomaticBackupOptions(
    val frequency: AutomaticFrequency = AutomaticFrequency.WEEKLY,
    val retention: Int = 5,
    val due: LocalDate = br.com.contasalfa.DemoEnvironment.today(),
)

internal class AutomaticBackupSettings(context: Context) {
    private val preferences = context.getSharedPreferences("automatic_backup", Context.MODE_PRIVATE)
    private val optionsState = MutableStateFlow(readOptions())
    val options = optionsState.asStateFlow()
    private val historyState = MutableStateFlow(readHistory())
    val history = historyState.asStateFlow()

    private fun readOptions(): AutomaticBackupOptions {
        val frequency = AutomaticFrequency.entries.firstOrNull { it.name == preferences.getString("frequency", null) }
            ?: AutomaticFrequency.WEEKLY
        val due = preferences.getLong("due", br.com.contasalfa.DemoEnvironment.today().toEpochDay())
        return AutomaticBackupOptions(frequency, preferences.getInt("retention", 5), LocalDate.ofEpochDay(due))
    }

    @Synchronized
    fun setOptions(frequency: AutomaticFrequency, retention: Int, today: LocalDate = br.com.contasalfa.DemoEnvironment.today()) {
        require(retention in 1..30)
        val current = options.value
        val due = if (current.frequency == frequency && preferences.contains("due")) current.due else frequency.next(today)
        saveOptions(AutomaticBackupOptions(frequency, retention, due))
    }

    @Synchronized
    fun start(today: LocalDate = br.com.contasalfa.DemoEnvironment.today()) {
        val current = options.value
        saveOptions(current.copy(due = current.frequency.next(today)))
    }

    private fun saveOptions(value: AutomaticBackupOptions) {
        check(preferences.edit().putString("frequency", value.frequency.name).putInt("retention", value.retention)
            .putLong("due", value.due.toEpochDay()).commit())
        optionsState.value = value
    }

    @Synchronized
    fun complete(folder: Uri, document: Uri, name: String, today: LocalDate) {
        val current = options.value
        val due = current.frequency.next(today)
        val ownership = JSONObject().put("folder", folder.toString()).put("name", name)
        check(preferences.edit().putString("owned:$document", ownership.toString()).putLong("due", due.toEpochDay()).commit())
        optionsState.value = current.copy(due = due)
        record(BackupHistoryKind.AUTOMATIC)
    }

    @Synchronized
    fun ownedDocuments(folder: Uri): Map<String, String> = preferences.all.mapNotNull { (key, value) ->
        if (!key.startsWith("owned:") || value !is String) return@mapNotNull null
        val owned = runCatching { JSONObject(value) }.getOrNull() ?: return@mapNotNull null
        if (owned.optString("folder") != folder.toString()) return@mapNotNull null
        key.removePrefix("owned:") to owned.getString("name")
    }.toMap()

    @Synchronized
    fun forget(document: Uri) {
        preferences.edit().remove("owned:$document").apply()
    }

    @Synchronized
    fun record(kind: BackupHistoryKind) {
        val entries = (listOf(BackupHistoryEntry(System.currentTimeMillis(), kind)) + historyState.value).take(50)
        val data = JSONArray(entries.map { JSONObject().put("date", it.dateMillis).put("kind", it.kind.name) })
        preferences.edit().putString("history", data.toString()).apply()
        historyState.value = entries
    }

    private fun readHistory(): List<BackupHistoryEntry> = runCatching {
        val data = JSONArray(preferences.getString("history", "[]"))
        List(data.length()) { index ->
            val item = data.getJSONObject(index)
            BackupHistoryEntry(item.getLong("date"), BackupHistoryKind.valueOf(item.getString("kind")))
        }
    }.getOrDefault(emptyList())
}
