package dev.leeeet.wallpapermoe.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Kind
import java.io.File
import kotlin.math.roundToInt

val ContentMaxWidth = 720.dp

fun Modifier.contentWidth(): Modifier = widthIn(max = ContentMaxWidth).fillMaxWidth()

val pageColor: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun pageBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(containerColor = pageColor, scrolledContainerColor = pageColor)

@Composable
fun segmentColors(): ListItemColors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright)

@Composable
fun switchItemColors(): ListItemColors = segmentColors().let {
    ListItemDefaults.segmentedColors(
        containerColor = it.containerColor,
        selectedContainerColor = it.containerColor,
        selectedContentColor = it.contentColor,
        selectedLeadingContentColor = it.leadingContentColor,
        selectedTrailingContentColor = it.trailingContentColor,
        selectedOverlineContentColor = it.overlineContentColor,
        selectedSupportingContentColor = it.supportingContentColor,
    )
}

@Composable
fun sheetItemColors(): ListItemColors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)

fun Modifier.iconBounds(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val inset = ICON_TARGET_INSET.roundToPx().coerceAtMost(placeable.height / 2)
    layout(placeable.width, placeable.height - 2 * inset) { placeable.place(0, -inset) }
}

private val ICON_TARGET_INSET = 12.dp

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, detail: String? = null, error: String? = null) {
    Column(modifier.padding(top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        if (error != null) {
            InlineError(error)
        } else if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, detail: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        SectionHeader(title, detail = detail)
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap), content = content)
    }
}

@Composable
fun segment(index: Int, count: Int): ListItemShapes = ListItemDefaults.segmentedShapes(index, count)

@Composable
fun EmptyState(@DrawableRes icon: Int, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun <T> ChoiceItem(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    shapes: ListItemShapes,
    optionLabel: @Composable (T) -> String,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        onClick = { choosing = true },
        shapes = shapes,
        colors = segmentColors(),
        supportingContent = { Text(optionLabel(selected)) },
    ) { Text(title) }
    if (choosing) {
        ChoiceDialog(title, options, selected, onSelect, onDismiss = { choosing = false }, optionLabel = optionLabel)
    }
}

@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    optionLabel: @Composable (T) -> String,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                for (option in options) {
                    val chosen = option == selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(selected = chosen, role = Role.RadioButton) {
                                onSelect(option)
                                onDismiss()
                            },
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = chosen, onClick = null)
                        Text(optionLabel(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoeSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.semantics { paneTitle = title }) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                Modifier.padding(horizontal = 24.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            content()
        }
    }
}

@Composable
fun SheetList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.selectableGroup().padding(horizontal = 16.dp),
        contentPadding = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        content = content,
    )
}

fun <T> LazyListScope.segmentedItems(
    items: List<T>,
    key: ((T) -> Any)? = null,
    content: @Composable (item: T, shapes: ListItemShapes) -> Unit,
) {
    itemsIndexed(items, key = key?.let { { _, item -> it(item) } }) { index, item -> content(item, segment(index, items.size)) }
}

@Composable
fun RadioItem(label: String, selected: Boolean, onClick: () -> Unit, shapes: ListItemShapes, detail: String? = null) {
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        selected = selected,
        onClick = onClick,
        shapes = shapes,
        colors = segmentColors(),
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        supportingContent = detail?.let { { Text(it) } },
    ) { Text(label) }
}

@Composable
fun CheckItem(label: String, checked: Boolean, onChange: (Boolean) -> Unit, shapes: ListItemShapes, detail: String? = null) {
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        checked = checked,
        onCheckedChange = onChange,
        shapes = shapes,
        colors = sheetItemColors(),
        leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
        supportingContent = detail?.let { { Text(it) } },
    ) { Text(label) }
}

@Composable
fun SwitchItem(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit, shapes: ListItemShapes) {
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        checked = checked,
        onCheckedChange = onChange,
        colors = switchItemColors(),
        shapes = shapes,
        modifier = Modifier.semantics { role = Role.Switch },
        supportingContent = detail?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    ) { Text(title) }
}

@Composable
fun ChoiceGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SectionHeader(title)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap), content = content)
    }
}

