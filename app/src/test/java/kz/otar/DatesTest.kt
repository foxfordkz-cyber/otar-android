package kz.otar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

class DatesTest {
    private val today = LocalDate.of(2026, 3, 10)

    @Test
    fun `typed date is a real day in the expected order`() {
        assertEquals(LocalDate.of(2026, 6, 21), parseDate("2026-06-21"))
        assertEquals(LocalDate.of(2026, 3, 1), parseDate(" 2026-3-1 "))
        assertEquals(LocalDate.of(2028, 2, 29), parseDate("2028-02-29"))
        for (text in listOf("", "05.03.2027", "2026-02-29", "2026-02-31", "2026-13-01", "26-03-01", "2026-03-01x"))
            assertNull(text, parseDate(text))
    }

    @Test
    fun `days are counted by the calendar`() {
        assertEquals(0, daysUntil("2026-03-10", today))
        assertEquals(1, daysUntil("2026-03-11", today))
        assertEquals(-1, daysUntil("2026-03-09", today))
        assertEquals(285, daysUntil("2026-12-20", today))
        assertNull(daysUntil("завтра", today))
    }

    @Test
    fun `days are counted right when the clock is moved`() {
        val zone = TimeZone.getDefault()
        try {
            // в ночь на 29 марта 2026 в Берлине на час меньше
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
            assertEquals(1, daysUntil("2026-03-29", LocalDate.of(2026, 3, 28)))
            assertEquals(2, daysUntil("2026-03-30", LocalDate.of(2026, 3, 28)))
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    @Test
    fun `month of age is complete only on its day`() {
        assertEquals("< 1 мес.", calcAge("2026-02-11", today))
        assertEquals("1 мес.", calcAge("2026-02-10", today))
        assertEquals("11 мес.", calcAge("2025-03-11", today))
        assertEquals("1 г. 0 мес.", calcAge("2025-03-10", today))
        assertEquals("5 л. 1 мес.", calcAge("2021-02-10", today))
    }

    @Test
    fun `age is empty when it is not known`() {
        for (birth in listOf(null, "", "весна", "2026-03-11")) assertEquals("$birth", "", calcAge(birth, today))
        assertEquals("< 1 мес.", calcAge("2026-03-10", today))
    }
}
