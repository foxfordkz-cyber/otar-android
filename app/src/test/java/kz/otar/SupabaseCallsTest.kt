package kz.otar

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.SupabaseClientBuilder
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.minimalConfig
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

// Настоящий клиент Supabase, подменён только сетевой слой.
// у сессии supabase-kt срок действия — kotlin.time.Instant, в Kotlin 2.2 он ещё экспериментальный
@OptIn(kotlin.time.ExperimentalTime::class)
@RunWith(RobolectricTestRunner::class)
class SupabaseCallsTest {
    private fun client(
        configure: SupabaseClientBuilder.() -> Unit,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): SupabaseClient = createSupabaseClient("https://example.supabase.co", "test-key") {
        httpEngine = MockEngine { request -> handler(this, request) }
        configure()
    }

    // ─── стадо одного хозяйства ─────────────────────────────────────────────
    private val animals = listOf("mine" to "Зорька", "mine" to "Буян", "joined" to "Айсулу")

    // как сервер: отдаёт все доступные строки, если запрос не ограничил их сам
    private fun herdServer(farms: String) = client({ install(Postgrest) }) { request ->
        val body = when (val table = request.url.encodedPath.substringAfterLast('/')) {
            "farms" -> farms
            "animals" -> {
                val filter = request.url.parameters["farm_id"]
                animals.filter { (farm, _) -> filter == null || filter == "eq.$farm" }
                    .joinToString(",", "[", "]") { (farm, name) ->
                        """{"id":"$name","farm_id":"$farm","species":"cow","name":"$name"}"""
                    }
            }
            else -> error("unexpected table $table")
        }
        respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))
    }

    private val mine = """{"id":"mine","name":"Моё хозяйство","owner_id":"me"}"""
    private val joined = """{"id":"joined","name":"Хозяйство отца","owner_id":"father"}"""

    @Test
    fun `dashboard counts only the animals of the current farm`() = runBlocking {
        val herd = loadHerd(herdServer("[$mine,$joined]"), "me")
        assertEquals("joined", herd.farm?.id)
        assertEquals(listOf("Айсулу"), herd.animals.map { it.name })
    }

    @Test
    fun `own farm is used when the user has not joined another one`() = runBlocking {
        val herd = loadHerd(herdServer("[$mine]"), "me")
        assertEquals("mine", herd.farm?.id)
        assertEquals(listOf("Зорька", "Буян"), herd.animals.map { it.name })
    }

    @Test
    fun `no farm means no animals`() = runBlocking {
        val herd = loadHerd(herdServer("[]"), "me")
        assertNull(herd.farm)
        assertEquals(emptyList<Animal>(), herd.animals)
    }

    // ─── выход из аккаунта ──────────────────────────────────────────────────
    private fun signOutWith(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        runBlocking {
            val auth = client({ install(Auth) { minimalConfig() } }, handler).auth
            auth.awaitInitialization()
            auth.importSession(
                UserSession(accessToken = "t", refreshToken = "r", expiresIn = 3600, tokenType = "bearer")
            )
            assertNotNull(auth.currentSessionOrNull())

            signOutOnThisPhone(auth)

            assertNull(auth.currentSessionOrNull())
            assertEquals(SessionStatus.NotAuthenticated(isSignOut = true), auth.sessionStatus.value)
        }

    @Test
    fun `sign-out ends the session`() = signOutWith { respond("") }

    @Test
    fun `sign-out without a network still ends the session on the phone`() =
        signOutWith { throw IOException("no network") }
}
