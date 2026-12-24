package kz.otar

import java.math.BigDecimal
import java.math.RoundingMode

// Дробную часть отделяют и запятой, и точкой. Выбросить незнакомый знак нельзя:
// 45,5 кг превратится в 455 кг, а 1500,50 ₸ в 150050 ₸.

// Что остаётся в поле при вводе: цифры, один разделитель и две цифры после него.
fun decimalInput(text: String): String {
    val kept = StringBuilder()
    var fraction = -1 // сколько цифр уже есть после разделителя; -1 — его ещё не было
    for (c in text) {
        if (c in '0'..'9') {
            if (fraction == 2) continue
            if (fraction >= 0) fraction++
            kept.append(c)
        } else if ((c == ',' || c == '.') && fraction < 0) {
            fraction = 0
            kept.append(c)
        }
    }
    return kept.toString()
}

fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

// число для поля и для показа: 450, 45,5
fun decimalText(value: Double): String =
    BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        .toPlainString().replace('.', ',')

// Сумма целиком: 1500 ₸, 1500,50 ₸. Если отбрасывать тиыны, доходы минус расходы
// на экране не равны балансу.
fun formatTenge(amount: Double): String {
    val exact = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)
    val isWhole = exact.stripTrailingZeros().scale() <= 0
    return (if (isWhole) exact.setScale(0) else exact).toPlainString().replace('.', ',') + " ₸"
}

// null: сумма ещё не загружена. Ноль на её месте читается как настоящий баланс.
fun tengeOrDash(amount: Double?): String = amount?.let(::formatTenge) ?: "—"
