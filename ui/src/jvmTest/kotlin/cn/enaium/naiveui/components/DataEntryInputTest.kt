package cn.enaium.naiveui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DataEntryInputTest {
    @Test
    fun inputAcceptsTypedText() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NInput(value = value, onValueChange = { value = it }, placeholder = "Name")
        }
        onNode(hasSetTextAction()).performTextInput("Hello")
        runOnIdle { assertEquals("Hello", value) }
    }

    @Test
    fun inputMaxlengthTruncates() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NInput(value = value, onValueChange = { value = it }, maxlength = 3)
        }
        onNode(hasSetTextAction()).performTextInput("abcdef")
        runOnIdle { assertEquals("abc", value) }
    }

    @Test
    fun inputAllowInputCanRejectText() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NInput(
                value = value,
                onValueChange = { value = it },
                allowInput = { !it.contains("x") },
            )
        }
        onNode(hasSetTextAction()).performTextInput("ax")
        runOnIdle { assertEquals("", value) }
    }

    @Test
    fun inputTrimStripsWhitespace() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NInput(value = value, onValueChange = { value = it }, trim = true)
        }
        onNode(hasSetTextAction()).performTextInput("  hi  ")
        runOnIdle { assertEquals("hi", value) }
    }

    @Test
    fun inputControllerClearEmptiesValue() = runComposeUiTest {
        val controller = NInputController()
        var cleared = false
        var value by mutableStateOf("abc")
        setNContent {
            NInput(
                value = value,
                onValueChange = { value = it },
                controller = controller,
                onClear = { cleared = true },
            )
        }
        runOnIdle { controller.clear() }
        waitForIdle()
        runOnIdle {
            assertEquals("", value)
            assertTrue(cleared)
        }
    }

    @Test
    fun inputDisabledIsNotEditable() = runComposeUiTest {
        var value by mutableStateOf("fixed")
        setNContent {
            NInput(value = value, onValueChange = { value = it }, disabled = true)
        }
        assertTrue(onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        runOnIdle { assertEquals("fixed", value) }
    }

    @Test
    fun inputEnterKeyInvokesCallback() = runComposeUiTest {
        var value by mutableStateOf("")
        var pressed = 0
        setNContent {
            NInput(
                value = value,
                onValueChange = { value = it },
                onPressEnter = { pressed++ },
            )
        }
        onNode(hasSetTextAction()).performTextInput("query")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        runOnIdle { assertEquals(1, pressed) }
    }

    @Test
    fun inputPairEditsBothSides() = runComposeUiTest {
        var value by mutableStateOf("a" to "b")
        setNContent {
            NInput(value = value, onValueChange = { value = it }, placeholders = "First" to "Second")
        }
        onAllNodes(hasSetTextAction())[0].performTextReplacement("start")
        runOnIdle { assertEquals("start" to "b", value) }
        onAllNodes(hasSetTextAction())[1].performTextReplacement("end")
        runOnIdle { assertEquals("start" to "end", value) }
    }

    @Test
    fun inputNumberTypingUpdatesValue() = runComposeUiTest {
        var value by mutableStateOf<Double?>(null)
        setNContent {
            NInputNumber(value = value, onValueChange = { value = it })
        }
        onNode(hasSetTextAction()).performTextInput("42")
        runOnIdle { assertEquals(42.0, value) }
    }

    @Test
    fun inputNumberPrecisionDefersRoundingUntilEnterEvenWithArrowsDisabled() = runComposeUiTest {
        var value by mutableStateOf<Double?>(-0.125)
        var precision by mutableStateOf(2)
        val updates = mutableListOf<Double?>()
        setNContent {
            NInputNumber(
                value = value,
                onValueChange = {
                    updates += it
                    value = it
                },
                precision = precision,
                keyboardEnabled = false,
            )
        }
        val field = onNode(hasSetTextAction())
        field.assertTextEquals("-0.125")
        field.performClick()
        field.performTextReplacement("-0.375")
        field.performKeyInput { pressKey(Key.DirectionUp) }
        field.assertTextEquals("-0.375")
        runOnIdle { assertTrue(updates.isEmpty()) }
        field.performKeyInput { pressKey(Key.Enter) }
        field.assertTextEquals("-0.38")
        field.assertIsNotFocused()
        field.performClick()
        field.performTextReplacement("2.675")
        field.performKeyInput { pressKey(Key.Enter) }
        runOnIdle {
            assertEquals(listOf<Double?>(-0.38, 2.67), updates)
            precision = 20
            value = 0.1
        }
        field.assertTextEquals("0.10000000000000000555")
    }

    @Test
    fun inputNumberKeepsUnfinishedDraftsAndEmitsEmptyOnce() = runComposeUiTest {
        var value by mutableStateOf<Double?>(3.0)
        val updates = mutableListOf<Double?>()
        setNContent {
            NInputNumber(value = value, onValueChange = { updates += it; value = it })
        }
        val field = onNode(hasSetTextAction())
        field.performClick()
        for (draft in listOf("-", "-0", "-.", "-2.", "-2.00")) {
            field.performTextReplacement(draft)
            field.assertTextEquals(draft)
        }
        runOnIdle { assertTrue(updates.isEmpty()) }
        field.performTextReplacement("-.2")
        field.assertTextEquals("-0.2")
        field.performTextReplacement("")
        field.performKeyInput { pressKey(Key.Enter) }
        runOnIdle { assertEquals(listOf(-0.2, null), updates) }
    }

    @Test
    fun inputNumberInvalidEnterKeepsDraftAndBlurRestoresControlledValue() = runComposeUiTest {
        var value by mutableStateOf<Double?>(4.0)
        val updates = mutableListOf<Double?>()
        lateinit var focus: FocusManager
        setNContent {
            focus = LocalFocusManager.current
            NInputNumber(value = value, onValueChange = { updates += it }, updateValueOnInput = false)
        }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performTextReplacement("abc")
        field.performKeyInput { pressKey(Key.Enter) }
        field.assertIsFocused()
        field.assertTextEquals("abc")
        runOnIdle { focus.clearFocus() }
        field.assertTextEquals("4")
        runOnIdle { assertTrue(updates.isEmpty()) }
        field.performClick()
        field.performTextReplacement("7")
        runOnIdle { value = 8.0 }
        field.assertTextEquals("8")
        field.performTextReplacement("9")
        field.performKeyInput { pressKey(Key.Enter) }
        field.assertTextEquals("8")
        runOnIdle { assertEquals(listOf<Double?>(9.0), updates) }
    }

    @Test
    fun inputNumberOutOfBoundsDraftClampsOnBlurOnly() = runComposeUiTest {
        var value by mutableStateOf<Double?>(35.0)
        val updates = mutableListOf<Double?>()
        lateinit var focus: FocusManager
        setNContent {
            focus = LocalFocusManager.current
            NInputNumber(value = value, onValueChange = { updates += it; value = it }, min = 20.0, max = 50.0)
        }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performTextReplacement("1")
        field.assertTextEquals("1")
        runOnIdle {
            assertTrue(updates.isEmpty())
            focus.clearFocus()
        }
        field.assertTextEquals("20")
        runOnIdle { assertEquals(listOf<Double?>(20.0), updates) }
    }

    @Test
    fun inputNumberCustomFormatDefersTypingAndParserDistinguishesInvalidFromEmpty() = runComposeUiTest {
        var value by mutableStateOf<Double?>(2.0)
        var useParser by mutableStateOf(false)
        val updates = mutableListOf<Double?>()
        lateinit var focus: FocusManager
        setNContent {
            focus = LocalFocusManager.current
            NInputNumber(
                value = value,
                onValueChange = { updates += it; value = it },
                format = { if (it == null) "" else "${it.toInt()} kg" },
                parse = if (useParser) { text ->
                    if (text.isBlank()) null else text.removeSuffix(" kg").toDoubleOrNull() ?: Double.NaN
                } else null,
            )
        }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performTextReplacement("5")
        runOnIdle { assertTrue(updates.isEmpty()) }
        field.performKeyInput { pressKey(Key.Enter) }
        field.assertTextEquals("5 kg")
        runOnIdle { useParser = true }
        field.performClick()
        field.performTextReplacement("oops")
        runOnIdle { focus.clearFocus() }
        field.assertTextEquals("5 kg")
        field.performClick()
        field.performTextReplacement("")
        field.performKeyInput { pressKey(Key.Enter) }
        runOnIdle { assertEquals(listOf(5.0, null), updates) }
    }

    @Test
    fun inputNumberButtonsUseWholeDecimalStepsAndRejectOvershoot() = runComposeUiTest {
        var value by mutableStateOf<Double?>(0.2)
        val updates = mutableListOf<Double?>()
        setNContent {
            NInputNumber(value = value, onValueChange = { updates += it; value = it }, step = -0.1, max = 0.55)
        }
        val buttons = onAllNodes(hasClickAction() and !hasSetTextAction())
        val add = buttons[1]
        repeat(3) { add.performClick() }
        add.assertIsNotEnabled()
        val field = onNode(hasSetTextAction())
        field.assertTextEquals("0.5")
        field.performKeyInput { pressKey(Key.DirectionUp) }
        buttons[0].performClick()
        runOnIdle { assertEquals(listOf<Double?>(0.3, 0.4, 0.5, 0.4), updates) }
    }

    @Test
    fun inputNumberStepsFromEmptyAtBoundAndChecksValidatorBeforeStepping() = runComposeUiTest {
        var value by mutableStateOf<Double?>(null)
        var validate by mutableStateOf(true)
        val updates = mutableListOf<Double?>()
        setNContent {
            NInputNumber(
                value = value, onValueChange = { updates += it; value = it }, min = 3.0, step = 0.0,
                validator = if (validate) { next -> next != 5.0 } else null,
            )
        }
        val buttons = onAllNodes(hasClickAction() and !hasSetTextAction())
        buttons[0].assertIsNotEnabled()
        buttons[1].assertIsNotEnabled()
        runOnIdle { validate = false }
        buttons[0].performClick()
        buttons[0].assertIsNotEnabled()
        buttons[1].performClick()
        runOnIdle { validate = true }
        buttons[1].assertIsNotEnabled()
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionUp) }
        runOnIdle { assertEquals(listOf<Double?>(3.0, 4.0), updates) }
    }

    @Test
    fun inputNumberHeldStepRepeatsUntilBound() = runComposeUiTest {
        var value by mutableStateOf<Double?>(0.0)
        val updates = mutableListOf<Double?>()
        setNContent {
            NInputNumber(value = value, onValueChange = { updates += it; value = it }, max = 2.0)
        }
        val add = onAllNodes(hasClickAction() and !hasSetTextAction())[1]
        mainClock.autoAdvance = false
        add.performTouchInput { down(center) }
        mainClock.advanceTimeBy(500)
        runOnIdle { assertTrue(updates.isEmpty()) }
        mainClock.advanceTimeBy(1000)
        runOnIdle { assertEquals(listOf<Double?>(1.0, 2.0), updates) }
        add.performTouchInput { up() }
        mainClock.advanceTimeBy(200)
        runOnIdle { assertEquals(listOf<Double?>(1.0, 2.0), updates) }
    }

    @Test
    fun inputNumberArrowCommitsDeferredDraftBeforeTakingStep() = runComposeUiTest {
        var value by mutableStateOf<Double?>(2.0)
        val updates = mutableListOf<Double?>()
        setNContent {
            NInputNumber(value = value, onValueChange = { updates += it; value = it }, updateValueOnInput = false)
        }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performTextReplacement("4e1")
        field.performKeyInput { pressKey(Key.DirectionUp) }
        field.assertTextEquals("41")
        runOnIdle { assertEquals(listOf<Double?>(40.0, 41.0), updates) }
    }

    @Test
    fun inputNumberShowsDefaultPlaceholderAndSeedsZeroOnFirstArrow() = runComposeUiTest {
        var value by mutableStateOf<Int?>(null)
        setNContent { NInputNumber(value = value, onValueChange = { value = it }, step = 2) }
        onNodeWithText("Please Input").assertExists()
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performKeyInput { pressKey(Key.DirectionDown) }
        field.assertTextEquals("0")
        field.performKeyInput { pressKey(Key.DirectionDown) }
        field.assertTextEquals("-2")
    }

    @Test
    fun inputNumberInheritsDisabledWithExplicitOverride() = runComposeUiTest {
        var value by mutableStateOf<Int?>(3)
        setNContent {
            NForm(model = emptyMap(), disabled = true) {
                NInputNumber(value = value, onValueChange = { value = it })
                NInputNumber(value = value, onValueChange = { value = it }, disabled = false)
            }
        }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performKeyInput { pressKey(Key.DirectionUp) }
        runOnIdle { assertEquals(4, value) }
    }

    @Test
    fun inputNumberClampsToMin() = runComposeUiTest {
        var value by mutableStateOf<Double?>(0.0)
        setNContent {
            NInputNumber(value = value, onValueChange = { value = it }, min = 0.0)
        }
        onNode(hasSetTextAction()).performClick()
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionDown) }
        runOnIdle { assertEquals(0.0, value) }
    }

    @Test
    fun inputNumberArrowUpStepsByStep() = runComposeUiTest {
        var value by mutableStateOf<Double?>(0.0)
        setNContent {
            NInputNumber(value = value, onValueChange = { value = it }, step = 2.0, max = 10.0)
        }
        onNode(hasSetTextAction()).performClick()
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionUp) }
        runOnIdle { assertEquals(2.0, value) }
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionUp) }
        runOnIdle { assertEquals(4.0, value) }
    }

    @Test
    fun inputNumberCommitOnInputDisabled() = runComposeUiTest {
        var value by mutableStateOf<Double?>(null)
        setNContent {
            NInputNumber(
                value = value,
                onValueChange = { value = it },
                updateValueOnInput = false,
            )
        }
        onNode(hasSetTextAction()).performTextInput("5")
        runOnIdle { assertNull(value) }
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        runOnIdle { assertEquals(5.0, value) }
    }

    @Test
    fun inputNumberValidatorRejectsValues() = runComposeUiTest {
        var value by mutableStateOf<Double?>(null)
        setNContent {
            NInputNumber(
                value = value,
                onValueChange = { value = it },
                validator = { it >= 0.0 },
            )
        }
        onNode(hasSetTextAction()).performTextInput("-5")
        runOnIdle { assertNull(value) }
        onNode(hasSetTextAction()).performTextReplacement("5")
        runOnIdle { assertEquals(5.0, value) }
    }

    @Test
    fun inputNumberDisabledIsNotEditable() = runComposeUiTest {
        var value by mutableStateOf<Double?>(3.0)
        setNContent {
            NInputNumber(value = value, onValueChange = { value = it }, disabled = true)
        }
        assertTrue(onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        runOnIdle { assertEquals(3.0, value) }
    }

    @Test
    fun inputOtpDistributesMultiCharInput() = runComposeUiTest {
        var value by mutableStateOf("")
        var finished: String? = null
        setNContent {
            NInputOtp(
                value = value,
                onValueChange = { value = it },
                length = 6,
                onFinish = { finished = it },
            )
        }
        onAllNodes(hasSetTextAction())[0].performTextInput("123456")
        runOnIdle {
            assertEquals("123456", value)
            assertEquals("123456", finished)
        }
    }

    @Test
    fun inputOtpStopsAtLength() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NInputOtp(value = value, onValueChange = { value = it }, length = 4)
        }
        onAllNodes(hasSetTextAction())[0].performTextInput("1234567890")
        runOnIdle { assertEquals("1234", value) }
    }

    @Test
    fun inputOtpAllowInputFiltersChars() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NInputOtp(
                value = value,
                onValueChange = { value = it },
                length = 4,
                allowInput = { char, _, _ -> char != "9" },
            )
        }
        onAllNodes(hasSetTextAction())[0].performTextInput("129")
        runOnIdle { assertEquals("12", value) }
    }

    @Test
    fun inputOtpDisabledCellsAreNotEditable() = runComposeUiTest {
        var value by mutableStateOf("12")
        setNContent {
            NInputOtp(value = value, onValueChange = { value = it }, length = 4, disabled = true)
        }
        assertTrue(onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        runOnIdle { assertEquals("12", value) }
    }

    @Test
    fun mentionSelectsOption() = runComposeUiTest {
        var value by mutableStateOf("")
        var selected: NMentionOption? = null
        setNContent {
            NMention(
                value = value,
                onValueChange = { value = it },
                options = listOf(NMentionOption("Alice"), NMentionOption("Bob")),
                placeholder = "Comment",
                onSelect = { selected = it },
            )
        }
        onNode(hasSetTextAction()).performTextInput("@")
        waitUntil { onAllNodesWithText("Alice").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("Alice")[0].performClick()
        runOnIdle {
            assertEquals("@Alice", value)
            assertEquals("Alice", selected?.value)
        }
    }

    @Test
    fun mentionFiltersBySearchText() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NMention(
                value = value,
                onValueChange = { value = it },
                options = listOf(NMentionOption("Alice"), NMentionOption("Bob")),
            )
        }
        onNode(hasSetTextAction()).performTextInput("@B")
        waitUntil { onAllNodesWithText("Bob").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodesWithText("Alice").fetchSemanticsNodes().isEmpty())
        onAllNodesWithText("Bob")[0].performClick()
        runOnIdle { assertEquals("@Bob", value) }
    }

    @Test
    fun mentionDoesNotOpenInsideWord() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NMention(
                value = value,
                onValueChange = { value = it },
                options = listOf(NMentionOption("Alice")),
            )
        }
        onNode(hasSetTextAction()).performTextInput("x@")
        waitForIdle()
        assertTrue(onAllNodesWithText("Alice").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun mentionDisabledIsNotEditable() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NMention(
                value = value,
                onValueChange = { value = it },
                options = listOf(NMentionOption("Alice")),
                disabled = true,
            )
        }
        assertTrue(onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        runOnIdle { assertEquals("", value) }
    }

    @Test
    fun autoCompleteSelectsFilteredOption() = runComposeUiTest {
        var value by mutableStateOf("")
        var selected: String? = null
        setNContent {
            NAutoComplete(
                value = value,
                onValueChange = { value = it },
                options = listOf(
                    NAutoCompleteOption("Alpha", "alpha"),
                    NAutoCompleteOption("Beta", "beta"),
                ),
                placeholder = "Search",
                onSelect = { selected = it },
            )
        }
        onNode(hasSetTextAction()).performTextInput("Al")
        waitUntil { onAllNodesWithText("Alpha").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("Alpha")[0].performClick()
        runOnIdle {
            assertEquals("alpha", value)
            assertEquals("alpha", selected)
        }
    }

    @Test
    fun autoCompleteClearAfterSelectClearsValue() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NAutoComplete(
                value = value,
                onValueChange = { value = it },
                options = listOf(NAutoCompleteOption("Alpha", "alpha")),
                clearAfterSelect = true,
            )
        }
        onNode(hasSetTextAction()).performTextInput("A")
        waitUntil { onAllNodesWithText("Alpha").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("Alpha")[0].performClick()
        runOnIdle { assertEquals("", value) }
    }

    @Test
    fun autoCompleteShowOptionsWhenCanHideMenu() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NAutoComplete(
                value = value,
                onValueChange = { value = it },
                options = listOf(NAutoCompleteOption("Alpha", "alpha")),
                showOptionsWhen = { false },
            )
        }
        onNode(hasSetTextAction()).performTextInput("a")
        waitForIdle()
        assertTrue(onAllNodesWithText("Alpha").fetchSemanticsNodes().isEmpty())
        runOnIdle { assertFalse(value.isEmpty()) }
    }

    @Test
    fun autoCompleteDisabledIsNotEditable() = runComposeUiTest {
        var value by mutableStateOf("")
        setNContent {
            NAutoComplete(
                value = value,
                onValueChange = { value = it },
                options = listOf(NAutoCompleteOption("Alpha", "alpha")),
                disabled = true,
            )
        }
        assertTrue(onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
    }
}
