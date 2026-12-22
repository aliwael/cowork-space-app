package com.gazahub.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * The backend responses are read as loose JSON objects (field names differ between
 * the portal, admin and finance controllers), with tolerant accessors.
 */

val EmptyJson = JsonObject(emptyMap())

/** The value as text, or null when missing / JSON null. */
fun JsonObject.raw(key: String): String? = this[key].text()

fun JsonElement?.text(): String? = when (this) {
    null, JsonNull -> null
    is JsonPrimitive -> content
    else -> toString()
}

/** Text, or [fallback] when missing or empty. */
fun JsonObject.str(key: String, fallback: String = "-"): String =
    raw(key).let { if (it.isNullOrEmpty()) fallback else it }

/** First non-empty value among [keys] (camelCase vs snake_case endpoints). */
fun JsonObject.firstOf(vararg keys: String, fallback: String = "-"): String =
    keys.firstNotNullOfOrNull { raw(it)?.takeIf(String::isNotEmpty) } ?: fallback

fun JsonObject.num(key: String): Double = raw(key)?.trim()?.toDoubleOrNull() ?: 0.0
fun JsonObject.int(key: String): Int = num(key).toInt()

/** True only for a JSON `true` / `1`. */
fun JsonObject.flag(key: String): Boolean = raw(key).let { it == "true" || it == "1" }

/** True when the key holds something other than null. */
fun JsonObject.has(key: String): Boolean = this[key].let { it != null && it != JsonNull }

fun JsonObject.obj(key: String): JsonObject = this[key] as? JsonObject ?: EmptyJson
fun JsonObject.objOrNull(key: String): JsonObject? = this[key] as? JsonObject
fun JsonObject.list(key: String): List<JsonObject> =
    (this[key] as? JsonArray)?.filterIsInstance<JsonObject>() ?: emptyList()

/** Builds a request body from plain Kotlin values. */
fun jsonOf(vararg pairs: Pair<String, Any?>): JsonObject =
    JsonObject(pairs.associate { it.first to it.second.toJson() })

fun Any?.toJson(): JsonElement = when (this) {
    null -> JsonNull
    is JsonElement -> this
    is String -> JsonPrimitive(this)
    is Number -> JsonPrimitive(this)
    is Boolean -> JsonPrimitive(this)
    is Map<*, *> -> JsonObject(entries.associate { "${it.key}" to it.value.toJson() })
    is Iterable<*> -> JsonArray(map { it.toJson() })
    else -> JsonPrimitive(toString())
}
