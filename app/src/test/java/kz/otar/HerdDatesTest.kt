package kz.otar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Локальные JVM-тесты чистой логики дат из Breeding.kt, VaccineGuide.kt и Breeds.kt.
 * Сеть, Supabase и Android-фреймворк не используются; все входные данные фиктивные.
 */
class HerdDatesTest {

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
    fun expectedBirth_returnsEmptyStringForMalformedDate() {
        assertEquals("", calcExpectedBirth("", "cow"))
        assertEquals("", calcExpectedBirth("01.03.2026", "cow"))
    }

    @Test
    fun vaccinePlan_isOrderedAndMapsToCalendarDates() {
        val offsets = CATTLE_VACCINE_PLAN.map { it.offsetDays }
        assertEquals(offsets.sorted(), offsets)
        assertEquals("2026-01-09", dateFromBirth("2025-12-20", CATTLE_VACCINE_PLAN.first().offsetDays))
        assertEquals("2026-12-20", dateFromBirth("2025-12-20", CATTLE_VACCINE_PLAN.last().offsetDays))
        assertNull(dateFromBirth("not-a-date", 20))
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
}
