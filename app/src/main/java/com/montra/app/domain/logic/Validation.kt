package com.montra.app.domain.logic

import com.montra.app.domain.model.Category
import com.montra.app.domain.model.CategoryType
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.model.usesCategory
import com.montra.app.domain.model.usesPaymentMethod
import com.montra.app.domain.model.usesTransferWallet

data class TransactionFormErrors(
    val amount: ErrorCode? = null,
    val description: ErrorCode? = null,
    val category: ErrorCode? = null,
    val wallet: ErrorCode? = null,
    val toWallet: ErrorCode? = null,
    val paymentMethod: ErrorCode? = null,
    val notes: ErrorCode? = null,
    val date: ErrorCode? = null
) {
    val hasErrors: Boolean
        get() = listOf(amount, description, category, wallet, toWallet, paymentMethod, notes, date).any { it != null }
}

object Validators {
    const val MAX_AMOUNT = 999_999_999_999_999L
    const val MAX_NAME = 48
    const val MAX_DESCRIPTION = 120
    const val MAX_NOTES = 500

    fun validateTransaction(
        transaction: Transaction,
        categories: Map<String, Category>,
        walletIds: Set<String>,
        paymentMethodIds: Set<String>
    ): TransactionFormErrors {
        var errors = TransactionFormErrors()
        val amountValid = when (transaction.type) {
            TransactionType.ADJUSTMENT ->
                transaction.amount != 0L && transaction.amount != Long.MIN_VALUE &&
                    kotlin.math.abs(transaction.amount) <= MAX_AMOUNT
            else -> transaction.amount in 1..MAX_AMOUNT
        }
        if (!amountValid) errors = errors.copy(amount = ErrorCode.INVALID_AMOUNT)
        if (transaction.description.isBlank() || transaction.description.length > MAX_DESCRIPTION) {
            errors = errors.copy(description = ErrorCode.INVALID_DESCRIPTION)
        }
        if (transaction.walletId !in walletIds) errors = errors.copy(wallet = ErrorCode.INVALID_WALLET)

        if (transaction.type.usesCategory()) {
            val category = transaction.categoryId?.let { categories[it] }
            if (category == null) {
                errors = errors.copy(category = ErrorCode.INVALID_CATEGORY)
            } else {
                val expected = if (transaction.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                if (category.type != expected) errors = errors.copy(category = ErrorCode.CATEGORY_KIND_MISMATCH)
            }
        } else if (transaction.categoryId != null) {
            errors = errors.copy(category = ErrorCode.INVALID_CATEGORY)
        }

        if (transaction.type.usesTransferWallet()) {
            if (transaction.toWalletId == null || transaction.toWalletId == transaction.walletId ||
                transaction.toWalletId !in walletIds
            ) errors = errors.copy(toWallet = ErrorCode.INVALID_TRANSFER)
        } else if (transaction.toWalletId != null) {
            errors = errors.copy(toWallet = ErrorCode.INVALID_TRANSFER)
        }

        if (transaction.type.usesPaymentMethod()) {
            if (transaction.paymentMethodId != null && transaction.paymentMethodId !in paymentMethodIds) {
                errors = errors.copy(paymentMethod = ErrorCode.INVALID_PAYMENT_METHOD)
            }
        } else if (transaction.paymentMethodId != null) {
            errors = errors.copy(paymentMethod = ErrorCode.INVALID_PAYMENT_METHOD)
        }

        if ((transaction.notes?.length ?: 0) > MAX_NOTES) errors = errors.copy(notes = ErrorCode.INVALID_DESCRIPTION)
        if (transaction.occurredAt <= 0L) errors = errors.copy(date = ErrorCode.INVALID_DATE)
        return errors
    }

    /** Normalizes signed adjustment direction for UI forms. */
    fun signedAdjustment(directionIncrease: Boolean, magnitude: Long): Long =
        if (directionIncrease) magnitude else -magnitude
}
