package pl.croolyy.timer.domain

import pl.croolyy.timer.data.Book
import pl.croolyy.timer.data.ReadingSession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Calendar periods; weeks start on Monday. ALL spans from the first session until today. */
enum class SummaryPeriod {
    DAY, WEEK, MONTH, QUARTER, YEAR, ALL;

    fun start(date: LocalDate): LocalDate = when (this) {
        DAY, ALL -> date
        WEEK -> date.minusDays(date.dayOfWeek.value - 1L)
        MONTH -> date.withDayOfMonth(1)
        QUARTER -> LocalDate.of(date.year, (date.monthValue - 1) / 3 * 3 + 1, 1)
        YEAR -> date.withDayOfYear(1)
    }
    fun shift(date: LocalDate, delta: Long): LocalDate = start(date).let {
        when (this) {
            DAY -> it.plusDays(delta)
            WEEK -> it.plusWeeks(delta)
            MONTH -> it.plusMonths(delta)
            QUARTER -> it.plusMonths(3 * delta)
            YEAR -> it.plusYears(delta)
            ALL -> it
        }
    }
    fun range(date: LocalDate): DateRange = DateRange(start(date), if (this == ALL) date else shift(date, 1).minusDays(1))
}

data class DateRange(val start: LocalDate, val end: LocalDate) {
    val days: Int get() = (ChronoUnit.DAYS.between(start, end) + 1).toInt()
    operator fun contains(date: LocalDate) = date in start..end
}

/** One bar. [hour] is set only for the hourly buckets of a single day. */
data class SummaryBucket(val range: DateRange, val hour: Int?, val durationMs: Long, val sessions: Int)
data class BookShare(val book: Book, val durationMs: Long, val sessions: Int, val pages: Int?, val share: Float)
enum class DayPart(val hours: IntRange) { MORNING(5..11), AFTERNOON(12..17), EVENING(18..23), NIGHT(0..4) }

/**
 * Derived entirely from stored sessions, so summaries need no database or backup format change.
 * As in [ReadingAnalytics], a session belongs to its local starting date and hour.
 */
class ReadingSummary(
    books: List<Book>, private val all: ReadingAnalytics, val period: SummaryPeriod, anchor: LocalDate, val today: LocalDate,
) {
    private val zone: ZoneId = all.zone
    private val firstDate = all.byDate.keys.minOrNull()
    val range: DateRange = if (period == SummaryPeriod.ALL)
        DateRange(minOf(firstDate ?: today, today), maxOf(all.byDate.keys.maxOrNull() ?: today, today)) else period.range(anchor)
    val inProgress = today in range
    val hasEarlier = period != SummaryPeriod.ALL && firstDate != null && firstDate < range.start
    val hasLater = period != SummaryPeriod.ALL && range.end < today

    private fun analytics(within: DateRange) = ReadingAnalytics(all.byDate.filterKeys { it in within }.values.flatten(), zone)
    val analytics = analytics(range)
    val totalMs get() = analytics.totalMs
    val activeDays get() = analytics.daysWithSessions
    /** Future days of a running period do not lower the averages. */
    val elapsedDays: Int = if (inProgress) DateRange(range.start, today).days else range.days
    val averagePerActiveDayMs: Long? = if (activeDays == 0) null else totalMs / activeDays
    val averagePerDayMs: Long? = if (activeDays == 0) null else totalMs / elapsedDays
    val bestDay: ReadingDay? = analytics.byDate.keys.sorted().map(analytics::day).maxByOrNull { it.durationMs }
    val longestSession: ReadingSession? = analytics.sessions.maxByOrNull { it.durationMs }
    val sessionsWithPages = analytics.sessions.count { it.pages != null }

    /** A running period is compared with the same number of days of the previous one. */
    val previousTotalMs: Long? = if (period == SummaryPeriod.ALL) null else {
        val previous = period.range(period.shift(anchor, -1))
        val end = if (inProgress) minOf(previous.end, previous.start.plusDays(elapsedDays - 1L)) else previous.end
        analytics(DateRange(previous.start, end)).totalMs
    }

    val bookShares: List<BookShare> = analytics.sessions.groupBy { it.bookId }.mapNotNull { (id, sessions) ->
        val book = books.find { it.id == id } ?: return@mapNotNull null
        val time = sessions.sumOf { it.durationMs }
        BookShare(book, time, sessions.size, sessions.mapNotNull { it.pages }.takeIf { it.isNotEmpty() }?.sum(),
            if (totalMs == 0L) 0f else time.toFloat() / totalMs)
    }.sortedWith(compareByDescending<BookShare> { it.durationMs }.thenBy { it.book.title })

    /** The library stores no completion date; the last session of a finished book is the closest known one. */
    val finishedBooks: List<Book> = books.filter { book -> book.finished }.let { finished ->
        val last = all.sessions.groupBy { it.bookId }.mapValues { entry -> date(entry.value.maxOf { it.startedAt }) }
        finished.filter { last[it.id]?.let { date -> date in range } == true }
    }

    val weekdays: Map<DayOfWeek, Long> = DayOfWeek.entries.associateWith { weekday ->
        analytics.byDate.filterKeys { it.dayOfWeek == weekday }.values.sumOf { day -> day.sumOf { it.durationMs } }
    }
    val dayParts: Map<DayPart, Long> = DayPart.entries.associateWith { part ->
        analytics.sessions.filter { hour(it) in part.hours }.sumOf { it.durationMs }
    }
    val buckets: List<SummaryBucket> = when (period) {
        SummaryPeriod.DAY -> analytics.sessions.groupBy(::hour).let { byHour ->
            (0..23).map { hour -> SummaryBucket(range, hour, byHour[hour].orEmpty().sumOf { it.durationMs }, byHour[hour].orEmpty().size) }
        }
        SummaryPeriod.WEEK, SummaryPeriod.MONTH -> split(SummaryPeriod.DAY)
        SummaryPeriod.QUARTER -> split(SummaryPeriod.WEEK)
        SummaryPeriod.YEAR -> split(SummaryPeriod.MONTH)
        SummaryPeriod.ALL -> split(bucketPeriod)
    }
    /** The period a tapped bar opens. */
    val bucketPeriod: SummaryPeriod get() = when (period) {
        SummaryPeriod.DAY, SummaryPeriod.WEEK, SummaryPeriod.MONTH -> SummaryPeriod.DAY
        SummaryPeriod.QUARTER -> SummaryPeriod.WEEK
        SummaryPeriod.YEAR -> SummaryPeriod.MONTH
        SummaryPeriod.ALL -> if (ChronoUnit.MONTHS.between(YearMonth.from(range.start), YearMonth.from(range.end)) < 24) SummaryPeriod.MONTH else SummaryPeriod.YEAR
    }

    private fun date(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    private fun hour(session: ReadingSession) = Instant.ofEpochMilli(session.startedAt).atZone(zone).hour
    /** Edge buckets are clipped to the range, so the bars always add up to the period total. */
    private fun split(by: SummaryPeriod): List<SummaryBucket> {
        val grouped = analytics.byDate.entries.groupBy({ by.start(it.key) }, { it.value })
        return generateSequence(by.start(range.start)) { by.shift(it, 1) }.takeWhile { it <= range.end }.map { start ->
            val sessions = grouped[start].orEmpty().flatten()
            val whole = by.range(start)
            SummaryBucket(DateRange(maxOf(whole.start, range.start), minOf(whole.end, range.end)), null, sessions.sumOf { it.durationMs }, sessions.size)
        }.toList()
    }
}
