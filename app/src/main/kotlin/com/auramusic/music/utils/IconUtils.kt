package com.auramusic.music.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.auramusic.music.MainActivity

object IconUtils {
    fun ensureLauncherEnabled(context: Context) {
        val pm = context.packageManager
        val main = ComponentName(context, MainActivity::class.java)
        val dynamicAlias = ComponentName(context, "${context.packageName}.MainActivityAlias")
        val staticAlias = ComponentName(context, "${context.packageName}.MainActivityStatic")

        runCatching {
            val mainState = pm.getComponentEnabledSetting(main)
            if (mainState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                mainState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
            ) {
                pm.setComponentEnabledSetting(
                    main,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            if (pm.getComponentEnabledSetting(dynamicAlias) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    dynamicAlias,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            if (pm.getComponentEnabledSetting(staticAlias) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    staticAlias,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun setIcon(context: Context, enabled: Boolean) {
        ensureLauncherEnabled(context)
    }
}
