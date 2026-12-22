package com.gazahub.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gazahub.core.dateTime
import com.gazahub.core.int
import com.gazahub.core.jsonOf
import com.gazahub.core.label
import com.gazahub.core.list
import com.gazahub.core.money
import com.gazahub.core.num
import com.gazahub.core.number
import com.gazahub.core.obj
import com.gazahub.core.objOrNull
import com.gazahub.core.raw
import com.gazahub.core.str
import kotlinx.serialization.json.JsonObject

@Composable
fun OrderCard(o: JsonObject, admin: Boolean) {
    val nav = LocalNav.current
    val status = o.raw("status")
    AppCard(onClick = { nav.navigate("order/${o.int("id")}") }) {
        Row {
            Bold("طلب #${o.int("id")}", Modifier.weight(1f))
            StatusChip(label(status), statusColor(status))
        }
        val customer = o.objOrNull("customer")
        if (admin && customer != null) Muted(customer.str("name"))
        Spacer(Modifier.height(6.dp))
        Text(
            o.list("items").joinToString("، ") { "${it.str("name")} ×${number(it.num("quantity"))}" },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Row {
            Bold(money(o.num("total_amount")), Modifier.weight(1f))
            Muted(dateTime(o.raw("created_at")))
        }
    }
}

@Composable
fun AdminOrdersScreen() {
    val api = LocalSession.current.api
    Screen("طلبات المنتجات") {
        FilteredPagedList(
            key = "adminOrders",
            filters = linkedMapOf(
                "" to "الكل", "pending" to "جديدة", "accepted" to "مقبولة",
                "rejected" to "مرفوضة", "cancelled" to "ملغاة",
            ),
            emptyText = "لا توجد طلبات",
            fetch = { page, _, status ->
                api.get("/admin/orders", mapOf("page" to page, "status" to status)).toPage()
            },
        ) { OrderCard(it, admin = true) }
    }
}

@Composable
fun MyOrdersScreen() {
    val api = LocalSession.current.api
    val nav = LocalNav.current
    Screen(
        "طلباتي",
        bottomBar = {
            PrimaryButton(
                "طلب جديد",
                onClick = { nav.navigate("catalog") },
                icon = Icons.Default.AddShoppingCart,
                color = AppColors.Success,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
            )
        },
    ) {
        PagedList(
            key = "myOrders",
            emptyText = "لا توجد طلبات بعد",
            fetch = { page, _ -> api.get("/portal/orders", mapOf("page" to page)).toPage() },
        ) { OrderCard(it, admin = false) }
    }
}

@Composable
fun OrderDetailScreen(id: Int, admin: Boolean) {
    val session = LocalSession.current
    val base = if (admin) "/admin/orders" else "/portal/orders"
    val load = rememberLoad("order$id") { session.api.get("$base/$id").obj("order") }
    val action = rememberAction("order$id")
    var confirmAccept by rememberSaveable { mutableStateOf(false) }
    var rejecting by rememberSaveable { mutableStateOf(false) }
    var cancelling by rememberSaveable { mutableStateOf(false) }
    var reason by rememberSaveable { mutableStateOf("") }

    fun setStatus(status: String, rejectReason: String = "") = action {
        val body = if (rejectReason.isEmpty()) jsonOf("status" to status)
        else jsonOf("status" to status, "reject_reason" to rejectReason)
        val r = session.api.put("$base/$id/status", body)
        session.message(r.str("message", "تم"))
    }

    Screen("طلب #$id") {
        LoadBox(load) { o ->
            val status = o.raw("status")
            PageList {
                item {
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Bold("حالة الطلب", Modifier.weight(1f))
                            StatusChip(label(status), statusColor(status))
                        }
                        HorizontalDivider(Modifier.padding(vertical = 10.dp))
                        val customer = o.objOrNull("customer")
                        if (admin && customer != null) {
                            InfoRow("العميل", customer.str("name"))
                            InfoRow("الهاتف", customer.str("phone"))
                        }
                        o.str("seat_label", "").takeIf { it.isNotEmpty() }?.let { InfoRow("المقعد", it) }
                        InfoRow("التاريخ", dateTime(o.raw("created_at")))
                        o.str("notes", "").takeIf { it.isNotEmpty() }?.let { InfoRow("ملاحظات", it) }
                        o.str("reject_reason", "").takeIf { it.isNotEmpty() }?.let { InfoRow("سبب الرفض", it) }
                    }
                }
                item { SectionTitle("المنتجات") }
                o.list("items").forEach { line ->
                    item {
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Bold(line.str("name"))
                                    Muted("${number(line.num("quantity"))} × ${money(line.num("unit_price"))}")
                                }
                                Bold(money(line.num("total")))
                            }
                        }
                    }
                }
                item { AppCard { InfoRow("الإجمالي", money(o.num("total_amount")), bold = true) } }
                if (status == "pending") {
                    item {
                        if (admin) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton(
                                    "قبول الطلب", { confirmAccept = true }, Modifier.weight(1f),
                                    busy = action.busy, icon = Icons.Outlined.CheckCircle, color = AppColors.Success,
                                )
                                PrimaryButton(
                                    "رفض", { rejecting = true }, Modifier.weight(1f),
                                    icon = Icons.Outlined.Cancel, color = AppColors.Danger, enabled = !action.busy,
                                )
                            }
                        } else {
                            SecondaryButton(
                                "إلغاء الطلب", { cancelling = true }, icon = Icons.Default.Close,
                                color = AppColors.Danger, enabled = !action.busy,
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmAccept) {
        ConfirmDialog(
            "قبول الطلب",
            "سيتم خصم المخزون وإضافة المبلغ على العميل كذمة في فاتورة اليوم.",
            { confirmAccept = false },
        ) { setStatus("accepted") }
    }
    if (rejecting) {
        FormDialog("سبب الرفض (اختياري)", { rejecting = false }, "رفض الطلب", {
            setStatus("rejected", reason.trim())
            true
        }) { Field(reason, { reason = it }, "السبب") }
    }
    if (cancelling) {
        ConfirmDialog("إلغاء الطلب", "هل تريد إلغاء هذا الطلب؟", { cancelling = false }) {
            action {
                val r = session.api.post("$base/$id/cancel")
                session.message(r.str("message", "تم"))
            }
        }
    }
}

