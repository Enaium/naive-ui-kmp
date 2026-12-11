package cn.enaium.naiveui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.enaium.naiveui.icons.NIcon
import cn.enaium.naiveui.icons.NIcons
import cn.enaium.naiveui.internal.NBaseLoading
import cn.enaium.naiveui.internal.NScrollbar
import cn.enaium.naiveui.internal.NVirtualList
import cn.enaium.naiveui.internal.nBorder
import cn.enaium.naiveui.internal.nBottomBorder
import cn.enaium.naiveui.internal.nTopBorder
import cn.enaium.naiveui.internal.nClickable
import cn.enaium.naiveui.theme.LocalNTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A node of [NTree].
 *
 * [prefix] and [suffix] are composable slots rendered around the label.
 * A node whose [isLeaf] is `false` and whose [children] is `null` is treated as
 * an unloaded node and is filled through [NTree]'s `onLoad` callback.
 */
data class NTreeOption(
    val label: String,
    val key: String,
    val children: List<NTreeOption>? = null,
    val disabled: Boolean = false,
    val checkboxDisabled: Boolean = false,
    val isLeaf: Boolean? = null,
    val prefix: (@Composable () -> Unit)? = null,
    val suffix: (@Composable () -> Unit)? = null,
)

/** Where the checkbox is rendered inside a tree row. */
enum class NTreeCheckboxPlacement { Left, Right }

/** Behavior applied when a tree node is clicked. */
enum class NTreeClickBehavior { Default, ToggleExpand, ToggleSelect, ToggleCheck, None }

/** Where a dragged tree node is dropped relative to the hovered node. */
enum class NTreeDropPosition { Before, Inside, After }

/** Information reported by [NTree.onDrop] after a drag-and-drop gesture. */
data class NTreeDropInfo(
    val dragNode: NTreeOption,
    val node: NTreeOption,
    val dropPosition: NTreeDropPosition,
)

/**
 * Tree with expandable nodes, selection, cascade checking and async loading.
 *
 * Mirrors `<n-tree>` from naive-ui. Selection, expansion and checking may be
 * controlled by passing the matching `keys` parameter; otherwise the component
 * keeps the state internally and starts from the `default*` values.
 */
