package com.gazahub.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gazahub.app.data.AuthState
import com.gazahub.app.data.PushTarget
import com.gazahub.app.data.Session
import com.gazahub.core.AuthUser

/**
 * Screen state belongs to one account: it is thrown away on sign-out, so the next
 * user never sees data the previous one loaded.
 */
class AccountScope : ViewModel() {
    private val owners = mutableMapOf<Int, ViewModelStoreOwner>()

    fun owner(account: Int): ViewModelStoreOwner = owners.getOrPut(account) {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }

    /** Called once the other account's screens have left the composition. */
    fun retainOnly(account: Int) {
        owners.keys.filter { it != account }.forEach { owners.remove(it)?.viewModelStore?.clear() }
    }

    override fun onCleared() = owners.values.forEach { it.viewModelStore.clear() }
}

@Composable
fun Root(session: Session) {
    AppTheme {
        CompositionLocalProvider(LocalSession provides session) {
            val auth by session.auth.collectAsStateWithLifecycle()
            val hub by session.hub.collectAsStateWithLifecycle()
            val messages = remember { SnackbarHostState() }
            var errorShown by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                session.messages.collect { message ->
                    errorShown = message.isError
                    messages.currentSnackbarData?.dismiss()
                    val result = messages.showSnackbar(
                        message.text,
                        actionLabel = message.action?.let { "عرض" },
                        duration = if (message.action != null) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) message.action?.invoke()
                }
            }

            val account = viewModel<AccountScope>()
            // Signed-out screens get their own slot (0) so login state is fresh too.
            val slot = (auth as? AuthState.SignedIn)?.user?.id ?: 0
            if (auth !is AuthState.Restoring) SideEffect { account.retainOnly(slot) }

            Surface(Modifier.fillMaxSize(), color = AppColors.Background) {
                Box(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides account.owner(slot)) {
                        when (val state = auth) {
                            AuthState.Restoring -> SplashView()
                            is AuthState.Failed -> ErrorView(state.message, session::restore)
                            AuthState.SignedOut -> if (hub == null) HubPickerScreen() else LoginScreen()
                            is AuthState.SignedIn -> key(state.user.id) { SignedIn(state.user) }
                        }
                    }
                    SnackbarHost(
                        messages,
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp),
                    ) { data ->
                        Snackbar(
                            Modifier.padding(12.dp),
                            containerColor = if (errorShown) AppColors.Danger else AppColors.Text,
                            action = data.visuals.actionLabel?.let { label ->
                                { TextButton(onClick = data::performAction) { Text(label, color = AppColors.Success) } }
                            },
                        ) { Text(data.visuals.message, color = Color.White) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedIn(user: AuthUser) {
    val session = LocalSession.current
    val nav = rememberNavController()
    val pending by session.pendingPush.collectAsStateWithLifecycle()

    AskNotificationPermission()

    CompositionLocalProvider(LocalNav provides nav) {
        NavHost(nav, startDestination = "home") {
            composable("home") { if (user.isAdmin) AdminShell(user) else PortalShell(user) }
            composable("password") { ChangePasswordScreen() }
            composable("notifications") { NotificationsScreen(user.isAdmin) }
            idRoute("order") { OrderDetailScreen(it, user.isAdmin) }
            idRoute("ticket") { TicketDetailScreen(it, user.isAdmin) }
            // Screens of one role only exist in that role's graph.
            if (user.isAdmin) {
                composable("orders") { AdminOrdersScreen() }
                composable("finance") { FinanceDashboardScreen() }
                composable("invoices") { AdminInvoicesScreen() }
                composable("collections") { CollectionsScreen() }
                composable("customers") { CustomersScreen() }
                composable("seats") { SeatsScreen() }
                composable("plans") { PlansScreen() }
                composable("products") { ProductsScreen() }
                composable("subscriptions") { SubscriptionsScreen() }
                composable("tickets") { AdminTicketsScreen() }
                composable("requests") { AdminRequestsScreen() }
                idRoute("session") { SessionDetailScreen(it) }
                idRoute("subscriber") { SubscriberDetailScreen(it) }
            } else {
                composable("catalog") { CatalogScreen() }
                composable("myorders") { MyOrdersScreen() }
                composable("newticket") { NewTicketScreen() }
                composable("newrequest") { NewRequestScreen() }
                composable("profile") { EditProfileScreen() }
                composable("pay") { PaymentScreen(user) }
                idRoute("invoice") { InvoiceDetailScreen(it) }
            }
        }
    }

    LaunchedEffect(pending) {
        val target = pending ?: return@LaunchedEffect
        session.pendingPush.value = null
        target.notificationId?.let(session::markRead)
        session.bump()
        nav.openPush(target, user.isAdmin)
    }
}

private fun androidx.navigation.NavGraphBuilder.idRoute(name: String, content: @Composable (Int) -> Unit) {
    composable("$name/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
        content(it.arguments?.getInt("id") ?: 0)
    }
}

/** Routes a push payload (or a saved notification's data) to its screen. */
fun NavController.openPush(target: PushTarget, admin: Boolean) {
    if (admin && target.type.startsWith("new_order")) navigate("orders")
    else target.orderId?.let { navigate("order/$it") }
}

@Composable
private fun AskNotificationPermission() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(permission)
        }
    }
}