// ---- subscriber catalog --------------------------------------------------------

class CartViewModel : ViewModel() {
    /** product id -> quantity */
    val quantities = mutableStateMapOf<Int, Int>()

    fun change(product: JsonObject, delta: Int) {
        val id = product.int("id")
        val next = ((quantities[id] ?: 0) + delta).coerceIn(0, product.int("in_stock").coerceAtLeast(0))
        if (next == 0) quantities.remove(id) else quantities[id] = next
    }
}

@Composable
fun CatalogScreen() {
    val session = LocalSession.current
    val nav = LocalNav.current
    val load = rememberLoad("catalog") { session.api.get("/portal/catalog").list("products") }
    val cart = viewModel<CartViewModel>()
    val action = rememberAction("order")
    var category by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var reviewing by rememberSaveable { mutableStateOf(false) }

    val products = load.data.orEmpty()
    val chosen = products.mapNotNull { p -> cart.quantities[p.int("id")]?.let { p to it } }
    val total = chosen.sumOf { (p, qty) -> p.num("price") * qty }

    Screen(
        "اطلب منتجاً",
        bottomBar = {
            if (chosen.isNotEmpty()) {
                PrimaryButton(
                    "مراجعة الطلب (${chosen.sumOf { it.second }}) • ${money(total)}",
                    { reviewing = true },
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                )
            }
        },
    ) {
        LoadBox(load) { all ->
            val categories = all.map { it.str("category", "أخرى") }.distinct()
            val shown = all.filter {
                (category.isEmpty() || it.str("category", "أخرى") == category) &&
                    it.str("name", "").contains(query.trim(), ignoreCase = true)
            }
            Column(Modifier.fillMaxSize()) {
                SearchField(query, { query = it }, "بحث عن منتج")
                ChipRow(linkedMapOf("" to "الكل") + categories.associateWith { it }, category) { category = it }
                PageList {
                    if (shown.isEmpty()) item { EmptyState("لا توجد منتجات متاحة") }
                    shown.forEach { p ->
                        item(key = p.int("id")) {
                            val qty = cart.quantities[p.int("id")] ?: 0
                            AppCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Bold(p.str("name"))
                                        Bold(money(p.num("price")), color = AppColors.Primary)
                                    }
                                    if (qty == 0) {
                                        PrimaryButton("أضف", { cart.change(p, 1) }, Modifier, color = AppColors.Success)
                                    } else {
                                        IconButton({ cart.change(p, -1) }) { Icon(Icons.Outlined.RemoveCircleOutline, "أقل") }
                                        Bold("$qty", size = 16)
                                        IconButton({ cart.change(p, 1) }) { Icon(Icons.Outlined.AddCircleOutline, "أكثر") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (reviewing && chosen.isNotEmpty()) {
        var seat by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        Sheet({ reviewing = false }) {
            Bold("مراجعة الطلب", size = 16)
            chosen.forEach { (p, qty) -> InfoRow("${p.str("name")} ×$qty", money(p.num("price") * qty)) }
            HorizontalDivider()
            InfoRow("الإجمالي", money(total), bold = true)
            Field(seat, { seat = it }, "رقم المقعد (اختياري)")
            Field(notes, { notes = it }, "ملاحظات (اختياري)")
            Muted("عند قبول الطلب يُضاف المبلغ إلى حسابك (ذمة) في فاتورة اليوم.")
            PrimaryButton("إرسال الطلب", busy = action.busy, onClick = {
                action {
                    // Only ids and quantities are sent: the server decides the prices.
                    val items = chosen.map { (p, qty) -> mapOf("product_id" to p.int("id"), "quantity" to qty) }
                    // The backend has a single note field: the seat is written into it.
                    val note = listOfNotNull(
                        seat.trim().takeIf { it.isNotEmpty() }?.let { "المقعد: $it" },
                        notes.trim().takeIf { it.isNotEmpty() },
                    ).joinToString(" — ")
                    val body = if (note.isEmpty()) jsonOf("items" to items) else jsonOf("items" to items, "notes" to note)
                    session.api.post("/portal/orders", body)
                    cart.quantities.clear()
                    reviewing = false
                    session.message("تم إرسال طلبك، سنُعلمك عند قبوله")
                    nav.popBackStack()
                }
            })
        }
    }
}
