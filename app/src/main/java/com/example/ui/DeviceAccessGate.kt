package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import com.example.data.local.NumSparkDatabase
import com.example.data.local.UserProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cloud.DeviceAccess
import com.example.cloud.DeviceSession
import com.example.cloud.AccountRequests
import com.example.cloud.DeletionRecovery
import com.example.cloud.WorkerApiException
import com.example.ui.theme.NumSparkTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun DeviceAccessGate(user: FirebaseUser?, onMoved: () -> Unit, content: @Composable () -> Unit) {
    if (user == null) {
        content()
        return
    }
    val uid = user.uid
    val appContext = LocalContext.current.applicationContext
    var guest by remember(uid) { mutableStateOf<UserProfileEntity?>(null) }
    var importGuest by remember(uid) { mutableStateOf<Boolean?>(null) }
    var access by remember(uid) { mutableStateOf<DeviceAccess>(DeviceAccess.Checking) }
    var attempt by remember(uid) { mutableIntStateOf(0) }
    var consent by remember(uid) { mutableStateOf<String?>(null) }
    LaunchedEffect(uid, attempt) {
        access = try {
            if (importGuest == null) {
                guest = withContext(Dispatchers.IO) { NumSparkDatabase.originalGuestForImport(appContext, uid) }
                if (guest != null) return@LaunchedEffect
            }
            val cached = DeviceSession.cached(uid, user.metadata?.lastSignInTimestamp ?: 0L)
            val decision = cached ?: withTimeoutOrNull(20_000L) {
                DeviceSession.claim(uid, consent)
            } ?: DeviceAccess.Retry
            if (decision is DeviceAccess.Active && guest != null) {
                // Commit the reviewed choice only after the transfer succeeds.
                withContext(Dispatchers.IO) {
                    check(Firebase.auth.currentUser?.uid == uid)
                    NumSparkDatabase.forAccount(appContext, uid, guest.takeIf { importGuest == true })
                }
            }
            decision
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: WorkerApiException) {
            if (error.code == "unauthenticated") DeviceAccess.Reauthenticate else DeviceAccess.Retry
        } catch (_: Exception) {
            importGuest = null
            guest = null
            DeviceAccess.Retry
        }
        if (access == DeviceAccess.Deleting) {
            // A lost deletion reply may have left a local choice to complete.
            try {
                AccountRequests.serial {
                    val context = com.google.firebase.FirebaseApp.getInstance().applicationContext
                    if (DeletionRecovery.pending(context, uid)) DeletionRecovery.accept(context, uid)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                access = DeviceAccess.Retry
            }
        }
        // A retry after an uncertain response must inspect ownership again.
        consent = null
    }

    fun leave() {
        if (Firebase.auth.currentUser?.uid != uid) return
        DeviceSession.forget(uid)
        Firebase.auth.signOut()
    }

    val current = access
    val review = guest
    if (review != null && importGuest == null && current == DeviceAccess.Checking) {
        NumSparkTheme {
            GuestSaveChoice(review, user.email, onChoose = { move ->
                if (importGuest == null) {
                    importGuest = move
                    attempt++
                }
            }, onCancel = { leave() })
        }
        return
    }
    if (current is DeviceAccess.Active) {
        val databaseId = LocalContext.current.getString(R.string.firestore_database_id)
        LaunchedEffect(uid, current.generation) {
            val marker = FirebaseFirestore.getInstance(databaseId)
                .collection("device_sessions").document(uid)
            while (Firebase.auth.currentUser?.uid == uid) {
                val displaced = CompletableDeferred<Boolean>()
                val registration = marker.addSnapshotListener(MetadataChanges.INCLUDE) { doc, error ->
                    // Only an authoritative change can displace an offline player.
                    if (error != null) displaced.complete(false)
                    else if (doc != null && !doc.metadata.isFromCache && !doc.metadata.hasPendingWrites() &&
                        doc.exists() && doc.getString("generation") != current.generation) {
                        displaced.complete(true)
                    }
                }
                val moved = try {
                    displaced.await()
                } finally {
                    registration.remove()
                }
                if (moved) {
                    access = DeviceAccess.Moved
                    break
                }
                // Firestore stops delivering events after a terminal listener error.
                delay(30_000L)
            }
        }
        content()
        return
    }
    if (current == DeviceAccess.Moved) {
        LaunchedEffect(uid) {
            onMoved()
            leave()
        }
        return
    }
    NumSparkTheme {
        DeviceAccessPrompt(current, user.email, guestChoice = importGuest, onContinue = {
            if (access == current) {
                consent = (current as? DeviceAccess.Confirm)?.generation
                access = DeviceAccess.Checking
                attempt++
            }
        }, onCancel = { leave() })
    }
}

@Composable
internal fun DeviceAccessPrompt(
    state: DeviceAccess, email: String?, onContinue: () -> Unit, onCancel: () -> Unit, guestChoice: Boolean? = null
) {
    val checking = state == DeviceAccess.Checking
    val confirm = state is DeviceAccess.Confirm
    BackHandler(enabled = !checking, onBack = onCancel)
    val title = when (state) {
        is DeviceAccess.Confirm -> "Switch to this device?"
        DeviceAccess.Retry -> "Couldn’t check this device"
        DeviceAccess.Reauthenticate -> "Please sign in again"
        DeviceAccess.Deleting -> "Account deletion in progress"
        else -> "Checking your account…"
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(24.dp), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            Card(Modifier.widthIn(max = 440.dp).fillMaxWidth()) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (checking) CircularProgressIndicator(Modifier.size(28.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    if (!email.isNullOrBlank()) Text(email, style = MaterialTheme.typography.titleSmall)
                    when (state) {
                        is DeviceAccess.Confirm -> {
                            Text("This account was last linked to another device. Continuing signs it out when it connects and checks your cloud backup here.")
                            Text("Unsynced progress stays on the other device. To bring it over, cancel and sync there first.", style = MaterialTheme.typography.bodyMedium)
                            if (guestChoice != null) {
                                Text(if (guestChoice) "Switching also moves this phone’s Guest progress into the account."
                                    else "Guest progress will stay separate on this phone.")
                            }
                        }
                        DeviceAccess.Retry -> Text("Check your connection and try again. If a transfer was interrupted, we’ll check which device is active.")
                        DeviceAccess.Reauthenticate -> Text("We need a fresh sign-in to confirm the switch. Your local progress is still on this phone.")
                        DeviceAccess.Deleting -> Text("This account can’t switch devices while its cloud data is being removed.")
                        else -> Unit
                    }
                    if (confirm || state == DeviceAccess.Retry) {
                        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().testTag("device_continue")) {
                            Text(if (confirm) "Continue on this device" else "Try again")
                        }
                    }
                    if (!checking) {
                        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().testTag("device_cancel")) {
                            Text(if (confirm) "Cancel" else "Return to Guest")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GuestSaveChoice(
    profile: UserProfileEntity,
    email: String?,
    onChoose: (Boolean) -> Unit,
    onCancel: () -> Unit
) {
    var move by remember(profile, email) { mutableStateOf(false) }
    BackHandler(onBack = onCancel)
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 440.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Guest progress found", style = MaterialTheme.typography.headlineMedium)
                Text("Signing in to ${email ?: "your account"}")
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                        Text("Level ${profile.level} · ${profile.xp} XP · ${profile.totalSolved} solved")
                    }
                }
                Text("Is this your progress?", style = MaterialTheme.typography.titleMedium)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (link in listOf(false, true)) {
                        val selected = move == link
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().selectable(
                                selected = selected, role = Role.RadioButton, onClick = { move = link }
                            ).testTag(if (link) "guest_move" else "guest_keep")
                        ) {
                            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                RadioButton(selected = selected, onClick = null)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(if (link) "Move it to this account" else "Keep it separate · Recommended",
                                        style = MaterialTheme.typography.titleSmall)
                                    Text(if (link) "Only move your own progress. After you sign in, you can’t play this save as Guest."
                                        else "Best for shared phones. Sign out to play as Guest. This save stays on this phone without cloud backup.",
                                        style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                Text(if (move) "You may need to choose between saves. Coin and gem balances won’t be added together."
                    else "You won’t be asked to import this Guest save again.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = { onChoose(move) }, modifier = Modifier.fillMaxWidth().testTag("guest_continue")) {
                    Text(if (move) "Continue and move progress" else "Continue with separate saves")
                }
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().testTag("guest_cancel")) {
                    Text("Cancel sign-in")
                }
            }
        }
    }
}
