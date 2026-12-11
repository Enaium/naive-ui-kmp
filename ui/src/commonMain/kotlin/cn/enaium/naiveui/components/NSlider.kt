package cn.enaium.naiveui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.enaium.naiveui.theme.LocalNTheme
import cn.enaium.naiveui.theme.NSize
import cn.enaium.naiveui.theme.nSize
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

private fun NSize.sliderHandle(): Dp = when (this) {
    NSize.Tiny -> 14.dp
    NSize.Small -> 16.dp
    NSize.Medium -> 18.dp
    NSize.Large -> 22.dp
}

private fun defaultSliderFormat(value: Float): String {
    val rounded = (value * 100f).roundToInt() / 100f
    return if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
}

private class SliderSelection(
    val min: Float,
    val max: Float,
    val step: Float,
    val marks: Set<Float>,
    val marksOnly: Boolean,
) {
    private val scale = step.toString().lowercase().let { text ->
        val fractionDigits = text.substringBefore('e').substringAfter('.', "").trimEnd('0').length
        val exponent = text.substringAfter('e', "0").toInt()
        10.0.pow((fractionDigits - exponent).coerceAtLeast(0))
    }

    // ProgressBarRangeInfo describes equally spaced steps. A rail with off-grid marks is irregular.
    val semanticsSteps = if (marksOnly || step <= 0f) 0 else {
        val intervals = (max - min) / step
        if (intervals >= 1f && intervals % 1f == 0f && marks.all { (it - min) / step % 1f == 0f }) {
            intervals.toInt() - 1
        } else 0
    }

    fun clamp(value: Float): Float = minOf(max, maxOf(min, value))

    private fun roundToPrecision(value: Double): Double =
        kotlin.math.sign(value) * floor(abs(value) * scale + 0.5) / scale

    fun nearest(point: Float, current: Float): Float {
        if (!marksOnly && step <= 0f) return current
        val grid = if (marksOnly) current else {
            val index = floor(((point - min) / step).toDouble() + 0.5)
            roundToPrecision(min + index * step).toFloat()
        }
        val mark = marks.minByOrNull { abs(it - point) }
        return clamp(if (mark != null && abs(mark - point) <= abs(grid - point)) mark else grid)
    }

    fun adjacent(current: Float, direction: Int): Float {
        if (!marksOnly && step <= 0f) return current
        var next: Float? = null
        if (!marksOnly) {
            val position = roundToPrecision(current.toDouble() / step)
            val lower = floor(position)
            val index = if (direction > 0) lower + 1 else if (position == lower) lower - 1 else lower
            next = roundToPrecision(index * step).toFloat()
        }
        for (mark in marks) {
            if ((mark - current) * direction > 0 && (next == null || abs(mark - current) < abs(next - current))) {
                next = mark
            }
        }
        return clamp(next ?: current)
    }
}

/**
 * Slider with custom drawn rail, handle and marks.
 *
 * Range mode is enabled by supplying [secondValue] together with
 * [onSecondValueChange]. Additional handles can be added through [extraValues]
 * and [onExtraValuesChange]. Values snap to [step], or to the nearest mark when
 * [snapToMarks] is set. [thumb] and [markContent] replace the default handle and
 * mark label rendering.
 */
