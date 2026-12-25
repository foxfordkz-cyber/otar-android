package kz.otar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

// Пол не указан: приложение не выдаёт животное за самку
class UnknownSexTest : ScreenTest() {
    private fun putAnimal() = server.put(
        "animals",
        """{"id":"a1","farm_id":"f1","species":"cow","name":"Зорька","sex":null,"health_status":"healthy"}"""
    )

    @Test
    fun `herd list`() {
        putFarm()
        putAnimal()
        show { ListScreen(onOpenAnimal = {}) }
        waitForText("Зорька")
        assertFalse(isShown("самка", substring = true))
    }

    @Test
    fun `animal card`() {
        putAnimal()
        show { AnimalScreen("a1", onBack = {}) }
        waitForText("Зорька")
        assertFalse(isShown("самка", substring = true))
    }

    @Test
    @Config(shadows = [RecordingPdf::class])
    fun `farm report`() {
        RecordingPdf.texts.clear()
        buildFarmReportPdf(
            RuntimeEnvironment.getApplication(), "Моё хозяйство",
            listOf(
                Animal("a1", "f1", "cow", "Зорька"),
                Animal("a2", "f1", "cow", "Батыр", sex = "male"),
                Animal("a3", "f1", "cow", "Майя", sex = "female"),
            )
        )
        // столбцы: кличка, вид, пол
        fun sexOf(name: String) = RecordingPdf.texts[RecordingPdf.texts.indexOf(name) + 2]
        assertEquals("самец", sexOf("Батыр"))
        assertEquals("самка", sexOf("Майя"))
        assertEquals("—", sexOf("Зорька"))
    }
}
