package kz.otar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumbersTest {
    // как в поле ввода: после каждой клавиши остаётся только разрешённое
    private fun typed(keys: String) = keys.fold("") { field, key -> decimalInput(field + key) }

    @Test
    fun `comma and point stay in the field, typed or pasted`() {
        for (type in listOf<(String) -> String>({ typed(it) }, { decimalInput(it) })) {
            assertEquals("45,5", type("45,5"))
            assertEquals("45.5", type("45.5"))
            assertEquals("1500000", type("1 500 000 ₸"))
            assertEquals("1500,50", type("1500,505"))
            assertEquals("1,23", type("1,2,3"))
            assertEquals("500", type("-500"))
        }
    }

    @Test
    fun `both separators give the same number`() {
        assertEquals(45.5, parseDecimal("45,5")!!, 0.0)
        assertEquals(45.5, parseDecimal(" 45.5 ")!!, 0.0)
        assertEquals(45.0, parseDecimal("45,")!!, 0.0)
        for (text in listOf("", ",", ".")) assertNull("for \"$text\"", parseDecimal(text))
    }

    @Test
    fun `number put into a field and read back is the same`() {
        for (value in listOf(0.0, 0.5, 45.5, 45.25, 450.0, 250000.0, 12_000_000.0))
            assertEquals(value, parseDecimal(decimalInput(decimalText(value)))!!, 0.0)
        assertEquals("250000", decimalText(250000.0))
    }

    @Test
    fun `money is shown without losing the fraction`() {
        assertEquals("1500 ₸", formatTenge(1500.0))
        assertEquals("1500,50 ₸", formatTenge(1500.5))
        assertEquals("-0,50 ₸", formatTenge(-0.5))
        assertEquals("0 ₸", formatTenge(0.0))
        assertEquals("0,30 ₸", formatTenge(0.1 + 0.2))
        assertEquals("0 ₸", formatTenge(0.3 - (0.1 + 0.2)))
    }
}
