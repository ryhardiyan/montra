package com.montra.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "wallets", indices = [Index("name")])
data class WalletEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val initialBalance: Long,
    val iconKey: String,
    val colorArgb: Long,
    val isArchived: Boolean = false,
    val createdAt: Long
)

@Serializable
@Entity(
    tableName = "categories",
    foreignKeys = [ForeignKey(
        entity = CategoryEntity::class,
        parentColumns = ["id"],
        childColumns = ["parentId"],
        onDelete = ForeignKey.SET_NULL
    )],
    indices = [Index("parentId"), Index("type")]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val iconKey: String,
    val colorArgb: Long,
    val parentId: String? = null,
    val sortOrder: Int = 0
)

@Serializable
@Entity(tableName = "payment_methods", indices = [Index("name")])
data class PaymentMethodEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconKey: String,
    val sortOrder: Int = 0
)

@Serializable
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["walletId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["toWalletId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = PaymentMethodEntity::class, parentColumns = ["id"], childColumns = ["paymentMethodId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = RecurringTransactionEntity::class, parentColumns = ["id"], childColumns = ["recurringId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = SavingsGoalEntity::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = DebtEntity::class, parentColumns = ["id"], childColumns = ["debtId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [
        Index("walletId"), Index("toWalletId"), Index("categoryId"), Index("paymentMethodId"),
        Index("recurringId"), Index("goalId"), Index("debtId"),
        Index("occurredAt"), Index("dateEpochDay"), Index("type")
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: String,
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
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "attachments",
    foreignKeys = [ForeignKey(
        entity = TransactionEntity::class,
        parentColumns = ["id"],
        childColumns = ["transactionId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("transactionId")]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val fileName: String,
    val mimeType: String,
    val uri: String,
    val sizeBytes: Long,
    val createdAt: Long
)

@Serializable
@Entity(
    tableName = "budgets",
    foreignKeys = [ForeignKey(
        entity = CategoryEntity::class,
        parentColumns = ["id"],
        childColumns = ["categoryId"],
        onDelete = ForeignKey.RESTRICT
    )],
    indices = [Index("categoryId")]
)
data class BudgetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Long,
    val periodType: String,
    val categoryId: String? = null,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "recurring_transactions",
    foreignKeys = [
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["walletId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["toWalletId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = PaymentMethodEntity::class, parentColumns = ["id"], childColumns = ["paymentMethodId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("categoryId"), Index("walletId"), Index("toWalletId"), Index("paymentMethodId"), Index("nextDueEpochDay")]
)
data class RecurringTransactionEntity(
    @PrimaryKey val id: String,
    val type: String,
    val amount: Long,
    val description: String,
    val categoryId: String? = null,
    val walletId: String,
    val toWalletId: String? = null,
    val paymentMethodId: String? = null,
    val notes: String? = null,
    val frequency: String,
    val interval: Int,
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
    val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "debts",
    foreignKeys = [ForeignKey(
        entity = WalletEntity::class,
        parentColumns = ["id"],
        childColumns = ["walletId"],
        onDelete = ForeignKey.RESTRICT
    )],
    indices = [Index("walletId"), Index("type")]
)
data class DebtEntity(
    @PrimaryKey val id: String,
    val type: String,
    val contactName: String,
    val principalAmount: Long,
    val walletId: String,
    val dueDateEpochDay: Long? = null,
    val notes: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(entity = DebtEntity::class, parentColumns = ["id"], childColumns = ["debtId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["walletId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("debtId"), Index("walletId"), Index("transactionId")]
)
data class DebtPaymentEntity(
    @PrimaryKey val id: String,
    val debtId: String,
    val amount: Long,
    val walletId: String,
    val occurredAt: Long,
    val dateEpochDay: Long,
    val note: String? = null,
    val transactionId: String? = null,
    val createdAt: Long
)

@Serializable
@Entity(
    tableName = "savings_goals",
    foreignKeys = [ForeignKey(
        entity = WalletEntity::class,
        parentColumns = ["id"],
        childColumns = ["walletId"],
        onDelete = ForeignKey.RESTRICT
    )],
    indices = [Index("walletId")]
)
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetAmount: Long,
    val walletId: String,
    val targetDateEpochDay: Long? = null,
    val isArchived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "savings_contributions",
    foreignKeys = [
        ForeignKey(entity = SavingsGoalEntity::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["walletId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("goalId"), Index("walletId"), Index("transactionId")]
)
data class SavingsContributionEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val type: String,
    val amount: Long,
    val walletId: String,
    val transactionId: String,
    val occurredAt: Long,
    val dateEpochDay: Long,
    val note: String? = null,
    val createdAt: Long
)
