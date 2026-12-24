package kz.otar

import kotlinx.coroutines.CancellationException

// Перечитать данные после удачной записи. Сеть могла пропасть между двумя запросами:
// запись уже на сервере, поэтому это не ошибка сохранения и не повод закрыть приложение.
suspend fun refreshed(reload: suspend () -> Unit): Boolean = try {
    reload()
    true
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    false
}

fun savedMessage(saved: String, isRefreshed: Boolean) =
    if (isRefreshed) "$saved ✓" else "$saved, но список не обновился. Проверьте интернет."
