package kz.otar

import android.app.NotificationManager
import android.content.Context
import androidx.core.content.edit
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException

// Данные вошедшего пользователя на телефоне: кэш стада и маркета, PDF-отчёты,
// уведомления и будильники. Здесь записано, чьи они, и другому человеку на том же
// телефоне они не показываются.
object LocalUserData {
    private const val PREFS = "otar_owner"
    private const val KEY_USER = "user_id"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun owner(context: Context): String? = prefs(context).getString(KEY_USER, null)

    fun onSessionStatus(context: Context, status: SessionStatus) {
        when (status) {
            is SessionStatus.Authenticated -> onSignedIn(context, status.session.user?.id)
            // Без isSignOut это не выход: supabase-kt ненадолго сообщает так и о
            // вошедшем пользователе, пока обновляет его сессию после возврата в приложение.
            is SessionStatus.NotAuthenticated -> if (status.isSignOut) clear(context)
            else -> {}
        }
    }

    // вызывается до показа экранов: они читают кэш сразу при открытии
    private fun onSignedIn(context: Context, userId: String?) {
        if (userId == null || userId != owner(context)) clear(context)
        if (userId == null) return
        prefs(context).edit { putString(KEY_USER, userId) }
        ReminderStore.armAllOf(context, userId)
    }

    private fun clear(context: Context) {
        AnimalCache.clear(context)
        MarketCache.clear(context)
        deletePdfReports(context)
        ReminderStore.disarmAll(context)
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        prefs(context).edit { remove(KEY_USER) }
    }
}

// Выход на этом телефоне. Без сети signOut() бросает исключение и оставляет сессию,
// и следующий человек открыл бы чужое хозяйство, поэтому тогда удаляем её сами.
suspend fun signOutOnThisPhone(auth: Auth) {
    try {
        auth.signOut()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        auth.clearSession()
    }
}
