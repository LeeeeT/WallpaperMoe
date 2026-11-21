package dev.leeeet.wallpapermoe.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.leeeet.wallpapermoe.R
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

@Composable
fun FavoritesScreen(model: MoeViewModel, open: (Route) -> Unit, back: () -> Unit) {
    val favorites: FavoritesModel = viewModel()
    val tiles = favorites.tiles.collectAsStateWithLifecycle().value ?: return
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = pageColor,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
        topBar = {
            val title = @Composable { Text(stringResource(R.string.favorites_title)) }
            val navigation = @Composable {
                IconButton(onClick = back) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back)) }
            }
            if (tiles.count(Tile::favorite) > 1) {
                TopAppBar(
                    title = title,
                    subtitle = { Text(stringResource(R.string.favorites_reorder_hint)) },
                    navigationIcon = navigation,
                    colors = pageBarColors(), scrollBehavior = scroll,
                )
            } else {
                TopAppBar(title = title, navigationIcon = navigation, colors = pageBarColors(), scrollBehavior = scroll)
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (tiles.isEmpty()) {
                EmptyState(R.drawable.ic_favorite, stringResource(R.string.favorites_empty), Modifier.align(Alignment.Center))
            } else {
                FavoritesGrid(tiles, model, favorites, open, Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

@Composable
private fun FavoritesGrid(tiles: List<Tile>, model: MoeViewModel, favorites: FavoritesModel, open: (Route) -> Unit, modifier: Modifier) {
    var ordered by remember(tiles) { mutableStateOf(tiles) }
    val haptics = LocalHapticFeedback.current
    val grid = rememberLazyGridState()
    val reorder = rememberReorderableLazyGridState(grid) { from, to ->
        ordered = ordered.moved(from.index, to.index)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    val commit = { list: List<Tile> ->
        favorites.arrange(list.map(Tile::image))
        model.orderFavorites(list.filter(Tile::favorite).map { it.image.id })
    }
    val earlier = stringResource(R.string.action_move_earlier)
    val later = stringResource(R.string.action_move_later)

    LazyVerticalGrid(
        columns = GridCells.Adaptive(148.dp),
        modifier = modifier.contentWidth().fillMaxHeight(),
        state = grid,
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(ordered, key = { _, tile -> tile.image.id }) { index, tile ->
            ReorderableItem(reorder, key = tile.image.id, enabled = tile.favorite) { dragging ->
                val elevation by animateDpAsState(if (dragging) 8.dp else 0.dp, label = "elevation")
                Surface(
                    shape = MaterialTheme.shapes.large,
                    shadowElevation = elevation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.7f)
                        .longPressDraggableHandle(
                            enabled = tile.favorite,
                            onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                            onDragStopped = {
                                haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                commit(ordered)
                            },
                        )
                        .semantics {
                            if (tile.favorite) {
                                customActions = listOfNotNull(
                                    CustomAccessibilityAction(earlier) {
                                        commit(ordered.moved(index, index - 1))
                                        true
                                    }.takeIf { index > 0 },
                                    CustomAccessibilityAction(later) {
                                        commit(ordered.moved(index, index + 1))
                                        true
                                    }.takeIf { index < ordered.lastIndex },
                                )
                            }
                        },
                ) {
                    WallpaperThumbnail(
                        image = tile.image,
                        file = model.file(tile.image),
                        label = tile.image.label(index + 1, ordered.size),
                        favorite = tile.favorite,
                        onOpen = { open(Route.Viewer(ordered.map { it.image.id }, index, favorites = true)) },
                        onFavoriteChange = { favorite ->
                            model.setFavorite(tile.image, favorite, ordered.take(index).count(Tile::favorite))
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }
