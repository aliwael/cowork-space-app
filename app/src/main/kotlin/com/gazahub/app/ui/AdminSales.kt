package com.gazahub.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EventSeat
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gazahub.core.dateOnly
import com.gazahub.core.dateTime
import com.gazahub.core.has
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
import com.gazahub.core.receiptText
import com.gazahub.core.str
import kotlinx.serialization.json.JsonObject

// ---- pickers --------------------------------------------------------------------

@Composable
fun CustomerPicker(onDismiss: () -> Unit, onPick: (JsonObject) -> Unit) {
    val api = LocalSession.current.api
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = AppColors.Background) {
            Column {
                AppBar("اختيار عميل", onBack = onDismiss)
                PagedList(
                    key = "customerPicker",
                    searchHint = "بحث بالاسم أو الهاتف",
                    emptyText = "لا يوجد عملاء",
                    fetch = { page, search ->
                        api.get("/admin/customers", mapOf("page" to page, "search" to search)).toPage()
                    },
                ) { c -> CustomerCard(c) { onDismiss(); onPick(c) } }
            }
        }
    }
}

data class Payment(val method: String = "cash", val bankId: Int? = null) {
    val isValid get() = method != "bank_transfer" || bankId != null
    fun fields(methodKey: String): List<Pair<String, Any?>> = buildList {
        add(methodKey to method)
        if (method == "bank_transfer") add("bank_account_id" to bankId)
    }
}

/** Payment-method dropdown, plus the bank account when paying by transfer. */
@Composable
fun PaymentFields(value: Payment, methods: List<String>, onChange: (Payment) -> Unit) {
    val api = LocalSession.current.api
    val banks = rememberLoad("banks") { api.get("/admin/finance/bank-accounts").list("bank_accounts") }
    Dropdown("طريقة الدفع", methods.map { it to label(it, paymentLabels) }, value.method) {
        onChange(value.copy(method = it))
    }
    if (value.method == "bank_transfer") {
        Dropdown("الحساب البنكي", banks.data.orEmpty().map { it.int("id") to it.str("name") }, value.bankId) {
            onChange(value.copy(bankId = it))
        }
        if (!value.isValid) Muted("اختر الحساب البنكي")
    }
}

// ---- receipt ----------------------------------------------------------------------

@Composable
fun ReceiptSheet(invoice: JsonObject, onDismiss: () -> Unit) {
    val session = LocalSession.current
    val context = LocalContext.current
    val branding by session.branding.collectAsStateWithLifecycle()
    Sheet(onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Bold(branding.hubName, size = 20)
            Muted("إيصال بيع", 14)
        }
        HorizontalDivider()
        Column {
            InfoRow("رقم الإيصال", invoice.str("number"))
            InfoRow("التاريخ", dateOnly(invoice.raw("date")))
            InfoRow("العميل", invoice.str("subscriberName"))
        }
        HorizontalDivider()
        invoice.list("items").forEach {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bold(it.str("description"), Modifier.weight(1f))
                Muted("${number(it.num("qty"))} × ${money(it.num("unitPrice"))}")
                Spacer(Modifier.width(12.dp))
                Bold(money(it.num("total")))
            }
        }
        HorizontalDivider()
        Column {
            if (invoice.num("discountAmount") > 0) InfoRow("الخصم", money(invoice.num("discountAmount")))
            InfoRow("الإجمالي", money(invoice.num("totalAmount")))
            InfoRow("المدفوع", money(invoice.num("paidAmount")))
            if (invoice.num("remainingAmount") > 0) InfoRow("المتبقي", money(invoice.num("remainingAmount")))
            InfoRow("طريقة الدفع", invoice.str("paymentMethodLabel"))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("نسخ الإيصال", icon = Icons.Outlined.ContentCopy, modifier = Modifier.weight(1f), onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("receipt", receiptText(invoice, branding.hubName)))
                session.message("تم نسخ الإيصال")
            })
            PrimaryButton("تم", onDismiss, Modifier.weight(1f))
        }
    }
}

