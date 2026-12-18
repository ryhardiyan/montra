package com.montra.app.data.repository

import androidx.room.withTransaction
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.dao.AttachmentDao
import com.montra.app.data.local.dao.CategoryDao
import com.montra.app.data.local.dao.PaymentMethodDao
import com.montra.app.data.local.dao.TransactionDao
import com.montra.app.data.local.dao.WalletDao
import com.montra.app.data.local.toDomain
import com.montra.app.data.local.toEntity
import com.montra.app.domain.logic.MontraDates
import com.montra.app.domain.logic.TransactionFormErrors
import com.montra.app.domain.logic.Validators
import com.montra.app.domain.model.Attachment
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.repository.TransactionRepository
import com.montra.app.util.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val db: MontraDatabase,
    private val transactionDao: TransactionDao,
    private val attachmentDao: AttachmentDao,
    private val walletDao: WalletDao,
    private val categoryDao: CategoryDao,
    private val paymentMethodDao: PaymentMethodDao,
    private val clock: Clock
) : TransactionRepository {

    override fun observeAll(): Flow<List<Transaction>> =
        transactionDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeById(id: String): Flow<Transaction?> =
        transactionDao.observeById(id).map { it?.toDomain() }

    override fun observeAttachments(transactionId: String): Flow<List<Attachment>> =
        attachmentDao.observeForTransaction(transactionId).map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: String): Transaction? = transactionDao.getById(id)?.toDomain()

    override suspend fun getAttachments(transactionId: String): List<Attachment> =
        attachmentDao.getForTransaction(transactionId).map { it.toDomain() }

    override suspend fun create(transaction: Transaction, attachments: List<Attachment>): Transaction =
        db.withTransaction {
            val now = clock.nowMillis()
            val id = transaction.id.ifBlank { clock.newId() }
            val saved = normalize(
                transaction.copy(
                    id = id,
                    description = transaction.description.trim(),
                    notes = transaction.notes?.trim()?.ifBlank { null },
                    createdAt = now,
                    updatedAt = now
                )
            )
            validate(saved)
            transactionDao.insert(saved.toEntity())
            val newAttachments = attachments.map { a ->
                a.copy(id = a.id.ifBlank { clock.newId() }, transactionId = id, createdAt = now)
            }
            if (newAttachments.isNotEmpty()) attachmentDao.insertAll(newAttachments.map { it.toEntity() })
            saved
        }

    override suspend fun update(
        transaction: Transaction,
        addAttachments: List<Attachment>,
        removeAttachmentIds: List<String>
    ): Transaction = db.withTransaction {
        val existing = transactionDao.getById(transaction.id)?.toDomain()
            ?: throw DomainException(ErrorCode.NOT_FOUND)
        if (existing.debtId != null || existing.goalId != null) {
            throw DomainException(ErrorCode.LINKED_TRANSACTION)
        }
        val now = clock.nowMillis()
        val saved = normalize(
            transaction.copy(
                description = transaction.description.trim(),
                notes = transaction.notes?.trim()?.ifBlank { null },
                createdAt = existing.createdAt,
                updatedAt = now,
                recurringId = existing.recurringId,
                debtId = existing.debtId,
                debtPaymentId = existing.debtPaymentId,
                goalId = existing.goalId
            )
        )
        validate(saved)
        transactionDao.update(saved.toEntity())
        if (removeAttachmentIds.isNotEmpty()) attachmentDao.deleteByIds(removeAttachmentIds)
        val newAttachments = addAttachments.map { a ->
            a.copy(id = a.id.ifBlank { clock.newId() }, transactionId = saved.id, createdAt = now)
        }
        if (newAttachments.isNotEmpty()) attachmentDao.insertAll(newAttachments.map { it.toEntity() })
        saved
    }

    override suspend fun delete(id: String) {
        db.withTransaction {
            val existing = transactionDao.getById(id)?.toDomain() ?: throw DomainException(ErrorCode.NOT_FOUND)
            if (existing.debtId != null || existing.goalId != null) {
                throw DomainException(ErrorCode.LINKED_TRANSACTION)
            }
            transactionDao.deleteById(id)
        }
    }

    private fun normalize(transaction: Transaction): Transaction = transaction.copy(
        dateEpochDay = MontraDates.epochDay(transaction.occurredAt, clock.zone())
    )

    private suspend fun validate(transaction: Transaction) {
        val categories = categoryDao.getAllOnce().associate { it.id to it.toDomain() }
        val walletIds = walletDao.getAllOnce().map { it.id }.toSet()
        val paymentIds = paymentMethodDao.getAllOnce().map { it.id }.toSet()
        val errors = Validators.validateTransaction(transaction, categories, walletIds, paymentIds)
        firstError(errors)?.let { throw DomainException(it) }
    }

    private fun firstError(errors: TransactionFormErrors): ErrorCode? =
        errors.amount ?: errors.description ?: errors.category ?: errors.wallet ?: errors.toWallet ?: errors.paymentMethod ?: errors.notes ?: errors.date
}
