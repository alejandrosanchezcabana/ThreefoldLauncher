package app.threefoldlauncher.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material3.MotionScheme

/**
 * The launcher's motion (#199, DESIGN.md § Motion and feedback): Material's standard springs, as stiff as
 * they come but critically damped, so sheets, menus and every other Material component settle without
 * overshoot. Material's own spatial springs are damped at 0.9, which goes slightly past the end.
 */
object BrandMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = settle(700f)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = settle(1400f)
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = settle(300f)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = settle(1600f)
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = settle(3800f)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = settle(800f)

    private fun <T> settle(stiffness: Float) = spring<T>(Spring.DampingRatioNoBouncy, stiffness)
}
