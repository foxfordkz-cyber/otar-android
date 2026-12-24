package kz.otar

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// Экран открывается целиком, под ним сервер в памяти. Android 14, а не 16: Espresso,
// которым пользуется compose-ui-test, обращается к методу, убранному из Android 16.
// Телефон высокий, чтобы не прокручивать, и узкий: на экране шире 320dp окно диалога под
// Robolectric просит разметку на каждом проходе, и тест ждёт его бесконечно.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w320dp-h2400dp")
abstract class ScreenTest {
    @get:Rule
    val compose = createComposeRule()

    protected val server = FakeSupabase()

    @Before
    fun connect() {
        Supabase.replacement = server.client
        shadowOf(RuntimeEnvironment.getApplication())
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun disconnect() {
        Supabase.replacement = null
    }

    protected fun putFarm() =
        server.put("farms", """{"id":"f1","name":"Моё хозяйство","owner_id":"me"}""")

    protected fun show(screen: @Composable () -> Unit) =
        compose.setContent { OtarTheme { screen() } }

    protected fun field(label: String): SemanticsNodeInteraction =
        compose.onNode(hasSetTextAction() and hasText(label))

    protected fun click(text: String) {
        waitForText(text)
        compose.onNodeWithText(text).performClick()
    }

    protected fun isShown(text: String, substring: Boolean = false) =
        compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()

    protected fun waitFor(what: String, condition: () -> Boolean) = try {
        compose.waitUntil(10_000, condition)
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("still no $what after 10 seconds", e)
    }

    protected fun waitForText(text: String, substring: Boolean = false) =
        waitFor("text \"$text\"") { isShown(text, substring) }

    protected fun waitForWrites(table: String, count: Int = 1): List<FakeSupabase.Write> {
        waitFor("write number $count to $table") { server.writes(table).size >= count }
        return server.writes(table)
    }
}
