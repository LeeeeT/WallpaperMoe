package dev.leeeet.wallpapermoe.ui

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Screen
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.service.MoeWallpaperService
import dev.leeeet.wallpapermoe.service.Status
import dev.leeeet.wallpapermoe.service.renderEffect
import java.io.File
import kotlin.math.max

private enum class PrimaryAction { CREATE_SOURCE, CHOOSE_SOURCE, ACTIVATE, CHANGE }

@Composable
fun TodayScreen(model: MoeViewModel, data: AppData, open: (Route) -> Unit, select: (Tab) -> Unit) {
    val statuses by model.status.collectAsStateWithLifecycle()
    val active by model.active.collectAsStateWithLifecycle()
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
            PrimaryAction.CHANGE -> model.changeNow(screen)
        }
    }
    val changing = Screen.entries.filter { statuses[data.feedOwner(it)] == Status.Working }.toSet()
    val working = action == PrimaryAction.CHANGE && status == Status.Working

    Scaffold(
        containerColor = pageColor,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                colors = pageBarColors(),
                title = { Text(stringResource(R.string.nav_today)) },
                actions = {
                    IconAction(R.drawable.ic_favorite, stringResource(R.string.favorites_title), onClick = { open(Route.Favorites) })
                },
                scrollBehavior = scroll,
            )
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.contentWidth().align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { ScreenPreviews(model, data, screen, changing) { screen = it } }
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PrimaryButton(action, !working, onPrimary)
                    }
                }
                item {
                    ScreenItems(
                        data = data,
                        screen = screen,
                        onChooseSource = { choosingSource = true },
                        onSettings = { open(Route.ScreenSettings(screen)) },
                    )
                }
                if (status is Status.Failed) {
                    item { FailureCard(status.failure.message(LocalResources.current), active) { model.changeNow(screen) } }
                }
                item {
                    HistorySection(
                        history = data.history,
                        isFavorite = data::isFavorite,
                        file = model::file,
                        onClear = { clearing = true },
                        onPreview = { image ->
                            val ids = (data.shown.values.map { it.image } + data.history).map(Image::id).distinct()
                            open(Route.Viewer(ids, ids.indexOf(image.id), favorites = false))
                        },
                        onFavorite = { image, favorite -> model.setFavorite(image, favorite) },
                    )
                }
            }
        }
    }

    if (choosingSource) {
        SourceSelectionSheet(data, screen, onSelect = {
            model.chooseSource(screen, it)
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
    val span = if (screen == Screen.HOME) 1f + 2f * data.parallax else 1f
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
                contentScale = remember(span) { SpanCrop(span) },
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

private class SpanCrop(private val span: Float) : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val scale = max(dstSize.width * span / srcSize.width, dstSize.height / srcSize.height)
        return ScaleFactor(scale, scale)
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
                    if (option == Screen.LOCK && data.lock == null) {
                        Text(
                            stringResource(R.string.lock_follow_home),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenItems(data: AppData, screen: Screen, onChooseSource: () -> Unit, onSettings: () -> Unit) {
    val source = data.source(data.activeFeed(screen).sourceId)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SegmentedListItem(
            verticalAlignment = Alignment.CenterVertically,
            colors = segmentColors(),
            onClick = onChooseSource,
            shapes = segment(0, 2),
            leadingContent = { Icon(painterResource(source?.recipe?.kind?.icon ?: R.drawable.ic_list), null) },
            supportingContent = { Text(source?.name ?: stringResource(R.string.today_no_active_source)) },
        ) { Text(stringResource(R.string.source_slot_title)) }
        SegmentedListItem(
            verticalAlignment = Alignment.CenterVertically,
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

@Composable
private fun HistorySection(
    history: List<Image>,
    isFavorite: (Image) -> Boolean,
    file: (Image) -> File,
    onClear: () -> Unit,
    onPreview: (Image) -> Unit,
    onFavorite: (Image, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeader(stringResource(R.string.history_title), Modifier.weight(1f))
            if (history.isNotEmpty()) TextButton(onClick = onClear) { Text(stringResource(R.string.action_clear)) }
        }
        if (history.isEmpty()) {
            Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = 8.dp
                val columns = ((maxWidth + gap) / (148.dp + gap)).toInt().coerceAtLeast(2)
                val width = (maxWidth - gap * (columns - 1) - columns.dp) / columns
                FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                    history.forEachIndexed { index, image ->
                        WallpaperThumbnail(
                            image = image,
                            file = file(image),
                            label = image.label(index + 1, history.size),
                            favorite = isFavorite(image),
                            onOpen = { onPreview(image) },
                            onFavoriteChange = { onFavorite(image, it) },
                            modifier = Modifier.size(width, width / 0.7f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SourceSelectionSheet(data: AppData, screen: Screen, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val title = when {
        data.lock == null -> R.string.source_slot_title
        screen == Screen.HOME -> R.string.picker_title_home
        else -> R.string.picker_title_lock
    }
    SourceChoiceSheet(stringResource(title), data, data.sources, stringResource(R.string.picker_empty), data.activeFeed(screen).sourceId, onSelect, onDismiss)
}

@Composable
fun SourceChoiceSheet(
    title: String,
    data: AppData,
    sources: List<Source>,
    empty: String,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    MoeSheet(title, onDismiss) {
        if (sources.isEmpty()) {
            Text(empty, Modifier.padding(horizontal = 24.dp, vertical = 16.dp), style = MaterialTheme.typography.bodyLarge)
        } else {
            SheetList {
                segmentedItems(sources, key = { it.id }) { source, shapes ->
                    val selected = source.id == selectedId
                    SegmentedListItem(
                        verticalAlignment = Alignment.CenterVertically,
                        selected = selected,
                        onClick = { onSelect(source.id) },
                        shapes = shapes,
                        colors = sheetItemColors(),
                        leadingContent = { KindIcon(source.recipe.kind, stringResource(source.recipe.kind.label)) },
                        supportingContent = { Text(source.summary(data)) },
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
