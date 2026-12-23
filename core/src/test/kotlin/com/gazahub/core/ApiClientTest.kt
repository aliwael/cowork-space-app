package com.gazahub.core

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class ApiClientTest {
    private val server = MockWebServer()
    private var token: String? = "t0k"
    private var unauthorized = 0
    private var changed = 0
    private lateinit var api: ApiClient

    @Before fun start() {
        server.start()
        api = ApiClient(object : Credentials {
            override fun baseUrl() = server.url("/").toString().trimEnd('/')
            override fun token() = this@ApiClientTest.token
        })
        api.onUnauthorized = { unauthorized++ }
        api.onChanged = { changed++ }
    }

    @After fun stop() = server.shutdown()

    @Test fun sendsTokenAndSkipsEmptyQueryValues() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"data":[]}"""))
        api.get("/admin/sessions", mapOf("page" to 2, "search" to "", "status" to null))
        val r = server.takeRequest()
        assertEquals("/api/v1/admin/sessions?page=2", r.path)
        assertEquals("Bearer t0k", r.getHeader("Authorization"))
        assertEquals("application/json", r.getHeader("Accept"))
        assertEquals(0, changed)
    }

    @Test fun writesSendJsonAndMarkDataStale() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"message":"ok"}"""))
        server.enqueue(MockResponse().setBody("""{}"""))
        api.post("/admin/sessions", jsonOf("customer_id" to 4, "seat_id" to 9))
        assertEquals("""{"customer_id":4,"seat_id":9}""", server.takeRequest().body.readUtf8())
        api.post("/notifications/read-all")
        assertEquals(1, changed)
    }

    @Test fun unauthorizedSignsOutExceptOnLogin() {
        repeat(2) { server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"no"}""")) }
        assertThrows(ApiException::class.java) { runBlocking { api.post("/auth/login") } }
        assertEquals(0, unauthorized)
        assertThrows(ApiException::class.java) { runBlocking { api.get("/auth/me") } }
        assertEquals(1, unauthorized)
    }

    @Test fun refusesRedirectToAnotherHost() {
        val elsewhere = server.url("/x").newBuilder()
            .host(if (server.hostName == "127.0.0.1") "localhost" else "127.0.0.1").build()
        server.enqueue(MockResponse().setResponseCode(307).setHeader("Location", elsewhere))
        server.enqueue(MockResponse().setBody("{}"))
        assertThrows(ApiException::class.java) {
            runBlocking { api.post("/auth/login", jsonOf("password" to "p")) }
        }
        assertEquals(1, server.requestCount)
    }

    @Test fun refusesCredentialsInTheServerAddress() {
        val client = ApiClient(object : Credentials {
            override fun baseUrl() = "https://trusted.example@evil.example"
            override fun token(): String? = null
        })
        assertThrows(ApiException::class.java) { runBlocking { client.get("/hubs") } }
    }

    @Test fun nonJsonErrorKeepsStatusCode() {
        server.enqueue(MockResponse().setResponseCode(500).setBody("<html>"))
        val e = assertThrows(ApiException::class.java) { runBlocking { api.get("/x") } }
        assertEquals(500, e.statusCode)
    }
}
