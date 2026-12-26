package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import com.example.data.local.GuestReview
import com.example.cloud.UserCloudBackup
import com.example.data.model.GameCatalog
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cloud.DeviceAccess
import com.example.cloud.DeviceSession
import com.example.cloud.CloudAccess
import com.example.cloud.canResumeLocalSave
import com.example.cloud.monitorDevice
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.cloud.AccountRequests
import com.example.cloud.DeletionRecovery
import com.example.cloud.WorkerApiException
import com.example.ui.theme.NumSparkTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun DeviceAccessGate(
    user: FirebaseUser?, restoredLogin: Boolean, onMoved: () -> Unit,
    content: @Composable (CloudAccess, () -> Unit) -> Unit
) {
    if (user == null) {
        content(CloudAccess.Ready) {}
        return
    }
    val uid = user.uid
    val host = androidx.activity.compose.LocalActivity.current
    val appContext = LocalContext.current.applicationContext
    var guest by remember(uid) { mutableStateOf<GuestReview?>(null) }
    var cloudSave by remember(uid) { mutableStateOf<UserCloudBackup?>(null) }
    var switched by remember(uid) { mutableStateOf(false) }
    var importGuest by remember(uid) { mutableStateOf<Boolean?>(null) }
    var access by remember(uid) { mutableStateOf<DeviceAccess>(DeviceAccess.Checking) }
    var resumeLocal by remember(uid) { mutableStateOf(false) }
    var cachedGeneration by remember(uid) { mutableStateOf<String?>(null) }
    var attempt by remember(uid) { mutableIntStateOf(0) }
    var limited by remember(uid) { mutableStateOf(false) }
    var checkingDeletion by remember(uid) { mutableStateOf(false) }
    var consent by remember(uid) { mutableStateOf<String?>(null) }
    LaunchedEffect(uid, attempt) {
        access = try {
            val pendingDeletion = withContext(Dispatchers.IO) { DeletionRecovery.pending(appContext, uid) }
            checkingDeletion = pendingDeletion
            if (pendingDeletion && DeletionRecovery.confirmReceipt(appContext, uid)) {
                if (Firebase.auth.currentUser?.uid == uid) Firebase.auth.signOut()
                return@LaunchedEffect
            }
            val cached = if (pendingDeletion) null else DeviceSession.cached(uid, user.metadata?.lastSignInTimestamp ?: 0L)
            if (attempt == 0 && !pendingDeletion && (cached != null || restoredLogin)) {
                val local = withContext(Dispatchers.IO) {
                    val owned = NumSparkDatabase.hasOwnedSave(appContext, uid)
                    val needsReview = owned && (cached == null || DeviceSession.needsReview(uid)) &&
                        NumSparkDatabase.guestForImport(appContext, uid, compareExisting = true) != null
                    canResumeLocalSave(pendingDeletion, owned, cached != null, restoredLogin, needsReview)
                }
                if (local && Firebase.auth.currentUser?.uid == uid) {
                    cachedGeneration = cached?.generation
                    resumeLocal = true
                    return@LaunchedEffect
                }
            }
            val decision = cached ?: withTimeoutOrNull(20_000L) {
                DeviceSession.claim(uid, consent)
            } ?: DeviceAccess.Retry
            if (decision is DeviceAccess.Active) {
                if (pendingDeletion) {
                    withContext(Dispatchers.IO) { DeletionRecovery.forgetUnconfirmed(appContext, uid) }
                }
                if (consent != null) switched = true
                consent = null
                val reviewed = guest
                val candidate = reviewed ?: withContext(Dispatchers.IO) {
                    NumSparkDatabase.guestForImport(appContext, uid, compareExisting = cached == null || switched || DeviceSession.needsReview(uid))
                }
                if (candidate != null) {
                    // Never interpret a failed read, offline cache or a pending write as a new account.
                    val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
                    val account = withTimeoutOrNull(20_000L) {
                        db.collection("users").document(uid).get(Source.SERVER).await()
                    } ?: error("Could not verify account")
                    check(!account.metadata.hasPendingWrites() && !account.metadata.isFromCache)
                    check(account.getBoolean("deletingAccount") != true)
                    check(Firebase.auth.currentUser?.uid == uid)
                    val cloud = if (account.exists()) requireNotNull(account.toObject(UserCloudBackup::class.java)) else null
                    if (importGuest == null || (importGuest == true && cloud != null)) {
                        cloudSave = cloud
                        guest = candidate
                        importGuest = null
                        return@LaunchedEffect
                    }
                    val move = importGuest == true
                    check(!move || (candidate.canMove && cloud == null))
                    AccountRequests.serial {
                        withContext(Dispatchers.IO) {
                            check(Firebase.auth.currentUser?.uid == uid)
                            NumSparkDatabase.forAccount(appContext, uid, candidate.takeIf { move })
                        }
                    }
                }
                DeviceSession.reviewed(uid)
            }
            decision
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: com.example.data.local.GuestChangedException) {
            host?.recreate()
            DeviceAccess.Retry
        } catch (error: WorkerApiException) {
            limited = error.code == "resource-exhausted"
            when (error.code) {
                "unauthenticated" -> DeviceAccess.Reauthenticate
                "not-found", "internal", "unavailable", "resource-exhausted" -> DeviceAccess.ServiceUnavailable
                else -> DeviceAccess.Retry
            }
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
                    if (Firebase.auth.currentUser?.uid == uid) {
                        DeviceSession.forget(uid)
                        Firebase.auth.signOut()
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: com.example.data.local.GuestChangedException) {
                host?.recreate()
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
            GuestSaveChoice(review.profile, user.email, cloud = cloudSave,
                existingLocal = review.existingLocal, guestRewards = review.rewards, canMove = review.canMove, switched = switched,
                hasTestRewards = review.hasTestRewards, onChoose = { move ->
                if (importGuest == null) {
                    importGuest = move
                    attempt++
                }
            }, onCancel = { leave() })
        }
        return
    }
    if (resumeLocal || current is DeviceAccess.Active) {
        val databaseId = LocalContext.current.getString(R.string.firestore_database_id)
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        var status by remember(uid) { mutableStateOf(CloudAccess.Checking) }
        val window = remember(uid) { com.example.cloud.DeviceRetryWindow() }
        var retry by remember(uid) { mutableIntStateOf(0) }
        LaunchedEffect(uid, retry, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                status = CloudAccess.Checking
                val generation = DeviceSession.cached(uid, user.metadata?.lastSignInTimestamp ?: 0L)?.generation
                    ?: (current as? DeviceAccess.Active)?.generation ?: cachedGeneration
                monitorDevice(databaseId, uid, generation, window,
                    onStatus = { status = it },
                    onTerminal = { decision ->
                        if (Firebase.auth.currentUser?.uid == uid) {
                            resumeLocal = false
                            access = decision
                            if (decision == DeviceAccess.Deleting) leave()
                        }
                    })
            }
        }
        // Keep the same composition, database, navigation and in-progress game across retries.
        content(status) {
            if (status == CloudAccess.SwitchRequired) {
                resumeLocal = false
                access = DeviceAccess.Checking
                attempt++
            } else if (window.request(android.os.SystemClock.elapsedRealtime())) {
                status = CloudAccess.Checking
                retry++
            } else {
                android.widget.Toast.makeText(appContext, "Please wait before checking again.", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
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
        DeviceAccessPrompt(current, user.email, checkingDeletion = checkingDeletion, limited = limited, onContinue = {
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
    state: DeviceAccess, email: String?, onContinue: () -> Unit, onCancel: () -> Unit, checkingDeletion: Boolean = false, limited: Boolean = false
) {
    if (state == DeviceAccess.Checking) {
        // Keep the launch_window logo visible through the cached session check.
        // Delay only the indicator, never the check or the transition to Home.
        var showProgress by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            delay(700L)
            showProgress = true
        }
        if (showProgress) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.offset(y = 76.dp).size(24.dp)
                        .testTag("device_loading").semantics { contentDescription = "Loading Potato Math" },
                    strokeWidth = 2.dp
                )
            }
        }
        return
    }
    val confirm = state is DeviceAccess.Confirm
    BackHandler(enabled = confirm, onBack = onCancel)
    val uncertain = checkingDeletion && state in listOf(DeviceAccess.Retry, DeviceAccess.ServiceUnavailable, DeviceAccess.Reauthenticate)
    val title = if (uncertain) "Deletion status unknown" else when (state) {
        is DeviceAccess.Confirm -> "Switch to this device?"
        DeviceAccess.ServiceUnavailable -> "Device checks are unavailable"
        DeviceAccess.Retry -> "Couldn’t check this device"
        DeviceAccess.Reauthenticate -> "Please sign in again"
        DeviceAccess.Deleting -> "Account deletion in progress"
        else -> return
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(24.dp), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            Card(Modifier.widthIn(max = 440.dp).fillMaxWidth()) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    if (!email.isNullOrBlank()) Text(email, style = MaterialTheme.typography.titleSmall)
                    if (uncertain) Text("We couldn’t confirm the deletion request. Your saves are still separate. Check again online or sign out to use Guest.")
                    else when (state) {
                        is DeviceAccess.Confirm -> {
                            Text("This account was last linked to another device. Continuing signs it out when it connects and checks your cloud backup here.")
                            Text("Unsynced progress stays on the other device. To bring it over, cancel and sync there first.", style = MaterialTheme.typography.bodyMedium)
                            Text("Guest progress stays separate. If you cancel sign-in after switching, the previous device stays signed out.")
                        }
                        DeviceAccess.ServiceUnavailable -> Text(if (limited) "Too many checks. Wait a minute and try again. Your progress stays on this phone." else "Our server couldn’t check this device. Try again later. You don’t need to reinstall. Returning to Guest signs you out.")
                        DeviceAccess.Retry -> Text("We couldn’t verify your save. Reconnect and try again. Returning to Guest signs you out without deleting your progress.")
                        DeviceAccess.Reauthenticate -> Text("We need a fresh sign-in to confirm the switch. Your local progress is still on this phone.")
                        DeviceAccess.Deleting -> Text("This account can’t switch devices while its cloud data is being removed.")
                        else -> Unit
                    }
                    if (uncertain || confirm || state == DeviceAccess.Retry || state == DeviceAccess.ServiceUnavailable) {
                        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().testTag("device_continue")) {
                            Text(if (uncertain) "Check status" else if (confirm) "Continue on this device" else "Try again")
                        }
                    }
                    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().testTag("device_cancel")) {
                        Text(if (confirm) "Cancel" else "Return to Guest")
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
    onCancel: () -> Unit,
    cloud: UserCloudBackup? = null,
    existingLocal: UserProfileEntity? = null,
    guestRewards: Set<String> = emptySet(),
    canMove: Boolean = true,
    switched: Boolean = false,
    hasTestRewards: Boolean = false
) {
    val hasAccountSave = cloud != null || existingLocal != null
    var move by remember(profile, email, hasAccountSave) { mutableStateOf(false) }
    BackHandler(onBack = onCancel)
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 440.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) choice@{
                Text(if (hasAccountSave) "Two saves found" else "Guest progress found",
                    style = MaterialTheme.typography.headlineMedium)
                Text("Signing in to ${email ?: "your account"}")
                if (switched) Text("You switched to this device. Canceling won’t reconnect your previous device.")
                SaveSummary("Guest · ${profile.displayName}", profile.level, profile.xp, profile.sparkCoins,
                    profile.sparkGems, profile.currentStreak, guestRewards)
                if (cloud != null) {
                    SaveSummary("Account · ${cloud.displayName}", cloud.level, cloud.xp, cloud.sparkCoins,
                        cloud.sparkGems, cloud.currentStreak, cloud.unlockedRewardIds)
                }
                if (cloud == null && existingLocal != null) {
                    Text("Account on this phone · Level ${existingLocal.level} · ${existingLocal.xp} XP")
                }
                if (hasAccountSave || !canMove) {
                    Text(if (hasAccountSave) "This account already has a save. Your Guest progress, companions and balances will stay separate on this phone."
                        else "This Guest save contains items that can’t move to this account. It will stay on this phone.")
                    Text("Sign out to play as Guest again. Guest progress has no cloud backup.")
                    Button(onClick = { onChoose(false) }, modifier = Modifier.fillMaxWidth().testTag("guest_continue")) {
                        Text("Continue with my account")
                    }
                    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().testTag("guest_cancel")) {
                        Text("Return to Guest")
                    }
                    return@choice
                }
                if (hasTestRewards) Text("This save includes developer rewards. Move it only to your own test account.")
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
                Text(if (move) "This moves the whole save once. Guest will start fresh. Rewards are checked when you sync."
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

@Composable
private fun SaveSummary(
    title: String, level: Number, xp: Number, coins: Number, gems: Number,
    streak: Number, rewards: Collection<String>
) {
    val count = GameCatalog.mascots.count { (it.id == "mascot_pip" || it.id in rewards) && GameCatalog.isMascotEnabled(it.id) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text("Level $level · $xp XP · $streak days in a row")
            Text("$coins coins · $gems gems")
            Text(if (count == 1) "1 companion" else "$count companions")
        }
    }
}
