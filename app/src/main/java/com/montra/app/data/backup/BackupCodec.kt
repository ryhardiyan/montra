package com.montra.app.data.backup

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
import com.montra.app.domain.model.DomainException
import com.montra.app.domain.model.ErrorCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class BackupData(
    val wallets: List<WalletEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val paymentMethods: List<PaymentMethodEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val recurring: List<RecurringTransactionEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val contributions: List<SavingsContributionEntity> = emptyList()
) {
    fun counts(): com.montra.app.domain.repository.BackupCounts = com.montra.app.domain.repository.BackupCounts(
        wallets.size, categories.size, paymentMethods.size, transactions.size, attachments.size, budgets.size,
        recurring.size, debts.size, debtPayments.size, goals.size, contributions.size
    )
}

@Serializable
data class BackupFile(
    val format: String = BackupCodec.FORMAT_PLAIN,
    val schemaVersion: Int = BackupCodec.SCHEMA_VERSION,
    val exportedAt: Long,
    val appVersion: String,
    val checksum: String,
    val data: BackupData
)

@Serializable
data class EncryptedBackupFile(
    val format: String = BackupCodec.FORMAT_ENCRYPTED,
    val version: Int = BackupCodec.SCHEMA_VERSION,
    val kdf: String = BackupCrypto.KDF,
    val iterations: Int = BackupCrypto.DEFAULT_ITERATIONS,
    val salt: String,
    val iv: String,
    val ciphertext: String
)

object BackupCrypto {
    const val KDF = "PBKDF2WithHmacSHA256"
    const val DEFAULT_ITERATIONS = 100_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256

    data class EncryptedParts(val salt: ByteArray, val iv: ByteArray, val ciphertext: ByteArray, val iterations: Int)

    fun encrypt(plain: ByteArray, passphrase: CharArray, iterations: Int = DEFAULT_ITERATIONS): EncryptedParts {
        require(passphrase.isNotEmpty()) { "passphrase required" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt, iterations), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain)
        return EncryptedParts(salt, iv, encrypted, iterations)
    }

    fun decrypt(parts: EncryptedParts, passphrase: CharArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, parts.salt, parts.iterations), GCMParameterSpec(128, parts.iv))
        return cipher.doFinal(parts.ciphertext)
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance(KDF)
        val key = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(key, "AES")
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    fun unb64(text: String): ByteArray = Base64.getDecoder().decode(text)
}

object BackupCodec {
    const val FORMAT_PLAIN = "montra-backup"
    const val FORMAT_ENCRYPTED = "montra-encrypted-backup"
    const val SCHEMA_VERSION = 1

    private val wireJson = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val prettyJson = Json { encodeDefaults = true; ignoreUnknownKeys = true; prettyPrint = true }

    fun encode(data: BackupData, exportedAt: Long, appVersion: String): String {
        val canonical = wireJson.encodeToString(data)
        val checksum = BackupCrypto.sha256Hex(canonical.toByteArray(StandardCharsets.UTF_8))
        val file = BackupFile(exportedAt = exportedAt, appVersion = appVersion, checksum = checksum, data = data)
        return prettyJson.encodeToString(file)
    }

    fun encryptBackup(plainBackupJson: String, passphrase: CharArray): String {
        val parts = BackupCrypto.encrypt(plainBackupJson.toByteArray(StandardCharsets.UTF_8), passphrase)
        val file = EncryptedBackupFile(
            iterations = parts.iterations, salt = BackupCrypto.b64(parts.salt),
            iv = BackupCrypto.b64(parts.iv), ciphertext = BackupCrypto.b64(parts.ciphertext)
        )
        return prettyJson.encodeToString(file)
    }

    fun decode(text: String): BackupFile {
        val file = try {
            wireJson.decodeFromString<BackupFile>(text)
        } catch (e: Exception) {
            throw DomainException(ErrorCode.INVALID_BACKUP, "parse")
        }
        if (file.format != FORMAT_PLAIN) throw DomainException(ErrorCode.INVALID_BACKUP, "format")
        if (file.schemaVersion > SCHEMA_VERSION) throw DomainException(ErrorCode.INCOMPATIBLE_BACKUP, file.schemaVersion.toString())
        if (file.schemaVersion < 1) throw DomainException(ErrorCode.INCOMPATIBLE_BACKUP, file.schemaVersion.toString())
        val canonical = wireJson.encodeToString(file.data)
        val checksum = BackupCrypto.sha256Hex(canonical.toByteArray(StandardCharsets.UTF_8))
        if (!checksum.equals(file.checksum, ignoreCase = true)) throw DomainException(ErrorCode.INVALID_BACKUP, "checksum")
        val problems = BackupValidator.validate(file.data)
        if (problems.isNotEmpty()) throw DomainException(ErrorCode.INVALID_BACKUP, problems.first())
        return file
    }

