package com.gazahub.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventSeat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.gazahub.app.BuildConfig
import com.gazahub.core.AuthUser
import com.gazahub.core.dateOnly
import com.gazahub.core.int
import com.gazahub.core.jsonOf
import com.gazahub.core.label
import com.gazahub.core.list
import com.gazahub.core.minutesLabel
import com.gazahub.core.money
import com.gazahub.core.num
import com.gazahub.core.number
import com.gazahub.core.obj
import com.gazahub.core.objOrNull
import com.gazahub.core.paymentLabels
import com.gazahub.core.raw
import com.gazahub.core.str
import com.gazahub.core.stripeCheckoutUrl
import kotlinx.serialization.json.JsonObject

data class Tab(val title: String, val label: String, val icon: ImageVector)

/** Bottom-navigation frame shared by both roles; each tab keeps its own UI state. */
@Composable
fun TabShell(tabs: List<Tab>, actions: @Composable () -> Unit, content: @Composable (Int) -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val states = rememberSaveableStateHolder()
    Scaffold(
        topBar = { AppBar(tabs[index].title, actions = actions) },
        containerColor = AppColors.Background,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                tabs.forEachIndexed { i, tab ->
                    NavigationBarItem(
                        selected = i == index,
                        onClick = { index = i },
                        icon = { Icon(tab.icon, null) },
                        label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { states.SaveableStateProvider(index) { content(index) } }
    }
}

@Composable
fun PortalShell(user: AuthUser) {
    TabShell(
        listOf(
            Tab("الرئيسية", "الرئيسية", Icons.Outlined.Home),
            Tab("الفواتير", "الفواتير", Icons.Outlined.Receipt),
            Tab("الاستهلاك", "الاستهلاك", Icons.Outlined.Schedule),
            Tab("الدعم", "الدعم", Icons.Outlined.SupportAgent),
            Tab("حسابي", "حسابي", Icons.Outlined.Person),
        ),
        actions = { NotificationsBell() },
    ) {
        when (it) {
            0 -> PortalHome(user)
            1 -> PortalInvoices()
            2 -> PortalUsage()
            3 -> PortalSupport()
            else -> PortalAccount()
        }
    }
}

@Composable
private fun InvoiceTile(inv: JsonObject) {
    val nav = LocalNav.current
    val status = inv.raw("status")
    AppCard(onClick = { nav.navigate("invoice/${inv.int("id")}") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Outlined.Receipt)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Bold(inv.str("invoice_number"))
                Muted("${dateOnly(inv.raw("invoice_date"))} • ${label(inv.raw("payment_method"), paymentLabels)}")
            }
            Column(horizontalAlignment = Alignment.End) {
                Bold(money(inv.num("total_amount")))
                StatusChip(label(status), statusColor(status))
            }
        }
    }
}

@Composable
private fun PortalHome(user: AuthUser) {
    val api = LocalSession.current.api
    val nav = LocalNav.current
    val load = rememberLoad("portalHome") { api.get("/portal/dashboard") }
    LoadBox(load) { d ->
        val stats = d.obj("stats")
        val sub = d.objOrNull("active_subscription")
        val running = d.objOrNull("active_session")
        val invoices = d.list("recent_invoices")
        PageList {
            item {
                GradientHeader {
                    Text("أهلاً ${user.name}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Text("الرصيد المستحق", color = Color.White.copy(alpha = .8f), fontWeight = FontWeight.SemiBold)
                    Text(money(stats.num("balance")), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                }
            }
            item {
                StatGrid(
                    listOf(
                        Stat("إجمالي الجلسات", number(stats.num("total_sessions")), Icons.Outlined.Timer),
                        Stat("إجمالي المدفوعات", money(stats.num("total_spent")), Icons.Outlined.Payments, AppColors.Success),
                    ),
                )
            }
            item {
                PrimaryButton("الدفع الإلكتروني (تجريبي)", { nav.navigate("pay") }, icon = Icons.Outlined.CreditCard)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        "اطلب منتجاً", { nav.navigate("catalog") }, Modifier.weight(1f),
                        icon = Icons.Default.AddShoppingCart, color = AppColors.Success,
                    )
                    SecondaryButton("طلباتي", { nav.navigate("myorders") }, Modifier.weight(1f), icon = Icons.Outlined.Receipt)
                }
            }
            item { SectionTitle("الاشتراك الحالي") }
            item {
                AppCard {
                    if (sub == null) {
                        Muted("لا يوجد اشتراك نشط", 14)
                    } else {
                        InfoRow("الباقة", sub.str("plan_name"), bold = true)
                        InfoRow("المقعد", sub.str("seat_number"))
                        InfoRow("الساعات المتبقية", sub.str("remaining_hours"))
                        InfoRow("ينتهي في", dateOnly(sub.raw("end_date")))
                    }
                }
            }
            if (running != null) {
                item { SectionTitle("جلسة جارية الآن") }
                item {
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Wifi, null, tint = AppColors.Success)
                            Spacer(Modifier.width(12.dp))
                            Bold("المقعد ${running.str("seat_number")}", Modifier.weight(1f))
                            Muted(running.str("start_time"))
                        }
                    }
                }
            }
            item { SectionTitle("آخر الفواتير") }
            if (invoices.isEmpty()) item { AppCard { Muted("لا توجد فواتير", 14) } }
            invoices.forEach { item { InvoiceTile(it) } }
        }
    }
}

