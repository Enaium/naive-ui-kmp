package cn.enaium.naiveui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import cn.enaium.naiveui.icons.NIcon
import cn.enaium.naiveui.icons.NIcons
import cn.enaium.naiveui.internal.NPlacement
import cn.enaium.naiveui.internal.NPopoverSurface
import cn.enaium.naiveui.internal.NBaseText
import cn.enaium.naiveui.internal.nBorder
import cn.enaium.naiveui.internal.nClickable
import cn.enaium.naiveui.theme.LocalNLocale
import cn.enaium.naiveui.theme.LocalNTheme
import cn.enaium.naiveui.theme.NSize
import cn.enaium.naiveui.theme.nSize

/** Slot indices are zero-based and inclusive. An empty collection ends at index -1. */
@Immutable
data class NPaginationInfo(
    val startIndex: Int,
    val endIndex: Int,
    val page: Int,
    val pageSize: Int,
    val pageCount: Int,
    val itemCount: Int?,
)

/** A labelled page size option for the size picker. */
@Immutable
data class NPaginationSizeOption(val value: Int, val label: String)

private sealed interface NPageItem {
    data class Page(val value: Int) : NPageItem
    data class Jump(val forward: Boolean, val pages: IntRange) : NPageItem {
        val target: Int get() = if (forward) pages.first else pages.last
    }
}

/**
 * Pagination with page buttons, ellipsis jumping, optional size picker and
 * quick jumper.
 *
 * [itemCount] takes precedence over [pageCount]. When [pageSize] is omitted,
 * the size picker starts with its first option and manages the selected size.
 */
@Composable
fun NPagination(
    page: Int,
    pageCount: Int? = null,
    onPageChange: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    pageSize: Int = 0,
    onPageSizeChange: ((Int) -> Unit)? = null,
    pageSizes: List<Int> = listOf(10),
    showSizePicker: Boolean = false,
    showQuickJumper: Boolean = false,
    size: NSize? = null,
    disabled: Boolean = false,
    simple: Boolean = false,
    itemCount: Int? = null,
    pageSlot: Int = 9,
    pageSizeOptions: List<NPaginationSizeOption> = emptyList(),
    prefix: (@Composable (NPaginationInfo) -> Unit)? = null,
    suffix: (@Composable (NPaginationInfo) -> Unit)? = null,
    prev: (@Composable (NPaginationInfo) -> Unit)? = null,
    next: (@Composable (NPaginationInfo) -> Unit)? = null,
    goto: (@Composable () -> Unit)? = null,
    label: (@Composable (page: Int, active: Boolean) -> Unit)? = null,
) = NPagination(
    page = page, pageCount = pageCount, onPageChange = onPageChange, modifier = modifier,
    pageSize = pageSize, onPageSizeChange = onPageSizeChange, pageSizes = pageSizes,
    showSizePicker = showSizePicker, showQuickJumper = showQuickJumper, size = size,
    disabled = disabled, simple = simple, itemCount = itemCount, pageSlot = pageSlot,
    pageSizeOptions = pageSizeOptions, prefix = prefix, suffix = suffix, prev = prev, next = next,
    goto = goto, label = label, showQuickJumpDropdown = true,
)

