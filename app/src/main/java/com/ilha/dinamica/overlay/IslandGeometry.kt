package com.ilha.dinamica.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.view.WindowInsets
import android.view.WindowManager
import com.ilha.dinamica.data.IslandSettings
import kotlin.math.max
import kotlin.math.min

/**
 * Medidas da ilha em dp, calculadas a partir do recorte da câmera (display cutout)
 * e das preferências do usuário. No POCO F3 a câmera é um furo central no topo.
 */
data class IslandGeometry(
    val screenWidthDp: Float,
    val offsetXDp: Float,
    val topDp: Float,
    val heightDp: Float,
    val compactWidthDp: Float,
    val expandedWidthDp: Float,
    val holeDp: Float,
    val gapDp: Float,
    val density: Float,
) {
    val idleWidthDp: Float get() = max(gapDp + heightDp * 1.7f, heightDp * 2.8f)

    companion object {
        const val MAX_EXPANDED_HEIGHT_DP = 340f

        fun preview(widthDp: Float, density: Float): IslandGeometry {
            val height = 28f
            return IslandGeometry(
                screenWidthDp = widthDp,
                offsetXDp = 0f,
                topDp = 6f,
                heightDp = height,
                compactWidthDp = (widthDp * 0.48f).coerceIn(140f, 210f),
                expandedWidthDp = min(widthDp - 14f, 440f),
                holeDp = 13f,
                gapDp = 27f,
                density = density,
            )
        }

        fun compute(ctx: Context, s: IslandSettings): IslandGeometry {
            val wm = ctx.getSystemService(WindowManager::class.java)
            val density = ctx.resources.displayMetrics.density
            var bounds = Rect(0, 0, ctx.resources.displayMetrics.widthPixels, ctx.resources.displayMetrics.heightPixels)
            var cutout: Rect? = null
            var statusBar = 0
            try {
                if (Build.VERSION.SDK_INT >= 30) {
                    val metrics = wm.currentWindowMetrics
                    bounds = metrics.bounds
                    val insets = metrics.windowInsets
                    statusBar = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
                    cutout = insets.displayCutout?.boundingRectTop?.takeIf { !it.isEmpty }
                } else {
                    bounds = legacyBounds(wm)
                    if (Build.VERSION.SDK_INT >= 29) {
                        @Suppress("DEPRECATION")
                        cutout = wm.defaultDisplay.cutout?.boundingRectTop?.takeIf { !it.isEmpty }
                    }
                }
            } catch (_: Throwable) {
            }
            if (statusBar <= 0) statusBar = resourceStatusBar(ctx)
            if (statusBar <= 0) statusBar = (26 * density).toInt()

            fun dp(px: Float) = px / density
            val screenW = bounds.width().toFloat()
            val screenWdp = dp(screenW)
            val statusBarDp = dp(statusBar.toFloat())
            val holeCenterX = cutout?.exactCenterX() ?: (screenW / 2f)
            val holeCenterY = cutout?.exactCenterY() ?: (statusBar / 2f)
            val holeDp = (cutout?.let { dp(min(it.width(), it.height()).toFloat()) } ?: (statusBarDp * 0.5f))
                .coerceIn(10f, max(10f, statusBarDp * 0.62f))

            val autoHeight = (statusBarDp - 1.5f).coerceIn(24f, 38f)
            val height = if (s.heightDp > 0f) s.heightDp else autoHeight
            val top = (dp(holeCenterY) - height / 2f + s.offsetYDp).coerceAtLeast(0f)
            val autoCompact = (screenWdp * 0.46f).coerceIn(150f, 230f)
            val compact = if (s.compactWidthDp > 0f) s.compactWidthDp else autoCompact

            return IslandGeometry(
                screenWidthDp = screenWdp,
                offsetXDp = dp(holeCenterX - screenW / 2f) + s.offsetXDp,
                topDp = top,
                heightDp = height,
                compactWidthDp = compact.coerceAtMost(screenWdp - 16f),
                expandedWidthDp = min(screenWdp - 16f, 440f),
                holeDp = holeDp,
                gapDp = holeDp + 14f,
                density = density,
            )
        }

        @Suppress("DEPRECATION")
        private fun legacyBounds(wm: WindowManager): Rect {
            val p = Point()
            wm.defaultDisplay.getRealSize(p)
            return Rect(0, 0, p.x, p.y)
        }

        @SuppressLint("DiscouragedApi", "InternalInsetResource")
        private fun resourceStatusBar(ctx: Context): Int {
            val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
            return if (id > 0) ctx.resources.getDimensionPixelSize(id) else 0
        }
    }
}
