package com.montra.app.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

enum class TransactionType { INCOME, EXPENSE, TRANSFER, REFUND, ADJUSTMENT }
enum class WalletType { CASH, BANK, EWALLET, SAVINGS, OTHER }
enum class CategoryType { EXPENSE, INCOME }
enum class BudgetPeriodType { WEEKLY, MONTHLY, CUSTOM }
enum class RecurrenceFrequency { DAILY, WEEKLY, MONTHLY, YEARLY }
enum class DebtType { PAYABLE, RECEIVABLE }
enum class ContributionType { CONTRIBUTION, WITHDRAWAL }
enum class ThemeMode { DARK, LIGHT, SYSTEM }

enum class LanguageOption(val tag: String) {
    INDONESIAN("id"), ENGLISH("en"), SYSTEM("system")
}

enum class NumberFormatOption { INDONESIAN, INTERNATIONAL }

enum class CurrencyOption(val code: String, val symbol: String, val decimals: Int) {
    IDR("IDR", "Rp", 0),
    USD("USD", "$", 2),
    SGD("SGD", "S$", 2),
    MYR("MYR", "RM", 2),
    EUR("EUR", "€", 2)
}

enum class ErrorCode {
    NAME_REQUIRED, NAME_TOO_LONG, NAME_DUPLICATE,
    INVALID_AMOUNT, INVALID_DESCRIPTION, INVALID_CATEGORY, INVALID_WALLET,
    INVALID_TRANSFER, INVALID_PAYMENT_METHOD, INVALID_DATE, INVALID_RANGE,
    INVALID_PIN, INVALID_CREDENTIALS, TOO_MANY_ATTEMPTS, LOCKED_OUT,
    WALLET_IN_USE, CATEGORY_IN_USE, PAYMENT_METHOD_IN_USE, CATEGORY_HAS_CHILDREN,
    CATEGORY_REASSIGN_INVALID, CATEGORY_KIND_MISMATCH, BUDGET_CATEGORY_INVALID,
    INSUFFICIENT_FUNDS, LINKED_TRANSACTION, GOAL_HAS_FUNDS, GOAL_HAS_HISTORY,
    TARGET_BELOW_CURRENT, ALREADY_SETTLED, OVERPAYMENT, DEBT_HAS_PAYMENTS, GOAL_ARCHIVED,
    NOT_FOUND, INVALID_BACKUP, INCOMPATIBLE_BACKUP, INVALID_CSV,
    BACKUP_PASSWORD_REQUIRED, BACKUP_WRONG_PASSWORD,
    UNKNOWN
}

class DomainException(val code: ErrorCode, val detail: String? = null) : Exception(code.name)

data class Wallet(
    val id: String,
    val name: String,
    val type: WalletType,
    val initialBalance: Long,
    val iconKey: String,
    val colorArgb: Long,
    val isArchived: Boolean = false,
    val createdAt: Long
)

data class Category(
    val id: String,
    val name: String,
    val type: CategoryType,
    val iconKey: String,
    val colorArgb: Long,
    val parentId: String? = null,
    val sortOrder: Int = 0
)

data class PaymentMethod(
    val id: String,
    val name: String,
    val iconKey: String,
    val sortOrder: Int = 0
)

data class Attachment(
    val id: String,
    val transactionId: String,
    val fileName: String,
    val mimeType: String,
    val uri: String,
    val sizeBytes: Long,
    val createdAt: Long
)

data class Transaction(
    val id: String,
    val type: TransactionType,
    /** Positive magnitude for every type except ADJUSTMENT, which is signed. */
    val amount: Long,
    val description: String,
    val categoryId: String? = null,
    val walletId: String,
    val toWalletId: String? = null,
    val paymentMethodId: String? = null,
    val occurredAt: Long,
    val dateEpochDay: Long,
    val notes: String? = null,
    val recurringId: String? = null,
    val goalId: String? = null,
    val debtId: String? = null,
    val debtPaymentId: String? = null,
    val createdAt: Long = occurredAt,
    val updatedAt: Long = occurredAt
)

