package com.gazahub.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventSeat
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gazahub.core.AuthUser
import com.gazahub.core.dateOnly
import com.gazahub.core.int
import com.gazahub.core.label
import com.gazahub.core.list
import com.gazahub.core.money
import com.gazahub.core.num
import com.gazahub.core.number
import com.gazahub.core.obj
import com.gazahub.core.raw
import com.gazahub.core.str
import kotlinx.serialization.json.JsonObject

@Composable
fun AdminShell(user: AuthUser) {
    val api = LocalSession.current.api
    val nav = LocalNav.current
    // Refreshed after every write and push.
    val pending = rememberLoad("pendingOrders") {
        api.get("/admin/orders", mapOf("status" to "pending")).int("total")
    }
    TabShell(
        listOf(
            Tab("لوحة التحكم", "الرئيسية", Icons.Outlined.Dashboard),
            Tab("الجلسات", "الجلسات", Icons.Outlined.Timer),
            Tab("نقطة البيع", "الكاشير", Icons.Outlined.PointOfSale),
            Tab("المشتركون", "المشتركون", Icons.Outlined.Groups),
            Tab("المزيد", "المزيد", Icons.Outlined.GridView),
        ),
        actions = {
            BadgeButton(Icons.Outlined.ShoppingBag, pending.data ?: 0, "طلبات المنتجات") { nav.navigate("orders") }
            NotificationsBell()
        },
    ) {
        when (it) {
            0 -> AdminOverview()
            1 -> AdminSessions()
            2 -> AdminPos()
            3 -> AdminSubscribers()
            else -> AdminMore(user)
        }
    }
}

@Composable
private fun AdminOverview() {
    val api = LocalSession.current.api
    val load = rememberLoad("overview") { api.get("/admin/overview") }
    LoadBox(load) { d ->
        val seats = d.obj("seats")
        fun n(key: String) = number(d.num(key))
        PageList {
            item {
                GradientHeader {
                    Text("إيرادات اليوم", color = Color.White.copy(alpha = .8f), fontWeight = FontWeight.SemiBold)
                    Text(money(d.num("revenue_today")), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    Text(
                        "نقداً: ${money(d.num("cash_today"))}  •  ${n("invoices_today")} فاتورة",
                        color = Color.White.copy(alpha = .85f), fontSize = 12.5.sp,
                    )
                }
            }
            item {
                StatGrid(
                    listOf(
                        Stat("جلسات نشطة", n("active_sessions"), Icons.Default.Wifi, AppColors.Success),
                        Stat("جلسات اليوم", n("sessions_today"), Icons.Outlined.Timer),
                        Stat("إجمالي العملاء", n("customers_total"), Icons.Outlined.Groups),
                        Stat("عملاء جدد اليوم", n("customers_today"), Icons.Default.PersonAdd, AppColors.Success),
                        Stat("اشتراكات نشطة", n("active_subscriptions"), Icons.Outlined.CardMembership),
                        Stat("ديون العملاء", money(d.num("customer_debts")), Icons.Outlined.AccountBalanceWallet, AppColors.Danger),
                        Stat("مخزون منخفض", n("low_stock_products"), Icons.Outlined.Inventory2, AppColors.Warning),
                        Stat("المقاعد المتاحة", "${seats.int("available")} / ${seats.int("total")}", Icons.Outlined.EventSeat),
                    ),
                )
            }
        }
    }
}

@Composable
private fun AdminMore(user: AuthUser) {
    val session = LocalSession.current
    val nav = LocalNav.current
    var leaving by remember { mutableStateOf(false) }

    @Composable
    fun Entry(icon: ImageVector, title: String, color: Color = AppColors.Primary, onClick: () -> Unit) {
        AppCard(onClick = onClick, padding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = color)
                Spacer(Modifier.width(16.dp))
                Bold(title, Modifier.weight(1f))
                Icon(Icons.Default.ChevronLeft, null)
            }
        }
    }

    fun go(route: String) = { nav.navigate(route) }

    PageList {
        item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(user.name, 52.dp, filled = true)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Bold(user.name, size = 16)
                        Muted(user.email ?: user.phone.orEmpty(), 13)
                    }
                }
            }
        }
        item { SectionTitle("الطلبات") }
        item { Entry(Icons.Outlined.ShoppingBag, "طلبات المنتجات", onClick = go("orders")) }
        item { SectionTitle("المالية") }
        item { Entry(Icons.Outlined.Insights, "لوحة المالية", onClick = go("finance")) }
        item { Entry(Icons.Outlined.Receipt, "الفواتير", onClick = go("invoices")) }
        item { Entry(Icons.Outlined.AccountBalanceWallet, "التحصيل والمدينون", onClick = go("collections")) }
        item { SectionTitle("إدارة الهب") }
        item { Entry(Icons.Outlined.Groups, "العملاء", onClick = go("customers")) }
        item { Entry(Icons.Outlined.EventSeat, "المقاعد", onClick = go("seats")) }
        item { Entry(Icons.Outlined.CardMembership, "الباقات", onClick = go("plans")) }
        item { Entry(Icons.Outlined.Inventory2, "المنتجات والمخزون", onClick = go("products")) }
        item { Entry(Icons.Outlined.Badge, "الاشتراكات", onClick = go("subscriptions")) }
        item { SectionTitle("الدعم") }
        item { Entry(Icons.Outlined.SupportAgent, "تذاكر الدعم", onClick = go("tickets")) }
        item { Entry(Icons.Outlined.Assignment, "طلبات الخدمة", onClick = go("requests")) }
        item { SectionTitle("الحساب") }
        item { Entry(Icons.Outlined.Lock, "تغيير كلمة المرور", onClick = go("password")) }
        item { Entry(Icons.AutoMirrored.Filled.Logout, "تسجيل الخروج", AppColors.Danger) { leaving = true } }
    }
    if (leaving) {
        ConfirmDialog("تسجيل الخروج", "هل تريد تسجيل الخروج؟", { leaving = false }) { session.logout() }
    }
}

