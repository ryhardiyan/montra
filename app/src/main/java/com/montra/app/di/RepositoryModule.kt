package com.montra.app.di

import com.montra.app.data.preferences.SettingsRepositoryImpl
import com.montra.app.data.repository.BackupRepositoryImpl
import com.montra.app.data.repository.BudgetRepositoryImpl
import com.montra.app.data.repository.CategoryRepositoryImpl
import com.montra.app.data.repository.DebtRepositoryImpl
import com.montra.app.data.repository.PaymentMethodRepositoryImpl
import com.montra.app.data.repository.RecurringRepositoryImpl
import com.montra.app.data.repository.SavingsGoalRepositoryImpl
import com.montra.app.data.repository.TransactionRepositoryImpl
import com.montra.app.data.repository.WalletRepositoryImpl
import com.montra.app.domain.repository.BackupRepository
import com.montra.app.domain.repository.BudgetRepository
import com.montra.app.domain.repository.CategoryRepository
import com.montra.app.domain.repository.DebtRepository
import com.montra.app.domain.repository.PaymentMethodRepository
import com.montra.app.domain.repository.RecurringRepository
import com.montra.app.domain.repository.SavingsGoalRepository
import com.montra.app.domain.repository.SettingsRepository
import com.montra.app.domain.repository.TransactionRepository
import com.montra.app.domain.repository.WalletRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository
    @Binds @Singleton abstract fun bindWalletRepository(impl: WalletRepositoryImpl): WalletRepository
    @Binds @Singleton abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository
    @Binds @Singleton abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository
    @Binds @Singleton abstract fun bindPaymentMethodRepository(impl: PaymentMethodRepositoryImpl): PaymentMethodRepository
    @Binds @Singleton abstract fun bindBudgetRepository(impl: BudgetRepositoryImpl): BudgetRepository
    @Binds @Singleton abstract fun bindRecurringRepository(impl: RecurringRepositoryImpl): RecurringRepository
    @Binds @Singleton abstract fun bindDebtRepository(impl: DebtRepositoryImpl): DebtRepository
    @Binds @Singleton abstract fun bindSavingsGoalRepository(impl: SavingsGoalRepositoryImpl): SavingsGoalRepository
    @Binds @Singleton abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
