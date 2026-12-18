package com.montra.app.data.repository

import androidx.room.withTransaction
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.dao.CategoryDao
import com.montra.app.data.local.toDomain
import com.montra.app.data.local.toEntity
import com.montra.app.domain.logic.Validators
import com.montra.app.domain.model.Category
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.repository.CategoryRepository
import com.montra.app.util.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val db: MontraDatabase,
    private val categoryDao: CategoryDao,
    private val clock: Clock
) : CategoryRepository {

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getCategory(id: String): Category? = categoryDao.getById(id)?.toDomain()

    override suspend fun getAllOnce(): List<Category> = categoryDao.getAllOnce().map { it.toDomain() }

    override suspend fun create(category: Category): Category = db.withTransaction {
        val all = categoryDao.getAllOnce().map { it.toDomain() }
        val clean = category.copy(name = category.name.trim(), parentId = category.parentId?.ifBlank { null })
        validate(clean, all, isNew = true)
        val nowServer = clock.nowMillis()
        val nextOrder = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1
        val saved = clean.copy(id = clean.id.ifBlank { clock.newId() }, sortOrder = nextOrder)
        categoryDao.insert(saved.toEntity())
        saved
    }

    override suspend fun update(category: Category): Category = db.withTransaction {
        val existing = categoryDao.getById(category.id)?.toDomain() ?: throw DomainException(ErrorCode.NOT_FOUND)
        val all = categoryDao.getAllOnce().map { it.toDomain() }
        val clean = category.copy(name = category.name.trim(), parentId = category.parentId?.ifBlank { null })
        if (clean.type != existing.type &&
            (categoryDao.transactionReferenceCount(existing.id) > 0 || categoryDao.recurringReferenceCount(existing.id) > 0)
        ) throw DomainException(ErrorCode.CATEGORY_KIND_MISMATCH)
        validate(clean, all, isNew = false, existingId = existing.id)
        val saved = clean.copy(sortOrder = existing.sortOrder)
        categoryDao.update(saved.toEntity())
        saved
    }

    override suspend fun deleteOrReassign(id: String, reassignToId: String?) {
        db.withTransaction {
            val existing = categoryDao.getById(id)?.toDomain() ?: throw DomainException(ErrorCode.NOT_FOUND)
            val txRefs = categoryDao.transactionReferenceCount(id)
            val recRefs = categoryDao.recurringReferenceCount(id)
            val budgetRefs = categoryDao.budgetReferenceCount(id)
            val hasRefs = txRefs + recRefs + budgetRefs > 0
            if (hasRefs && reassignToId == null) throw DomainException(ErrorCode.CATEGORY_IN_USE)
            if (reassignToId != null && hasRefs) {
                val target = categoryDao.getById(reassignToId)?.toDomain()
                    ?: throw DomainException(ErrorCode.CATEGORY_REASSIGN_INVALID)
                if (target.id == id || target.parentId != null || target.type != existing.type) {
                    throw DomainException(ErrorCode.CATEGORY_REASSIGN_INVALID)
                }
                // A parent cannot be reassigned into one of its own children (target is top-level, so only direct check needed).
                val now = clock.nowMillis()
                categoryDao.reassignTransactions(id, target.id, now)
                categoryDao.reassignRecurring(id, target.id, now)
                categoryDao.reassignBudgets(id, target.id, now)
            }
            categoryDao.detachChildren(id)
            categoryDao.deleteById(id)
        }
    }

    private suspend fun validate(category: Category, all: List<Category>, isNew: Boolean, existingId: String = category.id) {
        if (category.name.isBlank()) throw DomainException(ErrorCode.NAME_REQUIRED)
        if (category.name.length > Validators.MAX_NAME) throw DomainException(ErrorCode.NAME_TOO_LONG)
        val parentId = category.parentId
        if (parentId != null) {
            val parent = all.firstOrNull { it.id == parentId } ?: throw DomainException(ErrorCode.INVALID_CATEGORY)
            if (parent.type != category.type || parent.parentId != null || parent.id == category.id) {
                throw DomainException(ErrorCode.INVALID_CATEGORY)
            }
            if (categoryDao.countChildByName(category.name, category.type.name, parentId, existingId) > 0) {
                throw DomainException(ErrorCode.NAME_DUPLICATE, category.name)
            }
        } else {
            if (categoryDao.countRootByName(category.name, category.type.name, existingId) > 0) {
                throw DomainException(ErrorCode.NAME_DUPLICATE, category.name)
            }
        }
    }
}
