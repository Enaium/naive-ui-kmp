package cn.enaium.naiveui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Behaviour tests for [NMenu] and [NTabs].
 */
@OptIn(ExperimentalTestApi::class)
class NavigationMenuTabsTest {
    private val menuOptions = listOf(
        NMenuOption(key = "home", label = "Home"),
        NMenuOption(
            key = "docs",
            label = "Docs",
            children = listOf(
                NMenuOption(key = "intro", label = "Introduction"),
                NMenuOption(key = "api", label = "API"),
            ),
        ),
        NMenuOption(key = "disabled", label = "Blocked", disabled = true),
    )

    @Test
    fun menuSelectsOption() = runComposeUiTest {
        var selected by mutableStateOf<String?>(null)
        setNContent {
            NMenu(
                options = menuOptions,
                value = selected,
                onValueChange = { selected = it },
            )
        }
        onNodeWithText("Home").performClick()
        runOnIdle { assertEquals("home", selected) }
    }

    @Test
    fun menuExpandsSubmenuAndSelectsChild() = runComposeUiTest {
        var selected by mutableStateOf<String?>(null)
        setNContent {
            NMenu(
                options = menuOptions,
                value = selected,
                onValueChange = { selected = it },
            )
        }
        onNodeWithText("Introduction").assertDoesNotExist()
        onNodeWithText("Docs").performClick()
        waitUntil { onAllNodesWithText("Introduction").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Introduction").performClick()
        runOnIdle { assertEquals("intro", selected) }
    }

    @Test
    fun menuIgnoresBlockedOption() = runComposeUiTest {
        var selected by mutableStateOf<String?>(null)
        setNContent {
            NMenu(
                options = menuOptions,
                value = selected,
                onValueChange = { selected = it },
            )
        }
        onNodeWithText("Blocked").performClick()
        runOnIdle { assertEquals(null, selected) }
    }

    @Test
    fun menuStateShowOptionExpandsAncestors() = runComposeUiTest {
        var selected by mutableStateOf<String?>(null)
        var state: NMenuState? = null
        setNContent {
            val menuState = rememberNMenuState()
            state = menuState
            NMenu(
                options = menuOptions,
                value = selected,
                onValueChange = { selected = it },
                state = menuState,
            )
        }
        onNodeWithText("API").assertDoesNotExist()
        runOnIdle { state!!.showOption("api") }
        waitUntil { onAllNodesWithText("API").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("API").performClick()
        runOnIdle { assertEquals("api", selected) }
    }

    @Test
    fun collapsedMenuOpensPopupWithChildren() = runComposeUiTest {
        var selected by mutableStateOf<String?>(null)
        setNContent {
            NMenu(
                options = menuOptions,
                value = selected,
                onValueChange = { selected = it },
                collapsed = true,
            )
        }
        // Collapsed rows render the first character of the label.
        onNodeWithText("D").performClick()
        waitUntil { onAllNodesWithText("Introduction").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Introduction").performClick()
        runOnIdle { assertEquals("intro", selected) }
    }

    private fun tabs() = listOf(
        NTabPane("basic", "Basic") { NText("Basic pane") },
        NTabPane("account", "Account") { NText("Account pane") },
        NTabPane("locked", "Locked", disabled = true) { NText("Locked pane") },
    )

    @Test
    fun tabsSwitchPanes() = runComposeUiTest {
        var value by mutableStateOf("basic")
        var reported: String? = null
        setNContent {
            NTabs(
                value = value,
                onValueChange = {
                    value = it
                    reported = it
                },
                panes = tabs(),
            )
        }
        onNodeWithText("Basic pane").assertExists()
        onNodeWithText("Account pane").assertDoesNotExist()

        onNodeWithText("Account").performClick()
        waitUntil { onAllNodesWithText("Account pane").fetchSemanticsNodes().isNotEmpty() }
        runOnIdle { assertEquals("account", reported) }
        onNodeWithText("Basic pane").assertDoesNotExist()
    }

    @Test
    fun tabsUncontrolledSelectionWorks() = runComposeUiTest {
        setNContent { NTabs(panes = tabs()) }
        onNodeWithText("Account pane").assertDoesNotExist()
        onNodeWithText("Account").performClick()
        waitUntil { onAllNodesWithText("Account pane").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Account pane").assertExists()
    }

    @Test
    fun tabsIgnoreDisabledTab() = runComposeUiTest {
        var value by mutableStateOf("basic")
        setNContent {
            NTabs(
                value = value,
                onValueChange = { value = it },
                panes = tabs(),
            )
        }
        onNodeWithText("Locked").performClick()
        runOnIdle { assertEquals("basic", value) }
        onNodeWithText("Basic pane").assertExists()
        onNodeWithText("Locked pane").assertDoesNotExist()
    }

    @Test
    fun tabsOnBeforeLeaveCanVetoSwitch() = runComposeUiTest {
        var value by mutableStateOf("basic")
        var vetoed = 0
        setNContent {
            NTabs(
                value = value,
                onValueChange = { value = it },
                onBeforeLeave = { _, _ ->
                    vetoed++
                    false
                },
                panes = tabs(),
            )
        }
        onNodeWithText("Account").performClick()
        runOnIdle { assertEquals("basic", value) }
        assertEquals(1, vetoed)
        onNodeWithText("Basic pane").assertExists()
        onNodeWithText("Account pane").assertDoesNotExist()
    }

    @Test
    fun tabsControlledRequestsLeaveSelectionWithParent() = runComposeUiTest {
        var value by mutableStateOf("basic")
        val calls = mutableListOf<String>()
        setNContent {
            NTabs(
                value = value,
                panes = tabs(),
                onBeforeLeave = { next, previous ->
                    calls.add("$previous to $next")
                    true
                },
                onValueChange = { calls.add("update $it") },
            )
        }
        onNodeWithText("Basic").performClick()
        onNodeWithText("Locked").performTouchInput { click() }
        onNodeWithText("Account").performClick()
        onNodeWithText("Basic pane").assertIsDisplayed()
        runOnIdle {
            assertEquals(listOf("basic to account", "update account"), calls)
            value = "locked"
        }
        onNodeWithText("Locked pane").assertIsDisplayed()
        onNodeWithText("Locked").assertIsNotEnabled()
        runOnIdle { assertEquals(listOf("basic to account", "update account"), calls) }
    }

    @Test
    fun tabsInitialSelectionKeepsFirstPaneAcrossReordering() = runComposeUiTest {
        var names by mutableStateOf(listOf("First", "Second"))
        setNContent {
            NTabs(panes = names.map { name ->
                NTabPane(name, disabled = name == "First") { NText("$name pane") }
            })
        }
        onNodeWithText("First pane").assertIsDisplayed()
        runOnIdle { names = names.reversed() }
        onNodeWithText("First pane").assertIsDisplayed()
        onNodeWithText("Second").performClick()
        onNodeWithText("Second pane").assertIsDisplayed()
        onNodeWithText("First").performTouchInput { click() }
        onNodeWithText("Second pane").assertIsDisplayed()
    }

    @Test
    fun tabsSupersedePendingLeaveWhenCurrentTabIsActivated() = runComposeUiTest {
        val decision = CompletableDeferred<Boolean>()
        val calls = mutableListOf<String>()
        setNContent {
            NTabs(
                defaultValue = "account",
                panes = tabs(),
                onValueChange = { calls.add("update $it") },
                onBeforeLeaveAsync = { next, previous ->
                    calls.add("$previous to $next")
                    decision.await()
                },
            )
        }
        onNodeWithText("Basic").performClick()
        onNodeWithText("Account pane").assertIsDisplayed()
        onNodeWithText("Account").performClick()
        runOnIdle { decision.complete(true) }
        onNodeWithText("Account pane").assertIsDisplayed()
        runOnIdle { assertEquals(listOf("account to basic"), calls) }
        onNodeWithText("Basic").performClick()
        onNodeWithText("Basic pane").assertIsDisplayed()
        runOnIdle { assertEquals(listOf("account to basic", "account to basic", "update basic"), calls) }
    }

    @Test
    fun tabsRejectedAsyncGuardKeepsSelectionAndAllowsRetry() = runComposeUiTest {
        val decision = CompletableDeferred<Boolean>()
        val updates = mutableListOf<String>()
        var attempts = 0
        setNContent {
            NTabs(
                panes = tabs(),
                onBeforeLeaveAsync = { _, _ -> if (attempts++ == 0) decision.await() else true },
                onValueChange = { updates.add(it) },
            )
        }
        onNodeWithText("Account").performClick()
        runOnIdle { decision.completeExceptionally(IllegalStateException("Leave rejected")) }
        onNodeWithText("Basic pane").assertIsDisplayed()
        runOnIdle { assertEquals(emptyList(), updates) }
        onNodeWithText("Account").performClick()
        onNodeWithText("Account pane").assertIsDisplayed()
        runOnIdle { assertEquals(listOf("account"), updates) }
    }

    @Test
    fun tabsRetainShowAndVisitedLazyPaneStateWhileIfResets() = runComposeUiTest {
        val mounts = mutableListOf<String>()
        val counter: @Composable (String) -> Unit = { name ->
            var count by remember { mutableStateOf(0) }
            DisposableEffect(Unit) {
                mounts.add(name)
                onDispose {}
            }
            NButton(onClick = { count++ }) { NText("$name=$count") }
        }
        setNContent {
            NTabs(
                displayDirective = NTabsDisplayDirective.Show,
                panes = listOf(
                    NTabPane("If", displayDirective = NTabsDisplayDirective.If) { counter("If") },
                    NTabPane("Show") { counter("Show") },
                    NTabPane("Lazy", displayDirective = NTabsDisplayDirective.ShowLazy) { counter("Lazy") },
                ),
            )
        }
        runOnIdle { assertEquals(listOf("If", "Show"), mounts) }
        onNodeWithText("If=0").performClick()
        onNodeWithText("Show").performClick()
        onNodeWithText("If=1").assertDoesNotExist()
        onNodeWithText("Show=0").performClick()
        onNodeWithText("Lazy").performClick()
        onNodeWithText("Show=1").assertDoesNotExist()
        onNodeWithText("Lazy=0").performClick()
        onNodeWithText("If").performClick()
        onNodeWithText("If=0").assertIsDisplayed()
        onNodeWithText("Show").performClick()
        onNodeWithText("Show=1").assertIsDisplayed()
        onNodeWithText("Lazy").performClick()
        onNodeWithText("Lazy=1").assertIsDisplayed()
        runOnIdle { assertEquals(listOf("If", "Show", "Lazy", "If"), mounts) }
    }

    @Test
    fun tabsDiscardRemovedPaneStateAndRetainReorderedSiblings() = runComposeUiTest {
        var names by mutableStateOf(listOf("First", "Second"))
        setNContent {
            NTabs(
                panes = names.map { name ->
                    NTabPane(name, displayDirective = NTabsDisplayDirective.ShowLazy) {
                        var count by remember { mutableStateOf(0) }
                        NButton(onClick = { count++ }) { NText("$name=$count") }
                    }
                },
            )
        }
        onNodeWithText("First=0").performClick()
        onNodeWithText("Second").performClick()
        onNodeWithText("Second=0").performClick()
        runOnIdle { names = names.reversed() }
        onNodeWithText("Second=1").assertIsDisplayed()
        onNodeWithText("First").performClick()
        onNodeWithText("First=1").assertIsDisplayed()
        runOnIdle { names = listOf("First") }
        onNodeWithText("Second").assertDoesNotExist()
        runOnIdle { names = listOf("Second", "First") }
        onNodeWithText("Second").performClick()
        onNodeWithText("Second=0").assertIsDisplayed()
    }

    @Test
    fun tabsCardAddAndCloseRequestsKeepParentInControl() = runComposeUiTest {
        var names by mutableStateOf(listOf("First", "Locked"))
        var value by mutableStateOf("First")
        var type by mutableStateOf(NTabsType.Line)
        var disabled by mutableStateOf(false)
        val calls = mutableListOf<String>()
        setNContent {
            NTabs(
                type = type,
                value = value,
                disabled = disabled,
                addable = true,
                addDisabled = names.size >= 3,
                closable = true,
                onValueChange = { calls.add("update $it") },
                onClose = { calls.add("close $it") },
                onAdd = {
                    calls.add("add")
                    names = names + "New"
                    value = "New"
                },
                panes = names.map { name ->
                    NTabPane(name, disabled = name == "Locked", closable = if (name == "First") false else null) {
                        NText("$name pane")
                    }
                },
            )
        }
        onNodeWithContentDescription("Add tab").assertDoesNotExist()
        onNodeWithContentDescription("Close Locked", useUnmergedTree = true).assertDoesNotExist()
        runOnIdle { type = NTabsType.Card }
        onNodeWithContentDescription("Close First").assertDoesNotExist()
        onNodeWithContentDescription("Close Locked", useUnmergedTree = true).performTouchInput { click() }
        onNodeWithContentDescription("Add tab").performClick()
        onNodeWithText("New pane").assertIsDisplayed()
        onNodeWithContentDescription("Add tab").assertIsNotEnabled().performTouchInput { click() }
        runOnIdle {
            value = "First"
            disabled = true
        }
        onNodeWithContentDescription("Close New", useUnmergedTree = true).performTouchInput { click() }
        onNodeWithText("New").performTouchInput { click() }
        runOnIdle { disabled = false }
        onNodeWithContentDescription("Close New").performTouchInput { click() }
        onNodeWithText("New").assertExists()
        onNodeWithText("First pane").assertIsDisplayed()
        runOnIdle {
            assertEquals(listOf("add", "close New"), calls)
            names = names - "New"
        }
        onNodeWithText("New").assertDoesNotExist()
    }

    @Test
    fun tabsHoverActivatesOnEntryAndIgnoresTouchClicks() = runComposeUiTest {
        val calls = mutableListOf<String>()
        setNContent {
            NTabs(
                value = "basic",
                type = NTabsType.Card,
                trigger = NTabsTrigger.Hover,
                addable = true,
                onAdd = { calls.add("add") },
                onValueChange = { calls.add(it) },
                panes = tabs(),
            )
        }
        onNodeWithText("Account").performTouchInput { click() }
        onNodeWithContentDescription("Add tab").performTouchInput { click() }
        runOnIdle { assertEquals(emptyList(), calls) }
        onNodeWithText("Basic").performMouseInput { moveTo(center) }
        onNodeWithText("Account").performMouseInput { moveTo(center) }
        onNodeWithText("Locked").performMouseInput { moveTo(center) }
        onNodeWithContentDescription("Add tab").performMouseInput { moveTo(center) }
        runOnIdle { assertEquals(listOf("account", "add"), calls) }
        onNodeWithText("Basic pane").assertIsDisplayed()
    }

    @Test
    fun tabsRenderContentPlacementAndPadding() = runComposeUiTest {
        setNContent {
            NTabs(
                placement = NTabsPlacement.Left,
                type = NTabsType.Line,
                panes = tabs(),
            )
        }
        onNodeWithText("Basic").assertExists()
        onNodeWithText("Account").assertExists()
        onAllNodesWithText("Basic pane").assertCountEquals(1)
    }
}
