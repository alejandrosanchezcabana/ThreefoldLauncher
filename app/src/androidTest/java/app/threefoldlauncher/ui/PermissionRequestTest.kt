package app.threefoldlauncher.ui

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The permission request behind the weather switch and place rules, with Android's answer faked. */
@RunWith(AndroidJUnit4::class)
class PermissionRequestTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var answers = 0
    private val opened = mutableListOf<String?>()

    /** Asks for location, which Android answers at once with [result]. */
    private fun ask(result: Map<String, Boolean>) {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                    dispatchResult(requestCode, result)
                }
            }
        }
        val context: Context = object : ContextWrapper(compose.activity) {
            override fun startActivity(intent: Intent) {
                opened += intent.action
            }
        }
        lateinit var request: () -> Unit
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner, LocalContext provides context) {
                request = rememberPermissionRequest(Manifest.permission.ACCESS_COARSE_LOCATION) { answers++ }
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread { request() }
    }

    @Test
    fun aDenialWithNoDialogOpensTheAppsSettings() {
        ask(mapOf(Manifest.permission.ACCESS_COARSE_LOCATION to false))
        assertEquals(1, answers)
        assertEquals(listOf<String?>(Settings.ACTION_APPLICATION_DETAILS_SETTINGS), opened)
    }

    /** A second tap while the dialog is opening: Android answers it at once with nothing. */
    @Test
    fun anInterruptedRequestIsNoAnswer() {
        ask(emptyMap())
        assertEquals(0, answers)
        assertEquals(emptyList<String?>(), opened)
    }
}
