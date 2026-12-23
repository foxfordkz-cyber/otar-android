package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.launch

@Composable
fun VaccineGuideSection(animal: Animal, farmId: String?, snackbar: SnackbarHostState) {
    if (animal.species != "cow") return
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📋 Календарь прививок",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface)
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Скрыть" else "Показать", color = Pasture)
            }
        }

        if (!expanded) return

        Card(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))
        ) {
            Text(
                "⚠️ Ориентировочная памятка по нормам РК. Точные сроки и виды " +
                        "вакцин определяет ваш ветеринар по эпизоотической ситуации района.",
                style = MaterialTheme.typography.bodySmall,
                color = Bark,
                modifier = Modifier.padding(12.dp)
            )
        }

        if (animal.birthDate.isNullOrBlank()) {
            Card(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text("Укажите дату рождения животного (через ✎ редактирование), " +
                        "чтобы рассчитать даты прививок.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp))
            }
            return
        }

        CATTLE_VACCINE_PLAN.forEach { step ->
            val date = dateFromBirth(animal.birthDate, step.offsetDays)
            Card(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(step.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold)
                    Text("${step.ageLabel}  ·  ${date ?: "—"}",
                        style = MaterialTheme.typography.bodySmall, color = Pasture)
                    Spacer(Modifier.height(4.dp))
                    Text(step.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (date != null && farmId != null) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        Supabase.client.from("reminders").insert(
                                            Reminder(
                                                farmId = farmId,
                                                title = "${animal.name}: ${step.title}",
                                                remindDate = date
                                            )
                                        )
                                        dateToMillis9am(date)?.let { millis ->
                                            if (millis > System.currentTimeMillis()) {
                                                scheduleReminder(
                                                    context,
                                                    id = (animal.name + step.title).hashCode(),
                                                    title = "Otar · прививка",
                                                    text = "${animal.name}: ${step.title}",
                                                    atMillis = millis
                                                )
                                            }
                                        }
                                        snackbar.showSnackbar("Напоминание создано ✓")
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar("Ошибка: ${e.message}")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("🔔 Создать напоминание", color = Pasture,
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}