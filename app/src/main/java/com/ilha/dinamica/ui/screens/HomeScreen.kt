package com.ilha.dinamica.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ilha.dinamica.BuildConfig
import com.ilha.dinamica.core.DemoData
import com.ilha.dinamica.data.ChargingItem
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.data.Keys
import com.ilha.dinamica.data.MediaItem
import com.ilha.dinamica.data.OngoingItem
import com.ilha.dinamica.data.OverlayMode
import com.ilha.dinamica.ui.Screen
import com.ilha.dinamica.ui.components.GroupDivider
import com.ilha.dinamica.ui.components.InfoCard
import com.ilha.dinamica.ui.components.NavRow
import com.ilha.dinamica.ui.components.SettingsGroup
import com.ilha.dinamica.util.PermissionState

@Composable
fun HomeScreen(perms: PermissionState, onNavigate: (Screen) -> Unit) {
    val settings by IslandHub.prefs.state.collectAsStateWithLifecycle()
    val mode by IslandHub.overlayMode.collectAsStateWithLifecycle()
    val listener by IslandHub.listenerConnected.collectAsStateWithLifecycle()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 16.dp, bottom = bottom + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 6.dp)) {
                Text("Ilha Dinâmica", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Notificações e música no estilo HyperOS 3, em volta da câmera.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { IslandShowcase() }
        item {
            StatusCard(
                perms = perms,
                mode = mode,
                listenerConnected = listener,
                enabled = settings.enabled,
                onToggle = { IslandHub.prefs.set(Keys.ENABLED, it) },
                onFix = { onNavigate(Screen.PERMISSIONS) },
            )
        }
        item { TestCard(mode) }
        item {
            SettingsGroup {
                NavRow(Icons.Default.Lock, Color(0xFF3482FF), "Permissões", "Acesso às notificações, acessibilidade, bateria") {
                    onNavigate(Screen.PERMISSIONS)
                }
                GroupDivider()
                NavRow(Icons.Default.Edit, Color(0xFFBF5AF2), "Aparência e posição", "Alinhar com a câmera, estilo, duração") {
                    onNavigate(Screen.APPEARANCE)
                }
                GroupDivider()
                NavRow(Icons.Default.Settings, Color(0xFFFF9F0A), "Comportamento", "O que aparece na ilha e quando") {
                    onNavigate(Screen.BEHAVIOR)
                }
                GroupDivider()
                NavRow(Icons.AutoMirrored.Filled.List, Color(0xFF30D158), "Apps", "Escolha quais apps usam a ilha") {
                    onNavigate(Screen.APPS)
                }
                GroupDivider()
                NavRow(Icons.Default.Info, Color(0xFF64D2FF), "Dicas para HyperOS", "Evitar duplicadas, manter ativo, gestos") {
                    onNavigate(Screen.TIPS)
                }
            }
        }
        item {
            InfoCard(
                title = "Evite notificação repetida",
                text = "Sem root não dá para trocar o balão nativo do sistema. Para que só a ilha apareça, " +
                    "desative \"Notificações flutuantes\" dos apps nas configurações do HyperOS.",
            ) {
                TextButton(onClick = { onNavigate(Screen.TIPS) }, contentPadding = PaddingValues(0.dp)) {
                    Text("Ver como fazer")
                }
            }
        }
        item {
            Text(
                "Versão ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun StatusCard(
    perms: PermissionState,
    mode: OverlayMode,
    listenerConnected: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onFix: () -> Unit,
) {
    val ready = perms.notificationAccess && mode != OverlayMode.NONE
    val (dot, title, subtitle) = when {
        !perms.notificationAccess -> Triple(
            Color(0xFFEF4444), "Falta o acesso às notificações",
            "Sem ele a ilha não recebe notificações nem música.",
        )
        mode == OverlayMode.NONE -> Triple(
            Color(0xFFEF4444), "A ilha ainda não está sendo desenhada",
            "Ative o serviço de acessibilidade da Ilha Dinâmica (recomendado).",
        )
        !listenerConnected -> Triple(
            Color(0xFFF59E0B), "Reconectando ao sistema…",
            "Se demorar, desligue e ligue o acesso às notificações.",
        )
        !enabled -> Triple(Color(0xFF9CA3AF), "Ilha pausada", "Ative a chave para voltar a mostrar a ilha.")
        mode == OverlayMode.FALLBACK -> Triple(
            Color(0xFFF59E0B), "Ilha ativa (modo alternativo)",
            "Funciona, mas fica atrás dos ícones da barra. Ative a acessibilidade para o visual completo.",
        )
        else -> Triple(Color(0xFF22C55E), "Ilha ativa", "Tudo certo! Notificações e música vão aparecer na ilha.")
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (ready) {
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = enabled, onCheckedChange = onToggle)
                }
            }
            if (!ready || mode == OverlayMode.FALLBACK) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onFix, modifier = Modifier.fillMaxWidth()) {
                    Text(if (perms.missingCount > 0) "Configurar permissões (${perms.missingCount})" else "Configurar permissões")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TestCard(mode: OverlayMode) {
    val ctx = LocalContext.current
    val controller = IslandHub.controller
    fun run(block: () -> Unit) {
        if (mode == OverlayMode.NONE) {
            Toast.makeText(ctx, "Ative a acessibilidade (ou a sobreposição) primeiro", Toast.LENGTH_LONG).show()
        } else block()
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("Testar na ilha de verdade", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Toque, segure e deslize a ilha para experimentar os gestos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { run { controller.showDemoNotification() } }) { Text("Notificação", fontSize = 13.sp) }
                FilledTonalButton(onClick = { run { controller.showDemoItem(MediaItem(DemoData.media(ctx))) } }) { Text("Música", fontSize = 13.sp) }
                FilledTonalButton(onClick = { run { controller.showDemoItem(OngoingItem(DemoData.call(ctx))) } }) { Text("Chamada", fontSize = 13.sp) }
                FilledTonalButton(onClick = { run { controller.showDemoItem(OngoingItem(DemoData.timer(ctx))) } }) { Text("Timer", fontSize = 13.sp) }
                FilledTonalButton(onClick = { run { controller.showDemoItem(OngoingItem(DemoData.download(ctx))) } }) { Text("Download", fontSize = 13.sp) }
                FilledTonalButton(onClick = { run { controller.showDemoItem(ChargingItem(76), 4_000L) } }) { Text("Carregando", fontSize = 13.sp) }
            }
        }
    }
}
