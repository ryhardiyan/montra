package com.montra.app.domain.logic

import com.montra.app.domain.model.Category
import com.montra.app.domain.model.DateRange
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.model.Wallet
import kotlin.math.max

data class MoneySummary(
    val income: Long = 0,
    val expenses: Long = 0,
    val net: Long = 0,
    val transactionCount: Int = 0
)

data class WalletBalance(val wallet: Wallet, val balance: Long)

data class CategorySpend(
    val categoryId: String?,
    val name: String,
    val amount: Long,
    val colorArgb: Long?
)

data class DayAmount(val epochDay: Long, val amount: Long)

data class MonthSummary(val year: Int, val month: Int, val income: Long, val expenses: Long, val net: Long)

/**
 * Single source of truth for every monetary calculation in MONTRA.
 * Wallet balances are always derived from the immutable opening balance plus the transaction ledger.
 */
object LedgerMath {

    /** Signed effect of one ledger row on one wallet. */
    fun walletEffect(transaction: Transaction, walletId: String): Long = when (transaction.type) {
        TransactionType.INCOME, TransactionType.REFUND ->
            if (transaction.walletId == walletId) transaction.amount else 0L
        TransactionType.EXPENSE ->
            if (transaction.walletId == walletId) -transaction.amount else 0L
        TransactionType.TRANSFER ->
            (if (transaction.walletId == walletId) -transaction.amount else 0L) +
                (if (transaction.toWalletId == walletId) transaction.amount else 0L)
        TransactionType.ADJUSTMENT ->
            if (transaction.walletId == walletId) transaction.amount else 0L
    }

    fun ledgerDelta(walletId: String, transactions: List<Transaction>): Long =
        transactions.sumOf { walletEffect(it, walletId) }

    fun balance(wallet: Wallet, transactions: List<Transaction>): Long =
        wallet.initialBalance + ledgerDelta(wallet.id, transactions)

    fun balances(wallets: List<Wallet>, transactions: List<Transaction>): List<WalletBalance> =
        wallets.map { WalletBalance(it, balance(it, transactions)) }

    fun totalActiveBalance(wallets: List<Wallet>, transactions: List<Transaction>): Long =
        wallets.filterNot { it.isArchived }.sumOf { balance(it, transactions) }

    fun inRange(transaction: Transaction, range: DateRange): Boolean =
        range.contains(transaction.dateEpochDay)

    /** Income and expense totals. Transfers and adjustments never count. Refunds reduce expenses. */
    fun summary(transactions: List<Transaction>, range: DateRange): MoneySummary {
        var income = 0L
        var expense = 0L
        var count = 0
        for (t in transactions) {
            if (!inRange(t, range)) continue
            count++
            when (t.type) {
                TransactionType.INCOME -> income += t.amount
                TransactionType.EXPENSE -> expense += t.amount
                TransactionType.REFUND -> expense -= t.amount
                else -> Unit
            }
        }
        val safeExpenses = max(0L, expense)
        return MoneySummary(income, safeExpenses, income - safeExpenses, count)
    }

    fun refunds(transactions: List<Transaction>, range: DateRange): Long =
        transactions.filter { it.type == TransactionType.REFUND && inRange(it, range) }.sumOf { it.amount }

    fun percentChange(current: Long, previous: Long): Double? =
        if (previous == 0L) null else (current - previous).toDouble() * 100.0 / previous.toDouble()

    fun categoryRoot(categoryId: String?, categoriesById: Map<String, Category>): Category? {
        var current = categoryId?.let { categoriesById[it] } ?: return null
        var guard = 0
        while (current.parentId != null && guard++ < 8) {
            current = categoriesById[current.parentId] ?: break
        }
        return current
    }

