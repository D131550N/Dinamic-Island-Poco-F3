package com.ilha.dinamica.service

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.data.LiveKind
import com.ilha.dinamica.data.OverlayMode
import com.ilha.dinamica.overlay.OverlayCoordinator

/**
 * Recebe TODAS as notificações do sistema (permissão "Acesso às notificações")
 * e decide o que vira pop-up, o que vira atividade ao vivo e o que é ignorado.
 */
class IslandNotificationListener : NotificationListenerService() {

    private val contentHashes = HashMap<String, Int>()
    private val lastOngoingUpdate = HashMap<String, Long>()
    private val selfCancelled = HashSet<String>()
    private val ranking = Ranking()

    override fun onListenerConnected() {
        super.onListenerConnected()
        IslandHub.listener = this
        IslandHub.listenerConnected.value = true
        IslandHub.media.start(ComponentName(this, IslandNotificationListener::class.java))
        try {
            val map = currentRanking
            activeNotifications?.forEach { handle(it, map, initial = true) }
        } catch (t: Throwable) {
            Log.w(TAG, "Falha ao ler notificações ativas", t)
        }
        OverlayCoordinator.onListenerConnected(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        teardown()
        try {
            requestRebind(ComponentName(this, IslandNotificationListener::class.java))
        } catch (t: Throwable) {
            Log.w(TAG, "requestRebind falhou", t)
        }
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun teardown() {
        if (IslandHub.listener === this) IslandHub.listener = null
        IslandHub.listenerConnected.value = false
        IslandHub.media.stop()
        IslandHub.clearLive()
        contentHashes.clear()
        OverlayCoordinator.onListenerDisconnected(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        OverlayCoordinator.onConfigurationChanged()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        if (sbn == null) return
        try {
            handle(sbn, rankingMap, initial = false)
        } catch (t: Throwable) {
            Log.w(TAG, "Erro ao processar ${sbn.packageName}", t)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn == null) return
        val key = sbn.key
        IslandHub.removeLive(key)
        contentHashes.remove(key)
        lastOngoingUpdate.remove(key)
        if (selfCancelled.remove(key)) return
        IslandHub.controller.onNotificationRemoved(key)
    }

    fun cancelSafely(key: String) {
        try {
            cancelNotification(key)
        } catch (t: Throwable) {
            Log.w(TAG, "cancelNotification falhou", t)
        }
    }

    private fun dismissOriginal(key: String) {
        selfCancelled.add(key)
        cancelSafely(key)
    }

    private fun handle(sbn: StatusBarNotification, rankingMap: RankingMap?, initial: Boolean) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        val key = sbn.key

        if (NotificationParser.isMedia(n)) {
            NotificationParser.mediaArt(this, n)?.let { IslandHub.media.setNotificationArt(sbn.packageName, it) }
            return
        }

        val ongoing = NotificationParser.isOngoing(n)
        val wasLive = IslandHub.liveNotifications.value.containsKey(key)
        if (ongoing && !initial && wasLive) {
            // Barras de progresso atualizam várias vezes por segundo: limita a ~1,5x/s.
            val now = SystemClock.elapsedRealtime()
            val extras = n.extras
            val max = extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
            val finished = max > 0 && (extras?.getInt(Notification.EXTRA_PROGRESS, 0) ?: 0) >= max
            if (now - (lastOngoingUpdate[key] ?: 0L) < ONGOING_THROTTLE_MS && !finished) return
            lastOngoingUpdate[key] = now
        }

        val parsed = NotificationParser.parse(this, sbn) ?: return
        val hash = parsed.contentHash()

        if (parsed.liveKind != null) {
            IslandHub.putLive(parsed)
            contentHashes[key] = hash
            val incomingCall = parsed.liveKind == LiveKind.CALL && !parsed.showChronometer &&
                parsed.actions.isNotEmpty()
            if (!initial && !wasLive && incomingCall && IslandHub.prefs.current.showCalls) {
                IslandHub.controller.autoExpand("live:$key")
            }
            return
        }
        if (wasLive) IslandHub.removeLive(key)

        val previous = contentHashes.put(key, hash)
        if (initial || ongoing) return

        val s = IslandHub.prefs.current
        if (!s.showNotifications) return
        if (sbn.packageName in s.excludedPackages) return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0 && groupHasChildren(sbn)) return

        val r = rankingMap?.let { if (it.getRanking(key, ranking)) ranking else null }
        if (r != null) {
            if (s.onlyAlerting && r.importance < NotificationManager.IMPORTANCE_DEFAULT) return
            if (s.respectDnd && !r.matchesInterruptionFilter()) return
            if (Build.VERSION.SDK_INT >= 28 && r.isSuspended) return
        }

        if (previous != null) {
            if (previous == hash) return
            if ((n.flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0) {
                IslandHub.controller.updateIfShowing(parsed)
                return
            }
        }
        if (parsed.title.isBlank() && parsed.text.isBlank()) return
        if (s.hideForegroundApp && sbn.packageName == IslandHub.foregroundPackage.value) return

        IslandHub.recordSeenPackage(sbn.packageName)
        IslandHub.controller.enqueue(parsed)

        if (s.dismissOriginal && sbn.isClearable && IslandHub.overlayMode.value != OverlayMode.NONE) {
            dismissOriginal(key)
        }
    }

    private fun groupHasChildren(sbn: StatusBarNotification): Boolean = try {
        activeNotifications?.any {
            it.packageName == sbn.packageName && it.groupKey == sbn.groupKey && it.key != sbn.key &&
                (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
        } ?: false
    } catch (t: Throwable) {
        true
    }

    companion object {
        private const val TAG = "IslandListener"
        private const val ONGOING_THROTTLE_MS = 650L
    }
}
