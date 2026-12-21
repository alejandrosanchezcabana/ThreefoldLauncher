package app.threefoldlauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch

/**
 * How a sheet or menu answers the predictive back gesture (#199): it shrinks by up to 10% as the finger moves
 * in, and [Follow] closes it on release or grows it back when the gesture is called off. The size stays where
 * the gesture left it while the sheet or menu closes, so it doesn't jump.
 */
@Stable
class BackShrink {
    private val progress = Animatable(0f)

    /** Read it while drawing (in a `graphicsLayer`), so the gesture doesn't recompose anything. */
    val scale: Float get() = 1f - SHRINK * progress.value

    suspend fun reset() {
        progress.snapTo(0f)
    }

    /** Back to full size, when the gesture is called off or the close it started doesn't happen. */
    suspend fun growBack(spec: AnimationSpec<Float>) {
        progress.animateTo(0f, spec)
    }

    /**
     * Follows the gesture. Goes inside the sheet's or menu's content, since its window has a back dispatcher of its own.
     * While [follows] is false (the sheet is already closing) a gesture is still taken, but the size stays put.
     */
    @Composable
    fun Follow(enabled: Boolean = true, follows: () -> Boolean = { true }, onBack: () -> Unit) {
        val scope = rememberCoroutineScope()
        val growBack = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        val gesture = rememberNavigationEventState(NavigationEventInfo.None)
        NavigationBackHandler(
            state = gesture,
            isBackEnabled = enabled,
            onBackCancelled = { if (follows()) scope.launch { growBack(growBack) } },
            onBackCompleted = onBack,
        )
        val transition = gesture.transitionState
        LaunchedEffect(transition) {
            if (transition is NavigationEventTransitionState.InProgress && follows()) {
                progress.snapTo(EASING.transform(transition.latestEvent.progress))
            }
        }
    }

    private companion object {
        const val SHRINK = .1f

        /** Android's predictive back curve: quick at first, so the sheet or menu answers the finger at once. */
        val EASING = CubicBezierEasing(.1f, .1f, 0f, 1f)
    }
}
