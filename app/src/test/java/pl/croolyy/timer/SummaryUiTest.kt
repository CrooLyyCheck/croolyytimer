package pl.croolyy.timer

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.croolyy.timer.data.*
import pl.croolyy.timer.ui.*
import java.io.File
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class, qualifiers = "w393dp-h850dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SummaryUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val book = Book(id = "first", title = "Sztuka uważnego życia", author = "Anna Zielińska", totalPages = 320, currentPage = 120)
    private val second = Book(id = "second", title = "Mały Książę", author = "Antoine de Saint-Exupéry", finished = true)
    private val today = LocalDate.parse("2026-12-23")
    private val sessions = (0..200).map { index ->
        val start = today.minusDays(index * 2L).atTime((7 + index * 5) % 24, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val minutes = 15 + index * 37 % 70
        ReadingSession("session-$index", if (index % 3 == 0) second.id else book.id, "timer", start, start + minutes * 60_000L, minutes * 60_000L, 10, 30)
    }
    private val state = LibraryState(books = listOf(book, second), sessions = sessions)
    private fun screenshot(name: String) = compose.runOnIdle {
        val directory = File(requireNotNull(System.getProperty("croolyy.screenshots"))).apply { mkdirs() }
        val root = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    private fun scrollTo(tag: String) = compose.onNodeWithTag("summary-list").performScrollToNode(hasTestTag(tag))
    private fun choose(period: String) {
        scrollTo("summary-periods")
        compose.onNodeWithTag("summary-periods").performScrollToNode(hasTestTag("summary-$period"))
        compose.onNodeWithTag("summary-$period").performClick()
    }
    @Test fun everyPeriodRendersAndABarOpensItsMonth() {
        var opened: String? = null
        compose.setContent { CrooTheme("light") { SummaryScreen(state, { null }, today = today, onBook = { opened = it }) } }
        listOf("DAY", "WEEK", "MONTH", "QUARTER", "ALL", "YEAR").forEach { period ->
            choose(period)
            screenshot("11-summary-${period.lowercase()}")
            listOf("summary-numbers", "summary-records", "summary-rhythm").forEach { scrollTo(it); compose.onNodeWithTag(it).assertExists() }
        }
        scrollTo("summary-numbers"); screenshot("12-summary-year-numbers")
        scrollTo("summary-rhythm"); screenshot("13-summary-year-rhythm")
        scrollTo("summary-book-second"); screenshot("14-summary-year-books")
        compose.onNodeWithTag("summary-book-second").performClick()
        assertEquals(second.id, opened)
        scrollTo("summary-chart")
        compose.onNodeWithTag("summary-bar-10").performClick()
        compose.onNodeWithText("Otwórz to podsumowanie").performScrollTo().performClick()
        compose.onNodeWithTag("summary-list").performScrollToIndex(2)
        compose.onNodeWithText("Listopad 2026").assertExists()
        compose.onNodeWithContentDescription("Następny okres").performClick()
        compose.onNodeWithText("Grudzień 2026").assertExists()
        compose.onNodeWithContentDescription("Następny okres").assertIsNotEnabled()
    }
    @Test fun bookFilterEmptyLibraryAndDarkThemeRender() {
        compose.setContent { CrooTheme("dark") { SummaryScreen(state.copy(sessions = sessions.filter { it.bookId == book.id }), { null }, second.id, today) {} } }
        compose.onNodeWithTag("summary-list").performScrollToNode(hasText("Brak sesji w tym okresie"))
        compose.onNodeWithTag("summary-list").performScrollToIndex(1)
        compose.onNodeWithText("Wszystkie książki").performClick()
        choose("MONTH")
        screenshot("15-summary-dark")
    }
}
