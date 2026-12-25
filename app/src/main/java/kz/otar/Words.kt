package kz.otar

// 1 голова, 2 головы, 5 голов, 11 голов, 21 голова
fun plural(n: Int, one: String, few: String, many: String): String = when {
    n % 100 in 11..14 -> many
    n % 10 == 1 -> one
    n % 10 in 2..4 -> few
    else -> many
}

fun counted(n: Int, one: String, few: String, many: String) = "$n ${plural(n, one, few, many)}"

// null: пол не указан
fun sexLabel(sex: String?): String? = when (sex) {
    "male" -> "самец"
    "female" -> "самка"
    else -> null
}
