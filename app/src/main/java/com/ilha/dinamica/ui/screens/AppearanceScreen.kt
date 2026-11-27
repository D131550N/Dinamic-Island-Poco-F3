package com.ilha.dinamica.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.data.Keys
import com.ilha.dinamica.data.OverlayMode
import com.ilha.dinamica.data.PopupStyle
import com.ilha.dinamica.overlay.IslandGeometry
import com.ilha.dinamica.ui.components.GroupDivider
import com.ilha.dinamica.ui.components.InfoCard
import com.ilha.dinamica.ui.components.ScreenScaffold
import com.ilha.dinamica.ui.components.SectionHeader
import com.ilha.dinamica.ui.components.SettingsGroup
import com.ilha.dinamica.ui.components.SliderRow
import com.ilha.dinamica.ui.components.SwitchRow
import kotlin.math.roundToInt

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = IslandHub.prefs
    val s by prefs.state.collectAsStateWithLifecycle()
    val mode by IslandHub.overlayMode.collectAsStateWithLifecycle()
    val g = remember(s) { IslandGeometry.compute(ctx, s) }

    // Enquanto esta tela está aberta, a ilha real fica visível para servir de régua.
    LifecycleResumeEffect(Unit) {
        IslandHub.calibrating.value = true
        onPauseOrDispose { IslandHub.calibrating.value = false }
    }

    ScreenScaffold("Aparência e posição", onBack) {
        item {
            InfoCard(
                title = if (mode == OverlayMode.NONE) "A ilha não está ativa" else "Modo de ajuste ligado",
                text = if (mode == OverlayMode.NONE) {
                    "Conceda a acessibilidade na tela de permissões para ver a ilha de verdade enquanto ajusta."
                } else {
                    "A ilha está aparecendo no topo da tela. Use os controles até a câmera ficar bem no meio da pílula."
                },
            )
        }
        item { SectionHeader("Posição em volta da câmera") }
        item {
            SettingsGroup {
                SliderRow(
                    title = "Altura",
                    valueText = "${g.heightDp.roundToInt()} dp" + if (s.heightDp <= 0f) " · auto" else "",
                    value = g.heightDp,
                    range = 22f..44f,
                ) { prefs.set(Keys.HEIGHT, (it * 2).roundToInt() / 2f) }
                SliderRow(
                    title = "Subir / descer",
                    valueText = "%+.1f dp".format(s.offsetYDp),
                    value = s.offsetYDp,
                    range = -12f..24f,
                ) { prefs.set(Keys.OFFSET_Y, (it * 2).roundToInt() / 2f) }
                SliderRow(
                    title = "Esquerda / direita",
                    valueText = "%+.1f dp".format(s.offsetXDp),
                    value = s.offsetXDp,
                    range = -40f..40f,
                ) { prefs.set(Keys.OFFSET_X, (it * 2).roundToInt() / 2f) }
                SliderRow(
                    title = "Largura da pílula",
                    valueText = "${g.compactWidthDp.roundToInt()} dp" + if (s.compactWidthDp <= 0f) " · auto" else "",
                    value = g.compactWidthDp,
                    range = 120f..300f,
                ) { prefs.set(Keys.COMPACT_WIDTH, it.roundToInt().toFloat()) }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { prefs.resetGeometry() }) { Text("Restaurar automático") }
                }
            }
        }
        item { SectionHeader("Notificações") }
        item {
            SettingsGroup {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                    SegmentedButton(
                        selected = s.popupStyle == PopupStyle.CARD,
                        onClick = { prefs.set(Keys.POPUP_STYLE, PopupStyle.CARD.name) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) { Text("Cartão") }
                    SegmentedButton(
                        selected = s.popupStyle == PopupStyle.PILL,
                        onClick = { prefs.set(Keys.POPUP_STYLE, PopupStyle.PILL.name) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) { Text("Pílula (sistema)") }
                }
                Text(
                    if (s.popupStyle == PopupStyle.CARD) {
                        "Cartão grande com foto, título e mensagem (estilo HyperOS 3)."
                    } else {
                        "Faixa preta da altura da barra de status, igual ao aviso \"Não perturbe ativado\": " +
                            "título à esquerda da câmera e mensagem à direita."
                    },
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
                SliderRow(
                    title = "Tempo na tela",
                    valueText = "%.1f s".format(s.popupDurationMs / 1000f),
                    value = s.popupDurationMs / 1000f,
                    range = 2f..10f,
                    steps = 15,
                ) { prefs.set(Keys.POPUP_DURATION, (it * 1000).roundToInt()) }
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 12.dp)) {
                    FilledTonalButton(onClick = { IslandHub.controller.showDemoNotification() }) {
                        Text("Testar notificação")
                    }
                }
            }
        }
        item { SectionHeader("Detalhes") }
        item {
            SettingsGroup {
                SwitchRow(
                    title = "Pílula sempre visível",
                    subtitle = "Mantém uma pequena ilha em volta da câmera mesmo sem nada acontecendo",
                    checked = s.idlePill,
                ) { prefs.set(Keys.IDLE_PILL, it) }
                GroupDivider()
                SwitchRow(
                    title = "Ondas coloridas",
                    subtitle = "Usa a cor da capa do álbum nas ondas da música",
                    checked = s.coloredVisualizer,
                ) { prefs.set(Keys.COLORED_VISUALIZER, it) }
                GroupDivider()
                SwitchRow(
                    title = "Vibração ao tocar",
                    subtitle = "Pequena vibração ao expandir, recolher e segurar",
                    checked = s.haptics,
                ) { prefs.set(Keys.HAPTICS, it) }
            }
        }
    }
}
