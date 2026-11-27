package com.ilha.dinamica.service

import android.app.Notification
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import androidx.core.os.BundleCompat
import com.ilha.dinamica.core.AppInfoCache
import com.ilha.dinamica.core.ImageUtils
import com.ilha.dinamica.data.IslandAction
import com.ilha.dinamica.data.IslandNotification
import com.ilha.dinamica.data.LiveKind

/** Converte uma notificação qualquer do Android no modelo da ilha. */
object NotificationParser {
    private const val LARGE_ICON_PX = 160
    private const val SMALL_ICON_PX = 64
    private const val PICTURE_PX = 320
    private const val EXTRA_APP_INFO = "android.appInfo"
    private const val EXTRA_PICTURE_ICON = "android.pictureIcon"
    private const val CATEGORY_STOPWATCH = "stopwatch"

    private val CLOCK_PACKAGES = setOf(
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
    )

    fun isOngoing(n: Notification): Boolean =
        (n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0

    fun isMedia(n: Notification): Boolean {
        val extras = n.extras ?: return false
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return true
        val template = extras.getString(Notification.EXTRA_TEMPLATE) ?: return false
        return template.contains("MediaStyle")
    }

    /** Guarda a capa do álbum da notificação de mídia (alguns players só a colocam ali). */
    fun mediaArt(ctx: Context, n: Notification): ImageBitmap? {
        val extras = n.extras ?: return null
        return ImageUtils.iconToImage(ctx, n.getLargeIcon(), PICTURE_PX)
            ?: ImageUtils.bitmapToImage(parcel(extras, Notification.EXTRA_LARGE_ICON, Bitmap::class.java), PICTURE_PX)
    }

    fun parse(ctx: Context, sbn: StatusBarNotification): IslandNotification? {
        val n = sbn.notification ?: return null
        val extras = n.extras ?: Bundle()
        val pkg = sbn.packageName
        val appInfo = parcel(extras, EXTRA_APP_INFO, ApplicationInfo::class.java)
        val appName = AppInfoCache.label(ctx, pkg, appInfo)
        val appIcon = AppInfoCache.icon(ctx, pkg, appInfo)
        val ongoing = isOngoing(n)

        var title = cs(extras, Notification.EXTRA_TITLE_BIG).ifBlank { cs(extras, Notification.EXTRA_TITLE) }
        var text = cs(extras, Notification.EXTRA_TEXT)
        val bigText = cs(extras, Notification.EXTRA_BIG_TEXT)
        if (text.isBlank()) {
            val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            if (!lines.isNullOrEmpty()) text = lines.last()?.toString().orEmpty()
        }
        if (text.isBlank()) text = bigText

        var largeIcon: ImageBitmap? = null
        try {
            val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
            val messages = style?.messages
            if (style != null && !messages.isNullOrEmpty()) {
                val last = messages.last()
                val sender = last.person?.name?.toString()
                val conversation = style.conversationTitle?.toString()
                val body = last.text?.toString().orEmpty()
                if (style.isGroupConversation && !conversation.isNullOrBlank()) {
                    title = conversation
                    text = if (!sender.isNullOrBlank()) "$sender: $body" else body
                } else {
                    title = sender?.takeIf { it.isNotBlank() } ?: conversation ?: title
                    if (body.isNotBlank()) text = body
                }
                largeIcon = last.person?.icon?.let { icon ->
                    try {
                        icon.loadDrawable(ctx)?.let { d -> ImageUtils.drawableToBitmap(d, LARGE_ICON_PX)?.asImageBitmap() }
                    } catch (t: Throwable) {
                        null
                    }
                }
            }
        } catch (t: Throwable) {
            // estilo de mensagem malformado: usa os campos simples
        }

        if (largeIcon == null) {
            largeIcon = ImageUtils.iconToImage(ctx, n.getLargeIcon(), LARGE_ICON_PX)
                ?: ImageUtils.bitmapToImage(parcel(extras, Notification.EXTRA_LARGE_ICON, Bitmap::class.java), LARGE_ICON_PX)
        }
        val smallIcon = ImageUtils.iconToImage(ctx, n.smallIcon, SMALL_ICON_PX)
        val picture = ImageUtils.bitmapToImage(parcel(extras, Notification.EXTRA_PICTURE, Bitmap::class.java), PICTURE_PX)
            ?: if (Build.VERSION.SDK_INT >= 31) {
                ImageUtils.iconToImage(ctx, parcel(extras, EXTRA_PICTURE_ICON, Icon::class.java), PICTURE_PX)
            } else null

        val actions = n.actions?.mapNotNull { a ->
            val t = a.title?.toString()?.trim().orEmpty()
            if (t.isEmpty()) null
            else IslandAction(t, a.actionIntent, a.remoteInputs?.filter { it.allowFreeFormInput }.orEmpty())
        }.orEmpty().take(3)

        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val chronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val countDown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)

        return IslandNotification(
            key = sbn.key,
            packageName = pkg,
            appName = appName,
            appIcon = appIcon,
            smallIcon = smallIcon,
            largeIcon = largeIcon,
            picture = picture,
            title = title.trim(),
            text = text.trim(),
            bigText = bigText.trim(),
            color = n.color,
            postTime = sbn.postTime,
            contentIntent = n.contentIntent,
            actions = actions,
            autoCancel = (n.flags and Notification.FLAG_AUTO_CANCEL) != 0,
            clearable = sbn.isClearable,
            ongoing = ongoing,
            category = n.category,
            liveKind = classify(n, extras, pkg, ongoing, chronometer, progressMax, indeterminate),
            progress = progress,
            progressMax = progressMax,
            progressIndeterminate = indeterminate,
            showChronometer = chronometer,
            chronometerCountDown = countDown,
            whenTime = n.`when`,
        )
    }

    private fun classify(
        n: Notification,
        extras: Bundle,
        pkg: String,
        ongoing: Boolean,
        chronometer: Boolean,
        progressMax: Int,
        indeterminate: Boolean,
    ): LiveKind? {
        val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        val category = n.category
        val isCall = category == Notification.CATEGORY_CALL || template.endsWith("\$CallStyle")
        if (isCall && (ongoing || n.fullScreenIntent != null)) return LiveKind.CALL
        if (!ongoing) return null
        if (category == Notification.CATEGORY_NAVIGATION) return LiveKind.NAVIGATION
        if (chronometer || category == CATEGORY_STOPWATCH ||
            (category == Notification.CATEGORY_ALARM && pkg in CLOCK_PACKAGES)
        ) return LiveKind.TIMER
        if (progressMax > 0 || (indeterminate && category == Notification.CATEGORY_PROGRESS)) return LiveKind.PROGRESS
        return null
    }

    private fun cs(extras: Bundle, key: String): String = extras.getCharSequence(key)?.toString().orEmpty()

    private fun <T> parcel(extras: Bundle, key: String, cls: Class<T>): T? = try {
        BundleCompat.getParcelable(extras, key, cls)
    } catch (t: Throwable) {
        null
    }
}