// ---- sessions ---------------------------------------------------------------------

@Composable
fun AdminSessions() {
    val session = LocalSession.current
    val nav = LocalNav.current
    val action = rememberAction("startSession")
    var picking by rememberSaveable { mutableStateOf(false) }
    var customerId by rememberSaveable { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            FilteredPagedList(
                key = "sessions",
                emptyText = "لا توجد جلسات",
                filters = linkedMapOf("" to "الكل", "active" to "نشطة", "completed" to "منتهية"),
                fetch = { page, _, status ->
                    session.api.get("/admin/sessions", mapOf("page" to page, "status" to status)).toPage()
                },
            ) { s ->
                val status = if (s.has("paused_at") && s.raw("status") == "active") "paused" else s.raw("status")
                AppCard(onClick = { nav.navigate("session/${s.int("id")}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Outlined.EventSeat, statusColor(status))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Bold(s.obj("customer").str("name"))
                            Muted("مقعد ${s.obj("seat").str("seat_number")} • ${dateTime(s.raw("start_time"))}")
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            StatusChip(label(status), statusColor(status))
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Timer, null, Modifier.heightIn(max = 14.dp), tint = AppColors.Muted)
                                val minutes = if (s.has("elapsed_minutes")) s.num("elapsed_minutes") else s.num("duration_minutes")
                                Muted(minutesLabel(minutes))
                            }
                        }
                    }
                }
            }
        }
        PrimaryButton(
            "جلسة جديدة", { picking = true },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            busy = action.busy, icon = Icons.Default.PlayArrow, color = AppColors.Success,
        )
    }

    if (picking) CustomerPicker({ picking = false }) { customerId = it.int("id") }
    customerId?.let { customer ->
        val seats = rememberLoad("freeSeats") { session.api.get("/admin/seats").list("seats") }
        Sheet({ customerId = null }) {
            Bold("اختر المقعد", size = 16)
            val list = seats.data
            when {
                list != null -> SeatGrid(list, Modifier.heightIn(max = 420.dp)) { seat ->
                    customerId = null
                    action {
                        val r = session.api.post(
                            "/admin/sessions",
                            jsonOf("customer_id" to customer, "seat_id" to seat.int("id")),
                        )
                        session.message(r.str("message", "تم بدء الجلسة"))
                    }
                }
                seats.error != null -> Muted(seats.error.orEmpty(), 14)
                else -> Muted("جارٍ التحميل...", 14)
            }
        }
    }
}

