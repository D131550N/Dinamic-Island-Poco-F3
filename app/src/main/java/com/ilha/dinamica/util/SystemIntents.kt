package com.ilha.dinamica.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.ilha.dinamica.R
import com.ilha.dinamica.service.IslandAccessibilityService
import com.ilha.dinamica.service.IslandNotificationListener

data class PermissionState(
    val notificationAccess: Boolean,
    val accessibility: Boolean,
    val overlay: Boolean,
    val battery: Boolean,
) {
    val essentialsOk: Boolean get() = notificationAccess && (accessibility || overlay)
    val missingCount: Int
        get() = listOf(notificationAccess, accessibility || overlay).count { !it }
}

/** Verificação de permissões e atalhos para as telas do Android / HyperOS. */
object SystemIntents {

    val isXiaomi: Boolean
        get() = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true) ||
            Build.BRAND.lowercase() in setOf("xiaomi", "redmi", "poco")

    fun read(ctx: Context) = PermissionState(
        notificationAccess = hasNotificationAccess(ctx),
        accessibility = hasAccessibility(ctx),
        overlay = Settings.canDrawOverlays(ctx),
        battery = isBatteryUnrestricted(ctx),
    )

    fun hasNotificationAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun hasAccessibility(ctx: Context): Boolean {
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = ComponentName(ctx, IslandAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    fun isBatteryUnrestricted(ctx: Context): Boolean =
        ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) ?: false

    fun openNotificationAccess(ctx: Context) {
        val detail = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(ctx, IslandNotificationListener::class.java).flattenToString()
            )
        } else null
        start(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), detail)
    }

    fun openAccessibility(ctx: Context) = start(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun openOverlay(ctx: Context) = start(
        ctx,
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")),
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
    )

    @android.annotation.SuppressLint("BatteryLife")
    fun requestBattery(ctx: Context) = start(
        ctx,
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    )

    fun openAutostart(ctx: Context) = start(
        ctx,
        Intent().setComponent(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        ),
        appDetails(ctx),
    )

    /** "Outras permissões" do HyperOS: janelas pop-up em segundo plano, tela de bloqueio. */
    fun openMiuiOtherPermissions(ctx: Context) = start(
        ctx,
        Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
            .putExtra("extra_pkgname", ctx.packageName),
        Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", ctx.packageName),
        appDetails(ctx),
    )

    fun openMiuiBatterySaver(ctx: Context) = start(
        ctx,
        Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY")
            .setClassName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
            .putExtra("package_name", ctx.packageName)
            .putExtra("package_label", ctx.getString(R.string.app_name)),
        appDetails(ctx),
    )

    fun openAppDetails(ctx: Context) = start(ctx, appDetails(ctx))

    fun openAppNotificationSettings(ctx: Context, pkg: String) = start(
        ctx,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")),
    )

    fun openNotificationSettings(ctx: Context) = start(
        ctx,
        Intent("android.settings.NOTIFICATION_SETTINGS"),
        Intent("android.settings.ALL_APPS_NOTIFICATION_SETTINGS"),
        Intent(Settings.ACTION_SETTINGS),
    )

    private fun appDetails(ctx: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    /** Tenta cada intent em ordem; o HyperOS às vezes bloqueia as telas mais específicas. */
    fun start(ctx: Context, vararg intents: Intent?): Boolean {
        for (intent in intents) {
            if (intent == null) continue
            try {
                ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: Throwable) {
            }
        }
        return false
    }

    @Suppress("DEPRECATION")
    fun launcherPackages(pm: PackageManager): List<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            pm.queryIntentActivities(intent, 0)
        }
        return list.map { it.activityInfo.packageName }.distinct()
    }
}
