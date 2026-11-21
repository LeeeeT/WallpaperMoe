package dev.leeeet.wallpapermoe.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Kind
import java.io.File
import kotlin.math.roundToInt

val ContentMaxWidth = 720.dp

fun Modifier.contentWidth(): Modifier = widthIn(max = ContentMaxWidth).fillMaxWidth()

@Composable
fun segmentColors(): ListItemColors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, detail: String? = null) {
    Column(modifier.padding(top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        if (detail != null) {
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
fun <T> DropdownField(
    label: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    optionLabel: @Composable (T) -> String,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = optionLabel(selected),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            supportingText = supporting?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (option in options) {
                val chosen = option == selected
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                    trailingIcon = if (chosen) {
                        { Icon(painterResource(R.drawable.ic_check), null) }
                    } else {
                        null
                    },
                    modifier = Modifier.semantics { this.selected = chosen },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoeSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.semantics { paneTitle = title },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    LazyColumn(Modifier.heightIn(max = windowHeight() * 0.6f).selectableGroup(), content = content)
}

@Composable
private fun windowHeight(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

@Composable
fun RadioItem(label: String, selected: Boolean, onClick: () -> Unit, shapes: ListItemShapes? = null, detail: String? = null) {
    val radio = @Composable { RadioButton(selected = selected, onClick = null) }
    val supporting = detail?.let { @Composable { Text(it) } }
    if (shapes == null) {
        ListItem(selected = selected, onClick = onClick, leadingContent = radio, supportingContent = supporting) { Text(label) }
    } else {
        SegmentedListItem(colors = segmentColors(), selected = selected, onClick = onClick, shapes = shapes, leadingContent = radio, supportingContent = supporting) {
            Text(label)
        }
    }
}

@Composable
fun CheckItem(label: String, checked: Boolean, onChange: (Boolean) -> Unit, detail: String? = null) {
    ListItem(
        checked = checked,
        onCheckedChange = onChange,
        leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
        supportingContent = detail?.let { { Text(it) } },
    ) { Text(label) }
}

@Composable
fun SwitchItem(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit, shapes: ListItemShapes) {
    SegmentedListItem(
        colors = segmentColors(),
        shapes = shapes,
        modifier = Modifier.clip(shapes.shape).toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        supportingContent = detail?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    ) { Text(title) }
}

@Composable
fun ChoiceGroup(title: String, error: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SectionHeader(title)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap), content = content)
        if (error != null) InlineError(error, Modifier.padding(top = 8.dp))
    }
}

@Composable
fun SliderItem(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    increment: Float,
    onChange: (Float) -> Unit,
    shapes: ListItemShapes,
    onChangeFinished: () -> Unit = {},
) {
    SegmentedListItem(
        colors = segmentColors(),
        shapes = shapes,
        supportingContent = {
            Slider(
                value = value,
                onValueChange = onChange,
                valueRange = range,
                steps = ((range.endInclusive - range.start) / increment).roundToInt() - 1,
                onValueChangeFinished = onChangeFinished,
                modifier = Modifier.semantics {
                    contentDescription = label
                    stateDescription = valueLabel
                },
            )
        },
        trailingContent = { Text(valueLabel, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge) },
    ) { Text(label, Modifier.clearAndSetSemantics {}) }
}

@Composable
fun IntSliderItem(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit, shapes: ListItemShapes, increment: Int = 1) {
    SliderItem(
        label = label,
        valueLabel = value.toString(),
        value = value.coerceIn(range).toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        increment = increment.toFloat(),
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
        Kind.NEKOS_BEST -> R.drawable.ic_brush
        Kind.FOLDER -> R.drawable.ic_folder
        Kind.KEEP_READY -> R.drawable.ic_inventory_2
        Kind.COMBINE -> R.drawable.ic_call_merge
    }

@Composable
fun SourceGlyph(kind: Kind, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(painterResource(kind.icon), null) }
    }
}

@Composable
fun SourceItem(kind: Kind, title: String, detail: String?, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    ListItem(
        onClick = onClick,
        leadingContent = { SourceGlyph(kind) },
        supportingContent = detail?.let { { Text(it) } },
        trailingContent = trailing,
    ) { Text(title) }
}

@Composable
fun SheetLoading() {
    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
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
    FilledTonalIconToggleButton(checked = favorite, onCheckedChange = onChange, modifier = modifier) {
        Icon(
            painterResource(if (favorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite),
            stringResource(R.string.action_favorite),
        )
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
            FavoriteToggle(favorite, onFavoriteChange, Modifier.align(Alignment.TopEnd).padding(4.dp))
        }
    }
}

class MoveLabels(val earlier: String, val later: String)

@Composable
fun moveLabels() = MoveLabels(stringResource(R.string.action_move_earlier), stringResource(R.string.action_move_later))

fun Modifier.moveActions(labels: MoveLabels, index: Int, lastIndex: Int, enabled: Boolean = true, onMove: (Int) -> Unit): Modifier =
    if (!enabled) this else semantics {
        customActions = listOfNotNull(
            CustomAccessibilityAction(labels.earlier) {
                onMove(index - 1)
                true
            }.takeIf { index > 0 },
            CustomAccessibilityAction(labels.later) {
                onMove(index + 1)
                true
            }.takeIf { index < lastIndex },
        )
    }

fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }
