package com.ilha.dinamica.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.data.Keys
import com.ilha.dinamica.ui.components.GroupDivider
import com.ilha.dinamica.ui.components.ScreenScaffold
import com.ilha.dinamica.ui.components.SectionHeader
import com.ilha.dinamica.ui.components.SettingsGroup
import com.ilha.dinamica.ui.components.SwitchRow

@Composable
fun BehaviorScreen(onBack: () -> Unit) {
    val prefs = IslandHub.prefs
    val s by prefs.state.collectAsStateWithLifecycle()
    ScreenScaffold("Comportamento", onBack) {
        item { SectionHeader("Notificações") }
        item {
            SettingsGroup {
                SwitchRow("Mostrar notificações na ilha", "Mensagens, e-mails e avisos de qualquer app", s.showNotifications) {
                    prefs.set(Keys.SHOW_NOTIFICATIONS, it)
                }
                GroupDivider()
                SwitchRow(
                    "Só as que avisam",
                    "Ignora notificações silenciosas (as que não tocam nem vibram)",
                    s.onlyAlerting,
                    enabled = s.showNotifications,
                ) { prefs.set(Keys.ONLY_ALERTING, it) }
                GroupDivider()
                SwitchRow("Respeitar o Não perturbe", "Não mostra o que o modo Não perturbe bloquear", s.respectDnd, enabled = s.showNotifications) {
                    prefs.set(Keys.RESPECT_DND, it)
                }
                GroupDivider()
                SwitchRow(
                    "Ignorar o app que está aberto",
                    "Não mostra a notificação nem a atividade do app que você está usando",
                    s.hideForegroundApp,
                ) { prefs.set(Keys.HIDE_FOREGROUND_APP, it) }
                GroupDivider()
                SwitchRow(
                    "Remover a notificação original",
                    "Cuidado: depois de aparecer na ilha, a notificação some também da central de notificações",
                    s.dismissOriginal,
                    enabled = s.showNotifications,
                ) { prefs.set(Keys.DISMISS_ORIGINAL, it) }
            }
        }
        item { SectionHeader("Atividades ao vivo") }
        item {
            SettingsGroup {
                SwitchRow("Música e vídeos", "Capa do álbum e ondas; toque para abrir o player", s.showMedia) {
                    prefs.set(Keys.SHOW_MEDIA, it)
                }
                GroupDivider()
                SwitchRow("Chamadas", "Telefone, WhatsApp e outros: duração e botões de atender/desligar", s.showCalls) {
                    prefs.set(Keys.SHOW_CALLS, it)
                }
                GroupDivider()
                SwitchRow("Timers, cronômetros e gravações", "Contagem ao lado da câmera", s.showTimers) {
                    prefs.set(Keys.SHOW_TIMERS, it)
                }
                GroupDivider()
                SwitchRow("Navegação", "Próxima instrução do GPS (Maps, Waze…)", s.showNavigation) {
                    prefs.set(Keys.SHOW_NAVIGATION, it)
                }
                GroupDivider()
                SwitchRow("Downloads e progresso", "Anel de progresso de downloads, envios e instalações", s.showProgress) {
                    prefs.set(Keys.SHOW_PROGRESS, it)
                }
                GroupDivider()
                SwitchRow("Carregamento", "Mostra a bateria ao conectar o carregador", s.showCharging) {
                    prefs.set(Keys.SHOW_CHARGING, it)
                }
            }
        }
        item { SectionHeader("Quando aparecer") }
        item {
            SettingsGroup {
                SwitchRow("Esconder em tela cheia", "Vídeos e jogos (exceto chamadas e notificações)", s.hideInFullscreen) {
                    prefs.set(Keys.HIDE_FULLSCREEN, it)
                }
                GroupDivider()
                SwitchRow("Esconder na horizontal", "A câmera sai do topo quando o celular deita", s.hideInLandscape) {
                    prefs.set(Keys.HIDE_LANDSCAPE, it)
                }
                GroupDivider()
                SwitchRow("Mostrar na tela de bloqueio", "Por padrão o HyperOS já mostra tudo na tela de bloqueio", s.showOnLockscreen) {
                    prefs.set(Keys.SHOW_LOCKSCREEN, it)
                }
                GroupDivider()
                SwitchRow(
                    "Ocultar conteúdo bloqueado",
                    "Na tela de bloqueio mostra só \"Nova notificação\"",
                    s.hideSensitiveOnLock,
                    enabled = s.showOnLockscreen,
                ) { prefs.set(Keys.HIDE_SENSITIVE_LOCK, it) }
            }
        }
    }
}
