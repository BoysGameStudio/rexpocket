package me.leaver.rexpocket.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TerminalCoordinatorTest {
    @Test
    fun retirementDoesNotDependOnTheUiCollectorBeingDisposed() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job]))
        try {
            val coordinator = TerminalCoordinator(scope)
            val entered = CompletableDeferred<Unit>()
            val order = mutableListOf<String>()
            val first = coordinator.startStream {
                try {
                    entered.complete(Unit)
                    awaitCancellation()
                } finally {
                    order += "stream stopped"
                }
            }
            withTimeout(1_000) { entered.await() }
            val retired = coordinator.retire { order += "released" }
            val second = coordinator.startStream { order += "new stream" }
            withTimeout(1_000) { retired.join(); second.join() }
            assertFalse(first.isActive)
            assertEquals(listOf("stream stopped", "released", "new stream"), order)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aLateCollectorCannotForgetItsReplacement() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job]))
        try {
            val coordinator = TerminalCoordinator(scope)
            val started = CompletableDeferred<Unit>()
            val replacementStarted = CompletableDeferred<Unit>()
            val first = coordinator.startStream { started.complete(Unit); awaitCancellation() }
            withTimeout(1_000) { started.await() }
            val second = coordinator.startStream { replacementStarted.complete(Unit); awaitCancellation() }
            withTimeout(1_000) { replacementStarted.await() }
            coordinator.forgetStream(first)
            withTimeout(1_000) { coordinator.retire { }.join() }
            assertFalse(second.isActive)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun retirementCancelsAnOpeningAndAnActionBeforeRelease() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job]))
        try {
            val coordinator = TerminalCoordinator(scope)
            val actionStarted = CompletableDeferred<Unit>()
            val order = mutableListOf<String>()
            coordinator.launchAction {
                try {
                    actionStarted.complete(Unit)
                    awaitCancellation()
                } finally {
                    order += "action stopped"
                }
            }
            withTimeout(1_000) { actionStarted.await() }
            val opening = Job()
            withTimeout(1_000) {
                coordinator.retire(opening) {
                    assertFalse(opening.isActive)
                    order += "released"
                }.join()
            }
            assertEquals(listOf("action stopped", "released"), order)
        } finally {
            scope.cancel()
        }
    }
}
