package com.gazahub.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gazahub.core.dateOnly
import com.gazahub.core.dateTime
import com.gazahub.core.flag
import com.gazahub.core.has
import com.gazahub.core.int
import com.gazahub.core.jsonOf
import com.gazahub.core.label
import com.gazahub.core.list
import com.gazahub.core.obj
import com.gazahub.core.objOrNull
import com.gazahub.core.raw
import com.gazahub.core.serviceTypeLabels
import com.gazahub.core.str
import kotlinx.serialization.json.JsonObject

@Composable
fun TicketCard(t: JsonObject, admin: Boolean) {
    val nav = LocalNav.current
    val status = t.raw("status")
    AppCard(onClick = { nav.navigate("ticket/${t.int("id")}") }) {
        Row {
            Muted(t.str("ticket_number"), modifier = Modifier.weight(1f))
            StatusChip(label(status), statusColor(status))
        }
        Spacer(Modifier.height(6.dp))
        Bold(t.str("subject"), size = 15)
        val customer = t.objOrNull("customer")
        if (admin && customer != null) Muted(customer.str("name"))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip("أولوية ${label(t.raw("priority"))}", statusColor(t.raw("priority")))
            Spacer(Modifier.weight(1f))
            Muted(dateOnly(t.raw("created_at")))
        }
    }
}

@Composable
fun ServiceRequestCard(s: JsonObject, onManage: (() -> Unit)? = null) {
    val status = s.raw("status")
    AppCard(onClick = onManage) {
        Row {
            StatusChip(label(s.raw("type"), serviceTypeLabels))
            Spacer(Modifier.weight(1f))
            StatusChip(label(status), statusColor(status))
        }
        Spacer(Modifier.height(8.dp))
        Bold(s.str("subject"), size = 15)
        val description = s.str("description", "")
        if (description.isNotEmpty()) {
            Text(description, color = AppColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(6.dp))
        Row {
            Muted(s.objOrNull("customer")?.str("name").orEmpty(), modifier = Modifier.weight(1f))
            Muted(dateOnly(s.raw("created_at")))
        }
    }
}

@Composable
fun AdminTicketsScreen() {
    val api = LocalSession.current.api
    Screen("تذاكر الدعم") {
        FilteredPagedList(
            key = "adminTickets",
            searchHint = "بحث برقم التذكرة أو الموضوع",
            emptyText = "لا توجد تذاكر",
            filters = linkedMapOf(
                "" to "الكل", "open" to "مفتوحة", "in_progress" to "قيد المعالجة",
                "waiting" to "بانتظار الرد", "resolved" to "تم الحل", "closed" to "مغلقة",
            ),
            fetch = { page, search, status ->
                api.get("/admin/tickets", mapOf("page" to page, "search" to search, "status" to status)).toPage()
            },
        ) { TicketCard(it, admin = true) }
    }
}

@Composable
fun AdminRequestsScreen() {
    val session = LocalSession.current
    val action = rememberAction("requests")
    var managing by rememberSaveable { mutableStateOf<Int?>(null) }
    Screen("طلبات الخدمة") {
        FilteredPagedList(
            key = "adminRequests",
            emptyText = "لا توجد طلبات",
            filters = linkedMapOf(
                "" to "الكل", "pending" to "قيد الانتظار", "approved" to "موافق عليه",
                "in_progress" to "قيد التنفيذ", "completed" to "مكتمل", "rejected" to "مرفوض",
            ),
            fetch = { page, _, status ->
                session.api.get("/admin/service-requests", mapOf("page" to page, "status" to status)).toPage()
            },
        ) { s -> ServiceRequestCard(s) { managing = s.int("id") } }
    }
    managing?.let { id ->
        ChoiceSheet(
            "تغيير حالة الطلب",
            listOf("pending", "approved", "in_progress", "completed", "rejected").map { it to label(it) },
            { managing = null },
        ) { status ->
            action { session.api.put("/admin/service-requests/$id/status", jsonOf("status" to status)) }
        }
    }
}

/** Ticket thread, shared by the subscriber and the hub manager. */
@Composable
fun TicketDetailScreen(id: Int, admin: Boolean) {
    val session = LocalSession.current
    val base = if (admin) "/admin/tickets" else "/portal/tickets"
    val load = rememberLoad("ticket$id") { session.api.get("$base/$id").obj("ticket") }
    val action = rememberAction("ticket$id")
    var reply by rememberSaveable { mutableStateOf("") }
    var internal by rememberSaveable { mutableStateOf(false) }
    var choosingStatus by rememberSaveable { mutableStateOf(false) }
    val ticket = load.data

    Screen(
        ticket?.str("ticket_number", "تذكرة") ?: "تذكرة",
        actions = {
            if (admin && ticket != null) {
                IconButton({ choosingStatus = true }) { Icon(Icons.Default.SwapHoriz, "تغيير الحالة") }
            }
        },
        bottomBar = {
            if (ticket == null) return@Screen
            if (ticket.raw("status") == "closed") {
                Muted("هذه التذكرة مغلقة", 14, Modifier.navigationBarsPadding().padding(16.dp))
                return@Screen
            }
            Surface(color = Color.White, shadowElevation = 8.dp) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (admin) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(internal, { internal = it })
                            Text("ملاحظة داخلية (لا تظهر للعميل)")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Field(reply, { reply = it }, "اكتب ردك...", Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            enabled = !action.busy,
                            onClick = {
                                val text = reply.trim()
                                if (text.isNotEmpty()) {
                                    action {
                                        val body = if (admin) jsonOf("body" to text, "is_internal" to internal)
                                        else jsonOf("body" to text)
                                        session.api.post("$base/$id/replies", body)
                                        reply = ""
                                    }
                                }
                            },
                        ) { Icon(Icons.AutoMirrored.Filled.Send, "إرسال", tint = AppColors.Primary) }
                    }
                }
            }
        },
    ) {
        LoadBox(load) { t ->
            val replies = t.list("replies")
            PageList {
                item {
                    AppCard {
                        Row {
                            Bold(t.str("subject"), Modifier.weight(1f), size = 16)
                            StatusChip(label(t.raw("status")), statusColor(t.raw("status")))
                        }
                        val customer = t.objOrNull("customer")
                        if (admin && customer != null) Muted("العميل: ${customer.str("name")}", 13)
                        Spacer(Modifier.height(10.dp))
                        Text(t.str("description", ""))
                        Spacer(Modifier.height(8.dp))
                        Muted(dateTime(t.raw("created_at")))
                    }
                }
                item { SectionTitle("الردود") }
                if (replies.isEmpty()) item { EmptyState("لا توجد ردود بعد", Icons.Outlined.ChatBubbleOutline) }
                items(replies) { Bubble(it, admin) }
            }
        }
    }

    if (choosingStatus) {
        ChoiceSheet(
            "تغيير الحالة",
            listOf("open", "in_progress", "waiting", "resolved", "closed").map { it to label(it) },
            { choosingStatus = false },
        ) { status -> action { session.api.put("$base/$id/status", jsonOf("status" to status)) } }
    }
}

