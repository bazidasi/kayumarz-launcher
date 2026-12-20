package com.kayumars.launcher.ui

import android.graphics.Path

/**
 * Apple continuous-corner ("squircle") path.
 *
 * Straight edges on all four sides joined by continuous corners confined to
 * a corner box of 22.5% of width. Each corner is a superellipse quadrant
 * (|x|^n + |y|^n = 1, n≈5) mapped into that box. Sampled as a polygon: at
 * icon sizes the error is sub-pixel and the path stays cheap.
 */
object Squircle {

    fun path(size: Float, n: Float = 5f, segments: Int = 96): Path {
        val path = Path()
        val r = size * 0.225f
        val steps = segments.coerceAtLeast(16)
        // Corner centers (cx, cy) with outward signs (sx, sy), clockwise from
        // top-right. Alternating corners are sampled in reverse so the path
        // walks top edge -> right edge -> bottom edge -> left edge, with the
        // straight segments formed between consecutive corners.
        val corners = arrayOf(
            floatArrayOf(size - r, r, 1f, -1f),
            floatArrayOf(size - r, size - r, 1f, 1f),
            floatArrayOf(r, size - r, -1f, 1f),
            floatArrayOf(r, r, -1f, -1f)
        )
        val reverse = booleanArrayOf(true, false, true, false)
        var first = true
        for (c in corners.indices) {
            val corner = corners[c]
            val cx = corner[0]
            val cy = corner[1]
            val sx = corner[2]
            val sy = corner[3]
            val range = if (reverse[c]) steps downTo 0 else 0..steps
            for (k in range) {
                val t = (Math.PI / 2) * k / steps
                val a = r * Math.pow(Math.cos(t), 2.0 / n).toFloat()
                val b = r * Math.pow(Math.sin(t), 2.0 / n).toFloat()
                val x = cx + sx * a
                val y = cy + sy * b
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
            }
        }
        path.close()
        return path
    }
}
