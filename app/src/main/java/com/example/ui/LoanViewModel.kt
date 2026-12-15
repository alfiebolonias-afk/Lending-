package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LoanCategory
import com.example.data.LoanDirection
import com.example.data.LoanEntity
import com.example.data.LoanPaymentEntity
import com.example.data.LoanRepository
import com.example.data.LoanWithPayments
import com.example.data.PaymentFrequency
import com.example.domain.LoanCalculator
import com.example.domain.LoanCalculator.roundCents
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LoanFilter(val label: String) {
    ALL("All"),
    BORROWED("Borrowed"),
    LENT("Lent"),
    ACTIVE("Active"),
    PAID_OFF("Paid Off")
}

data class PortfolioSummary(
    val totalBorrowedRemaining: Double = 0.0,
    val totalLentRemaining: Double = 0.0,
    val netPosition: Double = 0.0,
    val totalBorrowedOriginal: Double = 0.0,
    val totalLentOriginal: Double = 0.0,
    val totalInterestPaid: Double = 0.0,
    val overallRepaidProgress: Float = 0f,
    val activeBorrowedCount: Int = 0,
    val activeLentCount: Int = 0,
    val overdueCount: Int = 0,
    val estimatedMonthlyOutflow: Double = 0.0,
    val estimatedMonthlyInflow: Double = 0.0
)

data class DashboardUiState(
    val allLoans: List<LoanWithPayments> = emptyList(),
    val filteredLoans: List<LoanWithPayments> = emptyList(),
    val summary: PortfolioSummary = PortfolioSummary(),
    val selectedFilter: LoanFilter = LoanFilter.ALL,
    val searchQuery: String = "",
    val isLoading: Boolean = true
)

