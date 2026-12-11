package cn.enaium.naiveui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class NTreeDisplayTest {
    private fun data(): List<NTreeOption> = listOf(
        NTreeOption(
            label = "Root",
            key = "root",
            children = listOf(
                NTreeOption(label = "Child A", key = "a"),
                NTreeOption(label = "Child B", key = "b"),
            ),
        ),
    )

    @Test
    fun rendersRootAndHidesCollapsedChildren() = runComposeUiTest {
        setNContent { NTree(data = data()) }
        onNodeWithText("Root").assertExists()
        onNodeWithText("Child A").assertDoesNotExist()
        onNodeWithText("Child B").assertDoesNotExist()
    }

    @Test
    fun defaultExpandedKeysShowChildren() = runComposeUiTest {
        setNContent {
            NTree(data = data(), defaultExpandedKeys = listOf("root"))
        }
        onNodeWithText("Root").assertExists()
        onNodeWithText("Child A").assertExists()
        onNodeWithText("Child B").assertExists()
    }

    @Test
    fun expandOnClickRevealsChildren() = runComposeUiTest {
        setNContent {
            NTree(data = data(), expandOnClick = true)
        }
        onNodeWithText("Root").performClick()
        waitForIdle()
        onNodeWithText("Child A").assertExists()
        onNodeWithText("Child B").assertExists()
    }

    @Test
    fun clickingNodeSelectsIt() = runComposeUiTest {
        var selected: List<String> = emptyList()
        setNContent {
            NTree(
                data = data(),
                onUpdateSelectedKeys = { selected = it },
                onNodeClick = {},
            )
        }
        onNodeWithText("Root").performClick()
        runOnIdle { assertEquals(listOf("root"), selected) }
    }

    @Test
    fun multipleSelectionTogglesKeys() = runComposeUiTest {
        var selected: List<String> = emptyList()
        setNContent {
            NTree(
                data = data(),
                multiple = true,
                defaultExpandedKeys = listOf("root"),
                onUpdateSelectedKeys = { selected = it },
            )
        }
        onNodeWithText("Root").performClick()
        runOnIdle { assertEquals(listOf("root"), selected) }
        onNodeWithText("Child A").performClick()
        runOnIdle { assertEquals(listOf("root", "a"), selected) }
        onNodeWithText("Root").performClick()
        runOnIdle { assertEquals(listOf("a"), selected) }
    }

    @Test
    fun cascadeCheckSelectsWholeSubtree() = runComposeUiTest {
        var checked: Set<String> = emptySet()
        setNContent {
            NTree(
                data = data(),
                checkable = true,
                cascade = true,
                defaultExpandedKeys = listOf("root"),
                overrideClickBehavior = { NTreeClickBehavior.ToggleCheck },
                onUpdateCheckedKeys = { checked = it.toSet() },
            )
        }
        onNodeWithText("Root").performClick()
        runOnIdle { assertEquals(setOf("root", "a", "b"), checked) }
    }

    @Test
    fun checkingAllChildrenChecksParent() = runComposeUiTest {
        var checked: Set<String> = emptySet()
        setNContent {
            NTree(
                data = data(),
                checkable = true,
                cascade = true,
                defaultExpandedKeys = listOf("root"),
                overrideClickBehavior = { NTreeClickBehavior.ToggleCheck },
                onUpdateCheckedKeys = { checked = it.toSet() },
            )
        }
        onNodeWithText("Child A").performClick()
        runOnIdle { assertEquals(setOf("a"), checked) }
        onNodeWithText("Child B").performClick()
        runOnIdle { assertEquals(setOf("a", "b", "root"), checked) }
    }

    @Test
    fun parentStrategyUnchecksOneLeafAndStopsAtDisabledBranches() = runComposeUiTest {
        val nodes = listOf(
            NTreeOption("Root", "root", listOf(
                NTreeOption("Branch", "branch", listOf(NTreeOption("A", "a"), NTreeOption("B", "b"))),
                NTreeOption("Sibling", "s"),
                NTreeOption("Disabled", "disabled", listOf(NTreeOption("Separate", "separate")), disabled = true),
                NTreeOption("Locked", "locked", listOf(NTreeOption("Hidden check", "hidden")), checkboxDisabled = true),
            )),
        )
        var keys by mutableStateOf(listOf("missing", "locked", "separate"))
        val indeterminate = mutableListOf<List<String>>()
        setNContent {
            NTree(
                data = nodes,
                checkedKeys = keys,
                defaultExpandAll = true,
                checkable = true,
                cascade = true,
                checkStrategy = NTreeCheckStrategy.Parent,
                onUpdateCheckedKeys = { keys = it },
                onUpdateIndeterminateKeys = { indeterminate.add(it) },
                overrideClickBehavior = { NTreeClickBehavior.ToggleCheck },
            )
        }
        onNodeWithText("Root").performClick()
        runOnIdle {
            assertEquals(listOf("missing", "locked", "separate", "root"), keys)
            assertEquals(emptyList(), indeterminate.single())
        }
        // Root, Branch, A, B, Sibling, Disabled, Separate, Locked, Hidden check.
        val boxes = onAllNodes(isToggleable())
        boxes[2].assertIsOn()
        boxes[5].assertIsOff()
        boxes[6].assertIsOn()
        boxes[7].assertIsOn().assertIsNotEnabled()
        boxes[8].assertIsOff()
        boxes[2].performClick()
        runOnIdle {
            assertEquals(listOf("missing", "locked", "separate", "b", "s"), keys)
            assertEquals(listOf("branch", "root"), indeterminate.last())
        }
        boxes[0].assert(mixedCheckbox)
        boxes[1].assert(mixedCheckbox)
        boxes[2].assertIsOff()
        onNodeWithText("Separate").performClick()
        runOnIdle {
            assertEquals(listOf("missing", "locked", "b", "s"), keys)
            assertEquals(listOf("branch", "root"), indeterminate.last())
        }
    }

    @Test
    fun childStrategyDerivesCheckedParentsFromControlledLeaves() = runComposeUiTest {
        val emitted = mutableListOf<List<String>>()
        val partial = mutableListOf<List<String>>()
        setNContent {
            NTree(
                data = data(),
                checkedKeys = listOf("b", "a"),
                defaultExpandAll = true,
                checkable = true,
                cascade = true,
                checkStrategy = NTreeCheckStrategy.Child,
                onUpdateCheckedKeys = { emitted.add(it) },
                onUpdateIndeterminateKeys = { partial.add(it) },
            )
        }
        val boxes = onAllNodes(isToggleable())
        boxes[0].assertIsOn()
        boxes[1].performClick()
        boxes[1].assertIsOn()
        boxes[1].performClick()
        runOnIdle {
            assertEquals(listOf(listOf("b"), listOf("b")), emitted)
            assertEquals(listOf(listOf("root"), listOf("root")), partial)
        }
    }

    @Test
    fun controlledIndeterminateKeysOverrideDisplayAndStillReportDerivedKeys() = runComposeUiTest {
        var displayed by mutableStateOf(emptyList<String>())
        var reported = emptyList<String>()
        setNContent {
            NTree(
                data = data(),
                indeterminateKeys = displayed,
                onUpdateIndeterminateKeys = { reported = it },
                defaultExpandAll = true,
                cascade = true,
                checkable = true,
            )
        }
        val boxes = onAllNodes(isToggleable())
        boxes[1].performClick()
        boxes[1].assertIsOn()
        boxes[0].assertIsOff()
        runOnIdle {
            assertEquals(listOf("root"), reported)
            displayed = reported
        }
        boxes[0].assert(mixedCheckbox)
    }

    private val mixedCheckbox = SemanticsMatcher.expectValue(
        SemanticsProperties.ToggleableState, ToggleableState.Indeterminate,
    )

    @Test
    fun disabledNodeCannotBeSelected() = runComposeUiTest {
        var selected: List<String> = emptyList()
        setNContent {
            NTree(
                data = listOf(NTreeOption(label = "Root", key = "root", disabled = true)),
                onUpdateSelectedKeys = { selected = it },
            )
        }
        onNodeWithText("Root").performClick()
        runOnIdle { assertEquals(emptyList(), selected) }
    }

    @Test
    fun patternFilterKeepsMatchesAndAncestors() = runComposeUiTest {
        val filteredData = listOf(
            NTreeOption(
                label = "Root",
                key = "root",
                children = listOf(
                    NTreeOption(label = "Child A", key = "a"),
                    NTreeOption(label = "Child B", key = "b"),
                ),
            ),
            NTreeOption(label = "Other", key = "other"),
        )
        setNContent {
            NTree(
                data = filteredData,
                pattern = "Child B",
                showIrrelevantNodes = false,
            )
        }
        onNodeWithText("Root").assertExists()
        onNodeWithText("Child B").assertExists()
        onNodeWithText("Other").assertDoesNotExist()
    }

    @Test
    fun selectableFalseIgnoresClicks() = runComposeUiTest {
        var selected: List<String> = emptyList()
        setNContent {
            NTree(
                data = data(),
                selectable = false,
                onUpdateSelectedKeys = { selected = it },
            )
        }
        onNodeWithText("Root").performClick()
        runOnIdle { assertEquals(emptyList(), selected) }
    }
}
