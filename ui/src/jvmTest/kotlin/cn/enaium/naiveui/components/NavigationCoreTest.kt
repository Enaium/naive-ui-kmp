package cn.enaium.naiveui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Behaviour tests for the remaining navigation components.
 */
@OptIn(ExperimentalTestApi::class)
class NavigationCoreTest {
    @Test
    fun affixRendersWithAndWithoutScrollState() = runComposeUiTest {
        setNContent {
            Column {
                NAffix { NText("Static affix") }
                NAffix(scrollState = ScrollState(240)) { NText("Scrolled affix") }
            }
        }
        onNodeWithText("Static affix").assertExists()
        onNodeWithText("Scrolled affix").assertExists()
    }

    @Test
    fun backTopInvokesClickWhenShown() = runComposeUiTest {
        var clicks by mutableStateOf(0)
        setNContent {
            NBackTop(
                scrollState = ScrollState(0),
                show = true,
                onClick = { clicks++ },
            ) {
                NText("Back to top")
            }
        }
        onNodeWithText("Back to top").performClick()
        runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun backTopVisibilityFollowsScrollAndShowFlag() = runComposeUiTest {
        setNContent {
            Column {
                NBackTop(
                    scrollState = ScrollState(1),
                    visibilityHeight = 0.dp,
                ) {
                    NText("Auto back")
                }
                NBackTop(
                    scrollState = ScrollState(500),
                    show = false,
                ) {
                    NText("Hidden back")
                }
            }
        }
        onNodeWithText("Auto back").assertExists()
        onNodeWithText("Hidden back").assertDoesNotExist()
    }

    @Test
    fun breadcrumbClicksItemsExceptCurrent() = runComposeUiTest {
        var clicks by mutableStateOf(0)
        setNContent {
            NBreadcrumb(separator = ">") {
                NBreadcrumbItem(onClick = { clicks++ }) { NText("Home") }
                NBreadcrumbItem { NText("Library") }
                NBreadcrumbItem { NText("Current") }
            }
        }
        onAllNodesWithText(">").assertCountEquals(2)
        onNodeWithText("Home").performClick()
        runOnIdle { assertEquals(1, clicks) }
        onNodeWithText("Library").performClick()
        onNodeWithText("Current").performClick()
        runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun breadcrumbCustomHrefItemIsClickable() = runComposeUiTest {
        var clicks by mutableStateOf(0)
        setNContent {
            NBreadcrumb(separatorContent = { NText("|") }) {
                NBreadcrumbItem(clickable = true, onClick = { clicks++ }) { NText("Docs") }
                NBreadcrumbItem { NText("Page") }
            }
        }
        onNodeWithText("|").assertExists()
        onNodeWithText("Docs").performClick()
        runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun anchorSelectsTopLevelItem() = runComposeUiTest {
        var selected by mutableStateOf<String?>(null)
        setNContent {
            NAnchor(
                items = listOf(
                    NAnchorItem("intro", "Introduction"),
                    NAnchorItem("api", "API"),
                ),
                onSelect = { selected = it },
            )
        }
        onNodeWithText("API").performClick()
        runOnIdle { assertEquals("api", selected) }
    }

    @Test
    fun anchorRendersAndSelectsNestedChild() = runComposeUiTest {
        var selected by mutableStateOf<String?>(null)
        setNContent {
            NAnchor(
                items = listOf(
                    NAnchorItem(
                        id = "guide",
                        title = "Guide",
                        children = listOf(NAnchorItem("install", "Install")),
                    ),
                ),
                onSelect = { selected = it },
            )
        }
        onNodeWithText("Guide").assertExists()
        onNodeWithText("Install").performClick()
        runOnIdle { assertEquals("install", selected) }
    }

    @Test
    fun anchorLinkInvokesCustomClick() = runComposeUiTest {
        var custom by mutableStateOf(0)
        setNContent {
            NAnchor {
                NAnchorLink(title = "Custom link", href = "custom", onClick = { custom++ })
            }
        }
        onNodeWithText("Custom link").performClick()
        runOnIdle { assertEquals(1, custom) }
    }

    @Test
    fun loadingBarControllerDrivesProvider() = runComposeUiTest {
        var controller: NLoadingBarController? = null
        setNContent {
            NLoadingBarProvider {
                controller = rememberNLoadingBar()
                NText("Page content")
            }
        }
        onNodeWithText("Page content").assertExists()
        runOnIdle { controller!!.start() }
        waitForIdle()
        onNodeWithText("Page content").assertExists()
        runOnIdle { controller!!.finish() }
        waitForIdle()
        onNodeWithText("Page content").assertExists()
        runOnIdle { controller!!.error() }
        waitForIdle()
        onNodeWithText("Page content").assertExists()
    }

    @Test
    fun paginationReportsPageChange() = runComposeUiTest {
        var page by mutableStateOf(1)
        setNContent {
            NPagination(
                page = page,
                pageCount = 5,
                onPageChange = { page = it },
            )
        }
        onNodeWithText("3").performClick()
        runOnIdle { assertEquals(3, page) }
    }

    @Test
    fun paginationPrevAndNextSlotsNavigate() = runComposeUiTest {
        var page by mutableStateOf(2)
        setNContent {
            NPagination(
                page = page,
                pageCount = 5,
                onPageChange = { page = it },
                prev = { NText("Prev") },
                next = { NText("Next") },
            )
        }
        onNodeWithText("Next").performClick()
        runOnIdle { assertEquals(3, page) }
        onNodeWithText("Prev").performClick()
        runOnIdle { assertEquals(2, page) }
    }

    @Test
    fun paginationIgnoresClicksWhenDisabled() = runComposeUiTest {
        var page by mutableStateOf(1)
        setNContent {
            NPagination(
                page = page,
                pageCount = 5,
                disabled = true,
                onPageChange = { page = it },
            )
        }
        onNodeWithText("2").performClick()
        runOnIdle { assertEquals(1, page) }
    }

    @Test
    fun paginationQuickJumperGoesToPage() = runComposeUiTest {
        var page by mutableStateOf(1)
        setNContent {
            NPagination(
                page = page,
                pageCount = 10,
                showQuickJumper = true,
                onPageChange = { page = it },
            )
        }
        val jumper = onNode(hasSetTextAction())
        jumper.performClick().performTextReplacement("7")
        jumper.performKeyInput { pressKey(Key.Enter) }
        runOnIdle { assertEquals(7, page) }
        jumper.performTextReplacement("1")
        jumper.performKeyInput { pressKey(Key.Enter) }
        runOnIdle { assertEquals(1, page) }
    }

    @Test
    fun paginationSizePickerChangesPageSize() = runComposeUiTest {
        var pageSize by mutableStateOf(10)
        setNContent {
            NPagination(
                page = 1,
                pageCount = 10,
                pageSize = pageSize,
                pageSizes = listOf(10, 20),
                showSizePicker = true,
                onPageSizeChange = { pageSize = it },
            )
        }
        onNodeWithText("10 / page").performClick()
        onNodeWithText("20 / page").performClick()
        runOnIdle { assertEquals(20, pageSize) }
    }

    @Test
    fun paginationSlotsUseZeroBasedInclusiveIndicesAndPreferItemCount() = runComposeUiTest {
        var page by mutableStateOf(3)
        var itemCount by mutableStateOf<Int?>(12)
        var pageSize by mutableStateOf(5)
        var simple by mutableStateOf(true)
        setNContent {
            NPagination(
                page = page,
                pageCount = 20,
                itemCount = itemCount,
                pageSize = pageSize,
                simple = simple,
                prefix = { NText("${it.startIndex}..${it.endIndex}") },
                suffix = { NText("${it.pageCount} pages, ${it.itemCount} items") },
            )
        }
        onNodeWithText("10..11").assertExists()
        onNodeWithText("3 pages, 12 items").assertExists()
        runOnIdle {
            itemCount = 0
            simple = false
        }
        onNodeWithText("0..-1").assertExists()
        onNodeWithText("1 pages, 0 items").assertExists()
        runOnIdle { itemCount = null }
        onNodeWithText("10..14").assertExists()
        onNodeWithText("20 pages, 100 items").assertExists()
        runOnIdle {
            page = 16_777_217
            itemCount = 16_777_217
            pageSize = 1
        }
        onNodeWithText("16777216..16777216").assertExists()
        onNodeWithText("16777217 pages, 16777217 items").assertExists()
        runOnIdle {
            page = Int.MAX_VALUE
            itemCount = Int.MAX_VALUE
            pageSize = 100
        }
        onNodeWithText("2147483600..2147483646").assertExists()
    }

    @Test
    fun paginationEllipsesNavigateToAdjacentHiddenPages() = runComposeUiTest {
        var page by mutableStateOf(1)
        var slots by mutableStateOf(9)
        setNContent { NPagination(page, pageCount = 100, pageSlot = slots, onPageChange = { page = it }) }
        onNodeWithContentDescription("8–99").performClick()
        runOnIdle { assertEquals(8, page) }
        onNodeWithContentDescription("2–5").performClick()
        runOnIdle {
            assertEquals(5, page)
            slots = 8
            page = 8
        }
        onNodeWithText("7").assertExists()
        onNodeWithText("10").assertExists()
        onNodeWithContentDescription("11–99").performClick()
        runOnIdle { assertEquals(11, page) }
    }

    @Test
    fun paginationHoverOffersHiddenPagesAndClosesWhenPageChanges() = runComposeUiTest {
        var page by mutableStateOf(1)
        var showDropdown by mutableStateOf(true)
        setNContent {
            NPagination(page, pageCount = 1_000_000_000, onPageChange = { page = it }, showQuickJumpDropdown = showDropdown)
        }
        onNodeWithContentDescription("8–999999999").performMouseInput { moveTo(center) }
        waitUntil { onAllNodesWithText("9").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("999999998").assertDoesNotExist()
        onNodeWithText("9").performClick()
        runOnIdle { assertEquals(9, page) }
        onNodeWithText("1000000000").performClick()
        onNodeWithContentDescription("2–999999993").performMouseInput { moveTo(center) }
        waitUntil { onAllNodesWithText("3").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("1").performClick()
        runOnIdle { assertEquals(1, page) }
        onAllNodesWithText("3").assertCountEquals(1)
        runOnIdle { showDropdown = false }
        val ellipsis = onNodeWithContentDescription("8–999999999")
        ellipsis.performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(250)
        onNodeWithText("9").assertDoesNotExist()
        ellipsis.performClick()
        runOnIdle { assertEquals(8, page) }
    }

    @Test
    fun paginationSimpleJumperCommitsOnBlurAndClampsLongInputOnEnter() = runComposeUiTest {
        var page by mutableStateOf(1)
        val changes = mutableListOf<Int>()
        setNContent {
            Column {
                NPagination(page, pageCount = 2_000_000, simple = true, onPageChange = { page = it; changes.add(it) })
                NInput("", {}, placeholder = "Next field")
            }
        }
        val jumper = onAllNodes(hasSetTextAction())[0]
        jumper.performClick().performTextReplacement("a1234567")
        onAllNodes(hasSetTextAction())[1].performClick()
        runOnIdle { assertEquals(listOf(1_234_567), changes) }
        jumper.performClick().performTextReplacement("9999999999999")
        jumper.performKeyInput { pressKey(Key.Enter) }
        onAllNodes(hasSetTextAction())[1].performClick()
        runOnIdle { assertEquals(listOf(1_234_567, 2_000_000), changes) }
    }

    @Test
    fun paginationUsesFirstSizeOptionAndClampsPageAfterSizeChange() = runComposeUiTest {
        var page by mutableStateOf(5)
        setNContent {
            NPagination(
                page = page,
                itemCount = 101,
                pageSizes = listOf(23, 50, 10),
                showSizePicker = true,
                onPageChange = { page = it },
                suffix = { NText("${it.page} of ${it.pageCount}") },
            )
        }
        onNodeWithText("5 of 5").assertExists()
        onNodeWithText("23 / page").performClick()
        onNodeWithText("50 / page").performClick()
        onNodeWithText("3 of 3").assertExists()
        runOnIdle { assertEquals(3, page) }
    }

    @Test
    fun stepsReportCurrentChange() = runComposeUiTest {
        var current by mutableStateOf(1)
        setNContent {
            NSteps(
                steps = listOf(
                    NStep("First", "First description"),
                    NStep("Second", "Second description"),
                    NStep("Third", "Third description"),
                ),
                current = current,
                onCurrentChange = { current = it },
            )
        }
        onNodeWithText("Second").performClick()
        runOnIdle { assertEquals(2, current) }
    }

    @Test
    fun stepsIgnoreDisabledStep() = runComposeUiTest {
        var current by mutableStateOf(1)
        setNContent {
            NSteps(
                steps = listOf(
                    NStep("First"),
                    NStep("Second"),
                    NStep("Locked", disabled = true),
                ),
                current = current,
                onCurrentChange = { current = it },
            )
        }
        onNodeWithText("Locked").performClick()
        runOnIdle { assertEquals(1, current) }
    }

    @Test
    fun stepsRenderTitlesAndDescriptionsVertically() = runComposeUiTest {
        setNContent {
            NSteps(
                steps = listOf(
                    NStep("Account", "Create the account"),
                    NStep("Profile", "Fill the profile"),
                ),
                current = 1,
                vertical = true,
                contentPlacement = NStepContentPlacement.Bottom,
            )
        }
        onNodeWithText("Account").assertExists()
        onNodeWithText("Create the account").assertExists()
        onNodeWithText("Profile").assertExists()
        onNodeWithText("Fill the profile").assertExists()
    }

    @Test
    fun stepsUseExplicitStatusWithoutAffectingClick() = runComposeUiTest {
        var current by mutableStateOf(1)
        setNContent {
            NSteps(
                steps = listOf(
                    NStep("Start", status = NStepStatus.Finish),
                    NStep("Failure", status = NStepStatus.Error),
                ),
                current = current,
                status = NStepStatus.Wait,
                onCurrentChange = { current = it },
            )
        }
        onNodeWithText("Failure").performClick()
        runOnIdle { assertEquals(2, current) }
    }
}
