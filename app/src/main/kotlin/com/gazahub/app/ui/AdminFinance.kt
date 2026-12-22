package com.gazahub.app.ui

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
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gazahub.core.dateOnly
import com.gazahub.core.firstOf
import com.gazahub.core.int
import com.gazahub.core.jsonOf
import com.gazahub.core.label
import com.gazahub.core.list
import com.gazahub.core.money
import com.gazahub.core.num
import com.gazahub.core.number
import com.gazahub.core.obj
import com.gazahub.core.str
import kotlinx.serialization.json.JsonObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val SUBSCRIBERS = "/admin/finance/subscribers"

// ---- dashboard, invoices, collections ------------------------------------------------

@Composable
fun FinanceDashboardScreen() {
    val api = LocalSession.current.api
    val load = rememberLoad("finance") { api.get("/admin/finance/dashboard") }
    Screen("لوحة المالية") {
        LoadBox(load) { d ->
            val m = d.obj("metrics")
            val months = d.list("chartMonths")
            val debtors = d.list("topDebtors")
            val max = months.maxOfOrNull { maxOf(it.num("collections"), it.num("expenses")) }?.coerceAtLeast(1.0) ?: 1.0
            PageList {
                item {
                    StatGrid(
                        listOf(
                            Stat("تحصيل اليوم", money(m.num("todayCollections")), Icons.Outlined.Today, AppColors.Success),
                            Stat("تحصيل الشهر", money(m.num("monthCollections")), Icons.Outlined.CalendarMonth),
                            Stat("مصروفات الشهر", money(m.num("monthExpenses")), Icons.Outlined.TrendingDown, AppColors.Warning),
                            Stat("صافي التدفق", money(m.num("netCashFlow")), Icons.Outlined.AccountBalance),
                            Stat("إجمالي المتأخرات", money(m.num("totalOverdue")), Icons.Outlined.Warning, AppColors.Danger),
                            Stat("مبيعات المنتجات اليوم", money(m.num("todayProductSales")), Icons.Outlined.ShoppingBag),
                        ),
                    )
                }
                item { SectionTitle("التحصيل مقابل المصروفات") }
                item {
                    AppCard {
                        months.forEach { month ->
                            Muted(month.str("label"))
                            Bar(month.num("collections"), max, AppColors.Success)
                            Bar(month.num("expenses"), max, AppColors.Warning)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
                item { SectionTitle("أعلى المدينين") }
                if (debtors.isEmpty()) item { AppCard { Text("لا توجد ديون") } }
                debtors.forEach { x ->
                    item {
                        AppCard {
                            Row {
                                Bold(x.str("name"), Modifier.weight(1f))
                                val due = x.firstOf("dueBalance", "amount", "balance").toDoubleOrNull() ?: 0.0
                                Bold(money(due), color = AppColors.Danger)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Bar(value: Double, max: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val fraction = (value / max).toFloat().coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.weight(1f).height(9.dp),
            color = color,
            trackColor = color.copy(alpha = .12f),
        )
        Spacer(Modifier.width(8.dp))
        Muted(money(value), 11, Modifier.width(100.dp))
    }
}

@Composable
fun AdminInvoicesScreen() {
    val session = LocalSession.current
    val action = rememberAction("invoices")
    var managing by remember { mutableStateOf<JsonObject?>(null) }
    var receipt by remember { mutableStateOf<JsonObject?>(null) }
    var cancelling by rememberSaveable { mutableStateOf<Int?>(null) }
    var generating by rememberSaveable { mutableStateOf(false) }

    Screen(
        "الفواتير",
        actions = {
            IconButton({ generating = true }, enabled = !action.busy) {
                Icon(Icons.Outlined.AutoAwesomeMotion, "توليد فواتير الاشتراكات")
            }
        },
    ) {
        PagedList(
            key = "adminInvoices",
            searchHint = "بحث برقم الفاتورة أو اسم العميل",
            emptyText = "لا توجد فواتير",
            fetch = { page, search ->
                session.api.get("/admin/finance/invoices", mapOf("page" to page, "search" to search)).toPage("invoices")
            },
        ) { x ->
            val status = x.firstOf("paymentStatus", "status", fallback = "")
            AppCard(onClick = { managing = x }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Bold(x.str("number"))
                        Muted("${x.str("subscriberName")} • ${dateOnly(x.str("date"))}")
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Bold(money(x.num("totalAmount")))
                        StatusChip(label(status), statusColor(status))
                    }
                }
            }
        }
    }

    managing?.let { inv ->
        val status = inv.str("status", "")
        Sheet({ managing = null }) {
            Bold(inv.str("number"), size = 16)
            Muted("${inv.str("subscriberName")} • ${money(inv.num("totalAmount"))}", 13)
            inv.list("items").forEach {
                InfoRow(it.str("description"), "${number(it.num("qty"))} × ${money(it.num("unitPrice"))}")
            }
            SecondaryButton("عرض الإيصال", { managing = null; receipt = inv })
            if (status == "draft" || status == "مسودة") {
                PrimaryButton("إصدار الفاتورة", busy = action.busy, onClick = {
                    managing = null
                    action {
                        session.api.post("/admin/finance/invoices/${inv.int("id")}/issue")
                        session.message("تم")
                    }
                })
            }
            if (status != "cancelled" && status != "ملغاة") {
                SecondaryButton("إلغاء الفاتورة", { managing = null; cancelling = inv.int("id") }, color = AppColors.Danger)
            }
        }
    }
    receipt?.let { ReceiptSheet(it) { receipt = null } }
    cancelling?.let { id ->
        var reason by remember { mutableStateOf("") }
        FormDialog("سبب الإلغاء", { cancelling = null }, "إلغاء الفاتورة", {
            if (reason.isBlank()) return@FormDialog false
            action {
                session.api.post("/admin/finance/invoices/$id/cancel", jsonOf("reason" to reason.trim()))
                session.message("تم")
            }
            true
        }) { Field(reason, { reason = it }, "السبب (مطلوب)") }
    }
    if (generating) {
        ConfirmDialog("توليد الفواتير", "توليد فواتير دفعة واحدة؟", { generating = false }) {
            action {
                val r = session.api.post("/admin/finance/invoices/batch-generate")
                session.message(r.str("message", "تم"))
            }
        }
    }
}

@Composable
fun CollectionsScreen() {
    val session = LocalSession.current
    val nav = LocalNav.current
    val load = rememberLoad("collections") { session.api.get("/admin/finance/collections").list("debtors") }
    val action = rememberAction("followUp")
    var following by remember { mutableStateOf<JsonObject?>(null) }

    Screen("التحصيل والمدينون") {
        LoadBox(load) { list ->
            PageList {
                if (list.isEmpty()) item { EmptyState("لا توجد ديون مستحقة") }
                list.forEach { x ->
                    item {
                        AppCard(onClick = { nav.navigate("subscriber/${x.int("id")}") }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Bold(x.str("name"))
                                    Muted("${x.str("phone")} • متأخر ${number(x.num("daysOverdue"))} يوم")
                                }
                                Bold(money(x.num("dueBalance")), color = AppColors.Danger)
                                IconButton({ following = x }) {
                                    Icon(Icons.Outlined.Phone, "متابعة", tint = AppColors.Primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    following?.let { debtor ->
        var channel by remember { mutableStateOf("phone") }
        var notes by remember { mutableStateOf("") }
        FormDialog("متابعة ${debtor.str("name")}", { following = null }, "حفظ", {
            if (notes.isBlank()) return@FormDialog false
            action {
                session.api.post(
                    "/admin/finance/collections/${debtor.int("id")}/follow-up",
                    jsonOf("notes" to notes.trim(), "channel" to channel),
                )
                session.message("تم حفظ المتابعة")
            }
            true
        }) {
            Dropdown(
                "القناة",
                listOf("phone" to "اتصال", "whatsapp" to "واتساب", "email" to "بريد", "in_person" to "شخصياً"),
                channel,
            ) { channel = it }
            Field(notes, { notes = it }, "ملاحظة", lines = 2)
        }
    }
}

// ---- subscribers ---------------------------------------------------------------------

@Composable
fun AdminSubscribers() {
    val api = LocalSession.current.api
    val nav = LocalNav.current
    val load = rememberLoad("subscribers") { api.get(SUBSCRIBERS).list("subscribers") }
    var query by rememberSaveable { mutableStateOf("") }
    var debtOnly by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        SearchField(query, { query = it }, "بحث بالاسم أو الهاتف")
        FilterChip(
            selected = debtOnly,
            onClick = { debtOnly = !debtOnly },
            label = { Text("عليهم ديون فقط") },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Box(Modifier.weight(1f)) {
            LoadBox(load) { list ->
                val q = query.trim()
                val shown = list.filter {
                    (!debtOnly || it.num("dueBalance") > 0) &&
                        (it.str("name", "").contains(q, ignoreCase = true) || it.str("phone", "").contains(q))
                }
                PageList {
                    if (shown.isEmpty()) item { EmptyState("لا يوجد مشتركون") }
                    shown.forEach { s ->
                        item {
                            AppCard(onClick = { nav.navigate("subscriber/${s.int("id")}") }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(s.str("name", "?"))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Bold(s.str("name"))
                                        Muted("${s.str("planName")} • ${s.str("phone")}")
                                    }
                                    if (s.num("dueBalance") > 0) {
                                        StatusChip(money(s.num("dueBalance")), AppColors.Danger)
                                    } else if (s.num("walletBalance") > 0) {
                                        StatusChip(money(s.num("walletBalance")), AppColors.Success)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        PrimaryButton(
            "مشترك جديد", { creating = true },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            icon = Icons.Default.PersonAdd, color = AppColors.Success,
        )
    }
    if (creating) SubscriberForm(null) { creating = false }
}

@Composable
private fun SubscriberForm(subscriber: JsonObject?, onDismiss: () -> Unit) {
    val session = LocalSession.current
    val editing = subscriber != null
    val action = rememberAction("saveSubscriber")
    val plans = rememberLoad("plansForForm") { session.api.get("/admin/plans").list("plans") }
    var name by rememberSaveable { mutableStateOf(subscriber?.str("name", "").orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(subscriber?.str("phone", "")?.takeIf { it != "-" }.orEmpty()) }
    var email by rememberSaveable { mutableStateOf(subscriber?.str("email", "").orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(subscriber?.str("notes", "").orEmpty()) }
    var plan by rememberSaveable { mutableStateOf<Int?>(null) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = AppColors.Background) {
            Column {
                AppBar(if (editing) "تعديل مشترك" else "مشترك جديد", onBack = onDismiss)
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    Arrangement.spacedBy(10.dp),
                ) {
                    Field(name, { name = it }, "الاسم", error = if (submitted && name.isBlank()) "هذا الحقل مطلوب" else null)
                    Field(phone, { phone = it }, "الهاتف", keyboard = KeyboardType.Phone, ltr = true)
                    Field(email, { email = it }, "البريد الإلكتروني", keyboard = KeyboardType.Email, ltr = true)
                    if (editing) {
                        Field(notes, { notes = it }, "ملاحظات", lines = 3)
                    } else {
                        Dropdown(
                            "الباقة (اختياري)",
                            plans.data.orEmpty().map { it.int("id") to "${it.str("name")} • ${money(it.num("price"))}" },
                            plan,
                        ) { plan = it }
                    }
                    PrimaryButton("حفظ", busy = action.busy, onClick = {
                        submitted = true
                        if (name.isNotBlank()) {
                            action {
                                val fields = mutableListOf<Pair<String, Any?>>(
                                    "name" to name.trim(), "phone" to phone.trim(), "email" to email.trim(),
                                )
                                if (editing) fields.add("notes" to notes.trim())
                                else plan?.let { fields.add("plan_id" to it) }
                                val body = jsonOf(*fields.toTypedArray())
                                if (subscriber == null) session.api.post(SUBSCRIBERS, body)
                                else session.api.put("$SUBSCRIBERS/${subscriber.int("id")}", body)
                                session.message(if (editing) "تم حفظ التعديلات" else "تم إنشاء المشترك")
                                onDismiss()
                            }
                        }
                    })
                }
            }
        }
    }
}

private enum class SubscriberSheet { None, Payment, Disburse, Charge, Subscription, Delete, Edit }

@Composable
fun SubscriberDetailScreen(id: Int) {
    val session = LocalSession.current
    val nav = LocalNav.current
    val base = "$SUBSCRIBERS/$id"
    val load = rememberLoad("subscriber$id") { session.api.get(base) }
    val action = rememberAction("subscriber$id")
    var open by rememberSaveable { mutableStateOf(SubscriberSheet.None) }
    fun close() {
        open = SubscriberSheet.None
    }

    /** Sends a write and shows the server's message; the screen reloads by itself. */
    fun call(block: suspend () -> JsonObject) = action {
        val r = block()
        session.message(r.str("message", "تم"))
    }

    Screen(
        "ملف المشترك",
        actions = {
            if (load.data != null) {
                IconButton({ open = SubscriberSheet.Edit }) { Icon(Icons.Outlined.Edit, "تعديل") }
                IconButton({ open = SubscriberSheet.Delete }) { Icon(Icons.Outlined.Delete, "حذف") }
            }
        },
    ) {
        LoadBox(load) { d ->
            val s = d.obj("subscriber")
            val subs = d.list("subscriptions")
            val invoices = d.list("invoices")
            val unbilled = d.list("unbilled_items")
            PageList {
                item {
                    AppCard {
                        Bold(s.str("name"), size = 19)
                        Muted("${s.str("phone")}  •  ${s.str("email", "")}", 14)
                    }
                }
                item {
                    StatGrid(
                        listOf(
                            Stat("الرصيد المستحق", money(s.num("dueBalance")), Icons.Outlined.Warning, AppColors.Danger),
                            Stat("رصيد المحفظة", money(s.num("walletBalance")), Icons.Outlined.AccountBalanceWallet, AppColors.Success),
                            Stat("غير مفوتر", money(s.num("unbilledAmount")), Icons.Outlined.Today, AppColors.Warning),
                            Stat("إجمالي المدفوع", money(s.num("totalPaid")), Icons.Outlined.Payments),
                        ),
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton("تسجيل دفعة", { open = SubscriberSheet.Payment }, Modifier.weight(1f), enabled = !action.busy)
                            SecondaryButton("اشتراك", { open = SubscriberSheet.Subscription }, Modifier.weight(1f), enabled = !action.busy)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton("حركة", { open = SubscriberSheet.Charge }, Modifier.weight(1f), enabled = !action.busy)
                            SecondaryButton("صرف محفظة", { open = SubscriberSheet.Disburse }, Modifier.weight(1f), enabled = !action.busy)
                        }
                    }
                }
                item { SectionTitle("الاشتراكات") }
                if (subs.isEmpty()) item { AppCard { Muted("لا توجد اشتراكات", 14) } }
                subs.forEach { x ->
                    item {
                        AppCard {
                            Bold(x.firstOf("planName", "plan_name", "name"))
                            Muted(
                                "${dateOnly(x.firstOf("startDate", "start_date"))} ← " +
                                    dateOnly(x.firstOf("endDate", "end_date")),
                            )
                        }
                    }
                }
                item { SectionTitle("حركات غير مفوترة") }
                if (unbilled.isEmpty()) item { AppCard { Muted("لا توجد حركات", 14) } }
                unbilled.forEach { u ->
                    item {
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Bold(u.firstOf("description", "name"), Modifier.weight(1f))
                                Bold(money(u.firstOf("amount", "total").toDoubleOrNull() ?: 0.0))
                                IconButton(
                                    enabled = !action.busy,
                                    onClick = { call { session.api.delete("/admin/finance/unbilled-items/${u.int("id")}") } },
                                ) { Icon(Icons.Outlined.Delete, "حذف", tint = AppColors.Danger) }
                            }
                        }
                    }
                }
                if (unbilled.isNotEmpty()) {
                    item {
                        PrimaryButton("فوترة الحركات", busy = action.busy, onClick = {
                            call {
                                session.api.post(
                                    "/admin/finance/unbilled-items/bill",
                                    jsonOf("customer_id" to id, "ids" to unbilled.map { it.int("id") }),
                                )
                            }
                        })
                    }
                }
                item { SectionTitle("آخر الفواتير") }
                if (invoices.isEmpty()) item { AppCard { Muted("لا توجد فواتير", 14) } }
                invoices.take(10).forEach { i ->
                    item {
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Bold(i.firstOf("number", "invoice_number"))
                                    Muted(dateOnly(i.firstOf("date", "issueDate")))
                                }
                                val total = i.firstOf("totalAmount", "amount", "total_amount").toDoubleOrNull() ?: 0.0
                                Bold(money(total))
                            }
                        }
                    }
                }
            }
        }
    }

    when (open) {
        SubscriberSheet.None -> Unit
        SubscriberSheet.Edit -> load.data?.let { SubscriberForm(it.obj("subscriber"), ::close) }
        SubscriberSheet.Payment, SubscriberSheet.Disburse -> {
            val disburse = open == SubscriberSheet.Disburse
            MoneySheet(if (disburse) "صرف من المحفظة" else "تسجيل دفعة", disburse, action.busy, ::close) { body ->
                close()
                call { session.api.post(if (disburse) "$base/disburse" else "$base/payment", body) }
            }
        }
        SubscriberSheet.Charge -> ChargeDialog(::close) { body -> call { session.api.post("$base/unbilled-items", body) } }
        SubscriberSheet.Subscription -> SubscriptionDialog(::close) { body ->
            call { session.api.post("$base/subscriptions", body) }
        }
        SubscriberSheet.Delete -> ConfirmDialog(
            "حذف المشترك", "سيتم حذف المشترك نهائياً. هل أنت متأكد؟", ::close, "حذف",
        ) {
            action {
                session.api.delete(base)
                nav.popBackStack()
            }
        }
    }
}

@Composable
private fun MoneySheet(
    title: String,
    withReason: Boolean,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (JsonObject) -> Unit,
) {
    var amount by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var payment by remember { mutableStateOf(Payment()) }
    val value = parseAmount(amount)
    val valid = value != null && value > 0
    Sheet(onDismiss) {
        Bold(title, size = 16)
        Field(
            amount, { amount = it }, "المبلغ", keyboard = KeyboardType.Decimal,
            error = if (amount.isNotEmpty() && !valid) "أدخل مبلغاً صحيحاً" else null,
        )
        PaymentFields(payment, listOf("cash", "bank_transfer", "card", "jawwal_pay", "palpay", "bank_of_palestine")) {
            payment = it
        }
        if (withReason) Field(reason, { reason = it }, "السبب (اختياري)")
        PrimaryButton("تأكيد", busy = busy, enabled = valid && payment.isValid, onClick = {
            val fields = mutableListOf<Pair<String, Any?>>("amount" to value)
            fields.addAll(payment.fields("method"))
            if (withReason && reason.isNotBlank()) fields.add("reason" to reason.trim())
            onConfirm(jsonOf(*fields.toTypedArray()))
        })
    }
}

@Composable
private fun ChargeDialog(onDismiss: () -> Unit, onConfirm: (JsonObject) -> Unit) {
    var description by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableStateOf("1") }
    FormDialog("إضافة حركة غير مفوترة", onDismiss, "إضافة", {
        val value = parseAmount(amount)
        val count = parseAmount(quantity)?.toInt()
        if (description.isBlank() || value == null || value <= 0 || count == null || count <= 0) {
            false
        } else {
            onConfirm(jsonOf("description" to description.trim(), "amount" to value, "quantity" to count))
            true
        }
    }) {
        Field(description, { description = it }, "الوصف")
        Field(amount, { amount = it }, "سعر الوحدة", keyboard = KeyboardType.Decimal)
        Field(quantity, { quantity = it }, "الكمية", keyboard = KeyboardType.Number)
    }
}

@Composable
private fun SubscriptionDialog(onDismiss: () -> Unit, onConfirm: (JsonObject) -> Unit) {
    val api = LocalSession.current.api
    val plans = rememberLoad("plansForSubscription") { api.get("/admin/plans").list("plans") }
    var plan by rememberSaveable { mutableStateOf<Int?>(null) }
    FormDialog("إضافة اشتراك", onDismiss, "إضافة", {
        val chosen = plans.data?.firstOrNull { it.int("id") == plan }
        if (chosen == null) {
            false
        } else {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val day = Calendar.getInstance()
            val start = format.format(day.time)
            val days = chosen.int("duration_value").let { if (it > 0) it else 30 }
            day.add(Calendar.DAY_OF_MONTH, days)
            onConfirm(
                jsonOf(
                    "plan_id" to chosen.int("id"),
                    "start_date" to start,
                    "end_date" to format.format(day.time),
                    "price" to chosen.num("price"),
                ),
            )
            true
        }
    }) {
        Dropdown(
            "الباقة",
            plans.data.orEmpty().map { it.int("id") to "${it.str("name")} • ${money(it.num("price"))}" },
            plan,
        ) { plan = it }
    }
}
