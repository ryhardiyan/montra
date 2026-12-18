package com.montra.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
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
import com.montra.app.data.local.entity.AttachmentEntity
import com.montra.app.data.local.entity.BudgetEntity
import com.montra.app.data.local.entity.CategoryEntity
import com.montra.app.data.local.entity.DebtEntity
import com.montra.app.data.local.entity.DebtPaymentEntity
import com.montra.app.data.local.entity.PaymentMethodEntity
import com.montra.app.data.local.entity.RecurringTransactionEntity
import com.montra.app.data.local.entity.SavingsContributionEntity
import com.montra.app.data.local.entity.SavingsGoalEntity
import com.montra.app.data.local.entity.TransactionEntity
import com.montra.app.data.local.entity.WalletEntity

@Database(
    entities = [
        WalletEntity::class, CategoryEntity::class, PaymentMethodEntity::class, TransactionEntity::class,
        AttachmentEntity::class, BudgetEntity::class, RecurringTransactionEntity::class, DebtEntity::class,
        DebtPaymentEntity::class, SavingsGoalEntity::class, SavingsContributionEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class MontraDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun paymentMethodDao(): PaymentMethodDao
    abstract fun transactionDao(): TransactionDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringDao(): RecurringDao
    abstract fun debtDao(): DebtDao
    abstract fun debtPaymentDao(): DebtPaymentDao
    abstract fun goalDao(): GoalDao
    abstract fun savingsContributionDao(): SavingsContributionDao

    companion object {
        const val NAME = "montra.db"
        const val VERSION = 1
    }
}
