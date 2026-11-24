package com.kayumars.launcher.history

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.Bundle
import android.view.View
import com.kayumars.launcher.bridge.Core
import com.kayumars.launcher.pkg.AppIndexer

/**
 * Handles launching the selected application and recording the event in the Rust core history log,
 * including Scene F ActivityOptions launch handoff transitions.
 */
object LaunchLogger {
    @JvmOverloads
    fun launchApp(
        context: Context,
        packageName: String,
        sourceView: View? = null,
        useClipReveal: Boolean = false
    ): Boolean {
        Core.logLaunch(packageName, System.currentTimeMillis())

        val opts: Bundle? = activityOptions(sourceView, useClipReveal)

        // B11: apps owned by another profile (work) are only reachable through
        // LauncherApps.startMainActivity with that profile's UserHandle.
        val target = AppIndexer.launchTarget(packageName)
        if (target != null && target.user != Process.myUserHandle()) {
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                ?: return false
            return try {
                la.startMainActivity(target.component, target.user, null, opts)
                true
            } catch (_: Exception) {
                false
            }
        }

        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

        return try {
            if (opts != null) {
                context.startActivity(launchIntent, opts)
            } else {
                context.startActivity(launchIntent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun activityOptions(sourceView: View?, useClipReveal: Boolean): Bundle? {
        if (sourceView == null || sourceView.width <= 0 || sourceView.height <= 0) return null
        val options = if (useClipReveal && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            ActivityOptions.makeClipRevealAnimation(
                sourceView, 0, 0, sourceView.width, sourceView.height
            )
        } else {
            ActivityOptions.makeScaleUpAnimation(
                sourceView, 0, 0, sourceView.width, sourceView.height
            )
        }
        return options.toBundle()
    }
}