@Composable
fun NSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    min: Float = 0f,
    max: Float = 100f,
    step: Float = 1f,
    vertical: Boolean = false,
    disabled: Boolean = false,
    showTooltip: Boolean = false,
    tooltipFormatter: ((Float) -> String)? = null,
    marks: Map<Float, String>? = null,
    size: NSize? = null,
    secondValue: Float? = null,
    onSecondValueChange: ((Float) -> Unit)? = null,
    reverse: Boolean = false,
    snapToMarks: Boolean = false,
    keyboard: Boolean = true,
    onDragStart: (() -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null,
    tooltip: Boolean = true,
    thumb: (@Composable (value: Float) -> Unit)? = null,
    markContent: (@Composable (value: Float, active: Boolean) -> Unit)? = null,
    extraValues: List<Float> = emptyList(),
    onExtraValuesChange: ((List<Float>) -> Unit)? = null,
) {
    val theme = LocalNTheme.current
    val colors = theme.colors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val handle = nSize(size).sliderHandle()
    val handlePx = with(density) { handle.toPx() }
    val railThickness = 4.dp
    val railPx = with(density) { railThickness.toPx() }
    val labelStyle = theme.typography.body.copy(
        color = colors.text3,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
    )
    val markActiveStyle = labelStyle.copy(color = colors.text2)

    val markLabels = marks ?: emptyMap()
    val maxLabelWidthPx = remember(markLabels, theme) {
        markLabels.values.maxOfOrNull { measurer.measure(it, labelStyle).size.width } ?: 0
    }
    val labelArea = if (markContent != null) 96.dp else with(density) { maxLabelWidthPx.toDp() }
    val marksArea = 22.dp
    val tooltipInset = if (!vertical && showTooltip && tooltip) 34.dp else 0.dp
    val tooltipInsetPx = with(density) { tooltipInset.toPx() }
    val canvasWidth = if (vertical && markLabels.isNotEmpty()) handle + labelArea + 14.dp else handle
    val horizontalHeight = tooltipInset + handle + if (markLabels.isNotEmpty()) marksArea else 0.dp

    val selection = remember(min, max, step, markLabels, snapToMarks) {
        SliderSelection(min, max, step, markLabels.keys, snapToMarks)
    }
    val handles = buildList {
        add(selection.clamp(value))
        secondValue?.let { add(selection.clamp(it)) }
        extraValues.forEach { add(selection.clamp(it)) }
    }
    val focusRequesters = remember(handles.size) { List(handles.size) { FocusRequester() } }
    val enabled = !disabled
    val range = handles.size > 1
    val fillLow = if (range) handles.min() else min
    val fillHigh = if (range) handles.max() else handles[0]

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var focusedHandle by remember { mutableStateOf(-1) }
    var dragging by remember { mutableStateOf(false) }
    var draggedHandle by remember { mutableStateOf(0) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val hasSecond by rememberUpdatedState(secondValue != null)
    val currentHandles by rememberUpdatedState(handles)
    val currentExtras by rememberUpdatedState(extraValues)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnSecondValueChange by rememberUpdatedState(onSecondValueChange)
    val latestOnExtraValuesChange by rememberUpdatedState(onExtraValuesChange)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestFormatter by rememberUpdatedState(tooltipFormatter)

    fun fractionOf(v: Float): Float {
        val span = max - min
        val raw = if (span > 0f) ((v - min) / span).coerceIn(0f, 1f) else 0f
        return if (reverse) 1f - raw else raw
    }

    fun valueAt(position: Offset): Float {
        val width = canvasSize.width.toFloat()
        val height = canvasSize.height.toFloat()
        val raw = if (vertical) {
            val available = (height - handlePx).coerceAtLeast(1f)
            1f - (position.y - handlePx / 2f) / available
        } else {
            val available = (width - handlePx).coerceAtLeast(1f)
            (position.x - handlePx / 2f) / available
        }
        val fraction = if (reverse) 1f - raw else raw
        return min + fraction * (max - min)
    }

    fun commit(target: Int, next: Float): Boolean {
        if (next == currentHandles.getOrNull(target)) return false
        when {
            target == 0 -> latestOnValueChange(next)
            target == 1 && hasSecond -> (latestOnSecondValueChange ?: return false)(next)
            else -> {
                val index = target - if (hasSecond) 2 else 1
                val callback = latestOnExtraValuesChange ?: return false
                val extras = currentExtras.toMutableList()
                extras[index] = next
                callback(extras)
            }
        }
        return true
    }

    val pointerModifiers = if (enabled) {
        Modifier.pointerInput(selection, vertical, reverse, handlePx, focusRequesters) {
            awaitEachGesture {
                val down = awaitFirstDown()
                if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                val point = valueAt(down.position)
                val target = currentHandles.indices.minBy { abs(point - currentHandles[it]) }
                down.consume()
                focusRequesters[target].requestFocus()
                draggedHandle = target
                dragging = true
                try {
                    latestOnDragStart?.invoke()
                    commit(target, selection.nearest(point, currentHandles[target]))
                    drag(down.id) { change ->
                        commit(target, selection.nearest(valueAt(change.position), currentHandles[target]))
                        change.consume()
                    }
                } finally {
                    dragging = false
                    latestOnDragEnd?.invoke()
                }
            }
        }
    } else Modifier

    fun handleKeys(index: Int): Modifier = if (enabled && keyboard) {
        Modifier.onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
            val current = currentHandles[index]
            val direction = when (event.key) {
                Key.DirectionRight -> if (!vertical && reverse) -1 else 1
                Key.DirectionLeft -> if (!vertical && reverse) 1 else -1
                Key.DirectionUp -> if (vertical && reverse) -1 else 1
                Key.DirectionDown -> if (vertical && reverse) 1 else -1
                else -> 0
            }
            val next = if (direction != 0) selection.adjacent(current, direction) else {
                val target = when (event.key) {
                    Key.MoveHome -> min
                    Key.MoveEnd -> max
                    Key.PageUp -> current + (max - min) / 10f
                    Key.PageDown -> current - (max - min) / 10f
                    else -> return@onKeyEvent false
                }
                selection.nearest(target, current)
            }
            commit(index, next)
            true
        }
    } else Modifier

    val sizeModifier = if (vertical) {
        Modifier.fillMaxHeight().heightIn(min = 120.dp).width(canvasWidth)
    } else {
        Modifier.fillMaxWidth().height(horizontalHeight)
    }

    Box(
        modifier.then(sizeModifier).onSizeChanged { canvasSize = it }.hoverable(interaction).then(pointerModifiers),
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        Canvas(Modifier.fillMaxSize()) {
        val width = this.size.width
        val height = this.size.height
        val alpha = if (disabled) theme.opacityDisabled else 1f
        val railColor = colors.rail.copy(alpha = colors.rail.alpha * alpha)
        val fillColor = colors.primary.copy(alpha = alpha)
        val trackCenter = handlePx / 2f
        val trackLength = (if (vertical) height - handlePx else width - handlePx).coerceAtLeast(0f)
        val centerY = if (vertical) height / 2f else tooltipInsetPx + trackCenter

        fun positionFor(v: Float): Float {
            val fraction = fractionOf(v)
            return if (vertical) {
                height - trackCenter - fraction * trackLength
            } else {
                trackCenter + fraction * trackLength
            }
        }

        // Rail.
        if (vertical) {
            drawRoundRect(
                color = railColor,
                topLeft = Offset(trackCenter - railPx / 2f, trackCenter),
                size = Size(railPx, trackLength),
                cornerRadius = CornerRadius(railPx / 2f),
            )
        } else {
            drawRoundRect(
                color = railColor,
                topLeft = Offset(trackCenter, centerY - railPx / 2f),
                size = Size(trackLength, railPx),
                cornerRadius = CornerRadius(railPx / 2f),
            )
        }

        // Fill.
        val lowPos = positionFor(fillLow)
        val highPos = positionFor(fillHigh)
        val fillStart = minOf(lowPos, highPos)
        val fillEnd = maxOf(lowPos, highPos)
        if (handles.size <= 2 && fillEnd > fillStart) {
            if (vertical) {
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(trackCenter - railPx / 2f, fillStart),
                    size = Size(railPx, fillEnd - fillStart),
                    cornerRadius = CornerRadius(railPx / 2f),
                )
            } else {
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(fillStart, centerY - railPx / 2f),
                    size = Size(fillEnd - fillStart, railPx),
                    cornerRadius = CornerRadius(railPx / 2f),
                )
            }
        }

        // Marks.
        if (markLabels.isNotEmpty()) {
            markLabels.forEach { (markValue, label) ->
                val active = handles.size <= 2 && markValue in fillLow..fillHigh
                val pos = positionFor(markValue)
                val dotColor = if (active) fillColor else colors.card
                val dotBorder = if (active) fillColor else railColor
                val center = if (vertical) Offset(trackCenter, pos) else Offset(pos, centerY)
                drawCircle(dotColor, radius = 4.dp.toPx(), center = center)
                drawCircle(dotBorder, radius = 4.dp.toPx(), center = center, style = Stroke(2.dp.toPx()))
                if (markContent == null) {
                    val layout = measurer.measure(label, if (active) markActiveStyle else labelStyle)
                    if (vertical) {
                        drawText(
                            layout,
                            topLeft = Offset(
                                trackCenter + handlePx / 2f + 6.dp.toPx(),
                                pos - layout.size.height / 2f,
                            ),
                        )
                    } else {
                        drawText(
                            layout,
                            topLeft = Offset(
                                pos - layout.size.width / 2f,
                                tooltipInsetPx + handlePx + 2.dp.toPx(),
                            ),
                        )
                    }
                }
            }
        }

        // Handles.
        fun drawHandle(v: Float, isActiveHandle: Boolean) {
            val center = if (vertical) {
                Offset(trackCenter, positionFor(v))
            } else {
                Offset(positionFor(v), centerY)
            }
            if (isActiveHandle && enabled) {
                drawCircle(
                    color = colors.primary.copy(alpha = 0.2f),
                    radius = handlePx / 2f + 4.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
            drawCircle(
                color = Color.Black.copy(alpha = 0.2f * alpha),
                radius = handlePx / 2f + 1.dp.toPx(),
                center = center,
            )
            drawCircle(
                color = if (disabled) colors.base.copy(alpha = 0.8f) else Color.White,
                radius = handlePx / 2f,
                center = center,
            )
        }
        if (thumb == null) {
            handles.forEachIndexed { index, handleValue ->
                drawHandle(handleValue, index == focusedHandle)
            }
        }

        // Tooltip.
        val tooltipValue: Float? = when {
            range -> if (dragging && tooltip) currentHandles.getOrNull(draggedHandle) else null
            tooltip && (showTooltip || ((dragging || hovered || focusedHandle == 0) && enabled)) -> handles[0]
            else -> null
        }
        if (tooltipValue != null) {
            val text = latestFormatter?.invoke(tooltipValue) ?: defaultSliderFormat(tooltipValue)
            val layout = measurer.measure(
                text,
                TextStyle(color = Color.White, fontSize = 12.sp, fontFamily = theme.typography.fontFamily),
            )
            val paddingX = 8.dp.toPx()
            val paddingY = 4.dp.toPx()
            val boxWidth = layout.size.width + paddingX * 2
            val boxHeight = layout.size.height + paddingY * 2
            val pos = positionFor(tooltipValue)
            val anchorX = if (vertical) trackCenter else pos
            val anchorY = if (vertical) pos else centerY
            val left = if (vertical) {
                anchorX + handlePx / 2f + 8.dp.toPx()
            } else {
                (anchorX - boxWidth / 2f).coerceIn(0f, (width - boxWidth).coerceAtLeast(0f))
            }
            val top = if (vertical) {
                (anchorY - boxHeight / 2f).coerceIn(
                    0f,
                    (height - boxHeight).coerceAtLeast(0f),
                )
            } else {
                anchorY - handlePx / 2f - 8.dp.toPx() - boxHeight
            }
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.85f),
                topLeft = Offset(left, top),
                size = Size(boxWidth, boxHeight),
                cornerRadius = CornerRadius(theme.borderRadius.toPx()),
            )
            drawText(
                layout,
                topLeft = Offset(left + paddingX, top + paddingY),
            )
        }
        }

        if (markContent != null && markLabels.isNotEmpty()) {
            NSliderMarkOverlay(
                marks = markLabels,
                activeRange = if (handles.size <= 2) fillLow..fillHigh else null,
                min = min,
                max = max,
                reverse = reverse,
                vertical = vertical,
                handlePx = handlePx,
                topPx = tooltipInsetPx + handlePx,
                content = markContent,
            )
        }

        handles.forEachIndexed { index, handleValue ->
            Box(
                Modifier.absoluteOffset {
                    val fraction = fractionOf(handleValue)
                    if (vertical) {
                        IntOffset(0, ((1f - fraction) * (canvasSize.height - handlePx)).roundToInt())
                    } else {
                        IntOffset((fraction * (canvasSize.width - handlePx)).roundToInt(), tooltipInsetPx.roundToInt())
                    }
                }
                    .sizeIn(minWidth = handle, minHeight = handle)
                    .semantics {
                        progressBarRangeInfo = ProgressBarRangeInfo(handleValue, min..max, selection.semanticsSteps)
                        if (enabled) {
                            setProgress { commit(index, selection.nearest(it, currentHandles[index])) }
                        } else disabled()
                    }
                    .focusRequester(focusRequesters[index])
                    .onFocusChanged {
                        if (it.isFocused) focusedHandle = index else if (focusedHandle == index) focusedHandle = -1
                    }
                    .then(handleKeys(index))
                    .focusable(enabled),
            ) { thumb?.invoke(handleValue) }
        }
    }
}

