package kz.otar

import org.junit.Assert.assertEquals
import org.junit.Test

class WordsTest {
    @Test
    fun `word follows its number`() {
        val expected = mapOf(
            0 to "голов", 1 to "голова", 2 to "головы", 4 to "головы", 5 to "голов",
            11 to "голов", 12 to "голов", 14 to "голов", 20 to "голов", 21 to "голова",
            22 to "головы", 25 to "голов", 101 to "голова", 111 to "голов", 112 to "голов", 122 to "головы",
        )
        expected.forEach { (n, word) -> assertEquals("$n", "$n $word", counted(n, "голова", "головы", "голов")) }
    }
}
