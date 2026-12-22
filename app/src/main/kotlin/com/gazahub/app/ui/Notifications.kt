package com.gazahub.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gazahub.app.data.PushTarget
import com.gazahub.core.dateTime
import java.time.OffsetDateTime
import java.time.ZoneId

/** App-bar icon with a count badge. */
@Composable
fun BadgeButton(icon: ImageVector, count: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick) {
        BadgedBox(badge = { if (count > 0) Badge { Text("$count") } }) { Icon(icon, description) }
    }
}

@Composable
fun NotificationsBell() {
    val nav = LocalNav.current
    val notifications by LocalSession.current.notifications.collectAsStateWithLifecycle()
    BadgeButton(Icons.Outlined.Notifications, notifications.count { !it.read }, "الإشعارات") {
        nav.navigate("notifications")
    }
}

/** Server timestamps carry an offset; show them in the phone's time zone. */
private fun localTime(value: String): String {
    // java.time needs API 26; older phones show the server's time as sent.
    if (android.os.Build.VERSION.SDK_INT < 26) return dateTime(value)
    val local = runCatching {
        OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime().toString()
    }.getOrDefault(value)
    return dateTime(local)
}

@Composable
fun NotificationsScreen(admin: Boolean) {
    val session = LocalSession.current
    val nav = LocalNav.current
    val list by session.notifications.collectAsStateWithLifecycle()
    var clearing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { session.refreshNotifications() }

    Screen(
        "الإشعارات",
        actions = {
            if (list.any { !it.read }) {
                IconButton(session::markAllRead) { Icon(Icons.Default.DoneAll, "تحديد الكل كمقروء") }
            }
            if (list.isNotEmpty()) {
                IconButton({ clearing = true }) { Icon(Icons.Outlined.Delete, "مسح السجل") }
            }
        },
    ) {
        PageList {
            if (list.isEmpty()) item { EmptyState("لا توجد إشعارات بعد") }
            items(list) { n ->
                AppCard(onClick = {
                    session.markRead(n.id)
                    nav.openPush(PushTarget(n.data["order_id"]?.toIntOrNull(), n.data["type"].orEmpty(), n.id), admin)
                }) {
                    Row {
                        Box(
                            Modifier.padding(top = 6.dp).size(9.dp)
                                .background(if (n.read) Color.Transparent else AppColors.Success, CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.title, fontWeight = if (n.read) FontWeight.SemiBold else FontWeight.Black)
                            if (n.body.isNotEmpty()) Text(n.body, fontSize = 13.sp)
                            Muted(localTime(n.createdAt), 11)
                        }
                    }
                }
            }
        }
    }
    if (clearing) {
        ConfirmDialog("مسح السجل", "حذف كل الإشعارات المحفوظة؟", { clearing = false }) {
            session.clearNotifications()
        }
    }
}
