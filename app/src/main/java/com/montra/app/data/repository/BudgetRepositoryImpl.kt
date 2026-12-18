package com.montra.app.data.repository

import androidx.room.withTransaction
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.dao.BudgetDao
import com.montra.app.data.local.dao.CategoryDao
import com.montra.app.data.local.toDomain
import com.montra.app.data.local.toEntity
import com.montra.app.domain.logic.BudgetCalculator
import com.montra.app.domain.logic.Validators
import com.montra.app.domain.model.Budget
import com.montra.app.domain.model.BudgetPeriodType
import com.montra.app.domain.model.CategoryType
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.repository.BudgetRepository
import com.montra.app.util.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepositoryImpl @Inject constructor(
    private val db: MontraDatabase,
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val clock: Clock
) : BudgetRepository {

    override fun observeBudgets(): Flow<List<Budget>> =
        budgetDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeBudget(id: String): Flow<Budget?> =
        budgetDao.observeById(id).map { it?.toDomain() }

    override suspend fun getBudget(id: String): Budget? = budgetDao.getById(id)?.toDomain()

    override suspend fun saveBudget(budget: Budget, startOfWeek: DayOfWeek): Budget = db.withTransaction {
        val clean = budget.copy(name = budget.name.trim())
        if (clean.name.isBlank()) throw DomainException(ErrorCode.NAME_REQUIRED)
        if (clean.name.length > Validators.MAX_NAME) throw DomainException(ErrorCode.NAME_TOO_LONG)
        if (clean.amount !in 1..Validators.MAX_AMOUNT) throw DomainException(ErrorCode.INVALID_AMOUNT)
        if (clean.categoryId != null) {
            val category = categoryDao.getById(clean.categoryId)?.toDomain()
                ?: throw DomainException(ErrorCode.BUDGET_CATEGORY_INVALID)
            if (category.type != CategoryType.EXPENSE) throw DomainException(ErrorCode.BUDGET_CATEGORY_INVALID)
        }
        var end: Long? = null
        if (clean.periodType == BudgetPeriodType.CUSTOM) {
            end = clean.endDateEpochDay ?: throw DomainException(ErrorCode.INVALID_RANGE)
            if (end < clean.startDateEpochDay) throw DomainException(ErrorCode.INVALID_RANGE)
        }
        val now = clock.nowMillis()
        val id = clean.id.ifBlank { clock.newId() }
        val existing = if (clean.id.isNotBlank()) budgetDao.getById(clean.id) else null
        val saved = clean.copy(
            id = id,
            startDateEpochDay = BudgetCalculator.normalizeStart(clean.startDateEpochDay, clean.periodType, startOfWeek),
            endDateEpochDay = end,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        if (existing == null) budgetDao.insert(saved.toEntity()) else budgetDao.update(saved.toEntity())
        saved
    }

    override suspend fun deleteBudget(id: String) {
        budgetDao.getById(id) ?: throw DomainException(ErrorCode.NOT_FOUND)
        budgetDao.deleteById(id)
    }
}
