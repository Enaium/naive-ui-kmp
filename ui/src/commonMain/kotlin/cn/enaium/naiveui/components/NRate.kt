package cn.enaium.naiveui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.enaium.naiveui.theme.LocalNTheme
import cn.enaium.naiveui.theme.NSize
import cn.enaium.naiveui.theme.nSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun NSize.rateStar(): Dp = when (this) {
    NSize.Tiny, NSize.Small -> 16.dp
    NSize.Medium -> 20.dp
    NSize.Large -> 24.dp
}

private fun starPath(outer: Float, inner: Float): Path {
    val path = Path()
    val center = Offset(outer, outer)
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = -PI / 2 + i * PI / 5
        val x = center.x + (radius * cos(angle)).toFloat()
        val y = center.y + (radius * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun DrawScope.drawStar(path: Path, color: Color) {
    drawPath(path, color)
}

/**
 * Rating control backed by star icons.
 *
 * The [value] is expressed in whole stars. For half-star precision use
 * [NRatePrecise]. Clicking the current value clears the rating when
 * [clearable] is enabled.
 */
@Composable
fun NRate(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    count: Int = 5,
    size: NSize? = null,
    color: Color? = null,
    allowHalf: Boolean = false,
    readonly: Boolean = false,
    disabled: Boolean = false,
    clearable: Boolean = false,
    onHoverValueChange: ((Float?) -> Unit)? = null,
    icon: (@Composable (index: Int, active: Boolean) -> Unit)? = null,
) {
    NRateCore(
        value = value.toFloat(),
        valueStep = 1f,
        onValueChange = { onValueChange(it.toInt()) },
        modifier = modifier,
        count = count,
        size = size,
        color = color,
        allowHalf = allowHalf,
        readonly = readonly,
        disabled = disabled,
        clearable = clearable,
        onHoverValueChange = onHoverValueChange,
        icon = icon,
    )
}

/**
 * Rating control with fractional values, enabling real half-star selection
 * when [allowHalf] is set.
 */
@Composable
fun NRatePrecise(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    count: Int = 5,
    size: NSize? = null,
    color: Color? = null,
    allowHalf: Boolean = true,
    readonly: Boolean = false,
    disabled: Boolean = false,
    clearable: Boolean = false,
    onHoverValueChange: ((Float?) -> Unit)? = null,
    icon: (@Composable (index: Int, active: Boolean) -> Unit)? = null,
) {
    NRateCore(
        value = value,
        valueStep = if (allowHalf) 0.5f else 1f,
        onValueChange = onValueChange,
        modifier = modifier,
        count = count,
        size = size,
        color = color,
        allowHalf = allowHalf,
        readonly = readonly,
        disabled = disabled,
        clearable = clearable,
        onHoverValueChange = onHoverValueChange,
        icon = icon,
    )
}

@Composable
private fun NRateCore(
    value: Float,
    valueStep: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier,
    count: Int,
    size: NSize?,
    color: Color?,
    allowHalf: Boolean,
    readonly: Boolean,
    disabled: Boolean,
    clearable: Boolean,
    onHoverValueChange: ((Float?) -> Unit)?,
    icon: (@Composable (index: Int, active: Boolean) -> Unit)?,
) {
    val theme = LocalNTheme.current
    val colors = theme.colors
    val star = nSize(size).rateStar()
    val gap = 6.dp
    val starPx = with(androidx.compose.ui.platform.LocalDensity.current) { star.toPx() }

    val interactive = !readonly && !disabled
    val activeColor = color ?: Color(0xFFFFCC33)
    val inactiveColor = colors.rail
    val starPathCache = remember(star, starPx) { starPath(starPx / 2f, starPx / 2f * 0.48f) }

    var hoverValue by remember { mutableStateOf<Float?>(null) }
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnHoverValueChange by rememberUpdatedState(onHoverValueChange)

    var cleared by remember { mutableStateOf(false) }
    fun updateHover(next: Float?) {
        if (next != hoverValue) {
            hoverValue = next
            latestOnHoverValueChange?.invoke(next)
        }
    }
    LaunchedEffect(interactive) {
        if (!interactive) updateHover(null)
    }
    val maximum = count.coerceAtLeast(0).toFloat()
    fun adjust(target: Float): Boolean {
        val next = (target.coerceIn(0f, maximum) / valueStep).roundToInt() * valueStep
        if (next == latestValue) return false
        latestOnValueChange(next)
        return true
    }

    Row(
        modifier
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    value.coerceIn(0f, maximum), 0f..maximum,
                    steps = ((maximum / valueStep).toInt() - 1).coerceAtLeast(0),
                )
                if (disabled) disabled()
                if (interactive) setProgress { adjust(it) }
            }
            .then(
                if (interactive) {
                    Modifier
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    if (awaitPointerEvent().type == PointerEventType.Exit) updateHover(null)
                                }
                            }
                        }
                        .onKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                            val target = when (event.key) {
                                Key.DirectionRight, Key.DirectionUp -> latestValue + valueStep
                                Key.DirectionLeft, Key.DirectionDown -> latestValue - valueStep
                                else -> return@onKeyEvent false
                            }
                            adjust(target)
                            true
                        }
                        .focusable()
                } else Modifier,
            )
            .then(if (disabled) Modifier.alpha(theme.opacityDisabled) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        val displayValue = if (interactive) hoverValue ?: value else value
        val hoveredIndex = if (count <= 0) {
            null
        } else {
            hoverValue?.let { (kotlin.math.ceil(it).toInt() - 1).coerceIn(0, count - 1) }
        }
        for (index in 0 until count) {
            val hoveredStar = hoveredIndex == index
            fun valueAt(x: Float, width: Int): Float =
                if (allowHalf && x < width / 2) index + 0.5f else index + 1f
            val input = if (interactive) {
                Modifier
                    .pointerInput(index, allowHalf, clearable) {
                        detectTapGestures { position ->
                            // Compose can extend touch targets into the space between two stars.
                            if (position.x < 0f || position.x >= this.size.width || position.y < 0f || position.y >= this.size.height) {
                                return@detectTapGestures
                            }
                            val next = valueAt(position.x, this.size.width)
                            if (clearable && next == latestValue) {
                                cleared = true
                                updateHover(null)
                                latestOnValueChange(0f)
                            } else latestOnValueChange(next)
                        }
                    }
                    .pointerInput(index, allowHalf) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pointer = event.changes.firstOrNull() ?: continue
                                if (pointer.type == PointerType.Touch) continue
                                if (event.type == PointerEventType.Enter) cleared = false
                                if (!cleared && (event.type == PointerEventType.Enter || event.type == PointerEventType.Move)) {
                                    updateHover(valueAt(pointer.position.x, this.size.width))
                                }
                            }
                        }
                    }
            } else Modifier
            Box(
                Modifier
                    .size(star)
                    .then(input)
                    .clip(CircleShape)
                    .graphicsLayer {
                        val scale = if (hoveredStar && interactive) 1.05f else 1f
                        scaleX = scale
                        scaleY = scale
                    },
                contentAlignment = Alignment.Center,
            ) {
                val amount = (displayValue - index).coerceIn(0f, 1f)
                if (icon != null) {
                    icon(index, amount >= 1f)
                    if (allowHalf && amount >= 0.5f && amount < 1f) {
                        Box(Modifier.clearAndSetSemantics {}.drawWithContent {
                            clipRect(right = this.size.width / 2f) { this@drawWithContent.drawContent() }
                        }) { icon(index, true) }
                    }
                } else {
                    Canvas(Modifier.size(star)) {
                        val path = starPathCache
                        drawStar(path, inactiveColor)
                        when {
                            amount >= 1f -> drawStar(path, activeColor)
                            allowHalf && amount >= 0.5f -> clipRect(0f, 0f, this.size.width / 2f, this.size.height) {
                                drawStar(path, activeColor)
                            }
                        }
                    }
                }
            }
        }
    }
}
