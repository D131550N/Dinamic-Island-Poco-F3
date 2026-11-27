package com.ilha.dinamica.overlay.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ilha.dinamica.R
import com.ilha.dinamica.data.ChargingItem
import com.ilha.dinamica.data.IslandContent
import com.ilha.dinamica.data.IslandSettings
import com.ilha.dinamica.data.LiveItem
import com.ilha.dinamica.data.LiveKind
import com.ilha.dinamica.data.MediaItem
import com.ilha.dinamica.data.OngoingItem
import com.ilha.dinamica.data.PopupStyle
import com.ilha.dinamica.overlay.IslandGeometry
import com.ilha.dinamica.overlay.IslandHost
import com.ilha.dinamica.overlay.IslandOverlay

/**
 * A ilha inteira. Um único fundo preto cujo tamanho é animado com mola entre os
 * estados (oculta → pílula → cartão), como a Dynamic Island / HyperIsland.
 */
@Composable
fun IslandRoot(
    geometry: IslandGeometry,
    content: IslandContent,
    settings: IslandSettings,
    host: IslandHost,
    modifier: Modifier = Modifier,
) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        val transition = updateTransition(targetState = content, label = "island")
        val running = transition.isRunning || transition.currentState != transition.targetState
        LaunchedEffect(running) { host.onAnimating(running) }

        val alpha by transition.animateFloat(
            transitionSpec = {
                if (targetState is IslandContent.Hidden) tween(170, delayMillis = 220) else tween(110)
            },
            label = "alpha",
        ) { if (it is IslandContent.Hidden) 0f else 1f }

        var pressed by remember { mutableStateOf(false) }
        val pressScale by animateFloatAsState(
            targetValue = if (pressed) 0.955f else 1f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
            label = "press",
        )

        // "Pulo" quando a mesma notificação recebe conteúdo novo.
        val bump = remember { Animatable(1f) }
        val popup = content as? IslandContent.Popup
        LaunchedEffect(popup?.notification?.key, popup?.bump) {
            if ((popup?.bump ?: 0) > 0) {
                bump.snapTo(1.04f)
                bump.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f))
            }
        }

        var islandWidthPx by remember { mutableIntStateOf(0) }

        Box(
            modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { host.onOutsideTap() } },
        ) {
            transition.AnimatedContent(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = geometry.offsetXDp.dp, y = geometry.topDp.dp)
                    .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                    .onSizeChanged {
                        islandWidthPx = it.width
                        host.onIslandSize(it)
                    }
                    .graphicsLayer {
                        this.alpha = alpha
                        val s = pressScale * bump.value
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        shape = DefaultIslandShape
                        clip = true
                    }
                    .background(Color.Black),
                contentAlignment = Alignment.TopCenter,
                contentKey = { it.key },
                transitionSpec = { islandTransform() },
            ) { target ->
                IslandBody(target, geometry, settings, host) { pressed = it }
            }

            SecondaryBubble(content, geometry, islandWidthPx, host)
        }
    }
}

private fun AnimatedContentTransitionScope<IslandContent>.islandTransform(): ContentTransform {
    val sizeSpec: FiniteAnimationSpec<IntSize> = when {
        targetState is IslandContent.Hidden ->
            spring(dampingRatio = 0.9f, stiffness = 520f, visibilityThreshold = IntSize.VisibilityThreshold)
        initialState is IslandContent.Hidden ->
            spring(dampingRatio = 0.68f, stiffness = 430f, visibilityThreshold = IntSize.VisibilityThreshold)
        else ->
            spring(dampingRatio = 0.74f, stiffness = 360f, visibilityThreshold = IntSize.VisibilityThreshold)
    }
    val enter = fadeIn(tween(210, delayMillis = 90)) +
        scaleIn(
            animationSpec = tween(300, delayMillis = 50, easing = FastOutSlowInEasing),
            initialScale = 0.86f,
            transformOrigin = TransformOrigin(0.5f, 0f),
        )
    val exit = fadeOut(tween(90)) +
        scaleOut(animationSpec = tween(150), targetScale = 0.9f, transformOrigin = TransformOrigin(0.5f, 0f))
    return (enter togetherWith exit).using(SizeTransform(clip = true) { _, _ -> sizeSpec })
}

