package kz.otar

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneTest {
    @Test
    fun `every way to write a Kazakh number gives the same one`() {
        for (phone in listOf("8 701 123 45 67", "8 (701) 123-45-67", "+7 701 123 45 67", "77011234567", "701 123 45 67"))
            assertEquals(phone, "77011234567", whatsAppNumber(phone))
    }

    @Test
    fun `number of another country is not changed`() {
        assertEquals("998901234567", whatsAppNumber("+998 90 123 45 67"))
        // Вьетнам: тоже 11 цифр и первая 8, но это уже код страны
        assertEquals("84912345678", whatsAppNumber("+84 912 345 678"))
    }
}
