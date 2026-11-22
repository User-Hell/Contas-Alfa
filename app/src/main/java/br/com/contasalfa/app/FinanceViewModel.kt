package br.com.contasalfa.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.mascot.MascotController
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SaveState(val saving: Boolean = false, val error: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ContasAlfaApplication
    private val finance = app.financeRepository
    private val preferences = app.preferencesRepository
    private val mascot = MascotController(viewModelScope)
    val mascotPresentation = mascot.presentation
    val mascotEnabled = preferences.mascotEnabled.stateIn(
        viewModelScope, SharingStarted.Eagerly, false,
    )

    private val _currentMonth = MutableStateFlow(YearMonth.now())
    val currentMonth: StateFlow<YearMonth> = _currentMonth
    private val _historyMonth = MutableStateFlow(_currentMonth.value)
    val historyMonth: StateFlow<YearMonth> = _historyMonth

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
            var opened = false
            summary.collect { month ->
                month ?: return@collect
                mascot.updateBudget(month.spentCents, month.limitCents)
                if (!opened) {
                    opened = true
                    mascot.onAppOpened()
                }
            }
        }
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
            val isNew = transaction.id == 0L
            val month = currentMonth.value
            val isCurrentExpense = isNew && transaction.type == TransactionType.EXPENSE &&
                firstDue == null && YearMonth.from(LocalDate.ofEpochDay(transaction.dateEpochDay)) == month
            val before = if (isCurrentExpense) finance.observeSummary(month).first() else null
            finance.saveTransaction(transaction, firstDue, installments)
            if (isNew && transaction.type == TransactionType.INCOME) {
                mascot.onIncomeRecorded()
            } else if (before != null) {
                mascot.onExpenseRecorded(
                    transaction.amountCents,
                    before.spentCents,
                    before.spentCents + transaction.amountCents,
                    before.limitCents,
                )
            } else if (isNew) {
                mascot.onExpenseRecorded(transaction.amountCents, 0L, 0L, null)
            }
        }
    }

    fun deleteTransaction(id: Long, onDeleted: () -> Unit) {
        write(_editorState, "Não foi possível excluir o lançamento.", onDeleted) {
            finance.deleteTransaction(id)
        }
    }

    fun saveStatement(month: YearMonth, expected: Long, paid: Boolean) {
        write(_settingsState, "Não foi possível atualizar a fatura.") {
            finance.saveStatement(month, expected, paid)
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
