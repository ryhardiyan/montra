package com.montra.app.data.repository

import androidx.room.withTransaction
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.dao.DebtDao
import com.montra.app.data.local.dao.DebtPaymentDao
import com.montra.app.data.local.dao.TransactionDao
import com.montra.app.data.local.dao.WalletDao
import com.montra.app.data.local.toDomain
import com.montra.app.data.local.toEntity
import com.montra.app.domain.logic.DebtMath
import com.montra.app.domain.logic.MontraDates
import com.montra.app.domain.logic.Validators
import com.montra.app.domain.model.Debt
import com.montra.app.domain.model.DebtPayment
import com.montra.app.domain.model.DebtType
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.repository.DebtRepository
import com.montra.app.util.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Accounting rules:
 * - PAYABLE (user owes): borrowing adds principal to the wallet through an ADJUSTMENT; repayment subtracts it.
 * - RECEIVABLE (user is owed): lending subtracts principal from the wallet; repayment adds it back.
 * All cash movements are ADJUSTMENT rows, so they never count as income or expense. Outstanding is derived.
 */
@Singleton
class DebtRepositoryImpl @Inject constructor(
    private val db: MontraDatabase,
    private val debtDao: DebtDao,
    private val paymentDao: DebtPaymentDao,
    private val transactionDao: TransactionDao,
    private val walletDao: WalletDao,
    private val clock: Clock
) : DebtRepository {

    override fun observeDebts(): Flow<List<Debt>> = debtDao.observeAll().map { list -> list.map { it.toDomain() } }
    override fun observeDebt(id: String): Flow<Debt?> = debtDao.observeById(id).map { it?.toDomain() }
    override fun observePayments(): Flow<List<DebtPayment>> = paymentDao.observeAll().map { list -> list.map { it.toDomain() } }
    override fun observePaymentsForDebt(debtId: String): Flow<List<DebtPayment>> =
        paymentDao.observeByDebt(debtId).map { list -> list.map { it.toDomain() } }

    override suspend fun getDebt(id: String): Debt? = debtDao.getById(id)?.toDomain()

    override suspend fun createDebt(debt: Debt): Debt = db.withTransaction {
        val now = clock.nowMillis()
        val clean = debt.copy(
            id = debt.id.ifBlank { clock.newId() }, contactName = debt.contactName.trim(),
            notes = debt.notes?.trim()?.ifBlank { null }, createdAt = now, updatedAt = now
        )
        validateDebt(clean)
        val day = MontraDates.epochDay(now, clock.zone())
        val adjustment = Transaction(
            id = clock.newId(), type = TransactionType.ADJUSTMENT,
            amount = if (clean.type == DebtType.PAYABLE) clean.principalAmount else -clean.principalAmount,
            description = if (clean.type == DebtType.PAYABLE) "Pinjaman diterima — ${clean.contactName}" else "Pinjaman diberikan — ${clean.contactName}",
            walletId = clean.walletId, occurredAt = now, dateEpochDay = day, debtId = clean.id,
            createdAt = now, updatedAt = now
        )
        debtDao.insert(clean.toEntity())
        transactionDao.insert(adjustment.toEntity())
        clean
    }

    override suspend fun updateDebt(debt: Debt): Debt = db.withTransaction {
        val existing = debtDao.getById(debt.id)?.toDomain() ?: throw DomainException(ErrorCode.NOT_FOUND)
        val contact = debt.contactName.trim()
        if (contact.isBlank()) throw DomainException(ErrorCode.NAME_REQUIRED)
        if (contact.length > 80) throw DomainException(ErrorCode.NAME_TOO_LONG)
        if ((debt.notes?.trim()?.length ?: 0) > Validators.MAX_NOTES) throw DomainException(ErrorCode.INVALID_DESCRIPTION)
        val updated = existing.copy(
            contactName = contact, dueDateEpochDay = debt.dueDateEpochDay,
            notes = debt.notes?.trim()?.ifBlank { null }, updatedAt = clock.nowMillis()
        )
        debtDao.update(updated.toEntity())
        updated
    }

    override suspend fun deleteDebt(id: String) {
        db.withTransaction {
            debtDao.getById(id) ?: throw DomainException(ErrorCode.NOT_FOUND)
            // Removing all linked ledger rows keeps wallet balances consistent with the deleted debt record.
            transactionDao.deleteByDebtId(id)
            debtDao.deleteById(id)
        }
    }

    override suspend fun addPayment(payment: DebtPayment): DebtPayment = db.withTransaction {
        val debt = debtDao.getById(payment.debtId)?.toDomain() ?: throw DomainException(ErrorCode.NOT_FOUND)
        if (payment.amount !in 1..Validators.MAX_AMOUNT) throw DomainException(ErrorCode.INVALID_AMOUNT)
        if (walletDao.getById(payment.walletId) == null) throw DomainException(ErrorCode.INVALID_WALLET)
        val existingPayments = paymentDao.getByDebtOnce(debt.id).map { it.toDomain() }
        val outstanding = DebtMath.outstanding(debt.principalAmount, existingPayments)
        if (outstanding <= 0L) throw DomainException(ErrorCode.ALREADY_SETTLED)
        if (payment.amount > outstanding) throw DomainException(ErrorCode.OVERPAYMENT)
        if ((payment.note?.length ?: 0) > Validators.MAX_NOTES) throw DomainException(ErrorCode.INVALID_DESCRIPTION)

        val now = clock.nowMillis()
        val occurredAt = if (payment.occurredAt > 0L) payment.occurredAt else now
        val day = MontraDates.epochDay(occurredAt, clock.zone())
        val paymentId = payment.id.ifBlank { clock.newId() }
        val txId = clock.newId()
        val adjustment = Transaction(
            id = txId, type = TransactionType.ADJUSTMENT,
            amount = if (debt.type == DebtType.PAYABLE) -payment.amount else payment.amount,
            description = if (debt.type == DebtType.PAYABLE) "Pembayaran utang — ${debt.contactName}" else "Penerimaan piutang — ${debt.contactName}",
            walletId = payment.walletId, occurredAt = occurredAt, dateEpochDay = day, debtId = debt.id,
            debtPaymentId = paymentId, createdAt = now, updatedAt = now
        )
        val savedPayment = payment.copy(
            id = paymentId, occurredAt = occurredAt, dateEpochDay = day,
            note = payment.note?.trim()?.ifBlank { null }, transactionId = txId, createdAt = now
        )
        transactionDao.insert(adjustment.toEntity())
        paymentDao.insert(savedPayment.toEntity())
        savedPayment
    }

    private suspend fun validateDebt(debt: Debt) {
        if (debt.contactName.isBlank()) throw DomainException(ErrorCode.NAME_REQUIRED)
        if (debt.contactName.length > 80) throw DomainException(ErrorCode.NAME_TOO_LONG)
        if (debt.principalAmount !in 1..Validators.MAX_AMOUNT) throw DomainException(ErrorCode.INVALID_AMOUNT)
        if (walletDao.getById(debt.walletId) == null) throw DomainException(ErrorCode.INVALID_WALLET)
        if ((debt.notes?.length ?: 0) > Validators.MAX_NOTES) throw DomainException(ErrorCode.INVALID_DESCRIPTION)
    }
}