    /** Detects encrypted vs plain, validates version and integrity, and returns the verified payload. */
    fun decodeAny(text: String, passphrase: CharArray?): Pair<BackupFile, Boolean> {
        val trimmed = text.trim()
        val obj = try {
            wireJson.parseToJsonElement(trimmed).jsonObject
        } catch (e: Exception) {
            throw DomainException(ErrorCode.INVALID_BACKUP, "json")
        }
        val format = obj["format"]?.jsonPrimitive?.contentOrNull
        return when (format) {
            FORMAT_PLAIN -> decode(trimmed) to false
            FORMAT_ENCRYPTED -> {
                val enc = try {
                    wireJson.decodeFromString<EncryptedBackupFile>(trimmed)
                } catch (e: Exception) {
                    throw DomainException(ErrorCode.INVALID_BACKUP, "encrypted")
                }
                if (enc.version > SCHEMA_VERSION) throw DomainException(ErrorCode.INCOMPATIBLE_BACKUP, enc.version.toString())
                if (enc.version < 1) throw DomainException(ErrorCode.INCOMPATIBLE_BACKUP, enc.version.toString())
                if (enc.kdf != BackupCrypto.KDF || enc.iterations !in 10_000..2_000_000) {
                    throw DomainException(ErrorCode.INVALID_BACKUP, "kdf")
                }
                if (passphrase == null || passphrase.isEmpty()) throw DomainException(ErrorCode.BACKUP_PASSWORD_REQUIRED)
                val parts = try {
                    BackupCrypto.EncryptedParts(
                        BackupCrypto.unb64(enc.salt), BackupCrypto.unb64(enc.iv),
                        BackupCrypto.unb64(enc.ciphertext), enc.iterations
                    )
                } catch (e: Exception) {
                    throw DomainException(ErrorCode.INVALID_BACKUP, "encoding")
                }
                if (parts.salt.size != 16 || parts.iv.size != 12) throw DomainException(ErrorCode.INVALID_BACKUP, "nonce")
                val plain = try {
                    BackupCrypto.decrypt(parts, passphrase)
                } catch (e: Exception) {
                    throw DomainException(ErrorCode.BACKUP_WRONG_PASSWORD)
                }
                val decrypted = String(plain, StandardCharsets.UTF_8)
                decode(decrypted) to true
            }
            else -> throw DomainException(ErrorCode.INVALID_BACKUP, "format")
        }
    }
}

object BackupValidator {
    private val txTypes = setOf("INCOME", "EXPENSE", "TRANSFER", "REFUND", "ADJUSTMENT")
    private val walletTypes = setOf("CASH", "BANK", "EWALLET", "SAVINGS", "OTHER")
    private val categoryTypes = setOf("EXPENSE", "INCOME")
    private val periodTypes = setOf("WEEKLY", "MONTHLY", "CUSTOM")
    private val frequencies = setOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY")
    private val debtTypes = setOf("PAYABLE", "RECEIVABLE")
    private val contributionTypes = setOf("CONTRIBUTION", "WITHDRAWAL")

