package com.ilha.dinamica.overlay.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.ilha.dinamica.R
import com.ilha.dinamica.data.IslandAction
import com.ilha.dinamica.data.IslandNotification
import com.ilha.dinamica.data.LiveKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

object IslandColors {
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB8B8BE)
    val TextTertiary = Color(0xFF8E8E94)
    val Call = Color(0xFF34C759)
    val Decline = Color(0xFFFF453A)
    val Timer = Color(0xFFFF9F0A)
    val Nav = Color(0xFF0A84FF)
    val Charge = Color(0xFF30D158)
    val Chip = Color(0xFF2B2B30)
    val Track = Color(0x33FFFFFF)
}

/** Retângulo com cantos totalmente arredondados até [maxRadius] (pílula ↔ cartão). */
class IslandShape(private val maxRadius: Dp = 34.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = min(size.height / 2f, with(density) { maxRadius.toPx() })
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r)))
    }
}

val DefaultIslandShape = IslandShape()

private val TabularNums = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun IslandLabel(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: TextUnit = 13.sp,
    weight: FontWeight = FontWeight.SemiBold,
) {
    Text(
        text = text,
        color = color,
        fontSize = size,
        fontWeight = weight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TabularNums,
        modifier = modifier,
    )
}

@Composable
fun TintIcon(@DrawableRes res: Int, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    Icon(painterResource(res), contentDescription = null, tint = tint, modifier = modifier.size(size))
}

@Composable
fun ArtThumb(image: ImageBitmap?, size: Dp, corner: Dp, modifier: Modifier = Modifier) {
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(RoundedCornerShape(corner)),
        )
    } else {
        Box(
            modifier
                .size(size)
                .clip(RoundedCornerShape(corner))
                .background(Brush.linearGradient(listOf(Color(0xFF5E5CE6), Color(0xFFBF5AF2)))),
            contentAlignment = Alignment.Center,
        ) {
            TintIcon(R.drawable.ic_music, Color.White, size * 0.55f)
        }
    }
}

/** Avatar da notificação (foto do contato / ícone grande) com o ícone do app no canto. */
@Composable
fun NotificationAvatar(
    n: IslandNotification,
    size: Dp,
    hideContent: Boolean = false,
    badge: Boolean = true,
) {
    val large = if (hideContent) null else n.largeIcon
    Box(Modifier.size(size)) {
        when {
            large != null -> Image(
                bitmap = large,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
            n.appIcon != null -> Image(
                bitmap = n.appIcon,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(size * 0.3f)),
            )
            else -> Box(Modifier.fillMaxSize().clip(CircleShape).background(visibleAccent(n.color)))
        }
        val appIcon = n.appIcon
        if (badge && large != null && appIcon != null) {
            Box(
                Modifier
                    .size(size * 0.42f)
                    .align(Alignment.BottomEnd)
                    .offset(x = 3.dp, y = 3.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .padding(1.5.dp),
            ) {
                Image(
                    bitmap = appIcon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            }
        }
    }
}

@Composable
fun SmallAppIcon(image: ImageBitmap?, size: Dp = 16.dp) {
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)),
        )
    }
}

@Composable
fun TintedBitmap(image: ImageBitmap, tint: Color, size: Dp) {
    Image(
        bitmap = image,
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier.size(size),
    )
}

/** Ondas de áudio animadas (como na HyperIsland). */
@Composable
fun Visualizer(playing: Boolean, color: Color, modifier: Modifier = Modifier, bars: Int = 4) {
    val levels = remember(bars) { List(bars) { i -> Animatable(if (playing) 0.45f + 0.12f * (i % 3) else 0.14f) } }
    LaunchedEffect(playing) {
        if (playing) {
            levels.forEachIndexed { i, a ->
                launch {
                    delay(i * 70L)
                    while (true) {
                        a.animateTo(
                            Random.nextFloat() * 0.72f + 0.28f,
                            tween(Random.nextInt(150, 290), easing = FastOutSlowInEasing),
                        )
                    }
                }
            }
        } else {
            levels.forEach { a -> launch { a.animateTo(0.14f, tween(320)) } }
        }
    }
    Canvas(modifier) {
        val n = levels.size
        val w = size.width / (n + 0.9f * (n - 1))
        val gap = w * 0.9f
        levels.forEachIndexed { i, a ->
            val h = max(w, size.height * a.value)
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (w + gap), (size.height - h) / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 2f, w / 2f),
            )
        }
    }
}

