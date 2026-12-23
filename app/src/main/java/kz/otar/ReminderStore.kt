package kz.otar

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// Android забывает будильники при перезагрузке, поэтому каждый поставленный
// будильник записывается на телефон, пока не сработает. Запись помнит, чей он:
// чужие напоминания на этом телефоне не ставятся и не показываются.

@Serializable
data class ScheduledReminder(
    val userId: String,
    val id: Int,
    val title: String,
    val text: String,
    val atMillis: Long,
)

// ─── ЧИСТАЯ ЧАСТЬ ───────────────────────────────────────────────────────────
private val json = Json { ignoreUnknownKeys = true }

fun encodeReminders(list: List<ScheduledReminder>): String = json.encodeToString(list)

// испорченная или пустая запись не должна ронять приложение при загрузке телефона
fun decodeReminders(text: String?): List<ScheduledReminder> = try {
    if (text == null) emptyList() else json.decodeFromString(text)
} catch (_: Exception) { emptyList() }

fun withoutReminder(list: List<ScheduledReminder>, userId: String, id: Int) =
    list.filterNot { it.userId == userId && it.id == id }

// повторная постановка с тем же id заменяет прежнюю, как и сам будильник Android
fun withReminder(list: List<ScheduledReminder>, r: ScheduledReminder) =
    withoutReminder(list, r.userId, r.id) + r

// Что поставить заново. Просроченные тоже: запись осталась, значит уведомления
// не было (телефон был выключен), и Android покажет его сразу.
fun remindersToArm(list: List<ScheduledReminder>, userId: String?) =
    list.filter { it.userId == userId }

// ─── ХРАНЕНИЕ И БУДИЛЬНИКИ ──────────────────────────────────────────────────
object ReminderStore {
    private const val PREFS = "otar_reminders"
    private const val KEY_LIST = "scheduled_json"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): List<ScheduledReminder> =
        decodeReminders(prefs(context).getString(KEY_LIST, null))

    private fun save(context: Context, list: List<ScheduledReminder>) =
        prefs(context).edit { putString(KEY_LIST, encodeReminders(list)) }

    fun add(context: Context, r: ScheduledReminder) {
        save(context, withReminder(load(context), r))
        arm(context, r)
    }

    // уведомление показано, после перезагрузки повторять его не нужно
    fun onShown(context: Context, userId: String, id: Int) =
        save(context, withoutReminder(load(context), userId, id))

    fun armAllOf(context: Context, userId: String?) =
        remindersToArm(load(context), userId).forEach { arm(context, it) }

    // записи остаются: когда владелец войдёт снова, его напоминания вернутся
    fun disarmAll(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        load(context).forEach { am.cancel(pendingIntent(context, it)) }
    }

    private fun arm(context: Context, r: ScheduledReminder) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // inexact + срабатывает даже в режиме сна, без спец-разрешений
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atMillis, pendingIntent(context, r))
    }

    private fun pendingIntent(context: Context, r: ScheduledReminder): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("title", r.title)
            putExtra("text", r.text)
            putExtra("id", r.id)
        }
        return PendingIntent.getBroadcast(
            context, r.id, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
