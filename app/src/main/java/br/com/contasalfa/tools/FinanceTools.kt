package br.com.contasalfa.tools

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.R
import br.com.contasalfa.finance.UpcomingPayment
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.financialCompetence
import br.com.contasalfa.finance.insightEvidenceHistory
import br.com.contasalfa.data.RecordedInsight
import br.com.contasalfa.finance.planWarning
import br.com.contasalfa.finance.shouldNotifyPlan
import br.com.contasalfa.finance.toolDateFormat
import br.com.contasalfa.finance.upcomingPayments
import java.time.LocalDate
import java.time.Duration
import java.time.ZonedDateTime
import androidx.work.workDataOf
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class ToolSetting(val title: String, val initial: Boolean) {
    PLAN("Notificar quando o plano estourar", false),
    DUE("Notificar antes do vencimento", false),
    PROJECTION("Mostrar projeção nos itens da lista", true),
    FREQUENT("Mostrar frequentes e sugestões", true),
}

internal data class ToolSettings(
    val enabled: Set<ToolSetting> = ToolSetting.entries.filter { it.initial }.toSet(),
    val leadDays: Int = 3,
    val overrides: Map<String, Int> = emptyMap(),
    val reminderMinute: Int? = DEFAULT_REMINDER_MINUTE,
) {
    fun lead(key: String): Int = overrides[key] ?: leadDays
}

internal class FinanceTools(private val app: ContasAlfaApplication) {
    private val prefs = app.getSharedPreferences("finance_tools", Context.MODE_PRIVATE)
    private val notificationLock = Mutex()
    val settings = MutableStateFlow(if (br.com.contasalfa.DemoEnvironment.active) ToolSettings() else readSettings())

    private fun readSettings() = ToolSettings(
        ToolSetting.entries.filterTo(mutableSetOf()) { prefs.getBoolean(it.name, it.initial) },
        prefs.getInt("leadDays", 3),
        prefs.all.mapNotNull { (key, value) ->
            if (key.startsWith("lead:") && value is Int) key.removePrefix("lead:") to value else null
        }.toMap(),
        // Existing reminders had no daily time. Do not postpone them on upgrade.
        when {
            prefs.contains(REMINDER_MINUTE_KEY) -> prefs.getInt(REMINDER_MINUTE_KEY, DEFAULT_REMINDER_MINUTE)
            prefs.contains(ToolSetting.PLAN.name) || prefs.contains(ToolSetting.DUE.name) -> null
            else -> DEFAULT_REMINDER_MINUTE
        },
    )

    fun setReminderMinute(minute: Int) {
        require(minute in 0 until 1440)
        if (br.com.contasalfa.DemoEnvironment.active) {
            settings.value = settings.value.copy(reminderMinute = minute)
            return
        }
        prefs.edit().putInt(REMINDER_MINUTE_KEY, minute).apply()
        settings.value = readSettings()
        scheduleDaily()
    }

    // WorkManager can defer a reminder under battery restrictions. A local calendar date,
    // rather than a fixed 24-hour interval, preserves the selected time across DST.
    internal fun scheduleDaily(now: ZonedDateTime = ZonedDateTime.now()) {
        if (br.com.contasalfa.DemoEnvironment.active) return
        val config = settings.value
        val minute = config.reminderMinute ?: return
        if (config.enabled.none { it == ToolSetting.DUE || it == ToolSetting.PLAN }) return
        val target = nextReminder(now, minute)
        val request = OneTimeWorkRequestBuilder<FinanceToolsWorker>()
            .setInitialDelay(Duration.between(now, target).toMillis().coerceAtLeast(1L), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(REMINDER_MINUTE_KEY to minute, "day" to target.toLocalDate().toEpochDay()))
            .build()
        WorkManager.getInstance(app).enqueueUniqueWork(
            "arcanum-reminder-${target.toInstant().epochSecond}", ExistingWorkPolicy.KEEP, request)
    }

    private fun canSendReminder(scheduledMinute: Int?): Boolean =
        !br.com.contasalfa.DemoEnvironment.active && !app.backups.restoring.value &&
            settings.value.reminderMinute == scheduledMinute

    fun setEnabled(setting: ToolSetting, enabled: Boolean) {
        if (br.com.contasalfa.DemoEnvironment.active) {
            val current = settings.value
            settings.value = current.copy(enabled = if (enabled) current.enabled + setting else current.enabled - setting)
            return
        }
        val editor = prefs.edit().putBoolean(setting.name, enabled)
        if (setting == ToolSetting.PLAN || setting == ToolSetting.DUE) {
            settings.value.reminderMinute?.let { editor.putInt(REMINDER_MINUTE_KEY, it) }
        }
        editor.apply()
        settings.value = readSettings()
        if (setting == ToolSetting.PLAN || setting == ToolSetting.DUE) schedule()
    }

