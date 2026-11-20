package com.kayumars.launcher.pkg

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.os.UserManager
import androidx.palette.graphics.Palette
import com.kayumars.launcher.R
import com.kayumars.launcher.bridge.AppEntry
import com.kayumars.launcher.bridge.Core

object AppMetadataHelper {

    enum class LibraryCategory(val key: String, val titleRes: Int) {
        SUGGESTIONS("SUGGESTIONS", R.string.lib_cat_suggestions),
        PRODUCTIVITY("PRODUCTIVITY", R.string.lib_cat_productivity),
        SOCIAL("SOCIAL", R.string.lib_cat_social),
        CREATIVITY("CREATIVITY", R.string.lib_cat_creativity),
        GAMES("GAMES", R.string.lib_cat_games),
        UTILITIES("UTILITIES", R.string.lib_cat_utilities),
        OTHER("OTHER", R.string.lib_cat_other);

        companion object {
            fun fromKey(key: String): LibraryCategory =
                entries.firstOrNull { it.key == key } ?: OTHER
        }
    }

    data class ShortcutEntry(
        val rawInfo: ShortcutInfo,
        val id: String,
        val label: String,
        val icon: Drawable?
    )

    @JvmStatic
    fun queryShortcuts(context: Context, pkg: String, maxCount: Int = 4): List<ShortcutEntry> {
        val out = mutableListOf<ShortcutEntry>()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return out
        try {
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return out
            if (!la.hasShortcutHostPermission()) return out
            val q = LauncherApps.ShortcutQuery().apply {
                setPackage(pkg)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            }
            val list = la.getShortcuts(q, Process.myUserHandle()) ?: return out
            for (si in list) {
                if (!si.isEnabled) continue
                val lbl = (si.shortLabel ?: si.longLabel)?.toString()?.takeIf { it.isNotEmpty() } ?: continue
                val icon = try {
                    la.getShortcutIconDrawable(si, context.resources.displayMetrics.densityDpi)
                } catch (_: Exception) {
                    null
                }
                out.add(ShortcutEntry(si, si.id, lbl, icon))
                if (out.size >= maxCount) break
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {}
        return out
    }

    @JvmStatic
    fun launchShortcut(context: Context, entry: ShortcutEntry): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        return try {
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            la?.startShortcut(entry.rawInfo, null, null)
            la != null
        } catch (_: Exception) {
            false
        }
    }

    @JvmStatic
    fun detectWorkProfilePackages(context: Context): Set<String> {
        val out = mutableSetOf<String>()
        try {
            val um = context.getSystemService(Context.USER_SERVICE) as? UserManager ?: return out
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return out
            val me = Process.myUserHandle()
            for (uh in um.userProfiles) {
                if (uh == null || uh == me) continue
                for (info in la.getActivityList(null, uh)) {
                    info.applicationInfo?.packageName?.let { out.add(it) }
                }
            }
        } catch (_: Exception) {}
        return out
    }

    /**
     * Library buckets for every installed app, classified by the Rust core.
     * If the native core is unavailable or returns an incomplete map, the
     * missing entries are classified by [AppClassifier] so a native failure
     * degrades gracefully instead of dumping every app into OTHER.
     */
    @JvmStatic
    fun classifyApps(apps: List<AppEntry>): Map<String, String> {
        if (apps.isEmpty()) return emptyMap()
        val native = try {
            Core.classifyApps(apps)
        } catch (_: Throwable) {
            emptyMap()
        }
        if (native.size >= apps.size) return native
        val out = HashMap<String, String>(apps.size)
        for (app in apps) {
            out[app.pkg] = native[app.pkg]
                ?: AppClassifier.classify(app.pkg, app.label, app.systemCategory)
        }
        return out
    }

    @JvmStatic
    fun sampleWallpaperAccent(wallpaperDrawable: Drawable?, fallbackColor: Int): Int {
        if (wallpaperDrawable == null) return fallbackColor
        return try {
            val bmp = if (wallpaperDrawable is BitmapDrawable && wallpaperDrawable.bitmap != null) {
                Bitmap.createScaledBitmap(wallpaperDrawable.bitmap, 24, 24, false)
            } else {
                Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888).also {
                    val c = Canvas(it)
                    wallpaperDrawable.setBounds(0, 0, 24, 24)
                    wallpaperDrawable.draw(c)
                }
            }
            val palette = Palette.from(bmp).generate()
            palette.getVibrantColor(palette.getDominantColor(fallbackColor))
        } catch (_: Exception) {
            fallbackColor
        }
    }
}
