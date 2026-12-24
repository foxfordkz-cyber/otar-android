package kz.otar

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

// Android закрыл приложение в фоне или телефон повернули: незаконченная форма остаётся
class FormStateTest : ScreenTest() {
    private val restoration by lazy { StateRestorationTester(compose) }

    private fun open(screen: @Composable () -> Unit) =
        restoration.setContent { OtarTheme { screen() } }

    private fun type(label: String, text: String) = field(label).performTextInput(text)

    private fun putAnimal() = server.put(
        "animals",
        """{"id":"a1","farm_id":"f1","species":"cow","name":"Зорька","sex":"female","health_status":"healthy"}"""
    )

    @Test
    fun `new animal`() {
        putFarm()
        open { ListScreen(onOpenAnimal = {}) }
        waitForText("Стадо пока пустое")
        compose.onNodeWithContentDescription("Добавить").performClick()
        type("Кличка / номер бирки", "Зорька")
        restoration.emulateSavedInstanceStateRestore()
        waitForText("Зорька")
    }

    @Test
    fun `edited animal`() {
        putAnimal()
        open { AnimalScreen("a1", onBack = {}) }
        click("✎")
        type("Номер бирки (ИСЖ)", "KZ123456789")
        restoration.emulateSavedInstanceStateRestore()
        waitForText("KZ123456789")
    }

    @Test
    fun `weight, mating and vet record on the animal card`() {
        putAnimal()
        open { AnimalScreen("a1", onBack = {}) }
        // у открытой формы кнопка называется «Закрыть»
        repeat(3) {
            waitForText("+ Запись")
            compose.onAllNodesWithText("+ Запись").onFirst().performClick()
        }
        type("Вес, кг", "450")
        type("Заметки (необязательно)", "бык Батыр")
        type("Название", "Ящур")
        restoration.emulateSavedInstanceStateRestore()
        listOf("450", "бык Батыр", "Ящур").forEach { waitForText(it) }
    }

    @Test
    fun `restored edit does not undo a change made on another phone`() {
        putAnimal()
        open { AnimalScreen("a1", onBack = {}) }
        click("✎")
        type("Номер бирки (ИСЖ)", "KZ123456789")
        server.change("animals", "a1", """{"breed":"Ангус"}""")
        restoration.emulateSavedInstanceStateRestore()
        waitForText("KZ123456789")
        click("Сохранить")
        assertEquals(setOf("tag_number"), waitForWrites("animals").single().body.keys)
    }

    @Test
    fun `sale of an animal`() {
        putAnimal()
        open { AnimalScreen("a1", onBack = {}) }
        click("🛒 Выставить на продажу")
        type("Телефон для связи", "+7 701 000 00 00")
        restoration.emulateSavedInstanceStateRestore()
        waitForText("+7 701 000 00 00")
    }

    @Test
    fun `money operation`() {
        putFarm()
        open { FinanceScreen() }
        click("+")
        click("🌾 Корма/сено")
        type("Сумма, ₸", "1500")
        type("Заметка (необязательно)", "сено на зиму")
        restoration.emulateSavedInstanceStateRestore()
        waitForText("сено на зиму")
        click("Записать")
        val sent = waitForWrites("finance_records").single().body
        assertEquals("feed", sent["category"]?.jsonPrimitive?.content)
        assertEquals("expense", sent["type"]?.jsonPrimitive?.content)
    }

    @Test
    fun `reminder opened from the herd list`() {
        putFarm()
        open { ListScreen(onOpenAnimal = {}) }
        click("🔔")
        click("+")
        type("Что напомнить", "Купить вакцину")
        restoration.emulateSavedInstanceStateRestore()
        waitForText("Купить вакцину")
    }

    @Test
    fun `new listing`() {
        open { MarketScreen() }
        click("+ Продать")
        type("Заголовок", "Тёлка на племя")
        type("Описание", "Привита, с биркой")
        restoration.emulateSavedInstanceStateRestore()
        waitForText("Тёлка на племя")
        waitForText("Привита, с биркой")
    }

    @Test
    fun `edited listing`() {
        server.put(
            "market_listings",
            """{"id":"l1","price":250000,"status":"active","title":"Тёлка","seller_id":"me"}"""
        )
        open { MarketScreen() }
        compose.onNodeWithContentDescription("Мои объявления").performClick()
        click("Изменить")
        type("Телефон для связи", "+7 701 000 00 00")
        restoration.emulateSavedInstanceStateRestore()
        waitForText("+7 701 000 00 00")
        waitForText("Сохранить изменения")
    }
}
