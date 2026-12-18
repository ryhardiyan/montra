package com.montra.app.data.local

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
import com.montra.app.domain.model.Attachment
import com.montra.app.domain.model.Budget
import com.montra.app.domain.model.BudgetPeriodType
import com.montra.app.domain.model.Category
import com.montra.app.domain.model.CategoryType
import com.montra.app.domain.model.ContributionType
import com.montra.app.domain.model.Debt
import com.montra.app.domain.model.DebtPayment
import com.montra.app.domain.model.DebtType
import com.montra.app.domain.model.PaymentMethod
import com.montra.app.domain.model.RecurrenceFrequency
import com.montra.app.domain.model.RecurringTransaction
import com.montra.app.domain.model.SavingsContribution
import com.montra.app.domain.model.SavingsGoal
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.model.Wallet
import com.montra.app.domain.model.WalletType

private inline fun <reified T : Enum<T>> enumOr(value: String, fallback: T): T =
    runCatching { enumValueOf<T>(value) }.getOrDefault(fallback)

fun WalletEntity.toDomain() = Wallet(id, name, enumOr(type, WalletType.OTHER), initialBalance, iconKey, colorArgb, isArchived, createdAt)
fun Wallet.toEntity() = WalletEntity(id, name, type.name, initialBalance, iconKey, colorArgb, isArchived, createdAt)

fun CategoryEntity.toDomain() = Category(id, name, enumOr(type, CategoryType.EXPENSE), iconKey, colorArgb, parentId, sortOrder)
fun Category.toEntity() = CategoryEntity(id, name, type.name, iconKey, colorArgb, parentId, sortOrder)

fun PaymentMethodEntity.toDomain() = PaymentMethod(id, name, iconKey, sortOrder)
fun PaymentMethod.toEntity() = PaymentMethodEntity(id, name, iconKey, sortOrder)

fun AttachmentEntity.toDomain() = Attachment(id, transactionId, fileName, mimeType, uri, sizeBytes, createdAt)
fun Attachment.toEntity() = AttachmentEntity(id, transactionId, fileName, mimeType, uri, sizeBytes, createdAt)

fun TransactionEntity.toDomain() = Transaction(
    id = id, type = enumOr(type, TransactionType.EXPENSE), amount = amount, description = description,
    categoryId = categoryId, walletId = walletId, toWalletId = toWalletId, paymentMethodId = paymentMethodId,
    occurredAt = occurredAt, dateEpochDay = dateEpochDay, notes = notes, recurringId = recurringId,
    goalId = goalId, debtId = debtId, debtPaymentId = debtPaymentId, createdAt = createdAt, updatedAt = updatedAt
)
fun Transaction.toEntity() = TransactionEntity(
    id = id, type = type.name, amount = amount, description = description, categoryId = categoryId,
    walletId = walletId, toWalletId = toWalletId, paymentMethodId = paymentMethodId, occurredAt = occurredAt,
    dateEpochDay = dateEpochDay, notes = notes, recurringId = recurringId, goalId = goalId, debtId = debtId,
    debtPaymentId = debtPaymentId, createdAt = createdAt, updatedAt = updatedAt
)

fun BudgetEntity.toDomain() = Budget(
    id, name, amount, enumOr(periodType, BudgetPeriodType.MONTHLY), categoryId,
    startDateEpochDay, endDateEpochDay, createdAt, updatedAt
)
fun Budget.toEntity() = BudgetEntity(id, name, amount, periodType.name, categoryId, startDateEpochDay, endDateEpochDay, createdAt, updatedAt)

fun RecurringTransactionEntity.toDomain() = RecurringTransaction(
    id = id, type = enumOr(type, TransactionType.EXPENSE), amount = amount, description = description,
    categoryId = categoryId, walletId = walletId, toWalletId = toWalletId, paymentMethodId = paymentMethodId,
    notes = notes, frequency = enumOr(frequency, RecurrenceFrequency.MONTHLY), interval = interval,
    startDateEpochDay = startDateEpochDay, endDateEpochDay = endDateEpochDay, nextDueEpochDay = nextDueEpochDay,
    occurrenceIndex = occurrenceIndex, autoPost = autoPost, reminderEnabled = reminderEnabled, isPaused = isPaused,
    lastPostedEpochDay = lastPostedEpochDay, lastNotifiedEpochDay = lastNotifiedEpochDay, createdAt = createdAt, updatedAt = updatedAt
)
fun RecurringTransaction.toEntity() = RecurringTransactionEntity(
    id = id, type = type.name, amount = amount, description = description, categoryId = categoryId,
    walletId = walletId, toWalletId = toWalletId, paymentMethodId = paymentMethodId, notes = notes,
    frequency = frequency.name, interval = interval, startDateEpochDay = startDateEpochDay,
    endDateEpochDay = endDateEpochDay, nextDueEpochDay = nextDueEpochDay, occurrenceIndex = occurrenceIndex,
    autoPost = autoPost, reminderEnabled = reminderEnabled, isPaused = isPaused, lastPostedEpochDay = lastPostedEpochDay,
    lastNotifiedEpochDay = lastNotifiedEpochDay, createdAt = createdAt, updatedAt = updatedAt
)

fun DebtEntity.toDomain() = Debt(id, enumOr(type, DebtType.PAYABLE), contactName, principalAmount, walletId, dueDateEpochDay, notes, createdAt, updatedAt)
fun Debt.toEntity() = DebtEntity(id, type.name, contactName, principalAmount, walletId, dueDateEpochDay, notes, createdAt, updatedAt)

fun DebtPaymentEntity.toDomain() = DebtPayment(id, debtId, amount, walletId, occurredAt, dateEpochDay, note, transactionId, createdAt)
fun DebtPayment.toEntity() = DebtPaymentEntity(id, debtId, amount, walletId, occurredAt, dateEpochDay, note, transactionId, createdAt)

fun SavingsGoalEntity.toDomain() = SavingsGoal(id, name, targetAmount, walletId, targetDateEpochDay, isArchived, createdAt, updatedAt)
fun SavingsGoal.toEntity() = SavingsGoalEntity(id, name, targetAmount, walletId, targetDateEpochDay, isArchived, createdAt, updatedAt)

fun SavingsContributionEntity.toDomain() = SavingsContribution(
    id, goalId, enumOr(type, ContributionType.CONTRIBUTION), amount, walletId, transactionId, occurredAt, dateEpochDay, note, createdAt
)
fun SavingsContribution.toEntity() = SavingsContributionEntity(
    id, goalId, type.name, amount, walletId, transactionId, occurredAt, dateEpochDay, note, createdAt
)
