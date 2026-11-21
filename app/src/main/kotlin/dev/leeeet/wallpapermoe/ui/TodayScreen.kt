package dev.leeeet.wallpapermoe.ui

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.HISTORY_LIMIT
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Screen
import dev.leeeet.wallpapermoe.service.MoeWallpaperService
import dev.leeeet.wallpapermoe.service.Status
import dev.leeeet.wallpapermoe.service.renderEffect
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

private enum class PrimaryAction { CREATE_SOURCE, CHOOSE_SOURCE, ACTIVATE, CHANGE }

private enum class Gallery(val label: Int) {
    HISTORY(R.string.history_title),
    FAVORITES(R.string.favorites_title),
}

private const val TILE_ASPECT = 0.7f

@Composable
fun TodayScreen(model: MoeViewModel, data: AppData, open: (Route) -> Unit, select: (Tab) -> Unit) {
    val statuses by model.status.collectAsState()
    val active by model.active.collectAsState()
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var choosingSource by rememberSaveable { mutableStateOf(false) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val target = data.feedOwner(screen)
    val status = statuses[target] ?: Status.Idle
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val source = data.source(data.activeFeed(screen).sourceId)
    val action = when {
        data.sources.isEmpty() -> PrimaryAction.CREATE_SOURCE
        source == null -> PrimaryAction.CHOOSE_SOURCE
        !active -> PrimaryAction.ACTIVATE
        else -> PrimaryAction.CHANGE
    }
    val onPrimary = {
        when (action) {
            PrimaryAction.CREATE_SOURCE -> select(Tab.STUDIO)
            PrimaryAction.CHOOSE_SOURCE -> choosingSource = true
            PrimaryAction.ACTIVATE -> activate(context, model)
            PrimaryAction.CHANGE -> model.changeNow(target)
        }
    }
    val changing = Screen.entries.filter { statuses[data.feedOwner(it)] == Status.Working }.toSet()
    val working = action == PrimaryAction.CHANGE && status == Status.Working

    val favorites: FavoritesModel = viewModel()
    val tiles = favorites.tiles.collectAsStateWithLifecycle().value.orEmpty()
    var gallery by rememberSaveable { mutableStateOf(Gallery.HISTORY) }
    LaunchedEffect(gallery) { favorites.keepRemoved(gallery == Gallery.FAVORITES) }
    val grid = rememberLazyGridState()
    val haptics = LocalHapticFeedback.current
    val moves = moveLabels()
    var ordered by remember(tiles) { mutableStateOf(tiles) }
    val reorder = rememberReorderableLazyGridState(grid) { from, to ->
        val fromIndex = ordered.indexOfFirst { it.image.id == from.key }
        val toIndex = ordered.indexOfFirst { it.image.id == to.key }
        if (fromIndex >= 0 && toIndex >= 0) {
            ordered = ordered.moved(fromIndex, toIndex)
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
    val arrange = { list: List<Tile> ->
        favorites.arrange(list.map(Tile::image))
        model.orderFavorites(list.filter(Tile::favorite).map { it.image.id })
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_today)) },
                scrollBehavior = scroll,
            )
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(148.dp),
                state = grid,
                modifier = Modifier.contentWidth().align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                wide { ScreenPreviews(model, data, screen, changing) { screen = it } }
                wide {
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                        PrimaryButton(action, !working, onPrimary)
                    }
                }
                wide {
                    ScreenItems(
                        data = data,
                        screen = screen,
                        onChooseSource = { choosingSource = true },
                        onSettings = { open(Route.ScreenSettings(screen)) },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (status is Status.Failed) {
                    wide {
                        Box(Modifier.padding(top = 8.dp)) { FailureCard(status.failure.message(), active) { model.changeNow(target) } }
                    }
                }
                wide {
                    GalleryHeader(
                        gallery = gallery,
                        onSelect = { gallery = it },
                        hint = when {
                            gallery == Gallery.HISTORY && data.history.isNotEmpty() ->
                                pluralStringResource(R.plurals.history_hint, HISTORY_LIMIT, HISTORY_LIMIT)
                            gallery == Gallery.FAVORITES && ordered.count(Tile::favorite) > 1 -> stringResource(R.string.favorites_reorder_hint)
                            else -> null
                        },
                        onClear = if (gallery == Gallery.HISTORY && data.history.isNotEmpty()) ({ clearing = true }) else null,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
                when (gallery) {
                    Gallery.HISTORY -> if (data.history.isEmpty()) {
                        wide { GalleryEmpty(stringResource(R.string.history_empty)) }
                    } else {
                        itemsIndexed(data.history, key = { _, image -> image.id }) { index, image ->
                            WallpaperThumbnail(
                                image = image,
                                file = model.file(image),
                                label = image.label(index + 1, data.history.size),
                                favorite = data.isFavorite(image),
                                onOpen = {
                                    val ids = (data.shown.values.map { it.image } + data.history).map(Image::id).distinct()
                                    open(Route.Viewer(ids, ids.indexOf(image.id), favorites = false))
                                },
                                onFavoriteChange = { model.setFavorite(image, it) },
                                modifier = Modifier.aspectRatio(TILE_ASPECT),
                            )
                        }
                    }
                    Gallery.FAVORITES -> if (ordered.isEmpty()) {
                        wide { GalleryEmpty(stringResource(R.string.favorites_empty)) }
                    } else {
                        itemsIndexed(ordered, key = { _, tile -> tile.image.id }) { index, tile ->
                            ReorderableItem(reorder, key = tile.image.id, enabled = tile.favorite) {
                                val interactions = remember { MutableInteractionSource() }
                                WallpaperThumbnail(
                                    image = tile.image,
                                    file = model.file(tile.image),
                                    label = tile.image.label(index + 1, ordered.size),
                                    favorite = tile.favorite,
                                    onOpen = { open(Route.Viewer(ordered.map { it.image.id }, index, favorites = true)) },
                                    onFavoriteChange = { favorite ->
                                        model.setFavorite(tile.image, favorite, ordered.take(index).count(Tile::favorite))
                                    },
                                    interactionSource = interactions,
                                    modifier = Modifier
                                        .aspectRatio(TILE_ASPECT)
                                        .longPressDraggableHandle(
                                            enabled = tile.favorite,
                                            interactionSource = interactions,
                                            onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                                            onDragStopped = {
                                                haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                                arrange(ordered)
                                            },
                                        )
                                        .moveActions(moves, index, ordered.lastIndex, enabled = tile.favorite) { to ->
                                            arrange(ordered.moved(index, to))
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (choosingSource) {
        SourceSelectionSheet(data, target, onSelect = {
            model.chooseSource(target, it)
            choosingSource = false
        }, onDismiss = { choosingSource = false })
    }
    if (clearing) {
        AlertDialog(
            onDismissRequest = { clearing = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_body)) },
            confirmButton = {
                TextButton(onClick = {
                    model.clearHistory()
                    clearing = false
                }) { Text(stringResource(R.string.action_clear)) }
            },
            dismissButton = { TextButton({ clearing = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun screenAspect(): Float {
    val size = LocalWindowInfo.current.containerSize
    return size.width.toFloat() / size.height
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WallpaperPreview(model: MoeViewModel, data: AppData, screen: Screen, changing: Boolean, modifier: Modifier = Modifier) {
    val file = data.shown(screen)?.image?.let(model::file)
    val appearance = data.appearance(screen)
    val context = LocalPlatformContext.current
    var shownKey by remember { mutableStateOf<String?>(null) }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (file != null) {
            val request = remember(file) {
                ImageRequest.Builder(context).data(file).memoryCacheKey(file.path).placeholderMemoryCacheKey(shownKey).build()
            }
            AsyncImage(
                model = request,
                onSuccess = { shownKey = file.path },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { renderEffect = appearance.renderEffect(size.width.toInt())?.asComposeRenderEffect() },
            )
        }
        if (changing) {
            val description = stringResource(R.string.today_sampling)
            ContainedLoadingIndicator(Modifier.align(Alignment.Center).semantics { contentDescription = description })
        }
    }
}

@Composable
private fun ScreenPreviews(model: MoeViewModel, data: AppData, screen: Screen, changing: Set<Screen>, onSelect: (Screen) -> Unit) {
    val aspect = screenAspect()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 16.dp
        val width = minOf((maxWidth - gap) / 2, 320.dp * aspect)
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        ) {
            listOf(Screen.LOCK, Screen.HOME).forEach { option ->
                val selected = option == screen
                val shape = MaterialTheme.shapes.large
                Column(
                    Modifier
                        .width(width)
                        .clip(shape)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(option) })
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WallpaperPreview(
                        model,
                        data,
                        option,
                        option in changing,
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .clip(shape)
                            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier),
                    )
                    Row(
                        Modifier.heightIn(min = 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (selected) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
                        Text(
                            stringResource(option.label),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenItems(data: AppData, screen: Screen, onChooseSource: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val source = data.source(data.activeFeed(screen).sourceId)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SegmentedListItem(
            colors = segmentColors(),
            onClick = onChooseSource,
            shapes = segment(0, 2),
            leadingContent = { Icon(painterResource(source?.recipe?.kind?.icon ?: R.drawable.ic_list), null) },
            supportingContent = { Text(source?.name ?: stringResource(R.string.today_no_active_source)) },
        ) { Text(stringResource(R.string.source_slot_title)) }
        SegmentedListItem(
            colors = segmentColors(),
            onClick = onSettings,
            shapes = segment(1, 2),
            leadingContent = { Icon(painterResource(R.drawable.ic_tune), null) },
            supportingContent = { Text(stringResource(data.activeFeed(screen).frequency.label)) },
        ) { Text(stringResource(R.string.screen_settings, stringResource(screen.label))) }
    }
}

@Composable
private fun PrimaryButton(action: PrimaryAction, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier) {
        Icon(painterResource(action.icon), null, Modifier.size(ButtonDefaults.IconSize))
        Text(stringResource(action.label), Modifier.padding(start = ButtonDefaults.IconSpacing))
    }
}

@get:DrawableRes
private val PrimaryAction.icon: Int
    get() = when (this) {
        PrimaryAction.CREATE_SOURCE -> R.drawable.ic_add
        PrimaryAction.CHOOSE_SOURCE -> R.drawable.ic_list
        PrimaryAction.ACTIVATE -> R.drawable.ic_wallpaper
        PrimaryAction.CHANGE -> R.drawable.ic_refresh
    }

private val PrimaryAction.label: Int
    get() = when (this) {
        PrimaryAction.CREATE_SOURCE -> R.string.action_create_first_source
        PrimaryAction.CHOOSE_SOURCE -> R.string.action_choose_source
        PrimaryAction.ACTIVATE -> R.string.action_activate_wallpaper
        PrimaryAction.CHANGE -> R.string.action_change_now
    }

@Composable
private fun FailureCard(message: String, active: Boolean, onRetry: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 8.dp)) {
            Row(
                Modifier.padding(end = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(painterResource(R.drawable.ic_error), null)
                Text(message, style = MaterialTheme.typography.bodyMedium)
            }
            if (active) {
                TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.action_try_again)) }
            }
        }
    }
}

private fun LazyGridScope.wide(content: @Composable LazyGridItemScope.() -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }, content = content)
}

@Composable
private fun GalleryHeader(gallery: Gallery, onSelect: (Gallery) -> Unit, hint: String?, onClear: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            Gallery.entries.forEachIndexed { index, option ->
                ToggleButton(
                    checked = option == gallery,
                    onCheckedChange = { onSelect(option) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        Gallery.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                ) { Text(stringResource(option.label)) }
            }
        }
        if (hint != null || onClear != null) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    hint.orEmpty(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onClear != null) TextButton(onClick = onClear) { Text(stringResource(R.string.action_clear)) }
            }
        }
    }
}

@Composable
private fun GalleryEmpty(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun SourceSelectionSheet(data: AppData, screen: Screen, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val current = data.activeFeed(screen).sourceId
    val title = when {
        data.lock == null -> R.string.today_source_picker_title
        screen == Screen.HOME -> R.string.picker_title_home
        else -> R.string.picker_title_lock
    }
    MoeSheet(stringResource(title), onDismiss) {
        Text(
            stringResource(R.string.today_source_picker_detail),
            Modifier.padding(horizontal = 24.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (data.sources.isEmpty()) {
            Text(stringResource(R.string.picker_empty), Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.bodyLarge)
        } else {
            SheetList {
                items(data.sources, key = { it.id }) { source ->
                    val selected = source.id == current
                    ListItem(
                        selected = selected,
                        onClick = { onSelect(source.id) },
                        leadingContent = { SourceGlyph(source.recipe.kind) },
                        supportingContent = { Text(stringResource(source.recipe.kind.label)) },
                        trailingContent = { RadioButton(selected = selected, onClick = null) },
                    ) { Text(source.name) }
                }
            }
        }
    }
}

private fun activate(context: Context, model: MoeViewModel) {
    val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, MoeWallpaperService.component(context))
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
        } catch (e: ActivityNotFoundException) {
            model.notify(R.string.activate_unavailable)
        }
    }
}