@Composable
fun NTree(
    data: List<NTreeOption>,
    modifier: Modifier = Modifier,
    height: Dp? = null,
    selectedKeys: List<String>? = null,
    defaultSelectedKeys: List<String> = emptyList(),
    expandedKeys: List<String>? = null,
    defaultExpandedKeys: List<String> = emptyList(),
    checkedKeys: List<String>? = null,
    defaultCheckedKeys: List<String> = emptyList(),
    pattern: String = "",
    filter: ((String, NTreeOption) -> Boolean)? = null,
    showIrrelevantNodes: Boolean = true,
    onUpdateSelectedKeys: ((List<String>) -> Unit)? = null,
    onUpdateExpandedKeys: ((List<String>) -> Unit)? = null,
    onUpdateCheckedKeys: ((List<String>) -> Unit)? = null,
    onNodeClick: ((NTreeOption) -> Unit)? = null,
    overrideClickBehavior: ((NTreeOption) -> NTreeClickBehavior)? = null,
    selectable: Boolean = true,
    checkable: Boolean = false,
    cascade: Boolean = false,
    multiple: Boolean = false,
    checkboxPlacement: NTreeCheckboxPlacement = NTreeCheckboxPlacement.Left,
    blockLine: Boolean = false,
    showLine: Boolean = false,
    indent: Dp = 24.dp,
    expandOnClick: Boolean = false,
    defaultExpandAll: Boolean = false,
    virtualScroll: Boolean = false,
    virtualScrollState: LazyListState? = null,
    draggable: Boolean = false,
    disabled: Boolean = false,
    onLoad: (suspend (NTreeOption) -> List<NTreeOption>?)? = null,
    onDrop: ((NTreeDropInfo) -> Unit)? = null,
    renderPrefix: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)? = null,
    renderLabel: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)? = null,
    renderSuffix: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)? = null,
    renderSwitcherIcon: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)? = null,
) {
    NTree(
        data = data,
        modifier = modifier,
        height = height,
        selectedKeys = selectedKeys,
        defaultSelectedKeys = defaultSelectedKeys,
        expandedKeys = expandedKeys,
        defaultExpandedKeys = defaultExpandedKeys,
        checkedKeys = checkedKeys,
        defaultCheckedKeys = defaultCheckedKeys,
        pattern = pattern,
        filter = filter,
        showIrrelevantNodes = showIrrelevantNodes,
        onUpdateSelectedKeys = onUpdateSelectedKeys,
        onUpdateExpandedKeys = onUpdateExpandedKeys,
        onUpdateCheckedKeys = onUpdateCheckedKeys,
        onNodeClick = onNodeClick,
        overrideClickBehavior = overrideClickBehavior,
        selectable = selectable,
        checkable = checkable,
        cascade = cascade,
        multiple = multiple,
        checkboxPlacement = checkboxPlacement,
        blockLine = blockLine,
        showLine = showLine,
        indent = indent,
        expandOnClick = expandOnClick,
        defaultExpandAll = defaultExpandAll,
        virtualScroll = virtualScroll,
        virtualScrollState = virtualScrollState,
        draggable = draggable,
        disabled = disabled,
        onLoad = onLoad,
        onDrop = onDrop,
        renderPrefix = renderPrefix,
        renderLabel = renderLabel,
        renderSuffix = renderSuffix,
        renderSwitcherIcon = renderSwitcherIcon,
        checkStrategy = NTreeCheckStrategy.All,
    )
}

