package app.threefoldlauncher.home

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/**
 * A new install whose first wallpaper was already offered, so Android's preview doesn't open over the launcher.
 * For every test that starts `MainActivity`; order it outside the Compose rule, which does.
 */
class WallpaperOfferTakenRule : ExternalResource() {
    override fun before() = runBlocking {
        val store = FirstRunStore(InstrumentationRegistry.getInstrumentation().targetContext)
        store.sync(hasFavorites = false)
        check(store.takeWallpaperOffer()) { "The first wallpaper wasn't due on a new install" }
    }
}
