package dev.leeeet.wallpapermoe.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Kind
import dev.leeeet.wallpapermoe.model.Placement
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.model.users
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun StudioScreen(model: MoeViewModel, data: AppData, open: (Route) -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var order by remember(data.sources) { mutableStateOf(data.sources) }
    val inUse = data.inUse().mapNotNull { (id, label) -> order.firstOrNull { it.id == id }?.let { it to label } }
    val movable = order.filter { source -> inUse.none { it.first.id == source.id } }
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val moved = order.movedTo(from.key, to.key)
        if (moved != null) {
            order = moved
            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
    val commit = { list: List<Source> -> model.orderSources(list.map(Source::id)) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = pageColor,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                colors = pageBarColors(),
                title = { Text(stringResource(R.string.nav_studio)) },
                scrollBehavior = scroll,
            )
        },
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
                    if (inUse.isNotEmpty()) {
                        item(key = GROUP_IN_USE) { SectionHeader(stringResource(R.string.studio_group_in_use), Modifier.animateItem()) }
                        itemsIndexed(inUse, key = { _, (source, _) -> source.id }) { index, (source, label) ->
                            StudioItem(
                                source = source,
                                data = data,
                                overline = stringResource(label),
                                shapes = segment(index, inUse.size),
                                modifier = Modifier.animateItem(),
                                onOpen = { open(Route.Editor(source.id, source.recipe.kind)) },
                                onPlace = { model.place(source.id, it) },
                                onCopy = { model.copySource(source.id) },
                                onDelete = { deleting = source.id },
                            )
                        }
                        if (movable.isNotEmpty()) {
                            item(key = GROUP_OTHER) { SectionHeader(stringResource(R.string.studio_group_other), Modifier.animateItem()) }
                        }
                    }
                    itemsIndexed(movable, key = { _, source -> source.id }) { index, source ->
                        ReorderableItem(reorder, key = source.id) {
                            val interactions = remember { MutableInteractionSource() }
                            StudioItem(
                                source = source,
                                data = data,
                                shapes = segment(index, movable.size),
                                interactionSource = interactions,
                                modifier = Modifier.moveActions(moveLabels(), index, movable.size - 1) { target ->
                                    order.movedTo(source.id, movable[target].id)?.let(commit)
                                },
                                handle = {
                                    DragHandle(listState, source.id, movable.map(Source::id), interactions, onDragStopped = { commit(order) })
                                },
                                onOpen = { open(Route.Editor(source.id, source.recipe.kind)) },
                                onPlace = { model.place(source.id, it) },
                                onCopy = { model.copySource(source.id) },
                                onDelete = { deleting = source.id },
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

private const val GROUP_IN_USE = "group:in-use"
private const val GROUP_OTHER = "group:other"

private fun List<Source>.movedTo(fromId: Any, toId: Any): List<Source>? {
    val from = indexOfFirst { it.id == fromId }
    val to = indexOfFirst { it.id == toId }
    return if (from >= 0 && to >= 0) moved(from, to) else null
}

@Composable
private fun StudioItem(
    source: Source,
    data: AppData,
    shapes: ListItemShapes,
    onOpen: () -> Unit,
    onPlace: (Placement) -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    overline: String? = null,
    interactionSource: MutableInteractionSource? = null,
    handle: (@Composable () -> Unit)? = null,
) {
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        colors = segmentColors(),
        onClick = onOpen,
        shapes = shapes,
        interactionSource = interactionSource,
        modifier = modifier,
        leadingContent = { KindIcon(source.recipe.kind, stringResource(source.recipe.kind.label)) },
        overlineContent = overline?.let { { Text(it) } },
        supportingContent = { Text(source.summary(data)) },
        trailingContent = {
            Row(Modifier.iconBounds(), verticalAlignment = Alignment.CenterVertically) {
                handle?.invoke()
                SourceMenu(source.name, onPlace, onCopy, onDelete)
            }
        },
    ) { Text(source.name) }
}

private fun AppData.inUse(): List<Pair<String, Int>> {
    val homeId = home.sourceId
    val lockId = (lock ?: home).sourceId
    return if (homeId == lockId) {
        listOfNotNull(homeId?.let { it to R.string.screens_both })
    } else {
        listOfNotNull(lockId?.let { it to R.string.screen_lock }, homeId?.let { it to R.string.screen_home })
    }
}

@Composable
private fun SourceMenu(name: String, onPlace: (Placement) -> Unit, onCopy: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val placements = listOf(
        Placement.HOME to R.string.studio_use_home,
        Placement.LOCK to R.string.studio_use_lock,
        Placement.BOTH to R.string.studio_use_both,
    )
    val actions = listOf(
        Triple(R.string.action_duplicate, R.drawable.ic_content_copy, onCopy),
        Triple(R.string.action_delete, R.drawable.ic_delete, onDelete),
    )
    Box {
        IconAction(R.drawable.ic_more_vert, stringResource(R.string.action_more_named, name), onClick = { open = true })
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 2)) {
                placements.forEachIndexed { index, (placement, label) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        shape = MenuDefaults.itemShape(index, placements.size).shape,
                        onClick = {
                            open = false
                            onPlace(placement)
                        },
                    )
                }
            }
            Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, 2)) {
                actions.forEachIndexed { index, (label, icon, action) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        shape = MenuDefaults.itemShape(index, actions.size).shape,
                        leadingIcon = { Icon(painterResource(icon), null, Modifier.size(MenuDefaults.LeadingIconSize)) },
                        onClick = {
                            open = false
                            action()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun KindSheet(title: String, onPick: (Kind) -> Unit, onDismiss: () -> Unit) {
    MoeSheet(title, onDismiss) {
        SheetList {
            segmentedItems(Kind.entries) { kind, shapes ->
                SourceItem(kind, stringResource(kind.label), stringResource(kind.pickerDetail), shapes, onClick = { onPick(kind) })
            }
        }
    }
}

@Composable
fun DeleteSourceDialog(source: Source, data: AppData, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val users = data.sources.users(source.id)
    if (users.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.dialog_delete_source_title, source.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDismiss()
                    onDelete()
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.dialog_delete_blocked_title)) },
            text = { Text(stringResource(R.string.dialog_delete_blocked_body, source.name, users.joinToString { it.name })) },
            confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_close)) } },
        )
    }
}
