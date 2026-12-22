package com.gazahub.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun json(s: String) = Json.parseToJsonElement(s) as JsonObject

class CoreTest {
    @Test fun dateTimeUses12HourClock() {
        assertEquals("2026-12-03 3:59 مساءً", dateTime("2026-12-03T15:59:00.000Z"))
        assertEquals("2026-12-03 12:05 صباحاً", dateTime("2026-12-03 00:05:07"))
        assertEquals("2026-12-03 12:30 مساءً", dateTime("2026-12-03 12:30"))
        assertEquals("2026-12-03 3:59 مساءً", dateTime("2026-12-03 3:59 مساءً"))
        assertEquals("-", dateTime(null))
    }

    @Test fun formattingHelpers() {
        assertEquals("1,234.50 ₪", money(1234.5))
        assertEquals("12.5", number(12.5))
        assertEquals("2026-12-03", dateOnly("2026-12-03T10:00:00Z"))
        assertEquals("2 س 5 د", minutesLabel(125.0))
        assertEquals("مدفوعة", label("paid"))
        assertEquals("-", label(null))
    }

    @Test fun tolerantJsonAccessors() {
        val j = json("""{"a":"12.5","b":null,"c":"","d":1,"items":[{"x":1},2]}""")
        assertEquals(12.5, j.num("a"), 0.0)
        assertEquals(0.0, j.num("b"), 0.0)
        assertEquals("-", j.str("c"))
        assertTrue(j.flag("d"))
        assertFalse(j.has("b"))
        assertEquals(1, j.list("items").size)
    }

    @Test fun baseUrlIsNormalized() {
        assertEquals("https://example.com", normalizeBaseUrl("example.com/"))
        assertEquals("http://10.0.2.2:8000", normalizeBaseUrl("http://10.0.2.2:8000/api/v1"))
        assertEquals(DEFAULT_BASE_URL, normalizeBaseUrl("  "))
    }

    @Test fun laravelValidationErrors() {
        val e = ApiException.fromResponse(
            422,
            json("""{"message":"The given data was invalid.","errors":{"login":["Invalid credentials."]}}"""),
        )
        assertEquals("Invalid credentials.", e.message)
        assertEquals(listOf("Invalid credentials."), e.fieldErrors["login"])
        assertTrue(ApiException.fromResponse(401, json("""{"message":"Unauthenticated."}""")).isUnauthorized)
    }

    @Test fun models() {
        assertTrue(AuthUser.from(json("""{"id":3,"name":"علي","app_role":"admin"}""")).isAdmin)
        assertFalse(AuthUser.from(json("""{"id":1,"name":"x"}""")).isAdmin)

        val hub = HubChoice("hub-a", "هب أ", "https://x/l.png")
        assertEquals(hub, HubChoice.decode(hub.encode()))
        assertNull(HubChoice.decode(null))
        assertTrue(HubChoice("").isSingle)

        val hubs = HubList.from(
            json("""{"multi_hub":true,"hubs":[{"slug":"a","name":"A"},{"slug":"b","name":"B","logo_url":""}]}"""),
        )
        assertTrue(hubs.multiHub)
        assertNull(hubs.hubs[1].logoUrl)

        val b = Branding.from(json("""{"hub_name":"","logo_url":""}"""))
        assertEquals(Branding.Fallback.hubName, b.hubName)
        assertNull(b.logoUrl)

        val n = AppNotification.from(json("""{"id":7,"title":"طلب جديد","data":{"order_id":5},"read":false}"""))
        assertEquals("5", n.data["order_id"])
        assertEquals(n, AppNotification.from(n.toJsonObject()))
    }

    @Test fun receiptListsItemsAndHidesZeroRemaining() {
        val t = receiptText(
            json(
                """{"number":"INV-1","date":"2026-01-02","subscriberName":"علي",
                "items":[{"description":"شاي","qty":2,"unitPrice":3,"total":6}],
                "totalAmount":6,"paidAmount":6,"remainingAmount":0,"paymentMethodLabel":"نقداً"}""",
            ),
            "هب",
        )
        assertTrue("INV-1" in t)
        assertTrue("شاي" in t)
        assertFalse("المتبقي" in t)
    }
}
