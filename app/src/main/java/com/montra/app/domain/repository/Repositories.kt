package com.montra.app.domain.repository

import com.montra.app.domain.model.AppSettings
import com.montra.app.domain.model.Attachment
import com.montra.app.domain.model.Budget
import com.montra.app.domain.model.Category
import com.montra.app.domain.model.Debt
import com.montra.app.domain.model.DebtPayment
import com.montra.app.domain.model.PaymentMethod
import com.montra.app.domain.model.RecurringTransaction
import com.montra.app.domain.model.SavingsContribution
import com.montra.app.domain.model.SavingsGoal
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.model.Wallet
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek

interface WalletRepository {
    fun observeWallets(): Flow<List<Wallet>>
    fun observeWallet(id: String): Flow<Wallet?>
    suspend fun getWallet(id: String): Wallet?
    suspend fun getWalletsOnce(): List<Wallet>
    suspend fun createWallet(wallet: Wallet): Wallet
    suspend fun updateWallet(wallet: Wallet): Wallet
    suspend fun setArchived(id: String, archived: Boolean)
    suspend fun deleteWallet(id: String)
}

interface TransactionRepository {
    fun observeAll(): Flow<List<Transaction>>
    fun observeById(id: String): Flow<Transaction?>
    fun observeAttachments(transactionId: String): Flow<List<Attachment>>
    suspend fun getById(id: String): Transaction?
    suspend fun getAttachments(transactionId: String): List<Attachment>
    suspend fun create(transaction: Transaction, attachments: List<Attachment> = emptyList()): Transaction
    suspend fun update(
        transaction: Transaction,
        addAttachments: List<Attachment> = emptyList(),
        removeAttachmentIds: List<String> = emptyList()
    ): Transaction
    suspend fun delete(id: String)
}

interface CategoryRepository {
    fun observeCategories(): Flow<List<Category>>
    suspend fun getCategory(id: String): Category?
    suspend fun getAllOnce(): List<Category>
    suspend fun create(category: Category): Category
    suspend fun update(category: Category): Category
    /** Deletes or moves all references to [reassignToId]. Throws CATEGORY_IN_USE when referenced and no target. */
    suspend fun deleteOrReassign(id: String, reassignToId: String? = null)
}

interface PaymentMethodRepository {
    fun observePaymentMethods(): Flow<List<PaymentMethod>>
    suspend fun create(method: PaymentMethod): PaymentMethod
    suspend fun update(method: PaymentMethod): PaymentMethod
    suspend fun delete(id: String)
}

interface BudgetRepository {
    fun observeBudgets(): Flow<List<Budget>>
    fun observeBudget(id: String): Flow<Budget?>
    suspend fun getBudget(id: String): Budget?
    suspend fun saveBudget(budget: Budget, startOfWeek: DayOfWeek): Budget
    suspend fun deleteBudget(id: String)
}

interface RecurringRepository {
    fun observeRecurring(): Flow<List<RecurringTransaction>>
    suspend fun getRecurring(id: String): RecurringTransaction?
    suspend fun saveRecurring(item: RecurringTransaction): RecurringTransaction
    suspend fun setPaused(id: String, paused: Boolean)
    suspend fun deleteRecurring(id: String)
}

interface DebtRepository {
    fun observeDebts(): Flow<List<Debt>>
    fun observeDebt(id: String): Flow<Debt?>
    fun observePayments(): Flow<List<DebtPayment>>
    fun observePaymentsForDebt(debtId: String): Flow<List<DebtPayment>>
    suspend fun getDebt(id: String): Debt?
    suspend fun createDebt(debt: Debt): Debt
    suspend fun updateDebt(debt: Debt): Debt
    suspend fun deleteDebt(id: String)
    suspend fun addPayment(payment: DebtPayment): DebtPayment
}

interface SavingsGoalRepository {
    fun observeGoals(): Flow<List<SavingsGoal>>
    fun observeGoal(id: String): Flow<SavingsGoal?>
    fun observeContributions(): Flow<List<SavingsContribution>>
    fun observeContributionsForGoal(goalId: String): Flow<List<SavingsContribution>>
    suspend fun getGoal(id: String): SavingsGoal?
    suspend fun createGoal(
        name: String, targetAmount: Long, targetDateEpochDay: Long?,
        initialAmount: Long, sourceWalletId: String?
    ): SavingsGoal
    suspend fun updateGoal(goal: SavingsGoal): SavingsGoal
    suspend fun setArchived(goalId: String, archived: Boolean)
    suspend fun deleteGoal(goalId: String)
    suspend fun contribute(goalId: String, sourceWalletId: String, amount: Long, occurredAt: Long, note: String?): SavingsContribution
    suspend fun withdraw(goalId: String, destinationWalletId: String, amount: Long, occurredAt: Long, note: String?): SavingsContribution
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun snapshot(): AppSettings
    suspend fun setTheme(mode: com.montra.app.domain.model.ThemeMode)
    suspend fun setCurrency(currency: com.montra.app.domain.model.CurrencyOption)
    suspend fun setNumberFormat(format: com.montra.app.domain.model.NumberFormatOption)
    suspend fun setLanguage(language: com.montra.app.domain.model.LanguageOption)
    suspend fun setStartOfWeek(day: DayOfWeek)
    suspend fun setDefaultWallet(walletId: String?)
    suspend fun setDefaultTransactionType(type: com.montra.app.domain.model.TransactionType)
    suspend fun setLastUsedWallet(walletId: String?)
    suspend fun setRemindersEnabled(enabled: Boolean)
    suspend fun setPrivacyMode(enabled: Boolean)
    suspend fun setBlockScreenshots(enabled: Boolean)
    suspend fun setLockEnabled(enabled: Boolean)
    suspend fun setPinBlob(blob: String?)
    suspend fun setBiometricEnabled(enabled: Boolean)
}
