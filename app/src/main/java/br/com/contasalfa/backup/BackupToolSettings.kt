package br.com.contasalfa.backup

import android.content.Context
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.tools.ToolSetting

internal class BackupToolSettings(private val context: Context) {
    private val preferences = context.getSharedPreferences("finance_tools", Context.MODE_PRIVATE)

    fun snapshot(): Map<String, Any> = buildMap {
        preferences.all.forEach { (key, value) ->
            if (isBackupToolSetting(key, value)) put(key, checkNotNull(value))
        }
    }

    fun restore(values: Map<String, Any>, replace: Boolean) {
        val previous = snapshot()
        val edit = preferences.edit()
        if (replace) previous.keys.forEach(edit::remove)
        values.forEach { (key, value) ->
            require(isBackupToolSetting(key, value))
            if (replace || key !in previous) {
                when (value) {
                    is Boolean -> edit.putBoolean(key, value)
                    is Int -> edit.putInt(key, value)
                }
            }
        }
        check(edit.commit()) { "Não foi possível restaurar as configurações de lembretes." }
    }

    fun refresh() {
        (context as? ContasAlfaApplication)?.financeTools?.refreshAfterRestore()
    }
}

internal fun isBackupToolSetting(key: String, value: Any?): Boolean = when {
    ToolSetting.entries.any { it.name == key } -> value is Boolean
    key == br.com.contasalfa.tools.REMINDER_MINUTE_KEY -> value is Int && value in 0 until 1440
    key == "leadDays" -> value is Int && value in 0..30
    key.startsWith("lead:") && key.length in 6..256 ->
        value is Int && (value in 0..30 || value == -1 && key.startsWith("lead:fixed:"))
    else -> false
}
