package kz.otar

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.minimalConfig
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException

// Настоящий клиент Supabase, вместо сети — таблицы в памяти. Умеет то, чем пользуются
// экраны: select, insert, update и delete с условием eq. Вошедший пользователь — "me".
@OptIn(kotlin.time.ExperimentalTime::class)
class FakeSupabase {
    class Write(val method: String, val table: String, val body: JsonObject)

    private val tables = mutableMapOf<String, MutableList<JsonObject>>()
    private val log = mutableListOf<Write>()
    private val refused = mutableSetOf<String>()
    private var lastId = 0

    // какие запросы не доходят до сервера, как при пропавшей сети
    @Volatile
    var offline: (method: String, table: String) -> Boolean = { _, _ -> false }

    val client: SupabaseClient = createSupabaseClient("https://example.supabase.co", "test-key") {
        httpEngine = MockEngine.create {
            // ответ приходит в том же потоке, поэтому экран не меняется из-за спины теста
            dispatcher = Dispatchers.Unconfined
            addHandler { request ->
                val method = request.method.value
                val table = request.url.encodedPath.substringAfterLast('/')
                if (offline(method, table)) {
                    refuse(table)
                    throw IOException("no network")
                }
                val conditions = request.url.parameters.entries().mapNotNull { (column, values) ->
                    values.first().takeIf { it.startsWith("eq.") }?.let { column to it.removePrefix("eq.") }
                }
                val rows = handle(method, table, request.body.toByteArray().decodeToString(), conditions)
                val wantsRows = method == "GET" ||
                    request.headers.getAll("Prefer").orEmpty().any { "return=representation" in it }
                respond(
                    if (wantsRows) JsonArray(rows).toString() else "",
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        }
        install(Auth) { minimalConfig() }
        install(Postgrest)
    }

    init {
        runBlocking {
            client.auth.awaitInitialization()
            client.auth.importSession(
                UserSession(
                    accessToken = "t", refreshToken = "r", expiresIn = 3600, tokenType = "bearer",
                    user = UserInfo(aud = "authenticated", id = "me")
                )
            )
        }
    }

    @Synchronized
    fun put(table: String, row: String) {
        tables.getOrPut(table) { mutableListOf() } += Json.parseToJsonElement(row).jsonObject
    }

    @Synchronized
    fun rows(table: String): List<JsonObject> = tables[table].orEmpty().toList()

    // что приложение записало в таблицу, по порядку
    @Synchronized
    fun writes(table: String): List<Write> = log.filter { it.table == table }

    @Synchronized
    private fun refuse(table: String) {
        refused += table
    }

    // был ли запрос к таблице, который не дошёл до сервера
    @Synchronized
    fun wasRefused(table: String) = table in refused

    // правки в обход приложения: то же самое делает другой телефон
    @Synchronized
    fun change(table: String, id: String, change: String) =
        tables.getValue(table).replaceAll { row ->
            if (row["id"]?.jsonPrimitive?.content != id) row
            else JsonObject(row + Json.parseToJsonElement(change).jsonObject)
        }

    @Synchronized
    fun remove(table: String, id: String) {
        tables.getValue(table).removeAll { it["id"]?.jsonPrimitive?.content == id }
    }

    @Synchronized
    private fun handle(
        method: String, table: String, sent: String, conditions: List<Pair<String, String>>
    ): List<JsonObject> {
        val rows = tables.getOrPut(table) { mutableListOf() }
        fun matches(row: JsonObject) =
            conditions.all { (column, value) -> row[column]?.jsonPrimitive?.content == value }

        return when (method) {
            "GET" -> rows.filter { matches(it) }
            "POST" -> {
                val body = Json.parseToJsonElement(sent)
                (body as? JsonArray ?: JsonArray(listOf(body))).map { item ->
                    log += Write(method, table, item.jsonObject)
                    JsonObject(mapOf("id" to JsonPrimitive("new-${++lastId}")) + item.jsonObject)
                        .also { rows += it }
                }
            }
            "PATCH" -> {
                val change = Json.parseToJsonElement(sent).jsonObject
                log += Write(method, table, change)
                rows.indices.filter { matches(rows[it]) }.map { i ->
                    JsonObject(rows[i] + change).also { rows[i] = it }
                }
            }
            "DELETE" -> rows.filter { matches(it) }.also { rows -= it.toSet() }
            else -> error("unexpected method $method")
        }
    }
}
