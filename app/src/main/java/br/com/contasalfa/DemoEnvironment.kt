package br.com.contasalfa

import android.app.Application
import android.content.Context
import android.os.Build
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

internal object DemoEnvironment {
    private val referenceDate = LocalDate.of(2026, 12, 16)
    var active: Boolean = false
        private set

    fun initialize(context: Context): Context {
        val process = if (Build.VERSION.SDK_INT >= 28) Application.getProcessName()
            else File("/proc/self/cmdline").inputStream().buffered().use { stream ->
                generateSequence { stream.read().takeIf { it > 0 } }.map(Int::toChar).joinToString("")
            }
        active = process == "${context.packageName}:demo"
        return storageContext(context)
    }

    fun storageContext(context: Context): Context =
        if (active) context.createDeviceProtectedStorageContext() else context

    @Volatile private var visualDate: LocalDate? = null

    internal fun setVisualDate(context: Context, date: LocalDate?) {
        check(context.applicationContext.packageName == "br.com.contasalfa.cadastros.test" && !active)
        visualDate = date
    }

    fun today(): LocalDate = if (active) referenceDate else visualDate ?: LocalDate.now()
    fun month(): YearMonth = YearMonth.from(today())
}
