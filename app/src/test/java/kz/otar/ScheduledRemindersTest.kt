package kz.otar

import org.junit.Assert.assertEquals
import org.junit.Test

// чистая часть восстановления напоминаний, без Android
class ScheduledRemindersTest {
    private fun reminder(userId: String, id: Int, atMillis: Long = 1_000L, text: String = "Прививка") =
        ScheduledReminder(userId, id, "Otar · напоминание", text, atMillis)

    @Test
    fun `list survives being written and read back`() {
        val list = listOf(reminder("a", 1, text = "Зорька: \"ящур\"\nповтор"), reminder("b", -2))
        assertEquals(list, decodeReminders(encodeReminders(list)))
    }

    @Test
    fun `missing or damaged record gives an empty list`() {
        for (text in listOf(null, "", "{", "[{\"id\":1}]", "null"))
            assertEquals("for $text", emptyList<ScheduledReminder>(), decodeReminders(text))
    }

    @Test
    fun `same id replaces the earlier reminder of the same user only`() {
        val list = listOf(reminder("a", 1, 10), reminder("b", 1, 20))
        assertEquals(
            listOf(reminder("b", 1, 20), reminder("a", 1, 30)),
            withReminder(list, reminder("a", 1, 30))
        )
    }

    @Test
    fun `shown reminder is removed and the others stay`() {
        val list = listOf(reminder("a", 1), reminder("a", 2), reminder("b", 1))
        assertEquals(listOf(reminder("a", 2), reminder("b", 1)), withoutReminder(list, "a", 1))
    }

    @Test
    fun `only reminders of the signed-in user are armed, overdue ones included`() {
        val overdue = reminder("a", 1, atMillis = 1)
        val future = reminder("a", 2, atMillis = Long.MAX_VALUE)
        val list = listOf(overdue, reminder("b", 3), future)
        assertEquals(listOf(overdue, future), remindersToArm(list, "a"))
        assertEquals(emptyList<ScheduledReminder>(), remindersToArm(list, null))
    }
}
