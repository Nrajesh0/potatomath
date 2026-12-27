package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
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

private val UpdatePrompt.skipKey get() = "skipped_$targetCode"

internal fun UpdatePrompt.shouldShow(prefs: SharedPreferences, now: Long): Boolean =
    !prefs.getBoolean(skipKey, false) &&
        due(BuildConfig.VERSION_CODE, prefs.getLong("code", 0L), prefs.getLong("time", 0L), now)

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
    val prefs by remember(context) {
        lazy { context.getSharedPreferences("play_update_reminders", Context.MODE_PRIVATE) }
    }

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
        val now = System.currentTimeMillis()
        if (candidate.shouldShow(prefs, now)) {
            prefs.edit().putLong("code", candidate.targetCode).putLong("time", now).apply()
            showing = candidate
        }
    }
    val active = showing ?: return
    if (!onHome || !unobstructed || prompt?.targetCode != active.targetCode) {
        LaunchedEffect(Unit) { showing = null }
        return
    }
    UpdateReminderDialog(active, prefs) { showing = null }
}

@Composable
internal fun UpdateReminderDialog(active: UpdatePrompt, prefs: SharedPreferences, dismiss: () -> Unit) {
    val context = LocalContext.current
    var failed by remember(active.targetCode) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = dismiss) {
        Surface(shape = RoundedCornerShape(30.dp), color = colors.surface, tonalElevation = 4.dp) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(
                    listOf(colors.primaryContainer, colors.tertiaryContainer)
                )).padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                    Surface(shape = RoundedCornerShape(22.dp), color = colors.primary) {
                        Icon(Icons.Rounded.SystemUpdate, null, Modifier.padding(13.dp).size(34.dp))
                    }
                }
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(active.title, style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    Text(active.message, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                    if (BuildConfig.DEVELOPER_FEATURES) {
                        Text("Google Play installs the Play edition separately. This developer app will stay installed.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (failed) Text("Couldn’t open Google Play. Search for Potato Math in the Play Store.",
                        color = colors.error)
                    Button(onClick = {
                        if (context.openPlayListing()) dismiss() else failed = true
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Open Google Play") }
                    OutlinedButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text("Maybe later") }
                    TextButton(onClick = {
                        prefs.edit().putBoolean(active.skipKey, true).apply()
                        dismiss()
                    }) { Text("Skip this version") }
                }
            }
        }
    }
}
