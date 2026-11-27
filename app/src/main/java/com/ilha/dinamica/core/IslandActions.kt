package com.ilha.dinamica.core

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.util.Log
import com.ilha.dinamica.data.ChargingItem
import com.ilha.dinamica.data.IslandAction
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.data.IslandNotification
import com.ilha.dinamica.data.LiveItem
import com.ilha.dinamica.data.MediaItem
import com.ilha.dinamica.data.OngoingItem
import com.ilha.dinamica.ui.QuickReplyActivity

/** Ações executadas quando o usuário toca na ilha. */
object IslandActions {
    private const val TAG = "IslandActions"
    private val ctx get() = IslandHub.app

    fun openNotification(n: IslandNotification) {
        if (n.isDemo) return
        val sent = n.contentIntent?.let { send(it) } ?: false
        if (!sent) launchApp(n.packageName)
        if (n.autoCancel && !n.ongoing) IslandHub.listener?.cancelSafely(n.key)
    }

    fun openItem(item: LiveItem) {
        when (item) {
            is MediaItem -> if (!item.media.isDemo) IslandHub.media.openPlayer()
            is OngoingItem -> openNotification(item.n)
            is ChargingItem -> Unit
        }
    }

    fun performAction(n: IslandNotification, action: IslandAction) {
        if (action.isReply) {
            QuickReplyActivity.start(ctx, n, action)
            return
        }
        if (n.isDemo) return
        action.intent?.let { send(it) }
    }

    @Suppress("DEPRECATION")
    fun send(pi: PendingIntent, fillIn: Intent? = null): Boolean = try {
        val options = if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions.makeBasic().apply {
                setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            }.toBundle()
        } else null
        pi.send(ctx, 0, fillIn, null, null, null, options)
        true
    } catch (t: Throwable) {
        Log.w(TAG, "PendingIntent falhou: ${t.message}")
        false
    }

    fun launchApp(pkg: String) {
        try {
            ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
                ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Não abriu $pkg: ${t.message}")
        }
    }

    /** Desliza para baixo na ilha = abre a central de notificações. */
    fun openNotificationShade() {
        val a11y = IslandHub.accessibilityService
        if (a11y != null && a11y.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)) return
        try {
            @Suppress("WrongConstant")
            val sbm = ctx.getSystemService("statusbar")
            sbm?.javaClass?.getMethod("expandNotificationsPanel")?.invoke(sbm)
        } catch (t: Throwable) {
            Log.w(TAG, "Não abriu a central: ${t.message}")
        }
    }
}
