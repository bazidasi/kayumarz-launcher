package com.kayumars.launcher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import com.kayumars.launcher.pkg.AppIndexer

/**
 * Two-level icon cache that also normalises the silhouette.
 *
 * Every icon is flattened (adaptive fg over bg) and masked with the iOS
 * continuous-corner squircle before it reaches a view, so a circle-masked
 * Chrome and a square legacy icon render with the same shape everywhere.
 * Masked bitmaps are cached in memory and on disk, keyed by shape and pixel size.
 */
class IconCache(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // v2: bitmaps are masked here, so pre-mask files from older builds must not
    // be reused (they were clipped by the view outline instead).
    private val diskDir = File(context.cacheDir, "icons_v2").apply { mkdirs() }

    init {
        // Legacy cache cleanup must not stall the first frame.
        scope.launch { File(context.cacheDir, "icons").deleteRecursively() }
    }

    @Volatile
    private var shape = "squircle"

    // Memory cache budgeted by real bitmap bytes (~8 MB; a 192 px ARGB icon is ~144 KB).
    private val memCache = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int {
            return (bitmap.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    // Per-key single flight: concurrent requests for one icon share one decode/write.
    private val keyLocks = ConcurrentHashMap<String, Mutex>()

    fun setShape(shape: String) {
        if (this.shape == shape) return
        this.shape = shape
        memCache.evictAll()
        keyLocks.clear()
    }

    fun loadIconAsync(packageName: String, onLoaded: (Bitmap) -> Unit) {
        // Capture the shape and pixel size once: they are part of the memory key,
        // the disk filename, and the masking, so a concurrent setShape/density
        // change cannot mix generations.
        val shapeSnapshot = shape
        val size = iconSizePx()
        val key = "$packageName@$shapeSnapshot@$size"
        memCache.get(key)?.let {
            onLoaded(it)
            return
        }

        scope.launch {
            val mutex = keyLocks.getOrPut(key) { Mutex() }
            val bmp = mutex.withLock {
                // Double-check: another request may have finished while we queued.
                memCache.get(key)?.let { return@withLock it }
                // m2 suffix: mask implementation revision, so unmasked PNGs written by
                // earlier builds are never reused (isStale only checks package updates).
                val diskFile = File(diskDir, "$packageName-$shapeSnapshot-$size-m2.png")
                // Work-profile packages are not visible to this profile's PackageManager,
                // so their staleness cannot be checked and they skip the disk cache.
                val profileOnly = AppIndexer.isWorkProfileApp(packageName)
                val fromDisk = if (!profileOnly && diskFile.exists() && !isStale(packageName, diskFile)) {
                    BitmapFactory.decodeFile(diskFile.absolutePath)
                } else null
                val resolved = fromDisk ?: extractAppIcon(packageName, size, shapeSnapshot)
                if (resolved != null) {
                    memCache.put(key, resolved)
                    if (fromDisk == null && !profileOnly) saveToDisk(diskFile, resolved)
                }
                resolved
            }
            if (bmp != null) {
                withContext(Dispatchers.Main) { onLoaded(bmp) }
            }
        }
    }

    fun invalidate(packageName: String) {
        val keys = memCache.snapshot().keys.filter { it.startsWith("$packageName@") }
        keys.forEach { memCache.remove(it) }
        keyLocks.keys.filter { it.startsWith("$packageName@") }.forEach { keyLocks.remove(it) }
        diskDir.listFiles()?.forEach {
            if (it.name.startsWith("$packageName-")) it.delete()
        }
    }

    private fun iconSizePx(): Int =
        (context.resources.displayMetrics.density * 72f).toInt().coerceIn(96, 216)

    private fun appIconDrawable(packageName: String): Drawable? {
        // Personal profile first; work-profile packages are only reachable via the
        // LauncherActivityInfo captured by the profile-aware scan.
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            val info = AppIndexer.activityFor(packageName) ?: return null
            info.getIcon(context.resources.displayMetrics.densityDpi)
        }
    }

    private fun isStale(packageName: String, diskFile: File): Boolean {
        return try {
            val updated = context.packageManager.getPackageInfo(packageName, 0).lastUpdateTime
            updated > diskFile.lastModified()
        } catch (_: Exception) {
            true
        }
    }

    private fun extractAppIcon(packageName: String, size: Int, shapeSnapshot: String): Bitmap? {
        return try {
            val drawable = appIconDrawable(packageName) ?: return null
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val cc = Canvas(content)
            if (drawable is AdaptiveIconDrawable && shapeSnapshot != "system") {
                // Draw the layers ourselves: AdaptiveIconDrawable.draw() applies the
                // OEM mask, which is why Chrome read as a circle and Files as a square.
                val bg = drawable.background
                val fg = drawable.foreground
                if (bg != null) {
                    bg.setBounds(0, 0, size, size)
                    bg.draw(cc)
                }
                if (fg != null) {
                    fg.setBounds(0, 0, size, size)
                    fg.draw(cc)
                }
                if (bg == null && fg == null) {
                    drawable.setBounds(0, 0, size, size)
                    drawable.draw(cc)
                }
            } else {
                drawable.setBounds(0, 0, size, size)
                drawable.draw(cc)
            }
            canvas.drawBitmap(content, 0f, 0f, null)
            content.recycle()
            mask(canvas, size, shapeSnapshot)
            out
        } catch (_: Exception) {
            null
        }
    }

    private fun mask(canvas: Canvas, size: Int, shapeSnapshot: String) {
        if (shapeSnapshot == "system") return
        // Compose a white silhouette offscreen and blend it with DST_IN. Drawing the
        // silhouette straight onto the icon canvas with an xfermode Paint is a no-op
        // on some API 28 devices (verified: corners stayed opaque), while drawBitmap
        // with the same xfermode masks correctly.
        val maskBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(maskBmp)
        val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        when (shapeSnapshot) {
            "circle" -> maskCanvas.drawCircle(size / 2f, size / 2f, size / 2f, shapePaint)
            "rounded_square" ->
                maskCanvas.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size * 0.16f, size * 0.16f, shapePaint)
            else -> maskCanvas.drawPath(Squircle.path(size.toFloat()), shapePaint)
        }
        val blend = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        canvas.drawBitmap(maskBmp, 0f, 0f, blend)
        maskBmp.recycle()
    }

    private fun saveToDisk(file: File, bitmap: Bitmap) {
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
        } catch (_: Exception) {
            // Non-critical cache failure
        }
    }
}
