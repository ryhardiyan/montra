package com.montra.app.ui.screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.montra.app.domain.format.Money
import com.montra.app.domain.logic.LedgerMath
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.Wallet
import com.montra.app.domain.logic.WalletBalance
import com.montra.app.domain.model.WalletType
import com.montra.app.domain.repository.TransactionRepository
import com.montra.app.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WalletsUiState(
    val wallets: List<WalletBalance> = emptyList(),
    val showForm: Boolean = false,
    val name: String = "",
    val walletType: WalletType = WalletType.CASH,
    val initialBalanceText: String = "",
    val isLoading: Boolean = false,
    val error: ErrorCode? = null
)

@HiltViewModel
class WalletsViewModel @Inject constructor(
    private val walletRepository: WalletRepository,
    transactionRepository: TransactionRepository
) : ViewModel() {

    private val _formState = MutableStateFlow(WalletsUiState())
    val uiState: StateFlow<WalletsUiState> = combine(
        _formState.asStateFlow(),
        walletRepository.observeWallets(),
        transactionRepository.observeAll()
    ) { form, wallets, transactions ->
        form.copy(wallets = LedgerMath.balances(wallets, transactions))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WalletsUiState())

    fun showForm() = _formState.update { it.copy(showForm = true, error = null) }
    fun hideForm() = _formState.update { it.copy(showForm = false, error = null, name = "", initialBalanceText = "") }
    fun setName(value: String) = _formState.update { it.copy(name = value, error = null) }
    fun setWalletType(type: WalletType) = _formState.update { it.copy(walletType = type) }

    fun setInitialBalance(text: String) = _formState.update {
        it.copy(initialBalanceText = Money.formatInput(text, com.montra.app.domain.model.NumberFormatOption.INDONESIAN), error = null)
    }

    fun submit() {
        val state = _formState.value
        val balance = Money.parseInput(state.initialBalanceText) ?: 0L
        viewModelScope.launch {
            _formState.update { it.copy(isLoading = true, error = null) }
            try {
                walletRepository.createWallet(
                    Wallet(
                        id = "",
                        name = state.name,
                        type = state.walletType,
                        initialBalance = balance,
                        iconKey = "wallet",
                        colorArgb = 0xFF3DD68C,
                        createdAt = 0L
                    )
                )
                _formState.update {
                    it.copy(isLoading = false, showForm = false, name = "", initialBalanceText = "")
                }
            } catch (e: DomainException) {
                _formState.update { it.copy(isLoading = false, error = e.code) }
            } catch (e: Exception) {
                _formState.update { it.copy(isLoading = false, error = ErrorCode.UNKNOWN) }
            }
        }
    }
}