@Composable
private fun Bubble(r: JsonObject, admin: Boolean) {
    val internal = r.flag("is_internal")
    // The server must not send internal notes to subscribers; this is a second line of defence.
    if (internal && !admin) return
    val staff = r.has("user_id") || r.has("user")
    val mine = if (admin) staff else !staff
    val name = if (staff) r.obj("user").str("name", "فريق الدعم") else r.obj("customer").str("name", "العميل")
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterStart else Alignment.CenterEnd) {
        Surface(
            modifier = Modifier.fillMaxWidth(.8f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AppColors.Border),
            color = when {
                internal -> Color(0xFFFEF3E2)
                mine -> AppColors.Tint
                else -> Color.White
            },
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Bold(name, size = 12)
                    if (internal) StatusChip("ملاحظة داخلية", AppColors.Warning)
                }
                Spacer(Modifier.height(4.dp))
                Text(r.str("body", ""))
                Spacer(Modifier.height(4.dp))
                Muted(dateTime(r.raw("created_at")), 11)
            }
        }
    }
}

@Composable
fun NewTicketScreen() {
    val session = LocalSession.current
    val nav = LocalNav.current
    val action = rememberAction("newTicket")
    var subject by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableStateOf("medium") }
    var submitted by rememberSaveable { mutableStateOf(false) }

    Screen("تذكرة دعم جديدة") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(10.dp)) {
            Field(subject, { subject = it }, "الموضوع", error = if (submitted && subject.isBlank()) "هذا الحقل مطلوب" else null)
            Dropdown("الأولوية", listOf("low", "medium", "high", "urgent").map { it to label(it) }, priority) { priority = it }
            Field(
                description, { description = it }, "وصف المشكلة", lines = 5,
                error = if (submitted && description.isBlank()) "هذا الحقل مطلوب" else null,
            )
            PrimaryButton("إرسال", busy = action.busy, onClick = {
                submitted = true
                if (subject.isNotBlank() && description.isNotBlank()) {
                    action {
                        session.api.post(
                            "/portal/tickets",
                            jsonOf("subject" to subject.trim(), "description" to description.trim(), "priority" to priority),
                        )
                        session.message("تم إنشاء التذكرة")
                        nav.popBackStack()
                    }
                }
            })
        }
    }
}

@Composable
fun NewRequestScreen() {
    val session = LocalSession.current
    val nav = LocalNav.current
    val action = rememberAction("newRequest")
    var type by rememberSaveable { mutableStateOf("upgrade") }
    var subject by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }

    Screen("طلب خدمة جديد") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(10.dp)) {
            Dropdown("نوع الطلب", serviceTypeLabels.toList(), type) { type = it }
            Field(subject, { subject = it }, "الموضوع", error = if (submitted && subject.isBlank()) "هذا الحقل مطلوب" else null)
            Field(description, { description = it }, "تفاصيل (اختياري)", lines = 4)
            PrimaryButton("إرسال الطلب", busy = action.busy, onClick = {
                submitted = true
                if (subject.isNotBlank()) {
                    action {
                        val body = if (description.isBlank()) jsonOf("type" to type, "subject" to subject.trim())
                        else jsonOf("type" to type, "subject" to subject.trim(), "description" to description.trim())
                        session.api.post("/portal/service-requests", body)
                        session.message("تم إرسال الطلب")
                        nav.popBackStack()
                    }
                }
            })
        }
    }
}
