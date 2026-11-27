package com.ilha.dinamica

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.ide.common.rendering.api.SessionParams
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
import com.ilha.dinamica.ui.screens.IslandShowcase
import com.ilha.dinamica.ui.screens.PermissionsScreen
import com.ilha.dinamica.ui.theme.IslandTheme
import com.ilha.dinamica.util.PermissionState
import org.junit.Rule
import org.junit.Test

/**
 * Renderiza cada estado da ilha no topo de uma tela com as medidas do POCO F3
 * (393 dp de largura, 440 dpi, furo central da câmera).
 * Gerar imagens: ./gradlew recordPaparazziDebug  → app/src/test/snapshots/images/
 */
class IslandSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false),
        renderingMode = SessionParams.RenderingMode.SHRINK,
        maxPercentDifference = 1.0,
    )

    private val ctx get() = paparazzi.context

    private val poco = IslandGeometry(
        screenWidthDp = 393f,
        offsetXDp = 0f,
        topDp = 1.5f,
        heightDp = 29f,
        compactWidthDp = 181f,
        expandedWidthDp = 377f,
        holeDp = 15.5f,
        gapDp = 29.5f,
        density = 2.75f,
    )

    private fun shot(
        content: IslandContent,
        heightDp: Int,
        settings: IslandSettings = IslandSettings(haptics = false),
    ) = paparazzi.snapshot { PhoneTop(poco, content, settings, heightDp) }

    @Test fun s01_oculta() = shot(IslandContent.Hidden, 56)

    @Test fun s02_musicaCompacta() = shot(IslandContent.Compact(MediaItem(DemoData.media(ctx)), null), 56)

    @Test fun s03_chamadaMaisMusica() = shot(
        IslandContent.Compact(OngoingItem(DemoData.call(ctx)), MediaItem(DemoData.media(ctx))), 56,
    )

    @Test fun s04_notificacaoCartao() = shot(
        IslandContent.Popup(DemoData.notification(ctx), expanded = false, hideContent = false, bump = 0), 150,
    )

    @Test fun s05_notificacaoExpandida() = shot(
        IslandContent.Popup(DemoData.notification(ctx), expanded = true, hideContent = false, bump = 0), 210,
    )

    @Test fun s06_notificacaoPilula() = shot(
        IslandContent.Popup(DemoData.notification(ctx), expanded = false, hideContent = false, bump = 0), 56,
        IslandSettings(haptics = false, popupStyle = PopupStyle.PILL),
    )

    @Test fun s07_musicaExpandida() = shot(IslandContent.Expanded(MediaItem(DemoData.media(ctx))), 240)

    @Test fun s08_chamadaExpandida() = shot(IslandContent.Expanded(OngoingItem(DemoData.call(ctx))), 190)

    @Test fun s09_timerExpandido() = shot(IslandContent.Expanded(OngoingItem(DemoData.timer(ctx))), 190)

    @Test fun s10_downloadCompacto() = shot(IslandContent.Compact(OngoingItem(DemoData.download(ctx)), null), 56)

    @Test fun s11_carregando() = shot(IslandContent.Compact(ChargingItem(76), null), 56)

    @Test fun s12_notificacaoBloqueada() = shot(
        IslandContent.Popup(DemoData.notification(ctx), expanded = false, hideContent = true, bump = 0), 150,
    )

    @Test fun s13_downloadExpandido() = shot(IslandContent.Expanded(OngoingItem(DemoData.download(ctx))), 170)

    @Test fun a01_vitrine() = paparazzi.snapshot {
        IslandTheme(dark = true) {
            Box(Modifier.background(Color(0xFF0E0F13)).padding(16.dp)) { IslandShowcase() }
        }
    }

    @Test fun a02_permissoes() = paparazzi.snapshot {
        IslandTheme(dark = true) {
            Box(Modifier.size(393.dp, 1400.dp)) { PermissionsScreen(PermissionState(true, false, false, false)) {} }
        }
    }
}

/** Topo de um app claro (como a tela "Confirmar telefone") com a ilha e o furo da câmera. */
@Composable
private fun PhoneTop(g: IslandGeometry, content: IslandContent, s: IslandSettings, heightDp: Int) {
    Box(
        Modifier
            .size(g.screenWidthDp.dp, heightDp.dp)
            .background(Color(0xFFF4F5F7)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height((g.topDp * 2 + g.heightDp).dp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("10:59", color = Color(0xFF111111), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("5G  99%", color = Color(0xFF111111), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Column(Modifier.padding(start = 20.dp, top = 52.dp)) {
            Box(Modifier.size(180.dp, 18.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFD9DBE0)))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.size(300.dp, 12.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFE4E6EA)))
            Spacer(Modifier.height(8.dp))
            Box(Modifier.size(240.dp, 12.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFE4E6EA)))
        }
        IslandRoot(g, content, s, NoOpIslandHost)
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (g.topDp + (g.heightDp - g.holeDp) / 2f).dp)
                .size(g.holeDp.dp)
                .clip(CircleShape)
                .background(Color(0xFF15171C)),
        )
    }
}