@Composable
fun SessionDetailScreen(id: Int) {
    val session = LocalSession.current
    val load = rememberLoad("session$id") { session.api.get("/admin/sessions/$id") }
    val action = rememberAction("session$id")
    var ending by rememberSaveable { mutableStateOf(false) }

    fun act(name: String, body: JsonObject? = null) = action {
        val r = session.api.post("/admin/sessions/$id/$name", body)
        session.message(r.str("message", "تم"))
        ending = false
    }

    Screen("تفاصيل الجلسة") {
        LoadBox(load) { d ->
            val s = d.obj("session")
            val active = s.raw("status") == "active"
            val paused = s.has("paused_at")
            val status = if (paused && active) "paused" else s.raw("status")
            PageList {
                item {
                    AppCard {
                        Row {
                            Bold(s.obj("customer").str("name"), Modifier.weight(1f), size = 17)
                            StatusChip(label(status), statusColor(status))
                        }
                        HorizontalDivider(Modifier.padding(vertical = 10.dp))
                        InfoRow("المقعد", s.obj("seat").str("seat_number"))
                        InfoRow("الباقة", s.obj("plan").str("name", "بالساعة"))
                        InfoRow("البداية", dateTime(s.raw("start_time")))
                        InfoRow("المدة", minutesLabel(d.num("elapsed_minutes")), bold = true)
                        if (!active) InfoRow("التكلفة", money(s.num("total_cost")), bold = true)
                    }
                }
                if (active) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SecondaryButton(
                                if (paused) "استئناف" else "إيقاف مؤقت",
                                { act(if (paused) "resume" else "pause") },
                                Modifier.weight(1f),
                                icon = if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                enabled = !action.busy,
                            )
                            PrimaryButton(
                                "إنهاء وتحصيل", { ending = true }, Modifier.weight(1f),
                                icon = Icons.Default.Stop, color = AppColors.Danger, enabled = !action.busy,
                            )
                        }
                    }
                }
                s.objOrNull("invoice")?.let { inv ->
                    item { SectionTitle("الفاتورة") }
                    item {
                        AppCard {
                            InfoRow("الرقم", inv.str("invoice_number"))
                            InfoRow("الإجمالي", money(inv.num("total_amount")), bold = true)
                            InfoRow("طريقة الدفع", label(inv.raw("payment_method"), paymentLabels))
                            inv.list("items").forEach { InfoRow(it.str("description"), money(it.num("total"))) }
                        }
                    }
                }
            }
        }
    }

    if (ending) {
        var payment by remember { mutableStateOf(Payment()) }
        var discount by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        val discountValue = if (discount.isBlank()) null else parseAmount(discount)
        val discountValid = discount.isBlank() || (discountValue != null && discountValue >= 0)
        Sheet({ ending = false }) {
            Bold("إنهاء الجلسة وتحصيل الفاتورة", size = 16)
            PaymentFields(payment, listOf("cash", "card", "bank_transfer", "wallet", "debt")) { payment = it }
            Field(
                discount, { discount = it }, "خصم (اختياري)", keyboard = KeyboardType.Decimal,
                error = if (discountValid) null else "أدخل مبلغاً صحيحاً",
            )
            Field(notes, { notes = it }, "ملاحظات (اختياري)")
            PrimaryButton("إنهاء الجلسة", busy = action.busy, enabled = payment.isValid && discountValid, onClick = {
                val fields = payment.fields("payment_method").toMutableList()
                discountValue?.let { fields.add("discount_amount" to it) }
                if (notes.isNotBlank()) fields.add("notes" to notes.trim())
                act("end", jsonOf(*fields.toTypedArray()))
            })
        }
    }
}

// ---- point of sale -------------------------------------------------------------------

/** Kept in a ViewModel so the basket survives tab switches and rotation. */
class PosViewModel : ViewModel() {
    val lines = mutableStateMapOf<String, Pair<JsonObject, Int>>()
    var customer by mutableStateOf<JsonObject?>(null)
    val total get() = lines.values.sumOf { (item, qty) -> item.num("price") * qty }

    fun change(item: JsonObject, delta: Int) {
        val key = item.str("id", "")
        val next = ((lines[key]?.second ?: 0) + delta).coerceAtMost(999)
        if (next <= 0) lines.remove(key) else lines[key] = item to next
    }

    fun clear() {
        lines.clear()
        customer = null
    }
}

