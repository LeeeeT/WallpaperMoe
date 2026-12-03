package dev.leeeet.wallpapermoe.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneDecoratorStrategy
import androidx.navigation3.scene.SceneDecoratorStrategyScope
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import dev.leeeet.wallpapermoe.data.moeJson
import dev.leeeet.wallpapermoe.model.Kind
import dev.leeeet.wallpapermoe.model.Screen
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route {
    @Serializable
    data object Today : Route

    @Serializable
    data object Studio : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object Favorites : Route

    @Serializable
    data class Viewer(val imageIds: List<String>, val index: Int, val favorites: Boolean) : Route

    @Serializable
    data class ScreenSettings(val screen: Screen) : Route

    @Serializable
    data object PixivSignIn : Route

    @Serializable
    data class Editor(val sourceId: String?, val kind: Kind) : Route
}

enum class Tab(val root: Route) {
    TODAY(Route.Today),
    STUDIO(Route.Studio),
    SETTINGS(Route.Settings),
}

@Serializable
private class NavigatorState(val tab: Tab, val stacks: Map<Tab, List<Route>>)

@Stable
class Navigator private constructor(tab: Tab, stacks: Map<Tab, List<Route>>) {
    var tab by mutableStateOf(tab)
        private set

    val stacks: Map<Tab, SnapshotStateList<Route>> =
        Tab.entries.associateWith { (stacks[it] ?: listOf(it.root)).toMutableStateList() }

    val current: Route get() = stacks.getValue(tab).last()

    val atTabRoot: Boolean get() = stacks.getValue(tab).size == 1

    fun select(target: Tab) {
        if (target == tab) stacks.getValue(tab).retainAll(listOf(tab.root)) else tab = target
    }

    fun open(route: Route) {
        stacks.getValue(tab) += route
    }

    fun back() {
        val stack = stacks.getValue(tab)
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else if (tab != Tab.TODAY) tab = Tab.TODAY
    }

    companion object {
        val Saver = Saver<Navigator, String>(
            save = { moeJson.encodeToString(NavigatorState(it.tab, it.stacks.mapValues { (_, stack) -> stack.toList() })) },
            restore = { moeJson.decodeFromString<NavigatorState>(it).let { state -> Navigator(state.tab, state.stacks) } },
        )

        fun start() = Navigator(Tab.TODAY, emptyMap())
    }
}

@Composable
fun rememberNavigator(): Navigator = rememberSaveable(saver = Navigator.Saver) { Navigator.start() }

const val TAB_ROOT = "dev.leeeet.wallpapermoe.TabRoot"
private const val FULL_SCREEN = "dev.leeeet.wallpapermoe.FullScreen"
private const val LIST_PANE = "dev.leeeet.wallpapermoe.ListPane"
private const val DETAIL_PANE = "dev.leeeet.wallpapermoe.DetailPane"

fun tabRoot(): Map<String, Any> = mapOf(TAB_ROOT to true)

fun listPane(placeholder: @Composable () -> Unit): Map<String, Any> = mapOf(TAB_ROOT to true, LIST_PANE to placeholder)

fun detailPane(): Map<String, Any> = mapOf(DETAIL_PANE to true)

fun fullScreen(): Map<String, Any> = mapOf(FULL_SCREEN to true)

private val ListPaneWidth = 360.dp
private val PaneSpacing = 24.dp

class ListDetailSceneStrategy(private val twoPanes: Boolean) : SceneStrategy<Route> {
    override fun SceneStrategyScope<Route>.calculateScene(entries: List<NavEntry<Route>>): Scene<Route>? {
        if (!twoPanes) return null
        val listIndex = entries.indexOfLast { LIST_PANE in it.metadata }
        if (listIndex < 0) return null
        val details = entries.drop(listIndex + 1)
        if (details.any { DETAIL_PANE !in it.metadata }) return null
        val list = entries[listIndex]
        @Suppress("UNCHECKED_CAST")
        val placeholder = list.metadata.getValue(LIST_PANE) as @Composable () -> Unit
        return ListDetailScene(list, details.lastOrNull(), entries.dropLast(1), placeholder)
    }
}

private class ListDetailScene(
    private val list: NavEntry<Route>,
    private val detail: NavEntry<Route>?,
    override val previousEntries: List<NavEntry<Route>>,
    private val placeholder: @Composable () -> Unit,
) : Scene<Route> {
    override val key: Any = list.contentKey
    override val entries: List<NavEntry<Route>> = listOfNotNull(list, detail)
    override val metadata: Map<String, Any> = list.metadata
    override val content: @Composable () -> Unit = {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(ListPaneWidth).fillMaxHeight()) { list.Content() }
            Spacer(Modifier.width(PaneSpacing))
            Box(Modifier.weight(1f).fillMaxHeight()) { detail?.Content() ?: placeholder() }
        }
    }

    override fun equals(other: Any?): Boolean =
        other is ListDetailScene && list == other.list && detail == other.detail && previousEntries == other.previousEntries

    override fun hashCode(): Int = (list.hashCode() * 31 + detail.hashCode()) * 31 + previousEntries.hashCode()
}

