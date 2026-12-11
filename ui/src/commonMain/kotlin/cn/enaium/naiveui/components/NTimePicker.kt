package cn.enaium.naiveui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.enaium.naiveui.internal.NPlacement
import cn.enaium.naiveui.internal.NPopoverSurface
import cn.enaium.naiveui.internal.NScrollbar
import cn.enaium.naiveui.internal.nClickable
import cn.enaium.naiveui.theme.LocalNLocale
import cn.enaium.naiveui.theme.LocalNTheme
import cn.enaium.naiveui.theme.NSize
import cn.enaium.naiveui.theme.NStatus
import cn.enaium.naiveui.theme.nSize
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/** Footer actions supported by [NTimePicker]. */
enum class NTimePickerAction { Now, Clear, Confirm }

/** Imperative handle for focusing and blurring a time picker. */
class NTimePickerController internal constructor() {
    internal var request by mutableStateOf<Boolean?>(null)

    fun focus() {
        request = true
    }

    fun blur() {
        request = false
    }
}

@Composable
fun rememberNTimePickerController(): NTimePickerController = remember { NTimePickerController() }

private fun nTimeValues(step: Int, count: Int): List<Int> {
    val safeStep = step.coerceAtLeast(1)
    return (0 until count step safeStep).toList()
}

private fun nTimePad(value: Int): String = value.toString().padStart(2, '0')

internal fun nTimeAllowed(
    time: LocalTime,
    isHourDisabled: ((Int) -> Boolean)?,
    isMinuteDisabled: ((Int) -> Boolean)?,
    isSecondDisabled: ((Int) -> Boolean)?,
): Boolean = isHourDisabled?.invoke(time.hour) != true &&
    isMinuteDisabled?.invoke(time.minute) != true && isSecondDisabled?.invoke(time.second) != true

