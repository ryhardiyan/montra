package com.montra.app.domain.logic

import com.montra.app.domain.model.DateRange
import com.montra.app.domain.model.PeriodPreset
import com.montra.app.domain.model.PeriodSelection
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object MontraDates {
    fun localDate(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    fun epochDay(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        localDate(epochMillis, zone).toEpochDay()

    fun epochMillis(
        epochDay: Long,
        hour: Int = 9,
        minute: Int = 0,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long = LocalDate.ofEpochDay(epochDay).atTime(LocalTime.of(hour, minute))
        .atZone(zone).toInstant().toEpochMilli()

    fun startOfWeek(date: LocalDate, startOfWeek: DayOfWeek): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(startOfWeek))

    fun currentRange(preset: PeriodPreset, today: LocalDate, startOfWeek: DayOfWeek): DateRange =
        when (preset) {
            PeriodPreset.TODAY -> DateRange(today.toEpochDay(), today.toEpochDay())
            PeriodPreset.THIS_WEEK -> {
                val start = startOfWeek(today, startOfWeek)
                DateRange(start.toEpochDay(), start.plusDays(6).toEpochDay())
            }
            PeriodPreset.THIS_MONTH -> {
                val start = today.withDayOfMonth(1)
                DateRange(start.toEpochDay(), YearMonth.from(today).atEndOfMonth().toEpochDay())
            }
            PeriodPreset.LAST_MONTH -> {
                val month = YearMonth.from(today.minusMonths(1))
                DateRange(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())
            }
            PeriodPreset.THIS_YEAR -> DateRange(
                today.withDayOfYear(1).toEpochDay(),
                today.withDayOfYear(today.lengthOfYear()).toEpochDay()
            )
            PeriodPreset.CUSTOM -> throw IllegalArgumentException("CUSTOM requires a range")
        }

    fun previousRange(preset: PeriodPreset, today: LocalDate, startOfWeek: DayOfWeek): DateRange =
        when (preset) {
            PeriodPreset.TODAY -> {
                val d = today.minusDays(1).toEpochDay()
                DateRange(d, d)
            }
            PeriodPreset.THIS_WEEK -> {
                val start = startOfWeek(today, startOfWeek).minusWeeks(1)
                DateRange(start.toEpochDay(), start.plusDays(6).toEpochDay())
            }
            PeriodPreset.THIS_MONTH -> {
                val month = YearMonth.from(today.minusMonths(1))
                DateRange(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())
            }
            PeriodPreset.LAST_MONTH -> {
                val month = YearMonth.from(today.minusMonths(2))
                DateRange(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())
            }
            PeriodPreset.THIS_YEAR -> {
                val year = today.year - 1
                DateRange(LocalDate.of(year, 1, 1).toEpochDay(), LocalDate.of(year, 12, 31).toEpochDay())
            }
            PeriodPreset.CUSTOM -> throw IllegalArgumentException("CUSTOM requires a range")
        }

    fun resolveRange(selection: PeriodSelection, today: LocalDate, startOfWeek: DayOfWeek): DateRange =
        if (selection.preset == PeriodPreset.CUSTOM) {
            selection.custom ?: currentRange(PeriodPreset.THIS_MONTH, today, startOfWeek)
        } else currentRange(selection.preset, today, startOfWeek)

    fun previousForRange(selection: PeriodSelection, today: LocalDate, startOfWeek: DayOfWeek): DateRange {
        val current = resolveRange(selection, today, startOfWeek)
        if (selection.preset == PeriodPreset.CUSTOM) {
            val length = current.dayCount
            return DateRange(current.startEpochDay - length, current.startEpochDay - 1)
        }
        return previousRange(selection.preset, today, startOfWeek)
    }

    /** Number of days that have actually elapsed in the range, for honest daily averages. */
    fun elapsedDays(range: DateRange, today: LocalDate): Long {
        val todayEpoch = today.toEpochDay()
        val effectiveEnd = minOf(range.endEpochDay, maxOf(range.startEpochDay, todayEpoch))
        return (effectiveEnd - range.startEpochDay + 1).coerceAtLeast(1)
    }

    fun monthRange(month: YearMonth): DateRange =
        DateRange(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())

    fun daysBetween(startInclusive: DateRange): Sequence<Long> =
        (startInclusive.startEpochDay..startInclusive.endEpochDay).asSequence()

    fun previousMonth(month: YearMonth): YearMonth = month.minusMonths(1)

    /** Inclusive count of whole days between two epoch days. */
    fun dayCountBetween(startEpochDay: Long, endEpochDay: Long): Long =
        ChronoUnit.DAYS.between(LocalDate.ofEpochDay(startEpochDay), LocalDate.ofEpochDay(endEpochDay)) + 1
}
