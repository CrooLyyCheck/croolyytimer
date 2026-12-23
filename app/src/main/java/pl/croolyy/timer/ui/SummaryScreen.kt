package pl.croolyy.timer.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.croolyy.timer.data.*
import pl.croolyy.timer.domain.*
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.IsoFields
import kotlin.math.abs
import kotlin.math.roundToInt

private fun LocalDate.text(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, Polish))
private fun String.capital() = replaceFirstChar { it.titlecase(Polish) }
private fun rangeText(range: DateRange) = when {
    range.start == range.end -> range.start.text("d MMMM yyyy")
    range.start.year != range.end.year -> "${range.start.text("d MMMM yyyy")} – ${range.end.text("d MMMM yyyy")}"
    range.start.month != range.end.month -> "${range.start.text("d MMMM")} – ${range.end.text("d MMMM yyyy")}"
    else -> "${range.start.dayOfMonth}–${range.end.text("d MMMM yyyy")}"
}
private val SummaryPeriod.chip get() = when (this) {
    SummaryPeriod.DAY -> "Dzień"; SummaryPeriod.WEEK -> "Tydzień"; SummaryPeriod.MONTH -> "Miesiąc"
    SummaryPeriod.QUARTER -> "Kwartał"; SummaryPeriod.YEAR -> "Rok"; SummaryPeriod.ALL -> "Całość"
}
private fun periodTitle(period: SummaryPeriod, range: DateRange): String = when (period) {
    SummaryPeriod.DAY -> range.start.text("d MMMM yyyy")
    SummaryPeriod.WEEK -> rangeText(range)
    SummaryPeriod.MONTH -> range.start.text("LLLL yyyy").capital()
    SummaryPeriod.QUARTER -> "${listOf("I", "II", "III", "IV")[(range.start.monthValue - 1) / 3]} kwartał ${range.start.year}"
    SummaryPeriod.YEAR -> "Rok ${range.start.year}"
    SummaryPeriod.ALL -> "Cała historia"
}
private fun periodSubtitle(period: SummaryPeriod, range: DateRange): String = when (period) {
    SummaryPeriod.DAY -> range.start.text("EEEE").capital()
    SummaryPeriod.WEEK -> "Tydzień ${range.start.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"
    else -> rangeText(range)
}
private fun comparison(summary: ReadingSummary): String? {
    val previous = summary.previousTotalMs ?: return null
    val current = summary.totalMs
    if (previous == 0L) return if (current == 0L) null else "W okresie porównawczym nie było sesji."
    val reference = when (summary.period) {
        SummaryPeriod.DAY -> if (summary.inProgress) "cały wczorajszy dzień" else "poprzedni dzień"
        SummaryPeriod.WEEK -> "poprzedni tydzień"
        SummaryPeriod.MONTH -> "poprzedni miesiąc"
        SummaryPeriod.QUARTER -> "poprzedni kwartał"
        else -> "poprzedni rok"
    } + if (summary.inProgress && summary.period != SummaryPeriod.DAY) " do tego samego dnia" else ""
    val difference = current - previous
    if (abs(difference) < 60_000) return "Tyle samo co $reference."
    val percent = (abs(difference) * 100.0 / previous).roundToInt()
    return "${shortTime(abs(difference))} ${if (difference > 0) "więcej" else "mniej"} niż $reference ($percent%)."
}

