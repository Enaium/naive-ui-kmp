package cn.enaium.naiveui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.enaium.naiveui.icons.NIcons
import cn.enaium.naiveui.icons.NIcon
import cn.enaium.naiveui.internal.NBaseLoading
import cn.enaium.naiveui.internal.NBaseText
import cn.enaium.naiveui.internal.NClearButton
import cn.enaium.naiveui.internal.nBorder
import cn.enaium.naiveui.internal.nClickable
import cn.enaium.naiveui.theme.LocalNLocale
import cn.enaium.naiveui.theme.LocalNTheme
import cn.enaium.naiveui.theme.NSize
import cn.enaium.naiveui.theme.NStatus
import cn.enaium.naiveui.theme.nSize
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

/** Where the increment/decrement controls are rendered. */
enum class NInputNumberButtonPlacement { Left, Right, Both, None }

private val unfinishedDecimal = Regex("-?\\d+.*[.0]")
private val decimalLiteral = Regex("[+-]?(?:(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?|Infinity)")

private fun parseNumber(input: String): Double? {
    val text = input.trim()
    if (text.isEmpty()) return null
    if (text.length > 2 && text[0] == '0') {
        val radix = when (text[1].lowercaseChar()) {
            'x' -> 16
            'b' -> 2
            'o' -> 8
            else -> 0
        }
        if (radix != 0) {
            var result = 0.0
            for (i in 2 until text.length) {
                result = result * radix + (text[i].digitToIntOrNull(radix) ?: return Double.NaN)
            }
            return result
        }
    }
    return if (decimalLiteral.matches(text)) text.toDoubleOrNull() ?: Double.NaN else Double.NaN
}

private fun decimalPlaces(value: Double): Int {
    if (!value.isFinite() || value % 1.0 == 0.0) return 0
    val number = value.toString()
    val exponentIndex = number.indexOf('e', ignoreCase = true)
    val end = if (exponentIndex < 0) number.length else exponentIndex
    val point = number.indexOf('.')
    val digits = if (point < 0) 0 else number.substring(point + 1, end).trimEnd('0').length
    val exponent = if (exponentIndex < 0) 0 else number.substring(exponentIndex + 1).toInt()
    return (digits - exponent).coerceAtLeast(0)
}

private fun formatNumber(value: Double?, precision: Int?): String {
    if (value == null) return ""
    if (!value.isFinite()) return value.toString()
    if (precision != null && abs(value) < 1e21 && decimalPlaces(value) <= precision) {
        return fixedNumber(value, precision)
    }
    val number = abs(value).toString()
    val sign = if (value < 0) "-" else ""
    val exponentIndex = number.indexOf('e', ignoreCase = true)
    if (exponentIndex < 0) return sign + number.removeSuffix(".0")
    val exponent = number.substring(exponentIndex + 1).toInt()
    val mantissa = number.substring(0, exponentIndex).removeSuffix(".0")
    if (exponent >= 21 || exponent < -6) {
        return "$sign${mantissa}e${if (exponent > 0) "+" else ""}$exponent"
    }
    val digits = mantissa.replace(".", "")
    val point = mantissa.substringBefore('.').length + exponent
    val plain = when {
        point <= 0 -> "0." + "0".repeat(-point) + digits
        point >= digits.length -> digits.padEnd(point, '0')
        else -> digits.substring(0, point) + "." + digits.substring(point)
    }
    return sign + plain
}

// Number.toFixed rounds the exact binary value, including digits beyond the
// shortest decimal representation returned by Double.toString().
private fun fixedNumber(value: Double, precision: Int): String {
    val bits = abs(value).toBits()
    val exponentBits = (bits ushr 52).toInt()
    var mantissa = bits and ((1L shl 52) - 1)
    if (exponentBits != 0) mantissa += 1L shl 52
    var exponent = maxOf(1, exponentBits) - 1023 - 52
    if (mantissa == 0L) exponent = 0
    else {
        val trailing = mantissa.countTrailingZeroBits()
        mantissa = mantissa ushr trailing
        exponent += trailing
    }

    // For a negative exponent, m / 2^n = (m * 5^n) / 10^n. Store the exact
    // numerator in groups of nine decimal digits until the final rounding.
    val base = 1_000_000_000L
    val groups = IntArray(2 + (abs(exponent) + 8) / 9)
    groups[0] = (mantissa % base).toInt()
    groups[1] = (mantissa / base).toInt()
    var size = if (groups[1] == 0) 1 else 2
    var powers = abs(exponent)
    while (powers > 0) {
        val batch = minOf(powers, if (exponent < 0) 12 else 29)
        var factor = 1
        repeat(batch) { factor *= if (exponent < 0) 5 else 2 }
        var carry = 0L
        for (i in 0 until size) {
            val product = groups[i].toLong() * factor + carry
            groups[i] = (product % base).toInt()
            carry = product / base
        }
        if (carry != 0L) groups[size++] = carry.toInt()
        powers -= batch
    }
    val scale = maxOf(0, -exponent)
    val digits = buildString {
        append(groups[size - 1])
        for (i in size - 2 downTo 0) append(groups[i].toString().padStart(9, '0'))
    }.padStart(scale + 1, '0')
    val cut = digits.length - scale + precision
    val fixed = StringBuilder(digits.take(cut).padEnd(cut, '0'))
    if (cut < digits.length && digits[cut] >= '5') {
        var i = fixed.lastIndex
        while (i >= 0 && fixed[i] == '9') fixed[i--] = '0'
        if (i < 0) fixed.insert(0, '1') else fixed[i] = fixed[i] + 1
    }
    if (precision > 0) fixed.insert(fixed.length - precision, '.')
    if (value < 0) fixed.insert(0, '-')
    return fixed.toString()
}

