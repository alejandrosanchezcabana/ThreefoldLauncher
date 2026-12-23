package app.threefoldlauncher.about

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.BuildConfig
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.LookTheme
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** About opens with the brand (#193) and links to the privacy policy, PRIVACY.md on GitHub (#228), and to GitHub Sponsors (#289). */
@RunWith(AndroidJUnit4::class)
class AboutSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun privacyPolicyLinkOpensThePolicy() {
        assertLinkOpens(
            "Privacy policy",
            "https://github.com/alejandrosanchezcabana/ThreefoldLauncher/blob/main/PRIVACY.md",
        )
    }

    /** #289 */
    @Test
    fun sponsorLinkOpensGitHubSponsors() {
        assertLinkOpens("Sponsor on GitHub", "https://github.com/sponsors/alejandrosanchezcabana")
    }

    /** #193: the mark and the name stand where a title would, with a version line that says what its numbers are. */
    @Test
    fun opensWithTheMarkTheNameAndTheVersion() {
        showAbout()
        compose.onNodeWithTag(TestTags.BRAND_MARK).assertIsDisplayed()
        compose.onNode(isHeading() and hasText("Threefold", ignoreCase = true)).assertIsDisplayed()
        compose.onNodeWithText(
            "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
            ignoreCase = true,
        ).assertIsDisplayed()
    }

    /** At the largest font size on a narrow screen the text goes under the mark: THREEFOLD has no space to wrap at. */
    @Test
    fun nameStaysWholeAtTwiceTheFontSize() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                LookTheme(LookStyle.Industrial.look) {
                    Box(Modifier.width(320.dp)) { BrandHeader() }
                }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(isHeading()).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
    }

    private fun assertLinkOpens(label: String, url: String) {
        val opened = mutableListOf<String>()
        val uriHandler = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        showAbout(uriHandler)
        compose.onNodeWithText(label, substring = true, ignoreCase = true)
            .performScrollTo()
            .performClick()
        compose.waitForIdle()
        assertEquals(listOf(url), opened)
    }

    private fun showAbout(uriHandler: UriHandler? = null) {
        compose.setContent {
            ThreefoldTheme {
                CompositionLocalProvider(LocalUriHandler provides (uriHandler ?: LocalUriHandler.current)) {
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
    }
}