/**
 * Trial payment through Stripe's hosted test page. Card details are typed on Stripe,
 * never in this app.
 */
@Composable
fun PaymentScreen(user: AuthUser) {
    val context = LocalContext.current
    val session = LocalSession.current
    val url = remember(user.id) { stripeCheckoutUrl(BuildConfig.STRIPE_TEST_LINK, user.id, user.email) }
    Screen("الدفع الإلكتروني") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(10.dp)) {
            AppCard {
                StatusChip("وضع تجريبي", AppColors.Warning)
                Spacer(Modifier.height(8.dp))
                Text("لا يتم خصم أي أموال حقيقية، ولا يتغير رصيدك في التطبيق.")
                HorizontalDivider(Modifier.padding(vertical = 10.dp))
                InfoRow("بطاقة التجربة", "4242 4242 4242 4242")
                InfoRow("تاريخ الانتهاء", "أي تاريخ مستقبلي")
                InfoRow("CVC", "أي 3 أرقام")
            }
            if (url == null) {
                AppCard { Muted("بوابة الدفع غير مفعّلة في هذه النسخة: لم يُضبط رابط Stripe التجريبي عند البناء.", 14) }
            }
            PrimaryButton(
                "المتابعة إلى Stripe",
                enabled = url != null,
                icon = Icons.Outlined.CreditCard,
                onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, url!!.toUri()))
                    } catch (_: ActivityNotFoundException) {
                        session.message("لا يوجد متصفح على هذا الجهاز", isError = true)
                    }
                },
            )
        }
    }
}

@Composable
private fun PortalInvoices() {
    val api = LocalSession.current.api
    PagedList(
        key = "portalInvoices",
        emptyText = "لا توجد فواتير",
        fetch = { page, _ ->
            val r = api.get("/portal/finance", mapOf("page" to page))
            r.toPage("invoices", r.obj("pagination"))
        },
    ) { InvoiceTile(it) }
}

