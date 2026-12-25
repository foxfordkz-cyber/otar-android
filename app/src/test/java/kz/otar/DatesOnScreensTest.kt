package kz.otar

import android.app.AlarmManager
import android.app.NotificationManager
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

class DatesOnScreensTest : ScreenTest() {
    private lateinit var savedZone: TimeZone

    // на часах теста всегда полдень, чтобы дата не сменилась посреди проверки
    @Before
    fun setNoon() {
        savedZone = TimeZone.getDefault()
        val hoursToNoon = 12 - LocalTime.now(ZoneOffset.UTC).hour
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(hoursToNoon)))
    }

    @After
    fun restoreZone() = TimeZone.setDefault(savedZone)

    @Test
    fun `tomorrow is always one day away`() {
        val tomorrow = LocalDate.now().plusDays(1).toString()
        val answers = (1..200_000).map { daysUntil(tomorrow) }.groupingBy { it }.eachCount()
        assertEquals(mapOf(1 to 200_000), answers)
    }

    @Test
    fun `animal that is not born yet has no age`() =
        assertEquals("", calcAge(LocalDate.now().plusDays(40).toString()))

    @Test
    fun `picked day is the same in every time zone`() {
        val picked = LocalDate.of(2026, 3, 1)
        // календарь Material отдаёт полночь выбранного дня по UTC
        val millis = picked.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        for (zone in listOf("Asia/Almaty", "UTC", "America/New_York")) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            assertEquals(zone, "2026-03-01", millisToDate(millis))
        }
    }

    @Test
    fun `reminder with an unreadable date is not created`() {
        putFarm()
        show { RemindersScreen(onBack = {}) }
        click("+")
        field("Что напомнить").performTextInput("Ящур")
        field("Дата (ГГГГ-ММ-ДД)").performTextReplacement("05.03.2027")
        click("Создать")
        waitForText("Впиши дату", substring = true)
        assertTrue(server.writes("reminders").isEmpty())
    }

    @Test
    fun `vet record for a day that does not exist is not created`() {
        show { VetPassport(Animal("a1", "f1", "cow", "Зорька")) }
        click("+ Запись")
        field("Название").performTextInput("Ящур")
        field("Дата (ГГГГ-ММ-ДД)").performTextReplacement("2026-02-31")
        click("Сохранить запись")
        waitForText("Впиши дату", substring = true)
        assertTrue(server.writes("vet_records").isEmpty())
    }

    @Test
    fun `dashboard counts every active reminder`() {
        putFarm()
        listOf(-2L, 1, 2, 3, 4).forEach { days ->
            server.put(
                "reminders",
                """{"id":"r$days","farm_id":"f1","title":"Ящур $days","done":false,
                    "remind_date":"${LocalDate.now().plusDays(days)}"}"""
            )
        }
        show { DashboardScreen(onOpenAnimal = {}, onTabChange = {}) }
        waitForText("Ящур 1")
        compose.onNode(hasText("Напомин.")).assert(hasText("5"))
    }

    // ─── придёт ли уведомление ──────────────────────────────────────────────
    private val context get() = RuntimeEnvironment.getApplication()

    private fun createReminder(date: LocalDate) {
        LocalUserData.onSessionStatus(
            context, SessionStatus.Authenticated(server.client.auth.currentSessionOrNull()!!)
        )
        putFarm()
        show { RemindersScreen(onBack = {}) }
        click("+")
        field("Что напомнить").performTextInput("Ящур")
        field("Дата (ГГГГ-ММ-ДД)").performTextReplacement(date.toString())
        click("Создать")
    }

    @Test
    fun `reminder for tomorrow rings at nine`() {
        val tomorrow = LocalDate.now().plusDays(1)
        createReminder(tomorrow)
        waitForText("Напоминание создано ✓")
        val nine = tomorrow.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
        assertEquals(nine, alarms.single().triggerAtMs)
    }

    @Test
    fun `reminder created after nine for today says that no notification will come`() {
        createReminder(LocalDate.now())
        waitForText("уведомления не будет", substring = true)
        assertEquals(1, server.writes("reminders").size)
    }

    @Test
    fun `reminder says that notifications are forbidden`() {
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        createReminder(LocalDate.now().plusDays(1))
        waitForText("уведомления запрещены", substring = true)
        assertEquals(1, server.writes("reminders").size)
    }

    @Test
    fun `vaccine reminder for a past date says that no notification will come`() {
        val grown = Animal("a1", "f1", "cow", "Зорька", birthDate = LocalDate.now().minusYears(2).toString())
        show {
            val snackbar = remember { SnackbarHostState() }
            Column {
                SnackbarHost(snackbar)
                VaccineGuideSection(grown, "f1", snackbar)
            }
        }
        click("Показать")
        compose.onAllNodesWithText("🔔 Создать напоминание").onFirst().performClick()
        waitForText("уведомления не будет", substring = true)
    }
}
