package com.gazahub.core

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

const val CURRENCY = "₪"

private fun decimal(pattern: String, v: Double): String =
    DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        .apply { roundingMode = RoundingMode.HALF_UP }
        .format(v)

fun money(v: Double): String = "${decimal("#,##0.00", v)} $CURRENCY"
fun number(v: Double): String = decimal("#,##0.##", v)

fun dateOnly(v: String?): String = when {
    v.isNullOrEmpty() -> "-"
    v.length >= 10 -> v.substring(0, 10)
    else -> v
}

private val DATE_TIME = Regex("""^(\d{4}-\d{2}-\d{2})[T ](\d{1,2}):(\d{2})""")

/**
 * "2026-12-03T15:59:00.000Z" / "2026-12-03 15:59:07" -> "2026-12-03 3:59 مساءً".
 * Strings that already carry a 12-hour label (server-formatted) pass through.
 */
fun dateTime(v: String?): String {
    if (v.isNullOrEmpty()) return "-"
    val m = DATE_TIME.find(v)
    if (m == null || "صباحاً" in v || "مساءً" in v) {
        return v.replaceFirst('T', ' ').substringBefore('.')
    }
    val (date, hour, minutes) = m.destructured
    return "$date ${clock12(hour.toInt(), minutes)}"
}

fun clock12(hour24: Int, minutes: String): String {
    val h = if (hour24 % 12 == 0) 12 else hour24 % 12
    return "$h:$minutes ${if (hour24 < 12) "صباحاً" else "مساءً"}"
}

fun minutesLabel(minutes: Double): String {
    val v = Math.round(minutes)
    val h = v / 60
    val r = v % 60
    return if (h > 0) "$h س $r د" else "$r د"
}

val paymentLabels = mapOf(
    "cash" to "نقداً",
    "card" to "بطاقة",
    "bank_transfer" to "تحويل بنكي",
    "wallet" to "رصيد المحفظة",
    "debt" to "ذمة (دين)",
    "account" to "على الحساب",
    "bank_of_palestine" to "بنك فلسطين",
    "jawwal_pay" to "جوال باي",
    "palpay" to "بال باي",
)

val statusLabels = mapOf(
    "active" to "نشط",
    "inactive" to "غير نشط",
    "paused" to "متوقف مؤقتاً",
    "completed" to "مكتمل",
    "ended" to "منتهية",
    "expired" to "منتهي",
    "cancelled" to "ملغاة",
    "paid" to "مدفوعة",
    "unpaid" to "غير مدفوعة",
    "partial" to "مدفوعة جزئياً",
    "draft" to "مسودة",
    "issued" to "صادرة",
    "open" to "مفتوحة",
    "in_progress" to "قيد المعالجة",
    "waiting" to "بانتظار الرد",
    "resolved" to "تم الحل",
    "closed" to "مغلقة",
    "pending" to "قيد الانتظار",
    "accepted" to "مقبول",
    "preparing" to "قيد التحضير",
    "ready" to "جاهز",
    "delivered" to "تم التسليم",
    "approved" to "موافق عليه",
    "rejected" to "مرفوض",
    "available" to "متاح",
    "occupied" to "مشغول",
    "reserved" to "محجوز",
    "maintenance" to "صيانة",
    "low" to "منخفضة",
    "medium" to "متوسطة",
    "high" to "عالية",
    "urgent" to "عاجلة",
)

val serviceTypeLabels = mapOf(
    "new_connection" to "اشتراك جديد",
    "upgrade" to "ترقية الباقة",
    "downgrade" to "تخفيض الباقة",
    "relocation" to "نقل الخدمة",
    "termination" to "إنهاء الخدمة",
)

fun label(key: String?, map: Map<String, String> = statusLabels): String =
    map[key] ?: if (key.isNullOrEmpty()) "-" else key
