package com.montra.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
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
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY isArchived ASC, createdAt ASC")
    fun observeAll(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE isArchived = 0 ORDER BY createdAt ASC")
    fun observeActive(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE id = :id")
    fun observeById(id: String): Flow<WalletEntity?>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getById(id: String): WalletEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(wallet: WalletEntity)

    @Update
    suspend fun update(wallet: WalletEntity)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM wallets WHERE LOWER(name) = LOWER(:name) AND id != :excludeId")
    suspend fun countByName(name: String, excludeId: String): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE walletId = :id OR toWalletId = :id")
    suspend fun transactionReferenceCount(id: String): Int

    @Query("SELECT * FROM wallets ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<WalletEntity>

    @Upsert
    suspend fun upsertAll(wallets: List<WalletEntity>)

    @Query("DELETE FROM wallets")
    suspend fun clearAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: String): CategoryEntity?

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM categories WHERE LOWER(name) = LOWER(:name) AND type = :type AND parentId IS NULL AND id != :excludeId")
    suspend fun countRootByName(name: String, type: String, excludeId: String): Int

    @Query("SELECT COUNT(*) FROM categories WHERE LOWER(name) = LOWER(:name) AND type = :type AND parentId = :parentId AND id != :excludeId")
    suspend fun countChildByName(name: String, type: String, parentId: String, excludeId: String): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :id")
    suspend fun transactionReferenceCount(id: String): Int

    @Query("SELECT COUNT(*) FROM recurring_transactions WHERE categoryId = :id")
    suspend fun recurringReferenceCount(id: String): Int

    @Query("SELECT COUNT(*) FROM budgets WHERE categoryId = :id")
    suspend fun budgetReferenceCount(id: String): Int

    @Query("SELECT COUNT(*) FROM categories WHERE parentId = :id")
    suspend fun childCount(id: String): Int

    @Query("UPDATE transactions SET categoryId = :targetId, updatedAt = :now WHERE categoryId = :sourceId")
    suspend fun reassignTransactions(sourceId: String, targetId: String, now: Long)

    @Query("UPDATE recurring_transactions SET categoryId = :targetId, updatedAt = :now WHERE categoryId = :sourceId")
    suspend fun reassignRecurring(sourceId: String, targetId: String, now: Long)

    @Query("UPDATE budgets SET categoryId = :targetId, updatedAt = :now WHERE categoryId = :sourceId")
    suspend fun reassignBudgets(sourceId: String, targetId: String, now: Long)

    @Query("UPDATE categories SET parentId = NULL WHERE parentId = :id")
    suspend fun detachChildren(id: String)

    @Query("UPDATE categories SET parentId = NULL")
    suspend fun detachAllParents()

    @Upsert
    suspend fun upsertAll(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories")
    suspend fun clearAll()
}

@Dao
interface PaymentMethodDao {
    @Query("SELECT * FROM payment_methods ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<PaymentMethodEntity>>

    @Query("SELECT * FROM payment_methods WHERE id = :id")
    suspend fun getById(id: String): PaymentMethodEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(method: PaymentMethodEntity)

    @Update
    suspend fun update(method: PaymentMethodEntity)

    @Query("DELETE FROM payment_methods WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM payment_methods WHERE LOWER(name) = LOWER(:name) AND id != :excludeId")
    suspend fun countByName(name: String, excludeId: String): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE paymentMethodId = :id")
    suspend fun transactionReferenceCount(id: String): Int

    @Query("SELECT COUNT(*) FROM recurring_transactions WHERE paymentMethodId = :id")
    suspend fun recurringReferenceCount(id: String): Int

    @Query("SELECT * FROM payment_methods ORDER BY sortOrder ASC")
    suspend fun getAllOnce(): List<PaymentMethodEntity>

    @Upsert
    suspend fun upsertAll(methods: List<PaymentMethodEntity>)

    @Query("DELETE FROM payment_methods")
    suspend fun clearAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun observeById(id: String): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE walletId = :walletId OR toWalletId = :walletId ORDER BY occurredAt DESC, createdAt DESC")
    fun observeForWallet(walletId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE walletId = :walletId OR toWalletId = :walletId ORDER BY occurredAt DESC, createdAt DESC")
    suspend fun getForWalletOnce(walletId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE debtId = :debtId ORDER BY occurredAt DESC")
    suspend fun getByDebtId(debtId: String): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE debtId = :debtId")
    suspend fun deleteByDebtId(debtId: String)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC, createdAt DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Upsert
    suspend fun upsertAll(transactions: List<TransactionEntity>)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE transactionId = :transactionId ORDER BY createdAt ASC")
    fun observeForTransaction(transactionId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE transactionId = :transactionId ORDER BY createdAt ASC")
    suspend fun getForTransaction(transactionId: String): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(attachment: AttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(attachments: List<AttachmentEntity>)

    @Query("DELETE FROM attachments WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM attachments ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<AttachmentEntity>

    @Upsert
    suspend fun upsertAll(attachments: List<AttachmentEntity>)

    @Query("DELETE FROM attachments")
    suspend fun clearAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE id = :id")
    fun observeById(id: String): Flow<BudgetEntity?>

    @Query("SELECT * FROM budgets WHERE id = :id")
    suspend fun getById(id: String): BudgetEntity?

    @Query("SELECT * FROM budgets ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(budget: BudgetEntity)

    @Update
    suspend fun update(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Upsert
    suspend fun upsertAll(budgets: List<BudgetEntity>)

    @Query("DELETE FROM budgets")
    suspend fun clearAll()
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_transactions ORDER BY isPaused ASC, nextDueEpochDay IS NULL ASC, nextDueEpochDay ASC, createdAt DESC")
    fun observeAll(): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions WHERE id = :id")
    fun observeById(id: String): Flow<RecurringTransactionEntity?>

    @Query("SELECT * FROM recurring_transactions WHERE id = :id")
    suspend fun getById(id: String): RecurringTransactionEntity?

    @Query("SELECT * FROM recurring_transactions ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<RecurringTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RecurringTransactionEntity)

    @Update
    suspend fun update(item: RecurringTransactionEntity)

    @Query("DELETE FROM recurring_transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Upsert
    suspend fun upsertAll(items: List<RecurringTransactionEntity>)

    @Query("DELETE FROM recurring_transactions")
    suspend fun clearAll()
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE id = :id")
    fun observeById(id: String): Flow<DebtEntity?>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getById(id: String): DebtEntity?

    @Query("SELECT * FROM debts ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<DebtEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(debt: DebtEntity)

    @Update
    suspend fun update(debt: DebtEntity)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Upsert
    suspend fun upsertAll(debts: List<DebtEntity>)

    @Query("DELETE FROM debts")
    suspend fun clearAll()
}

@Dao
interface DebtPaymentDao {
    @Query("SELECT * FROM debt_payments ORDER BY occurredAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY occurredAt DESC, createdAt DESC")
    fun observeByDebt(debtId: String): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY occurredAt DESC, createdAt DESC")
    suspend fun getByDebtOnce(debtId: String): List<DebtPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(payment: DebtPaymentEntity)

    @Query("SELECT * FROM debt_payments ORDER BY occurredAt DESC")
    suspend fun getAllOnce(): List<DebtPaymentEntity>

    @Upsert
    suspend fun upsertAll(payments: List<DebtPaymentEntity>)

    @Query("DELETE FROM debt_payments")
    suspend fun clearAll()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY isArchived ASC, createdAt DESC")
    fun observeAll(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    fun observeById(id: String): Flow<SavingsGoalEntity?>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getById(id: String): SavingsGoalEntity?

    @Query("SELECT * FROM savings_goals ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(goal: SavingsGoalEntity)

    @Update
    suspend fun update(goal: SavingsGoalEntity)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteById(id: String)

    @Upsert
    suspend fun upsertAll(goals: List<SavingsGoalEntity>)

    @Query("DELETE FROM savings_goals")
    suspend fun clearAll()
}

@Dao
interface SavingsContributionDao {
    @Query("SELECT * FROM savings_contributions ORDER BY occurredAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<SavingsContributionEntity>>

    @Query("SELECT * FROM savings_contributions WHERE goalId = :goalId ORDER BY occurredAt DESC, createdAt DESC")
    fun observeByGoal(goalId: String): Flow<List<SavingsContributionEntity>>

    @Query("SELECT * FROM savings_contributions WHERE goalId = :goalId ORDER BY occurredAt DESC, createdAt DESC")
    suspend fun getByGoalOnce(goalId: String): List<SavingsContributionEntity>

    @Query("SELECT * FROM savings_contributions WHERE transactionId = :transactionId LIMIT 1")
    suspend fun getByTransactionId(transactionId: String): SavingsContributionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(contribution: SavingsContributionEntity)

    @Query("SELECT * FROM savings_contributions ORDER BY occurredAt DESC")
    suspend fun getAllOnce(): List<SavingsContributionEntity>

    @Upsert
    suspend fun upsertAll(contributions: List<SavingsContributionEntity>)

    @Query("DELETE FROM savings_contributions")
    suspend fun clearAll()
}
