package com.ilha.dinamica.overlay.ui

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ilha.dinamica.R
import com.ilha.dinamica.data.ChargingItem
import com.ilha.dinamica.data.IslandContent
import com.ilha.dinamica.data.IslandNotification
import com.ilha.dinamica.data.IslandSettings
import com.ilha.dinamica.data.LiveItem
import com.ilha.dinamica.data.LiveKind
import com.ilha.dinamica.data.MediaItem
import com.ilha.dinamica.data.MediaInfo
import com.ilha.dinamica.data.OngoingItem
import com.ilha.dinamica.overlay.IslandGeometry
import com.ilha.dinamica.overlay.IslandHost
import com.ilha.dinamica.overlay.MediaCommand
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// ============================================================== compacta

/** Pílula em volta da câmera: conteúdo à esquerda e à direita do furo. */
@Composable
fun CompactIsland(item: LiveItem, g: IslandGeometry, s: IslandSettings, modifier: Modifier = Modifier) {
    val h = g.heightDp
    Row(
        modifier
            .size(g.compactWidthDp.dp, h.dp)
            .padding(horizontal = (h * 0.2f).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
            CompactLeading(item, h)
        }
        Spacer(Modifier.width(g.gapDp.dp))
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
            CompactTrailing(item, h, s)
        }
    }
}

@Composable
private fun CompactLeading(item: LiveItem, h: Float) {
    val size = (h - 9f).coerceAtLeast(14f).dp
    when (item) {
        is MediaItem -> ArtThumb(item.media.art ?: item.media.appIcon, size, size * 0.3f)
        is ChargingItem -> TintIcon(R.drawable.ic_bolt, IslandColors.Charge, size * 0.9f)
        is OngoingItem -> {
            val n = item.n
            when (n.liveKind) {
                LiveKind.CALL -> Box(
                    Modifier.size(size).clip(CircleShape).background(IslandColors.Call),
                    contentAlignment = Alignment.Center,
                ) { TintIcon(R.drawable.ic_call, Color.White, size * 0.6f) }
                LiveKind.TIMER -> TintIcon(R.drawable.ic_timer, IslandColors.Timer, size * 0.95f)
                LiveKind.NAVIGATION -> {
                    val icon = n.largeIcon
                    if (icon != null) Image(icon, null, Modifier.size(size))
                    else TintIcon(R.drawable.ic_navigation, IslandColors.Nav, size * 0.9f)
                }
                else -> {
                    val icon = n.appIcon
                    if (icon != null) ArtThumb(icon, size, size / 2)
                    else TintIcon(kindIcon(n), kindColor(n), size * 0.85f)
                }
            }
        }
    }
}

@Composable
private fun CompactTrailing(item: LiveItem, h: Float, s: IslandSettings) {
    when (item) {
        is MediaItem -> Visualizer(
            playing = item.media.isPlaying,
            color = if (s.coloredVisualizer) Color(item.media.accent) else Color.White,
            modifier = Modifier.size((h * 0.78f).dp, (h * 0.46f).dp),
        )
        is ChargingItem -> IslandLabel("${item.level}%", IslandColors.Charge)
        is OngoingItem -> {
            val n = item.n
            when (n.liveKind) {
                LiveKind.CALL ->
                    if (n.showChronometer) ChronoLabel(n, IslandColors.Call)
                    else IslandLabel("Chamada", IslandColors.Call)
                LiveKind.TIMER ->
                    if (n.showChronometer) ChronoLabel(n, IslandColors.Timer)
                    else IslandLabel(n.text.ifBlank { n.title }, IslandColors.Timer)
                LiveKind.NAVIGATION -> IslandLabel(n.title.ifBlank { n.text }, Color.White)
                LiveKind.PROGRESS -> Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!n.progressIndeterminate) {
                        IslandLabel("${(n.progressFraction * 100).roundToInt()}%", Color.White, size = 12.sp)
                        Spacer(Modifier.width(5.dp))
                    }
                    ProgressRing(
                        n.progressFraction,
                        n.progressIndeterminate,
                        kindColor(n),
                        Modifier.size((h * 0.56f).dp),
                    )
                }
                null -> IslandLabel(n.title, Color.White)
            }
        }
    }
}

// ============================================================== linha da câmera

/** Primeira linha dos estados grandes: fica na altura da câmera, com o furo no meio. */
@Composable
private fun CameraRow(
    g: IslandGeometry,
    start: @Composable RowScope.() -> Unit,
    end: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(g.heightDp.dp)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, content = start)
        Spacer(Modifier.width(g.gapDp.dp))
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            content = end,
        )
    }
}

