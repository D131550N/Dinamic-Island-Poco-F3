package com.ilha.dinamica.overlay

import android.accessibilityservice.AccessibilityService
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.WindowManager
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.data.OverlayMode

/**
 * Decide quem desenha a ilha:
 *  - Serviço de acessibilidade (preferido): janela acima da barra de status.
 *  - Alternativa: o serviço de notificações com a permissão "Sobrepor a outros apps"
 *    (a ilha fica por baixo dos ícones da barra de status).
 */
object OverlayCoordinator {
    private var a11yHost: AccessibilityService? = null
    private var a11yOverlay: IslandOverlay? = null
    private var listenerHost: NotificationListenerService? = null
    private var fallbackOverlay: IslandOverlay? = null

    fun onAccessibilityConnected(service: AccessibilityService) {
        a11yHost = service
        removeFallback()
        a11yOverlay?.detach()
        val overlay = IslandOverlay(service, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
        a11yOverlay = if (overlay.attach()) overlay else null
        if (a11yOverlay == null) ensureFallback()
        publish()
    }

    fun onAccessibilityDisconnected(service: AccessibilityService) {
        if (a11yHost !== service) return
        a11yOverlay?.detach()
        a11yOverlay = null
        a11yHost = null
        ensureFallback()
        publish()
    }

    fun onListenerConnected(listener: NotificationListenerService) {
        listenerHost = listener
        ensureFallback()
        publish()
    }

    fun onListenerDisconnected(listener: NotificationListenerService) {
        if (listenerHost !== listener) return
        removeFallback()
        listenerHost = null
        publish()
    }

    /** Chamado pela tela do app ao voltar das configurações do sistema. */
    fun refresh() {
        ensureFallback()
        publish()
    }

    /** Recria as janelas da ilha do zero (usado depois de um erro). */
    fun recreate() {
        val host = a11yHost
        a11yOverlay?.detach()
        a11yOverlay = null
        removeFallback()
        if (host != null) {
            val overlay = IslandOverlay(host, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
            a11yOverlay = if (overlay.attach()) overlay else null
        }
        ensureFallback()
        publish()
    }

    fun onConfigurationChanged() {
        a11yOverlay?.onConfigurationChanged()
        fallbackOverlay?.onConfigurationChanged()
    }

    private fun ensureFallback() {
        if (a11yOverlay != null || fallbackOverlay != null) return
        val host = listenerHost ?: return
        if (!Settings.canDrawOverlays(host)) return
        val overlay = IslandOverlay(host, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        fallbackOverlay = if (overlay.attach()) overlay else null
    }

    private fun removeFallback() {
        fallbackOverlay?.detach()
        fallbackOverlay = null
    }

    private fun publish() {
        IslandHub.overlayMode.value = when {
            a11yOverlay != null -> OverlayMode.ACCESSIBILITY
            fallbackOverlay != null -> OverlayMode.FALLBACK
            else -> OverlayMode.NONE
        }
    }
}
