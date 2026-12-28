package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SavingsRepository
import com.example.model.SavingsCategory
import com.example.model.SavingsSummary
import com.example.model.SavingsTransaction
import com.example.model.TransactionType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SheetMode {
    IN,
    OUT,
    TRANSFER,
}

data class TransactionSheetState(
    val visible: Boolean = false,
    val editingTransaction: SavingsTransaction? = null,
    val initialMode: SheetMode = SheetMode.IN,
    val initialCategory: SavingsCategory = SavingsCategory.ROHMAN,
    val initialToCategory: SavingsCategory = SavingsCategory.LUAR_ATM,
)

data class HistoryFilterState(
    val category: SavingsCategory? = null,
    val type: TransactionType? = null,
    val query: String = "",
)

@OptIn(ExperimentalCoroutinesApi::class)
class SavingsViewModel(
    private val repository: SavingsRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _retryTrigger = MutableStateFlow(0)

    val transactionsState: StateFlow<UiState<List<SavingsTransaction>>> = _retryTrigger
        .flatMapLatest {
            repository
                .observeTransactions(currentUserId)
                .map<List<SavingsTransaction>, UiState<List<SavingsTransaction>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing transactions", rootError)
                    emit(
                        UiState.Error(
                            rootError.localizedMessage ?: "Gagal memuat catatan tabungan."
                        )
                    )
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val summaryState: StateFlow<SavingsSummary> = transactionsState
        .map { state ->
            when (state) {
                is UiState.Success -> SavingsSummary.fromTransactions(state.data)
                else -> SavingsSummary()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SavingsSummary(),
        )

    private val _filterState = MutableStateFlow(HistoryFilterState())
    val filterState: StateFlow<HistoryFilterState> = _filterState.asStateFlow()

    val filteredTransactions: StateFlow<List<SavingsTransaction>> = combine(
        transactionsState,
        _filterState,
    ) { state, filter ->
        val items = (state as? UiState.Success)?.data ?: emptyList()
        val q = filter.query.trim().lowercase()
        items.filter { tx ->
            val catOk = filter.category == null || tx.categoryEnum == filter.category
            val typeOk = filter.type == null || tx.typeEnum == filter.type
            val queryOk = q.isEmpty() ||
                tx.note.lowercase().contains(q) ||
                tx.categoryEnum.displayName.lowercase().contains(q) ||
                tx.amount.toString().contains(q)
            catOk && typeOk && queryOk
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
    )

    private val _sheetState = MutableStateFlow(TransactionSheetState())
    val sheetState: StateFlow<TransactionSheetState> = _sheetState.asStateFlow()

    private val _deleteCandidate = MutableStateFlow<SavingsTransaction?>(null)
    val deleteCandidate: StateFlow<SavingsTransaction?> = _deleteCandidate.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun openAddSheet(
        mode: SheetMode = SheetMode.IN,
        category: SavingsCategory = SavingsCategory.ROHMAN,
    ) {
        val toCat = if (category == SavingsCategory.DALAM_ATM) {
            SavingsCategory.LUAR_ATM
        } else {
            SavingsCategory.DALAM_ATM
        }
        _sheetState.value = TransactionSheetState(
            visible = true,
            editingTransaction = null,
            initialMode = mode,
            initialCategory = category,
            initialToCategory = toCat,
        )
    }

    fun openEditSheet(transaction: SavingsTransaction) {
        _sheetState.value = TransactionSheetState(
            visible = true,
            editingTransaction = transaction,
            initialMode = if (transaction.typeEnum == TransactionType.IN) SheetMode.IN else SheetMode.OUT,
            initialCategory = transaction.categoryEnum,
        )
    }

    fun closeSheet() {
        _sheetState.update { it.copy(visible = false, editingTransaction = null) }
    }

    fun requestDelete(transaction: SavingsTransaction) {
        _deleteCandidate.value = transaction
    }

    fun dismissDelete() {
        _deleteCandidate.value = null
    }

    fun setCategoryFilter(category: SavingsCategory?) {
        _filterState.update { it.copy(category = category) }
    }

    fun setTypeFilter(type: TransactionType?) {
        _filterState.update { it.copy(type = type) }
    }

    fun setSearchQuery(query: String) {
        _filterState.update { it.copy(query = query) }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun retryObserve() {
        _retryTrigger.update { it + 1 }
    }

    fun saveTransaction(
        category: SavingsCategory,
        type: TransactionType,
        amount: Long,
        note: String,
        transactionDateMillis: Long,
    ) {
        if (_isSaving.value) return
        val editing = _sheetState.value.editingTransaction
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (editing == null) {
                repository.addTransaction(
                    expectedUserId = currentUserId,
                    category = category,
                    type = type,
                    amount = amount,
                    note = note,
                    transactionDateMillis = transactionDateMillis,
                )
            } else {
                repository.updateTransaction(
                    expectedUserId = currentUserId,
                    transactionId = editing.id,
                    category = category,
                    type = type,
                    amount = amount,
                    note = note,
                    transactionDateMillis = transactionDateMillis,
                )
            }
            _isSaving.value = false
            result.onSuccess {
                closeSheet()
                _snackbarMessage.value = if (editing == null) {
                    "Catatan ${category.shortName} berhasil disimpan."
                } else {
                    "Perubahan catatan berhasil disimpan."
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menyimpan catatan."
            }
        }
    }

    fun saveTransfer(
        fromCategory: SavingsCategory,
        toCategory: SavingsCategory,
        amount: Long,
        note: String,
        transactionDateMillis: Long,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addTransfer(
                expectedUserId = currentUserId,
                fromCategory = fromCategory,
                toCategory = toCategory,
                amount = amount,
                note = note,
                transactionDateMillis = transactionDateMillis,
            )
            _isSaving.value = false
            result.onSuccess {
                closeSheet()
                _snackbarMessage.value =
                    "Saldo dipindahkan dari ${fromCategory.shortName} ke ${toCategory.shortName}."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal memindahkan saldo."
            }
        }
    }

    fun confirmDelete() {
        val candidate = _deleteCandidate.value ?: return
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteTransaction(
                expectedUserId = currentUserId,
                transactionId = candidate.id,
            )
            _isSaving.value = false
            _deleteCandidate.value = null
            result.onSuccess {
                _snackbarMessage.value = "Catatan berhasil dihapus."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menghapus catatan."
            }
        }
    }

    private companion object {
        const val TAG = "SavingsVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