private fun roundedNumber(value: Double, precision: Int): Double =
    if (!value.isFinite() || decimalPlaces(value) <= precision || abs(value) >= 1e21) value
    else fixedNumber(value, precision.coerceAtLeast(0)).toDouble()

/**
 * Numeric input with increment/decrement controls, ported from naive-ui's
 * `n-input-number`.
 */
@Composable
fun NInputNumber(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    modifier: Modifier = Modifier,
    min: Double? = null,
    max: Double? = null,
    step: Double = 1.0,
    precision: Int? = null,
    placeholder: String = LocalNLocale.current.inputNumber.placeholder,
    disabled: Boolean = LocalNFormDisabled.current,
    readonly: Boolean = false,
    clearable: Boolean = false,
    size: NSize? = null,
    status: NStatus? = null,
    showButton: Boolean = true,
    buttonPlacement: NInputNumberButtonPlacement = NInputNumberButtonPlacement.Right,
    loading: Boolean = false,
    updateValueOnInput: Boolean = true,
    parse: ((String) -> Double?)? = null,
    format: ((Double?) -> String)? = null,
    validator: ((Double) -> Boolean)? = null,
    keyboardEnabled: Boolean = true,
    minusIcon: ImageVector? = null,
    addIcon: ImageVector? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    onFocus: (() -> Unit)? = null,
    onBlur: (() -> Unit)? = null,
) {
    val theme = LocalNTheme.current
    val resolvedSize = nSize(size)
    val height = theme.heightFor(resolvedSize)
    val fontSize = theme.fontSizeFor(resolvedSize)
    val interaction = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val hovered by interaction.collectIsHoveredAsState()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    fun display(next: Double?): String =
        if (next?.isNaN() == true) next.toString() else format?.invoke(next) ?: formatNumber(next, precision)

    var text by remember(value) { mutableStateOf(display(value)) }
    val parsed = if (parse == null) parseNumber(text) else parse(text)
    val stepSize = if (step == 0.0 || step.isNaN()) 1.0 else abs(step)
    val stepPlaces = remember(stepSize, min, max) {
        maxOf(decimalPlaces(stepSize), decimalPlaces(min ?: 0.0), decimalPlaces(max ?: 0.0))
    }

    fun candidate(number: Double, offset: Double, commit: Boolean): Double? {
        if (number.isNaN()) return null
        val digits = decimalPlaces(number)
        if (!commit && precision != null && digits > precision) return null
        var next = when {
            offset != 0.0 -> roundedNumber(number + offset, precision ?: maxOf(digits, stepPlaces))
            precision != null && digits > precision -> roundedNumber(number, precision)
            else -> number
        }
        if (next.isNaN()) return null
        if (max != null && next > max) {
            if (!commit) return null
            next = max
        }
        if (min != null && next < min) {
            if (!commit) return null
            next = min
        }
        return next.takeIf { validator?.invoke(it) != false }
    }

    fun update(next: Double?) {
        val same = if (next == null) value == null else value != null && next == value
        if (same) text = display(value) else onValueChange(next)
    }

    fun type(next: String) {
        text = next
        if (!updateValueOnInput || parse != null || format != null || precision != null) return
        if (next == "-" || next == "-0" || ('.' in next && unfinishedDecimal.matches(next))) return
        val number = parseNumber(next)
        if (number == null) update(null) else candidate(number, 0.0, commit = false)?.let(::update)
    }

    fun stepTo(next: Double?) {
        focusRequester.requestFocus()
        if (value == null) {
            val initial = when {
                min != null -> maxOf(0.0, min)
                max != null -> minOf(0.0, max)
                else -> 0.0
            }
            update(initial)
        } else {
            update(next)
        }
    }

    fun commitDraft(): Boolean {
        val number = if (parse == null) parseNumber(text) else parse(text)
        val next = number?.let { candidate(it, 0.0, commit = true) ?: return false }
        update(next)
        return true
    }

    fun finishEditing() {
        if (disabled || readonly) return
        if (parsed == null || candidate(parsed, 0.0, commit = true) != null) focusManager.clearFocus()
    }

    val invalid = parsed != null && candidate(parsed, 0.0, commit = false) == null
    val effectiveStatus = status ?: LocalNFormItemStatus.current
    val statusColors = if (effectiveStatus != null && effectiveStatus != NStatus.Default) {
        theme.colors.status(effectiveStatus)
    } else {
        null
    }
    val borderColor = when {
        disabled -> theme.colors.border
        statusColors != null -> if (focused || hovered) statusColors.hover else statusColors.color
        focused || hovered -> theme.colors.primaryHover
        else -> theme.colors.border
    }
    val ringColor = when {
        !focused -> Color.Transparent
        statusColors != null -> statusColors.color.copy(alpha = 0.2f)
        else -> theme.colors.primary.copy(alpha = 0.2f)
    }
    val textColor = if (disabled) theme.colors.textDisabled else theme.colors.text2
    val textStyle = theme.typography.style(fontSize, color = textColor)
    val shape = RoundedCornerShape(theme.borderRadius)
    val background = if (disabled) theme.colors.inputDisabled else theme.colors.input
    val decrement = parsed?.let { candidate(it, -stepSize, commit = false) }
    val increment = parsed?.let { candidate(it, stepSize, commit = false) }
    val canStep = !disabled && !readonly && (value != null || validator == null)
    val canDecrement = canStep && (parsed == null || decrement != null)
    val canIncrement = canStep && (parsed == null || increment != null)
    val showControls = showButton && buttonPlacement != NInputNumberButtonPlacement.None
    val showLeftControls = showControls && buttonPlacement == NInputNumberButtonPlacement.Left
    val showRightControls = showControls && buttonPlacement == NInputNumberButtonPlacement.Right
    val showBothControls = showControls && buttonPlacement == NInputNumberButtonPlacement.Both
    val showClear = clearable && !disabled && !readonly && text.isNotEmpty()

    Row(
        modifier
            .fillMaxWidth()
            .height(height)
            .nFocusRing(focused, ringColor, theme.borderRadius)
            .clip(shape)
            .background(background, shape)
            .nBorder(borderColor, 1.dp, theme.borderRadius)
            .hoverable(interaction, enabled = !disabled),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBothControls) {
            NNumberStepButton(
                icon = minusIcon ?: NIcons.Remove,
                enabled = canDecrement,
                height = height,
                onClick = { stepTo(decrement) },
            )
        } else if (showLeftControls) {
            Column {
                NNumberStepButton(addIcon ?: NIcons.ArrowUp, canIncrement, height / 2, { stepTo(increment) })
                NNumberStepButton(minusIcon ?: NIcons.ChevronDownFilled, canDecrement, height / 2, { stepTo(decrement) })
            }
        }
        Row(
            Modifier.weight(1f).fillMaxHeight().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (prefix != null) {
                Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) { prefix() }
            }
            Box(Modifier.weight(1f)) {
                if (text.isEmpty() && placeholder.isNotEmpty()) {
                    NBaseText(
                        text = placeholder,
                        style = textStyle.copy(
                            color = if (disabled) theme.colors.placeholderDisabled else theme.colors.placeholder,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = { if (!disabled && !readonly) type(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            if (focused != state.isFocused) {
                                focused = state.isFocused
                                if (focused) onFocus?.invoke()
                                else {
                                    if (!disabled && !readonly) commitDraft()
                                    text = display(value)
                                    onBlur?.invoke()
                                }
                            }
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown || disabled || readonly) {
                                return@onPreviewKeyEvent false
                            }
                            when (event.key) {
                                Key.DirectionUp, Key.DirectionDown -> {
                                    val up = event.key == Key.DirectionUp
                                    if (!keyboardEnabled || !(if (up) canIncrement else canDecrement)) {
                                        return@onPreviewKeyEvent false
                                    }
                                    if (commitDraft()) stepTo(if (up) increment else decrement)
                                    true
                                }
                                Key.Enter, Key.NumPadEnter -> {
                                    finishEditing()
                                    true
                                }
                                else -> false
                            }
                        },
                    textStyle = if (invalid) textStyle.copy(textDecoration = TextDecoration.LineThrough) else textStyle,
                    enabled = !disabled,
                    readOnly = readonly,
                    singleLine = true,
                    cursorBrush = SolidColor(statusColors?.color ?: theme.colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { finishEditing() }),
                    interactionSource = interaction,
                )
            }
            if (loading) {
                Box(Modifier.padding(start = 4.dp)) {
                    NBaseLoading(size = 14.dp, color = statusColors?.color ?: theme.colors.primary)
                }
            }
            if (suffix != null) {
                Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) { suffix() }
            }
            if (showClear) {
                Box(Modifier.padding(start = 4.dp)) {
                    NClearButton(
                        onClick = {
                            text = ""
                            update(null)
                        },
                        size = 16.dp,
                        iconSize = 11.dp,
                    )
                }
            }
        }
        if (showBothControls) {
            NNumberStepButton(
                icon = addIcon ?: NIcons.Add,
                enabled = canIncrement,
                height = height,
                onClick = { stepTo(increment) },
            )
        } else if (showRightControls) {
            NNumberStepButton(minusIcon ?: NIcons.Remove, canDecrement, height, { stepTo(decrement) })
            NNumberStepButton(addIcon ?: NIcons.Add, canIncrement, height, { stepTo(increment) })
        }
    }
}

