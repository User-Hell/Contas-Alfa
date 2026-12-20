package br.com.contasalfa.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.data.CategoryLimitChange
import br.com.contasalfa.data.FixedDraft
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import br.com.contasalfa.finance.TransactionSuggestions
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.tools.ToolSetting
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SaveState(val saving: Boolean = false, val error: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ContasAlfaApplication
    private val finance = app.financeRepository
    internal val cards = app.cardRepository
    internal val backups get() = app.backups
    internal val tools = app.financeTools
    internal val scenarioStore = app.scenarioStore
    internal val shopping = app.shoppingRepository
    private val planning = app.planningRepository
    private val preferences = app.preferencesRepository
    val financialMonthStart = preferences.financialMonthStart.stateIn(viewModelScope, SharingStarted.Eagerly, 1)

    fun setFinancialMonthStart(day: Int) =
        write(_settingsState, "Não foi possível salvar o início do mês financeiro.") { preferences.setFinancialMonthStart(day) }

    val accentSeed = preferences.accentSeed.stateIn(viewModelScope, SharingStarted.Eagerly, DefaultAccent)

    fun setAccentSeed(seed: Int) = write(_settingsState, "Não foi possível salvar a cor.") {
        preferences.setAccentSeed(seed)
    }

    internal val systemTheme = preferences.systemTheme.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    internal val themeSeeds = preferences.themeSeeds.stateIn(viewModelScope, SharingStarted.Eagerly, DefaultAccent to DefaultAccent)
    internal val semanticColors = preferences.semanticColors.stateIn(viewModelScope, SharingStarted.Eagerly, SemanticColors())
    internal fun applyAppearance(system: Boolean, light: Boolean, lightSeed: Int, darkSeed: Int, semantic: SemanticColors) =
        write(_settingsState, "Não foi possível salvar a aparência.") {
            preferences.applyAppearance(system, light, lightSeed, darkSeed, semantic)
        }

    val lightTheme = preferences.lightTheme.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    // Wait for DataStore before drawing the home screen, avoiding a flash of values on launch.
    internal val drawerGroups = preferences.drawerGroups.stateIn(viewModelScope, SharingStarted.Eagerly, true to true)
    internal fun setDrawerGroup(organization: Boolean, expanded: Boolean) =
        write(_settingsState, "Não foi possível salvar o menu.") { preferences.setDrawerGroup(organization, expanded) }

    internal val navigation = preferences.navigation.stateIn(viewModelScope, SharingStarted.Eagerly, NavigationOptions())
    internal fun setNavigation(options: NavigationOptions) =
        write(_settingsState, "Não foi possível salvar a navegação.") { preferences.setNavigation(options) }

    internal val mediaSession = br.com.contasalfa.mascot.KyuMediaSession()
    internal val kyuMedia = preferences.kyuMedia.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    internal val kyuReduceMotion = preferences.kyuReduceMotion.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    internal fun setKyuReduceMotion(enabled: Boolean) =
        write(_settingsState, "Não foi possível salvar a preferência de movimento.") { preferences.setKyuReduceMotion(enabled) }

    internal val phraseSession = br.com.contasalfa.mascot.KyuPhraseSession()
    internal val kyuPhrases = preferences.kyuPhrases.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    internal suspend fun committedKyuMedia() = preferences.committedKyuMedia()

    internal suspend fun savePhrases(expression: br.com.contasalfa.mascot.MascotExpression, value: br.com.contasalfa.mascot.KyuPhrases, media: br.com.contasalfa.mascot.KyuMediaOptions, commit: String) =
        preferences.savePhrases(expression, value, media, commit)

    internal val agendaList = preferences.agendaList.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    internal fun setAgendaList(enabled: Boolean) =
        write(_settingsState, "Não foi possível salvar a variante da agenda.") {
            preferences.setAgendaList(enabled)
        }

    internal val homeDisplay = preferences.homeDisplay.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    internal val homeModules = preferences.homeModules.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    internal fun setHomeModules(layout: br.com.contasalfa.data.HomeLayout, modules: List<br.com.contasalfa.data.HomeModule>, display: br.com.contasalfa.data.HomeDisplay) =
        write(_settingsState, "Não foi possível salvar a organização da Home.") {
            preferences.setHomeModules(layout, modules, display)
        }

    internal val iconStyle = preferences.iconStyle.stateIn(viewModelScope, SharingStarted.Eagerly, "LINE")

    internal fun setIconStyle(style: ArcanumIconStyle) {
        write(_settingsState, "Não foi possível salvar o estilo dos ícones.") {
            preferences.setIconStyle(style.name)
        }
    }

    internal val glassIcons = preferences.glassIcons.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    internal fun setGlassIcons(enabled: Boolean) {
        write(_settingsState, "Não foi possível salvar o estilo dos ícones.") {
            preferences.setGlassIcons(enabled)
        }
    }

    internal val homeLayout = preferences.homeLayout.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    internal fun setHomeLayout(layout: br.com.contasalfa.data.HomeLayout) =
        write(_settingsState, "Não foi possível salvar a composição da Home.") {
            preferences.setHomeLayout(layout)
        }

    val privateHome = preferences.privateHome.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setPrivateHome(enabled: Boolean) {
        write(_settingsState, "Não foi possível salvar a privacidade da Home.") {
            preferences.setPrivateHome(enabled)
        }
    }

    fun setLightTheme(light: Boolean) {
        write(_settingsState, "Não foi possível salvar o tema.") { preferences.setLightTheme(light) }
    }

    val mascotEnabled = preferences.mascotEnabled.stateIn(
        viewModelScope, SharingStarted.Eagerly, false,
    )

    private val today = MutableStateFlow(br.com.contasalfa.DemoEnvironment.today())
    val currentMonth = combine(today, financialMonthStart) { date, start ->
        br.com.contasalfa.finance.financialCompetence(date, start)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, br.com.contasalfa.DemoEnvironment.month())

    fun commitments(month: YearMonth) = today.flatMapLatest { planning.commitments(month) }

    fun addCommitment(month: YearMonth, draft: FixedDraft) {
        write(_settingsState, "Não foi possível criar o fixo.") {
            val id = planning.addFixed(month, draft)
            draft.reminderDays?.let { tools.setLead("fixed:$id", it) }
        }
    }

    internal fun registerFixed(month: YearMonth, draft: FixedDraft, suppressReminder: Boolean, done: (String) -> Unit) {
        var id = ""
        write(_settingsState, "Não foi possível criar o compromisso.", { done(id) }) {
            id = planning.addFixed(month, draft)
            if (suppressReminder) tools.suppressReminder("fixed:$id")
            else draft.reminderDays?.let { tools.setLead("fixed:$id", it) }
        }
    }

    internal fun undoFixedRegistration(id: String, done: () -> Unit) {
        write(_settingsState, "Não foi possível desfazer o compromisso.", done) {
            planning.undoFixedRegistration(id)
            tools.setLead("fixed:$id", null)
        }
    }

    fun setCommitmentPaid(month: YearMonth, id: String, paid: Boolean) {
        write(_settingsState, "Não foi possível atualizar o fixo.") { planning.setPaid(month, id, paid) }
    }

    internal fun clearPaymentError() {
        if (!_settingsState.value.saving) _settingsState.value = SaveState()
    }

    internal fun recordFixed(month: YearMonth, id: String, cents: Long, settled: Boolean, date: LocalDate,
        note: String?, done: () -> Unit,
    ) =
        write(_settingsState, "Não foi possível registrar o movimento.", done) {
            planning.recordPayment(month, id, cents, settled, date, note)
        }

    internal fun reverseFixed(month: YearMonth, id: String, date: LocalDate, done: () -> Unit) =
        write(_settingsState, "Não foi possível estornar o movimento.", done) {
            planning.revertPayment(month, id, date)
        }

    internal fun editFixed(month: YearMonth, id: String, cents: Long, done: () -> Unit) =
        write(_settingsState, "Não foi possível editar a obrigação.", done) {
            planning.editAmount(month, id, cents)
        }

    internal fun fixedRateHistory(id: String) = today.flatMapLatest { planning.fixedRateHistory(id) }

    internal fun updateFixedAppearance(id: String, note: String, symbol: br.com.contasalfa.data.LimitIcon?,
        colorRgb: Int?, done: () -> Unit,
    ) = write(_settingsState, "Não foi possível salvar a aparência da recorrência.", done) {
        planning.updateFixedAppearance(id, note, symbol, colorRgb)
    }

    internal fun reviseFixed(month: YearMonth, id: String, cents: Long, done: () -> Unit) =
        write(_settingsState, "Não foi possível reajustar o fixo.", done) {
            planning.reviseFutureAmount(month, id, cents)
        }

    internal fun cancelFixed(month: YearMonth, id: String, done: () -> Unit) =
        write(_settingsState, "Não foi possível remover a obrigação.", done) {
            planning.cancelOccurrence(month, id)
        }

    internal fun statementObligation(month: YearMonth) = finance.observeStatementObligation(month)

    internal fun recordStatement(month: YearMonth, cents: Long, settled: Boolean, date: LocalDate, done: () -> Unit) =
        write(_settingsState, "Não foi possível registrar o pagamento.", done) {
            finance.recordStatementPayment(month, cents, settled, date)
        }

    internal fun reverseStatement(month: YearMonth, date: LocalDate, done: () -> Unit) =
        write(_settingsState, "Não foi possível estornar o pagamento.", done) {
            finance.revertStatementPayment(month, date)
        }

    fun endCommitment(month: YearMonth, id: String, onEnded: (() -> Unit) -> Unit) {
        var restore: (suspend () -> Unit)? = null
        write(_settingsState, "Não foi possível encerrar o fixo.", onSuccess = {
            restore?.let { action ->
                onEnded { write(_settingsState, "Não foi possível restaurar o fixo.", operation = action) }
            }
        }) { restore = planning.endFixed(month, id) }
    }

    private val _closingState = MutableStateFlow(SaveState())
    internal val closingState: StateFlow<SaveState> = _closingState

    internal fun monthlyClosing(month: YearMonth) = today.flatMapLatest { finance.observeMonthlyClosing(month) }

    internal fun captureOriginalPlan(month: YearMonth) {
        write(_closingState, "Não foi possível registrar o planejamento original.") {
            finance.captureOriginalPlan(month)
        }
    }

    fun monthSummary(month: YearMonth) = today.flatMapLatest { finance.observeSummary(month) }
    fun monthTransactions(month: YearMonth) = finance.observeTransactions(month)
    internal fun monthLedger(month: YearMonth) = analysisLedger(month)
    internal val calendarProjectionFilter = preferences.calendarProjectionFilter
    internal val calendarContext = preferences.calendarContext
    internal fun updateCalendarContext(edit: (br.com.contasalfa.data.CalendarPreferences) -> br.com.contasalfa.data.CalendarPreferences) =
        write(_settingsState, "Não foi possível salvar o contexto do Calendário.") { preferences.updateCalendarContext(edit) }
    internal fun setCalendarProjectionFilter(filter: br.com.contasalfa.finance.CalendarProjectionFilter) =
        write(_settingsState, "Não foi possível salvar o filtro do Calendário.") { preferences.setCalendarProjectionFilter(filter) }

    internal val habitCategory = preferences.habitCategory
    internal fun setHabitCategory(category: String?) =
        write(_settingsState, "Não foi possível salvar a categoria de Hábitos.") { preferences.setHabitCategory(category) }

    internal val limitPresentation = preferences.limitPresentation
    internal fun setLimitPresentation(name: String, presentation: br.com.contasalfa.data.LimitPresentation?) =
        write(_settingsState, "Não foi possível salvar a apresentação do limite.") { preferences.setLimitPresentation(name, presentation) }

    internal val insightHistory = preferences.insightHistory
    internal suspend fun recordInsightHistory(items: List<br.com.contasalfa.data.RecordedInsight>) {
        if (!app.backups.restoring.value) preferences.recordInsightHistory(items)
    }

    internal val insightSensitivity = preferences.insightSensitivity

    internal fun setInsightSensitivity(value: br.com.contasalfa.finance.InsightSensitivity) =
        write(_settingsState, "Não foi possível salvar a sensibilidade de Análises.") { preferences.setInsightSensitivity(value) }

    internal fun essentialSources(month: YearMonth) = financialMonthStart.flatMapLatest { day ->
        combine(planning.essentialFixedSources(month), finance.observeEssentialCategories(month, day),
            finance.observeEssentialInstallments(month, day)) { fixed, categories, installments ->
            (fixed + categories + installments).filter { it.monthlyCents > 0L }
        }
    }

    internal val subscriptions = today.flatMapLatest(planning::subscriptions)

    internal fun markSubscription(id: String, enabled: Boolean) =
        write(_settingsState, "Não foi possível classificar a recorrência.") { planning.markSubscription(id, enabled) }

    internal fun resumeSubscription(id: String) =
        write(_settingsState, "Não foi possível reativar a assinatura.") { planning.resumeSubscription(id, br.com.contasalfa.DemoEnvironment.today()) }

    internal fun fixedRealizationHistory(year: Int) = planning.realizationHistory(year)

    internal fun realizedTrend(month: YearMonth) = financialMonthStart.flatMapLatest { day ->
        finance.realizedTrend(month, day)
    }

    internal fun fullRealizedTrend(month: YearMonth) = financialMonthStart.flatMapLatest { day ->
        finance.fullRealizedTrend(month, day)
    }

    internal fun analysisLedger(month: YearMonth, includeDiagnostics: Boolean = false) =
        combine(today, financialMonthStart) { _, day -> day }
            .flatMapLatest { finance.observeLedger(month, it, includeDiagnostics) }
    internal fun monthCalendar(month: YearMonth) = combine(today, financialMonthStart, calendarContext) { date, day, context ->
        Triple(date, day, context.opening(br.com.contasalfa.finance.FinancialMonth(month, day)))
    }.distinctUntilChanged().flatMapLatest { (_, day, opening) -> finance.observeCalendar(month, day, opening) }

    internal fun scheduledCategoryLimits(month: YearMonth) = planning.scheduledLimits(month)

    fun categoryLimits(month: YearMonth) = planning.limits(month)

    internal val plannedCategories = combine(planning.categoryNames(), limitPresentation, preferences.registrationRules) { names, presentations, rules ->
        (names + presentations.values.mapNotNull { it.categoryName } + rules.weeklyLimits.values.map { it.name }).distinctBy { it.lowercase() }.sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    internal fun registerCategory(name: String, icon: br.com.contasalfa.data.LimitIcon, color: Int, done: () -> Unit) {
        write(_settingsState, "Não foi possível criar a categoria. Confira se o nome já existe.", done) {
            preferences.registerCategory(name, icon, color)
        }
    }

    internal fun undoCategoryRegistration(name: String, icon: br.com.contasalfa.data.LimitIcon, color: Int, done: () -> Unit) {
        write(_settingsState, "Não foi possível desfazer a categoria.", done) {
            preferences.undoCategoryRegistration(name, icon, color)
        }
    }

    fun saveCategoryLimits(month: YearMonth, changes: List<CategoryLimitChange>, onSaved: () -> Unit) {
        write(_settingsState, "Não foi possível salvar. Confira se os nomes das categorias são diferentes.", onSaved) {
            planning.saveLimits(month, changes)
        }
    }

    internal fun registerLimit(month: YearMonth, change: CategoryLimitChange, done: () -> Unit) {
        write(_settingsState, "Não foi possível criar o limite. Confira se já existe uma regra para a categoria.", done) {
            planning.registerLimit(month, change)
        }
    }

    internal fun undoLimitRegistration(month: YearMonth, change: CategoryLimitChange, done: () -> Unit) {
        write(_settingsState, "Não foi possível desfazer o limite.", done) { planning.undoLimitRegistration(month, change) }
    }

    fun copyLimitsFromPreviousMonth(month: YearMonth, names: Set<String>, onSaved: (Int) -> Unit) {
        var copied = 0
        write(_settingsState, "Não foi possível copiar os limites.", { onSaved(copied) }) {
            copied = planning.copyLimitsFromPreviousMonth(month, names)
        }
    }

    val summary = today.flatMapLatest { finance.observeSummary(YearMonth.from(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), null)
    val categories = finance.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentMonths = finance.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    internal val payments = today.flatMapLatest(tools::observePayments)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    internal val suggestions = finance.observeSuggestionHistory().map(::TransactionSuggestions)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionSuggestions())

    internal val scenarioReference = combine(today, financialMonthStart) { date, day -> date to day }
        .flatMapLatest { (date, day) ->
            finance.observeScenarioReference(date, day)
                .map<br.com.contasalfa.finance.ScenarioReference, br.com.contasalfa.finance.ScenarioReference?> { it }
                .onStart { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), null)

    internal val projection = today.flatMapLatest(finance::observeProjection)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    internal fun addFrequent(item: TransactionEntity, done: (Long) -> Unit) {
        var id = 0L
        write(_editorState, "Não foi possível lançar o frequente.", { done(id) }) {
            id = finance.saveTransaction(item.copy(id = 0L, dateEpochDay = br.com.contasalfa.DemoEnvironment.today().toEpochDay()), null, 1)
        }
    }

    private val _editorState = MutableStateFlow(SaveState())
    val editorState: StateFlow<SaveState> = _editorState
    private val _settingsState = MutableStateFlow(SaveState())
    val settingsState: StateFlow<SaveState> = _settingsState

    init {
        viewModelScope.launch {
            combine(tools.settings, summary, today) { _, month, date ->
                if (month != null && month.month == YearMonth.from(date)) {
                    tools.checkPlan(date, calculateMonthlyBudget(month, date).planOverrunCents)
                }
            }.collect {}
        }
        viewModelScope.launch {
            combine(tools.settings, payments, today) { config, due, date ->
                if (ToolSetting.DUE in config.enabled) tools.checkPayments(date, due)
            }.collect {}
        }
        viewModelScope.launch {
            while (true) {
                refreshMonth()
                delay(30_000)
            }
        }
    }

    fun refreshMonth() {
        val date = br.com.contasalfa.DemoEnvironment.today()
        today.value = date
    }

    fun observeTransaction(id: Long) = finance.observeTransaction(id)

    fun clearEditorError() {
        if (!_editorState.value.saving) _editorState.value = SaveState()
    }

    internal fun saveCardPurchase(card: String, cents: Long, count: Int, date: java.time.LocalDate,
        description: String, category: String, done: () -> Unit) {
        write(_editorState, "Não foi possível salvar a compra no cartão", onSuccess = done) {
            cards.purchase(card, cents, count, date, description, category)
        }
    }

    internal fun registerUnexpectedExpense(entry: TransactionEntity, operation: String?, done: (Long, List<Long?>) -> Unit) {
        var receipt: Pair<Long, List<Long?>>? = null
        write(_editorState, "Não foi possível salvar o imprevisto. Confira o saldo da origem selecionada.", {
            checkNotNull(receipt).let { done(it.first, it.second) }
        }) {
            receipt = finance.registerUnexpectedExpense(entry, app.reserveLedger, operation)
        }
    }

    internal fun undoUnexpectedExpense(id: Long, operation: String?, receipt: List<Long?>, done: () -> Unit) {
        write(_editorState, "Não foi possível desfazer o imprevisto.", done) {
            finance.undoUnexpectedExpense(id, app.reserveLedger, operation, receipt)
        }
    }

    internal fun registerTransaction(transaction: TransactionEntity, onSaved: (Long) -> Unit) {
        var inserted = 0L
        write(_editorState, "Não foi possível salvar o lançamento.", { onSaved(inserted) }) {
            inserted = finance.saveTransaction(transaction, null, 1)
        }
    }

    internal fun registerCardPurchase(cardId: String, transaction: TransactionEntity, count: Int,
        onSaved: (String) -> Unit) {
        val purchaseId = java.util.UUID.randomUUID().toString()
        write(_editorState, "Não foi possível salvar a compra no cartão.", { onSaved(purchaseId) }) {
            cards.purchase(cardId, transaction.amountCents, count, LocalDate.ofEpochDay(transaction.dateEpochDay),
                transaction.description, transaction.category, purchaseId, registration = true)
        }
    }

    internal fun undoCardPurchaseRegistration(id: String, onDeleted: () -> Unit) {
        write(_editorState, "Não foi possível desfazer a compra no cartão.", onDeleted) {
            cards.undoPurchaseRegistration(id)
        }
    }

    fun saveTransaction(transaction: TransactionEntity, firstDue: LocalDate?, installments: Int, onSaved: () -> Unit) {
        write(_editorState, "Não foi possível salvar o lançamento.", onSaved) {
            finance.saveTransaction(transaction, firstDue, installments)
        }
    }

    fun deleteTransaction(id: Long, onDeleted: () -> Unit) {
        write(_editorState, "Não foi possível excluir o lançamento.", onDeleted) {
            finance.deleteTransaction(id)
        }
    }

    fun saveStatement(month: YearMonth, expected: Long, recurring: Boolean) {
        write(_settingsState, "Não foi possível atualizar a fatura.") {
            finance.saveStatement(month, expected, recurring)
        }
    }

    fun setStatementPaid(month: YearMonth, paid: Boolean) {
        write(_settingsState, "Não foi possível atualizar o pagamento da fatura.") {
            finance.setStatementPaid(month, paid)
        }
    }

    internal val reserveLedger get() = getApplication<ContasAlfaApplication>().reserveLedger

    internal val registrationRules = preferences.registrationRules
    internal fun registrationWeek(date: LocalDate) = finance.observeRegistrationWeek(date)

    internal fun changeWeeklyLimit(name: String, expected: Long?, next: Long?, done: () -> Unit) {
        write(_settingsState, "O limite semanal mudou. Confira o valor e tente novamente.", done) {
            val key = br.com.contasalfa.data.limitCategoryKey(name)
            preferences.changeRegistrationRules { rules ->
                check(rules.weeklyLimits[key]?.cents == expected)
                rules.copy(weeklyLimits = if (next == null) rules.weeklyLimits - key
                    else rules.weeklyLimits + (key to br.com.contasalfa.data.WeeklyLimit(name, next)))
            }
        }
    }

    internal fun changeRegisteredPlan(month: YearMonth, expected: br.com.contasalfa.finance.PlanDistributionOverride?,
        next: br.com.contasalfa.finance.PlanDistributionOverride?, done: () -> Unit) {
        write(_settingsState, "O planejamento mudou. Confira os valores e tente novamente.", done) {
            val key = month.toString()
            preferences.changeRegistrationRules { rules ->
                check(rules.plans[key] == expected)
                rules.copy(plans = if (next == null) rules.plans - key else rules.plans + (key to next))
            }
        }
    }

    internal suspend fun setInvoiceMinimum(key: String, cents: Long?) {
        require(cents == null || cents in 1..br.com.contasalfa.finance.MAX_AMOUNT_CENTS)
        preferences.changeRegistrationRules { rules ->
            rules.copy(invoiceMinimums = if (cents == null) rules.invoiceMinimums - key else rules.invoiceMinimums + (key to cents))
        }
    }

    internal fun saveSavingsTarget(month: YearMonth, target: Long?, done: () -> Unit) =
        write(_settingsState, "Não foi possível salvar o planejamento.", done) { finance.setSavingsTarget(month, target) }

    fun saveSavings(month: YearMonth, target: Long?, saved: Long) {
        write(_settingsState, "Não foi possível salvar a reserva.") {
            finance.setSavings(month, target, saved)
        }
    }

    fun saveBudget(month: YearMonth, limitCents: Long?) {
        write(_settingsState, "Não foi possível salvar o limite.") {
            finance.setBudget(month, limitCents)
        }
    }

    fun setMascotEnabled(enabled: Boolean) {
        write(_settingsState, "Não foi possível salvar a preferência.") {
            preferences.setMascotEnabled(enabled)
        }
    }

    private fun write(
        state: MutableStateFlow<SaveState>,
        errorMessage: String,
        onSuccess: () -> Unit = {},
        operation: suspend () -> Unit,
    ) {
        if (state.value.saving) return
        state.value = SaveState(saving = true)
        viewModelScope.launch {
            try {
                operation()
            } catch (exception: CancellationException) {
                throw exception
            } catch (locked: br.com.contasalfa.data.InvoiceLocked) {
                state.value = SaveState(error = locked.message ?: errorMessage)
                return@launch
            } catch (_: Exception) {
                state.value = SaveState(error = errorMessage)
                return@launch
            }
            state.value = SaveState()
            onSuccess()
        }
    }
}
