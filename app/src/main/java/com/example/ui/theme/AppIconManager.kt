package com.example.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Dynamically synchronizes the Android home-screen / app-drawer launcher icon
 * with the user's selected KRAS TV color theme via manifest <activity-alias> components.
 *
 * Also guarantees that Samsung One UI and stock Android launchers immediately drop any
 * stale cached icon bitmap when upgrading from legacy MainActivity launcher entries.
 */
object AppIconManager {

    private val aliasByColorIndex: Map<Int, String> = mapOf(
        0 to "com.example.LauncherGold",
        1 to "com.example.LauncherRed",
        2 to "com.example.LauncherCrimson",
        3 to "com.example.LauncherCyan",
        4 to "com.example.LauncherViolet"
    )

    private const val DEFAULT_ALIAS = "com.example.LauncherGold"

    fun syncLauncherIcon(context: Context, accentColorIndex: Int) {
        val appContext = context.applicationContext ?: return
        val pm = appContext.packageManager ?: return
        val targetAlias = aliasByColorIndex[accentColorIndex] ?: DEFAULT_ALIAS

        runCatching {
            val targetComp = ComponentName(appContext, targetAlias)
            val targetState = pm.getComponentEnabledSetting(targetComp)

            // Check if already in exact desired state to avoid redundant PackageManager broadcasts
            val allOthersDisabled = aliasByColorIndex.values
                .filter { it != targetAlias }
                .all { alias ->
                    val comp = ComponentName(appContext, alias)
                    val st = pm.getComponentEnabledSetting(comp)
                    st == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                        (st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && alias != DEFAULT_ALIAS)
                }

            val targetAlreadyActive = targetState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (targetState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && targetAlias == DEFAULT_ALIAS)

            if (targetAlreadyActive && allOthersDisabled) return

            // 1. Enable target launcher alias FIRST so Android always sees >=1 enabled launcher
            pm.setComponentEnabledSetting(
                targetComp,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )

            // 2. Disable all other aliases
            aliasByColorIndex.values
                .filter { it != targetAlias }
                .forEach { alias ->
                    val comp = ComponentName(appContext, alias)
                    pm.setComponentEnabledSetting(
                        comp,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
        }
    }
}
