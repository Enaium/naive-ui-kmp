package cn.enaium.naiveui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DataEntryPickerTest {
    @Test
    fun datePickerSelectsDay() = runComposeUiTest {
        var value by mutableStateOf<LocalDate?>(LocalDate(2024, 1, 1))
        setNContent {
            NDatePicker(
                value = value,
                onValueChange = { value = it },
                format = "yyyy-MM-dd",
            )
        }
        onNodeWithText("2024-01-01").performClick()
        waitUntil { onAllNodesWithText("15").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("15")[0].performClick()
        runOnIdle { assertEquals(LocalDate(2024, 1, 15), value) }
    }

    @Test
    fun datePickerMinDisablesEarlierDays() = runComposeUiTest {
        var value by mutableStateOf<LocalDate?>(LocalDate(2024, 1, 15))
        setNContent {
            NDatePicker(
                value = value,
                onValueChange = { value = it },
                format = "yyyy-MM-dd",
                min = LocalDate(2024, 1, 10),
            )
        }
        onNodeWithText("2024-01-15").performClick()
        waitUntil { onAllNodesWithText("20").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("20")[0].performClick()
        runOnIdle { assertEquals(LocalDate(2024, 1, 20), value) }
        onNodeWithText("2024-01-20").performClick()
        waitUntil { onAllNodesWithText("5").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("5")[0].performClick()
        runOnIdle { assertEquals(LocalDate(2024, 1, 20), value) }
    }

    @Test
    fun datePickerMonthTypeSelectsMonth() = runComposeUiTest {
        var value by mutableStateOf<LocalDate?>(LocalDate(2024, 1, 1))
        setNContent {
            NDatePicker(
                value = value,
                onValueChange = { value = it },
                type = NDatePickerType.Month,
            )
        }
        onNodeWithText("2024-01").performClick()
        waitUntil { onAllNodesWithText("Mar").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("Mar")[0].performClick()
        runOnIdle { assertEquals(LocalDate(2024, 3, 1), value) }
    }

    @Test
    fun datePickerPlaceholderOpensPanel() = runComposeUiTest {
        var value by mutableStateOf<LocalDate?>(null)
        setNContent {
            NDatePicker(value = value, onValueChange = { value = it })
        }
        onNodeWithText("Select Date").assertExists()
        onNodeWithText("Select Date").performClick()
        waitUntil { onAllNodesWithText("Now").fetchSemanticsNodes().isNotEmpty() }
        runOnIdle { assertNull(value) }
    }

    @Test
    fun datePickerRangeShortcutCommitsOnlyAllowedEndpoints() = runComposeUiTest {
        var value by mutableStateOf<Pair<LocalDate, LocalDate>?>(null)
        setNContent {
            NDatePicker(
                value = value,
                onValueChange = { value = it },
                max = LocalDate(2024, 1, 31),
                shortcuts = { select ->
                    NButton(onClick = { select(LocalDate(2024, 1, 1) to LocalDate(2024, 2, 1)) }) {
                        NText("Next month")
                    }
                    NButton(onClick = { select(LocalDate(2024, 1, 1) to LocalDate(2024, 1, 31)) }) {
                        NText("This month")
                    }
                },
            )
        }
        onNodeWithText("Start Date").performClick()
        waitUntil { onAllNodesWithText("This month").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Next month").performClick()
        runOnIdle { assertNull(value) }
        onNodeWithText("This month").performClick()
        runOnIdle {
            assertEquals(LocalDate(2024, 1, 1) to LocalDate(2024, 1, 31), value)
        }
    }

    @Test
    fun datePickerPanelUpdatesInline() = runComposeUiTest {
        var value by mutableStateOf<LocalDate?>(LocalDate(2024, 1, 1))
        setNContent {
            NDatePicker(
                value = value,
                onValueChange = { value = it },
                format = "yyyy-MM-dd",
                panel = true,
            )
        }
        onAllNodesWithText("12")[0].performClick()
        runOnIdle { assertEquals(LocalDate(2024, 1, 12), value) }
    }

    @Test
    fun datePickerControllerFocusAndBlur() = runComposeUiTest {
        var value by mutableStateOf<LocalDate?>(LocalDate(2024, 1, 1))
        lateinit var controller: NDatePickerController
        setNContent {
            controller = rememberNDatePickerController()
            NDatePicker(
                value = value,
                onValueChange = { value = it },
                controller = controller,
            )
        }
        runOnIdle { controller.focus() }
        waitUntil { onAllNodesWithText("Now").fetchSemanticsNodes().isNotEmpty() }
        runOnIdle { controller.blur() }
        waitUntil { onAllNodesWithText("Now").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun datePickerDisabledDoesNotOpen() = runComposeUiTest {
        var value by mutableStateOf<LocalDate?>(LocalDate(2024, 1, 1))
        setNContent {
            NDatePicker(
                value = value,
                onValueChange = { value = it },
                format = "yyyy-MM-dd",
                disabled = true,
            )
        }
        onNodeWithText("2024-01-01").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("15").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun dateRangeConfirmsReverseSelectionWithDefaultActions() = runComposeUiTest {
        val original = LocalDate(2024, 1, 1) to LocalDate(2024, 1, 31)
        var value by mutableStateOf<Pair<LocalDate, LocalDate>?>(original)
        setNContent { NDatePicker(value = value, onValueChange = { value = it }) }
        onNodeWithText("2024-01-01").performClick()
        onAllNodesWithText("20")[0].performClick()
        onNodeWithText("Confirm").assertIsNotEnabled()
        onAllNodesWithText("10")[0].performClick()
        runOnIdle { assertEquals(original, value) }
        onNodeWithText("Confirm").performClick()
        runOnIdle { assertEquals(LocalDate(2024, 1, 10) to LocalDate(2024, 1, 20), value) }
    }

    @Test
    fun monthPanelChecksTheDateItWouldEmit() = runComposeUiTest {
        var value by mutableStateOf<LocalDate?>(LocalDate(2024, 3, 1))
        var disabled by mutableStateOf(false)
        setNContent {
            NDatePicker(
                value = value,
                onValueChange = { value = it },
                type = NDatePickerType.Month,
                min = LocalDate(2024, 1, 15),
                isDateDisabled = { it == LocalDate(2024, 2, 1) },
                disabled = disabled,
                panel = true,
            )
        }
        onNodeWithText("Jan").assertIsNotEnabled()
        onNodeWithText("Feb").assertIsNotEnabled()
        onNodeWithText("Apr").performClick()
        runOnIdle {
            assertEquals(LocalDate(2024, 4, 1), value)
            disabled = true
        }
        onNodeWithText("May").assertIsNotEnabled()
    }

    @Test
    fun yearPanelCanNavigateToTheFollowingDecade() = runComposeUiTest {
        var value by mutableStateOf<LocalDate?>(LocalDate(2029, 1, 1))
        setNContent {
            NDatePicker(value = value, onValueChange = { value = it }, type = NDatePickerType.Year, panel = true)
        }
        onNodeWithContentDescription("Next year").performClick()
        onNodeWithText("2034").performClick()
        runOnIdle { assertEquals(LocalDate(2034, 1, 1), value) }
    }

    @Test
    fun dateTimePickerRejectsInvalidDraftAndPreservesTimeWhenEditingDate() = runComposeUiTest {
        val original = LocalDateTime(2024, 2, 28, 13, 15, 16, 123_456_789)
        var value by mutableStateOf<LocalDateTime?>(original)
        lateinit var controller: NDatePickerController
        setNContent {
            controller = rememberNDatePickerController()
            NDatePicker(
                value = value,
                onValueChange = { value = it },
                format = "yyyy--MM--dd HH:mm:ss",
                isDateDisabled = { it.day == 27 },
                updateValueOnClose = true,
                controller = controller,
            )
        }
        onNodeWithText("2024--02--28 13:15:16").performClick()
        onNode(hasSetTextAction()).performTextReplacement("2024-02-27")
        onNodeWithText("Confirm").assertIsNotEnabled()
        onNode(hasSetTextAction()).performTextReplacement("2024-02-29")
        onNode(hasSetTextAction()).performTextReplacement("2024-02-30")
        onNodeWithText("Confirm").assertIsNotEnabled()
        runOnIdle { controller.blur() }
        waitUntil { onAllNodesWithText("Confirm").fetchSemanticsNodes().isEmpty() }
        runOnIdle { assertEquals(original, value) }
        onNodeWithText("2024--02--28 13:15:16").performClick()
        onNode(hasSetTextAction()).performTextReplacement("2024-02-29")
        onNodeWithText("Confirm").performClick()
        runOnIdle { assertEquals(LocalDateTime(LocalDate(2024, 2, 29), original.time), value) }
    }

    @Test
    fun dateTimeRangeRequiresTwoValidEditedDates() = runComposeUiTest {
        val start = LocalDateTime(2024, 2, 15, 8, 30)
        val end = LocalDateTime(2024, 2, 20, 17, 30)
        var value by mutableStateOf<Pair<LocalDateTime, LocalDateTime>?>(start to end)
        setNContent {
            NDateTimeRangePicker(
                value = value,
                onValueChange = { value = it },
                isDateDisabled = { it.day == 21 },
            )
        }
        onNodeWithText("2024-02-15 08:30:00").performClick()
        val endInput = onAllNodes(hasSetTextAction())[1]
        endInput.performTextReplacement("2024-02-21")
        onNodeWithText("Confirm").assertIsNotEnabled()
        endInput.performTextReplacement("2024-02-3")
        onNodeWithText("Confirm").assertIsNotEnabled()
        endInput.performTextReplacement("2024-02-29")
        onNodeWithText("Confirm").performClick()
        runOnIdle { assertEquals(start to LocalDateTime(LocalDate(2024, 2, 29), end.time), value) }
    }

    @Test
    fun dateTimeRangeCompletesTypedStartWithEarlierCalendarDate() = runComposeUiTest {
        var value by mutableStateOf<Pair<LocalDateTime, LocalDateTime>?>(null)
        setNContent {
            NDateTimeRangePicker(
                value = value,
                onValueChange = { value = it },
                defaultStartTime = LocalTime(8, 30),
                defaultEndTime = LocalTime(17, 45),
            )
        }
        onNodeWithText("Start Date").performClick()
        onAllNodes(hasSetTextAction())[0].performTextReplacement("2024-02-20")
        onAllNodesWithText("12")[0].performClick()
        onNodeWithText("Confirm").performClick()
        runOnIdle {
            assertEquals(LocalDateTime(2024, 2, 12, 17, 45) to LocalDateTime(2024, 2, 20, 8, 30), value)
        }
    }

    @Test
    fun dateTimePickerPassesDisabledValuesToTimeColumns() = runComposeUiTest {
        val value = LocalDateTime(2024, 2, 28, 1, 30)
        setNContent {
            NDatePicker(
                value = value,
                onValueChange = {},
                isHourDisabled = { it == 2 },
                isMinuteDisabled = { it == 31 },
                isSecondDisabled = { it == 1 },
            )
        }
        onNodeWithText("2024-02-28 01:30:00").performClick()
        onNodeWithText("01:30:00").performClick()
        onNode(hasText("02") and isNotEnabled()).assertExists()
        onNode(hasText("31") and isNotEnabled()).assertExists()
        onNode(hasText("01") and isNotEnabled()).assertExists()
    }

    @Test
    fun timePickerSelectsHourImmediately() = runComposeUiTest {
        var value by mutableStateOf<LocalTime?>(LocalTime(1, 30, 0))
        setNContent {
            NTimePicker(value = value, onValueChange = { value = it })
        }
        onNodeWithText("01:30:00").performClick()
        waitUntil { onAllNodesWithText("02").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("02")[0].performClick()
        runOnIdle { assertEquals(LocalTime(2, 30, 0), value) }
    }

    @Test
    fun timePickerRespectsDisabledHours() = runComposeUiTest {
        var value by mutableStateOf<LocalTime?>(LocalTime(1, 30, 0))
        setNContent {
            NTimePicker(
                value = value,
                onValueChange = { value = it },
                isHourDisabled = { it == 2 },
            )
        }
        onNodeWithText("01:30:00").performClick()
        waitUntil { onAllNodesWithText("02").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("02")[0].performClick()
        runOnIdle { assertEquals(LocalTime(1, 30, 0), value) }
        onAllNodesWithText("03")[0].performClick()
        runOnIdle { assertEquals(LocalTime(3, 30, 0), value) }
    }

    @Test
    fun timePickerMeridiemRespectsDisabledHoursAndSteps() = runComposeUiTest {
        var value by mutableStateOf<LocalTime?>(LocalTime(5, 30, 10, 987_654_321))
        var step by mutableStateOf(1)
        setNContent {
            NTimePicker(
                value = value,
                onValueChange = { value = it },
                use12Hours = true,
                hourStep = step,
                isHourDisabled = { it == 17 },
            )
        }
        onNodeWithText("05:30:10").performClick()
        onNodeWithText("PM").assertIsNotEnabled()
        runOnIdle { step = 5 }
        onNodeWithText("PM").performClick()
        runOnIdle { assertEquals(LocalTime(15, 30, 10, 987_654_321), value) }
        onNodeWithText("8").performClick()
        runOnIdle { assertEquals(LocalTime(20, 30, 10, 987_654_321), value) }
    }

    @Test
    fun timePickerRejectsDisabledDraftUntilAllFieldsAreValid() = runComposeUiTest {
        var value by mutableStateOf<LocalTime?>(LocalTime(1, 30))
        var blockAllHours by mutableStateOf(true)
        setNContent {
            NTimePicker(
                value = value,
                onValueChange = { value = it },
                isHourDisabled = { blockAllHours || it == 1 },
            )
        }
        onNodeWithText("01:30:00").performClick()
        onNodeWithText("Confirm").assertIsNotEnabled()
        onNodeWithText("Now").assertIsNotEnabled()
        onNodeWithText("Now").performClick()
        onAllNodesWithText("31")[0].performClick()
        runOnIdle {
            assertEquals(LocalTime(1, 30), value)
            blockAllHours = false
        }
        onAllNodesWithText("02")[0].performClick()
        runOnIdle { assertEquals(LocalTime(2, 31), value) }
    }

    @Test
    fun timePickerClearActionClearsValue() = runComposeUiTest {
        var value by mutableStateOf<LocalTime?>(LocalTime(1, 30, 0))
        var cleared = false
        setNContent {
            NTimePicker(
                value = value,
                onValueChange = { value = it },
                actions = setOf(NTimePickerAction.Clear),
                onClear = { cleared = true },
            )
        }
        onNodeWithText("01:30:00").performClick()
        waitUntil { onAllNodesWithText("Clear").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Clear").performClick()
        runOnIdle {
            assertNull(value)
            assertTrue(cleared)
        }
    }

    @Test
    fun timePickerConfirmActionReportsValue() = runComposeUiTest {
        var value by mutableStateOf<LocalTime?>(LocalTime(1, 30, 0))
        var confirmed: LocalTime? = null
        setNContent {
            NTimePicker(
                value = value,
                onValueChange = { value = it },
                actions = setOf(NTimePickerAction.Confirm),
                onConfirm = { confirmed = it },
            )
        }
        onNodeWithText("01:30:00").performClick()
        waitUntil { onAllNodesWithText("Confirm").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Confirm").performClick()
        runOnIdle { assertEquals(LocalTime(1, 30, 0), confirmed) }
    }

    @Test
    fun timePickerDisabledDoesNotOpen() = runComposeUiTest {
        var value by mutableStateOf<LocalTime?>(LocalTime(1, 30, 0))
        setNContent {
            NTimePicker(value = value, onValueChange = { value = it }, disabled = true)
        }
        onNodeWithText("01:30:00").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("Confirm").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun colorPickerHexInputUpdatesValue() = runComposeUiTest {
        var value by mutableStateOf(Color(0xFF18A058))
        setNContent {
            NColorPickerPanel(
                value = value,
                onValueChange = { value = it },
                showAlpha = false,
                modes = listOf(NColorPickerMode.Hex),
            )
        }
        onNodeWithText("HEX").assertExists()
        onNode(hasSetTextAction()).performTextReplacement("#ff0000")
        runOnIdle {
            assertEquals(1f, value.red, 0.001f)
            assertEquals(0f, value.green, 0.001f)
            assertEquals(0f, value.blue, 0.001f)
        }
    }

    @Test
    fun colorPickerModeTabsSwitchFormat() = runComposeUiTest {
        var value by mutableStateOf(Color(0xFF18A058))
        setNContent {
            NColorPickerPanel(
                value = value,
                onValueChange = { value = it },
                showAlpha = false,
                modes = listOf(NColorPickerMode.Rgb, NColorPickerMode.Hex),
            )
        }
        onNode(hasSetTextAction()).assertTextEquals("rgb(24, 160, 88)")
        onNodeWithText("HEX").performClick()
        waitForIdle()
        onNode(hasSetTextAction()).assertTextEquals("#18a058")
    }

    @Test
    fun colorPickerControlledShowOpensPanel() = runComposeUiTest {
        var show by mutableStateOf(false)
        var value by mutableStateOf(Color(0xFF18A058))
        setNContent {
            NColorPicker(
                value = value,
                onValueChange = { value = it },
                show = show,
                onShowChange = { show = it },
                showAlpha = false,
                modes = listOf(NColorPickerMode.Hex),
            )
        }
        onNodeWithText("#18a058").performClick()
        waitUntil { onAllNodesWithText("HEX").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun colorPickerDisabledDoesNotOpen() = runComposeUiTest {
        var value by mutableStateOf(Color(0xFF18A058))
        setNContent {
            NColorPicker(
                value = value,
                onValueChange = { value = it },
                showAlpha = false,
                modes = listOf(NColorPickerMode.Hex),
                disabled = true,
            )
        }
        onNodeWithText("#18a058").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("HEX").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun colorPickerConfirmActionReportsColor() = runComposeUiTest {
        var value by mutableStateOf(Color(0xFF18A058))
        var confirmed: Color? = null
        setNContent {
            NColorPicker(
                value = value,
                onValueChange = { value = it },
                show = true,
                showAlpha = false,
                modes = listOf(NColorPickerMode.Hex),
                actions = listOf(NColorPickerAction.Confirm),
                onConfirm = { confirmed = it },
            )
        }
        onNodeWithText("Confirm").performClick()
        runOnIdle {
            val result = assertNotNull(confirmed)
            assertEquals(0.094f, result.red, 0.01f)
            assertEquals(0.627f, result.green, 0.01f)
        }
    }

    @Test
    fun sliderClickAtRightReachesMax() = runComposeUiTest {
        var value by mutableStateOf(0f)
        setNContent {
            NSlider(
                value = value,
                onValueChange = { value = it },
                min = 0f,
                max = 100f,
                step = 1f,
                modifier = Modifier.testTag("slider"),
            )
        }
        onNodeWithTag("slider").performTouchInput { click(Offset(right - 1f, center.y)) }
        runOnIdle { assertEquals(100f, value) }
    }

    @Test
    fun sliderClickAtLeftReachesMin() = runComposeUiTest {
        var value by mutableStateOf(50f)
        setNContent {
            NSlider(
                value = value,
                onValueChange = { value = it },
                min = 0f,
                max = 100f,
                step = 1f,
                modifier = Modifier.testTag("slider"),
            )
        }
        onNodeWithTag("slider").performTouchInput { click(Offset(0f, center.y)) }
        runOnIdle { assertEquals(0f, value) }
    }

    @Test
    fun sliderSnapsToStep() = runComposeUiTest {
        var value by mutableStateOf(0f)
        setNContent {
            NSlider(
                value = value,
                onValueChange = { value = it },
                min = 0f,
                max = 10f,
                step = 3f,
                modifier = Modifier.testTag("slider"),
            )
        }
        onNodeWithTag("slider").performTouchInput { click(Offset(width / 2f, center.y)) }
        runOnIdle { assertEquals(6f, value) }
    }

    @Test
    fun sliderRangeMovesSecondHandle() = runComposeUiTest {
        var value by mutableStateOf(20f)
        var second by mutableStateOf(80f)
        setNContent {
            Column {
                NSlider(
                    value = value,
                    onValueChange = { value = it },
                    secondValue = second,
                    onSecondValueChange = { second = it },
                    modifier = Modifier.testTag("slider"),
                )
            }
        }
        onNodeWithTag("slider").performTouchInput { click(Offset(right - 1f, center.y)) }
        runOnIdle {
            assertEquals(20f, value)
            assertEquals(100f, second)
        }
    }

    @Test
    fun sliderSnapsToMarks() = runComposeUiTest {
        var value by mutableStateOf(0f)
        setNContent {
            NSlider(
                value = value,
                onValueChange = { value = it },
                min = 0f,
                max = 100f,
                step = 1f,
                marks = mapOf(0f to "0", 50f to "50", 100f to "100"),
                snapToMarks = true,
                modifier = Modifier.testTag("slider"),
            )
        }
        onNodeWithTag("slider").performTouchInput { click(Offset(width * 0.45f, center.y)) }
        runOnIdle { assertEquals(50f, value) }
    }

    @Test
    fun sliderDisabledIgnoresClicks() = runComposeUiTest {
        var value by mutableStateOf(20f)
        setNContent {
            NSlider(
                value = value,
                onValueChange = { value = it },
                disabled = true,
                modifier = Modifier.testTag("slider"),
            )
        }
        onNodeWithTag("slider").performTouchInput { click(Offset(right - 1f, center.y)) }
        runOnIdle { assertEquals(20f, value) }
    }

    @Test
    fun sliderPressSelectsAnOffGridMarkBeforeRelease() = runComposeUiTest {
        val events = mutableListOf<String>()
        setNContent {
            NSlider(
                0f, { events += "value $it" }, Modifier.testTag("slider"),
                step = 20f, marks = mapOf(50f to "Middle"),
                onDragStart = { events += "start" }, onDragEnd = { events += "end" },
            )
        }
        val rail = onNodeWithTag("slider")
        rail.performMouseInput {
            moveTo(center)
            press(MouseButton.Secondary)
            release(MouseButton.Secondary)
        }
        runOnIdle { assertTrue(events.isEmpty()) }
        rail.performMouseInput { press(MouseButton.Primary) }
        runOnIdle { assertEquals(listOf("start", "value 50.0"), events) }
        rail.performMouseInput { release(MouseButton.Primary) }
        runOnIdle { assertEquals(listOf("start", "value 50.0", "end"), events) }
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0f, 0f..100f)))
            .assertExists()
    }

    @Test
    fun rangeSliderKeepsThePressedHandleWhenDraggingAcrossAnother() = runComposeUiTest {
        var first by mutableStateOf(0f)
        var second by mutableStateOf(80f)
        setNContent {
            NSlider(first, { first = it }, Modifier.testTag("range"), secondValue = second, onSecondValueChange = { second = it })
        }
        onNodeWithTag("range").performTouchInput {
            down(Offset(0f, center.y))
            moveTo(Offset(right - 1f, center.y))
            up()
        }
        runOnIdle { assertEquals(100f to 80f, first to second) }
    }

    @Test
    fun sliderArrowsVisitRestrictedMarksOnTheFocusedRangeHandle() = runComposeUiTest {
        val changes = mutableListOf<Float>()
        var second by mutableStateOf(70f)
        setNContent {
            NSlider(
                20f, { error("The first handle moved") }, Modifier.testTag("range"),
                secondValue = second, onSecondValueChange = { second = it; changes += it },
                marks = mapOf(30f to "Low", 70f to "High"), snapToMarks = true, reverse = true,
            )
        }
        val secondHandle = onNode(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(70f, 0f..100f),
        ))
        secondHandle.performSemanticsAction(SemanticsActions.RequestFocus)
        secondHandle.assertIsFocused()
        val rail = onNodeWithTag("range")
        rail.performKeyInput { pressKey(Key.DirectionRight) }
        runOnIdle { assertEquals(listOf(30f), changes) }
        rail.performKeyInput { pressKey(Key.DirectionRight) }
        rail.performKeyInput { pressKey(Key.DirectionUp) }
        runOnIdle { assertEquals(listOf(30f, 70f), changes) }
    }

    @Test
    fun verticalReversedSliderUsesMarksBetweenNumericSteps() = runComposeUiTest {
        var value by mutableStateOf(0.4f)
        setNContent {
            NSlider(
                value, { value = it }, Modifier.height(140.dp).testTag("slider"),
                max = 1f, step = 0.2f, marks = mapOf(0.45f to "Mark"), vertical = true, reverse = true,
            )
        }
        onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            .performSemanticsAction(SemanticsActions.RequestFocus)
        val rail = onNodeWithTag("slider")
        rail.performKeyInput { pressKey(Key.DirectionDown) }
        runOnIdle { assertEquals(0.45f, value) }
        rail.performKeyInput { pressKey(Key.DirectionRight) }
        runOnIdle { assertEquals(0.6f, value) }
        rail.performKeyInput { pressKey(Key.DirectionUp) }
        runOnIdle { assertEquals(0.45f, value) }
    }

    @Test
    fun sliderCannotMoveWithZeroStepOrAnEmptyRestrictedMarkSet() = runComposeUiTest {
        var marksOnly by mutableStateOf(false)
        val changes = mutableListOf<Float>()
        setNContent {
            NSlider(40f, { changes += it }, Modifier.testTag("slider"), step = if (marksOnly) 1f else 0f, snapToMarks = marksOnly)
        }
        val rail = onNodeWithTag("slider")
        rail.performTouchInput { click(Offset(right - 1f, center.y)) }
        rail.performKeyInput { pressKey(Key.DirectionRight) }
        runOnIdle { marksOnly = true }
        rail.performTouchInput { click(Offset(1f, center.y)) }
        rail.performKeyInput { pressKey(Key.DirectionLeft) }
        runOnIdle { assertTrue(changes.isEmpty()) }
    }

    @Test
    fun disablingSliderKeyboardPreservesPointerSelection() = runComposeUiTest {
        var value by mutableStateOf(0f)
        val changes = mutableListOf<Float>()
        setNContent {
            NSlider(
                value, { value = it; changes += it }, Modifier.testTag("slider"),
                max = 0.5f, step = 0.1f, keyboard = false,
            )
        }
        val rail = onNodeWithTag("slider")
        rail.performTouchInput { click(Offset(width / 2f, center.y)) }
        rail.performKeyInput { pressKey(Key.DirectionLeft) }
        runOnIdle { assertEquals(listOf(0.3f), changes) }
    }

    @Test
    fun sliderAccessibilityAdjustsAnExtraHandleWithNoSecondValue() = runComposeUiTest {
        var extras by mutableStateOf(listOf(20f, 65f))
        var disabled by mutableStateOf(false)
        setNContent {
            NSlider(
                0f, { error("The first handle moved") }, extraValues = extras, onExtraValuesChange = { extras = it },
                step = 10f, disabled = disabled,
            )
        }
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(65f, 0f..100f, 9)))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(84f) }
        runOnIdle {
            assertEquals(listOf(20f, 80f), extras)
            disabled = true
        }
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(80f, 0f..100f, 9)))
            .assertIsNotEnabled().assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetProgress))
    }

    @Test
    fun rateClickSelectsStarCount() = runComposeUiTest {
        var value by mutableStateOf(0)
        setNContent {
            NRate(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.testTag("rate"),
            )
        }
        onNodeWithTag("rate").performTouchInput { click(Offset(62.dp.toPx(), center.y)) }
        runOnIdle { assertEquals(3, value) }
    }

    @Test
    fun rateClearableResetsOnSameStar() = runComposeUiTest {
        var value by mutableStateOf(0)
        setNContent {
            NRate(
                value = value,
                onValueChange = { value = it },
                clearable = true,
                modifier = Modifier.testTag("rate"),
            )
        }
        onNodeWithTag("rate").performTouchInput { click(Offset(62.dp.toPx(), center.y)) }
        runOnIdle { assertEquals(3, value) }
        onNodeWithTag("rate").performTouchInput { click(Offset(62.dp.toPx(), center.y)) }
        runOnIdle { assertEquals(0, value) }
    }

    @Test
    fun ratePreciseSelectsHalfStar() = runComposeUiTest {
        var value by mutableStateOf(0f)
        setNContent {
            NRatePrecise(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.testTag("rate"),
            )
        }
        onNodeWithTag("rate").performTouchInput { click(Offset(80.dp.toPx(), center.y)) }
        runOnIdle { assertEquals(3.5f, value) }
    }

    @Test
    fun rateGapAndTouchSelectionDoNotReportMouseHover() = runComposeUiTest {
        val selections = mutableListOf<Float>()
        val previews = mutableListOf<Float?>()
        setNContent {
            NRatePrecise(0f, { selections += it }, Modifier.testTag("rate"), onHoverValueChange = { previews += it })
        }
        onNodeWithTag("rate").performTouchInput {
            click(Offset(23.dp.toPx(), center.y))
            click(Offset(28.dp.toPx(), center.y))
            click(Offset(44.dp.toPx(), center.y))
        }
        runOnIdle {
            assertEquals(listOf(1.5f, 2f), selections)
            assertTrue(previews.isEmpty())
        }
    }

    @Test
    fun clearingAHalfRatingEndsPreviewUntilEnteringAnotherStar() = runComposeUiTest {
        var value by mutableStateOf(1.5f)
        val previews = mutableListOf<Float?>()
        setNContent {
            NRatePrecise(
                value, { value = it }, Modifier.testTag("rate"), clearable = true,
                onHoverValueChange = { previews += it },
            )
        }
        val rate = onNodeWithTag("rate")
        rate.performMouseInput {
            moveTo(Offset(28.dp.toPx(), center.y))
            moveTo(Offset(29.dp.toPx(), center.y))
            press(MouseButton.Primary)
            release(MouseButton.Primary)
            moveTo(Offset(43.dp.toPx(), center.y))
        }
        runOnIdle {
            assertEquals(0f, value)
            assertEquals(listOf(1.5f, null), previews)
        }
        rate.performMouseInput { moveTo(Offset(53.dp.toPx(), center.y)) }
        runOnIdle { assertEquals(listOf(1.5f, null, 2.5f), previews) }
    }

    @Test
    fun rateKeyboardStopsAtBoundaryAndReadonlyRemovesAdjustment() = runComposeUiTest {
        var readonly by mutableStateOf(false)
        var value by mutableStateOf(4.5f)
        val changes = mutableListOf<Float>()
        setNContent {
            NRatePrecise(value, { value = it; changes += it }, Modifier.testTag("rate"), readonly = readonly)
        }
        val rate = onNodeWithTag("rate")
        rate.performSemanticsAction(SemanticsActions.RequestFocus)
        rate.performKeyInput { pressKey(Key.DirectionRight) }
        runOnIdle { assertEquals(listOf(5f), changes) }
        rate.performKeyInput { pressKey(Key.DirectionRight) }
        runOnIdle { readonly = true }
        rate.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetProgress))
        rate.performTouchInput { click(Offset(1.dp.toPx(), center.y)) }
        runOnIdle { assertEquals(listOf(5f), changes) }
    }

    @Test
    fun readonlyRateDropsTheLivePreviewAndIgnoresNewHover() = runComposeUiTest {
        val previews = mutableListOf<Float?>()
        var readonly by mutableStateOf(false)
        setNContent {
            NRatePrecise(
                2f, { error("Readonly rate changed") }, Modifier.testTag("rate"), readonly = readonly,
                onHoverValueChange = { previews += it },
            )
        }
        val rate = onNodeWithTag("rate")
        rate.performMouseInput { moveTo(Offset(54.dp.toPx(), center.y)) }
        runOnIdle {
            assertEquals(listOf<Float?>(2.5f), previews)
            readonly = true
        }
        rate.performMouseInput { moveTo(Offset(80.dp.toPx(), center.y)) }
        rate.performTouchInput { click(Offset(80.dp.toPx(), center.y)) }
        runOnIdle { assertEquals(listOf(2.5f, null), previews) }
    }

    @Test
    fun integerRateKeyboardCommitsWholeStarsWhenHalfPreviewIsEnabled() = runComposeUiTest {
        var value by mutableStateOf(2)
        setNContent { NRate(value, { value = it }, Modifier.testTag("rate"), allowHalf = true) }
        val rate = onNodeWithTag("rate")
        rate.performSemanticsAction(SemanticsActions.RequestFocus)
        rate.performKeyInput { pressKey(Key.DirectionUp) }
        runOnIdle { assertEquals(3, value) }
    }

    @Test
    fun rateDisabledIgnoresClicks() = runComposeUiTest {
        var value by mutableStateOf(2)
        setNContent {
            NRate(
                value = value,
                onValueChange = { value = it },
                disabled = true,
                modifier = Modifier.testTag("rate"),
            )
        }
        onNodeWithTag("rate").performTouchInput { click(Offset(62.dp.toPx(), center.y)) }
        runOnIdle { assertEquals(2, value) }
    }
}
