package com.gazahub.core

import java.net.URLEncoder

/*
 * Trial payment gateway: Stripe's hosted page in TEST mode, opened through a Payment Link.
 *
 * The app holds no Stripe key and never sees card data. Only test links are accepted,
 * so a build can't take real money. Nothing here marks an invoice as paid: that needs
 * a webhook on the server.
 */

private val TEST_LINK = Regex("""https://buy\.stripe\.com/test_[A-Za-z0-9]+""")

fun isStripeTestLink(link: String): Boolean = TEST_LINK.matches(link)

/** The checkout address for [link], or null when it isn't a Stripe test Payment Link. */
fun stripeCheckoutUrl(link: String, customerId: Int, email: String? = null): String? {
    if (!isStripeTestLink(link)) return null
    val query = buildList {
        // Lets the payment be matched to the account in the Stripe dashboard.
        add("client_reference_id" to "customer-$customerId")
        if (!email.isNullOrBlank()) add("prefilled_email" to email)
    }
    return link + query.joinToString("&", prefix = "?") { (k, v) ->
        "$k=${URLEncoder.encode(v, "UTF-8")}"
    }
}