@Composable
fun SliderItem(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    shapes: ListItemShapes,
    steps: Int = 0,
    stopIndicators: Boolean = true,
    centered: Boolean = false,
    onChangeFinished: () -> Unit = {},
) {
    val state = remember(steps, range) { SliderState(value, steps, range) }
    state.value = value
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        colors = segmentColors(),
        shapes = shapes,
        supportingContent = {
            Slider(
                state = state,
                onValueChange = onChange,
                onValueChangeFinished = onChangeFinished,
                track = {
                    val drawTick: DrawScope.(Offset, Color) -> Unit = { offset, color ->
                        if (stopIndicators) with(SliderDefaults) { drawStopIndicator(offset, SliderDefaults.TickSize, color) }
                    }
                    if (centered) SliderDefaults.CenteredTrack(it, drawTick = drawTick) else SliderDefaults.Track(it, drawTick = drawTick)
                },
                modifier = Modifier.semantics {
                    contentDescription = label
                    stateDescription = valueLabel
                },
            )
        },
    ) {
        Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            Text(valueLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun IntSliderItem(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit, shapes: ListItemShapes, increment: Int = 1) {
    SliderItem(
        label = label,
        valueLabel = value.toString(),
        value = value.coerceIn(range).toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        steps = (range.last - range.first) / increment - 1,
        onChange = { onChange(it.roundToInt()) },
        shapes = shapes,
    )
}

@Composable
fun InlineError(message: String, modifier: Modifier = Modifier) {
    Row(
        modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_error), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

@get:DrawableRes
val Kind.icon: Int
    get() = when (this) {
        Kind.FAVORITES -> R.drawable.ic_favorite
        Kind.PANDORA -> R.drawable.ic_public
        Kind.WALLHAVEN -> R.drawable.ic_search
        Kind.PIXIV -> R.drawable.ic_palette
        Kind.UNSPLASH -> R.drawable.ic_photo_camera
        Kind.NEKOS_BEST -> R.drawable.ic_brush
        Kind.FOLDER -> R.drawable.ic_folder
        Kind.SAVE_FOR_LATER -> R.drawable.ic_inventory_2
        Kind.COMBINE -> R.drawable.ic_call_merge
        Kind.PICSUM -> R.drawable.ic_photo_camera
        Kind.BING -> R.drawable.ic_public
        Kind.WIKIPEDIA -> R.drawable.ic_search
        Kind.NASA -> R.drawable.ic_palette
        Kind.SPOTLIGHT -> R.drawable.ic_brush
        Kind.PIXEL -> R.drawable.ic_palette
        Kind.OWALLS -> R.drawable.ic_brush
        Kind.LEMMY -> R.drawable.ic_list
        Kind.PIXABAY -> R.drawable.ic_search
    }

@Composable
fun KindIcon(kind: Kind, contentDescription: String? = null) {
    Icon(painterResource(kind.icon), contentDescription)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tooltip(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    TooltipBox(
        modifier = modifier,
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        content = content,
    )
}

@Composable
fun IconAction(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Tooltip(label, modifier) {
        IconButton(onClick = onClick) { Icon(painterResource(icon), label) }
    }
}

@Composable
fun SourceItem(kind: Kind, title: String, detail: String, shapes: ListItemShapes, onClick: () -> Unit, kindDescription: String? = null) {
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        onClick = onClick,
        shapes = shapes,
        colors = sheetItemColors(),
        leadingContent = { KindIcon(kind, kindDescription) },
        supportingContent = { Text(detail) },
    ) { Text(title) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SheetLoading() {
    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
}

@Composable
fun SheetFailure(message: String, onRetry: () -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp)) {
        InlineError(message)
        TextButton(onClick = onRetry) { Text(stringResource(R.string.action_try_again)) }
    }
}

@Composable
fun FavoriteToggle(favorite: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.action_favorite)
    Tooltip(label, modifier) {
        FilledTonalIconToggleButton(checked = favorite, onCheckedChange = onChange) {
            Icon(painterResource(if (favorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite), label)
        }
    }
}

@Composable
fun WallpaperThumbnail(
    image: Image,
    file: File,
    label: String,
    favorite: Boolean,
    onOpen: () -> Unit,
    onFavoriteChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null,
) {
    val openLabel = stringResource(R.string.action_open)
    Card(
        onClick = onOpen,
        modifier = modifier.semantics {
            onClick(openLabel) {
                onOpen()
                true
            }
        },
        interactionSource = interactionSource,
    ) {
        Box(Modifier.fillMaxSize()) {
            AsyncImage(model = file, contentDescription = label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { FavoriteToggle(favorite, onFavoriteChange) }
        }
    }
}