@Composable fun SummaryScreen(state: LibraryState, coverFile: (String) -> File?, initialBookId: String? = null,
    today: LocalDate = LocalDate.now(), onBook: (String) -> Unit) {
    var period by rememberSaveable { mutableStateOf(SummaryPeriod.WEEK) }
    var anchorText by rememberSaveable { mutableStateOf(today.toString()) }
    var chosenBook by rememberSaveable(initialBookId) { mutableStateOf(initialBookId) }
    val bookId = chosenBook?.takeIf { id -> state.books.any { it.id == id } }
    val anchor = LocalDate.parse(anchorText)
    val books = remember(state.books, bookId) { state.books.filter { bookId == null || it.id == bookId } }
    val all = remember(state.sessions, bookId) { ReadingAnalytics(state.sessions.filter { bookId == null || it.bookId == bookId }) }
    val summary = remember(books, all, period, anchor, today) { ReadingSummary(books, all, period, anchor, today) }
    var selected by rememberSaveable(period, anchorText, bookId) { mutableStateOf<Int?>(null) }
    var allBooks by rememberSaveable(period, anchorText, bookId) { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().testTag("summary-list"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { SectionTitle("Podsumowania", "Twój czas z książkami w liczbach.") }
        item { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LazyRow(Modifier.testTag("summary-periods"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SummaryPeriod.entries) { option -> FilterChip(period == option, { period = option; anchorText = anchor.toString() },
                    label = { Text(option.chip) }, modifier = Modifier.testTag("summary-${option.name}")) }
            }
            if (state.books.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(bookId == null, { chosenBook = null }, label = { Text("Wszystkie książki") }) }
                items(state.books, key = { it.id }) { book -> FilterChip(bookId == book.id, { chosenBook = book.id },
                    label = { Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 190.dp)) }) }
            }
        } }
        item { SoftCard(Modifier.fillMaxWidth().testTag("summary-overview")) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (period != SummaryPeriod.ALL) IconButton({ anchorText = period.shift(anchor, -1).toString() }, enabled = summary.hasEarlier) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Poprzedni okres")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(periodTitle(period, summary.range), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
                    Text(periodSubtitle(period, summary.range), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (period != SummaryPeriod.ALL) IconButton({ anchorText = period.shift(anchor, 1).toString() }, enabled = summary.hasLater) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Następny okres")
                }
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(shortTime(summary.totalMs), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("summary-total"))
                Text("czasu z książką", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            comparison(summary)?.let { Text(it, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium) }
            if (!summary.inProgress) TextButton({ anchorText = today.toString() }, Modifier.align(Alignment.CenterHorizontally)) { Text("Wróć do bieżącego okresu") }
        } }
        if (summary.analytics.sessions.isEmpty()) item {
            EmptyState(Icons.Outlined.BarChart, "Brak sesji w tym okresie", "Wybierz inny okres lub rozpocznij kolejną sesję.")
        } else {
            item { ChartCard(summary, selected, { selected = if (selected == it) null else it }) { bucket ->
                anchorText = bucket.range.start.toString(); period = summary.bucketPeriod
            } }
            item { NumbersCard(summary, all, today) }
            item { RecordsCard(summary, books) }
            item { RhythmCard(summary) }
            item { SectionTitle("Książki", "Czas, sesje i strony w tym okresie.") }
            items(if (allBooks) summary.bookShares else summary.bookShares.take(5), key = { it.book.id }) { share ->
                BookShareRow(share, coverFile) { onBook(share.book.id) }
            }
            if (!allBooks && summary.bookShares.size > 5) item {
                TextButton({ allBooks = true }, Modifier.fillMaxWidth()) { Text("Pokaż wszystkie (${summary.bookShares.size})") }
            }
        }
        val general = if (bookId != null) 0L else state.generalSessions.filter {
            Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate() in summary.range
        }.sumOf { it.durationMs }
        if (general > 0) item { Text("Zwykły stoper w tym okresie: ${shortTime(general)}. Nie wlicza się do czasu czytania.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

private fun bucketTitle(bucket: SummaryBucket, period: SummaryPeriod) = when {
    bucket.hour != null -> "Start %02d:00–%02d:59".format(bucket.hour, bucket.hour)
    period == SummaryPeriod.MONTH -> bucket.range.start.text("LLLL yyyy").capital()
    period == SummaryPeriod.YEAR -> bucket.range.start.year.toString()
    else -> rangeText(bucket.range)
}
private fun axisLabel(summary: ReadingSummary, index: Int): String {
    val bucket = summary.buckets[index]; val date = bucket.range.start; val last = summary.buckets.lastIndex
    return when (summary.period) {
        SummaryPeriod.DAY -> if (index % 6 == 0) "$index:00" else ""
        SummaryPeriod.WEEK -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, Polish).removeSuffix(".")
        SummaryPeriod.MONTH -> if (index % 7 == 0) date.dayOfMonth.toString() else ""
        SummaryPeriod.QUARTER -> if (index == 0 || summary.buckets[index - 1].range.start.month != date.month) date.text("LLL").removeSuffix(".") else ""
        SummaryPeriod.YEAR -> date.monthValue.toString()
        SummaryPeriod.ALL -> when {
            summary.bucketPeriod == SummaryPeriod.YEAR -> if (last < 8 || index % (last / 6 + 1) == 0) date.year.toString() else ""
            last < 6 || index % (last / 5 + 1) == 0 -> date.text("LL.yy")
            else -> ""
        }
    }
}

@Composable private fun ChartCard(summary: ReadingSummary, selected: Int?, onSelect: (Int) -> Unit, onOpen: (SummaryBucket) -> Unit) {
    val highest = summary.buckets.maxOf { it.durationMs }
    val primary = MaterialTheme.colorScheme.primary
    SoftCard(Modifier.fillMaxWidth().testTag("summary-chart")) {
        Text(when (summary.bucketPeriod.takeIf { summary.period != SummaryPeriod.DAY }) {
            null -> "Według godziny rozpoczęcia"; SummaryPeriod.DAY -> "Dzień po dniu"; SummaryPeriod.WEEK -> "Tydzień po tygodniu"
            SummaryPeriod.MONTH -> "Miesiąc po miesiącu"; else -> "Rok po roku"
        }, style = MaterialTheme.typography.titleLarge)
        Text("Najwyższy słupek: ${shortTime(highest)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            summary.buckets.forEachIndexed { index, bucket ->
                Box(Modifier.weight(1f).fillMaxHeight().clickable { onSelect(index) }.testTag("summary-bar-$index")
                    .semantics { contentDescription = "${bucketTitle(bucket, summary.bucketPeriod)}, ${shortTime(bucket.durationMs)}, ${sessionCount(bucket.sessions)}" },
                    contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.widthIn(max = 28.dp).fillMaxWidth()
                        .height(if (bucket.durationMs == 0L) 2.dp else (4 + 124 * (bucket.durationMs.toFloat() / highest)).dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(if (bucket.durationMs == 0L) MaterialTheme.colorScheme.outlineVariant
                            else if (selected == null || selected == index) primary else primary.copy(alpha = .45f)))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            summary.buckets.indices.forEach { index -> Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                Text(axisLabel(summary, index), Modifier.wrapContentWidth(unbounded = true), fontSize = 10.sp, maxLines = 1, softWrap = false,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } }
        }
        val bucket = selected?.let(summary.buckets::getOrNull)
        if (bucket == null) Text("Dotknij słupka, aby zobaczyć szczegóły.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            Text("${bucketTitle(bucket, summary.bucketPeriod)} · ${shortTime(bucket.durationMs)} · ${sessionCount(bucket.sessions)}", style = MaterialTheme.typography.bodyMedium)
            if (bucket.hour == null && bucket.sessions > 0) TextButton({ onOpen(bucket) }) { Text("Otwórz to podsumowanie") }
        }
    }
}

@Composable private fun MetricRow(first: Pair<String, String>, second: Pair<String, String>) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Metric(first.first, first.second, Modifier.weight(1f)); Metric(second.first, second.second, Modifier.weight(1f))
    }

@Composable private fun NumbersCard(summary: ReadingSummary, all: ReadingAnalytics, today: LocalDate) {
    val analytics = summary.analytics
    val single = summary.period == SummaryPeriod.DAY
    fun time(value: Long?) = value?.let(::shortTime) ?: "—"
    SoftCard(Modifier.fillMaxWidth().testTag("summary-numbers")) {
        Text("W liczbach", style = MaterialTheme.typography.titleLarge)
        MetricRow(analytics.sessions.size.toString() to "sesje", time(analytics.averageMs) to "średnia sesja")
        MetricRow((analytics.knownPages?.toString() ?: "—") to "przeczytane strony",
            (analytics.pagesPerHour?.let { "%.1f".format(Polish, it) } ?: "—") to "stron na godzinę")
        if (!single) {
            MetricRow("${summary.activeDays} z ${summary.elapsedDays}" to "dni z czytaniem", analytics.longestStreak().toString() to "najdłuższa seria dni")
            MetricRow(time(summary.averagePerActiveDayMs) to "na dzień z czytaniem", time(summary.averagePerDayMs) to "średnio na każdy dzień")
        }
        MetricRow(summary.bookShares.size.toString() to "czytane książki", summary.finishedBooks.size.toString() to "ukończone książki")
        if (summary.inProgress) MetricRow(all.currentStreak(today).toString() to "obecna seria dni", all.longestStreak().toString() to "rekordowa seria dni")
        if (summary.sessionsWithPages < analytics.sessions.size) Text("Strony policzono z ${summary.sessionsWithPages} z ${analytics.sessions.size} sesji, które mają stronę początkową i końcową.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (summary.finishedBooks.isNotEmpty()) Text("Ukończone: ${summary.finishedBooks.joinToString { it.title }}. Według daty ostatniej sesji.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun RecordsCard(summary: ReadingSummary, books: List<Book>) = SoftCard(Modifier.fillMaxWidth().testTag("summary-records")) {
    Text("Najlepsze momenty", style = MaterialTheme.typography.titleLarge)
    @Composable fun record(label: String, value: String, detail: String) = Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (summary.period != SummaryPeriod.DAY) summary.bestDay?.let {
        record("Dzień z najdłuższym czytaniem", it.date.text("EEEE, d MMMM yyyy").capital(), "${shortTime(it.durationMs)} · ${sessionCount(it.sessions.size)}")
    }
    summary.longestSession?.let { session ->
        record("Najdłuższa sesja", shortTime(session.durationMs), "${dateTime(session.startedAt)} · ${books.find { it.id == session.bookId }?.title.orEmpty()}")
    }
    summary.bookShares.firstOrNull()?.takeIf { summary.bookShares.size > 1 }?.let {
        record("Najwięcej czasu z książką", it.book.title, "${shortTime(it.durationMs)} · ${(it.share * 100).roundToInt()}% czasu")
    }
}

@Composable private fun RhythmCard(summary: ReadingSummary) = SoftCard(Modifier.fillMaxWidth().testTag("summary-rhythm")) {
    Text("Kiedy czytasz", style = MaterialTheme.typography.titleLarge)
    Bars(summary.dayParts.map { (part, time) -> when (part) {
        DayPart.MORNING -> "Rano (5–12)"; DayPart.AFTERNOON -> "Po południu (12–18)"
        DayPart.EVENING -> "Wieczorem (18–24)"; DayPart.NIGHT -> "W nocy (0–5)"
    } to time })
    if (summary.period !in listOf(SummaryPeriod.DAY, SummaryPeriod.WEEK)) {
        HorizontalDivider()
        Bars(summary.weekdays.map { (day, time) -> day.getDisplayName(TextStyle.FULL_STANDALONE, Polish).capital() to time })
    }
    Text("Według rozpoczęcia sesji.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable private fun Bars(rows: List<Pair<String, Long>>) {
    val highest = rows.maxOf { it.second }.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { rows.forEach { (label, time) ->
        Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(shortTime(time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ShareBar(time.toFloat() / highest)
        }
    } }
}
@Composable private fun ShareBar(fraction: Float) = Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
    if (fraction > 0) Box(Modifier.fillMaxWidth(fraction.coerceIn(.01f, 1f)).fillMaxHeight().clip(CircleShape).background(MaterialTheme.colorScheme.primary))
}

@Composable private fun BookShareRow(share: BookShare, coverFile: (String) -> File?, onClick: () -> Unit) =
    Surface(onClick, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().testTag("summary-book-${share.book.id}")) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Cover(share.book, share.book.cover?.let(coverFile), Modifier.width(52.dp).height(78.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(share.book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(shortTime(share.durationMs), sessionCount(share.sessions), share.pages?.let(::pageCount)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ShareBar(share.share)
                Text("${(share.share * 100).roundToInt()}% czasu", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
