package dev.leeeet.wallpapermoe.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.data.moeJson
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.BingResolution
import dev.leeeet.wallpapermoe.model.Channel
import dev.leeeet.wallpapermoe.model.CombineMode
import dev.leeeet.wallpapermoe.model.LemmySort
import dev.leeeet.wallpapermoe.model.LemmyType
import dev.leeeet.wallpapermoe.model.OwallStyle
import dev.leeeet.wallpapermoe.model.PixabayCategory
import dev.leeeet.wallpapermoe.model.PixabayColor
import dev.leeeet.wallpapermoe.model.PixabayContent
import dev.leeeet.wallpapermoe.model.Pick
import dev.leeeet.wallpapermoe.model.PixivFeed
import dev.leeeet.wallpapermoe.model.PixivRanking
import dev.leeeet.wallpapermoe.model.Problem
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Refresh
import dev.leeeet.wallpapermoe.model.Save
import dev.leeeet.wallpapermoe.model.Sorting
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.model.eligibleInputs
import dev.leeeet.wallpapermoe.model.generatedName
import dev.leeeet.wallpapermoe.model.inputs
import dev.leeeet.wallpapermoe.model.newRecipe
import dev.leeeet.wallpapermoe.model.problems
import java.util.Locale
import java.util.UUID
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

private val SourceSaver = Saver<Source, String>(
    save = { moeJson.encodeToString(it) },
    restore = { moeJson.decodeFromString<Source>(it) },
)

private val ProblemsSaver = Saver<Set<Problem>, String>(
    save = { problems -> problems.joinToString(",") { it.name } },
    restore = { names -> names.split(",").filter(String::isNotEmpty).map(Problem::valueOf).toSet() },
)

