package com.ilha.dinamica.service

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.ilha.dinamica.core.AppInfoCache
import com.ilha.dinamica.core.IslandActions
import com.ilha.dinamica.core.ImageUtils
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.data.MediaInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Acompanha os players de música/vídeo pelas sessões de mídia do Android.
 * Só funciona com o "Acesso às notificações" concedido.
 */
class MediaTracker(private val ctx: Context) {

    private val msm: MediaSessionManager? = ctx.getSystemService(MediaSessionManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val controllers = LinkedHashMap<MediaSession.Token, MediaController>()
    private val callbacks = HashMap<MediaSession.Token, MediaController.Callback>()
    private val wasPlaying = HashMap<MediaSession.Token, Boolean>()
    private val lastPlayingAt = HashMap<String, Long>()
    private val notificationArt = HashMap<String, ImageBitmap>()
    private val accentCache = HashMap<String, Int>()
    private val pendingAccents = HashSet<String>()
    private var order: List<MediaSession.Token> = emptyList()
    private var primary: MediaController? = null
    private var started = false

    private var lastArtSource: Bitmap? = null
    private var lastArt: ImageBitmap? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        onSessions(list ?: emptyList())
    }

    fun start(component: ComponentName) {
        val m = msm ?: return
        try {
            if (started) m.removeOnActiveSessionsChangedListener(sessionsListener)
            m.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
            started = true
            onSessions(m.getActiveSessions(component))
        } catch (t: Throwable) {
            Log.w(TAG, "Sem acesso às sessões de mídia", t)
        }
    }

    fun stop() {
        try {
            if (started) msm?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Throwable) {
        }
        started = false
        controllers.forEach { (token, c) -> callbacks[token]?.let { runCatching { c.unregisterCallback(it) } } }
        controllers.clear()
        callbacks.clear()
        wasPlaying.clear()
        primary = null
        IslandHub.mediaInfo.value = null
    }

    fun setNotificationArt(pkg: String, art: ImageBitmap) {
        if (notificationArt[pkg] === art) return
        notificationArt[pkg] = art
        if (primary?.packageName == pkg) refresh()
    }

    private fun onSessions(list: List<MediaController>) {
        val tokens = list.map { it.sessionToken }.toSet()
        val it = controllers.entries.iterator()
        while (it.hasNext()) {
            val (token, c) = it.next()
            if (token !in tokens) {
                callbacks.remove(token)?.let { cb -> runCatching { c.unregisterCallback(cb) } }
                wasPlaying.remove(token)
                it.remove()
            }
        }
        for (c in list) {
            if (c.packageName == ctx.packageName) continue
            val token = c.sessionToken
            if (controllers.containsKey(token)) continue
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
                override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
                override fun onSessionDestroyed() {
                    controllers.remove(token)
                    callbacks.remove(token)
                    wasPlaying.remove(token)
                    refresh()
                }
            }
            try {
                c.registerCallback(cb, handler)
                controllers[token] = c
                callbacks[token] = cb
            } catch (t: Throwable) {
                Log.w(TAG, "registerCallback falhou", t)
            }
        }
        order = list.map { it.sessionToken }
        refresh()
    }

    fun refresh() {
        val now = SystemClock.elapsedRealtime()
        val ordered = order.mapNotNull { controllers[it] } +
            controllers.values.filter { it.sessionToken !in order }
        for (c in ordered) {
            val playing = isActive(c)
            if (playing || wasPlaying[c.sessionToken] == true) lastPlayingAt[c.packageName] = now
            wasPlaying[c.sessionToken] = playing
        }
        val chosen = ordered.firstOrNull { isActive(it) && it.metadata != null }
            ?: ordered.filter { it.metadata != null && lastPlayingAt.containsKey(it.packageName) }
                .maxByOrNull { lastPlayingAt[it.packageName] ?: 0L }
        primary = chosen
        IslandHub.mediaInfo.value = chosen?.let { build(it) }
    }

    private fun build(c: MediaController): MediaInfo {
        val md = c.metadata
        val st = c.playbackState
        val pkg = c.packageName
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val source = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val art = artFor(source) ?: notificationArt[pkg]
        val accentKey = "$pkg|$title|$artist|${art?.hashCode()}"
        val accent = accentCache[accentKey] ?: run {
            computeAccent(accentKey, art)
            DEFAULT_ACCENT
        }
        return MediaInfo(
            packageName = pkg,
            appName = AppInfoCache.label(ctx, pkg),
            appIcon = AppInfoCache.icon(ctx, pkg),
            title = title,
            artist = artist,
            art = art,
            accent = accent,
            isPlaying = isActive(c),
            durationMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L,
            positionMs = st?.position ?: 0L,
            positionUpdatedAt = st?.lastPositionUpdateTime ?: 0L,
            speed = st?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            lastPlayingAt = lastPlayingAt[pkg] ?: 0L,
        )
    }

    private fun artFor(source: Bitmap?): ImageBitmap? {
        if (source == null) return null
        if (source === lastArtSource) return lastArt
        val img = ImageUtils.bitmapToImage(source, ART_PX)
        lastArtSource = source
        lastArt = img
        return img
    }

    private fun computeAccent(key: String, art: ImageBitmap?) {
        if (art == null) {
            accentCache[key] = DEFAULT_ACCENT
            return
        }
        if (!pendingAccents.add(key)) return
        IslandHub.scope.launch {
            val color = withContext(Dispatchers.Default) { paletteColor(art) }
            accentCache[key] = color
            pendingAccents.remove(key)
            refresh()
        }
    }

    private fun paletteColor(art: ImageBitmap): Int = try {
        val bmp = ImageUtils.softwareCopy(art.asAndroidBitmap())
        if (bmp == null) DEFAULT_ACCENT else {
            val p = Palette.from(bmp).maximumColorCount(16).generate()
            val swatch = p.vibrantSwatch ?: p.lightVibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch
            swatch?.rgb?.let { visibleOnBlack(it) } ?: DEFAULT_ACCENT
        }
    } catch (t: Throwable) {
        DEFAULT_ACCENT
    }

    private fun visibleOnBlack(color: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[1] = hsl[1].coerceAtLeast(0.45f)
        hsl[2] = hsl[2].coerceIn(0.58f, 0.78f)
        return ColorUtils.HSLToColor(hsl)
    }

    // ------------------------------------------------------------ controles

    fun playPause() {
        val c = primary ?: return
        try {
            if (isActive(c)) c.transportControls.pause() else c.transportControls.play()
        } catch (_: Throwable) {
        }
    }

    fun next() = runCatching { primary?.transportControls?.skipToNext() }.let { }
    fun previous() = runCatching { primary?.transportControls?.skipToPrevious() }.let { }
    fun seekTo(ms: Long) = runCatching { primary?.transportControls?.seekTo(ms) }.let { }

    fun openPlayer() {
        val c = primary ?: return
        val pi = c.sessionActivity
        if (pi == null || !IslandActions.send(pi)) IslandActions.launchApp(c.packageName)
    }

    private fun isActive(c: MediaController): Boolean = when (c.playbackState?.state) {
        PlaybackState.STATE_PLAYING,
        PlaybackState.STATE_BUFFERING,
        PlaybackState.STATE_CONNECTING,
        PlaybackState.STATE_FAST_FORWARDING,
        PlaybackState.STATE_REWINDING,
        PlaybackState.STATE_SKIPPING_TO_NEXT,
        PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
        PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM -> true
        else -> false
    }

    companion object {
        private const val TAG = "MediaTracker"
        private const val ART_PX = 320
        const val DEFAULT_ACCENT = 0xFFFFFFFF.toInt()
    }
}
