package dev.leeeet.wallpapermoe.ui

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Screen
import dev.leeeet.wallpapermoe.service.MoeWallpaperService
import dev.leeeet.wallpapermoe.service.Status
import dev.leeeet.wallpapermoe.service.renderEffect
import dev.leeeet.wallpapermoe.source.Failure
import java.io.File

private enum class PrimaryAction { CREATE_SOURCE, CHOOSE_SOURCE, ACTIVATE, CHANGE }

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

    Scaffold(
        containerColor = pageColor,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_today)) }, colors = pageBarColors(), scrollBehavior = scroll) },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.contentWidth().align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { ScreenSwitch(screen) { screen = it } }
                item {
                    WallpaperCard(
                        model = model,
                        data = data,
                        screen = screen,
                        status = status,
                        active = active,
                        onPrimary = { action ->
                            when (action) {
                                PrimaryAction.CREATE_SOURCE -> select(Tab.STUDIO)
                                PrimaryAction.CHOOSE_SOURCE -> choosingSource = true
                                PrimaryAction.ACTIVATE -> activate(context, model)
                                PrimaryAction.CHANGE -> model.changeNow(target)
                            }
                        },
                        onChooseSource = { choosingSource = true },
                        onSettings = { open(Route.ScreenSettings(screen)) },
                    )
                }
                if (status is Status.Failed) {
                    item { FailureCard(status.failure.message(), active) { model.changeNow(target) } }
                }
                item {
                    HistorySection(
                        history = data.history,
                        isFavorite = data::isFavorite,
                        file = model::file,
                        onFavorites = { open(Route.Favorites) },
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
private fun ScreenSwitch(screen: Screen, onSelect: (Screen) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        Screen.entries.forEachIndexed { index, option ->
            val checked = option == screen
            FilledTonalToggleButton(
                checked = checked,
                onCheckedChange = { onSelect(option) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    Screen.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                icon = if (checked) {
                    { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(ToggleButtonDefaults.IconSize)) }
                } else {
                    null
                },
            ) { Text(stringResource(option.label)) }
        }
    }
}

@Composable
private fun WallpaperCard(
    model: MoeViewModel,
    data: AppData,
    screen: Screen,
    status: Status,
    active: Boolean,
    onPrimary: (PrimaryAction) -> Unit,
    onChooseSource: () -> Unit,
    onSettings: () -> Unit,
) {
    val source = data.source(data.activeFeed(screen).sourceId)
    val current = data.shown(screen)?.image
    val appearance = data.appearance(screen)
    val action = when {
        data.sources.isEmpty() -> PrimaryAction.CREATE_SOURCE
        source == null -> PrimaryAction.CHOOSE_SOURCE
        !active -> PrimaryAction.ACTIVATE
        else -> PrimaryAction.CHANGE
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        if (current != null) {
            AsyncImage(
                model = model.file(current),
                contentDescription = stringResource(R.string.today_current_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .graphicsLayer { renderEffect = appearance.renderEffect(size.width.toInt())?.asComposeRenderEffect() },
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(screen.label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(source?.name ?: stringResource(R.string.today_no_active_source), style = MaterialTheme.typography.headlineSmall)
                    if (source != null) {
                        Text(
                            stringResource(source.recipe.kind.label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onSettings) {
                    Icon(painterResource(R.drawable.ic_tune), stringResource(R.string.screen_settings, stringResource(screen.label)))
                }
            }
            StatusLine(status, source != null, active)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onPrimary(action) }, enabled = !(action == PrimaryAction.CHANGE && status == Status.Working)) {
                    Icon(painterResource(action.icon), null, Modifier.size(ButtonDefaults.IconSize))
                    Text(stringResource(action.label), Modifier.padding(start = ButtonDefaults.IconSpacing))
                }
                if (action == PrimaryAction.ACTIVATE || action == PrimaryAction.CHANGE) {
                    OutlinedButton(onClick = onChooseSource) { Text(stringResource(R.string.action_choose_source)) }
                }
            }
        }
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
private fun StatusLine(status: Status, hasSource: Boolean, active: Boolean) {
    val label = stringResource(
        when {
            status == Status.Working -> R.string.today_sampling
            status is Status.Failed && status.failure == Failure.Metered -> R.string.status_waiting
            status is Status.Failed -> R.string.today_needs_attention
            !hasSource -> R.string.today_not_ready
            active -> R.string.today_ready
            else -> R.string.today_inactive
        },
    )
    Row(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (status == Status.Working) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
    onFavorites: () -> Unit,
    onClear: () -> Unit,
    onPreview: (Image) -> Unit,
    onFavorite: (Image, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeader(stringResource(R.string.history_title), Modifier.weight(1f))
            if (history.isNotEmpty()) TextButton(onClick = onClear) { Text(stringResource(R.string.action_clear)) }
            OutlinedButton(onClick = onFavorites) {
                Icon(painterResource(R.drawable.ic_favorite), null, Modifier.size(ButtonDefaults.IconSize))
                Text(stringResource(R.string.favorites_title), Modifier.padding(start = ButtonDefaults.IconSpacing))
            }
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