@Composable
private fun NTimeColumn(
    values: List<Int>,
    selected: Int,
    label: (Int) -> String,
    enabled: Boolean,
    isDisabled: (Int) -> Boolean,
    height: Dp,
    width: Dp,
    onSelect: (Int) -> Unit,
) {
    val theme = LocalNTheme.current
    val scrollState = androidx.compose.foundation.rememberScrollState()
    val density = LocalDensity.current
    val itemHeight = 30.dp
    LaunchedEffect(selected, values) {
        val index = values.indexOf(selected)
        if (index >= 0) {
            val viewport = with(density) { height.toPx() }
            val itemPx = with(density) { itemHeight.toPx() }
            val topSpacer = with(density) { 4.dp.toPx() }
            val target = topSpacer + itemPx * index - viewport / 2f + itemPx / 2f
            scrollState.scrollTo(target.toInt().coerceAtLeast(0))
        }
    }
    Box(Modifier.width(width).height(height)) {
        NScrollbar(Modifier.fillMaxSize(), scrollState = scrollState) {
            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(4.dp))
                values.forEach { value ->
                    val active = value == selected
                    val itemDisabled = !enabled || isDisabled(value)
                    val interaction = remember(value, itemDisabled) { MutableInteractionSource() }
                    val hovered by interaction.collectIsHoveredAsState()
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(itemHeight)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                            .clip(RoundedCornerShape(theme.borderRadius))
                            .background(
                                when {
                                    active -> theme.colors.primary.copy(alpha = if (theme.isDark) 0.3f else 0.12f)
                                    hovered && !itemDisabled -> theme.colors.hover
                                    else -> Color.Transparent
                                },
                            )
                            .hoverable(interaction, enabled = !itemDisabled)
                            .nClickable(interaction, enabled = !itemDisabled) { onSelect(value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        NText(
                            label(value),
                            size = 13.sp,
                            color = when {
                                itemDisabled -> theme.colors.textDisabled
                                active -> theme.colors.primary
                                else -> theme.colors.text2
                            },
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(72.dp))
            }
        }
    }
}

/**
 * The hour/minute/second columns shared by [NTimePicker] and [NDatePicker].
 * Values outside [hourStep]/[minuteStep]/[secondStep] are omitted.
 */
@Composable
internal fun NTimeColumns(
    hour: Int,
    minute: Int,
    second: Int,
    hourStep: Int,
    minuteStep: Int,
    secondStep: Int,
    showSeconds: Boolean,
    use12Hours: Boolean,
    modifier: Modifier = Modifier,
    columnHeight: Dp = 200.dp,
    enabled: Boolean = true,
    isHourDisabled: (Int) -> Boolean = { false },
    isMinuteDisabled: (Int) -> Boolean = { false },
    isSecondDisabled: (Int) -> Boolean = { false },
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    onSecondChange: (Int) -> Unit,
) {
    val locale = LocalNLocale.current
    val hours = nTimeValues(hourStep, 24)
    val minutes = nTimeValues(minuteStep, 60)
    val seconds = nTimeValues(secondStep, 60)
    val isPm = hour >= 12

    fun hourForPeriod(period: Int): Int? {
        val target = hour % 12 + period * 12
        if (target in hours) return target.takeUnless(isHourDisabled)
        return hours.firstOrNull { it / 12 == period && !isHourDisabled(it) }
    }

    Row(modifier, verticalAlignment = Alignment.Top) {
        NTimeColumn(
            values = if (use12Hours) hours.filter { (it >= 12) == isPm } else hours,
            selected = hour,
            label = { if (use12Hours) ((it + 11) % 12 + 1).toString() else nTimePad(it) },
            enabled = enabled,
            isDisabled = isHourDisabled,
            height = columnHeight,
            width = 48.dp,
            onSelect = onHourChange,
        )
        NTimeDivider(columnHeight)
        NTimeColumn(
            values = minutes,
            selected = minute,
            label = { nTimePad(it) },
            enabled = enabled,
            isDisabled = isMinuteDisabled,
            height = columnHeight,
            width = 48.dp,
            onSelect = onMinuteChange,
        )
        if (showSeconds) {
            NTimeDivider(columnHeight)
            NTimeColumn(
                values = seconds,
                selected = second,
                label = { nTimePad(it) },
                enabled = enabled,
                isDisabled = isSecondDisabled,
                height = columnHeight,
                width = 48.dp,
                onSelect = onSecondChange,
            )
        }
        if (use12Hours) {
            NTimeDivider(columnHeight)
            NTimeColumn(
                values = listOf(0, 1),
                selected = if (isPm) 1 else 0,
                label = { if (it == 0) locale.date.am else locale.date.pm },
                enabled = enabled,
                isDisabled = { hourForPeriod(it) == null },
                height = columnHeight,
                width = 50.dp,
                onSelect = { period -> hourForPeriod(period)?.let(onHourChange) },
            )
        }
    }
}

@Composable
private fun NTimeDivider(height: Dp) {
    val theme = LocalNTheme.current
    Box(Modifier.width(1.dp).height(height).background(theme.colors.divider))
}

@Composable
private fun NTimeActions(
    actions: Set<NTimePickerAction>,
    confirmEnabled: Boolean,
    nowEnabled: Boolean,
    onClear: () -> Unit,
    onNow: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (actions.isEmpty()) return
    val locale = LocalNLocale.current
    NPanelFooter {
        if (NTimePickerAction.Clear in actions) {
            NPanelFooterButton(locale.date.clear, onClick = onClear)
        }
        if (NTimePickerAction.Now in actions) {
            NPanelFooterButton(locale.date.now, enabled = nowEnabled, onClick = onNow)
        }
        if (NTimePickerAction.Confirm in actions) {
            NPanelFooterButton(locale.confirm, enabled = confirmEnabled, primary = true, onClick = onConfirm)
        }
    }
}

/**
 * Time picker with scrollable hour, minute and second columns.
 *
 * Column clicks update the value immediately, like naive-ui. The footer actions
 * default to Now and Confirm; pass an explicit empty set to hide the footer.
 */
@Composable
fun NTimePicker(
    value: LocalTime?,
    onValueChange: (LocalTime?) -> Unit,
    modifier: Modifier = Modifier,
    format: String? = null,
    hourStep: Int = 1,
    minuteStep: Int = 1,
    secondStep: Int = 1,
    disabled: Boolean = false,
    clearable: Boolean = true,
    size: NSize? = null,
    placeholder: String? = null,
    use12Hours: Boolean = false,
    showSeconds: Boolean = true,
    isHourDisabled: ((Int) -> Boolean)? = null,
    isMinuteDisabled: ((Int) -> Boolean)? = null,
    isSecondDisabled: ((Int) -> Boolean)? = null,
    actions: Set<NTimePickerAction>? = null,
    status: NStatus? = null,
    timeZone: TimeZone? = null,
    onClear: (() -> Unit)? = null,
    onConfirm: ((LocalTime) -> Unit)? = null,
    onFocus: (() -> Unit)? = null,
    onBlur: (() -> Unit)? = null,
    controller: NTimePickerController? = null,
    formattedValue: String? = null,
    onFormattedValueChange: ((String?) -> Unit)? = null,
) {
    val locale = LocalNLocale.current
    val zone = timeZone ?: remember { TimeZone.currentSystemDefault() }
    val pattern = format ?: if (showSeconds) "HH:mm:ss" else "HH:mm"
    val secondVisible = format?.contains('s') ?: showSeconds
    val resolvedSize = nSize(size)
    val resolvedActions = actions ?: setOf(NTimePickerAction.Now, NTimePickerAction.Confirm)
    var visible by remember { mutableStateOf(false) }
    var draft by remember(visible, value, zone) {
        val seed = value ?: Clock.System.now().toLocalDateTime(zone).let { LocalTime(it.hour, it.minute, it.second) }
        mutableStateOf(seed)
    }

    fun allowed(time: LocalTime) = nTimeAllowed(time, isHourDisabled, isMinuteDisabled, isSecondDisabled)

    fun formatted(time: LocalTime?): String? =
        time?.let { nDateFormat(null, it, pattern, locale.date) }

    fun emitValue(time: LocalTime?) {
        onValueChange(time)
        onFormattedValueChange?.invoke(formatted(time))
    }

    fun selectTime(time: LocalTime) {
        draft = time
        if (allowed(time)) emitValue(time)
    }

    fun closePopup() {
        val wasVisible = visible
        visible = false
        if (wasVisible) onBlur?.invoke()
    }

    if (controller != null) {
        LaunchedEffect(controller.request) {
            val request = controller.request
            if (request != null) {
                controller.request = null
                if (request) {
                    if (!visible && !disabled) {
                        visible = true
                        onFocus?.invoke()
                    }
                } else if (visible) {
                    closePopup()
                }
            }
        }
    }

    Box(modifier) {
        NDateInputTrigger(
            text = formattedValue ?: formatted(value),
            placeholder = placeholder ?: locale.date.selectTime,
            disabled = disabled,
            size = resolvedSize,
            clearable = clearable,
            status = status,
            onClick = {
                if (visible) closePopup() else {
                    visible = true
                    onFocus?.invoke()
                }
            },
            onClear = {
                emitValue(null)
                onClear?.invoke()
                closePopup()
            },
        )
        NPopoverSurface(
            visible = visible && !disabled,
            onDismiss = { closePopup() },
            placement = NPlacement.BottomStart,
            padding = PaddingValues(0.dp),
        ) {
            val columnCount = if (secondVisible) 3 else 2
            val timeWidth = 48.dp * columnCount + 1.dp * (columnCount - 1) +
                if (use12Hours) 51.dp else 0.dp
            Column(Modifier.padding(12.dp).width(timeWidth)) {
                NTimeColumns(
                    hour = draft.hour,
                    minute = draft.minute,
                    second = draft.second,
                    hourStep = hourStep,
                    minuteStep = minuteStep,
                    secondStep = secondStep,
                    showSeconds = secondVisible,
                    use12Hours = use12Hours,
                    columnHeight = 200.dp,
                    isHourDisabled = isHourDisabled ?: { false },
                    isMinuteDisabled = isMinuteDisabled ?: { false },
                    isSecondDisabled = isSecondDisabled ?: { false },
                    onHourChange = { selectTime(LocalTime(it, draft.minute, draft.second, draft.nanosecond)) },
                    onMinuteChange = { selectTime(LocalTime(draft.hour, it, draft.second, draft.nanosecond)) },
                    onSecondChange = { selectTime(LocalTime(draft.hour, draft.minute, it, draft.nanosecond)) },
                )
                NTimeActions(
                    actions = resolvedActions,
                    confirmEnabled = allowed(draft),
                    nowEnabled = NTimePickerAction.Now !in resolvedActions ||
                        allowed(Clock.System.now().toLocalDateTime(zone).time),
                    onClear = {
                        emitValue(null)
                        onClear?.invoke()
                        closePopup()
                    },
                    onNow = {
                        val current = Clock.System.now().toLocalDateTime(zone).time
                        if (allowed(current)) {
                            emitValue(current)
                            closePopup()
                        }
                    },
                    onConfirm = {
                        if (allowed(draft)) {
                            emitValue(draft)
                            onConfirm?.invoke(draft)
                            closePopup()
                        }
                    },
                )
            }
        }
    }
}
