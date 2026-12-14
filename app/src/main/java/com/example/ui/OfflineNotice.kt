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

@Composable
internal fun OfflineNotice(
    needsLogin: Boolean,
    retrying: Boolean,
    onAction: () -> Unit,
    dismiss: () -> Unit,
    switchRequired: Boolean = false
) {
    Surface(Modifier.fillMaxWidth().testTag("local_save_notice"),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudOff, null, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(if (switchRequired) "Another device is active" else if (needsLogin) "Sign-in needed for backup" else "Saved on this phone",
                    Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = dismiss) { Icon(Icons.Rounded.Close, "Dismiss backup notice") }
            }
            Text(if (switchRequired) "Keep playing here or review the device switch in Account to resume backup."
                else if (needsLogin) "Keep playing here. Sign in again with this account to resume cloud saves."
                else "Cloud backup is paused. Keep playing and we’ll retry automatically.",
                Modifier.padding(end = 14.dp), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onAction, enabled = !retrying,
                modifier = Modifier.align(Alignment.End).padding(end = 6.dp)) {
                Text(when {
                    needsLogin -> "Manage account"
                    retrying -> "Retrying…"
                    else -> "Retry backup"
                })
            }
        }
    }
}
