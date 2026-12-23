package com.gazahub.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.serialization.json.JsonObject

// ---- layout ------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = AppColors.Primary,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
        ),
    )
}

/** A pushed screen: app bar with back button. */
@Composable
fun Screen(
    title: String,
    actions: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val nav = LocalNav.current
    Scaffold(
        topBar = { AppBar(title, onBack = { nav.popBackStack() }, actions = actions) },
        bottomBar = bottomBar,
        containerColor = AppColors.Background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) { content() }
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val colors = CardDefaults.cardColors(containerColor = Color.White)
    val border = BorderStroke(1.dp, AppColors.Border)
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(padding), content = content)
    }
    if (onClick == null) {
        Card(modifier.fillMaxWidth(), shape = shape, colors = colors, border = border, content = body)
    } else {
        Card(onClick, modifier.fillMaxWidth(), shape = shape, colors = colors, border = border, content = body)
    }
}

/** Scrolling page body with the standard spacing. */
@Composable
fun PageList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String) {
    Row(Modifier.padding(top = 10.dp, bottom = 2.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(16.dp).background(AppColors.Success, RoundedCornerShape(4.dp)))
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}

@Composable
fun Muted(text: String, size: Int = 12, modifier: Modifier = Modifier) =
    Text(text, color = AppColors.Muted, fontSize = size.sp, modifier = modifier)

@Composable
fun Bold(text: String, modifier: Modifier = Modifier, size: Int = 14, color: Color = Color.Unspecified) =
    Text(text, fontWeight = FontWeight.ExtraBold, fontSize = size.sp, color = color, modifier = modifier)

@Composable
fun InfoRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, color = AppColors.Muted, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            Modifier.weight(1f),
            textAlign = TextAlign.End,
            fontWeight = if (bold) FontWeight.Black else FontWeight.Bold,
        )
    }
}

@Composable
fun StatusChip(text: String, color: Color = AppColors.Primary) {
    Text(
        text,
        color = color,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .background(color.copy(alpha = .12f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

fun statusColor(status: String?): Color = when (status) {
    "active", "paid", "completed", "resolved", "approved", "available", "ready", "delivered" -> AppColors.Success
    "unpaid", "rejected", "cancelled", "urgent", "expired", "high" -> AppColors.Danger
    "paused", "partial", "pending", "waiting", "draft", "reserved", "medium" -> AppColors.Warning
    else -> AppColors.Primary
}

/** Square tinted icon used at the start of list rows. */
@Composable
fun IconTile(icon: ImageVector, color: Color = AppColors.Primary) {
    Box(Modifier.background(color.copy(alpha = .12f), RoundedCornerShape(12.dp)).padding(10.dp)) {
        Icon(icon, null, tint = color)
    }
}

@Composable
fun Avatar(name: String, size: Dp = 42.dp, filled: Boolean = false) {
    Box(
        Modifier.size(size).background(
            if (filled) AppColors.Primary else AppColors.Primary.copy(alpha = .1f),
            CircleShape,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1).ifEmpty { "?" },
            color = if (filled) Color.White else AppColors.Primary,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * .4f).sp,
        )
    }
}

data class Stat(val label: String, val value: String, val icon: ImageVector, val color: Color = AppColors.Primary)

@Composable
fun StatGrid(stats: List<Stat>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        stats.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { s ->
                    AppCard(Modifier.weight(1f), padding = PaddingValues(14.dp)) {
                        Box(Modifier.background(s.color.copy(alpha = .1f), RoundedCornerShape(12.dp)).padding(8.dp)) {
                            Icon(s.icon, null, Modifier.size(20.dp), tint = s.color)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(s.value, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1)
                        Text(s.label, color = AppColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun GradientHeader(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(AppColors.Gradient, RoundedCornerShape(22.dp)).padding(20.dp),
        content = content,
    )
}

// ---- states -------------------------------------------------------------------

@Composable
fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun EmptyState(text: String, icon: ImageVector = Icons.Outlined.Inbox) {
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(56.dp), tint = AppColors.Border)
        Spacer(Modifier.height(12.dp))
        Text(text, color = AppColors.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
fun ErrorView(message: String, onRetry: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.CloudOff, null, Modifier.size(52.dp), tint = AppColors.Danger)
        Spacer(Modifier.height(12.dp))
        Text(message, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (onRetry != null) {
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onRetry) {
                Icon(Icons.Default.Refresh, null)
                Spacer(Modifier.width(6.dp))
                Text("إعادة المحاولة")
            }
        }
    }
}

/** Loading / error / content switch with pull-to-refresh. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T : Any> LoadBox(load: LoadViewModel<T>, content: @Composable (T) -> Unit) {
    val data = load.data
    val error = load.error
    when {
        data != null -> PullToRefreshBox(load.refreshing, load::reload, Modifier.fillMaxSize()) { content(data) }
        error != null -> ErrorView(error, load::reload)
        else -> Loading()
    }
}

// ---- paged lists ----------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagedList(
    key: String,
    emptyText: String,
    fetch: suspend (page: Int, search: String) -> Page,
    searchHint: String? = null,
    header: @Composable () -> Unit = {},
    itemContent: @Composable (JsonObject) -> Unit,
) {
    val vm = viewModel<PagedViewModel>(key = "paged:$key")
    val tick by LocalSession.current.tick.collectAsStateWithLifecycle()
    LaunchedEffect(vm, tick) { vm.sync(tick, fetch) }

    Column(Modifier.fillMaxSize()) {
        if (searchHint != null) {
            SearchField(vm.search, { vm.search = it }, searchHint, onSearch = vm::reload)
        }
        header()
        val error = vm.error
        when {
            error != null -> ErrorView(error, vm::reload)
            vm.loading && vm.items.isEmpty() -> Loading()
            else -> PullToRefreshBox(vm.loading, vm::reload, Modifier.fillMaxSize()) {
                PageList {
                    if (vm.items.isEmpty()) item { EmptyState(emptyText) }
                    itemsIndexed(vm.items) { index, row ->
                        if (index >= vm.items.lastIndex - 2) LaunchedEffect(vm.items.size) { vm.loadMore() }
                        itemContent(row)
                    }
                    if (vm.loadingMore) {
                        item {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A [PagedList] with status chips; [filters] maps the query value ('' = all) to its label. */
@Composable
fun FilteredPagedList(
    key: String,
    filters: Map<String, String>,
    emptyText: String,
    fetch: suspend (page: Int, search: String, filter: String) -> Page,
    searchHint: String? = null,
    itemContent: @Composable (JsonObject) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf("") }
    PagedList(
        key = "$key:$filter",
        emptyText = emptyText,
        searchHint = searchHint,
        fetch = { page, search -> fetch(page, search, filter) },
        header = { ChipRow(filters, filter) { filter = it } },
        itemContent = itemContent,
    )
}

@Composable
fun ChipRow(options: Map<String, String>, selected: String, onSelect: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, text) ->
            item {
                FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(text) })
            }
        }
    }
}

