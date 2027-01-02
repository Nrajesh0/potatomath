package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.billing.*
import com.example.ui.components.ChunkyButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val SUPPORT = "support@potatomath.net"
private const val PLAY_HISTORY = "https://play.google.com/store/account/orderhistory"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CurrencyPrompt(gap: Shortfall, close: () -> Unit, open: () -> Unit) {
    ModalBottomSheet(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PackArt(if (gap.gems) "pack_gems_starter" else "pack_coins_treasury", Modifier.size(82.dp))
            Text(gap.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            ChunkyButton("Buy ${gap.unit} in Store", open, Modifier.fillMaxWidth(),
                containerColor = androidx.compose.ui.graphics.Color(0xFF3155D9),
                contentColor = androidx.compose.ui.graphics.Color.White, wrapLabel = true, testTag = "open_currency_store")
            TextButton(onClick = close) { Text("Not now") }
        }
    }
}

internal enum class HelpPage { HISTORY, DETAILS, REPORT, MAIL, CHECK }

internal fun supportDraft(order: StoreOrder?, issue: String, note: String, includeNumber: Boolean): String =
    buildString {
        appendLine("Potato Math • $issue")
        order?.let {
            appendLine("Pack: ${it.title} × ${it.quantity}")
            appendLine("Status: ${it.status}")
            it.paid?.let { paid -> appendLine("Google Play total: $paid") }
            it.date?.let { date -> appendLine("Verified: $date (${java.util.TimeZone.getDefault().id})") }
            if (includeNumber) it.number?.let { id -> appendLine("Google Play order: $id") }
            if (it.rewards.isNotEmpty()) appendLine("Original credit: ${it.rewards}")
            if (it.gemsRemoved > 0 || it.coinsRemoved > 0)
                appendLine("Reversed: ${it.gemsRemoved} gems, ${it.coinsRemoved} coins")
        }
        if (note.isNotBlank()) appendLine(note.trim().take(500))
        append("Potato Math ${com.example.BuildConfig.VERSION_NAME} • Android ${android.os.Build.VERSION.RELEASE}")
    }

@Composable
private fun OrderCard(order: StoreOrder, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PackArt(order.product, Modifier.size(56.dp))
            Column(Modifier.weight(1f)) {
                Text(order.title, style = MaterialTheme.typography.titleMedium)
                if (order.rewards.isNotEmpty()) Text(order.rewards)
                order.date?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text(order.status, color = MaterialTheme.colorScheme.primary)
            }
            Text("Details ›", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun PlayHistoryLink() {
    val context = LocalContext.current
    var fallback by remember { mutableStateOf(false) }
    TextButton(onClick = {
        fallback = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_HISTORY))) }.isFailure
    }) { Text("Open Google Play order history") }
    if (fallback) Text("Play Store → Profile → Payments & subscriptions → Budget & history")
}

