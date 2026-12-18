package com.example

import android.graphics.Color
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.example.cloud.authStateFlow
import com.example.cloud.AccountRequests
import com.example.cloud.DeletionRecovery
import com.example.data.local.NumSparkDatabase
import com.example.data.repository.NumSparkRepository
import com.example.ui.NumSparkApp
import com.example.ui.DeviceAccessGate
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var updateLaunchPending by mutableStateOf(false)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        updateLaunchPending = false
        com.example.rivals.captureInvite(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateLaunchPending = savedInstanceState == null && !intent.hasExtra("rivalRef")
        if (savedInstanceState == null) com.example.rivals.captureInvite(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        com.example.audio.SoundEffectEngine.bindContext(applicationContext)

        setContent {
            var ready by remember { mutableStateOf(false) }
            var failed by remember { mutableStateOf(false) }
            var conflict by remember { mutableStateOf<DeletionRecovery.GuestConflict?>(null) }
            var replacement by remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(failed) {
                if (!failed) {
                    try {
                        AccountRequests.serial {
                            val decision = replacement
                            val reviewed = conflict
                            replacement = null
                            conflict = null
                            if (decision != null) DeletionRecovery.reviewGuest(applicationContext, checkNotNull(reviewed), decision)
                            while (true) {
                                val deleted = DeletionRecovery.finishConfirmed(applicationContext) ?: break
                                if (Firebase.auth.currentUser?.uid == deleted) Firebase.auth.signOut()
                            }
                        }
                        ready = true
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (changed: DeletionRecovery.GuestConflict) {
                        conflict = changed
                        failed = true
                    } catch (_: Exception) {
                        Reliability.report(ReliabilityIssue.DELETION_RECOVERY_FAILED)
                        failed = true
                    }
                }
            }
            if (failed && conflict != null) {
                com.example.ui.theme.NumSparkTheme {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = {},
                        title = { androidx.compose.material3.Text("Guest progress changed") },
                        text = { androidx.compose.material3.Text("Cloud deletion was accepted. Choose which save to keep on this phone. The other save will be erased permanently.") },
                        confirmButton = { androidx.compose.material3.TextButton(onClick = {
                            replacement = false
                            failed = false
                        }) { androidx.compose.material3.Text("Keep current Guest save") } },
                        dismissButton = { androidx.compose.material3.TextButton(onClick = {
                            replacement = true
                            failed = false
                        }) { androidx.compose.material3.Text("Replace Guest with account save") } }
                    )
                }
            } else if (failed) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = {},
                    text = { androidx.compose.material3.Text("Local account cleanup could not finish. Check available storage and retry.") },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = { failed = false }) {
                            androidx.compose.material3.Text("Retry")
                        }
                    }
                )
            }
            if (!ready) return@setContent
            var isDarkTheme by remember { mutableStateOf(false) }

            LaunchedEffect(isDarkTheme) {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            val currentUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = com.example.cloud.SignInAttempt.visibleUser(Firebase.auth.currentUser))
            val uid = currentUser?.uid
            // A new sign-in in this process must still go through the full save/transfer review.
            var restoredUid by rememberSaveable { mutableStateOf(uid) }
            LaunchedEffect(uid) { if (uid != restoredUid) restoredUid = null }
            var showTransferNotice by rememberSaveable { mutableStateOf(false) }
            if (showTransferNotice && uid == null) {
                com.example.ui.theme.NumSparkTheme {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { showTransferNotice = false },
                        title = { androidx.compose.material3.Text("Account moved to another device") },
                        text = {
                            androidx.compose.material3.Text(
                                "You’re signed out on this phone. Your saved progress is still here, separate from Guest play. Changes made offline may not be in the cloud. Sign in again to switch back and review your saves."
                            )
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = { showTransferNotice = false }) {
                                androidx.compose.material3.Text("Continue as Guest")
                            }
                        }
                    )
                }
            }
            key(uid) {
                DeviceAccessGate(currentUser, restoredUid == uid, onMoved = { showTransferNotice = true }) { access, retry ->
                    LocalSaveGate(open = {
                        val database = NumSparkDatabase.forAccount(applicationContext, uid)
                        val dao = database.numSparkDao()
                        val league = uid?.let {
                            com.example.league.LeagueClient(applicationContext, it, dao.observePendingLeagueEvents())
                        }
                        NumSparkRepository(dao, database, league).also { it.ensureInitialized() }
                    }) { active ->
                        val owner = remember {
                            object : ViewModelStoreOwner {
                                override val viewModelStore = ViewModelStore()
                            }
                        }
                        DisposableEffect(owner) {
                            onDispose { owner.viewModelStore.clear() }
                        }
                        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                            NumSparkApp(
                                repository = active,
                                currentUser = currentUser,
                                deviceAccess = access,
                                retryDevice = retry,
                                updateLaunchPending = updateLaunchPending && !showTransferNotice,
                                consumeUpdateLaunch = { updateLaunchPending = false },
                                onDarkThemeChanged = { isDarkTheme = it }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        com.example.audio.SoundEffectEngine.onResume()
    }

    override fun onPause() {
        updateLaunchPending = false
        super.onPause()
        com.example.audio.SoundEffectEngine.onPause()
    }
}

// Keep a failed open inside the account key. Never fall back to a new Guest
// database or expose a partial profile while migrations and initialization run.
@Composable
internal fun <T : Any> LocalSaveGate(open: suspend () -> T, content: @Composable (T) -> Unit) {
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var loaded by remember { mutableStateOf<T?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(failed) {
        if (!failed && loaded == null) {
            try {
                loaded = withContext(Dispatchers.IO) { open() }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                CrashReports.localOpenFailed(appContext)
                failed = true
            }
        }
    }
    if (failed) {
        com.example.ui.theme.NumSparkTheme {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {},
                title = { androidx.compose.material3.Text("Couldn’t open your save") },
                text = { androidx.compose.material3.Text("Check available storage and try again. Keep the app installed to protect your local progress.") },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { failed = false }) {
                        androidx.compose.material3.Text("Retry")
                    }
                }
            )
        }
    } else {
        loaded?.let { content(it) }
    }
}