private val NavigationSuiteType.isBar: Boolean
    get() = this == NavigationSuiteType.ShortNavigationBarCompact ||
        this == NavigationSuiteType.ShortNavigationBarMedium ||
        this == NavigationSuiteType.NavigationBar

class NavigationSuiteSceneDecorator(
    private val type: NavigationSuiteType,
    private val sharedTransitionScope: SharedTransitionScope,
    private val suite: @Composable () -> Unit,
) : SceneDecoratorStrategy<Route> {
    override fun SceneDecoratorStrategyScope<Route>.decorateScene(scene: Scene<Route>): Scene<Route> {
        val covered = when {
            type == NavigationSuiteType.None -> true
            type.isBar -> scene.entries.any { TAB_ROOT !in it.metadata }
            else -> scene.entries.any { FULL_SCREEN in it.metadata }
        }
        return if (covered) scene else NavigationSuiteScene(scene, type, sharedTransitionScope, suite)
    }
}

private const val SUITE_KEY = "dev.leeeet.wallpapermoe.NavigationSuite"

private data class NavigationSuiteScene(
    private val scene: Scene<Route>,
    private val type: NavigationSuiteType,
    private val sharedTransitionScope: SharedTransitionScope,
    private val suite: @Composable () -> Unit,
) : Scene<Route> by scene {
    override val key: Any = scene::class to scene.key

    override val content: @Composable () -> Unit = {
        val animatedContentScope = LocalNavAnimatedContentScope.current
        val owner = animatedContentScope.transition.targetState == EnterExitState.Visible
        val suiteSlot = with(sharedTransitionScope) {
            Modifier
                .cacheSize(!owner)
                .sharedElement(rememberSharedContentState(SUITE_KEY), animatedContentScope)
        }
        if (type.isBar) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).consumeWindowInsets(ShortNavigationBarDefaults.windowInsets.only(WindowInsetsSides.Bottom))) {
                    scene.content()
                }
                Box(suiteSlot) { if (owner) suite() }
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Box(suiteSlot) { if (owner) suite() }
                Box(Modifier.weight(1f).consumeWindowInsets(WideNavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start))) {
                    scene.content()
                }
            }
        }
    }
}

private fun Modifier.cacheSize(useCachedSize: Boolean): Modifier = this then CacheSizeElement(useCachedSize)

private data class CacheSizeElement(val useCachedSize: Boolean) : ModifierNodeElement<CacheSizeNode>() {
    override fun create() = CacheSizeNode(useCachedSize)

    override fun update(node: CacheSizeNode) {
        node.useCachedSize = useCachedSize
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "cacheSize"
        properties["useCachedSize"] = useCachedSize
    }
}

private class CacheSizeNode(useCachedSize: Boolean) : Modifier.Node(), LayoutModifierNode {
    var useCachedSize: Boolean = useCachedSize
        set(value) {
            if (field != value) {
                field = value
                invalidateMeasurement()
            }
        }

    private var cachedSize: IntSize? = null

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        val size = cachedSize?.takeIf { useCachedSize } ?: IntSize(placeable.width, placeable.height)
        cachedSize = size
        return layout(size.width, size.height) { placeable.placeRelative(0, 0) }
    }
}

private const val DURATION = 300
private const val FADE_OUT = 90
private val Shift = 30.dp

private val Scene<Route>.isTabRoot: Boolean get() = metadata[TAB_ROOT] == true

fun AnimatedContentTransitionScope<Scene<Route>>.forward(shift: Int): ContentTransform =
    if (initialState.isTabRoot && targetState.isTabRoot) fadeThrough() else sharedAxisX(shift)

fun AnimatedContentTransitionScope<Scene<Route>>.backward(shift: Int): ContentTransform =
    if (initialState.isTabRoot && targetState.isTabRoot) fadeThrough() else sharedAxisX(-shift)

fun shiftPixels(density: Float): Int = (Shift.value * density).toInt()

private fun fadeThrough(): ContentTransform =
    (fadeIn(tween(DURATION - FADE_OUT, delayMillis = FADE_OUT, easing = LinearOutSlowInEasing)) +
        scaleIn(tween(DURATION - FADE_OUT, delayMillis = FADE_OUT, easing = LinearOutSlowInEasing), initialScale = 0.92f))
        .togetherWith(fadeOut(tween(FADE_OUT, easing = FastOutSlowInEasing)))

private fun sharedAxisX(shift: Int): ContentTransform =
    (slideInHorizontally(tween(DURATION, easing = FastOutSlowInEasing)) { shift } +
        fadeIn(tween(DURATION - FADE_OUT, delayMillis = FADE_OUT, easing = LinearOutSlowInEasing)))
        .togetherWith(
            slideOutHorizontally(tween(DURATION, easing = FastOutSlowInEasing)) { -shift } +
                fadeOut(tween(FADE_OUT, easing = FastOutSlowInEasing)),
        )
