package dev.leeeet.wallpapermoe.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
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
import dev.leeeet.wallpapermoe.data.moeJson
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Channel
import dev.leeeet.wallpapermoe.model.CombineMode
import dev.leeeet.wallpapermoe.model.Kind
import dev.leeeet.wallpapermoe.model.Pick
import dev.leeeet.wallpapermoe.model.Prepare
import dev.leeeet.wallpapermoe.model.Problem
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Refresh
import dev.leeeet.wallpapermoe.model.Save
import dev.leeeet.wallpapermoe.model.Sorting
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.model.eligibleInputs
import dev.leeeet.wallpapermoe.model.newRecipe
import dev.leeeet.wallpapermoe.model.problems
import dev.leeeet.wallpapermoe.model.users
import java.util.UUID
import sh.calvin.reorderable.ReorderableColumn

private val SourceSaver = Saver<Source, String>(
    save = { moeJson.encodeToString(it) },
    restore = { moeJson.decodeFromString<Source>(it) },
)

private class EditorContext(
    val data: AppData,
    val draft: Source,
    val problems: List<Problem>,
    val model: MoeViewModel,
    val open: (Route) -> Unit,
    val update: (Recipe) -> Unit,
)

@Composable
fun EditorScreen(route: Route.Editor, model: MoeViewModel, data: AppData, open: (Route) -> Unit, back: () -> Unit) {
    val original = rememberSaveable(saver = SourceSaver) {
        data.source(route.sourceId) ?: Source(UUID.randomUUID().toString(), "", route.kind.newRecipe())
    }
    var draft by rememberSaveable(stateSaver = SourceSaver) { mutableStateOf(original) }
    var checked by rememberSaveable { mutableStateOf(false) }
    var discarding by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val saved = data.source(original.id)
    val problems = data.problems(draft)
    val changed = draft != original
    val leave = { if (changed) discarding = true else back() }
    val save = {
        checked = true
        if (problems.isEmpty()) {
            if (saved == null || changed) model.saveSource(draft)
            back()
        }
    }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    BackHandler(enabled = changed) { discarding = true }
    Scaffold(
        containerColor = pageColor,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        draft.name.trim().ifEmpty { stringResource(draft.recipe.kind.label) },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = leave) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_close)) }
                },
                actions = {
                    TextButton(onClick = save) { Text(stringResource(R.string.action_save)) }
                    if (saved != null) {
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.action_more))
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_delete)) },
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                                    onClick = {
                                        menu = false
                                        deleting = true
                                    },
                                )
                            }
                        }
                    }
                },
                colors = pageBarColors(), scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Column(
                Modifier
                    .contentWidth()
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val shown = if (checked) problems else emptyList()
                val duplicate = Problem.NAME_TAKEN in shown
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it) },
                    label = { Text(stringResource(R.string.source_name_label)) },
                    supportingText = {
                        Text(stringResource(if (duplicate) Problem.NAME_TAKEN.label else R.string.source_name_optional_hint))
                    },
                    isError = duplicate,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val context = EditorContext(data, draft, shown, model, open) { draft = draft.copy(recipe = it) }
                when (val recipe = draft.recipe) {
                    is Recipe.Wallhaven -> WallhavenEditor(recipe, context)
                    is Recipe.NekosBest -> NekosBestEditor(recipe, context)
                    is Recipe.Pandora -> PandoraEditor(recipe, context)
                    is Recipe.Folder -> FolderEditor(recipe, context)
                    is Recipe.Favorites -> PickGroup(recipe.pick) { context.update(recipe.copy(pick = it)) }
                    is Recipe.KeepReady -> KeepReadyEditor(recipe, context)
                    is Recipe.Combine -> CombineEditor(recipe, context)
                }
            }
        }
    }

    if (deleting && saved != null) {
        DeleteSourceDialog(
            source = saved,
            data = data,
            onDelete = {
                model.deleteSource(saved.id)
                back()
            },
            onDismiss = { deleting = false },
        )
    }
    if (discarding) {
        AlertDialog(
            onDismissRequest = { discarding = false },
            title = { Text(stringResource(R.string.dialog_unsaved_title)) },
            confirmButton = {
                TextButton(onClick = {
                    discarding = false
                    back()
                }) { Text(stringResource(R.string.action_discard)) }
            },
            dismissButton = { TextButton({ discarding = false }) { Text(stringResource(R.string.action_keep_editing)) } },
        )
    }
}

@Composable
private fun problemText(context: EditorContext, vararg problems: Problem): String? =
    problems.firstOrNull { it in context.problems }?.let { stringResource(it.label) }

