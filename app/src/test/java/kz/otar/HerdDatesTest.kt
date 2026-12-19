package kz.otar

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone

/**
 * Локальные JVM-тесты чистой логики дат из HerdDates.kt и справочника пород из Breeds.kt.
 * Сеть, Supabase и Android-фреймворк не используются; все входные данные фиктивные.
 *
 * Сроки вынашивания берутся только из production-функции gestationDays().
 * java.time.LocalDate служит независимым календарём для проверки арифметики дат,
 * а не вторым набором предметных правил.
 */
class HerdDatesTest {

    private lateinit var savedZone: TimeZone
    private lateinit var savedLocale: Locale

    @Before
    fun saveDefaults() {
        savedZone = TimeZone.getDefault()
        savedLocale = Locale.getDefault()
    }

    @After
    fun restoreDefaults() {
        TimeZone.setDefault(savedZone)
        Locale.setDefault(savedLocale)
    }

    // ── сроки и базовые случаи ─────────────────────────────────────────────

    @Test
    fun expectedBirth_usesGestationLengthPerSpecies() {
        // корова 285, овца/коза 150, лошадь 340 дней
        assertEquals("2026-12-11", calcExpectedBirth("2026-03-01", "cow"))
        assertEquals("2026-07-29", calcExpectedBirth("2026-03-01", "sheep"))
        assertEquals("2026-07-29", calcExpectedBirth("2026-03-01", "goat"))
        assertEquals("2027-02-04", calcExpectedBirth("2026-03-01", "horse"))
    }

    @Test
    fun expectedBirth_crossesLeapDayAndFallsBackForUnknownSpecies() {
        assertEquals("2024-07-27", calcExpectedBirth("2024-02-28", "sheep"))
        // неизвестный вид считается как корова (285 дней)
        assertEquals(calcExpectedBirth("2026-03-01", "cow"), calcExpectedBirth("2026-03-01", "camel"))
    }

    @Test
    fun vaccinePlan_isOrderedAndMapsToCalendarDates() {
        val offsets = CATTLE_VACCINE_PLAN.map { it.offsetDays }
        assertEquals(offsets.sorted(), offsets)
        assertEquals("2026-01-09", dateFromBirth("2025-12-20", CATTLE_VACCINE_PLAN.first().offsetDays))
        assertEquals("2026-12-20", dateFromBirth("2025-12-20", CATTLE_VACCINE_PLAN.last().offsetDays))
    }

    @Test
    fun breedsFor_coversAllSpeciesAndFallsBack() {
        listOf("cow", "sheep", "horse", "goat").forEach { species ->
            val breeds = breedsFor(species)
            assertTrue("$species: справочник пород пуст", breeds.size > 1)
            assertEquals("Другая / помесь", breeds.last())
        }
        assertEquals(listOf("Другая / помесь"), breedsFor("camel"))
    }

    // ── конец месяца и года ────────────────────────────────────────────────

    @Test
    fun dateFromBirth_rollsOverMonthAndYearEnds() {
        assertEquals("2026-02-28", dateFromBirth("2026-01-31", 28))
        assertEquals("2026-03-01", dateFromBirth("2026-01-31", 29))
        assertEquals("2026-05-01", dateFromBirth("2026-04-30", 1))
        assertEquals("2026-01-01", dateFromBirth("2025-12-31", 1))
        assertEquals("2026-02-28", dateFromBirth("2026-03-01", -1))
        assertEquals("2026-04-01", calcExpectedBirth("2025-06-20", "cow"))
        assertEquals("2026-03-06", calcExpectedBirth("2025-03-31", "horse"))
    }

    // ── високосные годы ────────────────────────────────────────────────────

