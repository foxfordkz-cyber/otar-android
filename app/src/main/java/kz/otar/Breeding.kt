package kz.otar

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit
import androidx.compose.ui.graphics.Color

// ─── РАСЧЁТ ВОЗРАСТА ────────────────────────────────────────────────────────
fun calcAge(birthDateStr: String?, today: LocalDate = LocalDate.now()): String {
    val birth = birthDateStr?.let(::parseDate) ?: return ""
    if (birth > today) return ""
    val age = Period.between(birth, today)
    return when {
        age.years > 0  -> "${counted(age.years, "г.", "г.", "л.")} ${age.months} мес."
        age.months > 0 -> "${age.months} мес."
        else           -> "< 1 мес."
    }
}

fun daysUntil(dateStr: String, today: LocalDate = LocalDate.now()): Int? =
    parseDate(dateStr)?.let { ChronoUnit.DAYS.between(today, it).toInt() }

// ─── СЕКЦИЯ РАЗМНОЖЕНИЯ В КАРТОЧКЕ ──────────────────────────────────────────
@Composable
fun BreedingSection(animal: Animal, snackbar: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    var records  by remember { mutableStateOf<List<BreedingRecord>>(emptyList()) }
    var loading  by remember { mutableStateOf(true) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var matingDate by rememberSaveable { mutableStateOf(today()) }
    var notes      by rememberSaveable { mutableStateOf("") }
    var saving     by remember { mutableStateOf(false) }

    suspend fun reload() {
        records = Supabase.client.from("breeding_records")
            .select { filter { eq("animal_id", animal.id!!) }
                order("mating_date", Order.DESCENDING) }
            .decodeList<BreedingRecord>()
    }

    LaunchedEffect(animal.id) {
        try { reload() } catch (_: Exception) {}
        loading = false
    }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Размножение",
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            TextButton(onClick = { showForm = !showForm }) {
                Text(if (showForm) "Закрыть" else "+ Запись", color = Pasture)
            }
        }

        // активная беременность (последняя без actual_birth)
        val active = records.firstOrNull { it.actualBirth == null }
        active?.let { r ->
            val days = r.expectedBirth?.let { daysUntil(it) }
            Card(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = Pasture.copy(alpha = 0.15f))
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("🤰 Беременна",
                        style = MaterialTheme.typography.titleSmall,
                        color = Pasture, fontWeight = FontWeight.Bold)
                    r.expectedBirth?.let {
                        Text(
                            if (days != null && days >= 0) "Ожидаемый отёл: $it (через $days дн.)"
                            else "Ожидаемый отёл: $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    r.notes?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                try {
                                    Supabase.client.from("breeding_records").update(
                                        mapOf("actual_birth" to today())
                                    ) { filter { eq("id", r.id!!) } }
                                    val isRefreshed = refreshed { reload() }
                                    snackbar.showSnackbar(savedMessage("Отёл зафиксирован", isRefreshed))
                                } catch (e: Exception) {
                                    snackbar.showSnackbar("Ошибка: ${e.message}")
                                }
                            }
                        },
                        shape = MaterialTheme.shapes.medium
                    ) { Text("Отмечить отёл сегодня") }
                }
            }
        }

        if (showForm) {
            Card(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = matingDate, onValueChange = { matingDate = it },
                        label = { Text("Дата случки (ГГГГ-ММ-ДД)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    val mating = parseDate(matingDate)?.toString()
                    val expected = mating?.let { calcExpectedBirth(it, animal.species) }.orEmpty()
                    if (expected.isNotBlank()) {
                        Text("Ожидаемый отёл: $expected " +
                                "(через ${daysUntil(expected) ?: "?"} дн.)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Pasture,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                    OutlinedTextField(
                        value = notes, onValueChange = { notes = it },
                        label = { Text("Заметки (необязательно)") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        shape = MaterialTheme.shapes.medium
                    )
                    Button(
                        enabled = !saving && matingDate.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                        onClick = {
                            scope.launch {
                                if (mating == null) {
                                    snackbar.showSnackbar(DATE_HINT)
                                    return@launch
                                }
                                saving = true
                                try {
                                    Supabase.client.from("breeding_records").insert(
                                        BreedingRecord(
                                            animalId = animal.id!!,
                                            matingDate = mating,
                                            expectedBirth = expected.ifBlank { null },
                                            notes = notes.trim().ifBlank { null }
                                        )
                                    )
                                    matingDate = today(); notes = ""
                                    showForm = false
                                    val isRefreshed = refreshed { reload() }
                                    snackbar.showSnackbar(savedMessage("Случка записана", isRefreshed))
                                } catch (e: Exception) {
                                    snackbar.showSnackbar("Ошибка: ${e.message}")
                                }
                                saving = false
                            }
                        }
                    ) { Text("Сохранить", style = MaterialTheme.typography.labelLarge) }
                }
            }
        }

        if (!loading && records.isNotEmpty()) {
            records.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Случка: ${r.matingDate}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        r.actualBirth?.let {
                            Text("Отёл: $it ✓",
                                style = MaterialTheme.typography.bodySmall, color = Pasture)
                        }
                        r.notes?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    r.expectedBirth?.let {
                        Text("→ $it",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            }
        }
    }
}