@Composable
private fun PickGroup(pick: Pick, onChange: (Pick) -> Unit) {
    ChoiceGroup(stringResource(R.string.selection_mode_title)) {
        Pick.entries.forEachIndexed { index, option ->
            RadioItem(stringResource(option.label), option == pick, onClick = { onChange(option) }, shapes = segment(index, Pick.entries.size))
        }
    }
}

@Composable
private fun ChipGroup(title: String, error: String?, content: @Composable () -> Unit) {
    Column {
        SectionHeader(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        if (error != null) InlineError(error)
    }
}

@Composable
private fun Toggle(label: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(label)) },
        leadingIcon = if (selected) {
            { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
    )
}

@Composable
private fun WallhavenEditor(recipe: Recipe.Wallhaven, context: EditorContext) {
    val update = context.update
    OutlinedTextField(
        value = recipe.query,
        onValueChange = { update(recipe.copy(query = it)) },
        label = { Text(stringResource(R.string.wallhaven_search)) },
        supportingText = { Text(stringResource(R.string.wallhaven_search_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    ChipGroup(stringResource(R.string.wallhaven_categories), problemText(context, Problem.WALLHAVEN_CATEGORY)) {
        Toggle(R.string.wallhaven_general, recipe.general) { update(recipe.copy(general = !recipe.general)) }
        Toggle(R.string.wallhaven_anime, recipe.anime) { update(recipe.copy(anime = !recipe.anime)) }
        Toggle(R.string.wallhaven_people, recipe.people) { update(recipe.copy(people = !recipe.people)) }
    }
    ChipGroup(stringResource(R.string.wallhaven_purity), problemText(context, Problem.WALLHAVEN_PURITY, Problem.WALLHAVEN_KEY)) {
        Toggle(R.string.wallhaven_sfw, recipe.sfw) { update(recipe.copy(sfw = !recipe.sfw)) }
        Toggle(R.string.wallhaven_sketchy, recipe.sketchy) { update(recipe.copy(sketchy = !recipe.sketchy)) }
        Toggle(R.string.wallhaven_nsfw, recipe.nsfw) { update(recipe.copy(nsfw = !recipe.nsfw)) }
    }
    ChipGroup(stringResource(R.string.wallhaven_aspect_ratio), problemText(context, Problem.WALLHAVEN_ASPECT)) {
        Toggle(R.string.wallhaven_portrait, recipe.portrait) { update(recipe.copy(portrait = !recipe.portrait)) }
        Toggle(R.string.wallhaven_landscape, recipe.landscape) { update(recipe.copy(landscape = !recipe.landscape)) }
    }
    DropdownField(
        label = stringResource(R.string.wallhaven_order),
        options = Sorting.entries,
        selected = recipe.sorting,
        onSelect = { update(recipe.copy(sorting = it)) },
        modifier = Modifier.fillMaxWidth(),
    ) { stringResource(it.label) }
}

@Composable
private fun ChosenGroup(title: String, chosen: List<String>, error: String?, action: String, onChoose: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title)
        if (chosen.isNotEmpty()) Text(chosen.joinToString(), style = MaterialTheme.typography.bodyLarge)
        if (error != null) InlineError(error)
        OutlinedButton(onClick = onChoose) { Text(action) }
    }
}

@Composable
private fun <T : Any> RemoteSheet(
    title: String,
    failure: String,
    load: suspend () -> T?,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    val result by produceState<Result<T>?>(null, attempt) {
        value = null
        value = load()?.let { Result.success(it) } ?: Result.failure(IllegalStateException())
    }
    MoeSheet(title, onDismiss) {
        val loaded = result
        when {
            loaded == null -> SheetLoading()
            loaded.isFailure -> SheetFailure(failure) { attempt++ }
            else -> content(loaded.getOrThrow())
        }
    }
}

@Composable
private fun NekosBestEditor(recipe: Recipe.NekosBest, context: EditorContext) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.nekos_best_categories_title)
    ChosenGroup(
        title = title,
        chosen = recipe.categories.sorted().map { it.categoryLabel() },
        error = problemText(context, Problem.NEKOS_BEST_CATEGORY),
        action = stringResource(R.string.action_choose_categories),
        onChoose = { choosing = true },
    )
    PickGroup(recipe.pick) { context.update(recipe.copy(pick = it)) }
    if (choosing) {
        RemoteSheet(title, stringResource(R.string.categories_unavailable), context.model::categories, { choosing = false }) { categories ->
            SheetList {
                items((categories + recipe.categories).distinct().sorted()) { category ->
                    val selected = category in recipe.categories
                    CheckItem(category.categoryLabel(), selected, onChange = {
                        context.update(
                            recipe.copy(categories = if (selected) recipe.categories - category else (recipe.categories + category).sorted()),
                        )
                    })
                }
            }
        }
    }
}

