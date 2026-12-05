package com.lgtm.syna

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatConnectionOwnerTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun waitUntil(timeoutMs: Long = 5_000, condition: () -> Boolean) = runBlocking {
        withTimeout(timeoutMs) {
            while (!condition()) delay(10)
        }
    }

    @Test
    fun startIsIdempotentWhileTheConnectionIsActive() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var runs = 0
        val owner = ChatConnectionOwner(
            scope = scope,
            stopNetwork = {},
            runConnection = { _ ->
                runs++
                started.complete(Unit)
                release.await()
            },
            log = { _, _ -> },
        )
        try {
            owner.start()
            started.await()

            owner.start()
            owner.start()

            assertEquals(1, runs)
            release.complete(Unit)
            waitUntil { !owner.isActive }
            assertEquals(1, runs)
        } finally {
            owner.stop()
            scope.cancel()
        }
    }

    @Test
    fun aFailedConnectionIsClearedAndCanBeStartedAgain() = runBlocking {
        var attempts = 0
        val owner = ChatConnectionOwner(
            scope = scope,
            stopNetwork = {},
            runConnection = { _ ->
                attempts++
                if (attempts == 1) throw IllegalStateException("radio failed")
            },
            log = { _, _ -> },
        )
        try {
            owner.start()
            waitUntil { attempts == 1 && !owner.isActive }

            assertFalse(owner.isActive)

            owner.start()
            waitUntil { attempts == 2 }
            assertEquals(2, attempts)
        } finally {
            owner.stop()
            scope.cancel()
        }
    }

    @Test
    fun stopCancelsTheConnectionAndStopsTheNetwork() = runBlocking {
        val started = CompletableDeferred<Unit>()
        var stopCalls = 0
        val owner = ChatConnectionOwner(
            scope = scope,
            stopNetwork = { stopCalls++ },
            runConnection = { _ ->
                started.complete(Unit)
                awaitCancellation()
            },
            log = { _, _ -> },
        )
        try {
            owner.start()
            started.await()
            assertTrue(owner.isActive)

            owner.stop()

            assertEquals(1, stopCalls)
            waitUntil { !owner.isActive }
            assertFalse(owner.isActive)
        } finally {
            owner.stop()
            scope.cancel()
        }
    }
}
