package com.aria.music.appicon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

enum class AriaAppIcon(
    val label: String,
    val aliasClass: String,
) {
    DEFAULT("Aria Default", "com.aria.music.MainActivityAliasDefault"),
    MIDNIGHT("Midnight Obsidian", "com.aria.music.MainActivityAliasMidnight"),
    NEON("Electric Iris", "com.aria.music.MainActivityAliasIris"),
    MINIMAL("Monochrome", "com.aria.music.MainActivityAliasMono"),
}

/**
 * Runtime launcher icon switcher using Android `<activity-alias>` components (ArchiveTune #31).
 */
object AppIconManager {
    fun getCurrentIcon(context: Context): AriaAppIcon {
        val pm = context.packageManager
        return AriaAppIcon.entries.firstOrNull { icon ->
            val state = pm.getComponentEnabledSetting(ComponentName(context, icon.aliasClass))
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: AriaAppIcon.DEFAULT
    }

    fun applyIcon(context: Context, selected: AriaAppIcon) {
        val pm = context.packageManager
        AriaAppIcon.entries.forEach { icon ->
            val desired = if (icon == selected) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                ComponentName(context, icon.aliasClass),
                desired,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
