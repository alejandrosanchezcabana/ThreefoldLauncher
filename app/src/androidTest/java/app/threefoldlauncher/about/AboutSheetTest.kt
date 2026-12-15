package app.threefoldlauncher.about

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #228: About links to the privacy policy that Play's listing points to. */
@RunWith(AndroidJUnit4::class)
class AboutSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun privacyPolicyLinkOpensThePolicy() {
        val opened = mutableListOf<String>()
        val uriHandler = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        compose.setContent {
            ThreefoldTheme {
                CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                    AboutSheet(
                        newsLoadedAt = null,
                        weatherLoadedAt = null,
                        isDefaultHome = true,
                        onSetDefaultHome = {},
                        onHomeSettings = {},
                        onDismiss = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Privacy policy", substring = true, ignoreCase = true)
            .performScrollTo()
            .performClick()
        compose.waitForIdle()
        assertEquals(
            listOf("https://github.com/alejandrosanchezcabana/ThreefoldLauncher/blob/main/PRIVACY.md"),
            opened,
        )
    }
}