    fun suppressReminder(key: String) {
        if (br.com.contasalfa.DemoEnvironment.active) {
            settings.value = settings.value.copy(overrides = settings.value.overrides + (key to -1))
            return
        }
        prefs.edit().putInt("lead:$key", -1).apply()
        settings.value = readSettings()
    }

    fun setLead(key: String?, days: Int?) {
        require(days == null || days in 0..30)
        if (br.com.contasalfa.DemoEnvironment.active) {
            val current = settings.value
            settings.value = if (key == null) current.copy(leadDays = days ?: 3)
                else current.copy(overrides = if (days == null) current.overrides - key else current.overrides + (key to days))
            return
        }
        val name = key?.let { "lead:$it" } ?: "leadDays"
        val edit = prefs.edit()
        if (days == null) edit.remove(name) else edit.putInt(name, days)
        edit.apply()
        settings.value = readSettings()
    }

    fun observePayments(today: LocalDate) = YearMonth.from(today).let { now ->
        val periods = (-1L..2).map(now::plusMonths)
        val fixed = periods.drop(1).map { month ->
            app.planningRepository.commitments(month).map { month to it }
        }
        combine(combine(fixed) { it.toList() }, app.cardRepository.state) { commitments, cards ->
            upcomingPayments(today, commitments, cards, periods)
        }
    }

