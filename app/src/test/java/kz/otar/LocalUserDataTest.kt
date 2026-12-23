package kz.otar

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File

// у сессии supabase-kt срок действия — kotlin.time.Instant, в Kotlin 2.2 он ещё экспериментальный
@OptIn(kotlin.time.ExperimentalTime::class)
@RunWith(RobolectricTestRunner::class)
class LocalUserDataTest {
    private lateinit var context: Context
    private val alarms get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notifications
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val future = System.currentTimeMillis() + 86_400_000L

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
    }

    private fun signedIn(userId: String) = LocalUserData.onSessionStatus(
        context,
        SessionStatus.Authenticated(
            UserSession(
                accessToken = "t", refreshToken = "r", expiresIn = 3600, tokenType = "bearer",
                user = UserInfo(aud = "authenticated", id = userId)
            )
        )
    )

    private fun notAuthenticated(isSignOut: Boolean) =
        LocalUserData.onSessionStatus(context, SessionStatus.NotAuthenticated(isSignOut))

    private fun alarmTexts() = shadowOf(alarms).scheduledAlarms
        .map { shadowOf(it.operation).savedIntent.getStringExtra("text") }

    private fun reboot() {
        // Android теряет все будильники, файлы приложения остаются
        shadowOf(alarms).scheduledAlarms.toList().forEach { alarms.cancel(it.operation!!) }
        assertEquals(emptyList<String>(), alarmTexts())
        BootReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
    }

    private fun useAppAsFirstPerson(): File {
        signedIn("first")
        AnimalCache.save(context, listOf(Animal(id = "1", farmId = "f1", species = "cow", name = "Зорька")))
        MarketCache.save(context, listOf(Listing(id = "l1", price = 10.0)))
        scheduleReminder(context, 7, "Otar · напоминание", "Зорька: ящур", future)
        notifications.notify(1, Notification())
        return File(context.cacheDir, "otar_otchet_1.pdf").apply { writeText("отчёт") }
    }

    private fun assertNothingOfFirstPersonIsLeft(report: File) {
        assertEquals(emptyList<Animal>(), AnimalCache.load(context))
        assertEquals(emptyList<Listing>(), MarketCache.load(context))
        assertEquals(emptyList<String>(), alarmTexts())
        assertEquals(0, shadowOf(notifications).size())
        assertFalse(report.exists())
    }

    // ─── выход и смена пользователя ─────────────────────────────────────────
    @Test
    fun `sign-out clears the data of the user but keeps the theme`() {
        ThemeState.set(context, true)
        val report = useAppAsFirstPerson()
        assertEquals(1, AnimalCache.load(context).size)
        assertEquals(1, MarketCache.load(context).size)
        assertEquals(listOf("Зорька: ящур"), alarmTexts())

        notAuthenticated(isSignOut = true)

        assertNothingOfFirstPersonIsLeft(report)
        ThemeState.load(context)
        assertTrue(ThemeState.isDark.value)
    }

    @Test
    fun `second person sees nothing even if the sign-out was missed`() {
        val report = useAppAsFirstPerson()
        signedIn("second")
        assertNothingOfFirstPersonIsLeft(report)
        reboot()
        assertEquals(emptyList<String>(), alarmTexts())
    }

    @Test
    fun `session refresh does not wipe the offline data of the same user`() {
        useAppAsFirstPerson()
        notAuthenticated(isSignOut = false)
        signedIn("first")
        assertEquals(listOf("Зорька"), AnimalCache.load(context).map { it.name })
        assertEquals(1, MarketCache.load(context).size)
        assertEquals(listOf("Зорька: ящур"), alarmTexts())
    }

    @Test
    fun `reminders come back when their owner signs in again`() {
        useAppAsFirstPerson()
        notAuthenticated(isSignOut = true)
        signedIn("second")
        notAuthenticated(isSignOut = true)
        signedIn("first")
        assertEquals(listOf("Зорька: ящур"), alarmTexts())
    }

    // ─── перезагрузка ───────────────────────────────────────────────────────
    @Test
    fun `reboot restores the reminder with its time`() {
        useAppAsFirstPerson()
        reboot()
        assertEquals(listOf("Зорька: ящур"), alarmTexts())
        assertEquals(future, shadowOf(alarms).scheduledAlarms.single().triggerAtMs)
    }

    @Test
    fun `reminder that was already shown is not repeated after a reboot`() {
        useAppAsFirstPerson()
        val alarm = shadowOf(alarms).scheduledAlarms.single()
        ReminderReceiver().onReceive(context, shadowOf(alarm.operation).savedIntent)
        reboot()
        assertEquals(emptyList<String>(), alarmTexts())
    }

    @Test
    fun `nothing is restored after a sign-out or for another broadcast`() {
        useAppAsFirstPerson()
        notAuthenticated(isSignOut = true)
        reboot()
        assertEquals(emptyList<String>(), alarmTexts())

        signedIn("first")
        shadowOf(alarms).scheduledAlarms.toList().forEach { alarms.cancel(it.operation!!) }
        BootReceiver().onReceive(context, Intent(Intent.ACTION_TIME_CHANGED))
        assertEquals(emptyList<String>(), alarmTexts())
    }

    @Test
    fun `manifest subscribes the app to the end of a reboot`() {
        val receivers = context.packageManager
            .queryBroadcastReceivers(Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(context.packageName), 0)
            .map { it.activityInfo.name }
        assertTrue("$receivers", BootReceiver::class.java.name in receivers)
        val permissions = context.packageManager
            .getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
        assertTrue(android.Manifest.permission.RECEIVE_BOOT_COMPLETED in permissions)
    }
}
