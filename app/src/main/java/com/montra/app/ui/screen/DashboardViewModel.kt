package com.montra.app.ui.screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.montra.app.domain.logic.LedgerMath
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.logic.WalletBalance
import com.montra.app.domain.repository.TransactionRepository
import com.montra.app.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class DashboardUiState(
    val isLoading: Boolean = true,
    val totalBalance: Long = 0L,
    val wallets: List<WalletBalance> = emptyList(),
    val recentTransactions: List<Transaction> = emptyList()
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    walletRepository: WalletRepository,
    transactionRepository: TransactionRepository
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        walletRepository.observeWallets(),
        transactionRepository.observeAll()
    ) { wallets, transactions ->
        DashboardUiState(
            isLoading = false,
            totalBalance = LedgerMath.totalActiveBalance(wallets, transactions),
            wallets = LedgerMath.balances(wallets, transactions),
            recentTransactions = transactions
                .sortedWith(compareByDescending<Transaction> { it.occurredAt }.thenByDescending { it.createdAt })
                .take(10)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())
}
