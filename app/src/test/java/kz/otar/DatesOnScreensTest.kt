package kz.otar

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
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
}
