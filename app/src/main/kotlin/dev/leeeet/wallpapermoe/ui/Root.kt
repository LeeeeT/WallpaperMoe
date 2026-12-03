package dev.leeeet.wallpapermoe.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuite
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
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
import dev.leeeet.wallpapermoe.service.Status
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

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
            when (message) {
                is Message.Note -> snackbar.showSnackbar(resources.getString(message.text))
                is Message.ChangeFailed -> coroutineScope {
                    val retried = launch {
                        model.status.first { it[message.screen] == Status.Working }
                        snackbar.currentSnackbarData?.dismiss()
                    }
                    val result = snackbar.showSnackbar(
                        message.failure.message(resources),
                        actionLabel = resources.getString(R.string.action_try_again),
                        withDismissAction = true,
                    )
                    retried.cancel()
                    if (result == SnackbarResult.ActionPerformed) model.changeNow(message.screen)
                }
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
        entry<Route.Settings>(metadata = tabRoot()) { SettingsScreen(model, data, open) }
        entry<Route.Favorites> { FavoritesScreen(model, open, back) }
        entry<Route.Viewer>(metadata = fullScreen()) { ViewerScreen(it, model, data, back) }
        entry<Route.ScreenSettings> { ScreenPage(it.screen, model, data, back) }
        entry<Route.PixivSignIn>(metadata = fullScreen()) { PixivSignInScreen(model, back) }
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
    val shift = shiftPixels(LocalDensity.current.density)
    val suite = remember {
        movableContentOf { type: NavigationSuiteType, current: Tab, onSelect: (Tab) -> Unit ->
            NavigationSuite(
                navigationSuiteType = type,
                colors = NavigationSuiteDefaults.colors(
                    shortNavigationBarContainerColor = pageColor,
                    wideNavigationRailColors = WideNavigationRailDefaults.colors(containerColor = pageColor),
                    navigationBarContainerColor = pageColor,
                    navigationRailContainerColor = pageColor,
                ),
            ) {
                for (tab in Tab.entries) {
                    val selected = current == tab
                    NavigationSuiteItem(
                        selected = selected,
                        onClick = { onSelect(tab) },
                        icon = { Icon(painterResource(tab.icon(selected)), null) },
                        label = { Text(stringResource(tab.label)) },
                        navigationSuiteType = type,
                    )
                }
            }
        }
    }
    val bar = @Composable { suite(suiteType, navigator.tab, select) }

    CompositionLocalProvider(LocalSnackbar provides snackbar) {
        SharedTransitionLayout(Modifier.background(pageColor)) {
            val decorator = remember(suiteType, this) { NavigationSuiteSceneDecorator(suiteType, this, bar) }
            NavDisplay(
                entries = shown,
                sceneStrategies = listOf(
                    ListDetailSceneStrategy(window.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)),
                ),
                sceneDecoratorStrategies = listOf(decorator),
                sharedTransitionScope = this,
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
