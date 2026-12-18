package com.montra.app.domain.service

import androidx.room.withTransaction
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.dao.RecurringDao
import com.montra.app.data.local.dao.TransactionDao
import com.montra.app.data.local.toDomain
import com.montra.app.data.local.toEntity
import com.montra.app.domain.logic.MontraDates
import com.montra.app.domain.logic.RecurrenceCalculator
import com.montra.app.domain.model.Transaction
import com.montra.app.util.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecurringService @Inject constructor(
    private val db: MontraDatabase,
    private val recurringDao: RecurringDao,
    private val transactionDao: TransactionDao,
    private val clock: Clock
) {
    /**
     * Posts the current due occurrence. Manual confirmation is always explicit; automatic posting only happens
     * for records with autoPost = true (handled by [postAllDueAutomatic]).
     * Returns true when an occurrence was posted.
     */
    suspend fun postDueOccurrence(recurringId: String, allowFuture: Boolean = false): Boolean = db.withTransaction {
        val rec = recurringDao.getById(recurringId)?.toDomain() ?: return@withTransaction false
        val due = rec.nextDueEpochDay ?: return@withTransaction false
        val today = MontraDates.localDate(clock.nowMillis(), clock.zone()).toEpochDay()
        if (!allowFuture && due > today) return@withTransaction false
        if (rec.isPaused) return@withTransaction false
        val now = clock.nowMillis()
        val tx = Transaction(
            id = clock.newId(), type = rec.type, amount = rec.amount, description = rec.description,
            categoryId = rec.categoryId, walletId = rec.walletId, toWalletId = rec.toWalletId,
            paymentMethodId = rec.paymentMethodId, occurredAt = MontraDates.epochMillis(due, 9, 0, clock.zone()),
            dateEpochDay = due, notes = rec.notes, recurringId = rec.id, createdAt = now, updatedAt = now
        )
        transactionDao.insert(tx.toEntity())
        val (nextIndex, nextDue) = RecurrenceCalculator.nextSlot(
            rec.startDateEpochDay, rec.frequency, rec.interval, rec.endDateEpochDay, rec.occurrenceIndex
        )
        recurringDao.update(
            rec.copy(
                occurrenceIndex = nextIndex, nextDueEpochDay = nextDue, lastPostedEpochDay = due, updatedAt = now
            ).toEntity()
        )
        true
    }

    /** Posts every due occurrence for autoPost records. Each series is capped to avoid runaway loops. */
    suspend fun postAllDueAutomatic(): Int {
        val now = clock.nowMillis()
        val today = MontraDates.localDate(now, clock.zone()).toEpochDay()
        val records = recurringDao.getAllOnce().map { it.toDomain() }
        var posted = 0
        for (rec in records) {
            if (rec.isPaused || !rec.autoPost) continue
            var guard = 0
            while (guard++ < 400) {
                val due = rec.nextDueEpochDay ?: break
                if (due > today) break
                val didPost = postDueOccurrence(rec.id, allowFuture = false)
                if (!didPost) break
                posted++
            }
        }
        return posted
    }

    fun observeDue(todayEpochDay: Long): Flow<List<com.montra.app.domain.model.RecurringTransaction>> =
        recurringDao.observeAll().map { list ->
            list.map { it.toDomain() }.filter { !it.isPaused && (it.nextDueEpochDay ?: Long.MAX_VALUE) <= todayEpochDay }
        }
}
