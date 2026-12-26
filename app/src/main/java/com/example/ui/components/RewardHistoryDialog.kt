package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cloud.RewardHistory
import java.text.DateFormat
import java.util.Date

@Composable
internal fun RewardHistoryDialog(history: RewardHistory, syncing: Boolean, online: Boolean,
    sync: () -> Unit, close: () -> Unit) {
    var pendingOnly by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val date = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val rows = history.rows.filter { !pendingOnly || it.pending }.sortedByDescending { it.at }
    AlertDialog(onDismissRequest = close, title = { Text("Reward history") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Latest wallet activity · Each amount is for one action.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !pendingOnly, onClick = { pendingOnly = false }, label = { Text("All") })
                FilterChip(selected = pendingOnly, onClick = { pendingOnly = true },
                    label = { Text("Pending · ${history.rows.count { it.pending }}") })
            }
            if (history.loading || syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
            history.message?.let { Text(it) }
            if (rows.isEmpty() && !history.loading && history.message == null)
                Text(if (pendingOnly) "No pending rewards in recent activity." else "No recent rewards.")
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(rows) { row ->
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(row.label, fontWeight = FontWeight.Bold)
                            if (row.at > 0L) Text(date.format(Date(row.at)), style = MaterialTheme.typography.labelSmall)
                            Text(row.state, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            if (row.amount.isNotBlank()) Text(row.amount)
                            if (row.refundCoins > 0 || row.refundGems > 0) {
                                Text("Applied to your refund balance · ${row.refundCoins} coins · ${row.refundGems} gems",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            row.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            if (row.next > 0) Text("Next sync check after " + date.format(Date(row.next)),
                                style = MaterialTheme.typography.bodySmall)
                            if (row.ref.isNotBlank()) SelectionContainer { Text("Ref " + row.ref, style = MaterialTheme.typography.labelSmall) }
                            if (row.ref.isNotBlank() && (row.pending || row.state == "Base credited" || row.state == "Adjusted")) {
                                var missingMail by remember(row.ref) { mutableStateOf(false) }
                                TextButton(onClick = {
                                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@potatomath.net?subject=" +
                                        Uri.encode("Reward " + row.ref)))
                                    missingMail = runCatching { context.startActivity(intent) }.isFailure
                                }) { Text("Contact support") }
                                if (missingMail) SelectionContainer { Text("support@potatomath.net") }
                            }
                        }
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Done") } },
        dismissButton = { TextButton(onClick = sync, enabled = online && !syncing && !history.loading) { Text("Sync now") } })
}
