package com.gazahub.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.gazahub.app.BuildConfig
import com.gazahub.core.ApiException
import com.gazahub.core.HubChoice
import com.gazahub.core.HubList

/** Hub logo from the server, with a built-in icon while loading or on failure. */
@Composable
fun HubLogo(url: String?, size: Dp, light: Boolean = true) {
    val tint = if (light) Color.White else AppColors.Primary
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * .31f))
            .background(if (light) Color.White.copy(alpha = .14f) else AppColors.Tint)
            .padding(size * .14f),
        contentAlignment = Alignment.Center,
    ) {
        val icon = rememberVectorPainter(Icons.Outlined.Hub)
        // The address comes from the server: never let it name a local file or plain http.
        if (url == null || !url.startsWith("https://")) {
            Icon(Icons.Outlined.Hub, null, Modifier.size(size * .52f), tint = tint)
        } else {
            AsyncImage(url, null, Modifier.fillMaxSize(), placeholder = icon, error = icon)
        }
    }
}

@Composable
fun SplashView() {
    val branding by LocalSession.current.branding.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().background(AppColors.Gradient),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HubLogo(branding.logoUrl, 110.dp)
        Spacer(Modifier.height(18.dp))
        Text(branding.hubName, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(28.dp))
        CircularProgressIndicator(Modifier.size(26.dp), color = AppColors.Success)
    }
}

/** First step: pick the hub. */
@Composable
fun HubPickerScreen() {
    val session = LocalSession.current
    var attempt by remember { mutableIntStateOf(0) }
    var server by rememberSaveable { mutableStateOf(session.baseUrl()) }
    var showServer by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val hubs by produceState<Result<HubList>?>(null, attempt) {
        value = null
        value = runCatching { HubList.from(session.api.get("/hubs")) }
    }
    // A single-hub server: nothing to pick, go straight to sign-in.
    LaunchedEffect(hubs) {
        if (hubs?.getOrNull()?.multiHub == false) session.selectHub(HubChoice(""))
    }

    Column(
        Modifier.fillMaxSize().background(AppColors.Gradient).systemBarsPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Icon(Icons.Outlined.Hub, null, Modifier.size(56.dp), tint = Color.White)
        Spacer(Modifier.height(12.dp))
        Text("غزة هب", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
        Text("اختر الهب الخاص بك للمتابعة", color = Color.White.copy(alpha = .85f), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(18.dp))
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .background(AppColors.Background, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val result = hubs
                val list = result?.getOrNull()
                val failure = result?.exceptionOrNull()
                when {
                    failure != null -> ErrorView(ApiException.from(failure).message) { attempt++ }
                    list == null || !list.multiHub -> Loading()
                    else -> Column {
                        SearchField(query, { query = it }, "ابحث عن الهب")
                        val shown = list.hubs.filter { it.name.contains(query.trim(), ignoreCase = true) }
                        if (shown.isEmpty()) EmptyState("لا توجد هبات مطابقة")
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(shown) { hub ->
                                AppCard(onClick = { session.selectHub(hub) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        HubLogo(hub.logoUrl, 48.dp, light = false)
                                        Spacer(Modifier.width(12.dp))
                                        Bold(hub.name.ifEmpty { "-" }, Modifier.weight(1f), size = 16)
                                        Icon(Icons.Default.ChevronLeft, null)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            TextButton(onClick = { showServer = !showServer }) {
                Icon(Icons.Outlined.Dns, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("إعدادات الخادم")
            }
            if (showServer) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Field(server, { server = it }, "عنوان المنصة", Modifier.weight(1f), keyboard = KeyboardType.Uri, ltr = true)
                    Spacer(Modifier.width(8.dp))
                    PrimaryButton(
                        "اتصال",
                        onClick = {
                            if (server.isNotBlank()) {
                                session.setBaseUrl(server)
                                server = session.baseUrl()
                                attempt++
                            }
                        },
                        modifier = Modifier,
                    )
                }
            }
        }
    }
}

/** Second step: sign in to the chosen hub. */
@Composable
fun LoginScreen() {
    val session = LocalSession.current
    val branding by session.branding.collectAsStateWithLifecycle()
    val action = rememberAction("login")
    var login by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var hidden by remember { mutableStateOf(true) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    // Shown once the server says this account uses two-factor.
    var needsCode by rememberSaveable { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().background(AppColors.Gradient).systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HubLogo(branding.logoUrl, 84.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            branding.hubName,
            color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
        )
        Text("سجّل دخولك للمتابعة", color = Color.White.copy(alpha = .8f), fontWeight = FontWeight.SemiBold)
        if (session.baseUrl() != BuildConfig.API_BASE_URL) {
            Text("الخادم: ${session.baseUrl()}", color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(28.dp))
        AppCard {
            Field(
                login, { login = it }, "البريد الإلكتروني أو رقم الهاتف",
                keyboard = KeyboardType.Email, ltr = true,
                error = if (submitted && login.isBlank()) "هذا الحقل مطلوب" else null,
            )
            Spacer(Modifier.height(10.dp))
            Field(
                password, { password = it }, "كلمة المرور",
                secret = hidden, password = true, ltr = true,
                error = if (submitted && password.isEmpty()) "هذا الحقل مطلوب" else null,
                trailing = {
                    IconButton(onClick = { hidden = !hidden }) {
                        Icon(if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility, "إظهار كلمة المرور")
                    }
                },
            )
            if (needsCode) {
                Spacer(Modifier.height(10.dp))
                Field(code, { code = it }, "رمز التحقق", ltr = true)
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton("تسجيل الدخول", busy = action.busy, onClick = {
                submitted = true
                if (login.isNotBlank() && password.isNotEmpty()) {
                    action {
                        try {
                            session.login(login, password, code)
                        } catch (e: ApiException) {
                            if ("code" in e.fieldErrors) needsCode = true
                            throw e
                        }
                    }
                }
            })
        }
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = { session.selectHub(null) }, enabled = !action.busy) {
            Icon(Icons.Default.SwapHoriz, null, tint = Color.White.copy(alpha = .7f))
            Spacer(Modifier.width(6.dp))
            Text("تغيير الهب", color = Color.White.copy(alpha = .7f))
        }
    }
}

@Composable
fun ChangePasswordScreen() {
    val session = LocalSession.current
    val nav = LocalNav.current
    val action = rememberAction("password")
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    Screen("تغيير كلمة المرور") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Field(
                current, { current = it }, "كلمة المرور الحالية", secret = true, ltr = true,
                error = if (submitted && current.isEmpty()) "هذا الحقل مطلوب" else null,
            )
            Field(
                new, { new = it }, "كلمة المرور الجديدة", secret = true, ltr = true,
                error = if (submitted && new.length < 8) "8 أحرف على الأقل" else null,
            )
            Field(
                confirmation, { confirmation = it }, "تأكيد كلمة المرور", secret = true, ltr = true,
                error = if (submitted && confirmation != new) "كلمتا المرور غير متطابقتين" else null,
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton("حفظ", busy = action.busy, onClick = {
                submitted = true
                if (current.isNotEmpty() && new.length >= 8 && confirmation == new) {
                    action {
                        session.api.put(
                            "/auth/password",
                            com.gazahub.core.jsonOf(
                                "current_password" to current,
                                "password" to new,
                                "password_confirmation" to confirmation,
                            ),
                        )
                        session.reRegisterPush()
                        session.message("تم تغيير كلمة المرور")
                        nav.popBackStack()
                    }
                }
            })
        }
    }
}
