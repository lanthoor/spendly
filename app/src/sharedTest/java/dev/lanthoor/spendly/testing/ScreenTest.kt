package dev.lanthoor.spendly.testing

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.ui.components.LocalToaster
import dev.lanthoor.spendly.ui.components.ToastHost
import dev.lanthoor.spendly.ui.components.Toaster
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import kotlinx.coroutines.awaitCancellation
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

// Only a failing test waits this long. A busy GitHub runner can need more than a few seconds.
private const val WAIT_MILLIS = 30_000L

/** Shows one screen with made-up data and uses it the way a person does: by what can be read and tapped. */
@RunWith(AndroidJUnit4::class)
abstract class ScreenTest {
    protected val app = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder(app.cacheDir)

    protected val toaster = Toaster()
    protected val phone by lazy { FakePhone(app, folder.newFolder("files")) }

    protected fun text(id: Int, vararg args: Any): String = app.getString(id, *args)

    protected fun plural(id: Int, count: Int, vararg args: Any): String =
        app.resources.getQuantityString(id, count, *args)

    @OptIn(ExperimentalComposeUiApi::class)
    protected fun show(
        theme: AppTheme = AppTheme.LIGHT,
        scheme: AppColorScheme = AppColorScheme.DEFAULT,
        setContent: (@Composable () -> Unit) -> Unit = compose::setContent,
        content: @Composable () -> Unit
    ) = setContent {
        SpendlyTheme(theme, scheme) {
            // Without the real keyboard, which slides in and moves what a test is about to tap
            InterceptPlatformTextInput({ _, _ -> awaitCancellation() }) {
                CompositionLocalProvider(
                    LocalToaster provides toaster,
                    LocalContext provides phone,
                    LocalActivityResultRegistryOwner provides phone
                ) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                            content()
                            ToastHost()
                        }
                    }
                }
            }
        }
    }

    private fun reads(words: String) = hasText(words) or hasContentDescription(words)

    private fun waitFor(matcher: SemanticsMatcher, isThere: Boolean = true) = compose.waitUntil(
        "${if (isThere) "Shows" else "No longer shows"} ${matcher.description}", WAIT_MILLIS
    ) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() == isThere }

    /** Waits until these words are on the screen, spoken labels included. */
    protected fun sees(vararg words: String) = words.forEach { waitFor(reads(it)) }

    protected fun seesPart(words: String) =
        waitFor(hasText(words, substring = true) or hasContentDescription(words, substring = true))

    protected fun doesNotSee(vararg words: String) = words.forEach { waitFor(reads(it), isThere = false) }

    /** The button, row or field with these words. When a popup repeats them, the one in the popup. */
    protected fun button(words: String): SemanticsNodeInteraction {
        val matcher = reads(words) and hasClickAction()
        waitFor(matcher)
        return compose.onAllNodes(matcher).onLast()
    }

    protected fun tap(words: String) {
        val matcher = reads(words) and hasClickAction()
        val button = button(words)
        if (compose.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) {
            runCatching { button.performScrollTo() }
        }
        button.performClick()
        compose.waitForIdle()
    }

    /**
     * The text field called [name] that holds [value]. TalkBack must get the name as a label, so
     * that a description never stands in for what was typed.
     */
    protected fun assertFieldSpeaks(name: String, value: String) {
        val field = hasSetTextAction() and hasText(name)
        waitFor(field)
        compose.onAllNodes(field).onLast()
            .assert(hasText(value))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    protected fun type(field: String, value: String) {
        val matcher = hasSetTextAction() and hasText(field)
        waitFor(matcher)
        compose.onAllNodes(matcher).onLast().performTextReplacement(value)
        compose.waitForIdle()
    }

    /** Scrolls the list that has these words until they are on the screen. */
    protected fun scrollTo(words: String) = compose.waitUntil("A list has $words", WAIT_MILLIS) {
        val lists = compose.onAllNodes(hasScrollToNodeAction())
        lists.fetchSemanticsNodes().indices.any { index ->
            runCatching { lists[index].performScrollToNode(reads(words)) }.isSuccess
        }
    }
}
