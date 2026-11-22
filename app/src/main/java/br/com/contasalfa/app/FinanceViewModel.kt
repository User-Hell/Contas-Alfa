package br.com.contasalfa.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.data.CategoryLimitChange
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SaveState(val saving: Boolean = false, val error: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ContasAlfaApplication
    private val finance = app.financeRepository
    internal val shopping = app.shoppingRepository
    private val planning = app.planningRepository
    private val preferences = app.preferencesRepository
    val lightTheme = preferences.lightTheme.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setLightTheme(light: Boolean) {
        write(_settingsState, "Não foi possível salvar o tema.") { preferences.setLightTheme(light) }
    }

    val mascotEnabled = preferences.mascotEnabled.stateIn(
        viewModelScope, SharingStarted.Eagerly, false,
    )

    private val _currentMonth = MutableStateFlow(YearMonth.now())
    val currentMonth: StateFlow<YearMonth> = _currentMonth
    private val _historyMonth = MutableStateFlow(_currentMonth.value)
    val historyMonth: StateFlow<YearMonth> = _historyMonth

    fun commitments(month: YearMonth) = planning.commitments(month)

    fun addCommitment(month: YearMonth, name: String, cents: Long, income: Boolean) {
        write(_settingsState, "Não foi possível criar o fixo.") { planning.addFixed(month, name, cents, income) }
    }

    fun setCommitmentPaid(month: YearMonth, id: String, paid: Boolean) {
        write(_settingsState, "Não foi possível atualizar o fixo.") { planning.setPaid(month, id, paid) }
    }

    fun endCommitment(month: YearMonth, id: String) {
        write(_settingsState, "Não foi possível encerrar o fixo.") { planning.endFixed(month, id) }
    }

    fun monthSummary(month: YearMonth) = finance.observeSummary(month)
    fun monthTransactions(month: YearMonth) = finance.observeTransactions(month)

    fun categoryLimits(month: YearMonth) = planning.limits(month)

    internal val plannedCategories = planning.categoryNames().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveCategoryLimits(month: YearMonth, changes: List<CategoryLimitChange>, onSaved: () -> Unit) {
        write(_settingsState, "Não foi possível salvar. Confira se os nomes das categorias são diferentes.", onSaved) {
            planning.saveLimits(month, changes)
        }
    }

    val summary = currentMonth.flatMapLatest(finance::observeSummary)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val transactions = currentMonth.flatMapLatest(finance::observeTransactions)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val historySummary = historyMonth.flatMapLatest(finance::observeSummary)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val historyTransactions = historyMonth.flatMapLatest(finance::observeTransactions)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val categories = finance.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentMonths = finance.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _editorState = MutableStateFlow(SaveState())
    val editorState: StateFlow<SaveState> = _editorState
    private val _settingsState = MutableStateFlow(SaveState())
    val settingsState: StateFlow<SaveState> = _settingsState

    init {
        viewModelScope.launch {
            while (true) {
                refreshMonth()
                delay(30_000)
            }
        }
    }

    fun refreshMonth() {
        _currentMonth.value = YearMonth.now()
    }

    fun selectHistoryMonth(month: YearMonth) {
        _historyMonth.value = month
    }

    fun observeTransaction(id: Long) = finance.observeTransaction(id)

    fun clearEditorError() {
        if (!_editorState.value.saving) _editorState.value = SaveState()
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
            } catch (_: Exception) {
                state.value = SaveState(error = errorMessage)
                return@launch
            }
            state.value = SaveState()
            onSuccess()
        }
    }
}
