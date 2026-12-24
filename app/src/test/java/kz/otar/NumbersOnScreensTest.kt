package kz.otar

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.performTextInput
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

// В русской раскладке дробную часть отделяют запятой
class NumbersOnScreensTest : ScreenTest() {
    private fun FakeSupabase.Write.number(column: String) = body[column]!!.jsonPrimitive.double

    @Test
    fun `weight typed with a comma is saved as typed`() {
        show { WeightSection("a1", remember { SnackbarHostState() }) }
        click("+ Запись")
        field("Вес, кг").performTextInput("45,5")
        click("Сохранить")
        assertEquals(45.5, waitForWrites("weight_records").single().number("weight_kg"), 0.0)
    }

    @Test
    fun `amount typed with a comma is saved as typed`() {
        putFarm()
        show { FinanceScreen() }
        click("+")
        field("Сумма, ₸").performTextInput("1500,50")
        click("Записать")
        assertEquals(1500.5, waitForWrites("finance_records").single().number("amount"), 0.0)
    }

    @Test
    fun `price typed with a comma is saved as typed`() {
        show { SellDialog(Animal("a1", "f1", "cow", "Зорька"), onDismiss = {}, onSold = {}) }
        field("Цена, ₸").performTextInput("250000,50")
        click("Выставить")
        assertEquals(250000.5, waitForWrites("market_listings").single().number("price"), 0.0)
    }

    @Test
    fun `saving a listing without changes keeps its price and weight`() {
        val listing = Listing(id = "l1", price = 250000.5, title = "Тёлка", weightKg = 45.5)
        show { NewListingScreen(existing = listing, onBack = {}, onPosted = {}) }
        click("Сохранить изменения")
        val sent = waitForWrites("market_listings").single()
        assertEquals(45.5, sent.number("weight_kg"), 0.0)
        assertEquals(250000.5, sent.number("price"), 0.0)
    }
}
