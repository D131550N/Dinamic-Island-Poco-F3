package com.ilha.dinamica.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.ilha.dinamica.overlay.OverlayCoordinator

/**
 * Se o app travar, o Android pode deixar o serviço de acessibilidade como
 * "não está funcionando" até o usuário religá-lo. Para evitar isso, erros na thread
 * principal são registrados e a janela da ilha é recriada, sem derrubar o processo.
 * Se os erros se repetirem muito rápido, desiste e deixa o app fechar normalmente.
 */
object CrashGuard {
    private const val TAG = "CrashGuard"
    private const val PREFS = "island_diagnostics"
    private const val KEY_LAST = "last_error"
    private const val WINDOW_MS = 15_000L
    private const val MAX_IN_WINDOW = 4

    private val recent = ArrayDeque<Long>()
    private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext
        Handler(Looper.getMainLooper()).post {
            while (true) {
                try {
                    Looper.loop()
                } catch (t: Throwable) {
                    Log.e(TAG, "Erro capturado na thread principal", t)
                    record(app, t)
                    val now = SystemClock.elapsedRealtime()
                    recent.addLast(now)
                    while (recent.isNotEmpty() && now - recent.first() > WINDOW_MS) recent.removeFirst()
                    if (recent.size > MAX_IN_WINDOW) throw t
                    try {
                        OverlayCoordinator.recreate()
                    } catch (e: Throwable) {
                        Log.e(TAG, "Falha ao recriar a ilha", e)
                    }
                }
            }
        }
    }

    fun record(ctx: Context, t: Throwable) {
        val text = buildString {
            append(android.text.format.DateFormat.format("dd/MM HH:mm:ss", System.currentTimeMillis()))
            append(" · ")
            append(t.javaClass.simpleName)
            t.message?.let { append(": ").append(it.take(160)) }
            t.stackTrace.firstOrNull { it.className.startsWith("com.ilha") }?.let {
                append(" @ ").append(it.className.substringAfterLast('.')).append(':').append(it.lineNumber)
            }
        }
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LAST, text).apply()
        } catch (_: Throwable) {
        }
    }

    fun lastError(ctx: Context): String? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST, null)

    fun clear(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_LAST).apply()
    }
}
