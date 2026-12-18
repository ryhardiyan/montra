package com.montra.app.data.repository

import androidx.room.withTransaction
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.dao.GoalDao
import com.montra.app.data.local.dao.SavingsContributionDao
import com.montra.app.data.local.dao.TransactionDao
import com.montra.app.data.local.dao.WalletDao
import com.montra.app.data.local.toDomain
import com.montra.app.data.local.toEntity
import com.montra.app.domain.logic.GoalMath
import com.montra.app.domain.logic.LedgerMath
import com.montra.app.domain.logic.MontraDates
import com.montra.app.domain.logic.Validators
import com.montra.app.domain.model.ContributionType
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.SavingsContribution
import com.montra.app.domain.model.SavingsGoal
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.model.Wallet
import com.montra.app.domain.model.WalletType
import com.montra.app.domain.repository.SavingsGoalRepository
import com.montra.app.util.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Each goal owns a dedicated SAVINGS wallet. Contributions are TRANSFER ledger rows from a source wallet
 * into the goal wallet; withdrawals are TRANSFER rows back out. Goal progress is derived from contribution rows.
 * Transfers never affect income/expense statistics and total wallet balance stays unchanged.
 */
@Singleton
class SavingsGoalRepositoryImpl @Inject constructor(
    private val db: MontraDatabase,
    private val goalDao: GoalDao,
    private val contributionDao: SavingsContributionDao,
    private val transactionDao: TransactionDao,
    private val walletDao: WalletDao,
    private val clock: Clock
) : SavingsGoalRepository {

    override fun observeGoals(): Flow<List<SavingsGoal>> = goalDao.observeAll().map { list -> list.map { it.toDomain() } }
    override fun observeGoal(id: String): Flow<SavingsGoal?> = goalDao.observeById(id).map { it?.toDomain() }
    override fun observeContributions(): Flow<List<SavingsContribution>> =
        contributionDao.observeAll().map { list -> list.map { it.toDomain() } }
    override fun observeContributionsForGoal(goalId: String): Flow<List<SavingsContribution>> =
        contributionDao.observeByGoal(goalId).map { list -> list.map { it.toDomain() } }

    override suspend fun getGoal(id: String): SavingsGoal? = goalDao.getById(id)?.toDomain()

    override suspend fun createGoal(
        name: String, targetAmount: Long, targetDateEpochDay: Long?,
        initialAmount: Long, sourceWalletId: String?
    ): SavingsGoal = db.withTransaction {
        val cleanName = name.trim()
        if (cleanName.isBlank()) throw DomainException(ErrorCode.NAME_REQUIRED)
        if (cleanName.length > Validators.MAX_NAME) throw DomainException(ErrorCode.NAME_TOO_LONG)
        if (targetAmount !in 1..Validators.MAX_AMOUNT) throw DomainException(ErrorCode.INVALID_AMOUNT)
        if (initialAmount !in 0..Validators.MAX_AMOUNT) throw DomainException(ErrorCode.INVALID_AMOUNT)
        if (initialAmount > 0L && sourceWalletId.isNullOrBlank()) throw DomainException(ErrorCode.INVALID_WALLET)

        val now = clock.nowMillis()
        val today = MontraDates.epochDay(now, clock.zone())
        val goalId = clock.newId()
        val goalWalletId = clock.newId()
        val walletName = uniqueWalletName("Tabungan — $cleanName")
        val goalWallet = Wallet(
            id = goalWalletId, name = walletName, type = WalletType.SAVINGS, initialBalance = 0L,
            iconKey = "savings", colorArgb = 0xFF3DD68C, isArchived = false, createdAt = now
        )
        val goal = SavingsGoal(
            id = goalId, name = cleanName, targetAmount = targetAmount, walletId = goalWalletId,
            targetDateEpochDay = targetDateEpochDay, isArchived = false, createdAt = now, updatedAt = now
        )
        walletDao.insert(goalWallet.toEntity())
        goalDao.insert(goal.toEntity())

        if (initialAmount > 0L) {
            val sourceId = sourceWalletId!!
            val source = walletDao.getById(sourceId)?.toDomain() ?: throw DomainException(ErrorCode.INVALID_WALLET)
            if (source.id == goalWalletId || source.isArchived) throw DomainException(ErrorCode.INVALID_WALLET)
            val sourceBalance = source.initialBalance + LedgerMath.ledgerDelta(source.id, transactionDao.getForWalletOnce(source.id).map { it.toDomain() })
            if (sourceBalance < initialAmount) throw DomainException(ErrorCode.INSUFFICIENT_FUNDS)
            val txId = clock.newId()
            val tx = Transaction(
                id = txId, type = TransactionType.TRANSFER, amount = initialAmount,
                description = "Setoran awal — $cleanName", walletId = source.id, toWalletId = goalWalletId,
                occurredAt = now, dateEpochDay = today, goalId = goalId, createdAt = now, updatedAt = now
            )
            transactionDao.insert(tx.toEntity())
            contributionDao.insert(
                SavingsContribution(
                    id = clock.newId(), goalId = goalId, type = ContributionType.CONTRIBUTION, amount = initialAmount,
                    walletId = source.id, transactionId = txId, occurredAt = now, dateEpochDay = today,
                    note = null, createdAt = now
                ).toEntity()
            )
        }
        goal
    }

    override suspend fun updateGoal(goal: SavingsGoal): SavingsGoal = db.withTransaction {
        val existing = goalDao.getById(goal.id)?.toDomain() ?: throw DomainException(ErrorCode.NOT_FOUND)
        val cleanName = goal.name.trim()
        if (cleanName.isBlank()) throw DomainException(ErrorCode.NAME_REQUIRED)
        if (cleanName.length > Validators.MAX_NAME) throw DomainException(ErrorCode.NAME_TOO_LONG)
        if (goal.targetAmount !in 1..Validators.MAX_AMOUNT) throw DomainException(ErrorCode.INVALID_AMOUNT)
        val current = GoalMath.current(contributionDao.getByGoalOnce(goal.id).map { it.toDomain() })
        if (goal.targetAmount < current) throw DomainException(ErrorCode.TARGET_BELOW_CURRENT)
        val updated = existing.copy(
            name = cleanName, targetAmount = goal.targetAmount, targetDateEpochDay = goal.targetDateEpochDay,
            updatedAt = clock.nowMillis()
        )
        goalDao.update(updated.toEntity())
        updated
    }

    override suspend fun setArchived(goalId: String, archived: Boolean) {
        db.withTransaction {
            val existing = goalDao.getById(goalId) ?: throw DomainException(ErrorCode.NOT_FOUND)
            goalDao.update(existing.copy(isArchived = archived, updatedAt = clock.nowMillis()))
        }
    }

    override suspend fun deleteGoal(goalId: String) {
        db.withTransaction {
            val existing = goalDao.getById(goalId)?.toDomain() ?: throw DomainException(ErrorCode.NOT_FOUND)
            if (contributionDao.getByGoalOnce(goalId).isNotEmpty() || walletDao.transactionReferenceCount(existing.walletId) > 0) {
                throw DomainException(ErrorCode.GOAL_HAS_HISTORY)
            }
            goalDao.deleteById(goalId)
            walletDao.deleteById(existing.walletId)
        }
    }

    override suspend fun contribute(
        goalId: String, sourceWalletId: String, amount: Long, occurredAt: Long, note: String?
    ): SavingsContribution = db.withTransaction {
        val goal = goalDao.getById(goalId)?.toDomain() ?: throw DomainException(ErrorCode.NOT_FOUND)
        if (goal.isArchived) throw DomainException(ErrorCode.GOAL_ARCHIVED)
        if (amount !in 1..Validators.MAX_AMOUNT) throw DomainException(ErrorCode.INVALID_AMOUNT)
        val source = walletDao.getById(sourceWalletId)?.toDomain() ?: throw DomainException(ErrorCode.INVALID_WALLET)
        if (source.isArchived || source.id == goal.walletId) throw DomainException(ErrorCode.INVALID_WALLET)
        if ((note?.length ?: 0) > Validators.MAX_NOTES) throw DomainException(ErrorCode.INVALID_DESCRIPTION)
        val sourceBalance = source.initialBalance + LedgerMath.ledgerDelta(source.id, transactionDao.getForWalletOnce(source.id).map { it.toDomain() })
        if (sourceBalance < amount) throw DomainException(ErrorCode.INSUFFICIENT_FUNDS)

        val now = clock.nowMillis()
        val whenMillis = if (occurredAt > 0L) occurredAt else now
        val day = MontraDates.epochDay(whenMillis, clock.zone())
        val txId = clock.newId()
        val tx = Transaction(
            id = txId, type = TransactionType.TRANSFER, amount = amount,
            description = "Setoran target — ${goal.name}", walletId = source.id, toWalletId = goal.walletId,
            occurredAt = whenMillis, dateEpochDay = day, goalId = goalId, createdAt = now, updatedAt = now
        )
        val contribution = SavingsContribution(
            id = clock.newId(), goalId = goalId, type = ContributionType.CONTRIBUTION, amount = amount,
            walletId = source.id, transactionId = txId, occurredAt = whenMillis, dateEpochDay = day,
            note = note?.trim()?.ifBlank { null }, createdAt = now
        )
        transactionDao.insert(tx.toEntity())
        contributionDao.insert(contribution.toEntity())
        contribution
    }

    override suspend fun withdraw(
        goalId: String, destinationWalletId: String, amount: Long, occurredAt: Long, note: String?
    ): SavingsContribution = db.withTransaction {
        val goal = goalDao.getById(goalId)?.toDomain() ?: throw DomainException(ErrorCode.NOT_FOUND)
        if (amount !in 1..Validators.MAX_AMOUNT) throw DomainException(ErrorCode.INVALID_AMOUNT)
        val destination = walletDao.getById(destinationWalletId)?.toDomain() ?: throw DomainException(ErrorCode.INVALID_WALLET)
        if (destination.isArchived || destination.id == goal.walletId) throw DomainException(ErrorCode.INVALID_WALLET)
        if ((note?.length ?: 0) > Validators.MAX_NOTES) throw DomainException(ErrorCode.INVALID_DESCRIPTION)
        val current = GoalMath.current(contributionDao.getByGoalOnce(goalId).map { it.toDomain() })
        if (amount > current) throw DomainException(ErrorCode.INSUFFICIENT_FUNDS)

        val now = clock.nowMillis()
        val whenMillis = if (occurredAt > 0L) occurredAt else now
        val day = MontraDates.epochDay(whenMillis, clock.zone())
        val txId = clock.newId()
        val tx = Transaction(
            id = txId, type = TransactionType.TRANSFER, amount = amount,
            description = "Penarikan target — ${goal.name}", walletId = goal.walletId, toWalletId = destination.id,
            occurredAt = whenMillis, dateEpochDay = day, goalId = goalId, createdAt = now, updatedAt = now
        )
        val contribution = SavingsContribution(
            id = clock.newId(), goalId = goalId, type = ContributionType.WITHDRAWAL, amount = amount,
            walletId = destination.id, transactionId = txId, occurredAt = whenMillis, dateEpochDay = day,
            note = note?.trim()?.ifBlank { null }, createdAt = now
        )
        transactionDao.insert(tx.toEntity())
        contributionDao.insert(contribution.toEntity())
        contribution
    }

    private suspend fun uniqueWalletName(base: String): String {
        val trimmed = base.take(Validators.MAX_NAME)
        if (walletDao.countByName(trimmed, "") == 0) return trimmed
        var i = 2
        while (i < 1000) {
            val suffix = " ($i)"
            val candidate = trimmed.take(Validators.MAX_NAME - suffix.length) + suffix
            if (walletDao.countByName(candidate, "") == 0) return candidate
            i++
        }
        return trimmed.take(Validators.MAX_NAME - 8) + " " + (clock.nowMillis() % 100000)
    }
}
