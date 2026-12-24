package kz.otar

import java.time.DateTimeException
import java.time.LocalDate

const val DATE_HINT = "Впиши дату в виде 2026-06-21"

private val DATE = Regex("([0-9]{4})-([0-9]{1,2})-([0-9]{1,2})")

// Дата, которую вписали руками. Чужой порядок (05.03.2027) и дни, которых нет в календаре
// (2026-02-31), дают null: иначе запись уйдёт на сервер, а напоминание не сработает.
fun parseDate(text: String): LocalDate? {
    val (year, month, day) = DATE.matchEntire(text.trim())?.destructured ?: return null
    return try {
        LocalDate.of(year.toInt(), month.toInt(), day.toInt())
    } catch (_: DateTimeException) {
        null
    }
}
