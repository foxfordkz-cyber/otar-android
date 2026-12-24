package kz.otar

import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

// Запись дошла до сервера, а перечитать список уже не вышло: сеть пропала между запросами
class LostConnectionTest : ScreenTest() {
    private val cow = Animal("a1", "f1", "cow", "Зорька", sex = "female")

    private fun loseConnectionAfterSavingTo(table: String) {
        server.offline = { method, _ -> method == "GET" && server.writes(table).isNotEmpty() }
    }

    @Composable
    private fun WithSnackbar(content: @Composable (SnackbarHostState) -> Unit) {
        val snackbar = remember { SnackbarHostState() }
        Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
            Box(Modifier.padding(padding)) { content(snackbar) }
        }
    }

    private fun assertReportedAsSaved(table: String) {
        waitForText("список не обновился", substring = true)
        assertFalse(isShown("Ошибка", substring = true))
        assertEquals(1, server.writes(table).size)
    }

    @Test
    fun `new animal is saved and the app stays open`() {
        putFarm()
        show { ListScreen(onOpenAnimal = {}) }
        waitForText("Стадо пока пустое")
        compose.onNodeWithContentDescription("Добавить").performClick()
        field("Кличка / номер бирки").performTextInput("Зорька")
        loseConnectionAfterSavingTo("animals")
        click("Сохранить животное")
        assertReportedAsSaved("animals")
    }

    @Test
    fun `vet record is saved and the app stays open`() {
        show { VetPassport(cow) }
        click("+ Запись")
        field("Название").performTextInput("Ящур")
        loseConnectionAfterSavingTo("vet_records")
        click("Сохранить запись")
        assertReportedAsSaved("vet_records")
    }

    @Test
    fun `saved weight is not reported as an error`() {
        show { WithSnackbar { WeightSection("a1", it) } }
        click("+ Запись")
        field("Вес, кг").performTextInput("450")
        loseConnectionAfterSavingTo("weight_records")
        click("Сохранить")
        assertReportedAsSaved("weight_records")
    }

    @Test
    fun `saved mating is not reported as an error`() {
        show { WithSnackbar { BreedingSection(cow, it) } }
        click("+ Запись")
        loseConnectionAfterSavingTo("breeding_records")
        click("Сохранить")
        assertReportedAsSaved("breeding_records")
    }

    @Test
    fun `sent message does not stay in the field to be sent again`() {
        show { ChatScreen(Chat("c1", "l1", "me", "seller"), listing = null, onBack = {}) }
        compose.onNode(hasSetTextAction()).performTextInput("Ещё продаёте?")
        server.offline = { _, _ -> server.writes("messages").isNotEmpty() }
        click("➤")
        waitForWrites("messages")
        waitForText("Сообщение…")
        assertFalse(isShown("Ещё продаёте?"))
    }
}
