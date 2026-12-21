package app.threefoldlauncher.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import org.junit.Assert.assertEquals
import org.junit.Test

/** #199: every spring in the launcher's motion scheme is critically damped, so nothing overshoots. */
class BrandMotionTest {
    @Test
    fun everySpringIsCriticallyDamped() {
        val specs: Map<String, FiniteAnimationSpec<Float>> = mapOf(
            "defaultSpatial" to BrandMotion.defaultSpatialSpec(),
            "fastSpatial" to BrandMotion.fastSpatialSpec(),
            "slowSpatial" to BrandMotion.slowSpatialSpec(),
            "defaultEffects" to BrandMotion.defaultEffectsSpec(),
            "fastEffects" to BrandMotion.fastEffectsSpec(),
            "slowEffects" to BrandMotion.slowEffectsSpec(),
        )
        for ((name, spec) in specs) {
            assertEquals(name, Spring.DampingRatioNoBouncy, (spec as SpringSpec).dampingRatio)
        }
    }
}
