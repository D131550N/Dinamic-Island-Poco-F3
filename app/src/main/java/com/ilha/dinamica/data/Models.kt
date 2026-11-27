package com.ilha.dinamica.data

import android.app.PendingIntent
import android.app.RemoteInput
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap

/** Tipos de "atividade ao vivo" que ficam fixas na ilha enquanto durarem. */
enum class LiveKind { CALL, TIMER, NAVIGATION, PROGRESS }

class IslandAction(
    val title: String,
    val intent: PendingIntent?,
    val remoteInputs: List<RemoteInput>,
) {
    val isReply: Boolean get() = remoteInputs.isNotEmpty()
}

/** Uma notificação de outro app, já "traduzida" para o formato da ilha. */
data class IslandNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val appIcon: ImageBitmap?,
    val smallIcon: ImageBitmap?,
    val largeIcon: ImageBitmap?,
    val picture: ImageBitmap?,
    val title: String,
    val text: String,
    val bigText: String,
    val color: Int,
    val postTime: Long,
    val contentIntent: PendingIntent?,
    val actions: List<IslandAction>,
    val autoCancel: Boolean,
    val clearable: Boolean,
    val ongoing: Boolean,
    val category: String?,
    val liveKind: LiveKind?,
    val progress: Int = 0,
    val progressMax: Int = 0,
    val progressIndeterminate: Boolean = false,
    val showChronometer: Boolean = false,
    val chronometerCountDown: Boolean = false,
    val whenTime: Long = 0L,
    val isDemo: Boolean = false,
) {
    val progressFraction: Float
        get() = if (progressMax > 0) (progress.toFloat() / progressMax).coerceIn(0f, 1f) else 0f

    /** Texto longo (BigTextStyle) quando existir, senão o texto normal. */
    val fullText: String get() = bigText.ifBlank { text }

    fun contentHash(): Int = (title + "\u0000" + text).hashCode()
}

data class MediaInfo(
    val packageName: String,
    val appName: String,
    val appIcon: ImageBitmap?,
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    val accent: Int,
    val isPlaying: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    val positionUpdatedAt: Long,
    val speed: Float,
    val lastPlayingAt: Long,
    val isDemo: Boolean = false,
) {
    fun positionAt(now: Long = SystemClock.elapsedRealtime()): Long {
        val base = positionMs.coerceAtLeast(0L)
        if (!isPlaying || positionUpdatedAt <= 0L) return clamp(base)
        return clamp(base + ((now - positionUpdatedAt) * speed).toLong())
    }

    private fun clamp(p: Long): Long =
        if (durationMs > 0) p.coerceIn(0L, durationMs) else p.coerceAtLeast(0L)
}

/** Algo que pode ocupar a ilha compacta. */
sealed interface LiveItem {
    val id: String
    val packageName: String

    /** Muda quando o conteúdo muda de verdade (usado para "minimizar até mudar"). */
    val version: String
}

data class MediaItem(val media: MediaInfo) : LiveItem {
    override val id: String get() = "media"
    override val packageName: String get() = media.packageName
    override val version: String get() = "${media.title}|${media.isPlaying}"
}

data class OngoingItem(val n: IslandNotification) : LiveItem {
    override val id: String get() = "live:${n.key}"
    override val packageName: String get() = n.packageName
    override val version: String get() = "${n.liveKind}|${n.title}"
}

data class ChargingItem(val level: Int) : LiveItem {
    override val id: String get() = "charging"
    override val packageName: String get() = "android"
    override val version: String get() = "charging"
}

/** O que a ilha está mostrando agora. [key] decide quando há transição animada. */
sealed interface IslandContent {
    val key: String

    data object Hidden : IslandContent {
        override val key: String get() = "hidden"
    }

    data object Idle : IslandContent {
        override val key: String get() = "idle"
    }

    data class Compact(val primary: LiveItem, val secondary: LiveItem?) : IslandContent {
        override val key: String get() = "compact:${primary.id}"
    }

    data class Popup(
        val notification: IslandNotification,
        val expanded: Boolean,
        val hideContent: Boolean,
        val bump: Int,
    ) : IslandContent {
        override val key: String get() = "popup:${notification.key}:$expanded"
    }

    data class Expanded(val item: LiveItem) : IslandContent {
        override val key: String get() = "expanded:${item.id}"
    }
}

enum class OverlayMode { NONE, ACCESSIBILITY, FALLBACK }

class PendingReply(val notification: IslandNotification, val action: IslandAction)
