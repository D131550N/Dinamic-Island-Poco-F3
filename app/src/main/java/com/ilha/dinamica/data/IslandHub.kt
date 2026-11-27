package com.ilha.dinamica.data

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import com.ilha.dinamica.core.IslandController
import com.ilha.dinamica.service.IslandNotificationListener
import com.ilha.dinamica.service.MediaTracker
import android.util.Log
import com.ilha.dinamica.core.CrashGuard
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Ponto central do app: guarda o estado compartilhado entre o serviço de
 * notificações, o serviço de acessibilidade (que desenha a ilha) e a tela de
 * configurações. Tudo roda no mesmo processo e na thread principal.
 */
object IslandHub {
    lateinit var app: Application
        private set
    lateinit var prefs: Prefs
        private set
    lateinit var controller: IslandController
        private set
    lateinit var media: MediaTracker
        private set

    private val errors = CoroutineExceptionHandler { _, t ->
        Log.e("IslandHub", "Erro em corrotina", t)
        if (::app.isInitialized) CrashGuard.record(app, t)
    }

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + errors)

    /** Notificações contínuas (chamada, timer, navegação, download) por chave. */
    val liveNotifications = MutableStateFlow<Map<String, IslandNotification>>(emptyMap())
    val mediaInfo = MutableStateFlow<MediaInfo?>(null)
    val foregroundPackage = MutableStateFlow<String?>(null)
    val listenerConnected = MutableStateFlow(false)
    val accessibilityConnected = MutableStateFlow(false)
    val overlayMode = MutableStateFlow(OverlayMode.NONE)
    val calibrating = MutableStateFlow(false)

    @Volatile
    var listener: IslandNotificationListener? = null

    @Volatile
    var accessibilityService: AccessibilityService? = null

    var pendingReply: PendingReply? = null

    private lateinit var seenPrefs: SharedPreferences
    private val seenCache = HashSet<String>()

    fun init(app: Application) {
        if (::app.isInitialized) return
        this.app = app
        prefs = Prefs(app)
        seenPrefs = app.getSharedPreferences("island_seen", Context.MODE_PRIVATE)
        seenCache.addAll(seenPrefs.getStringSet(KEY_SEEN, emptySet()) ?: emptySet())
        media = MediaTracker(app)
        controller = IslandController(scope, prefs)
    }

    fun putLive(n: IslandNotification) {
        liveNotifications.update { it + (n.key to n) }
    }

    fun removeLive(key: String) {
        if (liveNotifications.value.containsKey(key)) liveNotifications.update { it - key }
    }

    fun clearLive() {
        liveNotifications.value = emptyMap()
    }

    /** Lembra apps que já mandaram notificação (para a lista de apps). */
    fun recordSeenPackage(pkg: String) {
        if (seenCache.add(pkg)) {
            seenPrefs.edit().putStringSet(KEY_SEEN, HashSet(seenCache)).apply()
        }
    }

    fun seenPackages(): Set<String> = HashSet(seenCache)

    private const val KEY_SEEN = "packages"
}