@Composable
internal fun PaymentHelp(
    initial: HelpPage, state: BillingUiState, signedIn: Boolean, online: Boolean,
    load: suspend () -> OrderPage, retry: () -> Unit, recover: (String) -> Unit, close: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var page by remember { mutableStateOf(initial) }
    var selected by remember { mutableStateOf<StoreOrder?>(null) }
    var rows by remember { mutableStateOf<List<StoreOrder>>(emptyList()) }
    var more by remember { mutableStateOf<(suspend () -> OrderPage)?>(null) }
    var activity by remember { mutableStateOf(emptyList<String>()) }
    var expanded by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var lookup by remember { mutableStateOf(false) }
    var issue by remember { mutableStateOf("Payment issue") }
    var note by remember { mutableStateOf("") }
    var includeNumber by remember { mutableStateOf(false) }
    var noMail by remember { mutableStateOf(false) }
    var reportParent by remember { mutableStateOf(initial) }
    fun fetch(next: (suspend () -> OrderPage)? = null) {
        if (loading || !online || !signedIn) return
        loading = true
        failed = false
        scope.launch {
            try {
                val result = (next ?: load)()
                rows = if (next == null) result.orders else rows + result.orders
                if (next == null) activity = result.activity
                more = result.next
                loaded = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(page, online, signedIn) {
        if (page == HelpPage.HISTORY && !loaded && !failed) fetch()
    }
    fun report(order: StoreOrder?) {
        reportParent = page
        selected = order
        note = ""
        includeNumber = order?.number != null
        noMail = false
        issue = if (order?.status == "Pending") "Payment pending" else "Payment issue"
        page = HelpPage.REPORT
    }
    fun back() {
        when {
            lookup -> lookup = false
            page == HelpPage.MAIL -> page = HelpPage.REPORT
            page == HelpPage.REPORT && reportParent != HelpPage.REPORT -> page = reportParent
            page == HelpPage.DETAILS -> page = HelpPage.HISTORY
            else -> close()
        }
    }
    BackHandler { back() }
    val t = MaterialTheme.typography
    val pending = state.pendingProductIds.map { StoreOrder(it, null, null, 0, 0, 0, 0, "Pending") }
    val busy = state.checkingOrders || state.recoveringReceipt || state.isPurchasingProductId != null ||
        state.verifyingProductIds.isNotEmpty()
    val order = selected?.let { row ->
        if (row.number != null && state.checkedOrderHash == orderFingerprint(row.number))
            row.copy(paid = state.checkedTotal ?: row.paid) else row
    }
    val scroll = key(page, lookup) { rememberScrollState() }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().verticalScroll(scroll).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = { back() }) { Text("← Back") }
            Text(when {
                lookup -> "Find an order"
                page == HelpPage.HISTORY -> "Order history"
                page == HelpPage.DETAILS -> "Order details"
                page == HelpPage.MAIL -> "Review your email"
                page == HelpPage.CHECK -> "Check your payment"
                else -> "What went wrong?"
            }, style = t.headlineMedium, fontWeight = FontWeight.Bold)
            if (lookup && state.orderLookupEnabled && online && signedIn) {
                Text("Find the GPA number in your Google Play receipt email.")
                if (!busy) ReceiptForm({ lookup = false }) {
                    lookup = false
                    recover(it)
                } else Text("Checking orders…")
            } else when (page) {
                HelpPage.HISTORY -> {
                    Text("Google Play purchases linked to this account")
                    if (!signedIn) Text("Sign in to the account you used to buy your pack.")
                    else if (!online) Text("Reconnect and finish account sync to load orders.")
                    else {
                        (pending + rows).forEach { row ->
                            OrderCard(row) { selected = row; page = HelpPage.DETAILS }
                        }
                        if (loading) Text("Loading orders…")
                        if (failed) Text("Couldn’t load orders. Check your connection.")
                        if (loaded && !loading && rows.isEmpty() && pending.isEmpty()) Text("No linked purchases yet.")
                        if (!loading && more != null) TextButton(onClick = { fetch(more) }) { Text("Load older orders") }
                        if (!loading) TextButton(onClick = { fetch() }) { Text("Refresh history") }
                        if (activity.isNotEmpty()) {
                            TextButton(onClick = { expanded = !expanded }) {
                                Text(if (expanded) "Hide wallet activity" else "Recent wallet activity")
                            }
                            if (expanded) {
                                Text("Last 20 synced earnings and spends on this device. Pack adjustments appear in order details.")
                                activity.forEach { Text(it, style = t.bodySmall) }
                            }
                        }
                    }
                    if (state.recoveringReceipt) Text("Checking receipt…")
                    if (state.checkedOrderHash != null) Text("Receipt verified. Refresh history to see the latest credit.")
                    Text("Can’t find an order?", style = t.titleMedium)
                    Text("Check the Google account on your receipt. Cancelled or unconfirmed payments may only appear in Google Play.")
                    if (signedIn && online && state.orderLookupEnabled) {
                        TextButton(onClick = { lookup = true }, enabled = !busy) { Text("Find by order number") }
                    }
                    PlayHistoryLink()
                    TextButton(onClick = { report(null) }) { Text("Email support") }
                }
                HelpPage.DETAILS -> if (order != null) {
                    PackArt(order.product, Modifier.size(80.dp))
                    Text("${order.title} × ${order.quantity}", style = t.titleLarge)
                    Text(order.status, color = MaterialTheme.colorScheme.primary)
                    order.date?.let { Text("Verified $it") }
                    order.number?.let { id ->
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Google Play order", id))
                        }) { Text("${order.masked}   Copy order ID") }
                    }
                    if (order.status == "Pending") {
                        Text("Waiting for Google Play. Don’t pay again. Reopen Potato Math online to check for delivery.")
                    } else {
                        Text("Original credit • ${order.rewards.ifBlank { "Unavailable" }}")
                        Text("Reversed • ${order.gemsRemoved} gems + ${order.coinsRemoved} coins")
                        Text("Net credit • ${order.gems - order.gemsRemoved} gems + ${order.coins - order.coinsRemoved} coins")
                    }
                    val number = order.number
                    if (order.movements.isNotEmpty()) {
                        Text("Pack history", style = t.titleMedium)
                        order.movements.forEach { movement -> Text(movement, style = t.bodySmall) }
                    }
                    if (order.isTest) Text("Test purchase • excluded from sales")
                    else if (order.paid != null) Text("Original total • ${order.paid}", style = t.titleMedium)
                    else if (number != null && state.orderLookupEnabled && online && signedIn &&
                        order.status == "Delivered" && state.checkedOrderHash != orderFingerprint(number)) {
                        TextButton(onClick = { recover(number) }, enabled = !busy) {
                            Text(if (busy) "Checking…" else "Verify order and show amount paid")
                        }
                    }
                    Text("See Google Play for the original charge and refund details.")
                    PlayHistoryLink()
                    Text("Missing rewards? Check your wallet before making another purchase.")
                    ChunkyButton(if (busy) "Checking…" else "Refresh wallet", retry, Modifier.fillMaxWidth(), enabled = !busy && online)
                    TextButton(onClick = { report(order) }) { Text("Report a problem with this order") }
                }
                HelpPage.CHECK -> {
                    val product = state.helpProduct ?: state.pendingProductIds.singleOrNull()
                    val pack = product?.let { StorePackCatalog.byProductId(it) }
                    if (pack != null) {
                        PackArt(pack.productId, Modifier.size(72.dp))
                        Text(pack.title, style = t.titleLarge)
                    }
                    val waiting = product != null && product in state.pendingProductIds
                    Text(if (waiting) "Waiting for Google Play. Reopen Potato Math online to check for delivery."
                        else "We couldn’t confirm this payment. Check Google Play before trying again.")
                    Text("If you see a debit or a pending order, don’t pay again. If Play says Failed, check your payment method.")
                    PlayHistoryLink()
                    ChunkyButton(if (busy) "Checking…" else "Check order status", retry, Modifier.fillMaxWidth(), enabled = online && !busy)
                    TextButton(onClick = { page = HelpPage.HISTORY }) { Text("Order history") }
                    TextButton(onClick = { report(pack?.let { StoreOrder(it.productId, null, null, 0, 0, 0, 0,
                        if (waiting) "Pending" else "Unconfirmed") }) }) { Text("Email support") }
                }
                HelpPage.REPORT -> {
                    order?.let { Text(it.title, style = t.titleMedium) }
                    if (order == null) TextButton(onClick = { page = HelpPage.HISTORY }) { Text("Choose a purchase from order history") }
                    Text("If you were charged, don’t pay again. Select the problem and review your message.")
                    listOf("Missing gems", "Missing coins", "Nothing received", "Payment pending",
                        "Payment failed or debited", "Duplicate charge", "Refund question", "Other").forEach { kind ->
                        TextButton(onClick = { issue = kind; page = HelpPage.MAIL }) { Text(kind) }
                    }
                    PlayHistoryLink()
                }
                HelpPage.MAIL -> {
                    Text("To • $SUPPORT")
                    if (order?.number != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeNumber, onCheckedChange = { includeNumber = it })
                        Text("Include my Google Play order ID")
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it.take(500) },
                        modifier = Modifier.fillMaxWidth(), minLines = 2,
                        label = { Text("Optional details") },
                        placeholder = { Text("Pack, date, amount paid and what you received") })
                    Text("No receipt needed. Never share a PIN, OTP, password or card details.")
                    val body = supportDraft(order, issue, note, includeNumber)
                    SelectionContainer { Text(body, style = t.bodyMedium) }
                    ChunkyButton("Open email app", {
                        val uri = Uri.parse("mailto:$SUPPORT?subject=" + Uri.encode("Potato Math • $issue") +
                            "&body=" + Uri.encode(body))
                        noMail = runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, uri)) }.isFailure
                    }, Modifier.fillMaxWidth())
                    if (noMail) Text("No email app found. Copy the message above and email us from your browser.")
                }
            }
            HorizontalDivider()
            SelectionContainer { Text("$SUPPORT\nWe’ll reply within 24 hours.", style = t.bodyMedium) }
        }
    }
}