/** Integer-typed convenience overload so callers can keep an `Int?` state. */
@Composable
fun NInputNumber(
    value: Int?,
    onValueChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    min: Int? = null,
    max: Int? = null,
    step: Int = 1,
    precision: Int? = null,
    placeholder: String = LocalNLocale.current.inputNumber.placeholder,
    disabled: Boolean = LocalNFormDisabled.current,
    readonly: Boolean = false,
    clearable: Boolean = false,
    size: NSize? = null,
    status: NStatus? = null,
    showButton: Boolean = true,
    buttonPlacement: NInputNumberButtonPlacement = NInputNumberButtonPlacement.Right,
    loading: Boolean = false,
    updateValueOnInput: Boolean = true,
    validator: ((Int) -> Boolean)? = null,
    keyboardEnabled: Boolean = true,
    minusIcon: ImageVector? = null,
    addIcon: ImageVector? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    onFocus: (() -> Unit)? = null,
    onBlur: (() -> Unit)? = null,
) {
    NInputNumber(
        value = value?.toDouble(),
        onValueChange = { next ->
            val integer = next?.roundToInt()
            if (integer != value) onValueChange(integer)
        },
        modifier = modifier,
        min = min?.toDouble(),
        max = max?.toDouble(),
        step = step.toDouble(),
        precision = precision,
        placeholder = placeholder,
        disabled = disabled,
        readonly = readonly,
        clearable = clearable,
        size = size,
        status = status,
        showButton = showButton,
        buttonPlacement = buttonPlacement,
        loading = loading,
        updateValueOnInput = updateValueOnInput,
        validator = validator?.let { check -> { next: Double -> check(next.roundToInt()) } },
        keyboardEnabled = keyboardEnabled,
        minusIcon = minusIcon,
        addIcon = addIcon,
        prefix = prefix,
        suffix = suffix,
        onFocus = onFocus,
        onBlur = onBlur,
    )
}

