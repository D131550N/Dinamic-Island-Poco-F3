package com.ilha.dinamica.overlay

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ilha.dinamica.core.IslandActions
import com.ilha.dinamica.data.IslandAction
import com.ilha.dinamica.data.IslandContent
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.data.IslandNotification
import com.ilha.dinamica.data.LiveItem
import com.ilha.dinamica.overlay.ui.IslandRoot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A janela flutuante que desenha a ilha.
 *
 * A janela fica centralizada no topo da tela e muda de tamanho conforme o estado:
 * pequena quando a ilha está compacta (para não bloquear toques na barra de status)
 * e grande só durante as animações / estados expandidos. Antes de crescer a ilha,
 * a janela cresce primeiro; depois que a animação termina, ela "abraça" a ilha de novo.
 */
class IslandOverlay(private val ctx: Context, private val windowType: Int) : IslandHost {

    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val lifecycleOwner = OverlayLifecycleOwner()
    private var scope: CoroutineScope? = null
    private var root: OverlayRootView? = null
    private var attached = false

    private val geometry = mutableStateOf(IslandGeometry.compute(ctx, IslandHub.prefs.current))
    private val rendered = mutableStateOf<IslandContent>(IslandContent.Hidden)
    private val settings = mutableStateOf(IslandHub.prefs.current)

    private var pending: IslandContent? = null
    private var animating = false
    private var islandSize = IntSize.Zero
    private var sawStatusBarVisible = false

    private val params = WindowManager.LayoutParams().apply {
        type = windowType
        format = PixelFormat.TRANSLUCENT
        flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        x = 0
        y = 0
        width = 1
        height = 1
        windowAnimations = 0
        title = "IlhaDinamica"
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
    }