/** [showQuickJumpDropdown] controls the hover menu of each ellipsis. Clicking still jumps across the gap. */
@Composable
fun NPagination(
    page: Int,
    showQuickJumpDropdown: Boolean,
    pageCount: Int? = null,
    onPageChange: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    pageSize: Int = 0,
    onPageSizeChange: ((Int) -> Unit)? = null,
    pageSizes: List<Int> = listOf(10),
    showSizePicker: Boolean = false,
    showQuickJumper: Boolean = false,
    size: NSize? = null,
    disabled: Boolean = false,
    simple: Boolean = false,
    itemCount: Int? = null,
    pageSlot: Int = 9,
    pageSizeOptions: List<NPaginationSizeOption> = emptyList(),
    prefix: (@Composable (NPaginationInfo) -> Unit)? = null,
    suffix: (@Composable (NPaginationInfo) -> Unit)? = null,
    prev: (@Composable (NPaginationInfo) -> Unit)? = null,
    next: (@Composable (NPaginationInfo) -> Unit)? = null,
    goto: (@Composable () -> Unit)? = null,
    label: (@Composable (page: Int, active: Boolean) -> Unit)? = null,
) {
    val theme = LocalNTheme.current
    val locale = LocalNLocale.current
    val resolvedSize = nSize(size)
    val itemHeight: Dp = when (resolvedSize) {
        NSize.Tiny, NSize.Small -> 22.dp
        NSize.Medium -> 28.dp
        NSize.Large -> 34.dp
    }
    val iconSize = when (resolvedSize) {
        NSize.Tiny, NSize.Small -> 14.dp
        NSize.Medium -> 16.dp
        NSize.Large -> 18.dp
    }
    val fontSize = theme.fontSizeFor(resolvedSize)
    val inputSize = when (resolvedSize) {
        NSize.Large -> NSize.Medium
        NSize.Medium -> NSize.Small
        NSize.Small, NSize.Tiny -> NSize.Tiny
    }
    var internalPageSize by remember {
        mutableIntStateOf((pageSizeOptions.firstOrNull()?.value ?: pageSizes.firstOrNull() ?: 10).coerceAtLeast(1))
    }
    val effectivePageSize = if (pageSize > 0) pageSize else internalPageSize
    val totalPages = if (itemCount != null) {
        if (itemCount > 0) (itemCount - 1) / effectivePageSize + 1 else 1
    } else {
        (pageCount ?: 1).coerceAtLeast(1)
    }
    val current = page.coerceIn(1, totalPages)
    val totalItems = itemCount?.coerceAtLeast(0)?.toLong() ?: (totalPages.toLong() * effectivePageSize)
    val start = (current - 1L) * effectivePageSize
    val info = NPaginationInfo(
        startIndex = start.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        endIndex = (minOf(start + effectivePageSize, totalItems) - 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        page = current,
        pageSize = effectivePageSize,
        pageCount = totalPages,
        itemCount = totalItems.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
    )
    var previousPageSize by remember { mutableIntStateOf(effectivePageSize) }
    LaunchedEffect(effectivePageSize) {
        if (previousPageSize != effectivePageSize && page > totalPages) onPageChange(totalPages)
        previousPageSize = effectivePageSize
    }

    val goTo: (Int) -> Unit = { target ->
        val next = target.coerceIn(1, totalPages)
        if (!disabled && next != page) onPageChange(next)
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        prefix?.invoke(info)
        PageArrow(
            forward = false,
            enabled = !disabled && current > 1,
            itemHeight = itemHeight,
            iconSize = iconSize,
            slot = prev,
            info = info,
        ) { goTo(current - 1) }

        if (simple) {
            PageJumperInput(current, totalPages, inputSize, disabled, simple = true, onGo = goTo)
            NText("/ $totalPages", size = fontSize, color = theme.colors.text2)
        } else {
            val items = remember(current, totalPages, pageSlot) { buildPageItems(current, totalPages, pageSlot) }
            items.forEach { item ->
                key(item) {
                    when (item) {
                        is NPageItem.Page -> PageButton(
                            page = item.value,
                            active = item.value == current,
                            disabled = disabled,
                            itemHeight = itemHeight,
                            fontSize = fontSize,
                            label = label,
                            onClick = { goTo(item.value) },
                        )
                        is NPageItem.Jump -> PageJumpButton(item, showQuickJumpDropdown, disabled, itemHeight, iconSize, goTo)
                    }
                }
            }
        }

        PageArrow(
            forward = true,
            enabled = !disabled && current < totalPages,
            itemHeight = itemHeight,
            iconSize = iconSize,
            slot = next,
            info = info,
        ) { goTo(current + 1) }

        if (!simple && showSizePicker) {
            val sizes = remember(pageSizeOptions, pageSizes, locale) {
                pageSizeOptions.ifEmpty {
                    pageSizes.map { NPaginationSizeOption(it, "$it / ${locale.itemsPerPage}") }
                }
            }
            var open by remember { mutableStateOf(false) }
            Box {
                Row(
                    modifier = Modifier
                        .height(itemHeight)
                        .clip(RoundedCornerShape(theme.borderRadius))
                        .nBorder(theme.colors.border, 1.dp, theme.borderRadius)
                        .nClickable(remember { MutableInteractionSource() }, enabled = !disabled) {
                            open = !open
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NBaseText(
                        text = sizes.firstOrNull { it.value == effectivePageSize }?.label
                            ?: "$effectivePageSize / ${locale.itemsPerPage}",
                        style = theme.typography.style(fontSize, color = if (disabled) theme.colors.textDisabled else theme.colors.text2),
                    )
                    NIcon(
                        NIcons.ChevronDown,
                        size = 14.dp,
                        color = if (disabled) theme.colors.iconDisabled else theme.colors.icon,
                    )
                }
                NPopoverSurface(
                    visible = open && !disabled,
                    onDismiss = { open = false },
                    placement = NPlacement.BottomStart,
                    offset = androidx.compose.ui.unit.IntOffset(0, 4),
                    padding = PaddingValues(4.dp),
                ) {
                    Column(Modifier.widthIn(min = 120.dp).width(IntrinsicSize.Max)) {
                        sizes.forEach { option ->
                            val selected = option.value == effectivePageSize
                            val interaction = remember(option.value) { MutableInteractionSource() }
                            val hovered by interaction.collectIsHoveredAsState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(theme.borderRadiusSmall))
                                    .background(if (hovered) theme.colors.hover else Color.Transparent)
                                    .hoverable(interaction)
                                    .nClickable(interaction) {
                                        open = false
                                        if (!selected && option.value > 0) {
                                            if (pageSize <= 0) internalPageSize = option.value
                                            onPageSizeChange?.invoke(option.value)
                                        }
                                    }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NBaseText(
                                    text = option.label,
                                    style = theme.typography.style(
                                        fontSize,
                                        if (selected) FontWeight.Medium else theme.typography.fontWeight,
                                        if (selected) theme.colors.primary else theme.colors.text2,
                                    ),
                                )
                                Spacer(Modifier.weight(1f))
                                if (selected) {
                                    NIcon(NIcons.Checkmark, size = 14.dp, color = theme.colors.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!simple && showQuickJumper) {
            if (goto != null) goto() else NText(locale.jumpTo, size = fontSize, color = theme.colors.text2)
            PageJumperInput(current, totalPages, inputSize, disabled, simple = false, onGo = goTo)
        }
        suffix?.invoke(info)
    }
}

@Composable
private fun PageButton(
    page: Int,
    active: Boolean,
    disabled: Boolean,
    itemHeight: Dp,
    fontSize: androidx.compose.ui.unit.TextUnit,
    label: (@Composable (page: Int, active: Boolean) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val theme = LocalNTheme.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val textColor = when {
        disabled -> theme.colors.textDisabled
        active -> theme.colors.primary
        hovered -> theme.colors.primaryHover
        else -> theme.colors.text2
    }
    val border = when {
        active && disabled -> theme.colors.primary.copy(alpha = 0.4f)
        active -> theme.colors.primary
        disabled -> theme.colors.border
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .height(itemHeight)
            .widthIn(min = itemHeight)
            .clip(RoundedCornerShape(theme.borderRadius))
            .nBorder(border, 1.dp, theme.borderRadius)
            .hoverable(interaction)
            .nClickable(interaction, enabled = !disabled && !active, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            label(page, active)
        } else {
            NBaseText(
                text = page.toString(),
                style = theme.typography.style(
                    fontSize,
                    if (active) FontWeight.Medium else theme.typography.fontWeight,
                    textColor,
                ),
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

@Composable
private fun PageJumpButton(
    jump: NPageItem.Jump,
    showDropdown: Boolean,
    disabled: Boolean,
    itemHeight: Dp,
    iconSize: Dp,
    onGo: (Int) -> Unit,
) {
    val theme = LocalNTheme.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var open by remember(disabled, showDropdown) { mutableStateOf(false) }
    val pointsRight = jump.forward == (LocalLayoutDirection.current == LayoutDirection.Ltr)
    NPopover(
        placement = NPlacement.Bottom,
        showArrow = false,
        disabled = disabled || !showDropdown,
        show = open,
        onUpdateShow = { open = it },
        duration = 100,
        width = 60.dp,
        contentPadding = PaddingValues(vertical = 4.dp),
        content = {
            LazyColumn(Modifier.heightIn(max = itemHeight * 4.6f)) {
                items(jump.pages.last - jump.pages.first + 1) { index ->
                    val target = jump.pages.first + index
                    val optionInteraction = remember { MutableInteractionSource() }
                    val optionHovered by optionInteraction.collectIsHoveredAsState()
                    Box(
                        Modifier.fillMaxWidth().height(itemHeight)
                            .background(if (optionHovered) theme.colors.hover else Color.Transparent)
                            .hoverable(optionInteraction)
                            .nClickable(optionInteraction) {
                                open = false
                                onGo(target)
                            },
                        contentAlignment = Alignment.Center,
                    ) { NText(target.toString()) }
                }
            }
        },
    ) {
        Box(
            Modifier.height(itemHeight).width(itemHeight)
                .hoverable(interaction, enabled = !disabled)
                .nClickable(interaction, enabled = !disabled) { onGo(jump.target) },
            contentAlignment = Alignment.Center,
        ) {
            NIcon(
                icon = if (!hovered) NIcons.More else if (pointsRight) NIcons.FastForward else NIcons.FastBackward,
                size = iconSize,
                color = when {
                    disabled -> theme.colors.textDisabled
                    hovered -> theme.colors.primaryHover
                    else -> theme.colors.text2
                },
                contentDescription = "${jump.pages.first}–${jump.pages.last}",
            )
        }
    }
}

@Composable
private fun PageArrow(
    forward: Boolean,
    enabled: Boolean,
    itemHeight: Dp,
    iconSize: Dp,
    slot: (@Composable (NPaginationInfo) -> Unit)? = null,
    info: NPaginationInfo? = null,
    onClick: () -> Unit,
) {
    val theme = LocalNTheme.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier = Modifier
            .height(itemHeight)
            .then(if (slot == null) Modifier.width(itemHeight) else Modifier)
            .padding(horizontal = if (slot == null) 0.dp else 8.dp)
            .clip(RoundedCornerShape(theme.borderRadius))
            .nBorder(
                if (enabled && hovered) theme.colors.primaryHover else theme.colors.border,
                1.dp,
                theme.borderRadius,
            )
            .hoverable(interaction)
            .nClickable(interaction, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (slot != null && info != null) {
            slot(info)
        } else {
            NIcon(
                if (forward == (LocalLayoutDirection.current == LayoutDirection.Ltr)) NIcons.Forward else NIcons.Backward,
                size = iconSize,
                color = when {
                    !enabled -> theme.colors.textDisabled
                    hovered -> theme.colors.primaryHover
                    else -> theme.colors.text2
                },
            )
        }
    }
}

@Composable
private fun PageJumperInput(
    page: Int,
    pageCount: Int,
    size: NSize,
    disabled: Boolean,
    simple: Boolean,
    onGo: (Int) -> Unit,
) {
    var text by remember(page) { mutableStateOf(page.toString()) }
    var edited by remember(page) { mutableStateOf(false) }
    val submit: () -> Unit = {
        if (!disabled && edited) {
            edited = false
            if (text.isNotEmpty()) {
                val target = (text.toIntOrNull() ?: Int.MAX_VALUE).coerceIn(1, pageCount)
                text = if (simple) page.toString() else ""
                onGo(target)
            }
        }
    }
    NInput(
        value = text,
        onValueChange = { value ->
            text = value.filter { it in '0'..'9' }
            edited = true
        },
        modifier = Modifier.width(if (simple) 48.dp else 56.dp),
        size = size,
        disabled = disabled,
        onPressEnter = submit,
        onBlur = submit,
    )
}

private fun buildPageItems(current: Int, pageCount: Int, pageSlot: Int): List<NPageItem> {
    val slot = pageSlot.coerceAtLeast(5)
    if (pageCount <= slot) return (1..pageCount).map(NPageItem::Page)

    val before = (slot - 5) / 2
    val after = slot - 5 - before
    val start = (current - before).coerceIn(3, pageCount - slot + 3)
    val end = (current.toLong() + after).coerceIn(slot - 2L, pageCount - 2L).toInt()
    return buildList {
        add(NPageItem.Page(1))
        add(if (start > 3) NPageItem.Jump(false, 2 until start) else NPageItem.Page(2))
        for (page in start..end) add(NPageItem.Page(page))
        add(if (end < pageCount - 2) NPageItem.Jump(true, end + 1 until pageCount) else NPageItem.Page(pageCount - 1))
        add(NPageItem.Page(pageCount))
    }
}
