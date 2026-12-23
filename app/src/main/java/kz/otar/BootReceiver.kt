package kz.otar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// после перезагрузки телефона ставит напоминания вошедшего пользователя заново
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        ReminderStore.armAllOf(context, LocalUserData.owner(context))
    }
}
