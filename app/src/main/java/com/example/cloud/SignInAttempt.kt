package com.example.cloud

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/** Firebase can complete a submitted request even after the screen is gone.
 * Keep the account gate on Guest until that specific request has settled. */
internal object SignInAttempt {
    enum class State { Idle, Waiting, StayGuest }
    val state = MutableStateFlow(State.Idle)

    fun stayGuest() = state.compareAndSet(State.Waiting, State.StayGuest)

    fun visibleUser(user: FirebaseUser?) = user?.takeIf { state.value == State.Idle }

    suspend fun submit(call: suspend () -> FirebaseUser?): Boolean {
        if (!state.compareAndSet(State.Idle, State.Waiting)) return false
        return withContext(NonCancellable) {
            try {
                val result = call()
                if (state.value == State.StayGuest) {
                    if (result != null && Firebase.auth.currentUser?.uid == result.uid) {
                        DeviceSession.forget(result.uid)
                        Firebase.auth.signOut()
                    }
                    false
                } else true
            } finally {
                state.value = State.Idle
            }
        }
    }
}
