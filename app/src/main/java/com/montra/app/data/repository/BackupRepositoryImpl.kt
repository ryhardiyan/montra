package com.montra.app.data.repository

import androidx.room.withTransaction
import com.montra.app.BuildConfig
import com.montra.app.data.backup.BackupCodec
import com.montra.app.data.backup.BackupData
import com.montra.app.data.local.MontraDatabase
import com.montra.app.data.local.dao.AttachmentDao
import com.montra.app.data.local.dao.BudgetDao
import com.montra.app.data.local.dao.CategoryDao
import com.montra.app.data.local.dao.DebtDao
import com.montra.app.data.local.dao.DebtPaymentDao
import com.montra.app.data.local.dao.GoalDao
import com.montra.app.data.local.dao.PaymentMethodDao
import com.montra.app.data.local.dao.RecurringDao
import com.montra.app.data.local.dao.SavingsContributionDao
import com.montra.app.data.local.dao.TransactionDao
import com.montra.app.data.local.dao.WalletDao
import com.montra.app.data.local.entity.AttachmentEntity
import com.montra.app.data.local.entity.BudgetEntity
import com.montra.app.data.local.entity.CategoryEntity
import com.montra.app.data.local.entity.DebtEntity
import com.montra.app.data.local.entity.DebtPaymentEntity
import com.montra.app.data.local.entity.PaymentMethodEntity
import com.montra.app.data.local.entity.RecurringTransactionEntity
import com.montra.app.data.local.entity.SavingsContributionEntity
import com.montra.app.data.local.entity.SavingsGoalEntity
import com.montra.app.data.local.entity.TransactionEntity
import com.montra.app.data.local.entity.WalletEntity
import com.montra.app.domain.format.Csv
import com.montra.app.domain.logic.MontraDates
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.repository.BackupCounts
import com.montra.app.domain.repository.BackupPreview
import com.montra.app.domain.repository.BackupRepository
import com.montra.app.domain.repository.CsvImportReport
import com.montra.app.domain.repository.RestoreReport
import com.montra.app.util.Clock
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepositoryImpl @Inject constructor(
    private val db: MontraDatabase,
    private val walletDao: WalletDao,
    private val categoryDao: CategoryDao,
    private val paymentMethodDao: PaymentMethodDao,
    private val transactionDao: TransactionDao,
    private val attachmentDao: AttachmentDao,
    private val budgetDao: BudgetDao,
    private val recurringDao: RecurringDao,
    private val debtDao: DebtDao,
    private val debtPaymentDao: DebtPaymentDao,
    private val goalDao: GoalDao,
    private val contributionDao: SavingsContributionDao,
    private val clock: Clock
) : BackupRepository {

    override suspend fun createPlainBackup(): String {
        val data = collectData()
        return BackupCodec.encode(data, clock.nowMillis(), BuildConfig.VERSION_NAME)
    }

    override suspend fun createEncryptedBackup(passphrase: String): String {
        if (passphrase.length < 8) throw DomainException(ErrorCode.INVALID_PIN, "passphrase")
        val plain = createPlainBackup()
        return BackupCodec.encryptBackup(plain, passphrase.toCharArray())
    }

    override suspend fun inspectBackup(text: String, passphrase: String?): BackupPreview {
        val (file, encrypted) = BackupCodec.decodeAny(text, passphrase?.toCharArray())
        return BackupPreview(file.schemaVersion, file.exportedAt, file.appVersion, encrypted, file.data.counts())
    }

    override suspend fun restoreBackup(text: String, passphrase: String?, replaceAll: Boolean): RestoreReport {
        val (file, _) = BackupCodec.decodeAny(text, passphrase?.toCharArray())
        val data = file.data
        db.withTransaction {
            if (replaceAll) clearEverything()
            insertData(data)
        }
        return RestoreReport(data.counts(), replaceAll)
    }

    private suspend fun collectData(): BackupData = db.withTransaction {
        BackupData(
            wallets = walletDao.getAllOnce(),
            categories = categoryDao.getAllOnce(),
            paymentMethods = paymentMethodDao.getAllOnce(),
            transactions = transactionDao.getAllOnce(),
            attachments = attachmentDao.getAllOnce(),
            budgets = budgetDao.getAllOnce(),
            recurring = recurringDao.getAllOnce(),
            debts = debtDao.getAllOnce(),
            debtPayments = debtPaymentDao.getAllOnce(),
            goals = goalDao.getAllOnce(),
            contributions = contributionDao.getAllOnce()
        )
    }

    /** Child tables first. Categories detach children to respect the self-referencing SET_NULL foreign key. */
    private suspend fun clearEverything() {
        attachmentDao.clearAll()
        contributionDao.clearAll()
        debtPaymentDao.clearAll()
        transactionDao.clearAll()
        budgetDao.clearAll()
        recurringDao.clearAll()
        goalDao.clearAll()
        debtDao.clearAll()
        paymentMethodDao.clearAll()
        categoryDao.detachAllParents()
        categoryDao.clearAll()
        walletDao.clearAll()
    }

    /** Parent tables first. Used for both replace-all and non-destructive merge (upsert by ID). */
    private suspend fun insertData(data: BackupData) {
        val sortedCategories = data.categories.sortedBy { categoryDepth(it, data.categories.associateBy { c -> c.id }) }
        walletDao.upsertAll(data.wallets)
        categoryDao.upsertAll(sortedCategories)
        paymentMethodDao.upsertAll(data.paymentMethods)
        goalDao.upsertAll(data.goals)
        debtDao.upsertAll(data.debts)
        recurringDao.upsertAll(data.recurring)
        transactionDao.upsertAll(data.transactions)
        budgetDao.upsertAll(data.budgets)
        attachmentDao.upsertAll(data.attachments)
        debtPaymentDao.upsertAll(data.debtPayments)
        contributionDao.upsertAll(data.contributions)
    }

    private fun categoryDepth(category: CategoryEntity, byId: Map<String, CategoryEntity>): Int {
        var depth = 0
        var parent = category.parentId?.let { byId[it] }
        while (parent != null && depth < 8) {
            depth++
            parent = parent.parentId?.let { byId[it] }
        }
        return depth
    }

    // ---------------------------------------------------------------------
    // CSV export / import
    // ---------------------------------------------------------------------

    override suspend fun exportTransactionsCsv(): String {
        val data = collectData()
        val wallets = data.wallets.associateBy { it.id }
        val categories = data.categories.associateBy { it.id }
        val methods = data.paymentMethods.associateBy { it.id }
        fun categoryPath(id: String?): String {
            val c = id?.let { categories[it] } ?: return ""
            val parent = c.parentId?.let { categories[it] }
            return if (parent != null) "${parent.name} > ${c.name}" else c.name
        }
        val rows = mutableListOf(listOf("id", "type", "amount", "description", "date", "time", "category", "wallet", "to_wallet", "payment_method", "notes"))
        data.transactions.sortedWith(compareBy<TransactionEntity> { it.occurredAt }.thenBy { it.id }).forEach { t ->
            val local = java.time.Instant.ofEpochMilli(t.occurredAt).atZone(clock.zone())
            rows += listOf(
                t.id, t.type, t.amount.toString(), t.description,
                LocalDate.ofEpochDay(t.dateEpochDay).toString(), local.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                categoryPath(t.categoryId), wallets[t.walletId]?.name ?: "", t.toWalletId?.let { wallets[it]?.name } ?: "",
                t.paymentMethodId?.let { methods[it]?.name } ?: "", t.notes ?: ""
            )
        }
        return Csv.encode(rows)
    }

    private data class ParsedCsvRow(
        val lineNumber: Int, val id: String?, val type: TransactionType, val amount: Long, val description: String,
        val dateEpochDay: Long, val hour: Int, val minute: Int, val categoryPath: List<String>, val walletName: String,
        val toWalletName: String?, val paymentMethodName: String?, val notes: String?
    )

    override suspend fun importTransactionsCsv(csv: String): CsvImportReport {
        var rows: List<List<String>>
        try {
            rows = Csv.parse(csv)
        } catch (e: Exception) {
            throw DomainException(ErrorCode.INVALID_CSV, "1")
        }
        if (rows.isEmpty()) throw DomainException(ErrorCode.INVALID_CSV, "1")
        if (rows.size > 100_001) throw DomainException(ErrorCode.INVALID_CSV, "limit")
        val header = rows.first().map { it.trim().lowercase() }
        val column = header.withIndex().associate { it.value to it.index }
        val required = listOf("type", "amount", "description", "date", "wallet")
        if (required.any { it !in column }) throw DomainException(ErrorCode.INVALID_CSV, "header")
        val parsed = mutableListOf<ParsedCsvRow>()
        for (i in 1 until rows.size) {
            parsed += parseCsvRow(rows[i], i + 1, column)
        }

        return db.withTransaction {
            val now = clock.nowMillis()
            val existingTxIds = transactionDao.getAllOnce().map { it.id }.toMutableSet()
            val wallets = walletDao.getAllOnce().associateBy { it.name.lowercase() }.toMutableMap()
            val categories = categoryDao.getAllOnce().toMutableList()
            val methods = paymentMethodDao.getAllOnce().associateBy { it.name.lowercase() }.toMutableMap()
            var walletsCreated = 0
            var categoriesCreated = 0
            var methodsCreated = 0
            var imported = 0
            var skipped = 0

            suspend fun resolveWallet(name: String): WalletEntity {
                val key = name.lowercase()
                wallets[key]?.let { return it }
                val created = WalletEntity(
                    id = clock.newId(), name = name, type = "OTHER", initialBalance = 0L, iconKey = "wallet",
                    colorArgb = 0xFF8A928B, isArchived = false, createdAt = now
                )
                walletDao.insert(created)
                wallets[key] = created
                walletsCreated++
                return created
            }

            fun nextCategoryOrder(): Int = (categories.maxOfOrNull { it.sortOrder } ?: 0) + 1

            suspend fun resolveCategory(path: List<String>, type: String): CategoryEntity {
                suspend fun root(name: String): CategoryEntity {
                    categories.firstOrNull { it.type == type && it.parentId == null && it.name.equals(name, ignoreCase = true) }?.let { return it }
                    val created = CategoryEntity(clock.newId(), name, type, "other", 0xFF8A928B, null, nextCategoryOrder())
                    categoryDao.insert(created)
                    categories += created
                    categoriesCreated++
                    return created
                }
                val parent = root(path[0])
                if (path.size == 1) return parent
                categories.firstOrNull {
                    it.type == type && it.parentId == parent.id && it.name.equals(path[1], ignoreCase = true)
                }?.let { return it }
                val child = CategoryEntity(clock.newId(), path[1], type, parent.iconKey, parent.colorArgb, parent.id, nextCategoryOrder())
                categoryDao.insert(child)
                categories += child
                categoriesCreated++
                return child
            }

            suspend fun resolvePaymentMethod(name: String): PaymentMethodEntity {
                val key = name.lowercase()
                methods[key]?.let { return it }
                val created = PaymentMethodEntity(
                    id = clock.newId(), name = name, iconKey = "other",
                    sortOrder = (methods.values.maxOfOrNull { it.sortOrder } ?: 0) + 1
                )
                paymentMethodDao.insert(created)
                methods[key] = created
                methodsCreated++
                return created
            }

            for (row in parsed) {
                if (row.id != null && !existingTxIds.add(row.id)) {
                    skipped++
                    continue
                }
                val wallet = resolveWallet(row.walletName)
                val toWallet = row.toWalletName?.let { resolveWallet(it) }
                val category = if (row.categoryPath.isNotEmpty()) {
                    resolveCategory(row.categoryPath, if (row.type == TransactionType.INCOME) "INCOME" else "EXPENSE")
                } else null
                val method = row.paymentMethodName?.let { resolvePaymentMethod(it) }
                val occurredAt = MontraDates.epochMillis(row.dateEpochDay, row.hour, row.minute, clock.zone())
                val tx = TransactionEntity(
                    id = row.id ?: clock.newId(), type = row.type.name, amount = row.amount,
                    description = row.description, categoryId = category?.id, walletId = wallet.id,
                    toWalletId = toWallet?.id, paymentMethodId = method?.id, occurredAt = occurredAt,
                    dateEpochDay = row.dateEpochDay, notes = row.notes, createdAt = now, updatedAt = now
                )
                transactionDao.insert(tx)
                existingTxIds += tx.id
                imported++
            }
            CsvImportReport(parsed.size, imported, skipped, walletsCreated, categoriesCreated, methodsCreated)
        }
    }

    private suspend fun parseCsvRow(row: List<String>, line: Int, column: Map<String, Int>): ParsedCsvRow {
        fun cell(name: String): String = column[name]?.let { row.getOrNull(it)?.trim() ?: "" } ?: ""
        val type = runCatching { TransactionType.valueOf(cell("type").uppercase()) }.getOrNull()
            ?: throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        val amountText = cell("amount").replace(" ", "")
        val negative = amountText.startsWith("-")
        val digits = amountText.removePrefix("-").removePrefix("+")
        if (digits.isEmpty() || digits.any { !it.isDigit() } || digits.length > 15) {
            throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        }
        val magnitude = digits.toLongOrNull() ?: throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        val amount = when (type) {
            TransactionType.ADJUSTMENT -> if (negative) -magnitude else magnitude
            else -> if (negative) throw DomainException(ErrorCode.INVALID_CSV, line.toString()) else magnitude
        }
        if (amount == 0L) throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        val description = cell("description")
        if (description.isBlank() || description.length > 120) throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        val date = try {
            LocalDate.parse(cell("date"), DateTimeFormatter.ISO_LOCAL_DATE)
        } catch (e: DateTimeParseException) {
            throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        }
        val timeText = cell("time").ifBlank { "09:00" }
        val time = try {
            LocalTime.parse(timeText, DateTimeFormatter.ofPattern("HH:mm"))
        } catch (e: DateTimeParseException) {
            try { LocalTime.parse(timeText) } catch (e2: Exception) { throw DomainException(ErrorCode.INVALID_CSV, line.toString()) }
        }
        val wallet = cell("wallet")
        if (wallet.isBlank() || wallet.length > 48) throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        val toWallet = cell("to_wallet").ifBlank { null }
        if (toWallet != null && toWallet.length > 48) throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        if (type == TransactionType.TRANSFER) {
            if (toWallet == null || toWallet.equals(wallet, ignoreCase = true)) throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        } else if (toWallet != null) throw DomainException(ErrorCode.INVALID_CSV, line.toString())

        val categoryPath = cell("category").split(">").map { it.trim() }.filter { it.isNotEmpty() }
        if (type == TransactionType.INCOME || type == TransactionType.EXPENSE || type == TransactionType.REFUND) {
            if (categoryPath.isEmpty() || categoryPath.size > 2 || categoryPath.any { it.length > 48 }) {
                throw DomainException(ErrorCode.INVALID_CSV, line.toString())
            }
        } else if (categoryPath.isNotEmpty()) throw DomainException(ErrorCode.INVALID_CSV, line.toString())

        val method = cell("payment_method").ifBlank { null }
        if (type != TransactionType.INCOME && type != TransactionType.EXPENSE && method != null) {
            throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        }
        if (method != null && method.length > 48) throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        val notes = cell("notes").ifBlank { null }
        if ((notes?.length ?: 0) > 500) throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        val id = cell("id").ifBlank { null }
        if (id != null && id.length > 64) throw DomainException(ErrorCode.INVALID_CSV, line.toString())
        return ParsedCsvRow(line, id, type, amount, description, date.toEpochDay(), time.hour, time.minute, categoryPath, wallet, toWallet, method, notes)
    }
}
