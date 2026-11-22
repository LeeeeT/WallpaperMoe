package dev.leeeet.wallpapermoe.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Screen
import me.saket.telephoto.zoomable.DoubleClickToZoomListener
import me.saket.telephoto.zoomable.ZoomLimit
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState

@Composable
fun ViewerScreen(route: Route.Viewer, model: MoeViewModel, data: AppData, back: () -> Unit) {
    val images = remember(route) { model.images(route.imageIds, data) }
    if (images.isEmpty()) {
        LaunchedEffect(Unit) { back() }
        return
    }
    val hold: ImageHold = viewModel()
    LaunchedEffect(images) { hold.hold(images) }
    val pager = rememberPagerState(initialPage = route.index.coerceIn(images.indices)) { images.size }
    var chrome by rememberSaveable { mutableStateOf(true) }
    val exploring = touchExploration()
    val shown = chrome || exploring
    val image = images[pager.currentPage]
    val context = LocalContext.current
    val hideLabel = stringResource(R.string.action_hide_controls)
    val showLabel = stringResource(R.string.action_show_controls)
    val openLink = { link: String ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()))
        } catch (e: ActivityNotFoundException) {
            model.notify(R.string.link_open_failure)
        }
    }
    val actions = ViewerActions(
        favorite = data.isFavorite(image),
        onShare = { context.startActivity(model.shareIntent(image)) },
        onSave = { model.saveToGallery(image) },
        onFavoriteChange = { checked ->
            val index = if (route.favorites) images.take(pager.currentPage).count(data::isFavorite) else 0
            model.setFavorite(image, checked, index)
        },
        separateLock = data.lock != null,
        onApply = { screen -> model.show(screen, image) },
    )
    LightStatusBars(false)

    MoeTheme(dark = true) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = pager, key = { images[it].id }) { page ->
                ZoomableAsyncImage(
                    model = model.file(images[page]),
                    contentDescription = images[page].label(page + 1, images.size),
                    state = rememberZoomableImageState(rememberZoomableState(UnlimitedZoom)),
                    onClick = { chrome = !chrome },
                    onDoubleClick = ToggleZoom,
                    modifier = Modifier.fillMaxSize().semantics {
                        if (!exploring) {
                            onClick(if (chrome) hideLabel else showLabel) {
                                chrome = !chrome
                                true
                            }
                        }
                    },
                )
            }
            AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
                TopAppBar(
                    title = { artistLabel(image)?.let { Text(it) } },
                    navigationIcon = { IconAction(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onClick = back) },
                    actions = { LinkAction(image, openLink) },
                )
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                SnackbarHost(LocalSnackbar.current)
                AnimatedVisibility(shown, Modifier.fillMaxWidth(), enter = fadeIn(), exit = fadeOut()) {
                    Box(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = FloatingToolbarDefaults.ScreenOffset),
                        contentAlignment = Alignment.Center,
                    ) {
                        HorizontalFloatingToolbar(expanded = true) { ToolbarContent(actions) }
                    }
                }
            }
        }
    }
}

private class ViewerActions(
    val favorite: Boolean,
    val onShare: () -> Unit,
    val onSave: () -> Unit,
    val onFavoriteChange: (Boolean) -> Unit,
    val separateLock: Boolean,
    val onApply: (Screen) -> Unit,
)

@Composable
private fun ToolbarContent(actions: ViewerActions) {
    IconAction(R.drawable.ic_share, stringResource(R.string.action_share), onClick = actions.onShare)
    IconAction(R.drawable.ic_download, stringResource(R.string.action_save_to_gallery), onClick = actions.onSave)
    val favoriteLabel = stringResource(R.string.action_favorite)
    Tooltip(favoriteLabel) {
        IconToggleButton(checked = actions.favorite, onCheckedChange = actions.onFavoriteChange) {
            Icon(painterResource(if (actions.favorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite), favoriteLabel)
        }
    }
    ApplyButton(actions.separateLock, actions.onApply)
}

@Composable
private fun artistLabel(image: Image): String? =
    image.artist?.let { stringResource(R.string.wallpaper_artist, it) }
        ?: image.artistUrl?.let { stringResource(R.string.wallpaper_artist_unknown) }

@Composable
private fun LinkAction(image: Image, onOpen: (String) -> Unit) {
    val links = listOfNotNull(
        image.artistUrl?.let { R.string.action_artist_page to it },
        image.pageUrl?.let { R.string.action_view_source to it },
    )
    when (links.size) {
        0 -> Unit
        1 -> {
            val (label, link) = links.single()
            IconAction(R.drawable.ic_open_in_new, stringResource(label), onClick = { onOpen(link) })
        }
        else -> {
            var open by remember { mutableStateOf(false) }
            Box {
                IconAction(R.drawable.ic_open_in_new, stringResource(R.string.action_open_link), onClick = { open = true })
                DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
                    DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                        links.forEachIndexed { index, (label, link) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(label)) },
                                shape = MenuDefaults.itemShape(index, links.size).shape,
                                onClick = {
                                    open = false
                                    onOpen(link)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun touchExploration(): Boolean {
    val manager = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    var enabled by remember { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager.addTouchExplorationStateChangeListener(listener)
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

@Composable
private fun LightStatusBars(light: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window
    DisposableEffect(window, light) {
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = bars?.isAppearanceLightStatusBars
        bars?.isAppearanceLightStatusBars = light
        onDispose { if (previous != null) bars.isAppearanceLightStatusBars = previous }
    }
}

@Composable
private fun ApplyButton(separateLock: Boolean, onApply: (Screen) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    Box {
        Button(onClick = { if (separateLock) choosing = true else onApply(Screen.HOME) }) {
            Text(stringResource(R.string.action_set_wallpaper))
        }
        DropdownMenuPopup(expanded = choosing, onDismissRequest = { choosing = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                Screen.entries.forEachIndexed { index, screen ->
                    DropdownMenuItem(
                        text = { Text(stringResource(screen.label)) },
                        shape = MenuDefaults.itemShape(index, Screen.entries.size).shape,
                        onClick = {
                            choosing = false
                            onApply(screen)
                        },
                    )
                }
            }
        }
    }
}

private const val DOUBLE_CLICK_ZOOM = 2.5f

private val UnlimitedZoom = ZoomSpec(maximum = ZoomLimit(Float.POSITIVE_INFINITY))

private val ToggleZoom = DoubleClickToZoomListener { state, centroid ->
    if (state.contentTransformation.scaleMetadata.userZoom > 1.01f) state.resetZoom() else state.zoomBy(DOUBLE_CLICK_ZOOM, centroid)
}
