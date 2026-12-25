package kz.otar

// Номер для ссылки wa.me: только цифры, с кодом страны. В Казахстане его пишут и как
// 8 701..., и без первой цифры, по такой ссылке WhatsApp продавца не найдёт.
fun whatsAppNumber(phone: String): String {
    val digits = phone.filter { it in '0'..'9' }
    return when {
        phone.trim().startsWith("+") -> digits
        digits.length == 11 && digits.startsWith("8") -> "7" + digits.drop(1)
        digits.length == 10 && digits.startsWith("7") -> "7$digits"
        else -> digits
    }
}
