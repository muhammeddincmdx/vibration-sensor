package com.mdstudio.vibrationsensorapp

import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.mdstudio.vibrationsensorapp.databinding.ActivityMainBinding
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sensorManager: SensorManager
    private lateinit var settingsManager: SettingsManager
    private lateinit var sampleStore: VibrationSampleStore
    private lateinit var formatter: NumberFormat
    private lateinit var timeFormatter: SimpleDateFormat
    private val adHandler = Handler(Looper.getMainLooper())

    private var accelerometer: Sensor? = null
    private var filteredMagnitude = 0f
    private var liveMax = 0f
    private var liveMin = 0f
    private var lastMagnitude = SensorDefaults.GRAVITY
    private var baselineMagnitude = SensorDefaults.GRAVITY
    private var calibrationStartMillis = 0L
    private var calibrationAccumulator = 0f
    private var calibrationSampleCount = 0
    private var isCalibrationRunning = false
    private var selectedMode = ChartMode.LIVE
    private var lastSavedSampleAt = 0L
    private var calibrationStableSince = 0L
    private var interstitialAd: InterstitialAd? = null
    private var isScreenActive = false
    private val interstitialRunnable = Runnable { showTimedInterstitialIfPossible() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setApplicationLocales(SettingsManager(this).applicationLocales())
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settingsManager = SettingsManager(this)
        sampleStore = VibrationSampleStore(this)
        formatter = NumberFormat.getNumberInstance(resources.configuration.locales[0]).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        timeFormatter = SimpleDateFormat("mm.ss", resources.configuration.locales[0])

        applyWindowInsets()
        setupUi()

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        MobileAds.initialize(this)
        binding.bannerAd.loadAd(AdRequest.Builder().build())
        loadInterstitialAd()

        renderFromHistory()
        refreshCalibrationMode()
    }

    override fun onResume() {
        super.onResume()
        isScreenActive = true
        if (settingsManager.calibrationEnabled) {
            settingsManager.calibrationCompleted = false
        }
        refreshCalibrationMode()
        accelerometer?.also {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        scheduleInterstitialAd()
    }

    override fun onPause() {
        super.onPause()
        isScreenActive = false
        adHandler.removeCallbacks(interstitialRunnable)
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        lastMagnitude = sqrt(x * x + y * y + z * z)

        if (isCalibrationRunning) {
            handleCalibrationSample()
            return
        }

        val vibration = max(0f, abs(lastMagnitude - baselineMagnitude))
        filteredMagnitude = (filteredMagnitude * 0.82f) + (vibration * 0.18f)
        if (filteredMagnitude < ZERO_THRESHOLD) {
            filteredMagnitude = 0f
        }

        liveMax = max(liveMax, filteredMagnitude)
        liveMin = if (liveMin == 0f) filteredMagnitude else min(liveMin, filteredMagnitude)
        updateLiveUi(filteredMagnitude)
        saveSampleIfNeeded(filteredMagnitude)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun setupUi() {
        binding.settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.liveButton.setOnClickListener {
            selectedMode = ChartMode.LIVE
            updateWindowSelection()
            renderFromHistory()
        }
        binding.oneMinuteButton.setOnClickListener {
            selectedMode = ChartMode.HISTORY_1_MINUTE
            updateWindowSelection()
            renderFromHistory()
        }
        binding.fiveMinuteButton.setOnClickListener {
            selectedMode = ChartMode.HISTORY_5_MINUTES
            updateWindowSelection()
            renderFromHistory()
        }
        updateWindowSelection()
    }

    private fun refreshCalibrationMode() {
        baselineMagnitude = if (settingsManager.calibrationEnabled) {
            settingsManager.baselineMagnitude
        } else {
            SensorDefaults.GRAVITY
        }

        if (settingsManager.calibrationEnabled) {
            startCalibration()
        } else {
            isCalibrationRunning = false
            binding.calibrationBadge.text = if (settingsManager.calibrationEnabled) {
                getString(R.string.calibration_mode_on)
            } else {
                getString(R.string.calibration_mode_off)
            }
            binding.sensorStatus.text = if (accelerometer == null) {
                getString(R.string.sensor_missing)
            } else {
                getString(R.string.sensor_ready)
            }
            updateLiveUi(filteredMagnitude)
        }
    }

    private fun startCalibration() {
        isCalibrationRunning = true
        calibrationStartMillis = System.currentTimeMillis()
        calibrationStableSince = calibrationStartMillis
        calibrationAccumulator = 0f
        calibrationSampleCount = 0
        filteredMagnitude = 0f
        liveMax = 0f
        liveMin = 0f
        binding.sensorStatus.text = getString(R.string.sensor_calibrating)
        binding.calibrationBadge.text = getString(R.string.calibration_mode_waiting)
        updateLiveUi(0f)
    }

    private fun handleCalibrationSample() {
        if (calibrationSampleCount > 0) {
            val average = calibrationAccumulator / calibrationSampleCount
            if (abs(lastMagnitude - average) > CALIBRATION_MOVEMENT_THRESHOLD) {
                calibrationAccumulator = 0f
                calibrationSampleCount = 0
                calibrationStableSince = System.currentTimeMillis()
                binding.sensorStatus.text = getString(R.string.sensor_calibration_moved)
                return
            }
        }

        calibrationAccumulator += lastMagnitude
        calibrationSampleCount += 1

        val remaining = CALIBRATION_DURATION_MS - (System.currentTimeMillis() - calibrationStableSince)
        if (remaining > 0) {
            binding.sensorStatus.text = getString(
                R.string.sensor_calibrating_countdown,
                (remaining / 1000L + 1L).toInt()
            )
            return
        }

        baselineMagnitude = calibrationAccumulator / calibrationSampleCount.coerceAtLeast(1)
        settingsManager.baselineMagnitude = baselineMagnitude
        settingsManager.calibrationCompleted = true
        isCalibrationRunning = false
        filteredMagnitude = 0f
        liveMax = 0f
        liveMin = 0f
        lastSavedSampleAt = 0L
        sampleStore.clear()
        binding.vibrationChart.setValues(emptyList())
        binding.sensorStatus.text = getString(R.string.sensor_calibrated)
        binding.calibrationBadge.text = getString(R.string.calibration_mode_on)
        updateLiveUi(0f)
        renderFromHistory()
    }

    private fun updateLiveUi(vibration: Float) {
        binding.vibrationValue.text = getString(
            R.string.vibration_value_format,
            formatter.format(vibration)
        )
        binding.baselineValue.text = getString(
            R.string.calibration_value_format,
            formatter.format(baselineMagnitude)
        )

        val score = scoreFromMagnitude(vibration)
        binding.vibrationScore.text = getString(R.string.vibration_score_format, score)
        binding.vibrationProgress.progress = score

        val levelTextRes = when {
            isCalibrationRunning -> R.string.level_waiting
            score < 15 -> R.string.level_low
            score < 40 -> R.string.level_light
            score < 70 -> R.string.level_medium
            else -> R.string.level_high
        }
        binding.levelValue.text = getString(levelTextRes)
    }

    private fun saveSampleIfNeeded(vibration: Float) {
        val now = System.currentTimeMillis()
        if (now - lastSavedSampleAt < SAMPLE_INTERVAL_MS) return
        lastSavedSampleAt = now
        sampleStore.appendSample(now, vibration)
        renderFromHistory()
    }

    private fun renderFromHistory() {
        val windowMillis = currentWindowMillis()
        val samples = sampleStore.loadRecent(windowMillis)
        binding.vibrationChart.setValues(samples.map { it.vibration })
        binding.vibrationChart.setTimeLabels(createTimeLabels(samples, windowMillis))

        val maxValue = samples.maxOfOrNull { it.vibration } ?: 0f
        val minValue = samples.minOfOrNull { it.vibration } ?: 0f
        val averageValue = if (samples.isEmpty()) 0f else samples.map { it.vibration }.average().toFloat()
        val activeSeconds = samples.count { it.vibration >= ACTIVE_THRESHOLD } * (SAMPLE_INTERVAL_MS / 1000L)

        binding.maxValue.text = getString(R.string.max_vibration_format, formatter.format(maxValue))
        binding.minValue.text = getString(R.string.min_vibration_format, formatter.format(minValue))
        binding.avgValue.text = getString(R.string.avg_vibration_format, formatter.format(averageValue))
        binding.activeDurationValue.text = getString(R.string.active_duration_format, activeSeconds)
        binding.historyLabel.text = when (selectedMode) {
            ChartMode.LIVE -> getString(R.string.history_range_live)
            ChartMode.HISTORY_1_MINUTE -> getString(R.string.history_range_one_minute)
            ChartMode.HISTORY_5_MINUTES -> getString(R.string.history_range_five_minutes)
        }
    }

    private fun updateWindowSelection() {
        binding.liveButton.isChecked = selectedMode == ChartMode.LIVE
        binding.oneMinuteButton.isChecked = selectedMode == ChartMode.HISTORY_1_MINUTE
        binding.fiveMinuteButton.isChecked = selectedMode == ChartMode.HISTORY_5_MINUTES
    }

    private fun createTimeLabels(samples: List<VibrationSample>, windowMillis: Long): List<String> {
        val end = samples.lastOrNull()?.timestampMillis ?: System.currentTimeMillis()
        val start = if (samples.isNotEmpty()) samples.first().timestampMillis else end - windowMillis
        val range = (end - start).coerceAtLeast(1L)
        val step = range / 4L
        return List(5) { index ->
            val timestamp = start + (step * index)
            timeFormatter.format(Date(timestamp))
        }
    }

    private fun currentWindowMillis(): Long {
        return when (selectedMode) {
            ChartMode.LIVE -> LIVE_WINDOW_MS
            ChartMode.HISTORY_1_MINUTE -> ONE_MINUTE_MS
            ChartMode.HISTORY_5_MINUTES -> FIVE_MINUTES_MS
        }
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.topSection.setPadding(
                binding.topSection.paddingLeft,
                systemBars.top + dpToPx(12),
                binding.topSection.paddingRight,
                binding.topSection.paddingBottom
            )
            binding.bannerAd.setPadding(
                binding.bannerAd.paddingLeft,
                binding.bannerAd.paddingTop,
                binding.bannerAd.paddingRight,
                systemBars.bottom + dpToPx(6)
            )
            insets
        }
    }

    private fun scoreFromMagnitude(magnitude: Float): Int {
        return (magnitude * 12).roundToInt().coerceIn(0, 100)
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun loadInterstitialAd() {
        InterstitialAd.load(
            this,
            getString(R.string.interstitial_ad_unit_id),
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            interstitialAd = null
                            loadInterstitialAd()
                            if (isScreenActive) scheduleInterstitialAd()
                        }

                        override fun onAdFailedToShowFullScreenContent(adError: com.google.android.gms.ads.AdError) {
                            interstitialAd = null
                            loadInterstitialAd()
                            if (isScreenActive) scheduleInterstitialAd()
                        }
                    }
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    interstitialAd = null
                }
            }
        )
    }

    private fun scheduleInterstitialAd() {
        adHandler.removeCallbacks(interstitialRunnable)
        adHandler.postDelayed(interstitialRunnable, INTERSTITIAL_DELAY_MS)
    }

    private fun showTimedInterstitialIfPossible() {
        if (!isScreenActive) return
        if (isCalibrationRunning) {
            adHandler.postDelayed(interstitialRunnable, INTERSTITIAL_RETRY_MS)
            return
        }

        val ad = interstitialAd
        if (ad != null) {
            ad.show(this)
        } else {
            loadInterstitialAd()
            adHandler.postDelayed(interstitialRunnable, INTERSTITIAL_RETRY_MS)
        }
    }

    companion object {
        private const val SAMPLE_INTERVAL_MS = 1_000L
        private const val CALIBRATION_DURATION_MS = 5_000L
        private const val LIVE_WINDOW_MS = 20_000L
        private const val ONE_MINUTE_MS = 60_000L
        private const val FIVE_MINUTES_MS = 300_000L
        private const val ACTIVE_THRESHOLD = 0.35f
        private const val ZERO_THRESHOLD = 0.02f
        private const val CALIBRATION_MOVEMENT_THRESHOLD = 0.12f
        private const val INTERSTITIAL_DELAY_MS = 10 * 60 * 1000L
        private const val INTERSTITIAL_RETRY_MS = 60 * 1000L
    }
}

private enum class ChartMode {
    LIVE,
    HISTORY_1_MINUTE,
    HISTORY_5_MINUTES
}
