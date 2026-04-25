package com.mdstudio.vibrationsensorapp

import android.content.Context
import androidx.core.os.LocaleListCompat

class SettingsManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var calibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_CALIBRATION_ENABLED, false)
        set(value) {
            prefs.edit()
                .putBoolean(KEY_CALIBRATION_ENABLED, value)
                .putBoolean(KEY_CALIBRATION_COMPLETED, !value)
                .apply()
        }

    var calibrationCompleted: Boolean
        get() = prefs.getBoolean(KEY_CALIBRATION_COMPLETED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_CALIBRATION_COMPLETED, value).apply()
        }

    var baselineMagnitude: Float
        get() = prefs.getFloat(KEY_BASELINE_MAGNITUDE, SensorDefaults.GRAVITY)
        set(value) {
            prefs.edit().putFloat(KEY_BASELINE_MAGNITUDE, value).apply()
        }

    var languageOption: String
        get() = prefs.getString(KEY_LANGUAGE_OPTION, LANGUAGE_SYSTEM) ?: LANGUAGE_SYSTEM
        set(value) {
            prefs.edit().putString(KEY_LANGUAGE_OPTION, value).apply()
        }

    fun applicationLocales(): LocaleListCompat {
        return if (languageOption == LANGUAGE_SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageOption)
        }
    }

    companion object {
        private const val PREFS_NAME = "vibration_sensor_app_settings"
        private const val KEY_CALIBRATION_ENABLED = "calibration_enabled"
        private const val KEY_CALIBRATION_COMPLETED = "calibration_completed"
        private const val KEY_BASELINE_MAGNITUDE = "baseline_magnitude"
        private const val KEY_LANGUAGE_OPTION = "language_option"

        const val LANGUAGE_SYSTEM = "system"
        const val LANGUAGE_TR = "tr"
        const val LANGUAGE_EN = "en"
    }
}

object SensorDefaults {
    const val GRAVITY = 9.80665f
}
