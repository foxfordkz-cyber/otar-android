package kz.otar

// Чистые расчёты дат без Android, Compose и Supabase. Используются в Breeding.kt
// и VaccineGuide.kt; компилируются также изолированной JVM-проверкой jvm-check/.

import java.util.Calendar

// ─── РАСЧЁТ ОТЁЛА ───────────────────────────────────────────────────────────
// стандартная стельность по видам (дни)
fun gestationDays(species: String) = when (species) {
    "cow"   -> 285
    "sheep" -> 150
    "goat"  -> 150
    "horse" -> 340
    else    -> 285
}

fun calcExpectedBirth(matingDateStr: String, species: String): String {
    return try {
        val parts = matingDateStr.split("-")
        val cal = Calendar.getInstance()
        cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        cal.add(Calendar.DAY_OF_YEAR, gestationDays(species))
        "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    } catch (_: Exception) { "" }
}

data class VaccineStep(
    val ageLabel: String,
    val offsetDays: Int,
    val title: String,
    val note: String
)

val CATTLE_VACCINE_PLAN = listOf(
    VaccineStep("14–30 дней", 20,  "Первичная вакцинация (IBR и др.)",
        "Респираторные инфекции телят. Тип вакцины — по решению ветеринара."),
    VaccineStep("3 месяца", 90,    "Сибирская язва",
        "Повтор через 6 месяцев, далее ежегодно."),
    VaccineStep("4 месяца", 120,   "Ящур (молодняк)",
        "Молодняк с 4 мес, далее по графику региона. Кровь на бруцеллёз."),
    VaccineStep("6 месяцев", 180,  "Исследование на туберкулёз и лейкоз",
        "Плановое диагностическое исследование."),
    VaccineStep("9 месяцев", 270,  "Сибирская язва — ревакцинация",
        "Повтор после первой прививки, далее ежегодно."),
    VaccineStep("12 месяцев", 365, "Ящур + сибирская язва (годовые)",
        "Взрослые: ящур 2 раза в год, сибирская язва 1 раз в год."),
)

fun dateFromBirth(birthDate: String, offsetDays: Int): String? = try {
    val p = birthDate.split("-")
    val cal = Calendar.getInstance()
    cal.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt())
    cal.add(Calendar.DAY_OF_YEAR, offsetDays)
    "%04d-%02d-%02d".format(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
} catch (_: Exception) { null }
