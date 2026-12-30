package app.overwinter

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import app.overwinter.data.Settings
import app.overwinter.domain.Journal
import app.overwinter.domain.Sky
import app.overwinter.ui.Root
import app.overwinter.ui.theme.OverwinterTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** #8: a forecast can be changed in the evening, and after midnight until the day's first term. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w411dp-h891dp-xxhdpi")
class ForecastTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<OverwinterApp>()
    private val today: LocalDate = LocalDate.now()

    /** The demo build fills the journal at the start: let it finish, then begin with an empty one. */
    @Before fun emptyJournal() = runBlocking {
        app.container.ready.first { it }
        app.container.store.save(Journal())
        app.container.refresh()
    }

    private fun show(at: LocalDateTime) = rule.setContent {
        OverwinterTheme { Root(Settings(onboarded = true), now = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()) }
    }
    private fun made(day: LocalDate) = app.container.journal.value.forecasts.single { it.day == day }
    private fun tap(text: String) { rule.onNodeWithText(text).performScrollTo().performClick(); rule.waitForIdle() }

    @Test fun changedInTheEvening() {
        show(today.atTime(21, 0))
        tap("ясно")
        rule.waitUntil(5_000) { app.container.journal.value.forecasts.any { it.mine == Sky.CLEAR } }
        val station = made(today.plusDays(1)).station
        tap("Изменить прогноз"); tap("переменно")
        rule.waitUntil(5_000) { made(today.plusDays(1)).mine == Sky.MIXED }
        assertEquals(station, made(today.plusDays(1)).station)
    }

    @Test fun changedAfterMidnight() {
        runBlocking { app.container.forecast(Sky.CLEAR, Sky.MIXED, today) }
        show(today.atTime(1, 30))
        tap("Изменить прогноз"); tap("переменно")
        rule.waitUntil(5_000) { made(today).mine == Sky.MIXED }
    }

    @Test fun settledOnceTheDayHasBegun() {
        runBlocking { app.container.forecast(Sky.CLEAR, Sky.MIXED, today) }
        show(today.atTime(12, 0))
        rule.onNodeWithText("Изменить прогноз").assertDoesNotExist()
    }
}
