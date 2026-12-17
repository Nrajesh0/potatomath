package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cloud.CloudAccess

internal val CloudAccess.requiresAccountAction: Boolean
    get() = this == CloudAccess.Reauthenticate || this == CloudAccess.SwitchRequired

internal fun cloudSyncDetail(
    access: CloudAccess, online: Boolean, retryPending: Boolean, reviewSaves: Boolean
): String? = when {
    reviewSaves -> "Two saves found. Review them to resume backup."
    access == CloudAccess.SwitchRequired -> "Another device is active. Review the switch to back up here."
    access == CloudAccess.Reauthenticate -> "Your progress is on this phone. Sign out and sign back in with this account to resume backups."
    !online -> "Saved on this phone. We’ll sync when you reconnect."
    access == CloudAccess.Checking -> "Checking your cloud save…"
    access == CloudAccess.Paused || retryPending -> "Saved on this phone. We’ll retry automatically."
    else -> null
}

@Composable
internal fun AccountActionNotice(access: CloudAccess, onAction: () -> Unit, dismiss: () -> Unit) {
    if (!access.requiresAccountAction) return
    val switchRequired = access == CloudAccess.SwitchRequired
    Surface(Modifier.fillMaxWidth().testTag("local_save_notice"),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudOff, null, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(if (switchRequired) "Another device is active" else "Sign-in needed for backup",
                    Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = dismiss) { Icon(Icons.Rounded.Close, "Dismiss backup notice") }
            }
            Text(if (switchRequired) "Keep playing here or review the device switch in Account to resume backup."
                else "Keep playing here. Sign in again with this account to resume cloud saves.",
                Modifier.padding(end = 14.dp), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onAction,
                modifier = Modifier.align(Alignment.End).padding(end = 6.dp)) {
                Text("Manage account")
            }
        }
    }
}