@Composable
fun InvoiceDetailScreen(id: Int) {
    val api = LocalSession.current.api
    val load = rememberLoad("invoice$id") { api.get("/portal/invoices/$id").obj("invoice") }
    Screen("تفاصيل الفاتورة") {
        LoadBox(load) { inv ->
            val status = inv.raw("status")
            val lines = inv.list("items")
            PageList {
                item {
                    AppCard {
                        Row {
                            Bold(inv.str("invoice_number"), Modifier.weight(1f), size = 17)
                            StatusChip(label(status), statusColor(status))
                        }
                        HorizontalDivider(Modifier.padding(vertical = 10.dp))
                        InfoRow("التاريخ", dateOnly(inv.raw("invoice_date")))
                        InfoRow("طريقة الدفع", label(inv.raw("payment_method"), paymentLabels))
                        InfoRow("الإجمالي", money(inv.num("total_amount")), bold = true)
                        InfoRow("المدفوع", money(inv.num("paid_amount")))
                    }
                }
                item { SectionTitle("البنود") }
                if (lines.isEmpty()) item { AppCard { Text("لا توجد بنود") } }
                lines.forEach { line ->
                    item {
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Bold(line.str("description"))
                                    Muted("${number(line.num("quantity"))} × ${money(line.num("unit_price"))}")
                                }
                                Bold(money(line.num("total")))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalUsage() {
    val api = LocalSession.current.api
    val load = rememberLoad("usage") { api.get("/portal/usage") }
    LoadBox(load) { d ->
        val subs = d.list("subscriptions")
        val sessions = d.list("sessions")
        PageList {
            item { SectionTitle("اشتراكاتي") }
            if (subs.isEmpty()) item { AppCard { Text("لا توجد اشتراكات") } }
            subs.forEach { s ->
                item {
                    AppCard {
                        Row {
                            Bold(s.str("plan_name"), Modifier.weight(1f), size = 15)
                            StatusChip(label(s.raw("status")), statusColor(s.raw("status")))
                        }
                        InfoRow("الفترة", "${dateOnly(s.raw("start_date"))}  ←  ${dateOnly(s.raw("end_date"))}")
                        InfoRow("المقعد", s.str("seat_number"))
                        InfoRow("الساعات المتبقية", s.str("remaining_hours"))
                    }
                }
            }
            item { SectionTitle("سجل الجلسات") }
            if (sessions.isEmpty()) item { AppCard { Text("لا توجد جلسات") } }
            sessions.forEach { s ->
                item {
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.EventSeat, null, tint = AppColors.Primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Bold("المقعد ${s.str("seat_number")}")
                                Muted("${s.str("start_time")} • ${minutesLabel(s.num("duration_minutes"))}")
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Bold(money(s.num("total_cost")))
                                StatusChip(label(s.raw("status")), statusColor(s.raw("status")))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalSupport() {
    val api = LocalSession.current.api
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            listOf("التذاكر", "طلبات الخدمة").forEachIndexed { i, text ->
                SegmentedButton(tab == i, { tab = i }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(text) }
            }
        }
        Box(Modifier.weight(1f)) {
            if (tab == 0) {
                PagedList(
                    key = "portalTickets",
                    emptyText = "لا توجد تذاكر",
                    fetch = { page, _ -> api.get("/portal/tickets", mapOf("page" to page)).toPage() },
                ) { TicketCard(it, admin = false) }
            } else {
                PagedList(
                    key = "portalRequests",
                    emptyText = "لا توجد طلبات خدمة",
                    fetch = { page, _ -> api.get("/portal/service-requests", mapOf("page" to page)).toPage() },
                ) { ServiceRequestCard(it) }
            }
        }
        PrimaryButton(
            if (tab == 0) "تذكرة جديدة" else "طلب جديد",
            { nav.navigate(if (tab == 0) "newticket" else "newrequest") },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            icon = Icons.Default.Add,
            color = AppColors.Success,
        )
    }
}

@Composable
private fun PortalAccount() {
    val session = LocalSession.current
    val nav = LocalNav.current
    val load = rememberLoad("profile") { session.api.get("/portal/profile").obj("customer") }
    var leaving by remember { mutableStateOf(false) }
    LoadBox(load) { c ->
        PageList {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(c.str("name", "?"), 76.dp, filled = true)
                    Spacer(Modifier.height(10.dp))
                    Bold(c.str("name"), size = 19)
                }
            }
            item {
                AppCard {
                    InfoRow("الهاتف", c.str("phone"))
                    InfoRow("البريد", c.str("email"))
                    InfoRow("الجامعة", c.str("university"))
                    InfoRow("عضو منذ", dateOnly(c.raw("created_at")))
                    InfoRow("الرصيد المستحق", money(c.num("debt_balance")), bold = true)
                }
            }
            item { SecondaryButton("تعديل البيانات", { nav.navigate("profile") }, icon = Icons.Outlined.Edit) }
            item { SecondaryButton("تغيير كلمة المرور", { nav.navigate("password") }, icon = Icons.Outlined.Lock) }
            item {
                PrimaryButton(
                    "تسجيل الخروج", { leaving = true },
                    icon = Icons.AutoMirrored.Filled.Logout, color = AppColors.Danger,
                )
            }
        }
    }
    if (leaving) {
        ConfirmDialog("تسجيل الخروج", "هل تريد تسجيل الخروج؟", { leaving = false }) { session.logout() }
    }
}

@Composable
fun EditProfileScreen() {
    val session = LocalSession.current
    val load = rememberLoad("editProfile") { session.api.get("/portal/profile").obj("customer") }
    Screen("تعديل البيانات") { LoadBox(load) { ProfileForm(it) } }
}

@Composable
private fun ProfileForm(customer: JsonObject) {
    val session = LocalSession.current
    val nav = LocalNav.current
    val action = rememberAction("saveProfile")
    var name by rememberSaveable { mutableStateOf(customer.str("name", "")) }
    var phone by rememberSaveable { mutableStateOf(customer.str("phone", "")) }
    var email by rememberSaveable { mutableStateOf(customer.str("email", "")) }
    var university by rememberSaveable { mutableStateOf(customer.str("university", "")) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(10.dp)) {
        Field(name, { name = it }, "الاسم", error = if (name.isBlank()) "هذا الحقل مطلوب" else null)
        Field(phone, { phone = it }, "الهاتف", keyboard = KeyboardType.Phone, ltr = true)
        Field(email, { email = it }, "البريد الإلكتروني", keyboard = KeyboardType.Email, ltr = true)
        Field(university, { university = it }, "الجامعة")
        PrimaryButton("حفظ", busy = action.busy, enabled = name.isNotBlank(), onClick = {
            action {
                session.api.put(
                    "/portal/profile",
                    jsonOf(
                        "name" to name.trim(),
                        "phone" to phone.trim(),
                        "email" to email.trim().ifEmpty { null },
                        "university" to university.trim(),
                    ),
                )
                session.message("تم حفظ البيانات")
                nav.popBackStack()
            }
        })
    }
}
