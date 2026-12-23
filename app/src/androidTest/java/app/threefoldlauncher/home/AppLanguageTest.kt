package app.threefoldlauncher.home

import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.MainActivity
import app.threefoldlauncher.weather.WeatherRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** The launcher in a language other than the phone's, picked in Android's per-app language settings. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppLanguageTest {

    private val compose = createEmptyComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(WallpaperOfferTakenRule()).around(compose)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val locales = context.getSystemService(LocaleManager::class.java)

    /** So the choice doesn't outlast the test in a run that doesn't clear the app's data. */
    @After
    fun backToThePhonesLanguage() {
        locales.applicationLocales = LocaleList.getEmptyLocaleList()
    }

    @Test
    fun showsSpanishWhenPicked() {
        locales.applicationLocales = LocaleList.forLanguageTags("es")
        ActivityScenario.launch(MainActivity::class.java).use { waitForSpanish() }
    }

    /**
     * Regression test for #304: the weather's °F or °C went by the language picked for Threefold, which
     * lacks the phone's temperature preference and, without a network or SIM, changed the country too.
     */
    @Test
    fun weatherUnitFollowsThePhonesLanguageNotTheApps() {
        val phones = context.resources.configuration.locales[0]
        assertNotEquals("the emulator isn't in Spanish already", "es", phones.language)
        locales.applicationLocales = LocaleList.forLanguageTags("es")
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForSpanish()
            assertEquals(phones, WeatherRepository(context).phoneLocale())
        }
    }

    private fun waitForSpanish() {
        compose.waitUntil("the empty widget row is in Spanish", 15_000) {
            // No hierarchy yet, or the activity is being recreated in the new language.
            runCatching {
                compose.onAllNodes(hasText("+ Añadir widget", ignoreCase = true)).fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
    }

    /** Android's per-app language list offers exactly the translated languages. */
    @Test
    fun offersTheTranslatedLanguages() {
        val offered = checkNotNull(android.app.LocaleConfig(context).supportedLocales)
        assertEquals(setOf("en", "es"), (0 until offered.size()).map { offered[it].language }.toSet())
    }
}
