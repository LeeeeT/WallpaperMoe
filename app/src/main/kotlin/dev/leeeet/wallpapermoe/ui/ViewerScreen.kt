package dev.leeeet.wallpapermoe.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

private val Scrim = Color.Black.copy(alpha = 0.6f)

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
    LightStatusBars(false)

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
                title = {},
                navigationIcon = {
                    IconButton(onClick = back) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back)) }
                },
                actions = {
                    IconButton(onClick = { context.startActivity(model.shareIntent(image)) }) {
                        Icon(painterResource(R.drawable.ic_share), stringResource(R.string.action_share))
                    }
                    IconButton(onClick = { model.saveToGallery(image) }) {
                        Icon(painterResource(R.drawable.ic_download), stringResource(R.string.action_save_to_gallery))
                    }
                    val favorite = data.isFavorite(image)
                    IconToggleButton(
                        checked = favorite,
                        onCheckedChange = { checked ->
                            val index = if (route.favorites) images.take(pager.currentPage).count(data::isFavorite) else 0
                            model.setFavorite(image, checked, index)
                        },
                        colors = IconButtonDefaults.iconToggleButtonColors(contentColor = Color.White, checkedContentColor = Color.White),
                    ) {
                        Icon(
                            painterResource(if (favorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite),
                            stringResource(R.string.action_favorite),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Scrim,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            SnackbarHost(LocalSnackbar.current)
            AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut()) {
                Column(
                    Modifier.fillMaxWidth().background(Scrim).navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Attribution(image) { link ->
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()))
                        } catch (e: ActivityNotFoundException) {
                            model.notify(R.string.link_open_failure)
                        }
                    }
                    ApplyButton(data, onApply = { screen -> model.show(screen, image) })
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
private fun Attribution(image: Image, onOpen: (String) -> Unit) {
    val artist = image.artist
    val artistUrl = image.artistUrl
    val source = image.pageUrl
    val artistLabel = artist?.let { stringResource(R.string.wallpaper_artist, it) }
        ?: artistUrl?.let { stringResource(R.string.wallpaper_artist_unknown) }
    if (artistLabel == null && source == null) return
    val colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        if (artistLabel != null) {
            if (artistUrl != null) {
                TextButton(onClick = { onOpen(artistUrl) }, colors = colors) {
                    Text(artistLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text(artistLabel, Modifier.align(Alignment.CenterVertically), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (source != null) {
            TextButton(onClick = { onOpen(source) }, colors = colors) { Text(stringResource(R.string.action_view_source)) }
        }
    }
}

@Composable
private fun ApplyButton(data: AppData, onApply: (Screen) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Button(
            onClick = { if (data.lock == null) onApply(Screen.HOME) else choosing = true },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.action_set_wallpaper)) }
        DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
            for (screen in Screen.entries) {
                DropdownMenuItem(
                    text = { Text(stringResource(screen.label)) },
                    onClick = {
                        onApply(screen)
                        choosing = false
                    },
                )
            }
        }
    }
}

private const val DOUBLE_CLICK_ZOOM = 2.5f

private val UnlimitedZoom = ZoomSpec(maximum = ZoomLimit(Float.POSITIVE_INFINITY))

private val ToggleZoom = DoubleClickToZoomListener { state, centroid ->
    if (state.contentTransformation.scaleMetadata.userZoom > 1.01f) state.resetZoom() else state.zoomBy(DOUBLE_CLICK_ZOOM, centroid)
}
