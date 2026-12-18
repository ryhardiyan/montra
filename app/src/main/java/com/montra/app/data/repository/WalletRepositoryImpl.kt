package com.montra.app.data.repository

import com.montra.app.data.local.dao.WalletDao
import com.montra.app.data.local.toDomain
import com.montra.app.data.local.toEntity
import com.montra.app.domain.logic.Validators
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.Wallet
import com.montra.app.domain.repository.WalletRepository
import com.montra.app.util.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletRepositoryImpl @Inject constructor(
    private val walletDao: WalletDao,
    private val clock: Clock
) : WalletRepository {

    override fun observeWallets(): Flow<List<Wallet>> = walletDao.observeAll().map { list -> list.map { it.toDomain() } }
    override fun observeWallet(id: String): Flow<Wallet?> = walletDao.observeById(id).map { it?.toDomain() }
    override suspend fun getWallet(id: String): Wallet? = walletDao.getById(id)?.toDomain()
    override suspend fun getWalletsOnce(): List<Wallet> = walletDao.getAllOnce().map { it.toDomain() }

    override suspend fun createWallet(wallet: Wallet): Wallet {
        validate(wallet)
        val now = clock.nowMillis()
        val id = wallet.id.ifBlank { clock.newId() }
        val entity = wallet.copy(id = id, name = wallet.name.trim(), createdAt = now, isArchived = false).toEntity()
        walletDao.insert(entity)
        return entity.toDomain()
    }

    override suspend fun updateWallet(wallet: Wallet): Wallet {
        validate(wallet)
        val existing = walletDao.getById(wallet.id) ?: throw DomainException(ErrorCode.NOT_FOUND)
        val updated = wallet.copy(
            name = wallet.name.trim(),
            initialBalance = existing.initialBalance,
            createdAt = existing.createdAt,
            isArchived = wallet.isArchived
        ).toEntity()
        walletDao.update(updated)
        return updated.toDomain()
    }

    override suspend fun setArchived(id: String, archived: Boolean) {
        val existing = walletDao.getById(id) ?: throw DomainException(ErrorCode.NOT_FOUND)
        walletDao.update(existing.copy(isArchived = archived))
    }

    override suspend fun deleteWallet(id: String) {
        walletDao.getById(id) ?: throw DomainException(ErrorCode.NOT_FOUND)
        if (walletDao.transactionReferenceCount(id) > 0) throw DomainException(ErrorCode.WALLET_IN_USE)
        walletDao.deleteById(id)
    }

    private suspend fun validate(wallet: Wallet) {
        val name = wallet.name.trim()
        if (name.isBlank()) throw DomainException(ErrorCode.NAME_REQUIRED)
        if (name.length > Validators.MAX_NAME) throw DomainException(ErrorCode.NAME_TOO_LONG)
        if (wallet.initialBalance < 0L || wallet.initialBalance > Validators.MAX_AMOUNT) {
            throw DomainException(ErrorCode.INVALID_AMOUNT)
        }
        if (walletDao.countByName(name, wallet.id.ifBlank { "" }) > 0) {
            throw DomainException(ErrorCode.NAME_DUPLICATE, name)
        }
    }
}