    fun validate(data: BackupData): List<String> {
        val errors = mutableListOf<String>()
        fun unique(label: String, ids: List<String>) {
            if (ids.any { it.isBlank() }) errors += "$label: blank id"
            if (ids.size != ids.toSet().size) errors += "$label: duplicate id"
        }
        unique("wallets", data.wallets.map { it.id })
        unique("categories", data.categories.map { it.id })
        unique("paymentMethods", data.paymentMethods.map { it.id })
        unique("transactions", data.transactions.map { it.id })
        unique("attachments", data.attachments.map { it.id })
        unique("budgets", data.budgets.map { it.id })
        unique("recurring", data.recurring.map { it.id })
        unique("debts", data.debts.map { it.id })
        unique("debtPayments", data.debtPayments.map { it.id })
        unique("goals", data.goals.map { it.id })
        unique("contributions", data.contributions.map { it.id })

        val walletIds = data.wallets.map { it.id }.toSet()
        val categories = data.categories.associateBy { it.id }
        val categoryIds = categories.keys
        val pmIds = data.paymentMethods.map { it.id }.toSet()
        val txIds = data.transactions.map { it.id }.toSet()
        val recurringIds = data.recurring.map { it.id }.toSet()
        val debtIds = data.debts.map { it.id }.toSet()
        val goalIds = data.goals.map { it.id }.toSet()

        data.wallets.forEach {
            if (it.type !in walletTypes) errors += "wallet ${it.id}: type"
            if (it.initialBalance < 0) errors += "wallet ${it.id}: balance"
            if (it.name.isBlank()) errors += "wallet ${it.id}: name"
        }
        data.categories.forEach {
            if (it.type !in categoryTypes) errors += "category ${it.id}: type"
            if (it.parentId != null && it.parentId !in categoryIds) errors += "category ${it.id}: parent"
            if (it.parentId == it.id) errors += "category ${it.id}: self parent"
            if (it.name.isBlank()) errors += "category ${it.id}: name"
        }
        data.budgets.forEach {
            if (it.amount <= 0) errors += "budget ${it.id}: amount"
            if (it.periodType !in periodTypes) errors += "budget ${it.id}: period"
            if (it.categoryId != null && it.categoryId !in categoryIds) errors += "budget ${it.id}: category"
            if (it.periodType == "CUSTOM" && (it.endDateEpochDay == null || it.endDateEpochDay < it.startDateEpochDay)) {
                errors += "budget ${it.id}: range"
            }
        }
        data.recurring.forEach {
            if (it.type !in txTypes || it.type == "ADJUSTMENT") errors += "recurring ${it.id}: type"
            if (it.amount <= 0) errors += "recurring ${it.id}: amount"
            if (it.walletId !in walletIds) errors += "recurring ${it.id}: wallet"
            if (it.toWalletId != null && it.toWalletId !in walletIds) errors += "recurring ${it.id}: target wallet"
            if (it.categoryId != null && it.categoryId !in categoryIds) errors += "recurring ${it.id}: category"
            if (it.paymentMethodId != null && it.paymentMethodId !in pmIds) errors += "recurring ${it.id}: payment method"
            if (it.frequency !in frequencies) errors += "recurring ${it.id}: frequency"
            if (it.interval !in 1..999) errors += "recurring ${it.id}: interval"
            if (it.endDateEpochDay != null && it.endDateEpochDay < it.startDateEpochDay) errors += "recurring ${it.id}: range"
        }
        data.transactions.forEach { t ->
            if (t.type !in txTypes) errors += "transaction ${t.id}: type"
            if (t.walletId !in walletIds) errors += "transaction ${t.id}: wallet"
            if (t.toWalletId != null && t.toWalletId !in walletIds) errors += "transaction ${t.id}: target wallet"
            if (t.categoryId != null && t.categoryId !in categoryIds) errors += "transaction ${t.id}: category"
            if (t.paymentMethodId != null && t.paymentMethodId !in pmIds) errors += "transaction ${t.id}: payment method"
            if (t.recurringId != null && t.recurringId !in recurringIds) errors += "transaction ${t.id}: recurring"
            if (t.debtId != null && t.debtId !in debtIds) errors += "transaction ${t.id}: debt"
            if (t.goalId != null && t.goalId !in goalIds) errors += "transaction ${t.id}: goal"
            if (t.description.isBlank()) errors += "transaction ${t.id}: description"
            when (t.type) {
                "ADJUSTMENT" -> if (t.amount == 0L) errors += "transaction ${t.id}: amount"
                else -> if (t.amount <= 0L) errors += "transaction ${t.id}: amount"
            }
            if (t.type == "TRANSFER" && (t.toWalletId == null || t.toWalletId == t.walletId)) {
                errors += "transaction ${t.id}: transfer target"
            }
        }
        data.attachments.forEach { if (it.transactionId !in txIds) errors += "attachment ${it.id}: transaction" }
        data.debts.forEach {
            if (it.type !in debtTypes) errors += "debt ${it.id}: type"
            if (it.principalAmount <= 0) errors += "debt ${it.id}: amount"
            if (it.walletId !in walletIds) errors += "debt ${it.id}: wallet"
        }
        data.debtPayments.forEach {
            if (it.debtId !in debtIds) errors += "debtPayment ${it.id}: debt"
            if (it.walletId !in walletIds) errors += "debtPayment ${it.id}: wallet"
            if (it.amount <= 0) errors += "debtPayment ${it.id}: amount"
        }
        data.goals.forEach {
            if (it.targetAmount <= 0) errors += "goal ${it.id}: target"
            if (it.walletId !in walletIds) errors += "goal ${it.id}: wallet"
        }
        data.contributions.forEach {
            if (it.goalId !in goalIds) errors += "contribution ${it.id}: goal"
            if (it.walletId !in walletIds) errors += "contribution ${it.id}: wallet"
            if (it.transactionId !in txIds) errors += "contribution ${it.id}: transaction"
            if (it.type !in contributionTypes) errors += "contribution ${it.id}: type"
            if (it.amount <= 0) errors += "contribution ${it.id}: amount"
        }
        return errors
    }
}
