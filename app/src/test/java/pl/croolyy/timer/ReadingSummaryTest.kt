package pl.croolyy.timer

import org.junit.Assert.*
import org.junit.Test
import pl.croolyy.timer.data.*
import pl.croolyy.timer.domain.*
import java.time.*

class ReadingSummaryTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val first = Book(id = "a", title = "Pierwsza", finished = true)
    private val second = Book(id = "b", title = "Druga")
    private val today = LocalDate.parse("2026-12-23")
    private fun session(date: String, minutes: Long = 30, start: Int? = null, end: Int? = null, book: String = "a"): ReadingSession {
        val instant = LocalDateTime.parse(date).atZone(zone).toInstant().toEpochMilli()
        return ReadingSession(bookId = book, timerId = "timer-$book", startedAt = instant, endedAt = instant + minutes * 60_000, durationMs = minutes * 60_000, startPage = start, endPage = end)
    }
    private fun summary(period: SummaryPeriod, sessions: List<ReadingSession>, anchor: LocalDate = today) =
        ReadingSummary(listOf(first, second), ReadingAnalytics(sessions, zone), period, anchor, today)
    private fun range(start: String, end: String) = DateRange(LocalDate.parse(start), LocalDate.parse(end))

    @Test fun periodsFollowTheCalendarAcrossYearsQuartersAndLeapFebruary() {
        assertEquals(range("2026-12-28", "2027-01-03"), SummaryPeriod.WEEK.range(LocalDate.parse("2027-01-01")))
        assertEquals(range("2024-02-01", "2024-02-29"), SummaryPeriod.MONTH.range(LocalDate.parse("2024-02-29")))
        assertEquals(range("2026-10-01", "2026-12-31"), SummaryPeriod.QUARTER.range(today))
        assertEquals(range("2026-01-01", "2026-12-31"), SummaryPeriod.YEAR.range(today))
        assertEquals(LocalDate.parse("2026-02-01"), SummaryPeriod.MONTH.shift(LocalDate.parse("2026-03-31"), -1))
        assertEquals(LocalDate.parse("2025-10-01"), SummaryPeriod.QUARTER.shift(LocalDate.parse("2026-01-15"), -1))
    }
    @Test fun bucketsAlwaysAddUpToThePeriodTotal() {
        val sessions = (0..500).map { session("${today.minusDays(it.toLong())}T${"%02d".format(it % 24)}:15", 5L + it % 50) }
        val sizes = mapOf(SummaryPeriod.DAY to 24, SummaryPeriod.WEEK to 7, SummaryPeriod.MONTH to 31, SummaryPeriod.QUARTER to 14, SummaryPeriod.YEAR to 12, SummaryPeriod.ALL to 17)
        SummaryPeriod.entries.forEach { period ->
            val result = summary(period, sessions)
            assertEquals(period.name, sizes[period], result.buckets.size)
            assertEquals(period.name, result.totalMs, result.buckets.sumOf { it.durationMs })
            assertEquals(period.name, result.totalMs, result.dayParts.values.sum())
            assertEquals(period.name, result.totalMs, result.weekdays.values.sum())
            assertEquals(result.range.start, result.buckets.first().range.start)
            assertEquals(result.range.end, result.buckets.last().range.end)
        }
        assertEquals(sessions.sumOf { it.durationMs }, summary(SummaryPeriod.ALL, sessions).totalMs)
    }
    @Test fun runningPeriodIsComparedWithTheSameStageAndIgnoresFutureDays() {
        val result = summary(SummaryPeriod.MONTH, listOf(
            session("2026-11-10T10:00", 60), session("2026-11-23T23:30", 40), session("2026-11-24T10:00", 500),
            session("2026-12-01T10:00", 100), session("2026-12-23T10:00", 130),
        ))
        assertTrue(result.inProgress); assertFalse(result.hasLater); assertTrue(result.hasEarlier)
        assertEquals(100 * 60_000L, result.previousTotalMs)
        assertEquals(23, result.elapsedDays)
        assertEquals(10 * 60_000L, result.averagePerDayMs)
        assertEquals(115 * 60_000L, result.averagePerActiveDayMs)
        val november = summary(SummaryPeriod.MONTH, result.analytics.sessions, LocalDate.parse("2026-11-15"))
        assertFalse(november.inProgress); assertEquals(30, november.elapsedDays); assertTrue(november.hasLater)
    }
    @Test fun booksAreRankedAndFinishedOnlyInThePeriodOfTheirLastSession() {
        val sessions = listOf(session("2026-11-05T10:00", 10, 0, 10), session("2026-12-02T10:00", 30, 10, 40),
            session("2026-12-03T20:00", 90, null, 50, "b"))
        val december = summary(SummaryPeriod.MONTH, sessions)
        assertEquals(listOf("b", "a"), december.bookShares.map { it.book.id })
        assertEquals(.75f, december.bookShares.first().share, .001f)
        assertNull(december.bookShares.first().pages); assertEquals(30, december.bookShares.last().pages)
        assertEquals(1, december.sessionsWithPages)
        assertEquals(listOf(first), december.finishedBooks)
        assertTrue(summary(SummaryPeriod.MONTH, sessions, LocalDate.parse("2026-11-05")).finishedBooks.isEmpty())
        assertEquals(LocalDate.parse("2026-12-03"), december.bestDay!!.date)
    }
    @Test fun emptyHistoryAndClockSetBackAreSafe() {
        SummaryPeriod.entries.forEach { period ->
            val empty = summary(period, emptyList())
            assertEquals(0L, empty.totalMs); assertNull(empty.averagePerDayMs); assertNull(empty.bestDay)
            assertFalse(empty.hasEarlier); assertTrue(empty.buckets.isNotEmpty())
        }
        val future = summary(SummaryPeriod.ALL, listOf(session("2027-02-01T10:00", 20)))
        assertEquals(future.totalMs, future.buckets.sumOf { it.durationMs })
        assertEquals(20 * 60_000L, future.totalMs)
    }
}