@Composable
private fun AppLabel(text: String) {
    Text(
        text = text,
        color = IslandColors.TextTertiary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun relativeTime(postTime: Long): String {
    val diff = System.currentTimeMillis() - postTime
    return when {
        postTime <= 0L || diff < 60_000L -> "agora"
        diff < 3_600_000L -> "há ${diff / 60_000L} min"
        else -> android.text.format.DateFormat.format("HH:mm", postTime).toString()
    }
}

// ============================================================== notificação

/** Notificação no formato cartão (estilo HyperOS 3 / Dynamic Island). */
@Composable
fun PopupCard(p: IslandContent.Popup, g: IslandGeometry, host: IslandHost, modifier: Modifier = Modifier) {
    val n = p.notification
    val hide = p.hideContent
    val title = if (hide) n.appName else n.title.ifBlank { n.appName }
    val text = when {
        hide -> "Nova notificação"
        p.expanded -> n.fullText
        else -> n.text.ifBlank { n.fullText }
    }
    val accent = visibleAccent(n.color)
    Column(modifier.width(g.expandedWidthDp.dp).padding(bottom = 14.dp)) {
        CameraRow(
            g,
            start = {
                val small = n.smallIcon
                if (small != null && !hide) TintedBitmap(small, accent, 14.dp) else SmallAppIcon(n.appIcon, 14.dp)
                Spacer(Modifier.width(6.dp))
                AppLabel(n.appName)
            },
            end = { AppLabel(relativeTime(n.postTime)) },
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = if (p.expanded) Alignment.Top else Alignment.CenterVertically,
        ) {
            NotificationAvatar(n, 44.dp, hide)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = IslandColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (text.isNotBlank()) {
                    Text(
                        text = text,
                        color = IslandColors.TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        maxLines = if (p.expanded) 7 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val picture = n.picture
            if (!hide && picture != null) {
                Spacer(Modifier.width(10.dp))
                Image(
                    bitmap = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)),
                )
            }
        }
        if (!hide && n.actions.isNotEmpty()) {
            if (p.expanded) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    n.actions.forEach { a ->
                        ActionPill(
                            text = a.title,
                            background = actionColor(n, a),
                            icon = if (a.isReply) R.drawable.ic_reply else null,
                        ) { host.onAction(n, a) }
                    }
                }
            } else {
                // "alça" indicando que dá para puxar para baixo e ver as ações
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 9.dp)
                        .size(30.dp, 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.22f)),
                )
            }
        }
    }
}

/**
 * Notificação no formato pílula, igual ao aviso nativo do HyperOS (ex.: "Não perturbe
 * ativado"): uma faixa preta da altura da barra de status, título à esquerda da câmera
 * e mensagem à direita, com letreiro rolando.
 */
@Composable
fun PopupPill(p: IslandContent.Popup, g: IslandGeometry, modifier: Modifier = Modifier) {
    val n = p.notification
    val hide = p.hideContent
    val title = if (hide) n.appName else n.title.ifBlank { n.appName }
    val text = if (hide) "Nova notificação" else n.text.ifBlank { n.fullText }
    val h = g.heightDp
    Row(
        modifier
            .size(g.expandedWidthDp.dp, h.dp)
            .padding(horizontal = (h * 0.2f).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            NotificationAvatar(n, (h - 8f).coerceAtLeast(16f).dp, hide, badge = false)
            Spacer(Modifier.width(7.dp))
            Text(
                text = title,
                color = IslandColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 900),
            )
        }
        Spacer(Modifier.width(g.gapDp.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(
                text = text,
                color = IslandColors.TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200),
            )
        }
    }
}

// ============================================================== música expandida

