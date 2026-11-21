package dev.leeeet.wallpapermoe.ui

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import dev.leeeet.wallpapermoe.R
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow

val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

@Composable
fun MoeRoot(model: MoeViewModel = viewModel()) {
    val data = model.data.collectAsStateWithLifecycle().value
    val navigator = rememberNavigator()
    val snackbar = remember { SnackbarHostState() }
    val resources by rememberUpdatedState(LocalResources.current)
    val window = currentWindowAdaptiveInfoV2().windowSizeClass

    LifecycleResumeEffect(Unit) {
        model.refreshActive()
        onPauseOrDispose {}
    }
    LaunchedEffect(Unit) {
        model.messages.receiveAsFlow().collectLatest { message ->
            var result = SnackbarResult.Dismissed
            try {
                result = snackbar.showSnackbar(
                    message = resources.getString(message.text),
                    actionLabel = message.onResult?.let { resources.getString(R.string.action_undo) },
                    duration = if (message.onResult == null) SnackbarDuration.Short else SnackbarDuration.Long,
                )
            } finally {
                message.onResult?.invoke(result == SnackbarResult.ActionPerformed)
            }
        }
    }

    if (data == null) return
    val open: (Route) -> Unit = navigator::open
    val back: () -> Unit = navigator::back
    val select: (Tab) -> Unit = navigator::select
    val placeholder = @Composable { EmptyState(R.drawable.ic_account_tree, stringResource(R.string.studio_detail_placeholder)) }
    val provider = entryProvider {
        entry<Route.Today>(metadata = tabRoot()) { TodayScreen(model, data, open, select) }
        entry<Route.Studio>(metadata = listPane(placeholder)) { StudioScreen(model, data, open) }
        entry<Route.Settings>(metadata = tabRoot()) { SettingsScreen(model, data) }
        entry<Route.Favorites> { FavoritesScreen(model, data, open, back) }
        entry<Route.Viewer> { ViewerScreen(it, model, data, back) }
        entry<Route.ScreenSettings> { ScreenPage(it.screen, model, data, back) }
        entry<Route.Editor>(metadata = detailPane()) { EditorScreen(it, model, data, open, back) }
    }
    val decorators = listOf(
        rememberSaveableStateHolderNavEntryDecorator<Route>(),
        rememberViewModelStoreNavEntryDecorator(),
    )
    val entries = Tab.entries.associateWith { tab ->
        rememberDecoratedNavEntries(navigator.stacks.getValue(tab), decorators, provider)
    }
    val shown = entries.getValue(Tab.TODAY) + if (navigator.tab == Tab.TODAY) emptyList() else entries.getValue(navigator.tab)

    val suiteType = NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfoV2())
    val bar = suiteType == NavigationSuiteType.ShortNavigationBarCompact || suiteType == NavigationSuiteType.ShortNavigationBarMedium
    val visibleSuite = when {
        navigator.current is Route.Viewer -> NavigationSuiteType.None
        bar && !navigator.atTabRoot -> NavigationSuiteType.None
        else -> suiteType
    }
    val shift = shiftPixels(LocalDensity.current.density)

    CompositionLocalProvider(LocalSnackbar provides snackbar) {
        NavigationSuiteScaffold(
            navigationSuiteType = visibleSuite,
            navigationItems = {
                for (tab in Tab.entries) {
                    val selected = navigator.tab == tab
                    NavigationSuiteItem(
                        selected = selected,
                        onClick = { navigator.select(tab) },
                        icon = { Icon(painterResource(tab.icon(selected)), null) },
                        label = { Text(stringResource(tab.label)) },
                        navigationSuiteType = visibleSuite,
                    )
                }
            },
        ) {
            NavDisplay(
                entries = shown,
                sceneStrategies = listOf(
                    ListDetailSceneStrategy(window.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)),
                ),
                onBack = back,
                transitionSpec = { forward(shift) },
                popTransitionSpec = { backward(shift) },
                predictivePopTransitionSpec = { backward(shift) },
            )
        }
    }
}

@DrawableRes
private fun Tab.icon(selected: Boolean): Int = when (this) {
    Tab.TODAY -> if (selected) R.drawable.ic_wallpaper_fill else R.drawable.ic_wallpaper
    Tab.STUDIO -> if (selected) R.drawable.ic_account_tree_fill else R.drawable.ic_account_tree
    Tab.SETTINGS -> if (selected) R.drawable.ic_settings_fill else R.drawable.ic_settings
}

private val Tab.label: Int
    get() = when (this) {
        Tab.TODAY -> R.string.nav_today
        Tab.STUDIO -> R.string.nav_studio
        Tab.SETTINGS -> R.string.nav_settings
    }
