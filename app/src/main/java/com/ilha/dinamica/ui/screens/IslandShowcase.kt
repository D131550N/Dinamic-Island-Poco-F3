package com.ilha.dinamica.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ilha.dinamica.core.DemoData
import com.ilha.dinamica.data.ChargingItem
import com.ilha.dinamica.data.IslandContent
import com.ilha.dinamica.data.IslandSettings
import com.ilha.dinamica.data.MediaItem
import com.ilha.dinamica.data.OngoingItem
import com.ilha.dinamica.data.PopupStyle
import com.ilha.dinamica.overlay.IslandGeometry
import com.ilha.dinamica.overlay.NoOpIslandHost
import com.ilha.dinamica.overlay.ui.IslandRoot
import kotlinx.coroutines.delay

private class DemoStep(val content: IslandContent, val label: String, val millis: Long, val style: PopupStyle = PopupStyle.CARD)

/** Pré-visualização animada da ilha no topo de um "celular" de mentira. */
@Composable
fun IslandShowcase(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val steps = remember {
        val media = MediaItem(DemoData.media(ctx))
        val notification = DemoData.notification(ctx)
        listOf(
            DemoStep(IslandContent.Hidden, "Nada acontecendo: só a câmera", 1400),
            DemoStep(IslandContent.Compact(media, null), "Música tocando", 2600),
            DemoStep(IslandContent.Popup(notification, expanded = false, hideContent = false, bump = 0), "Nova mensagem", 3000),
            DemoStep(IslandContent.Compact(media, null), "Volta para a música", 1300),
            DemoStep(IslandContent.Expanded(media), "Toque: player completo", 3200),
            DemoStep(IslandContent.Compact(OngoingItem(DemoData.call(ctx)), media), "Chamada + música", 2800),
            DemoStep(
                IslandContent.Popup(notification.copy(key = "demo:pill"), expanded = false, hideContent = false, bump = 0),
                "Estilo pílula (igual ao aviso do sistema)", 3000, PopupStyle.PILL,
            ),
            DemoStep(IslandContent.Compact(ChargingItem(76), null), "Carregando", 2000),
            DemoStep(IslandContent.Expanded(OngoingItem(DemoData.timer(ctx))), "Timer com ações", 3000),
        )
    }
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(steps[index].millis)
            index = (index + 1) % steps.size
        }
    }
    val step = steps[index]
    val baseSettings = remember { IslandSettings(haptics = false) }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(268.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1B2A6B), Color(0xFF5B3FC4), Color(0xFFE36FA0)),
                )
            ),
    ) {
        val geometry = remember(maxWidth) { IslandGeometry.preview(maxWidth.value, density) }
        // barra de status de mentira
        Row(
            Modifier
                .fillMaxWidth()
                .height((geometry.topDp + geometry.heightDp + geometry.topDp).dp)
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("10:59", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("5G  99%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        IslandRoot(
            geometry = geometry,
            content = step.content,
            settings = baseSettings.copy(popupStyle = step.style),
            host = NoOpIslandHost,
        )
        // a câmera frontal (furo) por cima de tudo
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (geometry.topDp + (geometry.heightDp - geometry.holeDp) / 2f).dp)
                .size(geometry.holeDp.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF2A3350), Color(0xFF07080B)))),
        )
        AnimatedContent(
            targetState = step.label,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            label = "caption",
        ) { label ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.width(0.dp))
    }
}
