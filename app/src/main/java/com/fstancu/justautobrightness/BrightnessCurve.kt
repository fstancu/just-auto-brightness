package com.fstancu.justautobrightness

import android.content.Context

object BrightnessCurve {
    private const val PREFS_NAME = "brightness_prefs"
    private const val KEY_POINTS = "curve_points"
    const val DEFAULT_CURVE = "0:10\n5:25\n20:55\n100:100\n300:150\n1000:210\n5000:255"

    data class Point(val lux: Float, val brightness: Int)

    fun loadRaw(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_POINTS, DEFAULT_CURVE) ?: DEFAULT_CURVE
    }

    fun saveRaw(context: Context, raw: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_POINTS, raw.trim()).apply()
    }

    fun parse(raw: String): List<Point> {
        return raw.lines()
            .mapNotNull { line ->
                val parts = line.trim().split(":")
                if (parts.size != 2) return@mapNotNull null
                val lux = parts[0].trim().toFloatOrNull() ?: return@mapNotNull null
                val brightness = parts[1].trim().toIntOrNull()?.coerceIn(1, 255) ?: return@mapNotNull null
                Point(lux, brightness)
            }
            .sortedBy { it.lux }
    }

    fun mapLuxToBrightness(lux: Float, points: List<Point>): Int {
        if (points.isEmpty()) return 128
        if (lux <= points.first().lux) return points.first().brightness
        if (lux >= points.last().lux) return points.last().brightness

        for (i in 0 until points.size - 1) {
            val p1 = points[i]
            val p2 = points[i + 1]
            if (lux in p1.lux..p2.lux) {
                val range = p2.lux - p1.lux
                if (range <= 0f) return p2.brightness
                val fraction = (lux - p1.lux) / range
                return (p1.brightness + fraction * (p2.brightness - p1.brightness)).toInt().coerceIn(1, 255)
            }
        }
        return points.last().brightness
    }
}