@Composable
private fun PandoraEditor(recipe: Recipe.Pandora, context: EditorContext) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.pandora_channels_title)
    ChosenGroup(
        title = title,
        chosen = recipe.channels.map(Channel::name),
        error = problemText(context, Problem.PANDORA_CHANNEL),
        action = stringResource(R.string.action_choose_channels),
        onChoose = { choosing = true },
    )
    if (choosing) {
        RemoteSheet(title, stringResource(R.string.channels_unavailable), context.model::channels, { choosing = false }) { listings ->
            SheetList {
                items(listings, key = { it.id }) { listing ->
                    val selected = recipe.channels.any { it.id == listing.id }
                    CheckItem(
                        label = listing.name,
                        checked = selected,
                        onChange = {
                            context.update(
                                recipe.copy(
                                    channels = if (selected) {
                                        recipe.channels.filterNot { it.id == listing.id }
                                    } else {
                                        recipe.channels + Channel(listing.id, listing.name)
                                    },
                                ),
                            )
                        },
                        detail = listing.subscribers?.let { pluralStringResource(R.plurals.pandora_subscribers, it, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderEditor(recipe: Recipe.Folder, context: EditorContext) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) context.update(context.model.folder(tree, recipe))
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.folder_title), detail = stringResource(R.string.folder_detail))
        if (recipe.label.isEmpty()) {
            EmptyReference(stringResource(R.string.folder_none))
        } else {
            SegmentedListItem(shapes = segment(0, 1), leadingContent = { SourceGlyph(Kind.FOLDER) }) { Text(recipe.label) }
        }
        problemText(context, Problem.FOLDER_MISSING)?.let { InlineError(it) }
        OutlinedButton(onClick = { launcher.launch(null) }) { Text(stringResource(R.string.action_choose_folder)) }
    }
    PickGroup(recipe.pick) { context.update(recipe.copy(pick = it)) }
}

@Composable
private fun EmptyReference(message: String) {
    SegmentedListItem(shapes = segment(0, 1)) {
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReferenceItem(
    source: Source,
    data: AppData,
    shapes: ListItemShapes,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    handle: (@Composable () -> Unit)? = null,
) {
    SegmentedListItem(
        onClick = onOpen,
        shapes = shapes,
        modifier = modifier,
        leadingContent = { SourceGlyph(source.recipe.kind) },
        supportingContent = { Text(source.summary(data), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                handle?.invoke()
                IconButton(onClick = onRemove) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_remove_named, source.name))
                }
            }
        },
    ) { Text(source.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun ReferenceActions(candidates: List<Source>, keepOpen: Boolean = false, onChoose: (Source) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { choosing = true }, enabled = candidates.isNotEmpty()) {
        Text(stringResource(R.string.action_choose_source))
    }
    if (choosing) {
        MoeSheet(stringResource(R.string.source_reference_picker_title), { choosing = false }) {
            SheetList {
                items(candidates, key = Source::id) { source ->
                    SourceItem(source.recipe.kind, source.name, stringResource(source.recipe.kind.label), onClick = {
                        if (!keepOpen || candidates.size == 1) choosing = false
                        onChoose(source)
                    })
                }
            }
        }
    }
}

@Composable
private fun KeepReadyEditor(recipe: Recipe.KeepReady, context: EditorContext) {
    val update = context.update
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.source_slot_title))
        val input = context.data.source(recipe.sourceId)
        if (input == null) {
            EmptyReference(stringResource(R.string.source_slot_empty))
        } else {
            ReferenceItem(
                source = input,
                data = context.data,
                shapes = segment(0, 1),
                onOpen = { context.open(Route.Editor(input.id, input.recipe.kind)) },
                onRemove = { update(recipe.copy(sourceId = null)) },
            )
        }
        problemText(context, Problem.KEEP_READY_SOURCE, Problem.INPUT_CYCLE, Problem.INPUT_MISSING)?.let { InlineError(it) }
        ReferenceActions(context.data.eligibleInputs(context.draft)) { update(recipe.copy(sourceId = it.id)) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        val prepare = recipe.prepare
        SwitchItem(
            title = stringResource(R.string.source_name_prefetch),
            detail = stringResource(R.string.prefetch_description),
            checked = prepare != null,
            onChange = { update(recipe.copy(prepare = if (it) Prepare() else null)) },
            shapes = segment(0, if (prepare == null) 1 else 2),
        )
        if (prepare != null) {
            IntSliderItem(
                label = stringResource(R.string.prefetch_images_ready),
                value = prepare.count,
                range = Prepare.COUNT,
                onChange = { update(recipe.copy(prepare = prepare.copy(count = it))) },
                shapes = segment(1, 2),
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        val save = recipe.save
        SwitchItem(
            title = stringResource(R.string.source_name_cache),
            detail = stringResource(R.string.cache_description),
            checked = save != null,
            onChange = { update(recipe.copy(save = if (it) Save() else null)) },
            shapes = segment(0, if (save == null) 1 else 2),
        )
        if (save != null) {
            IntSliderItem(
                label = stringResource(R.string.cache_images_to_keep),
                value = save.count,
                range = Save.COUNT,
                increment = Save.STEP,
                onChange = { update(recipe.copy(save = save.copy(count = it))) },
                shapes = segment(1, 2),
            )
        }
    }
    recipe.save?.let { save ->
        DropdownField(
            label = stringResource(R.string.cache_refresh_interval),
            options = Refresh.entries,
            selected = save.refresh,
            onSelect = { update(recipe.copy(save = save.copy(refresh = it))) },
            modifier = Modifier.fillMaxWidth(),
        ) { stringResource(it.label) }
    }
    problemText(context, Problem.KEEP_READY_OPTION)?.let { InlineError(it) }
}

@Composable
private fun CombineEditor(recipe: Recipe.Combine, context: EditorContext) {
    val update = context.update
    val haptic = LocalHapticFeedback.current
    val earlier = stringResource(R.string.action_move_earlier)
    val later = stringResource(R.string.action_move_later)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.source_list_title))
        val inputs = recipe.sourceIds.mapNotNull(context.data::source)
        val move = { from: Int, to: Int -> update(recipe.copy(sourceIds = inputs.map(Source::id).moved(from, to))) }
        if (inputs.isEmpty()) {
            EmptyReference(stringResource(R.string.source_slot_empty))
        } else {
            ReorderableColumn(
                list = inputs,
                onSettle = move,
                onMove = { haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) { index, input, dragging ->
                key(input.id) {
                    ReorderableItem {
                        val elevation by animateDpAsState(if (dragging) 8.dp else 0.dp)
                        val shapes = segment(index, inputs.size)
                        ReferenceItem(
                            source = input,
                            data = context.data,
                            shapes = shapes,
                            onOpen = { context.open(Route.Editor(input.id, input.recipe.kind)) },
                            onRemove = { update(recipe.copy(sourceIds = recipe.sourceIds - input.id)) },
                            modifier = Modifier
                                .shadow(elevation, shapes.shape)
                                .semantics {
                                    customActions = listOfNotNull(
                                        CustomAccessibilityAction(earlier) {
                                            move(index, index - 1)
                                            true
                                        }.takeIf { index > 0 },
                                        CustomAccessibilityAction(later) {
                                            move(index, index + 1)
                                            true
                                        }.takeIf { index < inputs.lastIndex },
                                    )
                                },
                            handle = {
                                Icon(
                                    painterResource(R.drawable.ic_drag_handle),
                                    null,
                                    Modifier
                                        .draggableHandle(
                                            onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                                            onDragStopped = { haptic.performHapticFeedback(HapticFeedbackType.GestureEnd) },
                                        )
                                        .clearAndSetSemantics {}
                                        .padding(12.dp),
                                )
                            },
                        )
                    }
                }
            }
        }
        problemText(context, Problem.COMBINE_SOURCES, Problem.INPUT_CYCLE, Problem.INPUT_MISSING)?.let { InlineError(it) }
        ReferenceActions(context.data.eligibleInputs(context.draft).filterNot { it.id in recipe.sourceIds }, keepOpen = true) {
            update(recipe.copy(sourceIds = recipe.sourceIds + it.id))
        }
    }
    ChoiceGroup(stringResource(R.string.selection_mode_title)) {
        CombineMode.entries.forEachIndexed { index, mode ->
            RadioItem(
                label = stringResource(mode.label),
                selected = mode == recipe.mode,
                onClick = { update(recipe.copy(mode = mode)) },
                shapes = segment(index, CombineMode.entries.size),
                detail = stringResource(mode.detail),
            )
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
