package com.montra.app.domain.repository

data class BackupCounts(
    val wallets: Int = 0,
    val categories: Int = 0,
    val paymentMethods: Int = 0,
    val transactions: Int = 0,
    val attachments: Int = 0,
    val budgets: Int = 0,
    val recurring: Int = 0,
    val debts: Int = 0,
    val debtPayments: Int = 0,
    val goals: Int = 0,
    val contributions: Int = 0
) {
    val totalRecords: Int
        get() = wallets + categories + paymentMethods + transactions + attachments + budgets + recurring +
            debts + debtPayments + goals + contributions
}

data class BackupPreview(
    val schemaVersion: Int,
    val exportedAt: Long,
    val appVersion: String,
    val encrypted: Boolean,
    val counts: BackupCounts
)

data class RestoreReport(val applied: BackupCounts, val replaceAll: Boolean)
data class CsvImportReport(
    val rowsRead: Int,
    val imported: Int,
    val skippedExisting: Int,
    val walletsCreated: Int,
    val categoriesCreated: Int,
    val paymentMethodsCreated: Int
)

interface BackupRepository {
    suspend fun createPlainBackup(): String
    suspend fun createEncryptedBackup(passphrase: String): String
    /** Validates and decrypts (when needed) without mutating the database. */
    suspend fun inspectBackup(text: String, passphrase: String?): BackupPreview
    /** Applies a validated backup. [replaceAll] = true replaces all existing data; false merges by ID. */
    suspend fun restoreBackup(text: String, passphrase: String?, replaceAll: Boolean): RestoreReport
    suspend fun exportTransactionsCsv(): String
    suspend fun importTransactionsCsv(csv: String): CsvImportReport
}
