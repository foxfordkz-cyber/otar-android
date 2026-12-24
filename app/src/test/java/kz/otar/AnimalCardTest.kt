package kz.otar

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AnimalCardTest : ScreenTest() {
    private val tag = "Номер бирки (ИСЖ)"

    @Before
    fun openCard() {
        server.put(
            "animals",
            """{"id":"a1","farm_id":"f1","species":"cow","name":"Зорька","sex":"female",
                "breed":"Казахская белоголовая","health_status":"healthy","tag_number":null}"""
        )
        show { AnimalScreen("a1", onBack = {}) }
    }

    private fun column(name: String) = server.rows("animals").single()[name]?.jsonPrimitive?.contentOrNull

    private fun save(writes: Int) {
        click("Сохранить")
        waitForWrites("animals", writes)
        waitFor("closed dialog") {
            compose.onAllNodes(hasSetTextAction() and hasText(tag)).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun `second edit does not erase what the first one saved`() {
        click("✎")
        field(tag).performTextInput("KZ123456789")
        save(writes = 1)
        assertEquals("KZ123456789", column("tag_number"))

        click("✎")
        field("Порода").performTextReplacement("Ангусская")
        save(writes = 2)
        assertEquals("Ангусская", column("breed"))
        assertEquals("KZ123456789", column("tag_number"))
    }

    @Test
    fun `edit does not undo what another member of the farm changed meanwhile`() {
        click("✎")
        server.change("animals", "a1", """{"tag_number":"KZ987654321"}""")
        field("Порода").performTextReplacement("Ангусская")
        save(writes = 1)
        assertEquals("Ангусская", column("breed"))
        assertEquals("KZ987654321", column("tag_number"))
    }

    @Test
    fun `card shows the saved values`() {
        click("✎")
        field("Кличка / номер").performTextReplacement("Заря")
        save(writes = 1)
        waitForText("Заря")
    }

    @Test
    fun `edit that changed no row is not reported as saved`() {
        click("✎")
        server.remove("animals", "a1")
        field("Кличка / номер").performTextReplacement("Заря")
        click("Сохранить")
        waitForText("Не сохранено", substring = true)
    }
}
