package com.ilha.dinamica.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageUtils {

    fun drawableToBitmap(d: Drawable, maxPx: Int): Bitmap? = try {
        if (d is BitmapDrawable && d.bitmap != null) {
            scaleDown(d.bitmap, maxPx)
        } else {
            val w0 = if (d.intrinsicWidth > 0) d.intrinsicWidth else maxPx
            val h0 = if (d.intrinsicHeight > 0) d.intrinsicHeight else maxPx
            val scale = min(1f, maxPx.toFloat() / max(w0, h0))
            val w = max(1, (w0 * scale).roundToInt())
            val h = max(1, (h0 * scale).roundToInt())
            d.toBitmap(w, h, Bitmap.Config.ARGB_8888)
        }
    } catch (t: Throwable) {
        null
    }

    fun scaleDown(b: Bitmap, maxPx: Int): Bitmap {
        val m = max(b.width, b.height)
        if (m <= maxPx) return b
        val s = maxPx.toFloat() / m
        return Bitmap.createScaledBitmap(
            b,
            max(1, (b.width * s).roundToInt()),
            max(1, (b.height * s).roundToInt()),
            true
        )
    }

    fun iconToImage(ctx: Context, icon: Icon?, maxPx: Int): ImageBitmap? {
        if (icon == null) return null
        return try {
            icon.loadDrawable(ctx)?.let { drawableToBitmap(it, maxPx)?.asImageBitmap() }
        } catch (t: Throwable) {
            null
        }
    }

    fun bitmapToImage(b: Bitmap?, maxPx: Int): ImageBitmap? {
        if (b == null || b.isRecycled) return null
        return try {
            scaleDown(b, maxPx).asImageBitmap()
        } catch (t: Throwable) {
            null
        }
    }

    /** Cópia em software (Palette não lê bitmaps de hardware). */
    fun softwareCopy(b: Bitmap): Bitmap? = try {
        if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
    } catch (t: Throwable) {
        null
    }
}

/** Nome e ícone dos apps, com cache. */
object AppInfoCache {
    private const val ICON_PX = 112
    private val labels = HashMap<String, String>()
    private val icons = LruCache<String, ImageBitmap>(80)
    private val missing = HashSet<String>()

    @Synchronized
    fun label(ctx: Context, pkg: String, info: ApplicationInfo? = null): String {
        labels[pkg]?.let { return it }
        val pm = ctx.packageManager
        val label = try {
            val ai = info ?: pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(ai).toString()
        } catch (t: Throwable) {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
        labels[pkg] = label
        return label
    }

    @Synchronized
    fun icon(ctx: Context, pkg: String, info: ApplicationInfo? = null): ImageBitmap? {
        icons.get(pkg)?.let { return it }
        if (pkg in missing) return null
        val pm = ctx.packageManager
        val bmp = try {
            val d = if (info != null) pm.getApplicationIcon(info) else pm.getApplicationIcon(pkg)
            ImageUtils.drawableToBitmap(d, ICON_PX)?.asImageBitmap()
        } catch (t: Throwable) {
            null
        }
        if (bmp != null) icons.put(pkg, bmp) else missing.add(pkg)
        return bmp
    }
}