@Composable
fun CustomerCard(c: JsonObject, onClick: (() -> Unit)? = null) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(c.str("name", "?"))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Bold(c.str("name"))
                Muted(c.str("phone"))
            }
            if (c.num("debt_balance") > 0) StatusChip(money(c.num("debt_balance")), AppColors.Danger)
        }
    }
}

@Composable
fun CustomersScreen() {
    val api = LocalSession.current.api
    Screen("العملاء") {
        FilteredPagedList(
            key = "customers",
            searchHint = "بحث بالاسم أو الهاتف أو البريد",
            emptyText = "لا يوجد عملاء",
            filters = linkedMapOf("" to "الكل", "active" to "نشط", "inactive" to "غير نشط"),
            fetch = { page, search, status ->
                api.get("/admin/customers", mapOf("page" to page, "search" to search, "status" to status)).toPage()
            },
        ) { CustomerCard(it) }
    }
}

@Composable
fun SeatGrid(seats: List<JsonObject>, modifier: Modifier = Modifier, onPick: ((JsonObject) -> Unit)? = null) {
    LazyVerticalGrid(
        GridCells.Adaptive(90.dp),
        modifier,
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(seats) { seat ->
            val status = seat.raw("current_status")
            val color = when (status) {
                "available" -> AppColors.Success
                "maintenance" -> AppColors.Warning
                else -> AppColors.Danger
            }
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.clip(shape).background(color.copy(alpha = .1f)).border(1.dp, color.copy(alpha = .5f), shape)
                    // Only free seats can be picked for a new session.
                    .clickable(enabled = onPick != null && status == "available") { onPick?.invoke(seat) }
                    .padding(vertical = 14.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Outlined.EventSeat, null, tint = color)
                Bold(seat.str("seat_number"), size = 16)
                Text(label(status), color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SeatsScreen() {
    val api = LocalSession.current.api
    val load = rememberLoad("seats") { api.get("/admin/seats").list("seats") }
    Screen("المقاعد") {
        LoadBox(load) { seats ->
            if (seats.isEmpty()) EmptyState("لا توجد مقاعد") else SeatGrid(seats, Modifier.fillMaxSize())
        }
    }
}

@Composable
fun PlansScreen() {
    val api = LocalSession.current.api
    val load = rememberLoad("plans") { api.get("/admin/plans").list("plans") }
    Screen("الباقات") {
        LoadBox(load) { plans ->
            PageList {
                if (plans.isEmpty()) item { EmptyState("لا توجد باقات") }
                plans.forEach { p ->
                    item {
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconTile(Icons.Outlined.CardMembership, AppColors.Success)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Bold(p.str("name"), size = 15)
                                    Muted("${p.str("duration_value", "")} ${p.str("duration_unit", "")}")
                                }
                                Bold(money(p.num("price")))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProductsScreen() {
    val api = LocalSession.current.api
    Screen("المنتجات") {
        PagedList(
            key = "products",
            searchHint = "بحث باسم المنتج",
            emptyText = "لا توجد منتجات",
            fetch = { page, search -> api.get("/admin/products", mapOf("page" to page, "search" to search)).toPage() },
        ) { p ->
            val low = p.num("current_quantity") <= p.num("low_stock_alert")
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Bold(p.str("name"))
                        Muted(p.str("category", ""))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Bold(money(p.num("selling_price")))
                        StatusChip(
                            "المخزون ${number(p.num("current_quantity"))}",
                            if (low) AppColors.Danger else AppColors.Success,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubscriptionsScreen() {
    val api = LocalSession.current.api
    Screen("الاشتراكات") {
        FilteredPagedList(
            key = "subscriptions",
            emptyText = "لا توجد اشتراكات",
            filters = linkedMapOf("" to "الكل", "active" to "نشط", "expired" to "منتهي", "cancelled" to "ملغي"),
            fetch = { page, _, status ->
                api.get("/admin/subscriptions", mapOf("page" to page, "status" to status)).toPage()
            },
        ) { s ->
            val status = s.raw("status")
            AppCard {
                Row {
                    Bold(s.obj("customer").str("name"), Modifier.weight(1f), size = 15)
                    StatusChip(label(status), statusColor(status))
                }
                Spacer(Modifier.height(6.dp))
                InfoRow("الباقة", s.obj("plan").str("name"))
                InfoRow("المقعد", s.obj("seat").str("seat_number"))
                InfoRow("الفترة", "${dateOnly(s.raw("start_date"))} ← ${dateOnly(s.raw("end_date"))}")
            }
        }
    }
}
