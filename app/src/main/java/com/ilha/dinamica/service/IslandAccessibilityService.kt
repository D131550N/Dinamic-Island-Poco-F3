package com.ilha.dinamica.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.overlay.OverlayCoordinator

/**
 * Serviço de acessibilidade usado APENAS para:
 *  1. desenhar a ilha numa janela TYPE_ACCESSIBILITY_OVERLAY, que fica acima da
 *     barra de status (em volta da câmera) — apps comuns não conseguem isso sem root;
 *  2. saber qual app está aberto (para não repetir a notificação do próprio app).
 * Não lê o conteúdo da tela (canRetrieveWindowContent = false).
 */
class IslandAccessibilityService : AccessibilityService() {

    private var imePackages: Set<String> = emptySet()

    override fun onServiceConnected() {
        super.onServiceConnected()
        IslandHub.accessibilityService = this
        IslandHub.accessibilityConnected.value = true
        imePackages = try {
            getSystemService(InputMethodManager::class.java)?.inputMethodList
                ?.map { it.packageName }?.toSet() ?: emptySet()
        } catch (_: Throwable) {
            emptySet()
        }
        OverlayCoordinator.onAccessibilityConnected(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == SYSTEM_UI || pkg in imePackages) return
        val cls = event.className?.toString().orEmpty()
        if (cls.startsWith("android.widget.Toast")) return
        if (IslandHub.foregroundPackage.value != pkg) IslandHub.foregroundPackage.value = pkg
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        OverlayCoordinator.onConfigurationChanged()
    }

    private fun cleanup() {
        if (IslandHub.accessibilityService === this) IslandHub.accessibilityService = null
        IslandHub.accessibilityConnected.value = false
        IslandHub.foregroundPackage.value = null
        OverlayCoordinator.onAccessibilityDisconnected(this)
    }

    companion object {
        private const val SYSTEM_UI = "com.android.systemui"
    }
}
