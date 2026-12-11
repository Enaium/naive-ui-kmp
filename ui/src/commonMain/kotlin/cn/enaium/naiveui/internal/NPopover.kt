package cn.enaium.naiveui.internal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import cn.enaium.naiveui.theme.LocalNTheme
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

/** Placement of a popup relative to its anchor. */
enum class NPlacement {
    Top,
    TopStart,
    TopEnd,
    Bottom,
    BottomStart,
    BottomEnd,
    Left,
    LeftStart,
    LeftEnd,
    Right,
    RightStart,
    RightEnd,
}

/** How a popover is opened. */
enum class NTrigger { Hover, Click, Focus, Manual }

private enum class PopupSide { Top, Bottom, Left, Right }

private val NPlacement.side: PopupSide get() = when (this) {
    NPlacement.Top, NPlacement.TopStart, NPlacement.TopEnd -> PopupSide.Top
    NPlacement.Bottom, NPlacement.BottomStart, NPlacement.BottomEnd -> PopupSide.Bottom
    NPlacement.Left, NPlacement.LeftStart, NPlacement.LeftEnd -> PopupSide.Left
    NPlacement.Right, NPlacement.RightStart, NPlacement.RightEnd -> PopupSide.Right
}

@Composable
private fun popupGap(placement: NPlacement): IntOffset {
    val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
    return when (placement.side) {
        PopupSide.Top -> IntOffset(0, -gap)
        PopupSide.Bottom -> IntOffset(0, gap)
        PopupSide.Left -> IntOffset(-gap, 0)
        PopupSide.Right -> IntOffset(gap, 0)
    }
}

private class NPopupPositionProvider(
    private val placement: NPlacement,
    private val offset: IntOffset,
    private val flip: Boolean,
    private val onPositioned: (PopupSide, Int) -> Unit,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val requested = placement.side
        val vertical = requested == PopupSide.Top || requested == PopupSide.Bottom
        val before = requested == PopupSide.Top || requested == PopupSide.Left
        val spaceBefore = if (vertical) anchorBounds.top else anchorBounds.left
        val spaceAfter = if (vertical) windowSize.height - anchorBounds.bottom else windowSize.width - anchorBounds.right
        val available = if (before) spaceBefore else spaceAfter
        val opposite = if (before) spaceAfter else spaceBefore
        val extent = if (vertical) popupContentSize.height else popupContentSize.width
        val axisOffset = if (vertical) offset.y else offset.x
        val gap = if (before) -axisOffset else axisOffset
        val useBefore = if (flip && available < extent + gap && opposite > available) !before else before
        val side = if (vertical) {
            if (useBefore) PopupSide.Top else PopupSide.Bottom
        } else {
            if (useBefore) PopupSide.Left else PopupSide.Right
        }

        val width = popupContentSize.width
        val height = popupContentSize.height
        val rtl = layoutDirection == LayoutDirection.Rtl
        val x = when (side) {
            PopupSide.Left -> anchorBounds.left - width - gap
            PopupSide.Right -> anchorBounds.right + gap
            else -> offset.x + when (placement) {
                NPlacement.TopStart, NPlacement.BottomStart -> if (rtl) anchorBounds.right - width else anchorBounds.left
                NPlacement.TopEnd, NPlacement.BottomEnd -> if (rtl) anchorBounds.left else anchorBounds.right - width
                else -> anchorBounds.center.x - width / 2
            }
        }
        val y = when (side) {
            PopupSide.Top -> anchorBounds.top - height - gap
            PopupSide.Bottom -> anchorBounds.bottom + gap
            else -> offset.y + when (placement) {
                NPlacement.LeftStart, NPlacement.RightStart -> anchorBounds.top
                NPlacement.LeftEnd, NPlacement.RightEnd -> anchorBounds.bottom - height
                else -> anchorBounds.center.y - height / 2
            }
        }
        val left = if (vertical || flip) x.coerceIn(0, max(0, windowSize.width - width)) else x
        val top = if (!vertical || flip) y.coerceIn(0, max(0, windowSize.height - height)) else y
        onPositioned(side, if (vertical) anchorBounds.center.x - left else anchorBounds.center.y - top)
        return IntOffset(left, top)
    }
}

/**
 * The bare popup surface used by tooltip, dropdown, select, date picker and
 * friends. Must be composed inside the anchor `Box` so the popup can position
 * itself relative to that anchor.
 */
@Composable
fun NPopoverSurface(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    placement: NPlacement = NPlacement.Bottom,
    offset: IntOffset = popupGap(placement),
    focusable: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    padding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    color: Color? = null,
    borderColor: Color? = null,
    showArrow: Boolean = false,
    content: @Composable () -> Unit,
) = NPopoverSurface(
    visible = visible, onDismiss = onDismiss, modifier = modifier, placement = placement,
    offset = offset, focusable = focusable, dismissOnClickOutside = dismissOnClickOutside,
    dismissOnBackPress = dismissOnBackPress, padding = padding, color = color, borderColor = borderColor,
    showArrow = showArrow, flip = true, content = content,
)