@Composable
private fun NNumberStepButton(
    icon: ImageVector,
    enabled: Boolean,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalNTheme.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val step by rememberUpdatedState(onClick)
    LaunchedEffect(interaction, enabled) {
        if (enabled) interaction.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
            if (event is PressInteraction.Press) {
                // Upstream starts a 100 ms interval after holding for 800 ms.
                delay(900)
                while (true) {
                    step()
                    delay(100)
                }
            }
        }
    }
    Box(
        modifier
            .width(22.dp)
            .height(height)
            .background(if (hovered && enabled) theme.colors.pressed else Color.Transparent)
            .hoverable(interaction, enabled = enabled)
            .focusProperties { canFocus = false }
            .nClickable(interaction, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        NIcon(
            icon = icon,
            size = 12.dp,
            color = if (enabled) theme.colors.icon else theme.colors.iconDisabled,
        )
    }
}

private fun Modifier.nFocusRing(visible: Boolean, color: Color, radius: Dp): Modifier {
    if (!visible) return this
    return drawBehind {
        val stroke = 2.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(-stroke / 2f, -stroke / 2f),
            size = Size(size.width + stroke, size.height + stroke),
            cornerRadius = CornerRadius(radius.toPx() + stroke / 2f),
            style = Stroke(width = stroke),
        )
    }
}
