package com.example

import com.example.cloud.SignInAttempt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SignInAttemptTest {
    @Test fun lateResponseAfterGuestChoiceCannotFinishSignInOrStartASecondRequest() = runBlocking {
        val finish = CompletableDeferred<Unit>()
        val first = async(start = CoroutineStart.UNDISPATCHED) {
            SignInAttempt.submit { finish.await(); null }
        }
        assertTrue(SignInAttempt.stayGuest())
        assertFalse(SignInAttempt.submit { error("Duplicate request") })
        finish.complete(Unit)
        assertFalse(first.await())
        assertEquals(SignInAttempt.State.Idle, SignInAttempt.state.value)
        assertTrue(SignInAttempt.submit { null })
    }

    @Test fun failedProviderReleasesTheAttempt() = runBlocking {
        assertTrue(runCatching { SignInAttempt.submit { error("Offline") } }.isFailure)
        assertEquals(SignInAttempt.State.Idle, SignInAttempt.state.value)
    }
}
