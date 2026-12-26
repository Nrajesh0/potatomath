package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.cloud.DeletionRecovery

@Composable
internal fun SaveReviewNotice(online: Boolean, busy: Boolean, review: () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("save_review_notice")) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Sync, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Two saves found", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(if (online) "Keep practising here. Review both saves before backing up or spending coins."
                else "Progress stays on this phone. Reconnect to compare your saves.",
                style = MaterialTheme.typography.bodyMedium)
            FilledTonalButton(onClick = review, enabled = online && !busy, modifier = Modifier.align(Alignment.End)) {
                Text(if (busy) "Checking saves…" else "Review saves")
            }
        }
    }
}

@Composable
internal fun RestoreProgressDialog(
    deletion: Boolean, online: Boolean, busy: Boolean, retry: () -> Unit, guest: () -> Unit
) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(1200); slow = true }
    AlertDialog(
        onDismissRequest = {},
        icon = {
            if (busy || !slow) CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 3.dp)
            else Icon(if (online) Icons.Rounded.Sync else Icons.Rounded.CloudOff, null)
        },
        title = { Text(when {
            deletion -> "Check deletion status"
            !slow || busy -> "Looking for your save"
            !online -> "You’re offline"
            else -> "Waiting for your save"
        }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (deletion) "We haven’t confirmed whether deletion went through. Account changes are paused until we know."
                    else "We’ll check for existing progress before starting a new save.")
                if (slow || deletion) Text("Playing as Guest signs you out and opens a separate save on this phone.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            if (slow || deletion) Button(onClick = retry, enabled = online && !busy, modifier = Modifier.testTag("restore_retry")) {
                Text(if (deletion) "Check status" else "Try again")
            }
        },
        dismissButton = {
            if (slow || deletion) TextButton(onClick = guest, modifier = Modifier.testTag("restore_guest")) {
                Text("Play as Guest")
            }
        }
    )
}

@Composable
internal fun GuestDeletionCheck() {
    val activity = androidx.activity.compose.LocalActivity.current
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf(emptyList<String>()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("You can check a recent deletion request from this phone.") }
    LaunchedEffect(Unit) { pending = DeletionRecovery.unresolved(context) }
    if (pending.isEmpty()) return
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Deletion status", fontWeight = FontWeight.Bold)
            Text(message, style = MaterialTheme.typography.bodyMedium)
            TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        for (uid in pending) {
                            if (DeletionRecovery.confirmReceipt(context, uid, deferCleanup = true)) {
                                if (activity != null) activity.recreate() else message = "Deletion confirmed. Reopen Potato Math to finish local cleanup."
                                return@launch
                            }
                        }
                        message = "We couldn’t confirm deletion. Check your connection or try signing in with the same account. No local saves were removed."
                    } finally { busy = false }
                }
            }) { Text(if (busy) "Checking…" else "Check status") }
        }
    }
}
