package com.montra.app.data.repository

import androidx.room.withTransaction
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.dao.CategoryDao
import com.montra.app.data.local.dao.PaymentMethodDao
import com.montra.app.data.local.dao.RecurringDao
import com.montra.app.data.local.dao.WalletDao
import com.montra.app.data.local.toDomain
import com.montra.app.data.local.toEntity
import com.montra.app.domain.logic.MontraDates
import com.montra.app.domain.logic.TransactionFormErrors
import com.montra.app.domain.logic.Validators
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.RecurringTransaction
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.repository.RecurringRepository
import com.montra.app.util.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecurringRepositoryImpl @Inject constructor(
    private val db: MontraDatabase,
    private val dao: RecurringDao,
    private val walletDao: WalletDao,
    private val categoryDao: CategoryDao,
    private val paymentMethodDao: PaymentMethodDao,
    private val clock: Clock
) : RecurringRepository {

    override fun observeRecurring(): Flow<List<RecurringTransaction>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getRecurring(id: String): RecurringTransaction? = dao.getById(id)?.toDomain()

    override suspend fun saveRecurring(item: RecurringTransaction): RecurringTransaction = db.withTransaction {
        val clean = item.copy(
            description = item.description.trim(),
            notes = item.notes?.trim()?.ifBlank { null },
            categoryId = item.categoryId?.ifBlank { null },
            toWalletId = item.toWalletId?.ifBlank { null },
            paymentMethodId = item.paymentMethodId?.ifBlank { null }
        )
        if (clean.type == TransactionType.ADJUSTMENT) throw DomainException(ErrorCode.INVALID_CATEGORY)
        if (clean.amount !in 1..Validators.MAX_AMOUNT) throw DomainException(ErrorCode.INVALID_AMOUNT)
        if (clean.interval !in 1..999) throw DomainException(ErrorCode.INVALID_RANGE)
        if (clean.endDateEpochDay != null && clean.endDateEpochDay < clean.startDateEpochDay) {
            throw DomainException(ErrorCode.INVALID_RANGE)
        }
        val now = clock.nowMillis()
        val today = MontraDates.localDate(now, clock.zone()).toEpochDay()
        val fakeTx = Transaction(
            id = "validate", type = clean.type, amount = clean.amount, description = clean.description,
            categoryId = clean.categoryId, walletId = clean.walletId, toWalletId = clean.toWalletId,
            paymentMethodId = clean.paymentMethodId, occurredAt = now, dateEpochDay = today, notes = clean.notes
        )
        val errors = Validators.validateTransaction(
            fakeTx,
            categoryDao.getAllOnce().associate { it.id to it.toDomain() },
            walletDao.getAllOnce().map { it.id }.toSet(),
            paymentMethodDao.getAllOnce().map { it.id }.toSet()
        )
        firstError(errors)?.let { throw DomainException(it) }

        val id = clean.id.ifBlank { clock.newId() }
        val existing = if (clean.id.isNotBlank()) dao.getById(clean.id) else null
        val scheduleChanged = existing == null ||
            existing.frequency != clean.frequency.name ||
            existing.interval != clean.interval ||
            existing.startDateEpochDay != clean.startDateEpochDay ||
            existing.endDateEpochDay != clean.endDateEpochDay
        val index = if (scheduleChanged) 0 else existing!!.occurrenceIndex
        val nextDue = if (scheduleChanged) clean.startDateEpochDay else existing!!.nextDueEpochDay
        val saved = clean.copy(
            id = id,
            occurrenceIndex = index,
            nextDueEpochDay = nextDue,
            lastPostedEpochDay = if (scheduleChanged) null else existing?.lastPostedEpochDay,
            lastNotifiedEpochDay = if (scheduleChanged) null else existing?.lastNotifiedEpochDay,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        if (existing == null) dao.insert(saved.toEntity()) else dao.update(saved.toEntity())
        saved
    }

    override suspend fun setPaused(id: String, paused: Boolean) {
        db.withTransaction {
            val existing = dao.getById(id) ?: throw DomainException(ErrorCode.NOT_FOUND)
            dao.update(existing.copy(isPaused = paused, updatedAt = clock.nowMillis()))
        }
    }

    override suspend fun deleteRecurring(id: String) {
        dao.getById(id) ?: throw DomainException(ErrorCode.NOT_FOUND)
        dao.deleteById(id)
    }

    private fun firstError(errors: TransactionFormErrors): ErrorCode? =
        errors.amount ?: errors.description ?: errors.category ?: errors.wallet ?: errors.toWallet ?: errors.paymentMethod ?: errors.notes ?: errors.date
}
