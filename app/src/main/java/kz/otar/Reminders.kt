package kz.otar

import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.launch
import java.util.Calendar

// запрашиваем разрешение на уведомления (Android 13+)
@Composable
fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT >= 33) {
        val launcher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {}
        LaunchedEffect(Unit) {
            launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

// дата "ГГГГ-ММ-ДД" → миллисекунды на 9:00 утра
fun dateToMillis9am(dateStr: String): Long? = try {
    val p = dateStr.split("-")
    val cal = Calendar.getInstance()
    cal.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt(), 9, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    cal.timeInMillis
} catch (_: Exception) { null }

// ставим будильник Android и запоминаем его, чтобы вернуть после перезагрузки
fun scheduleReminder(context: Context, id: Int, title: String, text: String, atMillis: Long) {
    val userId = LocalUserData.owner(context) ?: return
    ReminderStore.add(context, ScheduledReminder(userId, id, title, text, atMillis))
}

// Ставит уведомление на 9:00 этого дня. Возвращает, почему оно не придёт, или null.
fun scheduleReminderAt9am(context: Context, id: Int, title: String, text: String, date: String): String? {
    val millis = dateToMillis9am(date)
    if (millis == null || millis <= System.currentTimeMillis())
        return "уведомления не будет: 9:00 этого дня уже прошло."
    // ставим и при запрете: если его снимут до срока, уведомление придёт
    scheduleReminder(context, id, title, text, millis)
    return if (NotificationManagerCompat.from(context).areNotificationsEnabled()) null
    else "уведомления запрещены. Разреши их для Otar в настройках телефона, иначе оно не придёт."
}

suspend fun SnackbarHostState.showReminderCreated(problem: String?) {
    if (problem == null) showSnackbar("Напоминание создано ✓")
    else showSnackbar("Напоминание создано, но $problem", duration = SnackbarDuration.Long)
}

@Composable
fun RemindersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var farm    by remember { mutableStateOf<Farm?>(null) }
    var items   by remember { mutableStateOf<List<Reminder>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var dateInput  by rememberSaveable { mutableStateOf(today()) }
    var dateError by remember { mutableStateOf(false) }
    var saving  by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }

    suspend fun loadFor(farmId: String) {
        items = Supabase.client.from("reminders")
            .select {
                filter { eq("farm_id", farmId) }
                order("remind_date", Order.ASCENDING)
            }
            .decodeList<Reminder>()
    }

    LaunchedEffect(reloadKey) {
        loading = true
        try {
            val myId = Supabase.client.auth.currentUserOrNull()?.id
            val farms = Supabase.client.from("farms").select().decodeList<Farm>()
            val f = currentFarm(farms, myId)
            farm = f
            if (f != null) loadFor(f.id)
        } catch (_: Exception) {}
        loading = false
    }

    val active = items.filter { !it.done }
    val done   = items.filter { it.done }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Sand,
        floatingActionButton = {
            if (farm != null) {
                FloatingActionButton(
                    onClick = { showForm = true },
                    containerColor = Ochre, contentColor = Cream
                ) { Text("+", fontSize = 26.sp) }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(
                Modifier.fillMaxWidth()
                    .background(headerBrush())
                    .padding(20.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("🔔 Напоминания",
                            style = MaterialTheme.typography.headlineSmall, color = Cream)
                        Text(counted(active.size, "активное", "активных", "активных"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Cream.copy(alpha = 0.8f))
                    }
                    TextButton(onClick = onBack) { Text("Назад", color = Cream) }
                }
            }

            if (loading) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Pasture) }
                return@Column
            }

            if (items.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("🔔", fontSize = 64.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Нет напоминаний",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Нажми + чтобы добавить",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(active) { r ->
                        ReminderCard(r, onToggle = {
                            scope.launch {
                                try {
                                    Supabase.client.from("reminders").update(
                                        mapOf("done" to true)
                                    ) { filter { eq("id", r.id!!) } }
                                    reloadKey++
                                    snackbar.showSnackbar("Отмечено ✓")
                                } catch (_: Exception) {}
                            }
                        })
                    }
                    if (done.isNotEmpty()) {
                        item {
                            Text("Выполнено",
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                        }
                        items(done) { r ->
                            ReminderCard(r, onToggle = {
                                scope.launch {
                                    try {
                                        Supabase.client.from("reminders").update(
                                            mapOf("done" to false)
                                        ) { filter { eq("id", r.id!!) } }
                                        reloadKey++
                                    } catch (_: Exception) {}
                                }
                            })
                        }
                    }
                }
            }
        }

        if (showForm && farm != null) {
            AlertDialog(
                onDismissRequest = { showForm = false },
                containerColor = Cream,
                shape = MaterialTheme.shapes.large,
                title = { Text("Новое напоминание") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = titleInput, onValueChange = { titleInput = it },
                            label = { Text("Что напомнить") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium
                        )
                        OutlinedTextField(
                            value = dateInput, onValueChange = { dateInput = it; dateError = false },
                            label = { Text("Дата (ГГГГ-ММ-ДД)") }, singleLine = true,
                            isError = dateError,
                            supportingText = if (dateError) { { Text(DATE_HINT) } } else null,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            shape = MaterialTheme.shapes.medium
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !saving,
                        onClick = {
                            if (titleInput.isBlank()) return@TextButton
                            val date = parseDate(dateInput)?.toString()
                            if (date == null) { dateError = true; return@TextButton }
                            scope.launch {
                                saving = true
                                try {
                                    Supabase.client.from("reminders").insert(
                                        Reminder(
                                            farmId = farm!!.id,
                                            title = titleInput.trim(),
                                            remindDate = date
                                        )
                                    )
                                    // ставим системное уведомление
                                    val problem = scheduleReminderAt9am(
                                        context,
                                        id = (titleInput + date).hashCode(),
                                        title = "Otar · напоминание",
                                        text = titleInput.trim(),
                                        date = date
                                    )
                                    titleInput = ""; dateInput = today()
                                    showForm = false
                                    reloadKey++
                                    // отдельно: пока сообщение видно, можно создать следующее
                                    scope.launch { snackbar.showReminderCreated(problem) }
                                } catch (e: Exception) {
                                    snackbar.showSnackbar("Ошибка: ${e.message}")
                                }
                                saving = false
                            }
                        }
                    ) { Text(if (saving) "…" else "Создать") }
                },
                dismissButton = { TextButton(onClick = { showForm = false }) { Text("Отмена") } }
            )
        }
    }
}

@Composable
fun ReminderCard(r: Reminder, onToggle: () -> Unit) {
    val days = daysUntil(r.remindDate)
    val overdue = !r.done && days != null && days < 0
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = Cream),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            Modifier.padding(14.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = r.done, onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = Pasture))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (r.done) Clay else Bark,
                    textDecoration = if (r.done) TextDecoration.LineThrough else null)
                Text(
                    when {
                        r.done -> r.remindDate
                        days == null -> r.remindDate
                        days < 0 -> "Просрочено · ${r.remindDate}"
                        days == 0 -> "Сегодня"
                        days == 1 -> "Завтра"
                        else -> "Через $days дн. · ${r.remindDate}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (overdue) Color(0xFFC62828) else Clay
                )
            }
        }
    }
}