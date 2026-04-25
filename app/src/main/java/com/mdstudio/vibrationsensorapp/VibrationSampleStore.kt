package com.mdstudio.vibrationsensorapp

import android.content.Context

class VibrationSampleStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun appendSample(timestampMillis: Long, vibration: Float) {
        val kept = loadAll()
            .filter { it.timestampMillis >= timestampMillis - MAX_KEEP_MS }
            .toMutableList()
        kept.add(VibrationSample(timestampMillis, vibration))
        prefs.edit().putString(KEY_SAMPLES, encode(kept)).apply()
    }

    fun loadRecent(windowMillis: Long, nowMillis: Long = System.currentTimeMillis()): List<VibrationSample> {
        val minTimestamp = nowMillis - windowMillis
        return loadAll().filter { it.timestampMillis >= minTimestamp }
    }

    fun clear() {
        prefs.edit().remove(KEY_SAMPLES).apply()
    }

    private fun loadAll(): List<VibrationSample> {
        val raw = prefs.getString(KEY_SAMPLES, "") ?: ""
        if (raw.isBlank()) return emptyList()

        return raw.split("|").mapNotNull { token ->
            val parts = token.split(":")
            if (parts.size != 2) return@mapNotNull null
            val timestamp = parts[0].toLongOrNull() ?: return@mapNotNull null
            val value = parts[1].toFloatOrNull() ?: return@mapNotNull null
            VibrationSample(timestamp, value)
        }
    }

    private fun encode(samples: List<VibrationSample>): String {
        return samples.joinToString("|") { "${it.timestampMillis}:${it.vibration}" }
    }

    companion object {
        private const val PREFS_NAME = "vibration_sensor_app_history"
        private const val KEY_SAMPLES = "samples"
        const val MAX_KEEP_MS = 5 * 60 * 1000L
    }
}

data class VibrationSample(
    val timestampMillis: Long,
    val vibration: Float
)
