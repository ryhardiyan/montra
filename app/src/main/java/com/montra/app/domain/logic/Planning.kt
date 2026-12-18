package com.montra.app.domain.logic

import com.montra.app.domain.model.Budget
import com.montra.app.domain.model.BudgetPeriodType
import com.montra.app.domain.model.Category
import com.montra.app.domain.model.ContributionType
import com.montra.app.domain.model.DebtPayment
import com.montra.app.domain.model.DateRange
import com.montra.app.domain.model.RecurrenceFrequency
import com.montra.app.domain.model.SavingsContribution
import com.montra.app.domain.model.Transaction
import com.montra.app.domain.model.TransactionType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max

data class BudgetPeriod(
    val index: Int,
    val range: DateRange,
    val isUpcoming: Boolean,
    val isFinished: Boolean
)

enum class BudgetStatus { UPCOMING, ON_TRACK, WARNING, OVER }

data class BudgetProgress(
    val budget: Budget,
    val period: BudgetPeriod,
    val spending: Long,
    val remaining: Long,
    val progress: Float,
    val status: BudgetStatus
)

data class BudgetHistoryEntry(val period: BudgetPeriod, val spending: Long, val remaining: Long, val progress: Float)

object BudgetCalculator {
    fun normalizeStart(startEpochDay: Long, type: BudgetPeriodType, startOfWeek: DayOfWeek): Long {
        val date = LocalDate.ofEpochDay(startEpochDay)
        return when (type) {
            BudgetPeriodType.WEEKLY -> MontraDates.startOfWeek(date, startOfWeek).toEpochDay()
            BudgetPeriodType.MONTHLY -> date.withDayOfMonth(1).toEpochDay()
            BudgetPeriodType.CUSTOM -> startEpochDay
        }
    }

    fun indexFor(budget: Budget, epochDay: Long): Int {
        if (budget.periodType == BudgetPeriodType.CUSTOM) return 0
        if (epochDay < budget.startDateEpochDay) return 0
        val start = LocalDate.ofEpochDay(budget.startDateEpochDay)
        val date = LocalDate.ofEpochDay(epochDay)
        val raw = when (budget.periodType) {
            BudgetPeriodType.WEEKLY -> ChronoUnit.DAYS.between(start, date) / 7
            BudgetPeriodType.MONTHLY -> ChronoUnit.MONTHS.between(start.withDayOfMonth(1), date.withDayOfMonth(1))
            BudgetPeriodType.CUSTOM -> 0
        }
        return raw.coerceIn(0, 100_000).toInt()
    }

    fun periodAt(budget: Budget, index: Int): DateRange {
        val start = LocalDate.ofEpochDay(budget.startDateEpochDay)
        return when (budget.periodType) {
            BudgetPeriodType.WEEKLY -> {
                val s = start.plusDays(7L * index)
                DateRange(s.toEpochDay(), s.plusDays(6).toEpochDay())
            }
            BudgetPeriodType.MONTHLY -> {
                val s = start.plusMonths(index.toLong())
                val e = s.plusMonths(1).minusDays(1)
                DateRange(s.toEpochDay(), e.toEpochDay())
            }
            BudgetPeriodType.CUSTOM -> DateRange(
                budget.startDateEpochDay,
                (budget.endDateEpochDay ?: budget.startDateEpochDay).coerceAtLeast(budget.startDateEpochDay)
            )
        }
    }

    fun currentPeriod(budget: Budget, todayEpochDay: Long): BudgetPeriod {
        if (budget.periodType == BudgetPeriodType.CUSTOM) {
            val range = periodAt(budget, 0)
            return BudgetPeriod(
                index = 0,
                range = range,
                isUpcoming = todayEpochDay < range.startEpochDay,
                isFinished = todayEpochDay > range.endEpochDay
            )
        }
        val index = indexFor(budget, todayEpochDay)
        return BudgetPeriod(
            index = index,
            range = periodAt(budget, index),
            isUpcoming = todayEpochDay < budget.startDateEpochDay,
            isFinished = false
        )
    }

    fun spendingFor(budget: Budget, range: DateRange, transactions: List<Transaction>, categories: List<Category>): Long {
        val subtree = budget.categoryId?.let { LedgerMath.categorySubtreeIds(it, categories) }
        var total = 0L
        for (t in transactions) {
            if (!range.contains(t.dateEpochDay)) continue
            if (t.type != TransactionType.EXPENSE && t.type != TransactionType.REFUND) continue
            if (subtree != null && t.categoryId !in subtree) continue
            total += if (t.type == TransactionType.EXPENSE) t.amount else -t.amount
        }
        return max(0L, total)
    }

