package com.ilha.dinamica.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ilha.dinamica.core.CrashGuard
import com.ilha.dinamica.ui.components.ScreenScaffold
import com.ilha.dinamica.util.SystemIntents

@Composable
private fun TipCard(title: String, body: String, actions: (@Composable () -> Unit)? = null) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actions != null) {
                Spacer(Modifier.height(12.dp))
                actions()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TipsScreen(onBack: () -> Unit, onOpenApps: () -> Unit) {
    val ctx = LocalContext.current
    val lastError = androidx.compose.runtime.remember { CrashGuard.lastError(ctx) }
    ScreenScaffold("Dicas para HyperOS", onBack) {
        item {
            TipCard(
                "1. Não ver a notificação duas vezes",
                "Sem root, nenhum app consegue mudar o balão nativo do sistema. A Ilha Dinâmica mostra a sua " +
                    "própria versão por cima. Para ficar só a ilha:\n\n" +
                    "• Configurações › Notificações e Central de controle › escolha o app › desative " +
                    "\"Notificações flutuantes\" (as notificações continuam na central).\n" +
                    "• Ou, na lista de Apps daqui, toque no sino ao lado do app.",
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onOpenApps) { Text("Lista de apps") }
                    OutlinedButton(onClick = { SystemIntents.openNotificationSettings(ctx) }) { Text("Notificações do sistema") }
                }
            }
        }
        item {
            TipCard(
                "2. Manter a ilha sempre funcionando",
                "O HyperOS fecha apps em segundo plano para economizar bateria. Para evitar:\n\n" +
                    "• Ative o Início automático da Ilha Dinâmica.\n" +
                    "• Em Economia de bateria do app, escolha \"Sem restrições\".\n" +
                    "• Abra os Recentes, segure o card da Ilha Dinâmica e toque no cadeado.",
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { SystemIntents.openAutostart(ctx) }) { Text("Início automático") }
                    OutlinedButton(onClick = { SystemIntents.openMiuiBatterySaver(ctx) }) { Text("Bateria") }
                }
            }
        }
        item {
            TipCard(
                "3. Gestos da ilha",
                "• Tocar na pílula: expande (player de música, chamada, timer…).\n" +
                    "• Tocar no cartão expandido ou na notificação: abre o app.\n" +
                    "• Segurar a pílula: abre o app direto. Segurar a notificação: mostra as ações.\n" +
                    "• Deslizar para baixo: mostra as ações (Responder, Marcar como lida…).\n" +
                    "• Deslizar para cima: dispensa a notificação ou esconde a atividade até ela mudar.\n" +
                    "• Tocar fora: recolhe a ilha.",
            )
        }
        item {
            TipCard(
                "4. Se a ilha sumir",
                "• Depois de atualizar o app, o Android desliga a acessibilidade: ative de novo.\n" +
                    "• Se a opção estiver cinza (\"Configuração restrita\"), abra as informações do app, toque em ⋮ e " +
                    "\"Permitir configurações restritas\".\n" +
                    "• Se a música não aparecer, desligue e ligue o Acesso às notificações.",
            ) {
                OutlinedButton(onClick = { SystemIntents.openAppDetails(ctx) }) { Text("Informações do app") }
            }
        }
        item {
            TipCard(
                "5. Limitações sem root",
                "• A ilha é uma janela por cima da tela: em telas protegidas do sistema (instalador, algumas telas de " +
                    "segurança) o Android esconde sobreposições.\n" +
                    "• As ondas da música são animadas (ler o áudio exigiria permissão de microfone).\n" +
                    "• A posição automática usa o recorte da câmera informado pelo sistema; se não ficar perfeita, " +
                    "ajuste em Aparência e posição.",
            )
        }
        if (lastError != null) {
            item {
                TipCard(
                    "Diagnóstico",
                    "Último erro capturado (a ilha foi recriada automaticamente):\n$lastError",
                ) {
                    OutlinedButton(onClick = { CrashGuard.clear(ctx) }) { Text("Limpar") }
                }
            }
        }
    }
}