@Composable
internal fun NPopoverSurface(
    visible: Boolean,
    onDismiss: () -> Unit,
    flip: Boolean,
    modifier: Modifier = Modifier,
    placement: NPlacement = NPlacement.Bottom,
    offset: IntOffset = popupGap(placement),
    focusable: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    padding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    color: Color? = null,
    borderColor: Color? = null,
    showArrow: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (!visible) return
    val theme = LocalNTheme.current
    val shape = RoundedCornerShape(theme.borderRadius)
    var arrowSide by remember(placement) { mutableStateOf(placement.side) }
    var arrowCenter by remember { mutableIntStateOf(0) }
    val positionProvider = remember(placement, offset, flip, showArrow) {
        NPopupPositionProvider(placement, offset, flip) { side, center ->
            if (showArrow) {
                arrowSide = side
                arrowCenter = center
            }
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = focusable,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            clippingEnabled = flip,
        ),
    ) {
        val arrowSpace = 6.dp
        val arrowPadding = if (!showArrow) {
            Modifier
        } else {
            when (arrowSide) {
                PopupSide.Bottom -> Modifier.padding(top = arrowSpace)
                PopupSide.Top -> Modifier.padding(bottom = arrowSpace)
                PopupSide.Left -> Modifier.absolutePadding(right = arrowSpace)
                PopupSide.Right -> Modifier.absolutePadding(left = arrowSpace)
            }
        }
        Box(modifier) {
            Box(
                Modifier
                    .then(arrowPadding)
                    .nShadow(theme, 2, shape)
                    .clip(shape)
                    .background(color ?: theme.colors.popover, shape)
                    .nBorder(borderColor ?: theme.colors.border, 1.dp, theme.borderRadius)
                    .padding(padding),
            ) {
                content()
            }
            if (showArrow) {
                Canvas(Modifier.matchParentSize()) {
                    val vertical = arrowSide == PopupSide.Top || arrowSide == PopupSide.Bottom
                    val length = if (vertical) size.width else size.height
                    val halfWidth = minOf(5.dp.toPx(), length / 2)
                    val center = arrowCenter.toFloat().coerceIn(halfWidth, length - halfWidth)
                    val depth = arrowSpace.toPx()
                    val tip = when (arrowSide) {
                        PopupSide.Bottom, PopupSide.Right -> 0f
                        PopupSide.Top -> size.height
                        PopupSide.Left -> size.width
                    }
                    val base = if (arrowSide == PopupSide.Bottom || arrowSide == PopupSide.Right) tip + depth else tip - depth
                    val path = Path().apply {
                        if (vertical) {
                            moveTo(center - halfWidth, base)
                            lineTo(center, tip)
                            lineTo(center + halfWidth, base)
                        } else {
                            moveTo(base, center - halfWidth)
                            lineTo(tip, center)
                            lineTo(base, center + halfWidth)
                        }
                    }
                    drawPath(path, color = color ?: theme.colors.popover)
                    drawPath(path, color = borderColor ?: theme.colors.border, style = Stroke(width = 1.dp.toPx()))
                }
            }
        }
    }
}

/**
 * Popover with built-in trigger handling. For fully controlled menus and
 * pickers use [NPopoverSurface] with an explicit `visible` state.
 */
@Composable
fun NPopover(
    modifier: Modifier = Modifier,
    trigger: NTrigger = NTrigger.Hover,
    placement: NPlacement = NPlacement.Bottom,
    disabled: Boolean = false,
    showArrow: Boolean = true,
    delayMillis: Long = 100,
    focusable: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable () -> Unit,
    children: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    LaunchedEffect(hovered, disabled) {
        if (disabled) {
            visible = false
            return@LaunchedEffect
        }
        if (trigger == NTrigger.Hover) {
            if (hovered) {
                delay(delayMillis)
                visible = true
            } else if (visible) {
                delay(delayMillis)
                visible = false
            }
        }
    }

    val triggerModifier = when (trigger) {
        NTrigger.Hover -> Modifier.hoverable(interaction, enabled = !disabled)
        NTrigger.Focus -> Modifier.onFocusChanged { visible = !disabled && it.hasFocus }.focusGroup()
        NTrigger.Click -> Modifier.nTapTrigger(enabled = !disabled) { visible = !visible }
        NTrigger.Manual -> Modifier
    }
    Box(modifier.then(triggerModifier)) {
        children()
        NPopoverSurface(
            visible = visible && !disabled,
            onDismiss = { visible = false },
            placement = placement,
            focusable = focusable && trigger != NTrigger.Focus,
            dismissOnClickOutside = true,
            padding = contentPadding,
            showArrow = showArrow,
        ) {
            content()
        }
    }
}

/** Utility for consumers that need the computed offset for custom popups. */
@Composable
fun rememberNPopupOffset(placement: NPlacement, x: Int = 0, y: Int = 0): IntOffset =
    remember(placement, x, y) { IntOffset(x, y) }

internal fun dpToPxOffset(value: Float): Int = value.roundToInt()

/** Simple anchored dropdown composition used by select-like components. */
@Composable
fun NAnchoredPopup(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    placement: NPlacement = NPlacement.BottomStart,
    offset: IntOffset = IntOffset(0, 4),
    focusable: Boolean = true,
    padding: PaddingValues = PaddingValues(0.dp),
    content: @Composable () -> Unit,
) {
    NPopoverSurface(
        visible = visible,
        onDismiss = onDismiss,
        modifier = modifier,
        placement = placement,
        offset = offset,
        focusable = focusable,
        padding = padding,
        content = content,
    )
}

/** Unused geometry helper retained for popup alignment math in components. */
internal fun IntRect.centerOffset(size: IntSize): Offset =
    Offset(
        x = left + ((right - left) - size.width) / 2f,
        y = top + ((bottom - top) - size.height) / 2f,
    )