@Composable
private fun IslandBody(
    target: IslandContent,
    g: IslandGeometry,
    s: IslandSettings,
    host: IslandHost,
    onPress: (Boolean) -> Unit,
) {
    val gestures = rememberIslandGestures(target, host, s.haptics, onPress)
    when (target) {
        IslandContent.Hidden -> Box(Modifier.size(g.heightDp.dp))
        IslandContent.Idle -> Box(gestures.size(g.idleWidthDp.dp, g.heightDp.dp))
        is IslandContent.Compact -> CompactIsland(target.primary, g, s, gestures)
        is IslandContent.Popup ->
            if (s.popupStyle == PopupStyle.PILL && !target.expanded) PopupPill(target, g, gestures)
            else PopupCard(target, g, host, gestures)
        is IslandContent.Expanded -> when (val item = target.item) {
            is MediaItem -> ExpandedMedia(item, g, s, host, gestures)
            is OngoingItem -> ExpandedLive(item.n, g, host, gestures)
            is ChargingItem -> CompactIsland(item, g, s, gestures)
        }
    }
}

@Composable
private fun rememberIslandGestures(
    target: IslandContent,
    host: IslandHost,
    haptics: Boolean,
    onPress: (Boolean) -> Unit,
): Modifier {
    val view = LocalView.current
    val current by rememberUpdatedState(target)
    val hapticsOn by rememberUpdatedState(haptics)
    val threshold = with(LocalDensity.current) { 22.dp.toPx() }
    val feedback: (Int) -> Unit = { type -> if (hapticsOn) view.performHapticFeedback(type) }
    return Modifier
        .pointerInput(target.key) {
            detectTapGestures(
                onPress = {
                    onPress(true)
                    host.onInteraction()
                    tryAwaitRelease()
                    onPress(false)
                },
                onTap = {
                    feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    host.onTap(current)
                },
                onLongPress = {
                    feedback(HapticFeedbackConstants.LONG_PRESS)
                    host.onLongPress(current)
                },
            )
        }
        .pointerInput(target.key) {
            var total = 0f
            detectVerticalDragGestures(
                onDragStart = { total = 0f },
                onDragCancel = { total = 0f },
                onDragEnd = {
                    if (total < -threshold) {
                        feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        host.onSwipe(current, up = true)
                    } else if (total > threshold) {
                        feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        host.onSwipe(current, up = false)
                    }
                },
                onVerticalDrag = { change, dy ->
                    total += dy
                    change.consume()
                },
            )
        }
}

/** Bolinha separada à direita quando há duas atividades (ex.: música + timer). */
@Composable
private fun BoxScope.SecondaryBubble(
    content: IslandContent,
    g: IslandGeometry,
    islandWidthPx: Int,
    host: IslandHost,
) {
    val secondary = (content as? IslandContent.Compact)?.secondary
    val holder = remember { object { var item: LiveItem? = null } }
    if (secondary != null) holder.item = secondary
    val islandHalf = with(LocalDensity.current) { (islandWidthPx / 2f).toDp() }
    val x = g.offsetXDp.dp + islandHalf + IslandOverlay.BUBBLE_GAP_DP.dp + (g.heightDp / 2f).dp
    AnimatedVisibility(
        visible = secondary != null,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(x = x, y = g.topDp.dp),
        enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = 500f)) + fadeIn(),
        exit = scaleOut(tween(160)) + fadeOut(tween(120)),
    ) {
        val item = holder.item ?: return@AnimatedVisibility
        Box(
            Modifier
                .size(g.heightDp.dp)
                .clip(CircleShape)
                .background(Color.Black)
                .clickable { host.onSecondaryTap(item) },
            contentAlignment = Alignment.Center,
        ) {
            BubbleIcon(item, (g.heightDp - 10f).dp)
        }
    }
}

@Composable
private fun BubbleIcon(item: LiveItem, size: androidx.compose.ui.unit.Dp) {
    when (item) {
        is MediaItem -> ArtThumb(item.media.art ?: item.media.appIcon, size, size / 2)
        is ChargingItem -> TintIcon(R.drawable.ic_bolt, IslandColors.Charge, size * 0.8f)
        is OngoingItem -> when (item.n.liveKind) {
            LiveKind.CALL -> TintIcon(R.drawable.ic_call, IslandColors.Call, size * 0.72f)
            LiveKind.TIMER -> TintIcon(R.drawable.ic_timer, IslandColors.Timer, size * 0.8f)
            LiveKind.NAVIGATION -> TintIcon(R.drawable.ic_navigation, IslandColors.Nav, size * 0.8f)
            LiveKind.PROGRESS -> ProgressRing(
                item.n.progressFraction,
                item.n.progressIndeterminate,
                kindColor(item.n),
                Modifier.size(size * 0.85f),
            )
            null -> ArtThumb(item.n.appIcon, size, size / 2)
        }
    }
}