@Composable
fun ProgressRing(
    fraction: Float,
    indeterminate: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 2.5.dp,
) {
    val animated by animateFloatAsState(fraction, tween(450), label = "ring")
    val rotation = if (indeterminate) {
        val t = rememberInfiniteTransition(label = "spin")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "rot").value
    } else 0f
    Canvas(modifier) {
        val sw = stroke.toPx()
        val arcSize = Size(size.width - sw, size.height - sw)
        val topLeft = Offset(sw / 2f, sw / 2f)
        drawArc(color.copy(alpha = 0.25f), 0f, 360f, false, topLeft, arcSize, style = Stroke(sw))
        if (indeterminate) {
            drawArc(color, rotation, 100f, false, topLeft, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
        } else {
            drawArc(color, -90f, 360f * animated, false, topLeft, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun LinearBar(fraction: Float, indeterminate: Boolean, color: Color, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(fraction, tween(450), label = "bar")
    val shift = if (indeterminate) {
        val t = rememberInfiniteTransition(label = "bar")
        t.animateFloat(-0.4f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "shift").value
    } else 0f
    Canvas(modifier.fillMaxWidth().height(5.dp)) {
        val r = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(IslandColors.Track, cornerRadius = r)
        if (indeterminate) {
            val w = size.width * 0.4f
            val x = (size.width * shift).coerceIn(-w, size.width)
            val left = max(0f, x)
            val right = min(size.width, x + w)
            if (right > left) drawRoundRect(color, Offset(left, 0f), Size(right - left, size.height), r)
        } else {
            drawRoundRect(color, Offset.Zero, Size(size.width * animated, size.height), r)
        }
    }
}

@Composable
fun rememberChronoText(base: Long, countDown: Boolean): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(base, countDown) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L - (now % 1000L) + 5L)
        }
    }
    val diff = if (countDown) base - now + 999L else now - base
    return formatDuration(max(0L, diff))
}

@Composable
fun ChronoLabel(n: IslandNotification, color: Color, size: TextUnit = 13.sp, weight: FontWeight = FontWeight.SemiBold) {
    IslandLabel(rememberChronoText(n.whenTime, n.chronometerCountDown), color, size = size, weight = weight)
}

fun formatDuration(ms: Long): String {
    val total = ms / 1000L
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
fun ActionPill(
    text: String,
    background: Color,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        if (icon != null) {
            TintIcon(icon, Color.White, 15.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ControlButton(@DrawableRes res: Int, size: Dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size + 18.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        TintIcon(res, Color.White, size)
    }
}

/** Cores de notificação escuras ficam invisíveis no preto: clareia quando preciso. */
fun visibleAccent(color: Int, fallback: Color = Color.White): Color {
    if (color == 0) return fallback
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color or 0xFF000000.toInt(), hsl)
    if (hsl[2] < 0.52f) hsl[2] = 0.62f
    if (hsl[1] < 0.08f) return fallback
    return Color(ColorUtils.HSLToColor(hsl))
}

private val DECLINE_WORDS = listOf("recus", "deslig", "encerr", "rejeit", "declin", "hang", "reject", "finaliz", "end call")
private val ANSWER_WORDS = listOf("atend", "aceit", "answer", "accept")

fun actionColor(n: IslandNotification, a: IslandAction): Color {
    val isCall = n.liveKind == LiveKind.CALL || n.category == android.app.Notification.CATEGORY_CALL
    if (isCall) {
        val t = a.title.lowercase()
        if (DECLINE_WORDS.any { t.contains(it) }) return IslandColors.Decline
        if (ANSWER_WORDS.any { t.contains(it) }) return IslandColors.Call
    }
    return IslandColors.Chip
}

fun kindColor(n: IslandNotification): Color = when (n.liveKind) {
    LiveKind.CALL -> IslandColors.Call
    LiveKind.TIMER -> IslandColors.Timer
    LiveKind.NAVIGATION -> IslandColors.Nav
    LiveKind.PROGRESS -> visibleAccent(n.color, IslandColors.Nav)
    null -> visibleAccent(n.color)
}

@DrawableRes
fun kindIcon(n: IslandNotification): Int = when (n.liveKind) {
    LiveKind.CALL -> R.drawable.ic_call
    LiveKind.TIMER -> R.drawable.ic_timer
    LiveKind.NAVIGATION -> R.drawable.ic_navigation
    LiveKind.PROGRESS -> R.drawable.ic_download
    null -> R.drawable.ic_record
}