// ---- inputs --------------------------------------------------------------------

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, hint: String, onSearch: () -> Unit = {}) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(hint) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange(""); onSearch() }) { Icon(Icons.Default.Close, "مسح") }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    ltr: Boolean = false,
    secret: Boolean = false,
    /** A password field, whether or not it is currently shown: the keyboard must not learn it. */
    password: Boolean = secret,
    lines: Int = 1,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        // A generous cap keeps a stray paste from building a huge request.
        onValueChange = { onChange(it.take(2000)) },
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = lines == 1,
        minLines = lines,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else keyboard,
            autoCorrectEnabled = !password && !ltr,
        ),
        textStyle = if (ltr) TextStyle(textDirection = TextDirection.Ltr, fontSize = 16.sp) else MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(14.dp),
        trailingIcon = trailing,
    )
}

/** Accepts "12.5" as well as Arabic digits and separators typed on an Arabic keyboard. */
fun parseAmount(text: String): Double? = text.trim()
    .map {
        when (it) {
            in '٠'..'٩' -> '0' + (it - '٠')
            in '۰'..'۹' -> '0' + (it - '۰')
            '٫', ',' -> '.'
            else -> it
        }
    }
    .joinToString("")
    .toDoubleOrNull()
    ?.takeIf { it.isFinite() }

/** [options] maps each value to its label. */
@Composable
fun <T> Dropdown(label: String, options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { open = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Muted(label, 11)
                Text(options.firstOrNull { it.first == selected }?.second ?: "اختر", color = AppColors.Text)
            }
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(open, { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { open = false; onSelect(value) })
            }
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    busy: Boolean = false,
    icon: ImageVector? = null,
    color: Color = AppColors.Primary,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
        } else {
            if (icon != null) {
                Icon(icon, null, Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: ImageVector? = null,
    enabled: Boolean = true,
    color: Color = AppColors.Primary,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontWeight = FontWeight.Bold)
    }
}

// ---- overlays ---------------------------------------------------------------------

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
    confirm: String = "تأكيد",
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

/** Dialog with form fields; [onConfirm] returns false to keep it open. */
@Composable
fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    confirm: String,
    onConfirm: () -> Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp), content = content)
        },
        confirmButton = { TextButton(onClick = { if (onConfirm()) onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .navigationBarsPadding().imePadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** Sheet listing actions or statuses to pick from. */
@Composable
fun ChoiceSheet(title: String, options: List<Pair<String, String>>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    Sheet(onDismiss) {
        Bold(title, size = 16)
        options.forEach { (value, text) ->
            TextButton(onClick = { onDismiss(); onPick(value) }, modifier = Modifier.fillMaxWidth()) { Text(text) }
        }
    }
}
