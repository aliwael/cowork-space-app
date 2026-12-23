package com.gazahub.app

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gazahub.core.HubChoice
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

/** Walks every screen of both roles against a fake server. */
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    @get:Rule val ui = createEmptyComposeRule()

    private val server = MockWebServer()
    private val requests = CopyOnWriteArrayList<String>()
    private var activity: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty().substringBefore('?').removePrefix("/api/v1")
                requests.add("${request.method} $path")
                val body = request.body.readUtf8()
                val admin = request.getHeader("Authorization") != "Bearer sub"
                // An account with two-factor: the password alone is not enough.
                if (path == "/auth/login" && "\"login\":\"two\"" in body && "\"code\":\"123456\"" !in body) {
                    return MockResponse().setResponseCode(422).setHeader("Content-Type", "application/json")
                        .setBody("""{"message":"x","errors":{"code":["أدخل الرمز"]}}""")
                }
                return MockResponse().setHeader("Content-Type", "application/json")
                    .setBody(respond(path, body, admin))
            }
        }
        server.start()
        val app = instrumentation.targetContext.applicationContext as GazaHubApp
        instrumentation.runOnMainSync {
            app.session.logout()
        }
        instrumentation.waitForIdleSync()
        instrumentation.runOnMainSync {
            app.session.setBaseUrl("http://127.0.0.1:${server.port}")
            app.session.selectHub(HubChoice(""))
        }
    }

    @After fun tearDown() {
        activity?.close()
        server.shutdown()
    }

    // ---- helpers ------------------------------------------------------------

    /** Waits for a node, scrolling lazy lists to it the way a user would. */
    private fun await(matcher: SemanticsMatcher) {
        val deadline = SystemClock.uptimeMillis() + 20_000
        while (SystemClock.uptimeMillis() < deadline) {
            ui.waitForIdle()
            if (ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()) return
            val lists = ui.onAllNodes(hasScrollToNodeAction())
            repeat(lists.fetchSemanticsNodes().size) { i ->
                // Fails when this list doesn't contain the node: try the next one.
                runCatching { lists[i].performScrollToNode(matcher) }
            }
            SystemClock.sleep(200)
        }
        val shown = ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
            .fetchSemanticsNodes()
            .flatMap { it.config[SemanticsProperties.Text] }
            .joinToString(" | ") { it.text }
        throw AssertionError(
            "Never saw ${matcher.description}. On screen: $shown. Last requests: ${requests.takeLast(5)}",
        )
    }

    private fun see(text: String) = await(hasText(text, substring = true))

    /**
     * Invokes the control's click action instead of touching a screen position, so the
     * result doesn't depend on the emulator's screen size or a passing snackbar.
     */
    private fun tap(matcher: SemanticsMatcher) {
        val target = matcher and isEnabled()
        fun click() {
            await(target)
            ui.onAllNodes(target).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        }
        // A server reply can redraw the list between finding the node and clicking it.
        if (runCatching { click() }.isFailure) {
            SystemClock.sleep(1_000)
            click()
        }
        ui.waitForIdle()
    }

    private fun tap(text: String) = tap(hasText(text, substring = true) and hasClickAction())

    /** The same text can also be on the screen behind a dialog; a user can only reach the dialog. */
    private fun tapInDialog(text: String) =
        tap(hasText(text, substring = true) and hasClickAction() and hasAnyAncestor(isDialog()))

    private fun tab(label: String) = tap(hasText(label) and isSelectable())

    private fun back() {
        ui.waitForIdle()
        Espresso.pressBack()
        ui.waitForIdle()
    }

    private fun signIn(login: String) {
        activity = ActivityScenario.launch(MainActivity::class.java)
        see("سجّل دخولك")
        ui.onNode(hasSetTextAction() and hasText("البريد الإلكتروني أو رقم الهاتف")).performTextReplacement(login)
        ui.waitForIdle()
        ui.onNode(hasSetTextAction() and hasText("كلمة المرور")).performTextReplacement("secret123")
        ui.waitForIdle()
        Espresso.closeSoftKeyboard()
        tap("تسجيل الدخول")
    }

    // ---- tests --------------------------------------------------------------

    @Test fun adminScreens() {
        signIn("admin")
        see("إيرادات اليوم")

        tab("الجلسات")
        tap("سامي")
        see("إنهاء وتحصيل")
        tap("إنهاء وتحصيل")
        see("إنهاء الجلسة وتحصيل الفاتورة")
        back()
        see("إيقاف مؤقت")
        back()
        tap("جلسة جديدة")
        tapInDialog("سامي")
        see("اختر المقعد")
        back()

        tab("الكاشير")
        tap("قهوة")
        tap("اختر العميل")
        tapInDialog("سامي")
        tap("إتمام البيع")
        see("تأكيد البيع")
        tap("تأكيد البيع")
        see("إيصال بيع")
        assertEquals(1, requests.count { it == "POST /admin/finance/pos/checkout" })
        back()

        tab("المشتركون")
        tap("سامي")
        see("الرصيد المستحق")
        tap("تسجيل دفعة")
        see("المبلغ")
        back()
        back()
        tap("مشترك جديد")
        see("الباقة (اختياري)")
        back()

        tab("المزيد")
        val pages = listOf(
            "طلبات المنتجات" to "طلب #7",
            "لوحة المالية" to "أعلى المدينين",
            "الفواتير" to "INV-1",
            "التحصيل والمدينون" to "متأخر",
            "العملاء" to "سامي",
            "المقاعد" to "A1",
            "الباقات" to "شهرية",
            "المنتجات والمخزون" to "المخزون",
            "الاشتراكات" to "شهرية",
            "تذاكر الدعم" to "TK-1",
            "طلبات الخدمة" to "ترقية",
            "تغيير كلمة المرور" to "كلمة المرور الحالية",
        )
        for ((entry, expected) in pages) {
            tap(entry)
            see(expected)
            back()
        }
    }

    @Test fun subscriberScreens() {
        signIn("sub")
        see("أهلاً")
        tap("الدفع الإلكتروني")
        see("وضع تجريبي")
        back()

        tap("اطلب منتجاً")
        tap("أضف")
        tap("مراجعة الطلب")
        tap("إرسال الطلب")
        see("أهلاً")
        assertEquals(1, requests.count { it == "POST /portal/orders" })

        tap("طلباتي")
        tap("طلب #7")
        see("إلغاء الطلب")
        back()
        back()

        tab("الفواتير")
        tap("INV-1")
        see("البنود")
        back()
        tab("الاستهلاك")
        see("سجل الجلسات")
        tab("الدعم")
        tap("TK-1")
        see("الردود")
        back()
        tap("تذكرة جديدة")
        see("وصف المشكلة")
        back()
        tab("حسابي")
        see("الجامعة")
        tap("تعديل البيانات")
        see("حفظ")
        back()
    }

    @Test fun twoFactorAccountIsAskedForACode() {
        signIn("two")
        see("رمز التحقق")
        ui.onNode(hasSetTextAction() and hasText("رمز التحقق")).performTextReplacement("123456")
        Espresso.closeSoftKeyboard()
        tap("تسجيل الدخول")
        see("إيرادات اليوم")
    }

    // ---- fake data -------------------------------------------------------------

    private fun page(vararg rows: String) = """{"data":[${rows.joinToString()}],"current_page":1,"last_page":1,"total":1}"""

    private fun respond(path: String, body: String, admin: Boolean): String {
        val customer = """{"id":3,"name":"سامي","phone":"0590000000","debt_balance":5}"""
        val order = """{"id":7,"status":"pending","total_amount":"9","created_at":"2026-12-01T10:00:00Z",
            "customer":$customer,"items":[{"name":"كولا","quantity":3,"unit_price":"3","total":"9"}]}"""
        val session = """{"id":4,"status":"active","start_time":"2026-12-01 09:00:00","elapsed_minutes":65,
            "customer":$customer,"seat":{"seat_number":"A1"}}"""
        val invoice = """{"id":1,"number":"INV-1","invoice_number":"INV-1","subscriberName":"سامي","status":"paid",
            "date":"2026-12-01","invoice_date":"2026-12-01","totalAmount":9,"total_amount":9,"paidAmount":9,
            "items":[{"description":"شاي","qty":1,"quantity":1,"unitPrice":9,"unit_price":9,"total":9}]}"""
        val ticket = """{"id":2,"ticket_number":"TK-1","subject":"انقطاع","status":"open","priority":"high",
            "customer":$customer,"replies":[{"body":"أهلا","user":{"name":"الدعم"},"created_at":"2026-12-01 10:00"}]}"""
        val plan = """{"id":1,"name":"شهرية","price":100,"duration_value":30,"duration_unit":"يوم"}"""
        return when {
            path == "/auth/login" -> {
                val sub = "\"login\":\"sub\"" in body
                """{"token":"${if (sub) "sub" else "admin"}","user":${user(!sub)}}"""
            }
            path == "/auth/me" -> """{"user":${user(admin)}}"""
            path == "/branding" -> """{"branding":{"hub_name":"هب التجربة"}}"""
            path == "/notifications" -> """{"notifications":[]}"""
            path == "/admin/overview" -> """{"revenue_today":10,"seats":{"total":4,"available":2}}"""
            path == "/admin/sessions" -> page(session)
            path == "/admin/sessions/4" -> """{"session":$session,"elapsed_minutes":65}"""
            path == "/admin/customers" -> page(customer)
            path == "/admin/seats" -> """{"seats":[{"id":1,"seat_number":"A1","current_status":"available"}]}"""
            path == "/admin/plans" -> """{"plans":[$plan]}"""
            path == "/admin/products" -> page("""{"name":"كولا","current_quantity":1,"low_stock_alert":2}""")
            path == "/admin/subscriptions" -> page("""{"status":"active","customer":$customer,"plan":$plan}""")
            path == "/admin/tickets" || path == "/portal/tickets" -> page(ticket)
            path.endsWith("/tickets/2") -> """{"ticket":$ticket}"""
            path == "/admin/service-requests" -> page("""{"id":1,"type":"upgrade","status":"pending","subject":"x"}""")
            path == "/admin/orders" || path == "/portal/orders" -> page(order)
            path.endsWith("/orders/7") -> """{"order":$order}"""
            path == "/admin/finance/pos/catalog" ->
                """{"catalog":{"hospitality":[{"id":"p1","db_id":1,"name":"قهوة","price":5,"category":"مشروبات"}]}}"""
            path == "/admin/finance/pos/checkout" -> """{"message":"تم البيع","invoice":$invoice}"""
            path == "/admin/finance/bank-accounts" -> """{"bank_accounts":[]}"""
            path == "/admin/finance/subscribers" ->
                """{"subscribers":[{"id":3,"name":"سامي","phone":"059","dueBalance":5}]}"""
            path == "/admin/finance/subscribers/3" -> """{"subscriber":{"name":"سامي","dueBalance":5},
                "subscriptions":[],"invoices":[$invoice],"unbilled_items":[{"id":1,"description":"ماء","amount":1}]}"""
            path == "/admin/finance/dashboard" -> """{"metrics":{},"topDebtors":[$customer],
                "chartMonths":[{"label":"12","collections":5,"expenses":1}]}"""
            path == "/admin/finance/invoices" -> """{"invoices":[$invoice],"current_page":1,"last_page":1}"""
            path == "/admin/finance/collections" -> """{"debtors":[{"id":3,"name":"سامي","dueBalance":5}]}"""
            path == "/portal/dashboard" -> """{"stats":{"balance":5},"recent_invoices":[$invoice]}"""
            path == "/portal/finance" -> """{"invoices":[$invoice],"pagination":{"current_page":1,"last_page":1}}"""
            path == "/portal/invoices/1" -> """{"invoice":$invoice}"""
            path == "/portal/usage" -> """{"subscriptions":[],"sessions":[]}"""
            path == "/portal/catalog" -> """{"products":[{"id":1,"name":"كولا","price":3,"in_stock":5}]}"""
            path == "/portal/profile" -> """{"customer":$customer}"""
            else -> """{"message":"ok"}"""
        }
    }

    private fun user(admin: Boolean) =
        """{"id":${if (admin) 1 else 2},"name":"تجربة","app_role":"${if (admin) "admin" else "subscriber"}"}"""
}