    private val applyPending = Runnable {
        pending?.let { rendered.value = it }
        pending = null
    }
    private val fitRunnable = Runnable { fitWindow() }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            val controller = IslandHub.controller
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> controller.setScreen(on = false, locked = true)
                Intent.ACTION_SCREEN_ON -> controller.setScreen(on = true, locked = isLocked())
                Intent.ACTION_USER_PRESENT -> controller.setScreen(on = true, locked = false)
                Intent.ACTION_POWER_CONNECTED -> controller.onPowerConnected(batteryLevel())
            }
        }
    }

    fun attach(): Boolean {
        if (attached) return true
        return try {
            val view = OverlayRootView(ctx).apply {
                onOutside = { IslandHub.controller.onOutsideTouch() }
                onConfigChanged = { onConfigurationChanged() }
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
                setViewTreeViewModelStoreOwner(lifecycleOwner)
                setOnApplyWindowInsetsListener { v, insets ->
                    onInsets(insets)
                    v.onApplyWindowInsets(insets)
                }
            }
            val compose = ComposeView(ctx).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    IslandRoot(
                        geometry = geometry.value,
                        content = rendered.value,
                        settings = settings.value,
                        host = this@IslandOverlay,
                    )
                }
            }
            view.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            lifecycleOwner.onCreate()
            wm.addView(view, params)
            lifecycleOwner.onResume()
            root = view
            attached = true
            start()
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Não foi possível criar a janela da ilha (tipo $windowType)", t)
            root = null
            attached = false
            false
        }
    }

    private fun start() {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = s
        val controller = IslandHub.controller
        val pm = ctx.getSystemService(PowerManager::class.java)
        controller.setScreen(on = pm?.isInteractive ?: true, locked = isLocked())
        controller.setLandscape(isLandscape())
        s.launch { controller.content.collect { submit(it) } }
        s.launch {
            IslandHub.prefs.state.collect {
                settings.value = it
                updateGeometry()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
        }
        ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun detach() {
        if (!attached) return
        attached = false
        scope?.cancel()
        scope = null
        handler.removeCallbacksAndMessages(null)
        try {
            ctx.unregisterReceiver(receiver)
        } catch (_: Throwable) {
        }
        lifecycleOwner.onDestroy()
        try {
            wm.removeViewImmediate(root)
        } catch (_: Throwable) {
        }
        root = null
    }

    fun onConfigurationChanged() {
        if (!attached) return
        IslandHub.controller.setLandscape(isLandscape())
        updateGeometry()
    }

    private fun updateGeometry() {
        geometry.value = IslandGeometry.compute(ctx, IslandHub.prefs.current)
        handler.removeCallbacks(fitRunnable)
        handler.postDelayed(fitRunnable, 32)
    }

    // ------------------------------------------------------------ tamanho da janela

    private fun submit(content: IslandContent) {
        val (ew, eh) = envelopeFor(content)
        val needsTouch = content !is IslandContent.Hidden
        val notTouchable = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0
        val grow = ew > params.width || eh > params.height || (needsTouch && notTouchable)
        when {
            grow -> {
                applyWindow(max(ew, params.width), max(eh, params.height), touchable = needsTouch)
                pending = content
                handler.removeCallbacks(applyPending)
                handler.postDelayed(applyPending, GROW_DELAY_MS)
            }
            pending != null -> pending = content
            else -> {
                rendered.value = content
                handler.removeCallbacks(fitRunnable)
                handler.postDelayed(fitRunnable, 48)
            }
        }
    }

    /** Tamanho (px) que com certeza comporta o próximo estado durante a animação. */
    private fun envelopeFor(content: IslandContent): Pair<Int, Int> {
        val g = geometry.value
        val side = abs(g.offsetXDp) + SLOP_DP
        val compactH = px(g.topDp + g.heightDp + SLOP_DP)
        return when (content) {
            IslandContent.Hidden -> params.width to params.height
            IslandContent.Idle -> px(g.idleWidthDp + 2 * side) to compactH
            is IslandContent.Compact ->
                px(g.compactWidthDp + 2 * (side + BUBBLE_GAP_DP + g.heightDp)) to compactH
            is IslandContent.Popup, is IslandContent.Expanded ->
                max(px(g.screenWidthDp), px(g.expandedWidthDp + 2 * side)) to
                    px(g.topDp + IslandGeometry.MAX_EXPANDED_HEIGHT_DP)
        }
    }

    private fun fitWindow() {
        if (!attached || animating || pending != null) return
        val content = rendered.value
        if (content is IslandContent.Hidden) {
            applyWindow(1, 1, touchable = false)
            return
        }
        if (islandSize == IntSize.Zero) return
        val g = geometry.value
        val bubble = if (content is IslandContent.Compact && content.secondary != null) {
            px(BUBBLE_GAP_DP + g.heightDp)
        } else 0
        val w = islandSize.width + 2 * (px(abs(g.offsetXDp) + SLOP_DP) + bubble)
        val h = px(g.topDp + SLOP_DP) + islandSize.height
        applyWindow(w, h, touchable = true)
    }

    private fun applyWindow(w: Int, h: Int, touchable: Boolean) {
        val view = root ?: return
        val flags = if (touchable) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (params.width == w && params.height == h && params.flags == flags) return
        params.width = max(1, w)
        params.height = max(1, h)
        params.flags = flags
        try {
            wm.updateViewLayout(view, params)
        } catch (t: Throwable) {
            Log.w(TAG, "updateViewLayout falhou", t)
        }
    }

    private fun px(dp: Float): Int = (dp * geometry.value.density).roundToInt()

    // ------------------------------------------------------------ sistema

    private fun onInsets(insets: WindowInsets) {
        if (Build.VERSION.SDK_INT < 30) return
        val visible = insets.isVisible(WindowInsets.Type.statusBars())
        if (visible) sawStatusBarVisible = true
        // Só confia no sinal depois de já ter visto a barra visível alguma vez.
        IslandHub.controller.setFullscreen(sawStatusBarVisible && !visible)
    }

    private fun isLocked(): Boolean =
        ctx.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: false

    private fun isLandscape(): Boolean =
        ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun batteryLevel(): Int = try {
        ctx.getSystemService(BatteryManager::class.java)
            ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
    } catch (_: Throwable) {
        0
    }

    // ------------------------------------------------------------ IslandHost

    override fun onTap(content: IslandContent) = IslandHub.controller.onTap(content)
    override fun onLongPress(content: IslandContent) = IslandHub.controller.onLongPress(content)
    override fun onSwipe(content: IslandContent, up: Boolean) = IslandHub.controller.onSwipe(content, up)
    override fun onSecondaryTap(item: LiveItem) = IslandHub.controller.onSecondaryTap(item)
    override fun onOutsideTap() = IslandHub.controller.onOutsideTouch()
    override fun onInteraction() = IslandHub.controller.onInteraction()

    override fun onAction(notification: IslandNotification, action: IslandAction) {
        IslandHub.controller.dismissPopup()
        IslandActions.performAction(notification, action)
    }

    override fun onMedia(item: LiveItem, command: MediaCommand) {
        IslandHub.controller.onInteraction()
        if (IslandHub.controller.isDemoMedia(item)) {
            if (command == MediaCommand.PlayPause) IslandHub.controller.toggleDemoPlayback()
            return
        }
        when (command) {
            MediaCommand.PlayPause -> IslandHub.media.playPause()
            MediaCommand.Next -> IslandHub.media.next()
            MediaCommand.Previous -> IslandHub.media.previous()
            is MediaCommand.Seek -> IslandHub.media.seekTo(command.positionMs)
        }
    }

    override fun onIslandSize(size: IntSize) {
        islandSize = size
        if (!animating) {
            handler.removeCallbacks(fitRunnable)
            handler.postDelayed(fitRunnable, 32)
        }
    }

    override fun onAnimating(running: Boolean) {
        animating = running
        if (!running) {
            handler.removeCallbacks(fitRunnable)
            handler.postDelayed(fitRunnable, 24)
        }
    }

    companion object {
        private const val TAG = "IslandOverlay"
        private const val GROW_DELAY_MS = 40L
        private const val SLOP_DP = 4f
        const val BUBBLE_GAP_DP = 6f
    }
}

/** Raiz da janela: repassa toques fora da ilha e mudanças de orientação. */
class OverlayRootView(context: Context) : FrameLayout(context) {
    var onOutside: (() -> Unit)? = null
    var onConfigChanged: (() -> Unit)? = null

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            onOutside?.invoke()
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        onConfigChanged?.invoke()
    }
}
