package me.leaver.rexpocket.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Owns the jobs of the one interactive terminal. All methods are confined to the UI dispatcher.
 * A Compose collector is a consumer, not the owner of the terminal's lifetime.
 *
 * A retirement cancels its captured jobs immediately, joins them, then releases the old terminal.
 * The next stream/open/action waits for that retirement. Replacing a stream also joins the old
 * stream before running the new one. No mutex is held across an indefinitely collected flow.
 */
internal class TerminalCoordinator(private val scope: CoroutineScope) {
    private var stream: Job? = null
    private var actions: Job? = null
    private var retirement: Job? = null

    fun retire(opening: Job? = null, release: suspend () -> Unit): Job {
        val oldStream = stream
        val oldActions = actions
        val previous = retirement
        stream = null
        actions = null
        opening?.cancel()
        oldStream?.cancel()
        oldActions?.cancel()
        val job = scope.launch(start = CoroutineStart.LAZY) {
            previous?.join()
            opening?.join()
            oldStream?.join()
            oldActions?.join()
            release()
        }
        retirement = job
        job.start()
        return job
    }

    fun startStream(collect: suspend () -> Unit): Job {
        val previous = stream
        val cleanup = retirement
        previous?.cancel()
        // Keep the predecessor barrier outside the cancellable stream. If B is cancelled while
        // it is waiting for A's finally block, C still waits for A rather than only joining B.
        val barrier = scope.launch(start = CoroutineStart.LAZY) {
            cleanup?.join()
            previous?.join()
        }
        retirement = barrier
        barrier.start()
        // The producer is a child of the coordinator, not of the UI collector.
        val job = scope.launch(start = CoroutineStart.LAZY) {
            barrier.join()
            collect()
        }
        stream = job
        job.start()
        return job
    }

    fun forgetStream(job: Job) {
        if (stream === job) stream = null
    }

    fun launchAction(action: suspend () -> Unit): Job {
        val parent = actions?.takeIf { it.isActive }
            ?: SupervisorJob(scope.coroutineContext[Job]).also { actions = it }
        val cleanup = retirement
        return scope.launch(parent) {
            cleanup?.join()
            action()
        }
    }
}