data class Budget(
    val id: String,
    val name: String,
    val amount: Long,
    val periodType: BudgetPeriodType,
    val categoryId: String? = null,
    /** Inclusive first day of the first period. Normalized on save. */
    val startDateEpochDay: Long,
    /** Inclusive final day. Required for CUSTOM, null for recurring periods. */
    val endDateEpochDay: Long? = null,
    val createdAt: Long,
    val updatedAt: Long = createdAt
)

data class RecurringTransaction(
    val id: String,
    val type: TransactionType,
    val amount: Long,
    val description: String,
    val categoryId: String? = null,
    val walletId: String,
    val toWalletId: String? = null,
    val paymentMethodId: String? = null,
    val notes: String? = null,
    val frequency: RecurrenceFrequency,
    val interval: Int = 1,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long? = null,
    val nextDueEpochDay: Long? = null,
    val occurrenceIndex: Int = 0,
    val autoPost: Boolean = false,
    val reminderEnabled: Boolean = true,
    val isPaused: Boolean = false,
    val lastPostedEpochDay: Long? = null,
    val lastNotifiedEpochDay: Long? = null,
    val createdAt: Long,
    val updatedAt: Long = createdAt
)

data class Debt(
    val id: String,
    val type: DebtType,
    val contactName: String,
    val principalAmount: Long,
    val walletId: String,
    val dueDateEpochDay: Long? = null,
    val notes: String? = null,
    val createdAt: Long,
    val updatedAt: Long = createdAt
)

data class DebtPayment(
    val id: String,
    val debtId: String,
    val amount: Long,
    val walletId: String,
    val occurredAt: Long,
    val dateEpochDay: Long,
    val note: String? = null,
    val transactionId: String? = null,
    val createdAt: Long
)

data class SavingsGoal(
    val id: String,
    val name: String,
    val targetAmount: Long,
    val walletId: String,
    val targetDateEpochDay: Long? = null,
    val isArchived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long = createdAt
)

data class SavingsContribution(
    val id: String,
    val goalId: String,
    val type: ContributionType,
    val amount: Long,
    /** Counterparty wallet: source for CONTRIBUTION, destination for WITHDRAWAL. */
    val walletId: String,
    val transactionId: String,
    val occurredAt: Long,
    val dateEpochDay: Long,
    val note: String? = null,
    val createdAt: Long
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val currency: CurrencyOption = CurrencyOption.IDR,
    val numberFormat: NumberFormatOption = NumberFormatOption.INDONESIAN,
    val language: LanguageOption = LanguageOption.INDONESIAN,
    val startOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    val defaultWalletId: String? = null,
    val defaultTransactionType: TransactionType = TransactionType.EXPENSE,
    val lastUsedWalletId: String? = null,
    val remindersEnabled: Boolean = false,
    val privacyMode: Boolean = false,
    val blockScreenshots: Boolean = false,
    val lockEnabled: Boolean = false,
    val pinBlob: String? = null,
    val biometricEnabled: Boolean = false
)

data class DateRange(val startEpochDay: Long, val endEpochDay: Long) {
    init {
        require(endEpochDay >= startEpochDay) { "endEpochDay must be >= startEpochDay" }
    }
    val startDate: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)
    val endDate: LocalDate get() = LocalDate.ofEpochDay(endEpochDay)
    val dayCount: Long get() = endEpochDay - startEpochDay + 1
    fun contains(epochDay: Long): Boolean = epochDay in startEpochDay..endEpochDay
    fun previous(): DateRange {
        val length = dayCount
        return DateRange(startEpochDay - length, startEpochDay - 1)
    }
}

enum class PeriodPreset { TODAY, THIS_WEEK, THIS_MONTH, LAST_MONTH, THIS_YEAR, CUSTOM }

data class PeriodSelection(val preset: PeriodPreset, val custom: DateRange? = null)

fun TransactionType.isSpendingType(): Boolean = this == TransactionType.EXPENSE || this == TransactionType.REFUND
fun TransactionType.usesCategory(): Boolean = this == TransactionType.INCOME || this == TransactionType.EXPENSE || this == TransactionType.REFUND
fun TransactionType.usesTransferWallet(): Boolean = this == TransactionType.TRANSFER
fun TransactionType.usesPaymentMethod(): Boolean = this == TransactionType.INCOME || this == TransactionType.EXPENSE
