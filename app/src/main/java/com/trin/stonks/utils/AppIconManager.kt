package com.trin.stonks.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.trin.stonks.ui.theme.StonksAccentTheme

/**
 * Dynamically switches the Android home-screen launcher icon to match the user's chosen
 * [StonksAccentTheme].
 *
 * Important Android UX detail: disabling the currently active launcher <activity-alias> while the
 * app is in the foreground causes Android to kill/minimize the task immediately. To avoid ever
 * kicking the user out of the app, [scheduleAccentIcon] queues the icon change while the UI updates
 * instantly in-app, and [applyPendingIconIfNeeded] commits it seamlessly in Activity.onStop() when
 * the user leaves the app.
 */
object AppIconManager {

    @Volatile
    private var pendingAccent: StonksAccentTheme? = null

    fun scheduleAccentIcon(accent: StonksAccentTheme) {
        pendingAccent = accent
    }

    fun applyPendingIconIfNeeded(context: Context, fallbackAccent: StonksAccentTheme? = null) {
        val target = pendingAccent ?: fallbackAccent ?: return
        pendingAccent = null
        if (getActiveAccentIcon(context) != target) {
            applyAccentIcon(context.applicationContext, target)
        }
    }

    fun getActiveAccentIcon(context: Context): StonksAccentTheme {
        val pm = context.packageManager
        val pkg = context.packageName
        StonksAccentTheme.entries.forEach { entry ->
            val comp = ComponentName(pkg, "$pkg${entry.launcherAliasSuffix}")
            val state = try {
                pm.getComponentEnabledSetting(comp)
            } catch (_: Exception) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            }
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return entry
            }
            if (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && entry == StonksAccentTheme.EMERALD) {
                return entry
            }
        }
        return StonksAccentTheme.EMERALD
    }

    fun applyAccentIcon(context: Context, accent: StonksAccentTheme) {
        val pm = context.packageManager
        val pkg = context.packageName
        val targetComponent = ComponentName(pkg, "$pkg${accent.launcherAliasSuffix}")

        // Enable target alias first so the launcher always sees at least one active entry
        try {
            if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        } catch (_: Exception) {
            // Ignore in test/restricted environments
        }

        // Disable all other accent launcher aliases
        StonksAccentTheme.entries.forEach { entry ->
            if (entry != accent) {
                val aliasComponent = ComponentName(pkg, "$pkg${entry.launcherAliasSuffix}")
                try {
                    if (pm.getComponentEnabledSetting(aliasComponent) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            aliasComponent,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                } catch (_: Exception) {
                    // Ignore
                }
            }
        }
    }
}