@Composable
fun NTree(
    data: List<NTreeOption>,
    checkStrategy: NTreeCheckStrategy = NTreeCheckStrategy.All,
    indeterminateKeys: List<String>? = null,
    onUpdateIndeterminateKeys: ((List<String>) -> Unit)? = null,
    modifier: Modifier = Modifier,
    height: Dp? = null,
    selectedKeys: List<String>? = null,
    defaultSelectedKeys: List<String> = emptyList(),
    expandedKeys: List<String>? = null,
    defaultExpandedKeys: List<String> = emptyList(),
    checkedKeys: List<String>? = null,
    defaultCheckedKeys: List<String> = emptyList(),
    pattern: String = "",
    filter: ((String, NTreeOption) -> Boolean)? = null,
    showIrrelevantNodes: Boolean = true,
    onUpdateSelectedKeys: ((List<String>) -> Unit)? = null,
    onUpdateExpandedKeys: ((List<String>) -> Unit)? = null,
    onUpdateCheckedKeys: ((List<String>) -> Unit)? = null,
    onNodeClick: ((NTreeOption) -> Unit)? = null,
    overrideClickBehavior: ((NTreeOption) -> NTreeClickBehavior)? = null,
    selectable: Boolean = true,
    checkable: Boolean = false,
    cascade: Boolean = false,
    multiple: Boolean = false,
    checkboxPlacement: NTreeCheckboxPlacement = NTreeCheckboxPlacement.Left,
    blockLine: Boolean = false,
    showLine: Boolean = false,
    indent: Dp = 24.dp,
    expandOnClick: Boolean = false,
    defaultExpandAll: Boolean = false,
    virtualScroll: Boolean = false,
    virtualScrollState: LazyListState? = null,
    draggable: Boolean = false,
    disabled: Boolean = false,
    onLoad: (suspend (NTreeOption) -> List<NTreeOption>?)? = null,
    onDrop: ((NTreeDropInfo) -> Unit)? = null,
    renderPrefix: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)? = null,
    renderLabel: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)? = null,
    renderSuffix: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)? = null,
    renderSwitcherIcon: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val theme = LocalNTheme.current
    val density = LocalDensity.current
    var draggingKey by remember(data) { mutableStateOf<String?>(null) }
    var dropTargetKey by remember(data) { mutableStateOf<String?>(null) }
    var dropPosition by remember(data) { mutableStateOf(NTreeDropPosition.After) }
    val loadedChildren = remember(data) { mutableStateMapOf<String, List<NTreeOption>>() }
    val loadingKeys = remember(data) { mutableStateMapOf<String, Boolean>() }

    var internalSelected by remember(data) { mutableStateOf(defaultSelectedKeys) }
    var internalExpanded by remember(data, defaultExpandAll) {
        mutableStateOf(
            if (defaultExpandAll) collectExpandableKeys(data).toSet() else defaultExpandedKeys.toSet(),
        )
    }
    var internalChecked by remember { mutableStateOf(defaultCheckedKeys) }

    val mergedSelected = selectedKeys ?: internalSelected
    val mergedExpanded = expandedKeys?.toSet() ?: internalExpanded
    val mergedChecked = checkedKeys ?: internalChecked
    val checking = remember(data, loadedChildren.size, cascade) {
        TreeChecking(
            data, cascade, NTreeOption::key,
            childrenOf = { loadedChildren[it.key] ?: it.children.orEmpty() },
            isDisabled = { it.disabled || it.checkboxDisabled },
            isLeaf = { it.isLeaf ?: (it.key !in loadedChildren && it.children == null) },
        )
    }
    val checkedState = remember(checking, mergedChecked) { checking.resolve(mergedChecked) }
    val displayedIndeterminate = indeterminateKeys?.toSet() ?: checkedState.indeterminate
    val selectedSet = mergedSelected.toSet()

    fun updateSelected(keys: List<String>) {
        if (selectedKeys == null) internalSelected = keys
        onUpdateSelectedKeys?.invoke(keys)
    }

    fun updateExpanded(keys: Set<String>) {
        if (expandedKeys == null) internalExpanded = keys
        onUpdateExpandedKeys?.invoke(keys.toList())
    }

    fun updateChecked(keys: List<String>) {
        internalChecked = keys
        onUpdateCheckedKeys?.invoke(keys)
    }

    val childMap = HashMap<String, List<NTreeOption>>()
    fun collect(nodes: List<NTreeOption>) {
        nodes.forEach { node ->
            val children = loadedChildren[node.key] ?: node.children.orEmpty()
            childMap[node.key] = children
            collect(children)
        }
    }
    collect(data)

    val filterActive = pattern.isNotEmpty()
    val matchedKeys = HashSet<String>()
    val filterExpandedKeys = HashSet<String>()
    if (filterActive) {
        val predicate = filter ?: { p, node -> node.label.contains(p, ignoreCase = true) }
        fun mark(nodes: List<NTreeOption>, ancestors: List<String>) {
            nodes.forEach { node ->
                if (predicate(pattern, node)) {
                    matchedKeys.add(node.key)
                    filterExpandedKeys.addAll(ancestors)
                }
                mark(childMap[node.key].orEmpty(), ancestors + node.key)
            }
        }
        mark(data, emptyList())
    }

    fun filteredNodes(nodes: List<NTreeOption>, insideMatched: Boolean): List<NTreeOption> =
        nodes.mapNotNull { node ->
            val matched = node.key in matchedKeys
            if (!insideMatched && !matched && node.key !in filterExpandedKeys) {
                return@mapNotNull null
            }
            val children = childMap[node.key].orEmpty()
            if (children.isEmpty()) {
                node
            } else {
                node.copy(children = filteredNodes(children, insideMatched || matched))
            }
        }

    val displayData = if (filterActive && !showIrrelevantNodes) filteredNodes(data, false) else data

    fun subtreeKeys(node: NTreeOption): List<String> =
        listOf(node.key) + childMap[node.key].orEmpty().flatMap { subtreeKeys(it) }

    fun selectNode(option: NTreeOption) {
        if (!selectable || disabled || option.disabled) return
        val next = if (multiple) {
            if (option.key in selectedSet) mergedSelected - option.key else mergedSelected + option.key
        } else {
            if (option.key in selectedSet) mergedSelected else listOf(option.key)
        }
        updateSelected(next)
    }

    fun toggleCheck(option: NTreeOption) {
        if (disabled || option.disabled) return
        val next = checking.change(checkedState, option.key, option.key !in checkedState.checked, checkStrategy)
        updateChecked(next.checked.toList())
        onUpdateIndeterminateKeys?.invoke(next.indeterminate.toList())
    }

    fun toggleExpand(option: NTreeOption) {
        if (disabled || option.disabled) return
        val current = mergedExpanded
        if (option.key in current) {
            updateExpanded(current - option.key)
            return
        }
        val children = childMap[option.key].orEmpty()
        val unloaded = option.isLeaf == false && children.isEmpty() && !loadedChildren.containsKey(option.key)
        if (unloaded) {
            val loader = onLoad ?: return
            if (loadingKeys.containsKey(option.key)) return
            loadingKeys[option.key] = true
            scope.launch {
                try {
                    val loaded = loader(option)
                    if (loaded != null) {
                        loadedChildren[option.key] = loaded
                        if (loaded.isNotEmpty()) updateExpanded((expandedKeys?.toSet() ?: internalExpanded) + option.key)
                    }
                } finally {
                    loadingKeys.remove(option.key)
                }
            }
            return
        }
        updateExpanded(current + option.key)
    }



    fun flatten(
        nodes: List<NTreeOption>,
        pathLast: List<Boolean>,
    ): List<NTreeRowData> {
        val result = ArrayList<NTreeRowData>()
        nodes.forEachIndexed { index, node ->
            val children = childMap[node.key].orEmpty()
            val isLast = index == nodes.lastIndex
            val loaded = loadedChildren.containsKey(node.key)
            val expandable = node.isLeaf != true &&
                (children.isNotEmpty() || (node.isLeaf == false && !loaded))
            val expanded = (node.key in mergedExpanded || node.key in filterExpandedKeys) &&
                children.isNotEmpty()
            result.add(
                NTreeRowData(
                    option = node,
                    pathLast = pathLast,
                    isLeaf = !expandable,
                    expandable = expandable,
                    expanded = expanded,
                ),
            )
            if (expanded) {
                result.addAll(flatten(children, pathLast + isLast))
            }
        }
        return result
    }

    val rows = flatten(displayData, emptyList())
    val rowHeightPx = with(density) { 34.dp.toPx() }

    fun clearDrag() {
        draggingKey = null
        dropTargetKey = null
    }

    val renderRow: @Composable (NTreeRowData) -> Unit = { row ->
        val option = row.option
        val nodeDisabled = disabled || option.disabled
        val rowIndex = rows.indexOf(row)
        val dragging = draggingKey == option.key
        val dropTarget = dropTargetKey == option.key
        val dragModifier = if (draggable && !nodeDisabled) {
            Modifier.pointerInput(option.key, rows.size) {
                var accumulated = 0f
                detectDragGestures(
                    onDragStart = {
                        if (onDrop != null) {
                            draggingKey = option.key
                            dropTargetKey = option.key
                            dropPosition = NTreeDropPosition.After
                            accumulated = 0f
                        }
                    },
                    onDrag = { change, amount ->
                        if (onDrop == null || draggingKey == null) return@detectDragGestures
                        change.consume()
                        accumulated += amount.y
                        val delta = (accumulated / rowHeightPx).roundToInt()
                        val targetIndex = (rowIndex + delta).coerceIn(0, rows.lastIndex)
                        val target = rows[targetIndex].option
                        if (target.key == draggingKey) {
                            dropTargetKey = null
                        } else {
                            dropTargetKey = target.key
                            dropPosition = when {
                                rows[targetIndex].expandable && targetIndex != rowIndex -> NTreeDropPosition.Inside
                                targetIndex > rowIndex -> NTreeDropPosition.After
                                else -> NTreeDropPosition.Before
                            }
                        }
                    },
                    onDragEnd = {
                        val dragNode = rows.firstOrNull { it.option.key == draggingKey }?.option
                        val target = rows.firstOrNull { it.option.key == dropTargetKey }?.option
                        if (dragNode != null && target != null && target.key != dragNode.key &&
                            target.key !in subtreeKeys(dragNode) && onDrop != null
                        ) {
                            onDrop.invoke(NTreeDropInfo(dragNode, target, dropPosition))
                        }
                        clearDrag()
                    },
                    onDragCancel = { clearDrag() },
                )
            }
        } else {
            Modifier
        }
        Box(
            dragModifier
                .then(if (dragging) Modifier.nBorder(theme.colors.primary, 1.dp, theme.borderRadiusSmall) else Modifier)
                .then(
                    if (dropTarget && !dragging) {
                        when (dropPosition) {
                            NTreeDropPosition.Before -> Modifier.nTopBorder(theme.colors.primary, 2.dp)
                            NTreeDropPosition.After -> Modifier.nBottomBorder(theme.colors.primary, 2.dp)
                            NTreeDropPosition.Inside -> Modifier.nBorder(theme.colors.primary, 1.dp, theme.borderRadiusSmall)
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            NTreeRow(
                option = option,
                pathLast = row.pathLast,
                isLeaf = row.isLeaf,
                expandable = row.expandable,
                expanded = row.expanded,
                loading = loadingKeys.containsKey(option.key),
                selected = option.key in selectedSet,
                checked = option.key in checkedState.checked,
                indeterminate = option.key in displayedIndeterminate,
                highlight = option.key in matchedKeys,
                nodeDisabled = nodeDisabled,
                checkboxDisabled = option.checkboxDisabled,
                blockLine = blockLine,
                showLine = showLine,
                indent = indent,
                checkable = checkable && (cascade || checkStrategy != NTreeCheckStrategy.Child || row.isLeaf),
                checkboxPlacement = checkboxPlacement,
                onToggleExpand = { toggleExpand(option) },
                onToggleCheck = { toggleCheck(option) },
                onSelect = { selectNode(option) },
                onNodeClick = { onNodeClick?.invoke(option) },
                resolveClickBehavior = {
                    overrideClickBehavior?.invoke(option) ?: NTreeClickBehavior.Default
                },
                expandOnClick = expandOnClick,
                renderPrefix = renderPrefix,
                renderLabel = renderLabel,
                renderSuffix = renderSuffix,
                renderSwitcherIcon = renderSwitcherIcon,
            )
        }
    }

    Box(modifier) {
        when {
            virtualScroll -> {
                val listState = virtualScrollState ?: rememberLazyListState()
                NVirtualList(
                    rows,
                    Modifier.fillMaxWidth().height(height ?: 300.dp),
                    itemHeight = 34.dp,
                    state = listState,
                ) { row -> renderRow(row) }
            }
            height != null -> {
                NScrollbar(Modifier.fillMaxWidth().height(height)) {
                    Column(Modifier.fillMaxWidth()) {
                        rows.forEach { row -> renderRow(row) }
                    }
                }
            }
            else -> {
                Column(Modifier.fillMaxWidth()) {
                    rows.forEach { row -> renderRow(row) }
                }
            }
        }
    }
}

internal data class TreeCheckState<K>(val checked: Set<K>, val indeterminate: Set<K> = emptySet())

/** Resolve full checkbox state from compact values before applying a new check or uncheck. */
internal class TreeChecking<N : Any, K : Any>(
    roots: List<N>,
    private val cascade: Boolean,
    private val keyOf: (N) -> K,
    private val childrenOf: (N) -> List<N>,
    private val isDisabled: (N) -> Boolean,
    private val isLeaf: (N) -> Boolean,
) {
    private val byKey = HashMap<K, N>()
    private val parentOf = HashMap<K, N>()
    private val levels = mutableListOf<MutableList<N>>()

    init {
        fun visit(node: N, parent: N?, level: Int) {
            val key = keyOf(node)
            byKey[key] = node
            if (parent != null) parentOf[key] = parent
            if (isLeaf(node)) return
            if (levels.size == level) levels.add(mutableListOf())
            levels[level].add(node)
            childrenOf(node).forEach { visit(it, node, level + 1) }
        }
        if (cascade) roots.forEach { visit(it, null, 0) }
    }

    private fun visitEnabled(node: N, action: (K) -> Unit) {
        if (isDisabled(node)) return
        action(keyOf(node))
        childrenOf(node).forEach { visitEnabled(it, action) }
    }

    fun resolve(keys: List<K>, strategy: NTreeCheckStrategy = NTreeCheckStrategy.All): TreeCheckState<K> {
        if (keys.isEmpty()) return TreeCheckState(emptySet())
        val checked = keys.toMutableSet()
        if (cascade) {
            // Seed with every supplied key, including disabled keys and keys absent from the tree.
            // Each enabled descendant needs visiting only once, even for an already expanded value.
            val visited = HashSet<K>()
            fun extend(node: N) {
                if (isDisabled(node) || !visited.add(keyOf(node))) return
                checked.add(keyOf(node))
                childrenOf(node).forEach(::extend)
            }
            keys.forEach { key -> byKey[key]?.let(::extend) }
        }
        return resolveParents(checked, strategy)
    }

    fun change(current: TreeCheckState<K>, key: K, check: Boolean, strategy: NTreeCheckStrategy): TreeCheckState<K> {
        val checked = current.checked.toMutableSet()
        if (check) checked.add(key) else checked.remove(key)
        val node = byKey[key]
        if (node != null) {
            if (check) {
                visitEnabled(node) { checked.add(it) }
            } else {
                visitEnabled(node) { checked.remove(it) }
                var ancestor = parentOf[key]
                while (ancestor != null && !isDisabled(ancestor)) {
                    val ancestorKey = keyOf(ancestor)
                    checked.remove(ancestorKey)
                    ancestor = parentOf[ancestorKey]
                }
            }
        }
        return resolveParents(checked, strategy)
    }

    private fun resolveParents(checked: MutableSet<K>, strategy: NTreeCheckStrategy): TreeCheckState<K> {
        if (!cascade) return TreeCheckState(checked)
        val partial = linkedSetOf<K>()
        for (level in levels.indices.reversed()) {
            for (node in levels[level]) {
                val children = childrenOf(node)
                val key = keyOf(node)
                if (strategy == NTreeCheckStrategy.Child) {
                    for (child in children) {
                        if (!isDisabled(child) && !isLeaf(child)) checked.remove(keyOf(child))
                    }
                }
                if (isDisabled(node)) continue
                var any = false
                var all = true
                for (child in children) {
                    if (isDisabled(child)) continue
                    val childKey = keyOf(child)
                    if (childKey in checked) any = true else {
                        all = false
                        if (childKey in partial) any = true
                    }
                }
                if (any && all) {
                    checked.add(key)
                    if (strategy == NTreeCheckStrategy.Parent) {
                        for (child in children) if (!isDisabled(child)) checked.remove(keyOf(child))
                    }
                } else if (any) {
                    partial.add(key)
                }
                if (level == 0 && strategy == NTreeCheckStrategy.Child) checked.remove(key)
            }
        }
        return TreeCheckState(checked, partial)
    }
}

private data class NTreeRowData(
    val option: NTreeOption,
    val pathLast: List<Boolean>,
    val isLeaf: Boolean,
    val expandable: Boolean,
    val expanded: Boolean,
)

@Composable
private fun NTreeRow(
    option: NTreeOption,
    pathLast: List<Boolean>,
    isLeaf: Boolean,
    expandable: Boolean,
    expanded: Boolean,
    loading: Boolean,
    selected: Boolean,
    checked: Boolean,
    indeterminate: Boolean,
    highlight: Boolean,
    nodeDisabled: Boolean,
    checkboxDisabled: Boolean,
    blockLine: Boolean,
    showLine: Boolean,
    indent: Dp,
    checkable: Boolean,
    checkboxPlacement: NTreeCheckboxPlacement,
    onToggleExpand: () -> Unit,
    onToggleCheck: () -> Unit,
    onSelect: () -> Unit,
    onNodeClick: () -> Unit,
    resolveClickBehavior: () -> NTreeClickBehavior,
    expandOnClick: Boolean,
    renderPrefix: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)?,
    renderLabel: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)?,
    renderSuffix: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)?,
    renderSwitcherIcon: (@Composable (NTreeOption, Boolean, Boolean) -> Unit)?,
) {
    val theme = LocalNTheme.current
    val rowInteraction = remember { MutableInteractionSource() }
    val rowHovered by rowInteraction.collectIsHoveredAsState()
    val contentInteraction = remember { MutableInteractionSource() }
    val contentHovered by contentInteraction.collectIsHoveredAsState()
    val activeColor = theme.colors.primary.copy(alpha = if (theme.isDark) 0.15f else 0.1f)
    val hoverColor = theme.colors.hover
    val showHover = !nodeDisabled && ((blockLine && rowHovered) || (!blockLine && contentHovered))
    val rowBackground = when {
        selected -> activeColor
        showHover -> hoverColor
        else -> Color.Transparent
    }
    val shape = RoundedCornerShape(theme.borderRadiusSmall)
    val textColor = when {
        nodeDisabled -> theme.colors.textDisabled
        selected -> theme.colors.primary
        else -> theme.colors.text2
    }
    val textStyle = theme.typography.body.copy(
        color = textColor,
        textDecoration = if (highlight) TextDecoration.Underline else null,
    )
    val onClick = {
        onNodeClick()
        if (!nodeDisabled) {
            when (resolveClickBehavior()) {
                NTreeClickBehavior.Default -> {
                    onSelect()
                    if (expandOnClick && expandable) onToggleExpand()
                }
                NTreeClickBehavior.ToggleExpand -> if (expandable) onToggleExpand()
                NTreeClickBehavior.ToggleSelect -> onSelect()
                NTreeClickBehavior.ToggleCheck -> if (checkable) onToggleCheck()
                NTreeClickBehavior.None -> Unit
            }
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(shape)
            .then(if (blockLine) Modifier.background(rowBackground) else Modifier)
            .hoverable(rowInteraction)
            .then(
                if (blockLine) {
                    Modifier.nClickable(rowInteraction, onClick = onClick)
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pathLast.forEachIndexed { index, ancestorLast ->
            NTreeIndent(
                indent = indent,
                color = theme.colors.divider,
                ancestorLast = ancestorLast,
                leafBranch = showLine && isLeaf && index == pathLast.lastIndex,
            )
        }
        Box(Modifier.width(20.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            when {
                loading -> NBaseLoading(size = 14.dp, strokeWidth = 1.5.dp)
                expandable -> Box(
                    Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(theme.borderRadiusSmall))
                        .nClickable(rowInteraction, enabled = !nodeDisabled, onClick = onToggleExpand),
                    contentAlignment = Alignment.Center,
                ) {
                    if (renderSwitcherIcon != null) {
                        renderSwitcherIcon(option, expanded, selected)
                    } else {
                        NIcon(
                            NIcons.ChevronRight,
                            Modifier.rotate(if (expanded) 90f else 0f),
                            size = 14.dp,
                            color = if (selected) theme.colors.primary else theme.colors.icon,
                        )
                    }
                }
            }
        }
        if (checkable && checkboxPlacement == NTreeCheckboxPlacement.Left) {
            NTreeCheckbox(
                checked = checked,
                indeterminate = indeterminate,
                disabled = nodeDisabled || checkboxDisabled,
                onCheckedChange = onToggleCheck,
            )
            Spacer(Modifier.width(8.dp))
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(vertical = 2.dp)
                .clip(shape)
                .then(if (!blockLine) Modifier.background(rowBackground) else Modifier)
                .hoverable(contentInteraction)
                .then(
                    if (!blockLine) {
                        Modifier.nClickable(contentInteraction, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (renderPrefix != null) {
                    Box(Modifier.padding(end = 8.dp)) {
                        renderPrefix(option, selected, checked)
                    }
                } else {
                    val prefix = option.prefix
                    if (prefix != null) {
                        Box(Modifier.padding(end = 8.dp)) { prefix() }
                    }
                }
                Box(Modifier.weight(1f, fill = false)) {
                    if (renderLabel != null) {
                        renderLabel(option, selected, checked)
                    } else {
                        BasicText(
                            text = option.label,
                            style = textStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val suffix = option.suffix
                if (renderSuffix != null) {
                    Spacer(Modifier.width(8.dp))
                    renderSuffix(option, selected, checked)
                } else if (suffix != null) {
                    Spacer(Modifier.width(8.dp))
                    suffix()
                }
            }
        }
        if (checkable && checkboxPlacement == NTreeCheckboxPlacement.Right) {
            Spacer(Modifier.width(8.dp))
            NTreeCheckbox(
                checked = checked,
                indeterminate = indeterminate,
                disabled = nodeDisabled || checkboxDisabled,
                onCheckedChange = onToggleCheck,
            )
            Spacer(Modifier.width(6.dp))
        }
    }
}

@Composable
private fun NTreeIndent(
    indent: Dp,
    color: Color,
    ancestorLast: Boolean,
    leafBranch: Boolean,
) {
    if (indent <= 0.dp) return
    Box(
        Modifier
            .width(indent)
            .fillMaxHeight()
            .drawBehind {
                val x = size.width / 2f
                val stroke = 1.dp.toPx()
                drawLine(
                    color = color,
                    start = Offset(x, 0f),
                    end = Offset(x, if (ancestorLast) size.height / 2f else size.height),
                    strokeWidth = stroke,
                )
                if (leafBranch) {
                    drawLine(
                        color = color,
                        start = Offset(x, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = stroke,
                    )
                }
            },
    )
}

@Composable
private fun NTreeCheckbox(
    checked: Boolean,
    indeterminate: Boolean,
    disabled: Boolean,
    onCheckedChange: () -> Unit,
) {
    val theme = LocalNTheme.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val active = checked || indeterminate
    val borderColor = when {
        active -> theme.colors.primary
        disabled -> theme.colors.border
        hovered -> theme.colors.primaryHover
        else -> theme.colors.border
    }
    val shape = RoundedCornerShape(2.dp)
    Box(
        Modifier
            .size(16.dp)
            .clip(shape)
            .background(if (active) theme.colors.primary else Color.Transparent)
            .nBorder(borderColor, 1.dp, 2.dp)
            .hoverable(interaction)
            .triStateToggleable(
                state = if (indeterminate) ToggleableState.Indeterminate else ToggleableState(checked),
                interactionSource = interaction,
                indication = null,
                enabled = !disabled,
                role = Role.Checkbox,
                onClick = onCheckedChange,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            indeterminate -> Box(Modifier.width(8.dp).height(2.dp).background(Color.White))
            checked -> NIcon(NIcons.Checkmark, size = 12.dp, color = Color.White)
        }
    }
}

private fun collectExpandableKeys(nodes: List<NTreeOption>): List<String> =
    nodes.flatMap { node ->
        if (!node.children.isNullOrEmpty()) {
            listOf(node.key) + collectExpandableKeys(node.children.orEmpty())
        } else {
            emptyList()
        }
    }
