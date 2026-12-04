package com.lgtm.syna

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.coroutines.coroutineContext

/**
 * Owns the one long-running [com.lgtm.core.data.ModuleWiring.runChatConnection] call.
 *
 * [start] is idempotent: calling it while a connection is active does nothing. If the
 * connection fails, the failure is logged, the job is cleared, and the app keeps running.
 * [stop] cancels the job and asks the network to stop.
 */
internal class ChatConnectionOwner(
    private val scope: CoroutineScope,
    private val stopNetwork: () -> Unit,
    private val runConnection: suspend (suspend (UUID, String, String, Long) -> Unit) -> Unit,
    private val log: (String, Throwable) -> Unit = { message, failure ->
        Log.e("SynaConnection", message, failure)
    },
) {
    private val lock = Any()
    private var job: Job? = null

    val isActive: Boolean
        get() = synchronized(lock) { job?.isActive == true }

    fun start(onNewMessage: suspend (UUID, String, String, Long) -> Unit = { _, _, _, _ -> }) {
        synchronized(lock) {
            if (job?.isActive == true) return
            val started = scope.launch(start = CoroutineStart.LAZY) {
                try {
                    runConnection(onNewMessage)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    log("Chat connection stopped unexpectedly", failure)
                } finally {
                    synchronized(lock) {
                        if (job === coroutineContext[Job]) job = null
                    }
                }
            }
            job = started
            started.start()
        }
    }

    fun stop() {
        val running = synchronized(lock) {
            val current = job
            job = null
            current
        }
        running?.cancel()
        stopNetwork()
    }
}