private fun Problem.subject(source: Source): Any? {
    val recipe = source.recipe
    return when (this) {
        Problem.NAME_TAKEN -> source.name
        Problem.WALLHAVEN_CATEGORY -> (recipe as? Recipe.Wallhaven)?.run { listOf(general, anime, people) }
        Problem.WALLHAVEN_PURITY, Problem.WALLHAVEN_KEY -> (recipe as? Recipe.Wallhaven)?.run { listOf(sfw, sketchy, nsfw) }
        Problem.WALLHAVEN_ASPECT -> (recipe as? Recipe.Wallhaven)?.run { listOf(portrait, landscape) }
        Problem.PIXIV_ACCOUNT -> null
        Problem.PIXIV_CONTENT, Problem.PIXIV_NO_ADULT_RANKING -> (recipe as? Recipe.Pixiv)?.run { listOf(safe, suggestive, adult, feed, ranking) }
        Problem.PIXIV_ASPECT -> (recipe as? Recipe.Pixiv)?.run { listOf(portrait, landscape) }
        Problem.PIXIV_ARTIST -> (recipe as? Recipe.Pixiv)?.run { listOf(feed, artist) }
        Problem.PIXIV_TAG -> (recipe as? Recipe.Pixiv)?.run { listOf(feed, tag) }
        Problem.UNSPLASH_ASPECT -> (recipe as? Recipe.Unsplash)?.run { listOf(portrait, landscape) }
        Problem.NEKOS_BEST_CATEGORY -> (recipe as? Recipe.NekosBest)?.categories
        Problem.PANDORA_CHANNEL -> (recipe as? Recipe.Pandora)?.channels
        Problem.FOLDER_MISSING -> (recipe as? Recipe.Folder)?.treeUri
        Problem.SPOTLIGHT_ASPECT -> (recipe as? Recipe.Spotlight)?.run { listOf(portrait, landscape) }
        Problem.PIXABAY_ASPECT -> (recipe as? Recipe.Pixabay)?.run { listOf(portrait, landscape) }
        Problem.LEMMY_COMMUNITY -> (recipe as? Recipe.Lemmy)?.community
        Problem.SAVE_FOR_LATER_SOURCE -> (recipe as? Recipe.SaveForLater)?.sourceId
        Problem.COMBINE_SOURCES, Problem.INPUT_MISSING, Problem.INPUT_CYCLE -> recipe.inputs
    }
}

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
    val kindLabel = stringResource(route.kind.label)
    val original = rememberSaveable(saver = SourceSaver) {
        data.source(route.sourceId)
            ?: Source(UUID.randomUUID().toString(), "", route.kind.newRecipe())
    }
    var draft by rememberSaveable(stateSaver = SourceSaver) { mutableStateOf(original) }
    var reported by rememberSaveable(stateSaver = ProblemsSaver) { mutableStateOf(emptySet<Problem>()) }
    val edit = { next: Source ->
        reported = reported.filterTo(mutableSetOf()) { it.subject(draft) == it.subject(next) }
        draft = next
    }
    var discarding by rememberSaveable { mutableStateOf(false) }
    val saved = data.source(original.id)
    val problems = data.problems(draft)
    val changed = draft != original
    val leave = { if (changed) discarding = true else back() }
    val shown = problems.filter { it in reported }
    val automaticName = data.sources.filterNot { it.id == draft.id }.generatedName(kindLabel)
    val save = {
        reported = problems.toSet()
        if (problems.isEmpty()) {
            val named = if (draft.name.isBlank()) draft.copy(name = automaticName) else draft
            if (named != saved) model.saveSource(named)
            back()
        }
    }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val recipe = draft.recipe as? Recipe.Combine ?: return@rememberReorderableLazyListState
        val fromIndex = recipe.sourceIds.indexOf(from.key)
        val toIndex = recipe.sourceIds.indexOf(to.key)
        if (fromIndex >= 0 && toIndex >= 0) {
            edit(draft.copy(recipe = recipe.copy(sourceIds = recipe.sourceIds.moved(fromIndex, toIndex))))
            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }

    BackHandler(enabled = changed) { discarding = true }
    Scaffold(
        containerColor = pageColor,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
        topBar = {
            TopAppBar(
                colors = pageBarColors(),
                title = { Text(stringResource(draft.recipe.kind.label)) },
                navigationIcon = { IconAction(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onClick = leave) },
                actions = {
                    Button(onClick = save, modifier = Modifier.padding(horizontal = 4.dp)) { Text(stringResource(R.string.action_save)) }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            LazyColumn(
                modifier = Modifier.contentWidth().fillMaxHeight().align(Alignment.TopCenter),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                val duplicate = Problem.NAME_TAKEN in shown
                item(key = "editor:name") {
                    StandardMotion {
                        OutlinedTextField(
                            value = draft.name,
                            onValueChange = { edit(draft.copy(name = it)) },
                            label = { Text(stringResource(R.string.source_name_label)) },
                            placeholder = { Text(automaticName) },
                            supportingText = { Text(stringResource(if (duplicate) Problem.NAME_TAKEN.label else R.string.source_name_hint)) },
                            isError = duplicate,
                            trailingIcon = if (duplicate) {
                                { Icon(painterResource(R.drawable.ic_error), null) }
                            } else {
                                null
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                val context = EditorContext(data, draft, shown, model, open) { edit(draft.copy(recipe = it)) }
                when (val recipe = draft.recipe) {
                    is Recipe.Combine -> combineEditor(recipe, context, listState, reorder)
                    else -> item(key = "editor:recipe") {
                        Column(Modifier.padding(top = SECTION_GAP), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            when (recipe) {
                                is Recipe.Wallhaven -> WallhavenEditor(recipe, context)
                                is Recipe.Pixiv -> PixivEditor(recipe, context)
                                is Recipe.Unsplash -> UnsplashEditor(recipe, context)
                                is Recipe.NekosBest -> NekosBestEditor(recipe, context)
                                is Recipe.Pandora -> PandoraEditor(recipe, context)
                                is Recipe.Folder -> FolderEditor(recipe, context)
                                is Recipe.Favorites -> PickGroup(recipe.pick) { context.update(recipe.copy(pick = it)) }
                                is Recipe.SaveForLater -> SaveForLaterEditor(recipe, context)
                                is Recipe.Picsum -> PickGroup(recipe.pick) { context.update(recipe.copy(pick = it)) }
                                is Recipe.Bing -> BingEditor(recipe, context)
                                is Recipe.Wikipedia -> PickGroup(recipe.pick) { context.update(recipe.copy(pick = it)) }
                                is Recipe.Nasa -> PickGroup(recipe.pick) { context.update(recipe.copy(pick = it)) }
                                is Recipe.Spotlight -> SpotlightEditor(recipe, context)
                                is Recipe.Pixel -> PixelEditor(recipe, context)
                                is Recipe.Owalls -> OwallsEditor(recipe, context)
                                is Recipe.Lemmy -> LemmyEditor(recipe, context)
                                is Recipe.Pixabay -> PixabayEditor(recipe, context)
                                is Recipe.Combine -> Unit
                            }
                        }
                    }
                }
            }
        }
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
private fun ChipGroup(title: String, hint: Problem, context: EditorContext, vararg problems: Problem, content: @Composable FlowRowScope.() -> Unit) {
    Column {
        SectionHeader(title, detail = stringResource(hint.label), error = problemText(context, *problems))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun Toggle(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
    )
}

@Composable
private fun WallhavenEditor(recipe: Recipe.Wallhaven, context: EditorContext) {
    val update = context.update
    InputField(
        value = recipe.query,
        onChange = { update(recipe.copy(query = it)) },
        label = stringResource(R.string.search_label),
        hint = stringResource(R.string.wallhaven_search_hint),
        error = null,
        keyboard = KeyboardOptions(imeAction = ImeAction.Done),
    )
    ChipGroup(stringResource(R.string.wallhaven_categories), Problem.WALLHAVEN_CATEGORY, context, Problem.WALLHAVEN_CATEGORY) {
        Toggle(stringResource(R.string.wallhaven_general), recipe.general) { update(recipe.copy(general = !recipe.general)) }
        Toggle(stringResource(R.string.wallhaven_anime), recipe.anime) { update(recipe.copy(anime = !recipe.anime)) }
        Toggle(stringResource(R.string.wallhaven_people), recipe.people) { update(recipe.copy(people = !recipe.people)) }
    }
    val purityHint = if (context.data.wallhavenKey.isBlank()) Problem.WALLHAVEN_KEY else Problem.WALLHAVEN_PURITY
    ChipGroup(stringResource(R.string.wallhaven_purity), purityHint, context, Problem.WALLHAVEN_PURITY, Problem.WALLHAVEN_KEY) {
        Toggle(stringResource(R.string.wallhaven_sfw), recipe.sfw) { update(recipe.copy(sfw = !recipe.sfw)) }
        Toggle(stringResource(R.string.wallhaven_sketchy), recipe.sketchy) { update(recipe.copy(sketchy = !recipe.sketchy)) }
        Toggle(stringResource(R.string.wallhaven_nsfw), recipe.nsfw) { update(recipe.copy(nsfw = !recipe.nsfw)) }
    }
    ChipGroup(stringResource(R.string.orientation_title), Problem.WALLHAVEN_ASPECT, context, Problem.WALLHAVEN_ASPECT) {
        Toggle(stringResource(R.string.orientation_portrait), recipe.portrait) { update(recipe.copy(portrait = !recipe.portrait)) }
        Toggle(stringResource(R.string.orientation_landscape), recipe.landscape) { update(recipe.copy(landscape = !recipe.landscape)) }
    }
    ChoiceItem(
        title = stringResource(R.string.wallhaven_order),
        options = Sorting.entries,
        selected = recipe.sorting,
        onSelect = { update(recipe.copy(sorting = it)) },
        shapes = segment(0, 1),
    ) { stringResource(it.label) }
}

@Composable
private fun PixivEditor(recipe: Recipe.Pixiv, context: EditorContext) {
    val update = context.update
    if (context.data.pixiv == null) {
        PickerItem(
            title = stringResource(R.string.pixiv_account_title),
            value = stringResource(R.string.pixiv_signed_out),
            error = problemText(context, Problem.PIXIV_ACCOUNT),
            onClick = { context.open(Route.PixivSignIn) },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        val ranking = recipe.feed == PixivFeed.RANKING
        ChoiceItem(
            title = stringResource(R.string.pixiv_feed_title),
            options = PixivFeed.entries,
            selected = recipe.feed,
            onSelect = { update(recipe.copy(feed = it)) },
            shapes = segment(0, if (ranking) 2 else 1),
        ) { stringResource(it.label) }
        if (ranking) {
            ChoiceItem(
                title = stringResource(R.string.pixiv_ranking_title),
                options = PixivRanking.entries,
                selected = recipe.ranking,
                onSelect = { update(recipe.copy(ranking = it)) },
                shapes = segment(1, 2),
            ) { stringResource(it.label) }
        }
    }
    when (recipe.feed) {
        PixivFeed.ARTIST -> InputField(
            value = recipe.artist,
            onChange = { update(recipe.copy(artist = it)) },
            label = stringResource(R.string.pixiv_artist_label),
            hint = stringResource(R.string.pixiv_artist_hint),
            error = problemText(context, Problem.PIXIV_ARTIST),
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        )
        PixivFeed.SEARCH -> {
            InputField(
                value = recipe.tag,
                onChange = { update(recipe.copy(tag = it)) },
                label = stringResource(R.string.pixiv_tag_label),
                hint = stringResource(R.string.pixiv_tag_hint),
                error = problemText(context, Problem.PIXIV_TAG),
                keyboard = KeyboardOptions(imeAction = ImeAction.Done),
            )
            if (context.data.pixiv?.premium == true) {
                ChoiceItem(
                    title = stringResource(R.string.pixiv_min_bookmarks),
                    options = Recipe.Pixiv.MIN_BOOKMARKS,
                    selected = recipe.minBookmarks,
                    onSelect = { update(recipe.copy(minBookmarks = it)) },
                    shapes = segment(0, 1),
                ) {
                    if (it == 0) stringResource(R.string.pixiv_min_bookmarks_any) else stringResource(R.string.pixiv_min_bookmarks_value, count(it))
                }
            }
        }
        else -> Unit
    }
    ChipGroup(
        stringResource(R.string.pixiv_content_title),
        Problem.PIXIV_CONTENT,
        context,
        Problem.PIXIV_CONTENT,
        Problem.PIXIV_NO_ADULT_RANKING,
    ) {
        Toggle(stringResource(R.string.pixiv_content_safe), recipe.safe) { update(recipe.copy(safe = !recipe.safe)) }
        Toggle(stringResource(R.string.pixiv_content_suggestive), recipe.suggestive) { update(recipe.copy(suggestive = !recipe.suggestive)) }
        Toggle(stringResource(R.string.pixiv_content_adult), recipe.adult) { update(recipe.copy(adult = !recipe.adult)) }
    }
    ChipGroup(stringResource(R.string.orientation_title), Problem.PIXIV_ASPECT, context, Problem.PIXIV_ASPECT) {
        Toggle(stringResource(R.string.orientation_portrait), recipe.portrait) { update(recipe.copy(portrait = !recipe.portrait)) }
        Toggle(stringResource(R.string.orientation_landscape), recipe.landscape) { update(recipe.copy(landscape = !recipe.landscape)) }
    }
    SwitchItem(
        title = stringResource(R.string.pixiv_hide_ai),
        detail = null,
        checked = recipe.hideAi,
        onChange = { update(recipe.copy(hideAi = it)) },
        shapes = segment(0, 1),
    )
}

@Composable
private fun UnsplashEditor(recipe: Recipe.Unsplash, context: EditorContext) {
    val update = context.update
    InputField(
        value = recipe.query,
        onChange = { update(recipe.copy(query = it)) },
        label = stringResource(R.string.search_label),
        hint = stringResource(R.string.unsplash_search_hint),
        error = null,
        keyboard = KeyboardOptions(imeAction = ImeAction.Done),
    )
    ChipGroup(stringResource(R.string.orientation_title), Problem.UNSPLASH_ASPECT, context, Problem.UNSPLASH_ASPECT) {
        Toggle(stringResource(R.string.orientation_portrait), recipe.portrait) { update(recipe.copy(portrait = !recipe.portrait)) }
        Toggle(stringResource(R.string.orientation_landscape), recipe.landscape) { update(recipe.copy(landscape = !recipe.landscape)) }
    }
}

@Composable
private fun BingEditor(recipe: Recipe.Bing, context: EditorContext) {
    ChoiceItem(
        title = stringResource(R.string.bing_resolution_title),
        options = BingResolution.entries,
        selected = recipe.resolution,
        onSelect = { context.update(recipe.copy(resolution = it)) },
        shapes = segment(0, 1),
    ) { it.label }
}

@Composable
private fun SpotlightEditor(recipe: Recipe.Spotlight, context: EditorContext) {
    val update = context.update
    val countries = remember { listOf("") + Locale.getISOCountries().sorted() }
    ChoiceItem(
        title = stringResource(R.string.spotlight_country_title),
        options = countries,
        selected = recipe.country,
        onSelect = { update(recipe.copy(country = it)) },
        shapes = segment(0, 1),
    ) { if (it.isEmpty()) stringResource(R.string.spotlight_country_default) else it }
    ChipGroup(stringResource(R.string.orientation_title), Problem.SPOTLIGHT_ASPECT, context, Problem.SPOTLIGHT_ASPECT) {
        Toggle(stringResource(R.string.orientation_portrait), recipe.portrait) { update(recipe.copy(portrait = !recipe.portrait)) }
        Toggle(stringResource(R.string.orientation_landscape), recipe.landscape) { update(recipe.copy(landscape = !recipe.landscape)) }
    }
}

@Composable
private fun PixelEditor(recipe: Recipe.Pixel, context: EditorContext) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.pixel_category_title)
    PickerItem(
        title = title,
        value = recipe.category.ifEmpty { stringResource(R.string.pixel_category_all) },
        error = null,
        onClick = { choosing = true },
    )
    if (choosing) {
        RemoteSheet(
            title = title,
            failure = stringResource(R.string.pixel_categories_unavailable),
            load = context.model::pixelCategories,
            onDismiss = { choosing = false },
        ) { categories ->
            SheetList {
                segmentedItems(listOf("") + categories, key = { it }) { category, shapes ->
                    RadioItem(
                        label = category.ifEmpty { stringResource(R.string.pixel_category_all) },
                        selected = recipe.category == category,
                        onClick = {
                            context.update(recipe.copy(category = category))
                            choosing = false
                        },
                        shapes = shapes,
                    )
                }
            }
        }
    }
}

@Composable
private fun OwallsEditor(recipe: Recipe.Owalls, context: EditorContext) {
    ChoiceItem(
        title = stringResource(R.string.owall_style_title),
        options = OwallStyle.entries,
        selected = recipe.style,
        onSelect = { context.update(recipe.copy(style = it)) },
        shapes = segment(0, 1),
    ) { stringResource(it.label) }
}

@Composable
private fun LemmyEditor(recipe: Recipe.Lemmy, context: EditorContext) {
    val update = context.update
    InputField(
        value = recipe.community,
        onChange = { update(recipe.copy(community = it)) },
        label = stringResource(R.string.lemmy_community_label),
        hint = stringResource(R.string.lemmy_community_hint),
        error = problemText(context, Problem.LEMMY_COMMUNITY),
        keyboard = KeyboardOptions(imeAction = ImeAction.Done),
    )
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        ChoiceItem(
            title = stringResource(R.string.wallhaven_order),
            options = LemmySort.entries,
            selected = recipe.sort,
            onSelect = { update(recipe.copy(sort = it)) },
            shapes = segment(0, 2),
        ) { stringResource(it.label) }
        ChoiceItem(
            title = stringResource(R.string.lemmy_type_title),
            options = LemmyType.entries,
            selected = recipe.postType,
            onSelect = { update(recipe.copy(postType = it)) },
            shapes = segment(1, 2),
        ) { stringResource(it.label) }
    }
}

@Composable
private fun PixabayEditor(recipe: Recipe.Pixabay, context: EditorContext) {
    val update = context.update
    InputField(
        value = recipe.query,
        onChange = { update(recipe.copy(query = it)) },
        label = stringResource(R.string.search_label),
        hint = stringResource(R.string.wallhaven_search_hint),
        error = null,
        keyboard = KeyboardOptions(imeAction = ImeAction.Done),
    )
    ChoiceItem(
        title = stringResource(R.string.wallhaven_categories),
        options = PixabayCategory.entries,
        selected = recipe.category,
        onSelect = { update(recipe.copy(category = it)) },
        shapes = segment(0, 1),
    ) { stringResource(it.label) }
    ChipGroup(stringResource(R.string.orientation_title), Problem.PIXABAY_ASPECT, context, Problem.PIXABAY_ASPECT) {
        Toggle(stringResource(R.string.orientation_portrait), recipe.portrait) { update(recipe.copy(portrait = !recipe.portrait)) }
        Toggle(stringResource(R.string.orientation_landscape), recipe.landscape) { update(recipe.copy(landscape = !recipe.landscape)) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        ChoiceItem(
            title = stringResource(R.string.pixabay_color_title),
            options = PixabayColor.entries,
            selected = recipe.color,
            onSelect = { update(recipe.copy(color = it)) },
            shapes = segment(0, 2),
        ) { stringResource(it.label) }
        ChoiceItem(
            title = stringResource(R.string.pixabay_content_title),
            options = PixabayContent.entries,
            selected = recipe.content,
            onSelect = { update(recipe.copy(content = it)) },
            shapes = segment(1, 2),
        ) { stringResource(it.label) }
    }
}

@Composable
private fun InputField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    hint: String,
    error: String?,
    keyboard: KeyboardOptions,
) {
    val focus = LocalFocusManager.current
    StandardMotion {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            supportingText = { Text(error ?: hint) },
            isError = error != null,
            trailingIcon = error?.let { { Icon(painterResource(R.drawable.ic_error), null) } },
            singleLine = true,
            keyboardOptions = keyboard,
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PickerItem(title: String, value: String?, error: String?, onClick: () -> Unit) {
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        onClick = onClick,
        shapes = segment(0, 1),
        colors = segmentColors(),
        modifier = if (error != null) Modifier.semantics { error(error) } else Modifier,
        supportingContent = {
            if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error)
            } else {
                Text(value ?: stringResource(R.string.picker_nothing_chosen))
            }
        },
        trailingContent = error?.let { { Icon(painterResource(R.drawable.ic_error), null, tint = MaterialTheme.colorScheme.error) } },
    ) { Text(title) }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NekosBestEditor(recipe: Recipe.NekosBest, context: EditorContext) {
    var attempt by remember { mutableIntStateOf(0) }
    val loaded by produceState<Result<List<String>>?>(null, attempt) {
        value = null
        value = context.model.categories()?.let { Result.success(it) } ?: Result.failure(IllegalStateException())
    }
    val available = loaded?.getOrNull()
    ChipGroup(stringResource(R.string.nekos_best_categories_title), Problem.NEKOS_BEST_CATEGORY, context, Problem.NEKOS_BEST_CATEGORY) {
        available?.plus(recipe.categories)?.distinct()?.sorted()?.forEach { category ->
            val selected = category in recipe.categories
            Toggle(category.categoryLabel(), selected) {
                context.update(recipe.copy(categories = if (selected) recipe.categories - category else (recipe.categories + category).sorted()))
            }
        }
        if (loaded == null) LoadingIndicator(Modifier.size(FilterChipDefaults.Height).align(Alignment.CenterVertically))
    }
    if (loaded?.isFailure == true) {
        Column {
            InlineError(stringResource(R.string.categories_unavailable))
            TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.action_try_again)) }
        }
    }
    PickGroup(recipe.pick) { context.update(recipe.copy(pick = it)) }
}

@Composable
private fun PandoraEditor(recipe: Recipe.Pandora, context: EditorContext) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.pandora_channels_title)
    PickerItem(
        title = title,
        value = recipe.channels.map(Channel::name).ifEmpty { null }?.joinToString(),
        error = problemText(context, Problem.PANDORA_CHANNEL),
        onClick = { choosing = true },
    )
    if (choosing) {
        RemoteSheet(title, stringResource(R.string.channels_unavailable), context.model::channels, { choosing = false }) { listings ->
            SheetList {
                segmentedItems(listings, key = { it.id }) { listing, shapes ->
                    val selected = recipe.channels.any { it.id == listing.id }
                    CheckItem(
                        label = listing.name,
                        checked = selected,
                        shapes = shapes,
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
    PickerItem(
        title = stringResource(R.string.folder_title),
        value = recipe.label.ifEmpty { null },
        error = problemText(context, Problem.FOLDER_MISSING),
        onClick = { launcher.launch(null) },
    )
    PickGroup(recipe.pick) { context.update(recipe.copy(pick = it)) }
}

@Composable
private fun EmptyReference(message: String, modifier: Modifier = Modifier) {
    SegmentedListItem(verticalAlignment = Alignment.CenterVertically, colors = segmentColors(), shapes = segment(0, 1), modifier = modifier) {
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
        leadingContent = { KindIcon(source.recipe.kind) },
        supportingContent = { Text(source.summary(data)) },
        trailingContent = {
            Row(Modifier.iconBounds(), verticalAlignment = Alignment.CenterVertically) {
                handle?.invoke()
                IconAction(R.drawable.ic_close, stringResource(R.string.action_remove_named, source.name), onClick = onRemove)
            }
        },
    ) { Text(source.name) }
}

@Composable
private fun SourceSheet(data: AppData, candidates: List<Source>, empty: String, onChoose: (Source) -> Unit, onDismiss: () -> Unit) {
    MoeSheet(stringResource(R.string.source_reference_picker_title), onDismiss) {
        if (candidates.isEmpty()) {
            Text(empty, Modifier.padding(horizontal = 24.dp, vertical = 16.dp), style = MaterialTheme.typography.bodyLarge)
        } else {
            SheetList {
                segmentedItems(candidates, key = Source::id) { source, shapes ->
                    SourceItem(
                        kind = source.recipe.kind,
                        title = source.name,
                        detail = source.summary(data),
                        shapes = shapes,
                        onClick = { onChoose(source) },
                        kindDescription = stringResource(source.recipe.kind.label),
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveForLaterEditor(recipe: Recipe.SaveForLater, context: EditorContext) {
    val update = context.update
    var choosing by rememberSaveable { mutableStateOf(false) }
    PickerItem(
        title = stringResource(R.string.source_slot_title),
        value = context.data.source(recipe.sourceId)?.name,
        error = problemText(context, Problem.SAVE_FOR_LATER_SOURCE, Problem.INPUT_CYCLE, Problem.INPUT_MISSING),
        onClick = { choosing = true },
    )
    if (choosing) {
        SourceChoiceSheet(
            title = stringResource(R.string.source_slot_title),
            data = context.data,
            sources = context.data.eligibleInputs(context.draft),
            empty = stringResource(context.data.noInputsReason(context.draft)),
            selectedId = recipe.sourceId,
            onSelect = {
                choosing = false
                update(recipe.copy(sourceId = it))
            },
            onDismiss = { choosing = false },
        )
    }
    val save = recipe.save
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        IntSliderItem(
            label = stringResource(R.string.cache_images_to_keep),
            value = save.count,
            range = Save.COUNT,
            increment = Save.STEP,
            onChange = { update(recipe.copy(save = save.copy(count = it))) },
            shapes = segment(0, 2),
        )
        ChoiceItem(
            title = stringResource(R.string.cache_refresh_interval),
            options = Refresh.entries,
            selected = save.refresh,
            onSelect = { update(recipe.copy(save = save.copy(refresh = it))) },
            shapes = segment(1, 2),
        ) { stringResource(it.label) }
    }
}


@StringRes
private fun AppData.noInputsReason(draft: Source): Int = when {
    sources.none { it.id != draft.id } -> R.string.picker_no_other_sources
    eligibleInputs(draft).isNotEmpty() -> R.string.picker_all_added
    else -> R.string.picker_all_use_this
}

private val SECTION_GAP = 16.dp - ListItemDefaults.SegmentedGap

private fun LazyListScope.combineEditor(recipe: Recipe.Combine, context: EditorContext, list: LazyListState, reorder: ReorderableLazyListState) {
    val update = context.update
    val inputs = recipe.sourceIds.mapNotNull(context.data::source)
    val move = { from: Int, to: Int -> update(recipe.copy(sourceIds = inputs.map(Source::id).moved(from, to))) }
    item(key = "editor:sources") {
        SectionHeader(
            title = stringResource(R.string.source_list_title),
            modifier = Modifier.animateItem().padding(top = SECTION_GAP),
            detail = stringResource(Problem.COMBINE_SOURCES.label),
            error = problemText(context, Problem.COMBINE_SOURCES, Problem.INPUT_CYCLE, Problem.INPUT_MISSING),
        )
    }
    if (inputs.isEmpty()) {
        item(key = "editor:no-sources") { EmptyReference(stringResource(R.string.source_slot_empty), Modifier.animateItem()) }
    }
    itemsIndexed(inputs, key = { _, input -> input.id }) { index, input ->
        ReorderableItem(reorder, key = input.id) {
            val interactions = remember { MutableInteractionSource() }
            ReferenceItem(
                source = input,
                data = context.data,
                shapes = segment(index, inputs.size),
                onOpen = { context.open(Route.Editor(input.id, input.recipe.kind)) },
                onRemove = { update(recipe.copy(sourceIds = recipe.sourceIds - input.id)) },
                interactionSource = interactions,
                modifier = Modifier.moveActions(moveLabels(), index, inputs.lastIndex) { to -> move(index, to) },
                handle = { DragHandle(list, input.id, inputs.map(Source::id), interactions) },
            )
        }
    }
    item(key = "editor:add-source") {
        Box(Modifier.animateItem().padding(top = 6.dp)) {
            var adding by rememberSaveable { mutableStateOf(false) }
            OutlinedButton(onClick = { adding = true }) {
                Icon(painterResource(R.drawable.ic_add), null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.action_add_source))
            }
            if (adding) {
                val candidates = context.data.eligibleInputs(context.draft).filterNot { it.id in recipe.sourceIds }
                SourceSheet(
                    data = context.data,
                    candidates = candidates,
                    empty = stringResource(context.data.noInputsReason(context.draft)),
                    onChoose = {
                        adding = false
                        update(recipe.copy(sourceIds = recipe.sourceIds + it.id))
                    },
                    onDismiss = { adding = false },
                )
            }
        }
    }
    item(key = "editor:mode") {
        Box(Modifier.animateItem().padding(top = SECTION_GAP)) {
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
    }
}