@Composable
private fun NSliderMarkOverlay(
    marks: Map<Float, String>,
    activeRange: ClosedFloatingPointRange<Float>?,
    min: Float,
    max: Float,
    reverse: Boolean,
    vertical: Boolean,
    handlePx: Float,
    topPx: Float,
    content: @Composable (value: Float, active: Boolean) -> Unit,
) {
    val values = remember(marks) { marks.keys.toList() }
    Layout(
        content = {
            values.forEach { markValue ->
                content(markValue, activeRange?.contains(markValue) == true)
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val placeables = measurables.map { it.measure(Constraints()) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            values.forEachIndexed { index, markValue ->
                val placeable = placeables[index]
                val raw = if (max > min) ((markValue - min) / (max - min)).coerceIn(0f, 1f) else 0f
                val fraction = if (reverse) 1f - raw else raw
                if (vertical) {
                    val y = height - handlePx / 2f - fraction * (height - handlePx)
                    placeable.place(
                        handlePx.roundToInt() + 6.dp.roundToPx(),
                        (y - placeable.height / 2f).roundToInt(),
                    )
                } else {
                    val x = handlePx / 2f + fraction * (width - handlePx)
                    placeable.place(
                        (x - placeable.width / 2f).roundToInt(),
                        topPx.roundToInt(),
                    )
                }
            }
        }
    }
}
