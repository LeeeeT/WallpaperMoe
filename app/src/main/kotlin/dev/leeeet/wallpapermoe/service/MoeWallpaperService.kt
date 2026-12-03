package dev.leeeet.wallpapermoe.service

import android.app.KeyguardManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderNode
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.util.LayoutDirection
import android.util.Log
import android.view.Choreographer
import android.view.Display
import android.view.SurfaceHolder
import android.view.animation.PathInterpolator
import dev.leeeet.wallpapermoe.MoeApp
import dev.leeeet.wallpapermoe.model.Appearance
import dev.leeeet.wallpapermoe.model.Screen
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MoeWallpaperService : WallpaperService() {
    private val graph get() = (application as MoeApp).graph
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val displays by lazy { getSystemService(DisplayManager::class.java) }
    private val engines = ArrayList<MoeEngine>()

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) engines.forEach(MoeEngine::refresh)
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    engines.forEach { it.lock(true, animate = false) }
                    if (engines.any { !it.isPreview }) graph.changer.screenOff()
                }
                Intent.ACTION_SCREEN_ON -> engines.forEach {
                    it.lock(keyguard.isKeyguardLocked, animate = false)
                    it.refresh()
                }
                Intent.ACTION_USER_PRESENT -> engines.forEach { it.lock(false, animate = true) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(receiver, filter)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            displays.registerDisplayListener(mainExecutor, DisplayManager.EVENT_TYPE_DISPLAY_STATE, displayListener)
        } else {
            displays.registerDisplayListener(displayListener, Handler(mainLooper))
        }
    }

    override fun onDestroy() {
        displays.unregisterDisplayListener(displayListener)
        unregisterReceiver(receiver)
        super.onDestroy()
    }

    override fun onCreateEngine(): Engine = MoeEngine()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        engines.forEach(MoeEngine::refresh)
    }

    private fun displayDark(): Boolean = displays.getDisplay(Display.DEFAULT_DISPLAY)?.state in DARK_STATES

    private data class View(val blob: String, val extra: Float, val rtl: Boolean)

    private data class Scene(val view: View?, val appearance: Appearance)

    private data class Look(val blob: String?, val appearance: Appearance)

    private data class Input(
        val home: String?,
        val lock: String?,
        val homeAppearance: Appearance,
        val lockAppearance: Appearance,
        val parallax: Float,
    ) {
        fun blob(screen: Screen): String? = when (screen) {
            Screen.HOME -> home
            Screen.LOCK -> lock
        }

        fun appearance(screen: Screen): Appearance = when (screen) {
            Screen.HOME -> homeAppearance
            Screen.LOCK -> lockAppearance
        }
    }

    private inner class MoeEngine : Engine() {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val choreographer = Choreographer.getInstance()
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val back = RenderNode("back")
        private val front = RenderNode("front")
        private val bounds = Rect()
        private val area = RectF()
        private val frames = HashMap<View, Frame>()
        private val decoding = HashMap<View, Job>()
        private val failed = HashSet<View>()
        private val tick = Choreographer.FrameCallback { draw() }
        private val watch = Choreographer.FrameCallback { lock(keyguard.isKeyguardLocked, animate = true) }

        private var input: Input? = null
        private var latest: Input? = null
        private var upcoming: Map<Screen, String> = emptyMap()
        private var offset: Float? = null
        private var automatic = false
        private var locked = keyguard.isKeyguardLocked
        private var ready = false
        private var from: Scene? = null
        private var to: Scene? = null
        private var startedAt = 0L
        private var duration = 0L
        private val palettes = HashMap<Look, WallpaperColors>()
        private val painting = HashMap<Look, Job>()
        private var colors: WallpaperColors? = null

        private val screen: Screen
            get() = when {
                wallpaperFlags and WallpaperManager.FLAG_SYSTEM == 0 -> Screen.LOCK
                wallpaperFlags and WallpaperManager.FLAG_LOCK == 0 -> Screen.HOME
                locked && !isPreview -> Screen.LOCK
                else -> Screen.HOME
            }

        private val screens: Set<Screen>
            get() = when {
                wallpaperFlags and WallpaperManager.FLAG_SYSTEM == 0 -> setOf(Screen.LOCK)
                wallpaperFlags and WallpaperManager.FLAG_LOCK == 0 || isPreview -> setOf(Screen.HOME)
                else -> setOf(Screen.HOME, Screen.LOCK)
            }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            engines += this
            if (!isPreview) graph.changer.start()
            scope.launch {
                graph.store.data.filterNotNull()
                    .map { data ->
                        Input(
                            data.shown(Screen.HOME)?.image?.blob,
                            data.shown(Screen.LOCK)?.image?.blob,
                            data.homeAppearance,
                            data.lockAppearance,
                            data.parallax,
                        )
                    }
                    .distinctUntilChanged()
                    .collect {
                        latest = it
                        automatic = !power.isInteractive
                        refresh(animate = true)
                    }
            }
            scope.launch {
                graph.store.data.filterNotNull()
                    .map { data -> Screen.entries.mapNotNull { screen -> data.prepared(data.feedOwner(screen)).firstOrNull()?.let { screen to it.blob } }.toMap() }
                    .distinctUntilChanged()
                    .collect {
                        upcoming = it
                        if (ready) prepared().forEach(::decode)
                        it.values.forEach(::paint)
                    }
            }
        }

        override fun onDestroy() {
            engines -= this
            choreographer.removeFrameCallback(tick)
            choreographer.removeFrameCallback(watch)
            scope.cancel()
            frames.values.forEach(::recycle)
            frames.clear()
            back.discardDisplayList()
            front.discardDisplayList()
            super.onDestroy()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            if (width != bounds.width() || height != bounds.height()) {
                bounds.set(0, 0, width, height)
                decoding.values.forEach(Job::cancel)
                decoding.clear()
                back.discardDisplayList()
                front.discardDisplayList()
                frames.values.forEach(::recycle)
                frames.clear()
                failed.clear()
                to = null
                from = null
            }
            ready = true
            refresh()
            draw()
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = draw()

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            ready = false
            choreographer.removeFrameCallback(tick)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) {
                lock(keyguard.isKeyguardLocked, animate = false)
            } else {
                choreographer.removeFrameCallback(watch)
                refresh()
            }
        }

        override fun onWallpaperFlagsChanged(which: Int) = retarget(animate = false)

        override fun onOffsetsChanged(xOffset: Float, yOffset: Float, xOffsetStep: Float, yOffsetStep: Float, xPixelOffset: Int, yPixelOffset: Int) {
            offset = xOffset.coerceIn(0f, 1f)
            if ((to?.view?.extra ?: 0f) == 0f) return
            choreographer.removeFrameCallback(tick)
            choreographer.postFrameCallback(tick)
        }

        override fun onComputeColors(): WallpaperColors? = colors

        fun lock(locked: Boolean, animate: Boolean) {
            choreographer.removeFrameCallback(watch)
            if (locked && isVisible && power.isInteractive) choreographer.postFrameCallback(watch)
            if (this.locked == locked) return
            this.locked = locked
            retarget(animate)
        }

        fun refresh(animate: Boolean = false) {
            adopt()
            retarget(animate)
        }

        private fun extra(screen: Screen, input: Input): Float = if (screen == Screen.HOME) input.parallax else 0f

        private fun view(blob: String, extra: Float): View =
            View(blob, extra, extra > 0f && resources.configuration.layoutDirection == LayoutDirection.RTL)

        private fun view(screen: Screen, input: Input): View? = input.blob(screen)?.let { view(it, extra(screen, input)) }

        private fun wanted(input: Input): Set<View> = screens.mapNotNullTo(HashSet()) { view(it, input) }

        private fun prepared(): Set<View> {
            val input = latest ?: input ?: return emptySet()
            return screens.mapNotNullTo(HashSet()) { screen -> upcoming[screen]?.let { view(it, extra(screen, input)) } }
        }

        private fun adopt() {
            if (ready) prepared().forEach(::decode)
            val next = latest ?: return
            if (next == input || !ready) return
            val views = wanted(next)
            views.forEach(::decode)
            if (input != null && automatic) {
                if (isVisible && !displayDark()) return
                if (!views.all { it in frames || it in failed }) return
            }
            input = next
        }

        private fun retarget(animate: Boolean) {
            val input = input ?: return
            if (!ready) return
            wanted(input).forEach(::decode)
            updateColors()
            val target = Scene(view(screen, input), input.appearance(screen))
            if (target.view != null && target.view !in frames && target.view !in failed) return
            if (target == to) return
            val current = to
            from = current
            to = target
            val swap = current != null && current.view != target.view
            duration = when {
                current == null || !isVisible || !power.isInteractive -> 0
                swap || animate -> TRANSITION_MS
                else -> 0
            }
            startedAt = System.nanoTime()
            draw()
        }

        private fun decode(view: View) {
            if (view in frames || view in failed || decoding[view]?.isActive == true) return
            val width = bounds.width()
            val height = bounds.height()
            decoding[view] = scope.launch {
                val frame = try {
                    decodeFrame(graph.blobs.file(view.blob), width, height, view.extra, view.rtl)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "The wallpaper image cannot be decoded", e)
                    failed += view
                    decoding -= view
                    refresh()
                    return@launch
                }
                frames[view] = frame
                decoding -= view
                paint(view.blob)
                refresh(animate = true)
            }
        }

        private fun updateColors() {
            val input = input ?: return
            val key = Look(colorBlob(input), colorAppearance(input))
            val palette = palettes[key] ?: return paint(key)
            if (palette == colors) return
            val changed = colors != null
            colors = palette
            notifyColorsChanged()
            if (changed && !isPreview) graph.colorUpdate.value = ColorUpdate(palette, System.currentTimeMillis())
        }

        private fun paint(blob: String) {
            val source = latest ?: input ?: return
            paint(Look(blob, colorAppearance(source)))
        }

        private fun paint(key: Look) {
            val frame = frames.entries.firstOrNull { it.key.blob == key.blob }?.value ?: return
            if (key in palettes || painting[key]?.isActive == true) return
            painting[key] = scope.launch {
                val palette = try {
                    frame.colors(key.appearance)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "The wallpaper colors cannot be computed", e)
                    null
                }
                painting -= key
                if (palette != null) {
                    palettes[key] = palette
                    updateColors()
                }
            }
        }

        private fun colorBlob(input: Input): String? =
            if (wallpaperFlags and WallpaperManager.FLAG_SYSTEM == 0) input.lock else input.home

        private fun colorAppearance(input: Input): Appearance {
            val appearance = if (wallpaperFlags and WallpaperManager.FLAG_SYSTEM == 0) input.lockAppearance else input.homeAppearance
            return appearance.copy(blur = 0f)
        }

        private fun draw() {
            choreographer.removeFrameCallback(tick)
            val target = to ?: return
            if (!ready) return
            val elapsed = (System.nanoTime() - startedAt) / 1_000_000
            val fraction = if (duration <= 0) 1f else (elapsed.toFloat() / duration).coerceIn(0f, 1f)
            val canvas = try {
                surfaceHolder.lockHardwareCanvas()
            } catch (e: IllegalStateException) {
                null
            } ?: return
            try {
                render(canvas, target, EASING.getInterpolation(fraction))
            } finally {
                surfaceHolder.unlockCanvasAndPost(canvas)
            }
            if (fraction < 1f) {
                choreographer.postFrameCallback(tick)
            } else {
                from = target
                prune()
            }
        }

        private fun render(canvas: Canvas, target: Scene, fraction: Float) {
            canvas.drawColor(BACKDROP)
            val start = from
            when {
                start == null || fraction >= 1f || start == target -> layer(canvas, front, target.view, target.appearance, 1f)
                start.view == target.view ->
                    layer(canvas, front, target.view, start.appearance.mix(target.appearance, fraction), 1f)
                else -> {
                    layer(canvas, back, start.view, start.appearance, 1f)
                    layer(canvas, front, target.view, target.appearance, fraction)
                }
            }
        }

        private fun layer(canvas: Canvas, node: RenderNode, view: View?, appearance: Appearance, alpha: Float) {
            val frame = view?.let(frames::get) ?: return
            val width = bounds.width() * (1f + view.extra)
            val left = bounds.width() * view.extra * (offset ?: if (view.rtl) 1f else 0f)
            area.set(-left, 0f, width - left, bounds.height().toFloat())
            node.setPosition(bounds)
            node.beginRecording().drawBitmap(frame.bitmap, null, area, paint)
            node.endRecording()
            node.setRenderEffect(appearance.renderEffect(bounds.width()))
            node.alpha = alpha
            canvas.drawRenderNode(node)
        }

        private fun prune() {
            val input = input ?: return
            val needed = wanted(input) + latest?.let(::wanted).orEmpty() + setOfNotNull(to?.view) + prepared()
            val unused = frames.keys - needed
            if (unused.isEmpty()) return
            back.discardDisplayList()
            unused.forEach { frames.remove(it)?.let(::recycle) }
            val blobs = frames.keys.mapTo(HashSet(), View::blob)
            palettes.keys.retainAll { it.blob in blobs }
        }

        private fun recycle(frame: Frame) {
            frame.bitmap.recycle()
        }
    }

    companion object {
        private const val TAG = "WallpaperMoe"
        private const val TRANSITION_MS = 450L
        private val EASING = PathInterpolator(0.2f, 0f, 0f, 1f)
        private val DARK_STATES = setOf(Display.STATE_OFF, Display.STATE_DOZE, Display.STATE_DOZE_SUSPEND, Display.STATE_ON_SUSPEND)

        fun component(context: Context) = ComponentName(context, MoeWallpaperService::class.java)

        fun isActive(context: Context): Boolean {
            val manager = WallpaperManager.getInstance(context)
            val component = component(context)
            return manager.getWallpaperInfo(WallpaperManager.FLAG_SYSTEM)?.component == component ||
                manager.getWallpaperInfo(WallpaperManager.FLAG_LOCK)?.component == component
        }
    }
}