@Composable
fun ExpandedMedia(
    item: MediaItem,
    g: IslandGeometry,
    s: IslandSettings,
    host: IslandHost,
    modifier: Modifier = Modifier,
) {
    val m = item.media
    val accent = if (s.coloredVisualizer) Color(m.accent) else Color.White
    Column(modifier.width(g.expandedWidthDp.dp).padding(bottom = 12.dp)) {
        CameraRow(
            g,
            start = {
                SmallAppIcon(m.appIcon, 16.dp)
                Spacer(Modifier.width(6.dp))
                AppLabel(m.appName)
            },
            end = { Visualizer(m.isPlaying, accent, Modifier.size(22.dp, 13.dp)) },
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtThumb(m.art ?: m.appIcon, 62.dp, 14.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = m.title.ifBlank { m.appName },
                    color = IslandColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500),
                )
                if (m.artist.isNotBlank()) {
                    Text(
                        text = m.artist,
                        color = IslandColors.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (m.durationMs > 0) {
            MediaSeekBar(
                media = m,
                accent = accent,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            ) { host.onMedia(item, MediaCommand.Seek(it)) }
        } else {
            Spacer(Modifier.height(8.dp))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ControlButton(R.drawable.ic_prev, 30.dp) { host.onMedia(item, MediaCommand.Previous) }
            Spacer(Modifier.width(26.dp))
            ControlButton(if (m.isPlaying) R.drawable.ic_pause else R.drawable.ic_play, 40.dp) {
                host.onMedia(item, MediaCommand.PlayPause)
            }
            Spacer(Modifier.width(26.dp))
            ControlButton(R.drawable.ic_next, 30.dp) { host.onMedia(item, MediaCommand.Next) }
        }
    }
}

@Composable
private fun MediaSeekBar(
    media: MediaInfo,
    accent: Color,
    modifier: Modifier = Modifier,
    onSeek: (Long) -> Unit,
) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(media.isPlaying, media.positionUpdatedAt, media.positionMs) {
        now = SystemClock.elapsedRealtime()
        while (media.isPlaying) {
            delay(500)
            now = SystemClock.elapsedRealtime()
        }
    }
    val duration = media.durationMs
    var drag by remember { mutableStateOf<Float?>(null) }
    val position = media.positionAt(now)
    val fraction = drag ?: (position.toFloat() / duration).coerceIn(0f, 1f)
    val shown = if (drag != null) (fraction * duration).toLong() else position
    val labelStyle = TextStyle(fontFeatureSettings = "tnum")
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(formatDuration(shown), color = IslandColors.TextTertiary, fontSize = 11.sp, style = labelStyle)
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .weight(1f)
                .height(24.dp)
                .pointerInput(duration) {
                    detectTapGestures { o -> onSeek(((o.x / size.width).coerceIn(0f, 1f) * duration).toLong()) }
                }
                .pointerInput(duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = {
                            drag?.let { onSeek((it * duration).toLong()) }
                            drag = null
                        },
                        onDragCancel = { drag = null },
                        onHorizontalDrag = { change, _ ->
                            drag = (change.position.x / size.width).coerceIn(0f, 1f)
                            change.consume()
                        },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val barHeight = if (drag != null) 7.dp else 4.dp
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(RoundedCornerShape(50))
                    .background(IslandColors.Track),
            )
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(barHeight)
                    .clip(RoundedCornerShape(50))
                    .background(accent),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "-" + formatDuration((duration - shown).coerceAtLeast(0L)),
            color = IslandColors.TextTertiary,
            fontSize = 11.sp,
            style = labelStyle,
        )
    }
}

// ============================================================== atividade expandida

/** Chamada, timer, navegação ou download expandidos, com as ações da notificação. */
@Composable
fun ExpandedLive(n: IslandNotification, g: IslandGeometry, host: IslandHost, modifier: Modifier = Modifier) {
    val accent = kindColor(n)
    val isCall = n.liveKind == LiveKind.CALL
    Column(modifier.width(g.expandedWidthDp.dp).padding(bottom = 14.dp)) {
        CameraRow(
            g,
            start = {
                SmallAppIcon(n.appIcon, 16.dp)
                Spacer(Modifier.width(6.dp))
                AppLabel(n.appName)
            },
            end = {
                if (n.liveKind == LiveKind.PROGRESS && !n.progressIndeterminate) {
                    IslandLabel("${(n.progressFraction * 100).roundToInt()}%", accent, size = 12.sp)
                } else if (isCall && !n.showChronometer) {
                    IslandLabel("Recebendo", accent, size = 12.sp)
                }
            },
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val large = n.largeIcon
            if (large != null && n.liveKind != LiveKind.NAVIGATION) {
                Image(
                    bitmap = large,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(CircleShape),
                )
            } else {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (large != null) Image(large, null, Modifier.size(30.dp))
                    else TintIcon(kindIcon(n), accent, 26.dp)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = n.title.ifBlank { n.appName },
                    color = IslandColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (n.text.isNotBlank()) {
                    Text(
                        text = n.text,
                        color = IslandColors.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (n.showChronometer && (isCall || n.liveKind == LiveKind.TIMER)) {
                Spacer(Modifier.width(10.dp))
                ChronoLabel(n, accent, size = 24.sp, weight = FontWeight.Medium)
            }
        }
        if (n.liveKind == LiveKind.PROGRESS) {
            LinearBar(
                n.progressFraction,
                n.progressIndeterminate,
                accent,
                Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
        if (n.actions.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                n.actions.forEach { a ->
                    ActionPill(
                        text = a.title,
                        background = actionColor(n, a),
                        modifier = if (isCall) Modifier.weight(1f) else Modifier,
                        icon = if (a.isReply) R.drawable.ic_reply else null,
                    ) { host.onAction(n, a) }
                }
            }
        }
    }
}