    fun categorySubtreeIds(rootId: String, categories: List<Category>): Set<String> {
        val result = mutableSetOf(rootId)
        var frontier = listOf(rootId)
        var guard = 0
        while (frontier.isNotEmpty() && guard++ < 8) {
            val children = categories.filter { it.parentId in frontier }
            val fresh = children.map { it.id }.filter { it !in result }
            result += fresh
            frontier = fresh
        }
        return result
    }

    /** Spending grouped by top-level category. Refunds reduce the matching category. */
    fun spendingByRootCategory(
        transactions: List<Transaction>,
        range: DateRange,
        categories: List<Category>
    ): List<CategorySpend> {
        val byId = categories.associateBy { it.id }
        val totals = mutableMapOf<String?, Long>()
        var uncategorized = 0L
        for (t in transactions) {
            if (!inRange(t, range)) continue
            if (t.type != TransactionType.EXPENSE && t.type != TransactionType.REFUND) continue
            val root = categoryRoot(t.categoryId, byId)
            val signed = if (t.type == TransactionType.EXPENSE) t.amount else -t.amount
            if (root == null) uncategorized += signed
            else totals[root.id] = (totals[root.id] ?: 0L) + signed
        }
        val list = totals.mapNotNull { (id, amount) ->
            if (amount <= 0L) return@mapNotNull null
            val category = byId[id]
            CategorySpend(id, category?.name ?: "", amount, category?.colorArgb)
        }.toMutableList()
        if (uncategorized > 0L) list += CategorySpend(null, "", uncategorized, null)
        return list.sortedByDescending { it.amount }
    }

    /** Spending per day for every day in the range (zero days included). */
    fun dailySpending(transactions: List<Transaction>, range: DateRange): List<DayAmount> {
        val totals = HashMap<Long, Long>()
        for (t in transactions) {
            if (!range.contains(t.dateEpochDay)) continue
            when (t.type) {
                TransactionType.EXPENSE -> totals[t.dateEpochDay] = (totals[t.dateEpochDay] ?: 0L) + t.amount
                TransactionType.REFUND -> totals[t.dateEpochDay] = (totals[t.dateEpochDay] ?: 0L) - t.amount
                else -> Unit
            }
        }
        return MontraDates.daysBetween(range).map { day -> DayAmount(day, max(0L, totals[day] ?: 0L)) }.toList()
    }

    /** Income/expense per month for the last [months] calendar months ending at [endMonth] (inclusive). */
    fun monthlySeries(
        transactions: List<Transaction>,
        endMonth: java.time.YearMonth,
        months: Int
    ): List<MonthSummary> {
        val count = months.coerceIn(1, 24)
        return (count - 1 downTo 0).map { offset ->
            val ym = endMonth.minusMonths(offset.toLong())
            val s = summary(transactions, MontraDates.monthRange(ym))
            MonthSummary(ym.year, ym.monthValue, s.income, s.expenses, s.net)
        }
    }

    fun largestExpense(transactions: List<Transaction>, range: DateRange): Transaction? =
        transactions.filter { it.type == TransactionType.EXPENSE && inRange(it, range) }.maxByOrNull { it.amount }

    fun smallestExpense(transactions: List<Transaction>, range: DateRange): Transaction? =
        transactions.filter { it.type == TransactionType.EXPENSE && inRange(it, range) }.minByOrNull { it.amount }

    fun mostFrequentWalletId(transactions: List<Transaction>, range: DateRange): String? {
        val counts = HashMap<String, Int>()
        for (t in transactions) {
            if (!inRange(t, range)) continue
            counts[t.walletId] = (counts[t.walletId] ?: 0) + 1
            t.toWalletId?.let { counts[it] = (counts[it] ?: 0) + 1 }
        }
        return counts.maxByOrNull { it.value }?.key
    }

    /** Total wallet movement for a period, used for the cash-flow chart check. */
    fun walletBalanceMap(wallets: List<Wallet>, transactions: List<Transaction>): Map<String, Long> =
        wallets.associate { it.id to balance(it, transactions) }
}
