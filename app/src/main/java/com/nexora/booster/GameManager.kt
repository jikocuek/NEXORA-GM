package com.nexora.booster

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

data class GameApp(val label: String, val packageName: String)

object GameManager {
    fun findLaunchableApps(context: Context): List<GameApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val results = if (android.os.Build.VERSION.SDK_INT >= 33) {
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, 0)
        }

        return results.mapNotNull { info ->
            val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
            if (packageName == context.packageName) return@mapNotNull null
            GameApp(
                label = info.loadLabel(context.packageManager).toString(),
                packageName = packageName
            )
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
}
