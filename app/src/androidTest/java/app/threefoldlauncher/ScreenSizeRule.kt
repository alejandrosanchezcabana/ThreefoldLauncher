package app.threefoldlauncher

import android.content.Context
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.Display
import android.view.WindowManager
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/**
 * Gives the emulator's screen another size for a test, as `wm size` does, and puts it back afterwards. Order it
 * outside the Compose rule, so the launcher starts at the size [set] before it. Each change waits until the app
 * sees it, so the activity isn't recreated in the middle of this test or the next. Keep both sides under 1920px:
 * Android allows three times the panel's long side at most, and CI's emulator has a 320×640 one.
 */
class ScreenSizeRule(private val width: Int, private val height: Int, private val dpi: Int) : ExternalResource() {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var original: Pair<Rect, Int>

    override fun before() {
        original = screen()
        try {
            set(width, height)
        } catch (e: Throwable) {
            // JUnit skips after() when before() fails, and the size would stay for every test after this one.
            reset()
            throw e
        }
    }

    fun set(width: Int, height: Int) {
        shell("wm size ${width}x$height")
        shell("wm density $dpi")
        waitFor { (bounds, density) -> bounds.width() == width && bounds.height() == height && density == dpi }
    }

    override fun after() {
        reset()
        waitFor { it == original }
    }

    private fun reset() {
        shell("wm size reset")
        shell("wm density reset")
    }

    /** The screen's bounds and density now, read afresh. */
    private fun screen(): Pair<Rect, Int> {
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val window = context.createWindowContext(display, WindowManager.LayoutParams.TYPE_APPLICATION, null)
        return window.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds to window.resources.configuration.densityDpi
    }

    private fun waitFor(done: (Pair<Rect, Int>) -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
        while (!done(screen())) {
            check(SystemClock.uptimeMillis() < deadline) { "The screen didn't change size: it's ${screen()}" }
            SystemClock.sleep(50)
        }
    }

    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
