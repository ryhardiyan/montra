package com.montra.app.data.repository

import androidx.room.withTransaction
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.dao.PaymentMethodDao
import com.montra.app.data.local.toDomain
import com.montra.app.data.local.toEntity
import com.montra.app.domain.logic.Validators
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.PaymentMethod
import com.montra.app.domain.repository.PaymentMethodRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PaymentMethodRepositoryImpl @Inject constructor(
    private val db: MontraDatabase,
    private val dao: PaymentMethodDao
) : PaymentMethodRepository {

    override fun observePaymentMethods(): Flow<List<PaymentMethod>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun create(method: PaymentMethod): PaymentMethod = db.withTransaction {
        val clean = method.copy(name = method.name.trim())
        validate(clean, clean.id.ifBlank { "" })
        val all = dao.getAllOnce()
        val saved = clean.copy(id = clean.id.ifBlank { java.util.UUID.randomUUID().toString() }, sortOrder = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1)
        dao.insert(saved.toEntity())
        saved
    }

    override suspend fun update(method: PaymentMethod): PaymentMethod = db.withTransaction {
        val existing = dao.getById(method.id) ?: throw DomainException(ErrorCode.NOT_FOUND)
        val clean = method.copy(name = method.name.trim(), sortOrder = existing.sortOrder)
        validate(clean, clean.id)
        dao.update(clean.toEntity())
        clean
    }

    override suspend fun delete(id: String) {
        db.withTransaction {
            dao.getById(id) ?: throw DomainException(ErrorCode.NOT_FOUND)
            if (dao.transactionReferenceCount(id) + dao.recurringReferenceCount(id) > 0) {
                throw DomainException(ErrorCode.PAYMENT_METHOD_IN_USE)
            }
            dao.deleteById(id)
        }
    }

    private suspend fun validate(method: PaymentMethod, excludeId: String) {
        if (method.name.isBlank()) throw DomainException(ErrorCode.NAME_REQUIRED)
        if (method.name.length > Validators.MAX_NAME) throw DomainException(ErrorCode.NAME_TOO_LONG)
        if (dao.countByName(method.name, excludeId) > 0) throw DomainException(ErrorCode.NAME_DUPLICATE, method.name)
    }
}
