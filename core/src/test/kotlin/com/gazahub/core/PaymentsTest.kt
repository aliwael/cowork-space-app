package com.gazahub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentsTest {
    @Test fun buildsCheckoutUrlForTestLinks() {
        assertEquals(
            "https://buy.stripe.com/test_abc123?client_reference_id=customer-7&prefilled_email=a%2Bb%40x.com",
            stripeCheckoutUrl("https://buy.stripe.com/test_abc123", 7, "a+b@x.com"),
        )
    }

    @Test fun refusesLiveOrForeignLinks() {
        listOf(
            "",
            "https://buy.stripe.com/abc123",
            "http://buy.stripe.com/test_abc",
            "https://buy.stripe.com.evil.com/test_abc",
            "https://evil.com/?https://buy.stripe.com/test_abc",
            "https://buy.stripe.com/test_abc?x=1",
        ).forEach { assertNull(it, stripeCheckoutUrl(it, 1)) }
    }
}
