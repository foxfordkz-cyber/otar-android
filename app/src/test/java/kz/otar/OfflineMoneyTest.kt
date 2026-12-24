package kz.otar

import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment

// Данные не загрузились: приложение не знает баланса и не выдаёт его за ноль
class OfflineMoneyTest : ScreenTest() {
    @Before
    fun loseConnection() {
        server.offline = { _, _ -> true }
    }

    @Test
    fun `finance screen does not show a zero balance`() {
        show { FinanceScreen() }
        waitForText("Нет подключения", substring = true)
        assertFalse(isShown("0 ₸", substring = true))
        assertFalse(isShown("Пока нет операций"))
    }

    @Test
    fun `dashboard does not show a zero balance`() {
        AnimalCache.save(
            RuntimeEnvironment.getApplication(),
            listOf(Animal("a1", "f1", "cow", "Зорька", healthStatus = "sick"))
        )
        show { DashboardScreen(onOpenAnimal = {}, onTabChange = {}) }
        waitForText("Зорька")
        waitForText("Баланс")
        waitFor("finished loading") { server.wasRefused("farms") }
        compose.waitForIdle()
        assertFalse(isShown("0 ₸", substring = true))
    }
}
