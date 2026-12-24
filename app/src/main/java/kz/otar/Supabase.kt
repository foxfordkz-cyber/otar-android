package kz.otar

import androidx.annotation.VisibleForTesting
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

object Supabase {
    private val real by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_KEY,
        ) {
            install(Auth)
            install(Postgrest)
            install(Storage)
        }
    }

    // тесты экранов ставят сюда клиент, у которого вместо сети сервер в памяти
    @VisibleForTesting
    internal var replacement: SupabaseClient? = null

    val client: SupabaseClient get() = replacement ?: real
}