@Composable
fun AdminPos() {
    val session = LocalSession.current
    val load = rememberLoad("posCatalog") {
        val c = session.api.get("/admin/finance/pos/catalog").obj("catalog")
        c.list("subscriptions") + c.list("hospitality") + c.list("facilities")
    }
    val pos = viewModel<PosViewModel>()
    val action = rememberAction("checkout")
    var category by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var picking by rememberSaveable { mutableStateOf(false) }
    var paying by rememberSaveable { mutableStateOf(false) }
    // Set when the customer is being picked as part of checking out.
    var payAfterPick by rememberSaveable { mutableStateOf(false) }
    var receipt by remember { mutableStateOf<JsonObject?>(null) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            LoadBox(load) { all ->
                val categories = all.map { it.str("category") }.distinct()
                val shown = all.filter {
                    (category.isEmpty() || it.str("category") == category) &&
                        (it.str("name", "").contains(query.trim(), ignoreCase = true) ||
                            it.str("barcode", "").contains(query.trim()))
                }
                Column(Modifier.fillMaxSize()) {
                    SearchField(query, { query = it }, "بحث بالاسم أو الباركود")
                    ChipRow(linkedMapOf("" to "الكل") + categories.associateWith { it }, category) { category = it }
                    if (shown.isEmpty()) EmptyState("لا توجد عناصر")
                    LazyVerticalGrid(
                        GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(shown) { item ->
                            AppCard(onClick = { pos.change(item, 1) }, padding = PaddingValues(12.dp)) {
                                Text(
                                    item.str("name"),
                                    minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                                Bold(money(item.num("price")), color = AppColors.Primary)
                            }
                        }
                    }
                }
            }
        }
        if (pos.lines.isNotEmpty()) {
            Surface(color = Color.White, shadowElevation = 10.dp) {
                Column(Modifier.padding(12.dp)) {
                    LazyColumn(Modifier.heightIn(max = 140.dp)) {
                        pos.lines.entries.sortedBy { it.key }.forEach { (key, line) ->
                            val (product, qty) = line
                            item(key = key) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(product.str("name"), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    IconButton({ pos.change(product, -1) }) { Icon(Icons.Outlined.RemoveCircleOutline, "أقل") }
                                    Bold("$qty")
                                    IconButton({ pos.change(product, 1) }) { Icon(Icons.Outlined.AddCircleOutline, "أكثر") }
                                    Muted(money(product.num("price") * qty))
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton({ payAfterPick = false; picking = true }, Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Person, null)
                            Spacer(Modifier.width(4.dp))
                            Text(pos.customer?.str("name") ?: "اختر العميل", maxLines = 1)
                        }
                        TextButton({ pos.clear() }) { Text("تفريغ") }
                    }
                    PrimaryButton("إتمام البيع • ${money(pos.total)}", busy = action.busy, onClick = {
                        if (pos.customer == null) {
                            payAfterPick = true
                            picking = true
                        } else {
                            paying = true
                        }
                    })
                }
            }
        }
    }

    if (picking) {
        CustomerPicker({ picking = false }) {
            pos.customer = it
            if (payAfterPick) paying = true
        }
    }
    val customer = pos.customer
    if (paying && customer != null && pos.lines.isNotEmpty()) {
        var payment by remember { mutableStateOf(Payment()) }
        var received by remember { mutableStateOf("") }
        val receivedValue = if (received.isBlank()) null else parseAmount(received)
        val receivedValid = received.isBlank() || (receivedValue != null && receivedValue >= 0)
        Sheet({ paying = false }) {
            Bold("الدفع من ${customer.str("name")}", size = 16)
            Bold(money(pos.total), size = 26, color = AppColors.Primary)
            PaymentFields(payment, listOf("cash", "card", "bank_transfer", "wallet", "account")) { payment = it }
            if (payment.method == "cash") {
                Field(
                    received, { received = it }, "المبلغ المستلم (اختياري)", keyboard = KeyboardType.Decimal,
                    error = if (receivedValid) null else "أدخل مبلغاً صحيحاً",
                )
            }
            PrimaryButton("تأكيد البيع", busy = action.busy, enabled = payment.isValid && receivedValid, onClick = {
                action {
                    val fields = mutableListOf<Pair<String, Any?>>("customer_id" to customer.int("id"))
                    fields.addAll(payment.fields("payment_method"))
                    if (payment.method == "cash") receivedValue?.let { fields.add("amount_received" to it) }
                    fields.add(
                        "items" to pos.lines.values.map { (item, qty) ->
                            mapOf(
                                "id" to item["id"],
                                "db_id" to item["db_id"],
                                "name" to item["name"],
                                "price" to item.num("price"),
                                "quantity" to qty,
                            )
                        },
                    )
                    val r = session.api.post("/admin/finance/pos/checkout", jsonOf(*fields.toTypedArray()))
                    paying = false
                    pos.clear()
                    session.message(r.str("message", "تمت العملية"))
                    receipt = r.objOrNull("invoice")
                }
            })
        }
    }
    receipt?.let { ReceiptSheet(it) { receipt = null } }
}
