package com.ilha.dinamica.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ilha.dinamica.ui.components.InfoCard
import com.ilha.dinamica.ui.components.PermissionCard
import com.ilha.dinamica.ui.components.ScreenScaffold
import com.ilha.dinamica.ui.components.SectionHeader
import com.ilha.dinamica.util.PermissionState
import com.ilha.dinamica.util.SystemIntents

private val Essential = Color(0xFFEF4444)
private val Recommended = Color(0xFFF59E0B)
private val Optional = Color(0xFF64748B)

@Composable
fun PermissionsScreen(perms: PermissionState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val xiaomi = SystemIntents.isXiaomi
    ScreenScaffold("Permissões", onBack) {
        item {
            InfoCard(
                text = "Sem root, a ilha funciona com permissões que você mesmo concede. " +
                    "Nada é enviado para a internet: o app nem tem permissão de internet.",
            )
        }
        item { SectionHeader("Essenciais") }
        item {
            PermissionCard(
                title = "Acesso às notificações",
                description = "Permite ler as notificações de todos os apps para mostrá-las na ilha e controlar a música que está tocando.",
                tag = "Essencial",
                tagColor = Essential,
                granted = perms.notificationAccess,
                actionLabel = "Conceder acesso",
                onAction = { SystemIntents.openNotificationAccess(ctx) },
            )
        }
        item {
            PermissionCard(
                title = "Acessibilidade (desenhar a ilha)",
                description = "É o único jeito, sem root, de desenhar por cima da barra de status, em volta da câmera. " +
                    "Em Acessibilidade › Apps baixados (ou Serviços instalados), ative \"Ilha Dinâmica (sobreposição)\". " +
                    "O app não lê o conteúdo da tela.",
                tag = "Essencial",
                tagColor = Essential,
                granted = perms.accessibility,
                actionLabel = "Abrir acessibilidade",
                onAction = { SystemIntents.openAccessibility(ctx) },
            )
        }
        if (Build.VERSION.SDK_INT >= 33 && (!perms.notificationAccess || !perms.accessibility)) {
            item {
                InfoCard(
                    title = "A opção aparece bloqueada / \"Configuração restrita\"?",
                    text = "O Android 13 bloqueia essas permissões para apps instalados por APK. Abra as informações " +
                        "do app, toque nos 3 pontinhos (⋮) no canto superior e escolha \"Permitir configurações " +
                        "restritas\". Depois volte aqui e conceda de novo.",
                    color = Recommended,
                ) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { SystemIntents.openAppDetails(ctx) }) { Text("Abrir informações do app") }
                }
            }
        }
        item { SectionHeader("Para não parar de funcionar") }
        item {
            PermissionCard(
                title = "Sem restrição de bateria",
                description = "Evita que o sistema feche a ilha para economizar bateria.",
                tag = "Recomendado",
                tagColor = Recommended,
                granted = perms.battery,
                actionLabel = "Permitir",
                onAction = { SystemIntents.requestBattery(ctx) },
            )
        }
        if (xiaomi) {
            item {
                PermissionCard(
                    title = "Início automático (HyperOS)",
                    description = "Ative \"Início automático\" para a Ilha Dinâmica voltar sozinha depois de reiniciar ou limpar a memória. " +
                        "Também vale escolher \"Sem restrições\" em Economia de bateria.",
                    tag = "Recomendado",
                    tagColor = Recommended,
                    granted = null,
                    actionLabel = "Abrir início automático",
                    onAction = { SystemIntents.openAutostart(ctx) },
                ) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { SystemIntents.openMiuiBatterySaver(ctx) }) { Text("Economia de bateria do app") }
                }
            }
            item {
                PermissionCard(
                    title = "Outras permissões (HyperOS)",
                    description = "Em \"Outras permissões\", permita \"Exibir janelas pop-up enquanto executa em segundo plano\" " +
                        "(necessário para abrir apps e a resposta rápida tocando na ilha) e \"Exibir na tela de bloqueio\".",
                    tag = "Recomendado",
                    tagColor = Recommended,
                    granted = null,
                    actionLabel = "Abrir outras permissões",
                    onAction = { SystemIntents.openMiuiOtherPermissions(ctx) },
                )
            }
        }
        item { SectionHeader("Alternativa") }
        item {
            PermissionCard(
                title = "Sobrepor a outros apps",
                description = "Só é usada se a acessibilidade estiver desligada. Nesse modo a ilha fica por baixo dos ícones " +
                    "da barra de status, então o visual não fica perfeito.",
                tag = "Opcional",
                tagColor = Optional,
                granted = perms.overlay,
                actionLabel = "Permitir sobreposição",
                onAction = { SystemIntents.openOverlay(ctx) },
            )
        }
        item {
            Text(
                "Dica: depois de atualizar o app, o Android pode desligar a acessibilidade. É só ativar de novo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier,
            )
        }
    }
}