    @Test
    fun dateFromBirth_followsGregorianLeapYears() {
        assertEquals("2024-02-29", dateFromBirth("2024-02-28", 1))
        assertEquals("2024-03-01", dateFromBirth("2024-02-29", 1))
        assertEquals("2023-03-01", dateFromBirth("2023-02-28", 1))
        assertEquals("2024-02-29", dateFromBirth("2024-03-01", -1))
        assertEquals("2025-02-28", dateFromBirth("2024-02-29", 365))
        assertEquals("2025-03-01", dateFromBirth("2024-02-29", 366))
        // 2000 — високосный (делится на 400), 2100 — нет (делится на 100)
        assertEquals("2000-02-29", dateFromBirth("2000-02-28", 1))
        assertEquals("2100-03-01", dateFromBirth("2100-02-28", 1))
    }

    @Test
    fun expectedBirth_canLandOnLeapDay() {
        assertEquals("2024-02-29", calcExpectedBirth("2023-10-02", "sheep"))
        assertEquals("2024-02-29", calcExpectedBirth("2023-05-20", "cow"))
        assertEquals("2024-02-12", calcExpectedBirth("2023-09-15", "goat"))
    }

    // ── обратимые синтетические примеры ────────────────────────────────────

    @Test
    fun expectedBirth_isReversibleAndMatchesIndependentCalendar() {
        checkRoundTripsFor(SPECIES)
    }

    // ── часовые пояса и локали ─────────────────────────────────────────────

    @Test
    fun results_doNotDependOnDefaultTimeZone() {
        for (zone in ZONES) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            assertEquals(zone, TimeZone.getDefault().id)
            assertEquals(zone, "2026-12-11", calcExpectedBirth("2026-03-01", "cow"))
            assertEquals(zone, "2024-02-29", calcExpectedBirth("2023-10-02", "sheep"))
            assertEquals(zone, "2026-03-01", dateFromBirth("2026-01-31", 29))
            assertEquals(zone, "2025-03-01", dateFromBirth("2024-02-29", 366))
            checkRoundTripsFor(listOf("cow", "horse"))
        }
    }

    @Test
    fun results_useAsciiDigitsInRussianAndKazakhLocales() {
        for (tag in listOf("ru-RU", "kk-KZ")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            assertEquals(tag, "2026-12-11", calcExpectedBirth("2026-03-01", "cow"))
            assertEquals(tag, "2026-01-09", dateFromBirth("2025-12-20", 20))
        }
    }

    // ── некорректный ввод ──────────────────────────────────────────────────

    @Test
    fun malformedInput_returnsEmptyStringOrNull() {
        for (bad in MALFORMED) {
            assertEquals("calcExpectedBirth(\"$bad\")", "", calcExpectedBirth(bad, "cow"))
            assertNull("dateFromBirth(\"$bad\")", dateFromBirth(bad, 20))
        }
    }

    private fun checkRoundTripsFor(species: List<String>) {
        var day = LocalDate.of(2023, 1, 1)
        val last = LocalDate.of(2025, 12, 31)
        while (!day.isAfter(last)) {
            val mating = day.toString()
            for (s in species) {
                val days = gestationDays(s)
                val expected = calcExpectedBirth(mating, s)
                assertEquals("$s $mating", day.plusDays(days.toLong()).toString(), expected)
                assertEquals("$s $mating", expected, dateFromBirth(mating, days))
                assertEquals("$s $mating обратно", mating, dateFromBirth(expected, -days))
            }
            day = day.plusDays(1)
        }
    }

    private companion object {
        val SPECIES = listOf("cow", "sheep", "goat", "horse")

        // UTC, Казахстан (в т.ч. смены смещения 2018 и 2024 годов), летнее время
        // в северном и южном полушариях, получасовой DST, крайние смещения ±11/+14
        val ZONES = listOf(
            "UTC", "Asia/Almaty", "Asia/Qyzylorda", "Asia/Aqtau",
            "Europe/Moscow", "America/New_York", "America/Sao_Paulo",
            "Australia/Lord_Howe", "Pacific/Kiritimati", "Pacific/Pago_Pago",
        )

        val MALFORMED = listOf(
            "", "2026/03/01", "01.03.2026", "2026-03", "abcd-ef-gh",
            " 2026-03-01", "2026-03-xx",
        )
    }
}
