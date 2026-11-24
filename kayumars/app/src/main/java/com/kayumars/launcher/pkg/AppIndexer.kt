package com.kayumars.launcher.pkg

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import com.kayumars.launcher.bridge.AppEntry
import com.kayumars.launcher.bridge.Core
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Scans installed launchable applications off the UI thread and pushes them into the Rust core index.
 *
 * B11: apps are enumerated through [LauncherApps] for every profile, so work-profile
 * apps are indexed too. The first profile scanned is the personal one, and the first
 * entry per package wins — a work app that shadows a personal package is not listed
 * twice (the layout model keys slots by package only).
 */
object AppIndexer {
    private const val TAG = "KayumarsScan"
    private val scope = CoroutineScope(Dispatchers.Default)

    // P7: onCreate and onResume both request a scan on a cold start; run one query
    // at a time and remember a request that arrived while the scan was in flight.
    private val scanning = AtomicBoolean(false)
    private val rescanRequested = AtomicBoolean(false)

    /** How to start an app that lives outside the personal profile. */
    data class LaunchTarget(
        val component: ComponentName,
        val user: UserHandle,
        val activityInfo: LauncherActivityInfo
    )

    private val launchTargets = ConcurrentHashMap<String, LaunchTarget>()

    // P9: the Rust classifier runs once per scan off the main thread; Library
    // rebuilds read the cached map instead of re-encoding every app as JSON.
    @Volatile
    private var categoriesByPkg: Map<String, String> = emptyMap()

    fun categories(): Map<String, String> = categoriesByPkg

    fun launchTarget(pkg: String): LaunchTarget? = launchTargets[pkg]

    fun activityFor(pkg: String): LauncherActivityInfo? = launchTargets[pkg]?.activityInfo

    fun isWorkProfileApp(pkg: String): Boolean {
        val target = launchTargets[pkg] ?: return false
        return target.user != Process.myUserHandle()
    }

    fun scanAsync(context: Context, onComplete: ((List<AppEntry>) -> Unit)? = null) {
        if (!scanning.compareAndSet(false, true)) {
            rescanRequested.set(true)
            return
        }
        scope.launch {
            try {
                do {
                    rescanRequested.set(false)
                    val startedAt = SystemClock.elapsedRealtime()
                    Log.d(TAG, "scan start")
                    val apps = scanInstalled(context.applicationContext)
                    categoriesByPkg = AppMetadataHelper.classifyApps(apps)
                    Core.replaceIndex(apps)
                    Log.d(TAG, "scan finish: ${apps.size} apps in ${SystemClock.elapsedRealtime() - startedAt} ms")
                    withContext(Dispatchers.Main) {
                        onComplete?.invoke(apps)
                    }
                } while (rescanRequested.get())
            } finally {
                scanning.set(false)
            }
        }
    }

    fun scanInstalled(context: Context): List<AppEntry> {
        val viaProfiles = scanLauncherApps(context)
        val candidates = if (viaProfiles.first.isEmpty()) scanPackageManager(context) else viaProfiles.first
        val targets = if (viaProfiles.first.isEmpty()) emptyMap() else viaProfiles.second

        launchTargets.clear()
        launchTargets.putAll(targets)

        return dedupeByPackage(candidates).map {
            AppEntry(
                pkg = it.pkg,
                label = it.label,
                userSerial = it.userSerial,
                flags = it.flags,
                systemCategory = it.category
            )
        }
    }

    internal data class Candidate(
        val pkg: String,
        val label: String,
        val flags: Int,
        val category: Int,
        val userSerial: Int
    )

    /** One entry per package; candidates are ordered personal-first, so first wins. */
    internal fun dedupeByPackage(candidates: List<Candidate>): List<Candidate> {
        val seen = HashSet<String>(candidates.size)
        val out = ArrayList<Candidate>(candidates.size)
        for (c in candidates) {
            if (!seen.add(c.pkg)) continue
            out.add(c)
        }
        return out
    }

    private fun scanLauncherApps(context: Context): Pair<List<Candidate>, Map<String, LaunchTarget>> {
        val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return emptyList<Candidate>() to emptyMap()
        val me = Process.myUserHandle()
        val profiles = ArrayList<UserHandle>().apply {
            add(me)
            val um = context.getSystemService(Context.USER_SERVICE) as? UserManager
            um?.userProfiles?.filterNotNull()?.forEach { if (it != me) add(it) }
        }

        val candidates = ArrayList<Candidate>()
        val targets = HashMap<String, LaunchTarget>()
        for (user in profiles) {
            val personal = user == me
            val serial = if (personal) 0 else user.hashCode()
            val activities = try {
                la.getActivityList(null, user)
            } catch (_: Exception) {
                emptyList()
            }
            for (info in activities) {
                val ai = info.applicationInfo ?: continue
                val pkg = ai.packageName
                if (pkg == context.packageName) continue
                if (targets.containsKey(pkg)) continue
                val label = info.label?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                candidates.add(Candidate(pkg, label, ai.flags, ai.category, serial))
                targets[pkg] = LaunchTarget(info.componentName, user, info)
            }
        }
        return candidates to targets
    }

    /** Fallback when LauncherApps is unavailable: personal profile only. */
    private fun scanPackageManager(context: Context): List<Candidate> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val myPackage = context.packageName
        val result = ArrayList<Candidate>(resolved.size)
        for (ri in resolved) {
            val pkg = ri.activityInfo.packageName
            if (pkg == myPackage) continue
            val label = ri.loadLabel(pm)?.toString() ?: pkg
            result.add(
                Candidate(
                    pkg = pkg,
                    label = label,
                    flags = ri.activityInfo.applicationInfo.flags,
                    category = ri.activityInfo.applicationInfo.category,
                    userSerial = 0
                )
            )
        }
        return result
    }
}