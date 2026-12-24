package kz.otar

// null: пол не указан
fun sexLabel(sex: String?): String? = when (sex) {
    "male" -> "самец"
    "female" -> "самка"
    else -> null
}
