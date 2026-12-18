package com.montra.app.di

import android.content.Context
import androidx.room.Room
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.MontraDatabaseCallback
import com.montra.app.data.local.dao.AttachmentDao
import com.montra.app.data.local.dao.BudgetDao
import com.montra.app.data.local.dao.CategoryDao
import com.montra.app.data.local.dao.DebtDao
import com.montra.app.data.local.dao.DebtPaymentDao
import com.montra.app.data.local.dao.GoalDao
import com.montra.app.data.local.dao.PaymentMethodDao
import com.montra.app.data.local.dao.RecurringDao
import com.montra.app.data.local.dao.SavingsContributionDao
import com.montra.app.data.local.dao.TransactionDao
import com.montra.app.data.local.dao.WalletDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context, callback: MontraDatabaseCallback): MontraDatabase =
        Room.databaseBuilder(context, MontraDatabase::class.java, MontraDatabase.NAME)
            .addCallback(callback)
            .build()

    @Provides fun walletDao(db: MontraDatabase): WalletDao = db.walletDao()
    @Provides fun categoryDao(db: MontraDatabase): CategoryDao = db.categoryDao()
    @Provides fun paymentMethodDao(db: MontraDatabase): PaymentMethodDao = db.paymentMethodDao()
    @Provides fun transactionDao(db: MontraDatabase): TransactionDao = db.transactionDao()
    @Provides fun attachmentDao(db: MontraDatabase): AttachmentDao = db.attachmentDao()
    @Provides fun budgetDao(db: MontraDatabase): BudgetDao = db.budgetDao()
    @Provides fun recurringDao(db: MontraDatabase): RecurringDao = db.recurringDao()
    @Provides fun debtDao(db: MontraDatabase): DebtDao = db.debtDao()
    @Provides fun debtPaymentDao(db: MontraDatabase): DebtPaymentDao = db.debtPaymentDao()
    @Provides fun goalDao(db: MontraDatabase): GoalDao = db.goalDao()
    @Provides fun contributionDao(db: MontraDatabase): SavingsContributionDao = db.savingsContributionDao()
    @Provides @Singleton fun clock(): com.montra.app.util.Clock = com.montra.app.util.SystemClock()
}