    fun refreshAfterRestore() {
        if (br.com.contasalfa.DemoEnvironment.active) return
        settings.value = readSettings()
        prefs.edit().also { edit ->
            prefs.all.keys.filter { it.startsWith("limit:") }.forEach(edit::remove)
        }.apply()
        val manager = app.getSystemService(NotificationManager::class.java)
        manager.activeNotifications.filter { it.tag == "plan" || it.tag == "payments" || it.tag == "limits" }.forEach {
            manager.cancel(it.tag, it.id)
        }
        schedule()
        val work = WorkManager.getInstance(app)
        val name = "arcanum-restored-reminders"
        if (settings.value.enabled.any { it == ToolSetting.PLAN || it == ToolSetting.DUE }) {
            work.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<FinanceToolsWorker>().build())
        } else {
            work.cancelUniqueWork(name)
        }
    }

    fun schedule() {
        if (br.com.contasalfa.DemoEnvironment.active) return
        scheduleDaily()
        val request = PeriodicWorkRequestBuilder<FinanceToolsWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
            "arcanum-finance-tools", ExistingPeriodicWorkPolicy.KEEP, request,
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun watchLimits() {
        val settings = app.preferencesRepository
        val today = flow {
            while (true) {
                emit(br.com.contasalfa.DemoEnvironment.today())
                delay(30_000)
            }
        }.distinctUntilChanged()
        combine(today, settings.financialMonthStart, settings.limitPresentation, app.backups.restoring) {
                date, day, configuration, restoring ->
            Triple(financialCompetence(date, day), day, configuration) to restoring
        }.distinctUntilChanged().flatMapLatest { (parameters, restoring) ->
            val (month, day, configuration) = parameters
            if (restoring) emptyFlow()
            else app.financeRepository.observeLimitWarnings(month, day, configuration)
                .map { checkLimitWarnings(month, day, it) }
        }.collect {}
    }

    suspend fun checkBackgroundObservations(today: LocalDate) {
        if (app.backups.restoring.value) return
        val settings = app.preferencesRepository
        val day = settings.financialMonthStart.first()
        val month = financialCompetence(today, day)
        val configuration = settings.limitPresentation.first()
        checkLimitWarnings(month, day, app.financeRepository.observeLimitWarnings(month, day, configuration).first())
        recordClosedInsights(app.financeRepository, settings, today) { !app.backups.restoring.value }
    }

    suspend fun checkPlan(today: LocalDate, overrun: Long, scheduledMinute: Int? = null) = notificationLock.withLock {
        if (!canSendReminder(scheduledMinute)) return@withLock
        val key = "plan:${YearMonth.from(today)}"
        val wasOver = prefs.getBoolean(key, false)
        val isOver = overrun > 0
        val day = today.toString()
        val edit = prefs.edit().putBoolean(key, isOver)
        if (ToolSetting.PLAN in settings.value.enabled && app.canNotify() &&
            shouldNotifyPlan(overrun, wasOver, prefs.getString("plan:last", null) == day)) {
            post("plan", 1, "Alerta do plano", planWarning(overrun))
            edit.putString("plan:last", day)
        }
        edit.apply()
    }

    suspend fun checkPayments(today: LocalDate, payments: List<UpcomingPayment>, scheduledMinute: Int? = null) = notificationLock.withLock {
        if (!canSendReminder(scheduledMinute)) return@withLock
        val config = settings.value
        if (ToolSetting.DUE !in config.enabled || !app.canNotify()) return@withLock
        val edit = prefs.edit()
        prefs.all.forEach { (key, date) ->
            if (key.startsWith("sent:") && date is String && date < today.minusDays(35).toString()) edit.remove(key)
        }
        payments.forEach { payment ->
            val remaining = ChronoUnit.DAYS.between(today, payment.due)
            val key = "sent:${payment.occurrence}:${payment.due}"
            if (remaining in 0L..config.lead(payment.preferenceKey).toLong() && !prefs.contains(key)) {
                post("payments", payment.occurrence.hashCode(), payment.title,
                    "${formatMoney(payment.cents)} · vence em ${payment.due.format(toolDateFormat)}")
                edit.putString(key, today.toString())
            }
        }
        edit.apply()
    }

    suspend fun checkLimitWarnings(
        month: YearMonth,
        startDay: Int,
        observations: List<br.com.contasalfa.finance.LimitWarningObservation>,
    ) = notificationLock.withLock {
        if (br.com.contasalfa.DemoEnvironment.active) return@withLock
        if (app.backups.restoring.value) return@withLock
        val prefix = "limit:$month:"
        val edit = prefs.edit()
        val activeKeys = hashSetOf<String>()
        val canNotify = app.canNotify()
        observations.forEach { observation ->
            val category = android.net.Uri.encode(observation.key)
            val crossed = mutableListOf<Int>()
            observation.thresholds.forEach { percent ->
                val key = "$prefix$category:$percent"
                activeKeys += key
                val above = observation.reached(percent)
                val previous = prefs.getString(key, null)
                val unseen = !prefs.getBoolean("notified:$key", false)
                if (canNotify && unseen &&
                    br.com.contasalfa.finance.crossedLimitThreshold(previous, observation.limit, above, startDay, observation.warning)) {
                    crossed += percent
                    edit.putBoolean("notified:$key", true)
                }
                edit.putString(key, "${observation.limit}:$above:$startDay:${observation.warning}")
            }
            crossed.maxOrNull()?.let { percent ->
                post("limits", "$month:$category".hashCode(), "Limite de ${observation.name}",
                    "$percent% atingido · ${formatMoney(observation.used)} de ${formatMoney(observation.limit)}")
            }
        }
        prefs.all.keys.filter { it.startsWith("limit:") && it !in activeKeys || it.startsWith("notified:limit:") &&
            it.substringAfter("notified:limit:").substringBefore(':') < month.minusMonths(2).toString() }
            .forEach { edit.remove(it) }
        edit.apply()
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun post(channel: String, id: Int, title: String, message: String) {
        val manager = app.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(channel,
            when (channel) {
                "plan" -> "Alertas do plano"
                "limits" -> "Avisos de limites"
                else -> "Vencimentos e lembretes"
            },
            NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(channel, id, NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.mipmap.ic_launcher).setContentTitle(title).setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(open).setAutoCancel(true).build())
    }
}

internal suspend fun recordClosedInsights(
    finance: br.com.contasalfa.data.FinanceRepository,
    preferences: br.com.contasalfa.data.PreferencesRepository,
    today: LocalDate,
    canRecord: () -> Boolean = { true },
) {
    if (!canRecord()) return
    val day = preferences.financialMonthStart.first()
    val sensitivity = preferences.insightSensitivity.first()
    val month = financialCompetence(today, day)
    val trend = finance.realizedTrend(month, day).first()
    val evidence = insightEvidenceHistory(trend, day, today, sensitivity)
    if (canRecord()) preferences.recordInsightHistory(evidence.map { RecordedInsight(day, today, it) })
}

internal fun Context.canNotify(): Boolean =
    (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED) && NotificationManagerCompat.from(this).areNotificationsEnabled()

class FinanceToolsWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as ContasAlfaApplication
        if (br.com.contasalfa.DemoEnvironment.active) return Result.success()
        val tools = app.financeTools
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        val minute = inputData.getInt(REMINDER_MINUTE_KEY, -1).takeIf { it in 0 until 1440 }
        return try {
            tools.scheduleDaily(now)
            if (minute == null) tools.checkBackgroundObservations(today)
            if (minute != tools.settings.value.reminderMinute) return Result.success()
            if (minute != null) {
                val day = inputData.getLong("day", Long.MIN_VALUE)
                if (day != today.toEpochDay() || now.isBefore(reminderAt(today, minute, now))) return Result.success()
                if (app.backups.restoring.value) return Result.retry()
            }
            if (ToolSetting.PLAN in tools.settings.value.enabled) {
                val summary = app.financeRepository.observeSummary(YearMonth.from(today)).first()
                tools.checkPlan(today, calculateMonthlyBudget(summary, today).planOverrunCents, minute)
            }
            if (ToolSetting.DUE in tools.settings.value.enabled) tools.checkPayments(today, tools.observePayments(today).first(), minute)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
