package br.com.contasalfa.data

import br.com.contasalfa.mascot.KyuPhrases
import br.com.contasalfa.mascot.KyuMediaOptions
import br.com.contasalfa.mascot.decodeKyuMedia
import br.com.contasalfa.mascot.mediaKey
import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.mascot.phraseKey
import br.com.contasalfa.mascot.defaultPhrases
import android.content.Context
import br.com.contasalfa.app.SemanticColors
import br.com.contasalfa.app.decodeRoles
import br.com.contasalfa.app.encodeRoles
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import br.com.contasalfa.app.DefaultAccent
import org.json.JSONObject
import kotlinx.coroutines.flow.first
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.contasAlfaPreferences by preferencesDataStore(name = "contas_alfa_settings")

class PreferencesRepository internal constructor(private val preferences: DataStore<Preferences>) {
    internal constructor(context: Context) : this(context.applicationContext.contasAlfaPreferences)
    private val mediaKeys = MascotExpression.entries.associateWith { stringPreferencesKey(it.mediaKey) }
    internal val kyuMedia = preferences.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { stored -> mediaKeys.mapValues { (_, key) -> stored[key]?.let(::decodeKyuMedia) ?: KyuMediaOptions() } }

    private val motionKey = booleanPreferencesKey("kyu_reduce_motion")
    internal val kyuReduceMotion = preferences.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[motionKey] ?: false }

    internal suspend fun setKyuReduceMotion(enabled: Boolean) {
        preferences.edit { it[motionKey] = enabled }
    }

    private val phraseKeys = MascotExpression.entries.associateWith { stringPreferencesKey(it.phraseKey) }
    internal val kyuPhrases = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { stored -> phraseKeys.mapValues { (expression, key) -> stored[key]?.let(KyuPhrases::decode) ?: expression.defaultPhrases() } }

    private val kyuCommitKey = stringPreferencesKey("kyu_media_commit")
    internal suspend fun committedKyuMedia(): String? = preferences.data.first()[kyuCommitKey]

    internal suspend fun savePhrases(expression: MascotExpression, config: KyuPhrases, media: KyuMediaOptions? = null,
        commit: String? = null) {
        val key = phraseKeys.getValue(expression)
        preferences.edit { stored ->
            if (config.lines.isEmpty()) stored.remove(key) else stored[key] = config.encode()
            media?.let { stored[mediaKeys.getValue(expression)] = it.encode() }
            if (commit != null) stored[kyuCommitKey] = commit
        }
    }

    private val mascotEnabledKey = booleanPreferencesKey("mascot_enabled")

    val mascotEnabled: Flow<Boolean> = preferences.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it[mascotEnabledKey] ?: true }

    private val seedKey = intPreferencesKey("accent_seed")
    val accentSeed = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[seedKey] ?: DefaultAccent }

    suspend fun setAccentSeed(seed: Int) {
        preferences.edit { it[seedKey] = seed or 0xFF000000.toInt() }
    }

    private val organizationKey = booleanPreferencesKey("drawer_organization")
    private val insightsKey = booleanPreferencesKey("drawer_insights")
    internal val drawerGroups = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { (it[organizationKey] ?: true) to (it[insightsKey] ?: true) }

    internal suspend fun setDrawerGroup(organization: Boolean, expanded: Boolean) {
        preferences.edit { it[if (organization) organizationKey else insightsKey] = expanded }
    }

    private val navKey = stringPreferencesKey("navigation_options")
    internal val navigation = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[navKey]?.let(br.com.contasalfa.app.NavigationOptions::decode) ?: br.com.contasalfa.app.NavigationOptions() }

    internal suspend fun setNavigation(options: br.com.contasalfa.app.NavigationOptions) {
        preferences.edit { it[navKey] = options.encode() }
    }

    private val systemThemeKey = booleanPreferencesKey("system_theme")
    val systemTheme = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[systemThemeKey] ?: false }
    private val lightSeedKey = intPreferencesKey("accent_light")
    private val darkSeedKey = intPreferencesKey("accent_dark")
    internal val themeSeeds = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { stored ->
            val legacy = stored[seedKey] ?: DefaultAccent
            (stored[lightSeedKey] ?: legacy) to (stored[darkSeedKey] ?: legacy)
        }

    private val lightRolesKey = stringPreferencesKey("semantic_light")
    private val darkRolesKey = stringPreferencesKey("semantic_dark")
    internal val semanticColors = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { stored -> SemanticColors(stored[lightRolesKey]?.let(::decodeRoles).orEmpty(),
            stored[darkRolesKey]?.let(::decodeRoles).orEmpty()) }

    internal suspend fun applyAppearance(system: Boolean, light: Boolean, lightSeed: Int, darkSeed: Int,
        semantic: SemanticColors? = null) {
        preferences.edit { stored ->
            stored[systemThemeKey] = system
            stored[lightKey] = light
            stored[lightSeedKey] = lightSeed or 0xFF000000.toInt()
            stored[darkSeedKey] = darkSeed or 0xFF000000.toInt()
            semantic?.let {
                stored[lightRolesKey] = it.light.encodeRoles()
                stored[darkRolesKey] = it.dark.encodeRoles()
            }
        }
    }

    private val lightKey = booleanPreferencesKey("light_theme")
    val lightTheme: Flow<Boolean> = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[lightKey] ?: false }

    private val financialMonthKey = intPreferencesKey("financial_month_start")
    val financialMonthStart = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[financialMonthKey]?.takeIf { day -> day in 1..31 } ?: 1 }

    suspend fun setFinancialMonthStart(day: Int) {
        require(day in 1..31)
        preferences.edit { it[financialMonthKey] = day }
    }

    private val habitCategoryKey = stringPreferencesKey("calendar_habit_category")
    internal val habitCategory = preferences.data.map { it[habitCategoryKey] }

    internal suspend fun setHabitCategory(value: String?) {
        require(value == null || value.isNotBlank() && value.length <= 240)
        preferences.edit { if (value == null) it.remove(habitCategoryKey) else it[habitCategoryKey] = value }
    }

    private val calendarContextKey = stringPreferencesKey(CALENDAR_PREFERENCES_KEY)
    internal val calendarContext = preferences.data.map { stored ->
        stored[calendarContextKey]?.let(::decodeCalendarPreferences) ?: CalendarPreferences()
    }

    internal suspend fun updateCalendarContext(editContext: (CalendarPreferences) -> CalendarPreferences) {
        preferences.edit { stored ->
            val next = editContext(stored[calendarContextKey]?.let(::decodeCalendarPreferences) ?: CalendarPreferences())
            val encoded = next.encode()
            require(decodeCalendarPreferences(encoded) == next)
            if (next == CalendarPreferences()) stored.remove(calendarContextKey) else stored[calendarContextKey] = encoded
        }
    }

    private val calendarProjectionFilterKey = stringPreferencesKey("calendar_projection_filter")
    internal val calendarProjectionFilter = preferences.data.map {
        it[calendarProjectionFilterKey]?.let { saved ->
            br.com.contasalfa.finance.CalendarProjectionFilter.entries.firstOrNull { entry -> entry.name == saved }
        } ?: br.com.contasalfa.finance.CalendarProjectionFilter.ALL
    }

    internal suspend fun setCalendarProjectionFilter(value: br.com.contasalfa.finance.CalendarProjectionFilter) {
        preferences.edit { it[calendarProjectionFilterKey] = value.name }
    }

    private val registrationRulesKey = stringPreferencesKey(REGISTRATION_RULES_KEY)
    internal val registrationRules = preferences.data.map { stored ->
        stored[registrationRulesKey]?.let(::decodeRegistrationRules) ?: RegistrationRules()
    }

    internal suspend fun changeRegistrationRules(change: (RegistrationRules) -> RegistrationRules) {
        preferences.edit { stored ->
            val previous = stored[registrationRulesKey]?.let(::decodeRegistrationRules) ?: RegistrationRules()
            val next = change(previous)
            if (next == RegistrationRules()) stored.remove(registrationRulesKey)
            else stored[registrationRulesKey] = next.encode()
        }
    }

    private val limitPresentationKey = stringPreferencesKey("limit_presentation")
    internal val limitPresentation = preferences.data.map { stored ->
        stored[limitPresentationKey]?.let(::decodeLimitPresentation).orEmpty()
    }

    internal suspend fun setLimitPresentation(name: String, value: LimitPresentation?) {
        val key = limitCategoryKey(name)
        require(key.isNotBlank())
        preferences.edit { stored ->
            val options = stored[limitPresentationKey]?.let(::decodeLimitPresentation).orEmpty().toMutableMap()
            val previous = options[key]
            if (previous?.categoryName != null) {
                options[key] = previous.copy(color = value?.color ?: previous.color, warningPercent = value?.warningPercent)
            } else if (value == null) options.remove(key) else options[key] = value
            if (options.isEmpty()) stored.remove(limitPresentationKey)
            else stored[limitPresentationKey] = encodeLimitPresentation(options)
        }
    }

    internal suspend fun registerCategory(name: String, icon: LimitIcon, color: Int) {
        val key = limitCategoryKey(name)
        require(key.isNotBlank())
        preferences.edit { stored ->
            val entries = stored[limitPresentationKey]?.let(::decodeLimitPresentation).orEmpty()
            require(key !in entries)
            stored[limitPresentationKey] = encodeLimitPresentation(entries + (key to LimitPresentation(color, null, name.trim(), icon)))
        }
    }

    internal suspend fun undoCategoryRegistration(name: String, icon: LimitIcon, color: Int) {
        val key = limitCategoryKey(name)
        preferences.edit { stored ->
            val entries = stored[limitPresentationKey]?.let(::decodeLimitPresentation).orEmpty()
            require(entries[key] == LimitPresentation(color, null, name.trim(), icon))
            if (entries.size == 1) stored.remove(limitPresentationKey)
            else stored[limitPresentationKey] = encodeLimitPresentation(entries - key)
        }
    }

    private val insightHistoryKey = stringPreferencesKey(INSIGHT_HISTORY_KEY)
    internal val insightHistory = preferences.data.map { it[insightHistoryKey]?.let(::decodeInsightHistory)?.values.orEmpty().toList() }

    internal suspend fun recordInsightHistory(items: List<RecordedInsight>) {
        if (items.isEmpty()) return
        preferences.edit { stored ->
            val existing = stored[insightHistoryKey]?.let(::decodeInsightHistory).orEmpty()
            val merged = items.associateBy { it.id } + existing
            if (merged.size != existing.size) stored[insightHistoryKey] = encodeInsightHistory(merged.values)
        }
    }

    private val insightSensitivityKey = stringPreferencesKey(br.com.contasalfa.finance.INSIGHT_SENSITIVITY_KEY)
    internal val insightSensitivity = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { stored -> stored[insightSensitivityKey]?.let { br.com.contasalfa.finance.InsightSensitivity.decode(it) }
            ?: br.com.contasalfa.finance.InsightSensitivity() }

    internal suspend fun setInsightSensitivity(value: br.com.contasalfa.finance.InsightSensitivity) {
        preferences.edit { it[insightSensitivityKey] = value.encode() }
    }

    private val agendaListKey = booleanPreferencesKey("home_agenda_list")
    internal val agendaList = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[agendaListKey] ?: false }

    internal suspend fun setAgendaList(enabled: Boolean) {
        preferences.edit { it[agendaListKey] = enabled }
    }

    private val displayKeys = HomeLayout.entries.associateWith { stringPreferencesKey(it.displayKey) }
    internal val homeDisplay = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { stored -> displayKeys.mapValues { (layout, key) -> stored[key]?.let(::decodeHomeDisplay) ?: layout.originalDisplay } }

    private val moduleKeys = HomeLayout.entries.associateWith { stringPreferencesKey(it.modulesKey) }
    internal val homeModules = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { stored -> moduleKeys.mapValues { (layout, key) -> stored[key]?.let(::decodeHomeModules) ?: layout.originalModules } }

    internal suspend fun setHomeModules(layout: HomeLayout, modules: List<HomeModule>, display: HomeDisplay? = null) {
        require(modules.distinct().size == modules.size)
        preferences.edit { stored ->
            val key = moduleKeys.getValue(layout)
            if (modules == layout.originalModules) stored.remove(key)
            else stored[key] = modules.joinToString(",") { it.name }
            if (display != null) {
                val displayKey = displayKeys.getValue(layout)
                if (display == layout.originalDisplay) stored.remove(displayKey)
                else stored[displayKey] = display.encode()
            }
        }
    }

    private val iconStyleKey = stringPreferencesKey("icon_style")
    internal val iconStyle = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[iconStyleKey] ?: if (it[glassIconsKey] == true) "GLASS" else "LINE" }

    internal suspend fun setIconStyle(style: String) {
        preferences.edit { it[iconStyleKey] = style }
    }

    private val glassIconsKey = booleanPreferencesKey("glass_icons")
    internal val glassIcons = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[glassIconsKey] ?: false }

    internal suspend fun setGlassIcons(enabled: Boolean) {
        preferences.edit { it[glassIconsKey] = enabled }
    }

    private val homeLayoutKey = stringPreferencesKey("home_layout")
    internal val homeLayout = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { stored -> HomeLayout.entries.firstOrNull { it.name == stored[homeLayoutKey] } ?: HomeLayout.ESSENTIAL }

    internal suspend fun setHomeLayout(layout: HomeLayout) {
        preferences.edit { it[homeLayoutKey] = layout.name }
    }

    private val privateHomeKey = booleanPreferencesKey("private_home")
    val privateHome: Flow<Boolean> = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[privateHomeKey] ?: false }

    suspend fun setPrivateHome(enabled: Boolean) {
        preferences.edit { it[privateHomeKey] = enabled }
    }

    internal suspend fun importPlanning(
        import: suspend (List<CategoryLimit>, List<FixedItem>, List<MonthlyPayment>) -> Unit,
    ) {
        val importedKey = booleanPreferencesKey("planning_in_room")
        val values = preferences.data.first()
        if (values[importedKey] == true) return
        val limits = mutableListOf<CategoryLimit>()
        val items = mutableListOf<FixedItem>()
        val payments = mutableListOf<MonthlyPayment>()
        for ((key, value) in values.asMap()) {
            val name = key.name
            when {
                name.startsWith("category_limit_") && value is Long -> {
                    val period = name.removePrefix("category_limit_")
                    val category = period.substringAfter('_')
                    if (value > 0) limits += CategoryLimit(period.substringBefore('_'), category, value,
                        defaultLimitIcon(category).name)
                }
                name.startsWith("fixed_item_") && value is String -> {
                    val item = JSONObject(value)
                    items += FixedItem(name.removePrefix("fixed_item_"), item.getString("name"),
                        item.getLong("cents"), item.getBoolean("income"), item.getString("month"),
                        item.optString("endsBefore").ifBlank { null })
                }
                name.startsWith("fixed_paid_") && value is Boolean -> {
                    val period = name.removePrefix("fixed_paid_")
                    payments += MonthlyPayment(period.substringBefore('_'), period.substringAfter('_'), value)
                }
            }
        }
        import(limits, items, payments)
        preferences.edit { it[importedKey] = true }
    }

    internal suspend fun backupPreferences(): Map<String, Any> =
        preferences.data.first().asMap().mapKeys { it.key.name }
            .filterKeys { it in setOf(insightHistoryKey.name, habitCategoryKey.name, calendarProjectionFilterKey.name, calendarContextKey.name, limitPresentationKey.name, registrationRulesKey.name, insightSensitivityKey.name, "light_theme", "accent_seed", "mascot_enabled", "private_home", "financial_month_start", "home_layout", agendaListKey.name, systemThemeKey.name, lightSeedKey.name, darkSeedKey.name, navKey.name, organizationKey.name, insightsKey.name, lightRolesKey.name, darkRolesKey.name, motionKey.name) || it in displayKeys.values.map { key -> key.name } || it in moduleKeys.values.map { key -> key.name } || it in phraseKeys.values.map { key -> key.name } || it in mediaKeys.values.map { key -> key.name } }

    internal suspend fun restorePreferences(values: Map<String, Any>, replace: Boolean) {
        preferences.edit { stored ->
            val registration = (values[registrationRulesKey.name] as? String)?.let(::decodeRegistrationRules)
            val localRegistration = stored[registrationRulesKey]?.let(::decodeRegistrationRules) ?: RegistrationRules()
            if (replace && registration == null) stored.remove(registrationRulesKey)
            if (registration != null) {
                stored[registrationRulesKey] = (if (replace) registration else RegistrationRules(
                    registration.plans + localRegistration.plans,
                    registration.invoiceMinimums + localRegistration.invoiceMinimums,
                    registration.weeklyLimits + localRegistration.weeklyLimits,
                )).encode()
            }
            val habitCategory = (values[habitCategoryKey.name] as? String)?.takeIf { it.isNotBlank() && it.length <= 240 }
            if (habitCategory != null && (replace || !stored.contains(habitCategoryKey))) stored[habitCategoryKey] = habitCategory
            else if (replace && habitCategory == null) stored.remove(habitCategoryKey)
            val calendarFilter = (values[calendarProjectionFilterKey.name] as? String)?.takeIf { saved ->
                br.com.contasalfa.finance.CalendarProjectionFilter.entries.any { it.name == saved }
            }
            if (calendarFilter != null && (replace || !stored.contains(calendarProjectionFilterKey))) {
                stored[calendarProjectionFilterKey] = calendarFilter
            } else if (replace && calendarFilter == null) stored.remove(calendarProjectionFilterKey)
            val context = (values[calendarContextKey.name] as? String)?.let(::decodeCalendarPreferences)
            val localContext = stored[calendarContextKey]?.let(::decodeCalendarPreferences)
            if (context != null) {
                val merged = if (replace || localContext == null) context
                    else localContext.copy(openings = context.openings + localContext.openings)
                stored[calendarContextKey] = merged.encode()
            } else if (replace) stored.remove(calendarContextKey)
            val incomingLimits = (values[limitPresentationKey.name] as? String)?.let(::decodeLimitPresentation).orEmpty()
            val localLimits = stored[limitPresentationKey]?.let(::decodeLimitPresentation).orEmpty()
            val limits = if (replace) incomingLimits else incomingLimits + localLimits
            if (limits.isEmpty()) stored.remove(limitPresentationKey)
            else stored[limitPresentationKey] = encodeLimitPresentation(limits)
            val restoredInsights = (values[insightHistoryKey.name] as? String)?.let(::decodeInsightHistory).orEmpty()
            val history = if (replace) restoredInsights else restoredInsights +
                stored[insightHistoryKey]?.let(::decodeInsightHistory).orEmpty()
            if (history.isEmpty()) stored.remove(insightHistoryKey)
            else stored[insightHistoryKey] = encodeInsightHistory(history.values)
            val sensitivity = (values[insightSensitivityKey.name] as? String)
                ?.let { br.com.contasalfa.finance.InsightSensitivity.decode(it) }
            if (sensitivity != null && (replace || !stored.contains(insightSensitivityKey))) {
                stored[insightSensitivityKey] = sensitivity.encode()
            } else if (replace && sensitivity == null) stored.remove(insightSensitivityKey)
            val booleans = listOf(lightKey, mascotEnabledKey, privateHomeKey, agendaListKey, systemThemeKey, organizationKey, insightsKey, motionKey)
            booleans.forEach { key ->
                val value = values[key.name] as Boolean?
                if (value != null && (replace || !stored.contains(key))) stored[key] = value
                else if (replace && value == null) stored.remove(key)
            }
            mediaKeys.values.forEach { key ->
                val raw = values[key.name] as? String
                if (raw != null && decodeKyuMedia(raw) != null) {
                    if (replace || !stored.contains(key)) stored[key] = raw
                } else if (replace) stored.remove(key)
            }
            phraseKeys.values.forEach { key ->
                val raw = values[key.name] as? String
                if (raw != null && KyuPhrases.decode(raw) != null) {
                    if (replace || !stored.contains(key)) stored[key] = raw
                } else if (replace) stored.remove(key)
            }
            displayKeys.values.forEach { key ->
                val display = values[key.name] as? String
                if (display != null && decodeHomeDisplay(display) != null) {
                    if (replace || !stored.contains(key)) stored[key] = display
                } else if (replace) stored.remove(key)
            }
            moduleKeys.values.forEach { key ->
                val order = values[key.name] as? String
                if (order != null && decodeHomeModules(order) != null) {
                    if (replace || !stored.contains(key)) stored[key] = order
                } else if (replace) stored.remove(key)
            }
            val nav = values[navKey.name] as? String
            if (nav != null && br.com.contasalfa.app.NavigationOptions.decode(nav) != null) {
                if (replace || !stored.contains(navKey)) stored[navKey] = nav
            } else if (replace) stored.remove(navKey)
            val start = values[financialMonthKey.name] as Int?
            if (start != null && (replace || !stored.contains(financialMonthKey))) stored[financialMonthKey] = start
            else if (replace && start == null) stored.remove(financialMonthKey)
            val layout = values[homeLayoutKey.name] as? String
            if (HomeLayout.entries.any { it.name == layout }) {
                if (replace || !stored.contains(homeLayoutKey)) stored[homeLayoutKey] = requireNotNull(layout)
            } else if (replace) stored.remove(homeLayoutKey)
            listOf(lightRolesKey, darkRolesKey).forEach { key ->
                val encoded = values[key.name] as? String
                if (encoded != null && decodeRoles(encoded) != null) {
                    if (replace || !stored.contains(key)) stored[key] = encoded
                } else if (replace) stored.remove(key)
            }
            listOf(seedKey, lightSeedKey, darkSeedKey).forEach { key ->
                val accent = values[key.name] as? Int
                if (accent != null && (replace || !stored.contains(key))) stored[key] = accent
                else if (replace && accent == null) stored.remove(key)
            }
        }
    }

    suspend fun setLightTheme(light: Boolean) {
        preferences.edit { it[lightKey] = light; it[systemThemeKey] = false }
    }

    suspend fun setMascotEnabled(enabled: Boolean) {
        preferences.edit { it[mascotEnabledKey] = enabled }
    }
}
