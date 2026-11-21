package dev.leeeet.wallpapermoe.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Kind
import dev.leeeet.wallpapermoe.model.Placement
import dev.leeeet.wallpapermoe.model.Source
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun StudioScreen(model: MoeViewModel, data: AppData, open: (Route) -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var order by remember(data.sources) { mutableStateOf(data.sources) }
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val fromIndex = order.indexOfFirst { it.id == from.key }
        val toIndex = order.indexOfFirst { it.id == to.key }
        if (fromIndex >= 0 && toIndex >= 0) {
            order = order.moved(fromIndex, toIndex)
            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
    val commit = { list: List<Source> -> model.orderSources(list.map(Source::id)) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = pageColor,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_studio)) }, colors = pageBarColors(), scrollBehavior = scroll) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.action_add_source)) },
                text = { Text(stringResource(R.string.action_add_source)) },
            )
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (order.isEmpty()) {
                EmptyState(R.drawable.ic_account_tree, stringResource(R.string.studio_empty), Modifier.align(Alignment.Center))
            } else {
                LazyColumn(
                    modifier = Modifier.contentWidth().fillMaxHeight().align(Alignment.TopCenter),
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    item {
                        Text(
                            pluralStringResource(R.plurals.source_library_count, order.size, order.size),
                            Modifier.padding(bottom = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    itemsIndexed(order, key = { _, source -> source.id }) { index, source ->
                        ReorderableItem(reorder, key = source.id) { dragging ->
                            StudioItem(
                                source = source,
                                data = data,
                                index = index,
                                count = order.size,
                                dragging = dragging,
                                onOpen = { open(Route.Editor(source.id, source.recipe.kind)) },
                                onPlace = { model.place(source.id, it) },
                                onDelete = { deleting = source.id },
                                onMove = { target -> commit(order.moved(index, target)) },
                                onDragStopped = { commit(order) },
                            )
                        }
                    }
                }
            }
        }
    }

    deleting?.let(data::source)?.let { source ->
        DeleteSourceDialog(source, data, onDelete = { model.deleteSource(source.id) }, onDismiss = { deleting = null })
    }
    if (adding) {
        KindSheet(
            title = stringResource(R.string.source_picker_title),
            onPick = {
                adding = false
                open(Route.Editor(null, it))
            },
            onDismiss = { adding = false },
        )
    }
}

@Composable
private fun ReorderableCollectionItemScope.StudioItem(
    source: Source,
    data: AppData,
    index: Int,
    count: Int,
    dragging: Boolean,
    onOpen: () -> Unit,
    onPlace: (Placement) -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit,
    onDragStopped: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val elevation by animateDpAsState(if (dragging) 8.dp else 0.dp)
    val shapes = segment(index, count)
    val earlier = stringResource(R.string.action_move_earlier)
    val later = stringResource(R.string.action_move_later)
    val usage = data.usage(source.id)
    SegmentedListItem(
        onClick = onOpen,
        shapes = shapes,
        modifier = Modifier
            .shadow(elevation, shapes.shape)
            .semantics {
                customActions = listOfNotNull(
                    CustomAccessibilityAction(earlier) {
                        onMove(index - 1)
                        true
                    }.takeIf { index > 0 },
                    CustomAccessibilityAction(later) {
                        onMove(index + 1)
                        true
                    }.takeIf { index < count - 1 },
                )
            },
        leadingContent = { SourceGlyph(source.recipe.kind) },
        supportingContent = {
            Column {
                Text(
                    stringResource(R.string.summary_pair, stringResource(source.recipe.kind.label), source.summary(data)),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (usage != null) Text(stringResource(usage), color = MaterialTheme.colorScheme.primary)
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(R.drawable.ic_drag_handle),
                    null,
                    Modifier
                        .draggableHandle(
                            onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                            onDragStopped = {
                                haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                onDragStopped()
                            },
                        )
                        .clearAndSetSemantics {}
                        .padding(12.dp),
                )
                SourceMenu(source.name, onPlace, onDelete)
            }
        },
    ) { Text(source.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

private fun AppData.usage(sourceId: String): Int? {
    val home = home.sourceId == sourceId
    val lockScreen = (lock ?: this.home).sourceId == sourceId
    return when {
        home && lockScreen -> R.string.studio_in_use_both
        home -> R.string.studio_in_use_home
        lockScreen -> R.string.studio_in_use_lock
        else -> null
    }
}

@Composable
private fun SourceMenu(name: String, onPlace: (Placement) -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.action_more_named, name))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for ((placement, label) in listOf(
                Placement.HOME to R.string.studio_use_home,
                Placement.LOCK to R.string.studio_use_lock,
                Placement.BOTH to R.string.studio_use_both,
            )) {
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        open = false
                        onPlace(placement)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                onClick = {
                    open = false
                    onDelete()
                },
            )
        }
    }
}

private val creatable = listOf(
    Kind.KEEP_READY,
    Kind.COMBINE,
    Kind.FAVORITES,
    Kind.FOLDER,
    Kind.WALLHAVEN,
    Kind.NEKOS_BEST,
    Kind.PANDORA,
)

@Composable
fun KindSheet(title: String, onPick: (Kind) -> Unit, onDismiss: () -> Unit) {
    MoeSheet(title, onDismiss) {
        SheetList {
            items(creatable) { kind ->
                SourceItem(kind, stringResource(kind.label), stringResource(kind.pickerDetail), onClick = { onPick(kind) })
            }
        }
    }
}