    fun progress(
        budget: Budget,
        todayEpochDay: Long,
        transactions: List<Transaction>,
        categories: List<Category>
    ): BudgetProgress {
        val period = currentPeriod(budget, todayEpochDay)
        val spending = spendingFor(budget, period.range, transactions, categories)
        val remaining = budget.amount - spending
        val progress = if (budget.amount > 0) spending.toFloat() / budget.amount.toFloat() else 0f
        val status = when {
            period.isUpcoming -> BudgetStatus.UPCOMING
            spending > budget.amount -> BudgetStatus.OVER
            progress >= 0.8f -> BudgetStatus.WARNING
            else -> BudgetStatus.ON_TRACK
        }
        return BudgetProgress(budget, period, spending, remaining, progress, status)
    }

    /** Completed periods before the current one, newest first. Empty for running custom periods. */
    fun history(
        budget: Budget,
        todayEpochDay: Long,
        transactions: List<Transaction>,
        categories: List<Category>,
        limit: Int = 6
    ): List<BudgetHistoryEntry> {
        val current = currentPeriod(budget, todayEpochDay)
        val periods = mutableListOf<BudgetPeriod>()
        if (budget.periodType == BudgetPeriodType.CUSTOM) {
            if (current.isFinished) periods += current.copy(index = 0)
        } else {
            if (current.index > 0) {
                val from = max(0, current.index - limit)
                for (i in current.index - 1 downTo from) {
                    periods += BudgetPeriod(i, periodAt(budget, i), isUpcoming = false, isFinished = true)
                }
            }
        }
        return periods.map { p ->
            val spending = spendingFor(budget, p.range, transactions, categories)
            BudgetHistoryEntry(p, spending, budget.amount - spending, if (budget.amount > 0) spending.toFloat() / budget.amount else 0f)
        }
    }

    fun statusFor(spending: Long, budget: Budget): BudgetStatus = when {
        spending > budget.amount -> BudgetStatus.OVER
        budget.amount > 0 && spending.toFloat() / budget.amount >= 0.8f -> BudgetStatus.WARNING
        else -> BudgetStatus.ON_TRACK
    }
}

object RecurrenceCalculator {
    fun occurrenceDate(startEpochDay: Long, frequency: RecurrenceFrequency, interval: Int, index: Int): Long {
        val safeInterval = interval.coerceAtLeast(1).toLong()
        val safeIndex = index.coerceAtLeast(0).toLong()
        val start = LocalDate.ofEpochDay(startEpochDay)
        val date = when (frequency) {
            RecurrenceFrequency.DAILY -> start.plusDays(safeInterval * safeIndex)
            RecurrenceFrequency.WEEKLY -> start.plusWeeks(safeInterval * safeIndex)
            RecurrenceFrequency.MONTHLY -> start.plusMonths(safeInterval * safeIndex)
            RecurrenceFrequency.YEARLY -> start.plusYears(safeInterval * safeIndex)
        }
        return date.toEpochDay()
    }

    /** Slot after posting [currentIndex]. Keeps the anchor day (31 Jan -> 28 Feb -> 31 Mar). */
    fun nextSlot(
        startEpochDay: Long,
        frequency: RecurrenceFrequency,
        interval: Int,
        endEpochDay: Long?,
        currentIndex: Int
    ): Pair<Int, Long?> {
        val nextIndex = currentIndex + 1
        val date = occurrenceDate(startEpochDay, frequency, interval, nextIndex)
        return if (endEpochDay != null && date > endEpochDay) nextIndex to null else nextIndex to date
    }

    /** The due epoch day at or after [fromIndex] that is <= [throughEpochDay], or null. */
    fun nextDueAtOrBefore(
        startEpochDay: Long,
        frequency: RecurrenceFrequency,
        interval: Int,
        fromIndex: Int,
        throughEpochDay: Long
    ): Long? {
        val date = occurrenceDate(startEpochDay, frequency, interval, fromIndex)
        return if (date <= throughEpochDay) date else null
    }
}

object DebtMath {
    fun paid(payments: List<DebtPayment>): Long = payments.sumOf { it.amount }
    fun outstanding(principal: Long, payments: List<DebtPayment>): Long = max(0L, principal - paid(payments))
    fun outstanding(principal: Long, payments: List<DebtPayment>, debtId: String): Long =
        max(0L, principal - payments.filter { it.debtId == debtId }.sumOf { it.amount })
}

object GoalMath {
    fun current(contributions: List<SavingsContribution>): Long =
        max(0L, contributions.sumOf {
            if (it.type == ContributionType.CONTRIBUTION) it.amount else -it.amount
        })

    fun current(contributions: List<SavingsContribution>, goalId: String): Long =
        current(contributions.filter { it.goalId == goalId })

    fun progress(current: Long, target: Long): Float =
        if (target <= 0L) 0f else (current.toDouble() / target.toDouble()).toFloat().coerceIn(0f, 1f)

    fun percent(current: Long, target: Long): Int =
        if (target <= 0L) 0 else ((current.toDouble() / target.toDouble()) * 100.0).toInt().coerceAtLeast(0)
}
