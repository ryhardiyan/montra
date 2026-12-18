package com.montra.app.ui.screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.montra.app.domain.format.Money
import com.montra.app.domain.logic.MontraDates
import com.montra.app.domain.model.Category
import com.montra.app.domain.model.CategoryType
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.model.Wallet
import com.montra.app.domain.model.usesCategory
import com.montra.app.domain.model.usesTransferWallet
import com.montra.app.domain.repository.CategoryRepository
import com.montra.app.domain.repository.TransactionRepository
import com.montra.app.domain.repository.WalletRepository
import com.montra.app.util.Clock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddTransactionUiState(
    val isLoading: Boolean = false,
    val saved: Boolean = false,
    val error: ErrorCode? = null,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    val description: String = "",
    val categoryId: String? = null,
    val walletId: String? = null,
    val toWalletId: String? = null,
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList()
) {
    val amount: Long get() = Money.parseInput(amountText) ?: 0L
    val isValid: Boolean
        get() = amount > 0L && description.isNotBlank() && walletId != null &&
            (!type.usesCategory() || categoryId != null) &&
            (!type.usesTransferWallet() || (toWalletId != null && toWalletId != walletId))
}

@HiltViewModel
class AddTransactionViewModel @Inject constructor(
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val clock: Clock
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddTransactionUiState())
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val wallets = walletRepository.getWalletsOnce().filterNot { it.isArchived }
            val categories = categoryRepository.getAllOnce()
            _uiState.update {
                it.copy(
                    wallets = wallets,
                    categories = categories,
                    walletId = wallets.firstOrNull()?.id,
                    categoryId = categories.firstOrNull { c -> c.type == CategoryType.EXPENSE }?.id
                )
            }
        }
    }

    fun setType(type: TransactionType) = _uiState.update { state ->
        val category = when {
            !type.usesCategory() -> null
            state.categoryId?.let { id -> state.categories.firstOrNull { c -> c.id == id && c.type == type.categoryType() } } != null ->
                state.categoryId
            else -> state.categories.firstOrNull { c -> c.type == type.categoryType() }?.id
        }
        state.copy(type = type, categoryId = category, toWalletId = if (type.usesTransferWallet()) state.toWalletId else null)
    }

    fun setAmountText(text: String) = _uiState.update { it.copy(amountText = Money.formatInput(text, com.montra.app.domain.model.NumberFormatOption.INDONESIAN)) }
    fun setDescription(text: String) = _uiState.update { it.copy(description = text) }
    fun setCategoryId(id: String?) = _uiState.update { it.copy(categoryId = id) }
    fun setWalletId(id: String) = _uiState.update { it.copy(walletId = id) }
    fun setToWalletId(id: String) = _uiState.update { it.copy(toWalletId = id) }
    fun consumeSaved() = _uiState.update { it.copy(saved = false) }

    fun submit() {
        val state = _uiState.value
        if (!state.isValid || state.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val now = clock.nowMillis()
                transactionRepository.create(
                    Transaction(
                        id = "",
                        type = state.type,
                        amount = state.amount,
                        description = state.description.trim(),
                        categoryId = state.categoryId,
                        walletId = state.walletId!!,
                        toWalletId = state.toWalletId,
                        occurredAt = now,
                        dateEpochDay = MontraDates.epochDay(now, clock.zone())
                    )
                )
                _uiState.update {
                    it.copy(
                        isLoading = false, saved = true, amountText = "", description = ""
                    )
                }
            } catch (e: com.montra.app.domain.model.DomainException) {
                _uiState.update { it.copy(isLoading = false, error = e.code) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = ErrorCode.UNKNOWN) }
            }
        }
    }

    private fun TransactionType.categoryType(): CategoryType =
        if (this == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
}
