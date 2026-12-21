package app.threefoldlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

/**
 * Plays the system's predictive back gesture to one window (a sheet's or a menu's), since a test can't swipe
 * from the edge of an emulator set to button navigation. Put [Attach] in that window's content.
 */
class BackGesture(private val compose: ComposeContentTestRule) {
    private val input = DirectNavigationEventInput()

    @Composable
    fun Attach() {
        val dispatcher = checkNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher
        DisposableEffect(dispatcher) {
            dispatcher.addInput(input)
            onDispose { dispatcher.removeInput(input) }
        }
    }

    fun dragTo(progress: Float) = send {
        backStarted(NavigationEvent(NavigationEvent.EDGE_LEFT, 0f))
        backProgressed(NavigationEvent(NavigationEvent.EDGE_LEFT, progress))
    }

    fun cancel() = send { backCancelled() }

    fun release() = send { backCompleted() }

    private fun send(events: DirectNavigationEventInput.() -> Unit) {
        compose.runOnIdle { input.events() }
        compose.waitForIdle()
    }
}