class LoanViewModel(private val repository: LoanRepository) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(LoanFilter.ALL)
    private val _searchQuery = MutableStateFlow("")

    val dashboardState: StateFlow<DashboardUiState> = combine(
        repository.observeAllLoansWithPayments(),
        _selectedFilter,
        _searchQuery
    ) { loans, filter, query ->
        val trimmedQuery = query.trim().lowercase()
        val filtered = loans.filter { item ->
            val matchesFilter = when (filter) {
                LoanFilter.ALL -> true
                LoanFilter.BORROWED -> item.loan.direction == LoanDirection.BORROWED
                LoanFilter.LENT -> item.loan.direction == LoanDirection.LENT
                LoanFilter.ACTIVE -> !item.loan.isPaidOff
                LoanFilter.PAID_OFF -> item.loan.isPaidOff
            }
            val matchesQuery = if (trimmedQuery.isEmpty()) {
                true
            } else {
                item.loan.title.lowercase().contains(trimmedQuery) ||
                    item.loan.counterparty.lowercase().contains(trimmedQuery) ||
                    item.loan.category.label.lowercase().contains(trimmedQuery)
            }
            matchesFilter && matchesQuery
        }

        DashboardUiState(
            allLoans = loans,
            filteredLoans = filtered,
            summary = computeSummary(loans),
            selectedFilter = filter,
            searchQuery = query,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DashboardUiState(isLoading = true)
    )

    fun setFilter(filter: LoanFilter) {
        _selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun observeLoan(loanId: Long): Flow<LoanWithPayments?> =
        repository.observeLoanWithPayments(loanId)

    suspend fun getLoanForEdit(loanId: Long): LoanEntity? =
        repository.getLoanById(loanId)

    fun saveLoan(
        editingId: Long?,
        title: String,
        counterparty: String,
        direction: LoanDirection,
        category: LoanCategory,
        principalAmount: Double,
        remainingBalance: Double?,
        annualInterestRate: Double,
        termMonths: Int,
        paymentFrequency: PaymentFrequency,
        startDateMillis: Long,
        nextDueDateMillis: Long,
        notes: String,
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val existing = if (editingId != null && editingId > 0L) {
                repository.getLoanById(editingId)
            } else null

            val cleanPrincipal = principalAmount.coerceAtLeast(0.0).roundCents()
            val cleanRemaining = (remainingBalance ?: existing?.remainingBalance ?: cleanPrincipal)
                .coerceIn(0.0, cleanPrincipal)
                .roundCents()

            val entity = if (existing != null) {
                existing.copy(
                    title = title.trim(),
                    counterparty = counterparty.trim(),
                    direction = direction,
                    category = category,
                    principalAmount = cleanPrincipal,
                    remainingBalance = cleanRemaining,
                    annualInterestRate = annualInterestRate.coerceAtLeast(0.0),
                    termMonths = termMonths.coerceAtLeast(1),
                    paymentFrequency = paymentFrequency,
                    startDateMillis = startDateMillis,
                    nextDueDateMillis = nextDueDateMillis,
                    isPaidOff = cleanRemaining <= 0.01,
                    notes = notes.trim()
                )
            } else {
                LoanEntity(
                    title = title.trim(),
                    counterparty = counterparty.trim(),
                    direction = direction,
                    category = category,
                    principalAmount = cleanPrincipal,
                    remainingBalance = cleanRemaining,
                    annualInterestRate = annualInterestRate.coerceAtLeast(0.0),
                    termMonths = termMonths.coerceAtLeast(1),
                    paymentFrequency = paymentFrequency,
                    startDateMillis = startDateMillis,
                    nextDueDateMillis = nextDueDateMillis,
                    isPaidOff = cleanRemaining <= 0.01,
                    notes = notes.trim()
                )
            }
            val savedId = repository.saveLoan(entity)
            onSaved(savedId)
        }
    }

    fun recordPayment(
        loanId: Long,
        amount: Double,
        paymentDateMillis: Long,
        note: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordPayment(loanId, amount, paymentDateMillis, note)
            onComplete()
        }
    }

    fun deletePayment(payment: LoanPaymentEntity) {
        viewModelScope.launch {
            repository.deletePayment(payment)
        }
    }

    fun deleteLoan(loanId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteLoan(loanId)
            onDeleted()
        }
    }

    fun togglePaidOff(loan: LoanEntity) {
        viewModelScope.launch {
            if (loan.isPaidOff) {
                repository.reopenLoan(loan.id)
            } else {
                repository.markLoanPaidOff(loan.id)
            }
        }
    }

    private fun computeSummary(loans: List<LoanWithPayments>): PortfolioSummary {
        val borrowed = loans.filter { it.loan.direction == LoanDirection.BORROWED }
        val lent = loans.filter { it.loan.direction == LoanDirection.LENT }

        val borrowedRemaining = borrowed.filter { !it.loan.isPaidOff }.sumOf { it.loan.remainingBalance }.roundCents()
        val lentRemaining = lent.filter { !it.loan.isPaidOff }.sumOf { it.loan.remainingBalance }.roundCents()

        val totalPrincipal = loans.sumOf { it.loan.principalAmount }
        val totalRemaining = loans.filter { !it.loan.isPaidOff }.sumOf { it.loan.remainingBalance }
        val progress = if (totalPrincipal > 0.0) {
            ((totalPrincipal - totalRemaining) / totalPrincipal).toFloat().coerceIn(0f, 1f)
        } else 0f

        val now = System.currentTimeMillis()
        val overdueCount = loans.count {
            !it.loan.isPaidOff && com.example.ui.util.FormatUtils.daysUntil(it.loan.nextDueDateMillis, now) < 0
        }

        val monthlyOutflow = borrowed.filter { !it.loan.isPaidOff }
            .sumOf { LoanCalculator.estimatedMonthlyPayment(it.loan) }
            .roundCents()

        val monthlyInflow = lent.filter { !it.loan.isPaidOff }
            .sumOf { LoanCalculator.estimatedMonthlyPayment(it.loan) }
            .roundCents()

        return PortfolioSummary(
            totalBorrowedRemaining = borrowedRemaining,
            totalLentRemaining = lentRemaining,
            netPosition = (lentRemaining - borrowedRemaining).roundCents(),
            totalBorrowedOriginal = borrowed.sumOf { it.loan.principalAmount }.roundCents(),
            totalLentOriginal = lent.sumOf { it.loan.principalAmount }.roundCents(),
            totalInterestPaid = loans.sumOf { it.totalInterestPaid }.roundCents(),
            overallRepaidProgress = progress,
            activeBorrowedCount = borrowed.count { !it.loan.isPaidOff },
            activeLentCount = lent.count { !it.loan.isPaidOff },
            overdueCount = overdueCount,
            estimatedMonthlyOutflow = monthlyOutflow,
            estimatedMonthlyInflow = monthlyInflow
        )
    }

    companion object {
        fun provideFactory(repository: LoanRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LoanViewModel(repository) as T
                }
            }
    }
}
