package kz.otar

import androidx.compose.ui.test.performTextInput
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class FinanceScreenTest : ScreenTest() {
    @Test
    fun `an operation is written to the current farm and appears in the balance`() {
        putFarm()
        show { FinanceScreen() }

        click("+")
        field("Сумма, ₸").performTextInput("1500")
        click("Записать")

        val sent = waitForWrites("finance_records").single().body
        assertEquals("f1", sent["farm_id"]?.jsonPrimitive?.content)
        assertEquals("income", sent["type"]?.jsonPrimitive?.content)
        assertEquals(1500.0, sent["amount"]!!.jsonPrimitive.double, 0.0)
        waitForText("+1500 ₸")
        waitForText("↑ 1500 ₸")
    }
}
