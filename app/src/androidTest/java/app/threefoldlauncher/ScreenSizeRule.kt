package app.threefoldlauncher

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/**
 * Gives the emulator's screen another size for a test, as `wm size` does, and puts it back afterwards. Order it
 * outside the Compose rule, so the launcher starts at the size [set] before it.
 */
class ScreenSizeRule(private val width: Int, private val height: Int, private val dpi: Int) : ExternalResource() {
    override fun before() = set(width, height)

    fun set(width: Int, height: Int) {
        shell("wm size ${width}x$height")
        shell("wm density $dpi")
    }

    override fun after() {
        shell("wm size reset")
        shell("wm density reset")
    }

    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }
}
