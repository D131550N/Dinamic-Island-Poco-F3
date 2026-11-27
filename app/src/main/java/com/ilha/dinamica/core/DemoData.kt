package com.ilha.dinamica.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.ilha.dinamica.data.IslandAction
import com.ilha.dinamica.data.IslandNotification
import com.ilha.dinamica.data.LiveKind
import com.ilha.dinamica.data.MediaInfo
import java.util.concurrent.atomic.AtomicInteger

/** Dados de exemplo para testar a ilha e para a pré-visualização do app. */
object DemoData {
    private val counter = AtomicInteger()
    private var artCache: ImageBitmap? = null
    private var avatarCache: ImageBitmap? = null
    private var avatar2Cache: ImageBitmap? = null

    fun media(ctx: Context, playing: Boolean = true): MediaInfo {
        val now = SystemClock.elapsedRealtime()
        return MediaInfo(
            packageName = ctx.packageName,
            appName = "Música",
            appIcon = AppInfoCache.icon(ctx, ctx.packageName),
            title = "Noite de Verão",
            artist = "Ilha Dinâmica",
            art = art(),
            accent = 0xFFFF7AA8.toInt(),
            isPlaying = playing,
            durationMs = 214_000L,
            positionMs = 71_000L,
            positionUpdatedAt = now,
            speed = 1f,
            lastPlayingAt = now,
            isDemo = true,
        )
    }

    fun notification(ctx: Context): IslandNotification = IslandNotification(
        key = "demo:${counter.incrementAndGet()}",
        packageName = ctx.packageName,
        appName = "Mensagens",
        appIcon = AppInfoCache.icon(ctx, ctx.packageName),
        smallIcon = null,
        largeIcon = avatar(),
        picture = null,
        title = "Ana Souza",
        text = "Oi! A ilha dinâmica ficou linda no seu POCO 😄 Deslize para baixo para ver as ações.",
        bigText = "",
        color = 0xFF34C759.toInt(),
        postTime = System.currentTimeMillis(),
        contentIntent = null,
        actions = listOf(
            IslandAction("Responder", null, listOf(android.app.RemoteInput.Builder("demo").setLabel("Responder").build())),
            IslandAction("Marcar como lida", null, emptyList()),
        ),
        autoCancel = true,
        clearable = true,
        ongoing = false,
        category = "msg",
        liveKind = null,
        isDemo = true,
    )

    fun call(ctx: Context): IslandNotification = IslandNotification(
        key = "demo:call",
        packageName = ctx.packageName,
        appName = "Telefone",
        appIcon = AppInfoCache.icon(ctx, ctx.packageName),
        smallIcon = null,
        largeIcon = avatar2(),
        picture = null,
        title = "Carlos Lima",
        text = "Chamada em andamento",
        bigText = "",
        color = 0xFF34C759.toInt(),
        postTime = System.currentTimeMillis(),
        contentIntent = null,
        actions = listOf(IslandAction("Desligar", null, emptyList())),
        autoCancel = false,
        clearable = false,
        ongoing = true,
        category = "call",
        liveKind = LiveKind.CALL,
        showChronometer = true,
        whenTime = System.currentTimeMillis() - 42_000L,
        isDemo = true,
    )

    fun timer(ctx: Context): IslandNotification = IslandNotification(
        key = "demo:timer",
        packageName = ctx.packageName,
        appName = "Relógio",
        appIcon = AppInfoCache.icon(ctx, ctx.packageName),
        smallIcon = null,
        largeIcon = null,
        picture = null,
        title = "Timer",
        text = "Pizza no forno",
        bigText = "",
        color = 0xFFFF9F0A.toInt(),
        postTime = System.currentTimeMillis(),
        contentIntent = null,
        actions = listOf(IslandAction("Pausar", null, emptyList()), IslandAction("Cancelar", null, emptyList())),
        autoCancel = false,
        clearable = false,
        ongoing = true,
        category = "alarm",
        liveKind = LiveKind.TIMER,
        showChronometer = true,
        chronometerCountDown = true,
        whenTime = System.currentTimeMillis() + 5 * 60_000L + 30_000L,
        isDemo = true,
    )

    fun download(ctx: Context): IslandNotification = IslandNotification(
        key = "demo:download",
        packageName = ctx.packageName,
        appName = "Downloads",
        appIcon = AppInfoCache.icon(ctx, ctx.packageName),
        smallIcon = null,
        largeIcon = null,
        picture = null,
        title = "foto_praia.zip",
        text = "Baixando… 64%",
        bigText = "",
        color = 0xFF0A84FF.toInt(),
        postTime = System.currentTimeMillis(),
        contentIntent = null,
        actions = emptyList(),
        autoCancel = false,
        clearable = false,
        ongoing = true,
        category = "progress",
        liveKind = LiveKind.PROGRESS,
        progress = 64,
        progressMax = 100,
        isDemo = true,
    )

    @Synchronized
    private fun art(): ImageBitmap = artCache ?: run {
        val size = 256
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), size.toFloat(),
            intArrayOf(0xFFFF6FA5.toInt(), 0xFF8E5CFF.toInt(), 0xFF2D3BFF.toInt()), null,
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = RadialGradient(
            size * 0.72f, size * 0.28f, size * 0.42f,
            0xCCFFE29A.toInt(), 0x00FFE29A, Shader.TileMode.CLAMP
        )
        c.drawCircle(size * 0.72f, size * 0.28f, size * 0.42f, p)
        p.shader = null
        p.color = 0x55000000
        val wave = Path().apply {
            moveTo(0f, size * 0.78f)
            cubicTo(size * 0.3f, size * 0.62f, size * 0.6f, size * 0.95f, size.toFloat(), size * 0.72f)
            lineTo(size.toFloat(), size.toFloat())
            lineTo(0f, size.toFloat())
            close()
        }
        c.drawPath(wave, p)
        b.asImageBitmap().also { artCache = it }
    }

    @Synchronized
    private fun avatar(): ImageBitmap = avatarCache ?: makeAvatar("A", 0xFF34C759.toInt(), 0xFF0A84FF.toInt())
        .also { avatarCache = it }

    @Synchronized
    private fun avatar2(): ImageBitmap = avatar2Cache ?: makeAvatar("C", 0xFFFF9F0A.toInt(), 0xFFFF375F.toInt())
        .also { avatar2Cache = it }

    private fun makeAvatar(letter: String, c1: Int, c2: Int): ImageBitmap {
        val size = 160
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), c1, c2, Shader.TileMode.CLAMP)
        c.drawCircle(size / 2f, size / 2f, size / 2f, p)
        p.shader = null
        p.color = 0xFFFFFFFF.toInt()
        p.textSize = size * 0.48f
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        val y = size / 2f - (p.descent() + p.ascent()) / 2f
        c.drawText(letter, size / 2f, y, p)
        return b.asImageBitmap()
    }
}
