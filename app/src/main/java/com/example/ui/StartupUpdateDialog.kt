package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.cloud.PLAY_LISTING
import com.example.cloud.UpdatePrompt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal fun playListingIntent(storeOnly: Boolean) =
    Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_LISTING)).apply {
        if (storeOnly) setPackage("com.android.vending")
    }

private fun Context.openPlayListing(): Boolean {
    for (storeOnly in listOf(true, false)) {
        try {
            startActivity(playListingIntent(storeOnly))
            return true
        } catch (_: ActivityNotFoundException) {
            // Try the same listing over HTTPS on devices without Google Play.
        } catch (_: SecurityException) {
            // Device policy may restrict the Play app.
        }
    }
    return false
}

@Composable
internal fun StartupUpdateDialog(
    prompt: UpdatePrompt?,
    onHome: Boolean,
    unobstructed: Boolean,
    launchPending: Boolean,
    consumeLaunch: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(prompt)
    val canShow by rememberUpdatedState(unobstructed)
    var showing by remember { mutableStateOf<UpdatePrompt?>(null) }
    var failed by remember { mutableStateOf(false) }

    // Only the initial home screen can show a reminder. Don't wait indefinitely
    // for a fetch, or pop up on a later navigation, live flag change or resume.
    LaunchedEffect(launchPending, onHome) {
        if (!launchPending) return@LaunchedEffect
        if (!onHome) {
            consumeLaunch()
            return@LaunchedEffect
        }
        delay(1200L)
        val candidate = withTimeoutOrNull(6500L) {
            snapshotFlow { latest }.first { it != null }
        }
        consumeLaunch()
        if (candidate == null || !canShow || !view.hasWindowFocus() ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
        val prefs = context.getSharedPreferences("play_update_reminders", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (candidate.due(BuildConfig.VERSION_CODE, prefs.getLong("code", 0L), prefs.getLong("time", 0L), now)) {
            prefs.edit().putLong("code", candidate.targetCode).putLong("time", now).apply()
            showing = candidate
        }
    }
    val active = showing ?: return
    if (!onHome || !unobstructed || prompt?.targetCode != active.targetCode) {
        LaunchedEffect(Unit) { showing = null }
        return
    }
    AlertDialog(
        onDismissRequest = { showing = null },
        icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
        title = { Text(active.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(active.message)
                if (BuildConfig.DEVELOPER_FEATURES) {
                    Text("Google Play installs the Play edition separately. This developer app will stay installed.",
                        style = MaterialTheme.typography.bodySmall)
                }
                if (failed) Text("Couldn’t open Google Play. Search for Potato Math in the Play Store.",
                    color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (context.openPlayListing()) showing = null else failed = true
            }) { Text("Open Google Play") }
        },
        dismissButton = { TextButton(onClick = { showing = null }) { Text("Maybe later") } }
    )
}
