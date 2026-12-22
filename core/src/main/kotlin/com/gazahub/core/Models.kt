package com.gazahub.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

data class AuthUser(
    val id: Int,
    val name: String,
    val email: String?,
    val phone: String?,
    val role: String,
    val appRole: String,
) {
    val isAdmin get() = appRole == "admin"

    companion object {
        fun from(j: JsonObject) = AuthUser(
            id = j.int("id"),
            name = j.str("name"),
            email = j.raw("email"),
            phone = j.raw("phone"),
            role = j.str("role", ""),
            appRole = j.str("app_role", "subscriber"),
        )
    }
}

/**
 * The hub the user picked before signing in. An empty [slug] means the server
 * runs a single hub, so nothing needs to be sent at login.
 */
data class HubChoice(val slug: String, val name: String = "", val logoUrl: String? = null) {
    val isSingle get() = slug.isEmpty()

    fun encode(): String = jsonOf("slug" to slug, "name" to name, "logo_url" to logoUrl).toString()

    companion object {
        fun from(j: JsonObject) = HubChoice(
            slug = j.str("slug", ""),
            name = j.str("name", ""),
            logoUrl = j.str("logo_url", "").ifEmpty { null },
        )

        fun decode(s: String?): HubChoice? =
            if (s.isNullOrEmpty()) null
            else runCatching { from(Json.parseToJsonElement(s) as JsonObject) }.getOrNull()
    }
}

/** `GET /hubs` result: [multiHub] false means a single-hub server. */
data class HubList(val multiHub: Boolean, val hubs: List<HubChoice>) {
    companion object {
        fun from(j: JsonObject) = HubList(j.flag("multi_hub"), j.list("hubs").map(HubChoice::from))
    }
}

/** Hub identity served by `GET /api/v1/branding` (public, no token). */
data class Branding(val hubName: String, val logoUrl: String? = null) {
    companion object {
        val Fallback = Branding("غزة هب")

        fun from(j: JsonObject) = Branding(
            hubName = j.str("hub_name", "").trim().ifEmpty { Fallback.hubName },
            logoUrl = j.str("logo_url", "").trim().ifEmpty { null },
        )
    }
}

/** One row of `GET /notifications`. */
data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val data: Map<String, String>,
    val createdAt: String,
    val read: Boolean = false,
) {
    fun toJsonObject() = jsonOf(
        "id" to id, "title" to title, "body" to body,
        "data" to data, "created_at" to createdAt, "read" to read,
    )

    companion object {
        fun from(j: JsonObject) = AppNotification(
            id = j.str("id", ""),
            title = j.str("title", "إشعار"),
            body = j.str("body", ""),
            data = j.obj("data").mapValues { it.value.text().orEmpty() },
            createdAt = j.str("created_at", ""),
            read = j.flag("read"),
        )
    }
}

/** Plain-text version of a receipt (copy / paste into WhatsApp, etc.). */
fun receiptText(inv: JsonObject, hub: String): String = buildString {
    appendLine(hub)
    appendLine("إيصال رقم: ${inv.str("number")}")
    appendLine("التاريخ: ${dateOnly(inv.raw("date"))}")
    appendLine("العميل: ${inv.str("subscriberName")}")
    appendLine("------------------------")
    inv.list("items").forEach {
        appendLine(
            "${it.str("description")}  ${number(it.num("qty"))} × " +
                "${money(it.num("unitPrice"))} = ${money(it.num("total"))}",
        )
    }
    appendLine("------------------------")
    if (inv.num("discountAmount") > 0) appendLine("الخصم: ${money(inv.num("discountAmount"))}")
    appendLine("الإجمالي: ${money(inv.num("totalAmount"))}")
    appendLine("المدفوع: ${money(inv.num("paidAmount"))}")
    if (inv.num("remainingAmount") > 0) appendLine("المتبقي: ${money(inv.num("remainingAmount"))}")
    appendLine("طريقة الدفع: ${inv.str("paymentMethodLabel")}")
}.trimEnd()
